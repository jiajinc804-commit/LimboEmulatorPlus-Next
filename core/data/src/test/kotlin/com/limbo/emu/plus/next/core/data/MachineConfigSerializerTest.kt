package com.limbo.emu.plus.next.core.data

import com.limbo.emu.plus.next.core.data.repository.MachineConfigSerializer
import com.limbo.emu.plus.next.core.model.DiskFormat
import com.limbo.emu.plus.next.core.model.DriveAttachment
import com.limbo.emu.plus.next.core.model.DriveBus
import com.limbo.emu.plus.next.core.model.DriveKind
import com.limbo.emu.plus.next.core.model.GuestArch
import com.limbo.emu.plus.next.core.model.MachineConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MachineConfigSerializerTest {

    @Test
    fun roundTripPreservesAllFields() {
        val original = MachineConfig(
            id = "vm-roundtrip",
            name = "Debian ARM64",
            description = "Test export/import",
            arch = GuestArch.ARM64,
            machineType = "virt",
            cpuModel = "cortex-a72",
            cpuCores = 4,
            memoryMb = 2048,
            drives = listOf(
                DriveAttachment(
                    id = "hd0",
                    label = "system.qcow2",
                    kind = DriveKind.HARD_DISK,
                    uriOrPath = "content://provider/system.qcow2",
                    format = DiskFormat.QCOW2,
                    bus = DriveBus.VIRTIO,
                    isSafUri = true,
                ),
            ),
        )

        val encoded = MachineConfigSerializer.encode(original)
        val decoded = MachineConfigSerializer.decode(encoded)

        assertTrue(decoded.isSuccess)
        assertEquals(original, decoded.getOrThrow())
    }
}
