package com.limbo.emu.plus.next.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class DriveKind(val label: String) {
    HARD_DISK("Hard Disk"),
    CD_ROM("CD-ROM / ISO"),
    FLOPPY("Floppy"),
    SHARED_FOLDER("Shared Folder (9p / VVFAT)"),
    BIOS_FIRMWARE("BIOS / UEFI Firmware"),
}

@Serializable
enum class DiskFormat(val extension: String, val qemuFormat: String) {
    QCOW2("qcow2", "qcow2"),
    RAW("img", "raw"),
    ISO("iso", "raw"),
    VDI("vdi", "vdi"),
    VHDX("vhdx", "vhdx"),
}

@Serializable
enum class DriveBus(val label: String, val qemuInterface: String) {
    AUTO("Auto", "auto"),
    VIRTIO("VirtIO Block", "virtio"),
    IDE("IDE", "ide"),
    SCSI("SCSI", "scsi"),
    NVME("NVMe", "nvme"),
}

/**
 * Represents a storage attachment configured via SAF content:// URI or app-managed storage path.
 */
@Serializable
data class DriveAttachment(
    val id: String,
    val label: String,
    val kind: DriveKind,
    val uriOrPath: String,
    val format: DiskFormat = DiskFormat.QCOW2,
    val bus: DriveBus = DriveBus.AUTO,
    val readOnly: Boolean = false,
    val isSafUri: Boolean = false,
)

@Serializable
enum class VmStatus(val label: String) {
    STOPPED("Stopped"),
    STARTING("Starting"),
    RUNNING("Running"),
    PAUSED("Paused"),
    ERROR("Error"),
}

/**
 * Portable, versioned VM configuration schema suitable for Room storage and JSON import/export.
 */
