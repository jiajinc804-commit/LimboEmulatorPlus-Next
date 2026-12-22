package com.limbo.emu.plus.next.core.model

import kotlinx.serialization.Serializable

/**
 * Virtual disk image managed in the Storage Manager.
 */
@Serializable
data class DiskImageInfo(
    val id: String,
    val name: String,
    val format: DiskFormat,
    val virtualSizeGb: Int,
    val actualSizeMb: Long,
    val uriOrPath: String,
    val isPartitionedTemplate: Boolean = false,
    val filesystemHint: String = "FAT32 / Unformatted",
    val isSafUri: Boolean = false,
    val createdAtEpochMs: Long = 0L,
)

/**
 * VM snapshot metadata mapped to QEMU qcow2 snapshots or savevm tags.
 */
@Serializable
data class SnapshotInfo(
    val id: String,
    val machineId: String,
    val name: String,
    val note: String = "",
    val sizeMb: Long = 0L,
    val createdAtEpochMs: Long = 0L,
)

@Serializable
enum class MouseInputMode(val label: String) {
    TRACKPAD("Trackpad (Relative)"),
    DIRECT_TOUCH("Direct Touch (Absolute)"),
    GAMEPAD_STICK("Gamepad Stick Cursor"),
}

@Serializable
data class TouchKeyBinding(
    val id: String,
    val label: String,
    val qemuKeyCode: String,
    val isSticky: Boolean = false,
    val row: Int = 0,
    val order: Int = 0,
)

@Serializable
data class GamepadBinding(
    val androidKeyCode: String,
    val qemuKeyCode: String,
    val displayLabel: String,
)

@Serializable
data class ControlProfile(
    val id: String,
    val name: String,
    val mouseMode: MouseInputMode = MouseInputMode.TRACKPAD,
    val overlayOpacity: Float = 0.72f,
    val showQuickKeysBar: Boolean = true,
    val showVirtualDpad: Boolean = false,
    val hapticFeedback: Boolean = true,
    val keys: List<TouchKeyBinding> = defaultTouchKeys(),
    val gamepadMappings: List<GamepadBinding> = defaultGamepadMappings(),
) {
    companion object {
        fun defaultTouchKeys(): List<TouchKeyBinding> = listOf(
            TouchKeyBinding("esc", "ESC", "esc", row = 0, order = 0),
            TouchKeyBinding("ctrl", "CTRL", "ctrl", isSticky = true, row = 0, order = 1),
            TouchKeyBinding("alt", "ALT", "alt", isSticky = true, row = 0, order = 2),
            TouchKeyBinding("shift", "SHIFT", "shift", isSticky = true, row = 0, order = 3),
            TouchKeyBinding("tab", "TAB", "tab", row = 0, order = 4),
            TouchKeyBinding("super", "WIN", "meta_l", row = 0, order = 5),
            TouchKeyBinding("del", "DEL", "delete", row = 0, order = 6),
            TouchKeyBinding("enter", "RET", "ret", row = 0, order = 7),
            TouchKeyBinding("f1", "F1", "f1", row = 1, order = 0),
            TouchKeyBinding("f2", "F2", "f2", row = 1, order = 1),
            TouchKeyBinding("f8", "F8", "f8", row = 1, order = 2),
            TouchKeyBinding("f10", "F10", "f10", row = 1, order = 3),
            TouchKeyBinding("f12", "F12", "f12", row = 1, order = 4),
            TouchKeyBinding("cad", "C+A+D", "ctrl-alt-delete", row = 1, order = 5),
        )

        fun defaultGamepadMappings(): List<GamepadBinding> = listOf(
            GamepadBinding("BUTTON_A", "ret", "A → Enter"),
            GamepadBinding("BUTTON_B", "esc", "B → Escape"),
            GamepadBinding("BUTTON_X", "spc", "X → Space"),
            GamepadBinding("BUTTON_Y", "tab", "Y → Tab"),
            GamepadBinding("BUTTON_L1", "ctrl", "L1 → Ctrl"),
            GamepadBinding("BUTTON_R1", "shift", "R1 → Shift"),
            GamepadBinding("DPAD_UP", "up", "D-Pad Up"),
            GamepadBinding("DPAD_DOWN", "down", "D-Pad Down"),
            GamepadBinding("DPAD_LEFT", "left", "D-Pad Left"),
            GamepadBinding("DPAD_RIGHT", "right", "D-Pad Right"),
        )
    }
}

/**
 * Curated open-source OS images for the built-in Download Center.
 */
@Serializable
data class DownloadCatalogItem(
    val id: String,
    val title: String,
    val version: String,
    val arch: GuestArch,
    val category: String,
    val sizeLabel: String,
    val license: String,
    val downloadUrl: String,
    val sha256Hint: String? = null,
    val description: String,
    val isTemplate: Boolean = false,
)

@Serializable
data class UpdateCheckResult(
    val currentVersion: String,
    val latestVersion: String,
    val hasUpdate: Boolean,
    val releaseUrl: String,
    val releaseNotes: String,
    val checkedAtEpochMs: Long,
)

/**
 * Live runtime telemetry reported by the QEMU engine during emulation.
 */
data class EngineTelemetry(
    val status: VmStatus = VmStatus.STOPPED,
    val fps: Float = 0f,
    val guestCpuPercent: Float = 0f,
    val hostRamUsedMb: Int = 0,
    val uptimeSeconds: Long = 0L,
    val backendName: String = "SDL",
    val activeArch: GuestArch? = null,
    val generatedCommand: String = "",
    val qmpConnected: Boolean = false,
    val isSimulatedBackend: Boolean = true,
)
