package com.limbo.emu.plus.next.core.qemu

import com.limbo.emu.plus.next.core.model.AccelMode
import com.limbo.emu.plus.next.core.model.DisplayBackend
import com.limbo.emu.plus.next.core.model.DriveBus
import com.limbo.emu.plus.next.core.model.DriveKind
import com.limbo.emu.plus.next.core.model.MachineConfig
import com.limbo.emu.plus.next.core.model.MouseDevice
import com.limbo.emu.plus.next.core.model.NetworkMode
import com.limbo.emu.plus.next.core.model.SoundCard
import com.limbo.emu.plus.next.core.model.UsbController
import com.limbo.emu.plus.next.core.model.VgaAdapter

/**
 * Generates modern QEMU 9.x/10.x command-line arguments from a [MachineConfig].
 * Handles SAF `content://` URIs by mapping them to placeholder `/proc/self/fd/...` paths
 * when a [fdResolver] is provided by the Android layer.
 */
object QemuCommandBuilder {

    fun buildArgs(
        config: MachineConfig,
        qmpSocketPath: String? = null,
        vncDisplay: String = "127.0.0.1:0",
        fdResolver: ((String) -> Int?)? = null,
    ): List<String> = buildList {
        add(config.arch.qemuBinary)

        // Machine type
        if (config.machineType.isNotBlank() && config.machineType != "default") {
            add("-machine")
            add(config.machineType)
        }

        // Accelerator
        add("-accel")
        add(config.accelMode.qemuArg)

        // CPU model & SMP
        if (config.cpuModel.isNotBlank() && config.cpuModel != "default") {
            add("-cpu")
            add(config.cpuModel)
        }
        val cores = config.cpuCores.coerceIn(1, 16)
        add("-smp")
        add("cores=$cores")

        // Memory
        val ramMb = config.memoryMb.coerceIn(32, 16384)
        add("-m")
        add("${ramMb}M")

        // RTC tuning
        add("-rtc")
        add(if (config.enableRtcLocalTime) "base=localtime" else "base=utc")

        // Display backend
        when (config.displayBackend) {
            DisplayBackend.SDL -> {
                add("-display")
                add("sdl")
            }
            DisplayBackend.VNC -> {
                add("-vnc")
                add(vncDisplay)
            }
            DisplayBackend.NOGRAPHIC -> {
                add("-nographic")
            }
        }

        // VGA / GPU adapter
        if (config.displayBackend != DisplayBackend.NOGRAPHIC) {
            when (config.vga) {
                VgaAdapter.NOGRAPHIC -> {
                    add("-vga")
                    add("none")
                }
                VgaAdapter.VIRTIO_GPU_PCI -> {
                    add("-vga")
                    add("none")
                    add("-device")
                    add("virtio-gpu-pci")
                }
                VgaAdapter.RAMFB -> {
                    add("-vga")
                    add("none")
                    add("-device")
                    add("ramfb")
                }
                else -> {
                    add("-vga")
                    add(config.vga.qemuValue)
                }
            }
        }

        // Sound card (modern -audiodev sdl/none syntax)
        if (config.soundCard != SoundCard.NONE) {
            val audioBackend = if (config.displayBackend == DisplayBackend.SDL) "sdl" else "none"
            add("-audiodev")
            add("$audioBackend,id=snd0")
            when (config.soundCard) {
                SoundCard.HDA -> {
                    add("-device")
                    add("intel-hda")
                    add("-device")
                    add("hda-duplex,audiodev=snd0")
                }
                SoundCard.AC97 -> {
                    add("-device")
                    add("AC97,audiodev=snd0")
                }
                SoundCard.ES1370 -> {
                    add("-device")
                    add("ES1370,audiodev=snd0")
                }
                SoundCard.SB16 -> {
                    add("-device")
                    add("sb16,audiodev=snd0")
                }
                SoundCard.ADLIB -> {
                    add("-device")
                    add("adlib,audiodev=snd0")
                }
                SoundCard.PCSPK -> {
                    add("-machine")
                    add("pcspk-audiodev=snd0")
                }
                SoundCard.NONE -> Unit
            }
        }

        // USB & Mouse
        if (config.usbController != UsbController.NONE) {
            add("-device")
            add("${config.usbController.qemuValue},id=usb0")
            when (config.mouseDevice) {
                MouseDevice.USB_TABLET -> {
                    add("-device")
                    add("usb-tablet,bus=usb0.0")
                }
                MouseDevice.USB_MOUSE -> {
                    add("-device")
                    add("usb-mouse,bus=usb0.0")
                }
                MouseDevice.PS2 -> Unit
            }
        }

        // Network
        when (config.networkMode) {
            NetworkMode.NONE -> {
                add("-nic")
                add("none")
            }
            NetworkMode.USER -> {
                val netdev = buildString {
                    append("user,id=net0")
                    if (config.dnsServer.isNotBlank()) {
                        append(",dns=${config.dnsServer.trim()}")
                    }
                    parseHostForward(config.hostForwardPorts).forEach { rule ->
                        append(",hostfwd=$rule")
                    }
                }
                add("-netdev")
                add(netdev)
                add("-device")
                add("${config.nicModel},netdev=net0")
            }
        }

        // Boot order
        add("-boot")
        add("order=${config.bootDevice.orderCode},menu=on")

        // Firmware / BIOS
        config.biosPath?.takeIf { it.isNotBlank() }?.let { bios ->
            add("-bios")
            add(resolveStorageTarget(bios, isSafUri = bios.startsWith("content://"), fdResolver))
        }

        // Direct kernel boot
        config.kernelPath?.takeIf { it.isNotBlank() }?.let { kernel ->
            add("-kernel")
            add(resolveStorageTarget(kernel, isSafUri = kernel.startsWith("content://"), fdResolver))
        }
        config.initrdPath?.takeIf { it.isNotBlank() }?.let { initrd ->
            add("-initrd")
            add(resolveStorageTarget(initrd, isSafUri = initrd.startsWith("content://"), fdResolver))
        }
        if (config.kernelAppend.isNotBlank()) {
            add("-append")
            add(config.kernelAppend.trim())
        }

        // Drives (SAF content:// resolved to /proc/self/fd/<N> when native layer opens FD)
        config.drives.forEachIndexed { index, drive ->
            val target = resolveStorageTarget(drive.uriOrPath, drive.isSafUri, fdResolver)
            when (drive.kind) {
                DriveKind.HARD_DISK -> {
                    val iface = if (drive.bus == DriveBus.AUTO) "virtio" else drive.bus.qemuInterface
                    add("-drive")
                    add("file=$target,format=${drive.format.qemuFormat},if=$iface,id=hd$index${if (drive.readOnly) ",readonly=on" else ""}")
                }
                DriveKind.CD_ROM -> {
                    add("-drive")
                    add("file=$target,media=cdrom,readonly=on,id=cd$index")
                }
                DriveKind.FLOPPY -> {
                    add("-drive")
                    add("file=$target,if=floppy,format=raw,id=fd$index${if (drive.readOnly) ",readonly=on" else ""}")
                }
                DriveKind.SHARED_FOLDER -> {
                    add("-drive")
                    add("file=fat:rw:$target,format=raw,id=shared$index")
                }
                DriveKind.BIOS_FIRMWARE -> {
                    add("-bios")
                    add(target)
                }
            }
        }

        // Keyboard layout
        if (config.keyboardLayout.isNotBlank()) {
            add("-k")
            add(config.keyboardLayout)
        }

        // QMP monitor socket
        if (config.enableQmp && !qmpSocketPath.isNullOrBlank()) {
            add("-qmp")
            add("unix:$qmpSocketPath,server=on,wait=off")
        }

        // Optional snapshot resume tag
        config.activeSnapshotName?.takeIf { it.isNotBlank() }?.let { snap ->
            add("-loadvm")
            add(snap)
        }

        // User-supplied extra args (tokenized conservatively on whitespace)
        if (config.extraArgs.isNotBlank()) {
            config.extraArgs.trim().split(Regex("\\s+")).filter { it.isNotBlank() }.forEach { add(it) }
        }
    }

    fun formatCommandLine(args: List<String>): String =
        args.joinToString(" ") { token ->
            if (token.contains(' ') && !token.startsWith("\"")) "\"$token\"" else token
        }

    internal fun parseHostForward(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        return raw.split(',', ';')
            .map { it.trim() }
            .filter { it.contains("->") }
            .mapNotNull { entry ->
                val parts = entry.split("->")
                if (parts.size != 2) return@mapNotNull null
                val hostPort = parts[0].trim().removePrefix("tcp:").removePrefix("udp:")
                val guestPort = parts[1].trim()
                val proto = if (parts[0].trim().startsWith("udp:")) "udp" else "tcp"
                if (hostPort.toIntOrNull() == null || guestPort.toIntOrNull() == null) return@mapNotNull null
                "$proto::$hostPort-:$guestPort"
            }
    }

    private fun resolveStorageTarget(
        uriOrPath: String,
        isSafUri: Boolean,
        fdResolver: ((String) -> Int?)?,
    ): String {
        if (!isSafUri && !uriOrPath.startsWith("content://")) return uriOrPath
        val fd = fdResolver?.invoke(uriOrPath)
        return if (fd != null) "/proc/self/fd/$fd" else uriOrPath
    }
}