@Serializable
data class MachineConfig(
    val id: String,
    val name: String,
    val description: String = "",
    val arch: GuestArch = GuestArch.X86_64,
    val machineType: String = GuestArch.X86_64.defaultMachine,
    val cpuModel: String = GuestArch.X86_64.defaultCpu,
    val cpuCores: Int = 2,
    val memoryMb: Int = 1024,
    val accelMode: AccelMode = AccelMode.TCG_MULTI,
    val displayBackend: DisplayBackend = DisplayBackend.SDL,
    val vga: VgaAdapter = GuestArch.X86_64.defaultVga,
    val soundCard: SoundCard = SoundCard.HDA,
    val networkMode: NetworkMode = NetworkMode.USER,
    val nicModel: String = GuestArch.X86_64.defaultNic,
    val hostForwardPorts: String = "2222->22",
    val dnsServer: String = "1.1.1.1",
    val usbController: UsbController = UsbController.XHCI,
    val mouseDevice: MouseDevice = MouseDevice.USB_TABLET,
    val keyboardLayout: String = "en-us",
    val bootDevice: BootDevice = BootDevice.AUTO,
    val drives: List<DriveAttachment> = emptyList(),
    val kernelPath: String? = null,
    val initrdPath: String? = null,
    val kernelAppend: String = "",
    val biosPath: String? = null,
    val extraArgs: String = "",
    val enableQmp: Boolean = true,
    val enableRtcLocalTime: Boolean = true,
    val status: VmStatus = VmStatus.STOPPED,
    val activeSnapshotName: String? = null,
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L,
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

/**
 * Curated VM templates for one-tap creation across all supported architectures.
 */
object VmPresets {
    data class Template(
        val id: String,
        val title: String,
        val subtitle: String,
        val arch: GuestArch,
        val recommendedRamMb: Int,
        val recommendedCores: Int,
        val recommendedDiskGb: Int,
        val machineConfig: (id: String, nowMs: Long) -> MachineConfig,
    )

    val all: List<Template> = listOf(
        Template(
            id = "freedos_x86",
            title = "FreeDOS / Classic DOS",
            subtitle = "Lightweight x86 environment for DOS apps and retro games",
            arch = GuestArch.X86,
            recommendedRamMb = 64,
            recommendedCores = 1,
            recommendedDiskGb = 1,
        ) { id, now ->
            MachineConfig(
                id = id,
                name = "FreeDOS x86",
                description = "Preset for DOS utilities & retro software",
                arch = GuestArch.X86,
                machineType = "pc",
                cpuModel = "pentium",
                cpuCores = 1,
                memoryMb = 64,
                accelMode = AccelMode.TCG,
                vga = VgaAdapter.STD,
                soundCard = SoundCard.SB16,
                nicModel = "ne2k_pci",
                usbController = UsbController.NONE,
                mouseDevice = MouseDevice.PS2,
                bootDevice = BootDevice.CDROM,
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
            )
        },
        Template(
            id = "alpine_x86_64",
            title = "Alpine Linux (x86_64)",
            subtitle = "Fast minimal Linux with VirtIO disk, GPU & networking",
            arch = GuestArch.X86_64,
            recommendedRamMb = 1024,
            recommendedCores = 2,
            recommendedDiskGb = 8,
        ) { id, now ->
            MachineConfig(
                id = id,
                name = "Alpine Linux x86_64",
                description = "Fast headless/GUI Linux VM with VirtIO",
                arch = GuestArch.X86_64,
                machineType = "q35",
                cpuModel = "qemu64",
                cpuCores = 2,
                memoryMb = 1024,
                accelMode = AccelMode.TCG_MULTI,
                vga = VgaAdapter.VIRTIO_GPU_PCI,
                soundCard = SoundCard.HDA,
                nicModel = "virtio-net-pci",
                hostForwardPorts = "2222->22",
                usbController = UsbController.XHCI,
                mouseDevice = MouseDevice.USB_TABLET,
                bootDevice = BootDevice.CDROM,
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
            )
        },
        Template(
            id = "win_legacy_x86_64",
            title = "Windows Desktop (x86_64)",
            subtitle = "Q35 + AC97/HDA + USB Tablet + Local RTC tuning",
            arch = GuestArch.X86_64,
            recommendedRamMb = 2048,
            recommendedCores = 4,
            recommendedDiskGb = 32,
        ) { id, now ->
            MachineConfig(
                id = id,
                name = "Windows x86_64",
                description = "Balanced configuration for legacy/modern Windows guests",
                arch = GuestArch.X86_64,
                machineType = "q35",
                cpuModel = "Skylake-Client",
                cpuCores = 4,
                memoryMb = 2048,
                accelMode = AccelMode.TCG_MULTI,
                vga = VgaAdapter.STD,
                soundCard = SoundCard.HDA,
                nicModel = "e1000",
                usbController = UsbController.XHCI,
                mouseDevice = MouseDevice.USB_TABLET,
                enableRtcLocalTime = true,
                bootDevice = BootDevice.CDROM,
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
            )
        },
        Template(
            id = "debian_arm64",
            title = "Linux ARM64 (virt)",
            subtitle = "AArch64 virt machine with VirtIO GPU and Cortex-A72",
            arch = GuestArch.ARM64,
            recommendedRamMb = 2048,
            recommendedCores = 4,
            recommendedDiskGb = 16,
        ) { id, now ->
            MachineConfig(
                id = id,
                name = "Debian ARM64",
                description = "AArch64 virt platform with UEFI/ramfb support",
                arch = GuestArch.ARM64,
                machineType = "virt",
                cpuModel = "cortex-a72",
                cpuCores = 4,
                memoryMb = 2048,
                accelMode = AccelMode.TCG_MULTI,
                vga = VgaAdapter.VIRTIO_GPU_PCI,
                soundCard = SoundCard.HDA,
                nicModel = "virtio-net-pci",
                usbController = UsbController.XHCI,
                mouseDevice = MouseDevice.USB_TABLET,
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
            )
        },
        Template(
            id = "raspi_arm32",
            title = "ARMv7 Embedded (virt)",
            subtitle = "32-bit ARM Cortex-A15 virtual board for testing & Linux",
            arch = GuestArch.ARM,
            recommendedRamMb = 512,
            recommendedCores = 2,
            recommendedDiskGb = 4,
        ) { id, now ->
            MachineConfig(
                id = id,
                name = "ARMv7 Linux",
                description = "32-bit ARM Cortex-A15 virt board",
                arch = GuestArch.ARM,
                machineType = "virt",
                cpuModel = "cortex-a15",
                cpuCores = 2,
                memoryMb = 512,
                accelMode = AccelMode.TCG_MULTI,
                vga = VgaAdapter.VIRTIO_GPU_PCI,
                soundCard = SoundCard.AC97,
                nicModel = "virtio-net-pci",
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
            )
        },
        Template(
            id = "mac99_ppc",
            title = "PowerPC Mac (mac99)",
            subtitle = "Classic PPC G4 environment for Linux PPC or Mac OS 9/X",
            arch = GuestArch.PPC,
            recommendedRamMb = 512,
            recommendedCores = 1,
            recommendedDiskGb = 8,
        ) { id, now ->
            MachineConfig(
                id = id,
                name = "PowerPC G4",
                description = "mac99 G4 preset with OpenBIOS",
                arch = GuestArch.PPC,
                machineType = "mac99",
                cpuModel = "G4",
                cpuCores = 1,
                memoryMb = 512,
                accelMode = AccelMode.TCG,
                vga = VgaAdapter.STD,
                soundCard = SoundCard.NONE,
                nicModel = "rtl8139",
                usbController = UsbController.OHCI,
                mouseDevice = MouseDevice.USB_TABLET,
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
            )
        },
        Template(
            id = "sparc_ss5",
            title = "Sun SPARCstation 5",
            subtitle = "32-bit SPARC classic workstation preset (cg3 framebuffer)",
            arch = GuestArch.SPARC,
            recommendedRamMb = 256,
            recommendedCores = 1,
            recommendedDiskGb = 4,
        ) { id, now ->
            MachineConfig(
                id = id,
                name = "SPARC SS-5",
                description = "Classic Sun SPARCstation 5 preset",
                arch = GuestArch.SPARC,
                machineType = "SS-5",
                cpuModel = "default",
                cpuCores = 1,
                memoryMb = 256,
                accelMode = AccelMode.TCG,
                vga = VgaAdapter.CG3,
                soundCard = SoundCard.NONE,
                nicModel = "lance",
                usbController = UsbController.NONE,
                mouseDevice = MouseDevice.PS2,
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
            )
        },
    )
}
