package com.limbo.emu.plus.next.core.qemu

import com.limbo.emu.plus.next.core.model.AccelMode
import com.limbo.emu.plus.next.core.model.DiskFormat
import com.limbo.emu.plus.next.core.model.DriveAttachment
import com.limbo.emu.plus.next.core.model.DriveBus
import com.limbo.emu.plus.next.core.model.DriveKind
import com.limbo.emu.plus.next.core.model.GuestArch
import com.limbo.emu.plus.next.core.model.MachineConfig
import com.limbo.emu.plus.next.core.model.VgaAdapter
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QemuCommandBuilderTest {

    @Test
    fun buildsX86_64VirtioCommandWithPortForwardAndSafFd() {
        val config = MachineConfig(
            id = "vm-1",
            name = "Alpine",
            arch = GuestArch.X86_64,
            machineType = "q35",
            cpuModel = "qemu64",
            cpuCores = 2,
            memoryMb = 1024,
            accelMode = AccelMode.TCG_MULTI,
            vga = VgaAdapter.VIRTIO_GPU_PCI,
            hostForwardPorts = "2222->22, udp:5353->53",
            drives = listOf(
                DriveAttachment(
                    id = "d1",
                    label = "root.qcow2",
                    kind = DriveKind.HARD_DISK,
                    uriOrPath = "content://com.android.externalstorage/root.qcow2",
                    format = DiskFormat.QCOW2,
                    bus = DriveBus.VIRTIO,
                    isSafUri = true,
                ),
            ),
        )

        val args = QemuCommandBuilder.buildArgs(
            config = config,
            qmpSocketPath = "/tmp/qmp.sock",
            fdResolver = { 42 },
        )

        assertEquals("qemu-system-x86_64", args.first())
        assertTrue(args.contains("q35"))
        assertTrue(args.contains("tcg,thread=multi"))
        assertTrue(args.contains("virtio-gpu-pci"))
        assertTrue(args.any { it.contains("hostfwd=tcp::2222-:22") && it.contains("hostfwd=udp::5353-:53") })
        assertTrue(args.any { it.contains("/proc/self/fd/42") })
        assertTrue(args.any { it.contains("unix:/tmp/qmp.sock,server=on,wait=off") })
    }

    @Test
    fun buildsCommandsForAllSupportedArchitectures() {
        GuestArch.entries.forEach { arch ->
            val config = MachineConfig(
                id = "id-${arch.name}",
                name = arch.displayName,
                arch = arch,
                machineType = arch.defaultMachine,
                cpuModel = arch.defaultCpu,
                vga = arch.defaultVga,
                nicModel = arch.defaultNic,
            )
            val args = QemuCommandBuilder.buildArgs(config)
            assertEquals(arch.qemuBinary, args.first())
            assertTrue("Missing -m flag for $arch", args.contains("-m"))
            assertTrue("Missing -smp flag for $arch", args.contains("-smp"))
        }
    }

    @Test
    fun buildsQmpSendKeyAndQcow2Commands() {
        val qmp = QmpProtocol.sendKey(listOf("ctrl", "alt", "delete"))
        assertTrue(qmp.contains("\"execute\":\"send-key\""))
        assertTrue(qmp.contains("\"data\":\"delete\""))

        val snap = QmpProtocol.saveSnapshot("clean boot!")
        assertTrue(snap.contains("savevm clean_boot_"))

        val qcow2 = Qcow2Planner.buildCreateArgs("/storage/disk.qcow2", 16, preallocateMetadata = true)
        assertEquals(listOf("qemu-img", "create", "-f", "qcow2", "-o", "preallocation=metadata", "/storage/disk.qcow2", "16G"), qcow2)
    }

    @Test
    fun simulatedEngineTransitionsLifecycle() = runTest {
        val engine = SimulatedQemuEngine()
        val vm = MachineConfig(id = "test-vm", name = "Test VM")
        engine.start(vm)
        assertEquals("RUNNING", engine.telemetry.value.status.name)
        engine.pause()
        assertEquals("PAUSED", engine.telemetry.value.status.name)
        engine.resume()
        assertEquals("RUNNING", engine.telemetry.value.status.name)
        val resp = engine.executeQmp(QmpProtocol.queryStatus()).getOrThrow()
        assertTrue(resp.contains("\"running\": true"))
        engine.stop()
        assertEquals("STOPPED", engine.telemetry.value.status.name)
    }
}
