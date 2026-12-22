# Architecture Design

## 1. Module Boundaries

- **`:core:model`** (Pure Kotlin JVM): Zero Android dependencies. Holds `GuestArch`, `ArchitectureCatalog`, `MachineConfig`, `DriveAttachment`, `VmPresets`, `DiskImageInfo`, `SnapshotInfo`, `ControlProfile`, `DownloadCatalogItem`, `UpdateCheckResult`, and `EngineTelemetry`.
- **`:core:qemu-engine`** (Pure Kotlin JVM): Zero Android dependencies for maximum unit-testability.
  - `QemuCommandBuilder`: Translates `MachineConfig` into modern QEMU 9.x/10.x CLI flags, including SAF `/proc/self/fd/<N>` mapping via injected `fdResolver`.
  - `QmpProtocol`: Type-safe JSON-RPC payload generator for QMP (`qmp_capabilities`, `stop`, `cont`, `system_reset`, `send-key`, `savevm`/`loadvm`/`delvm`).
  - `Qcow2Planner`: Plans `qemu-img create / resize / snapshot` commands and exposes legacy partitioned FAT32 template sizes.
  - `QemuEngine`: Execution interface decoupling UI from runtime backend (`SimulatedQemuEngine` for Phase 1 MVP, `NativeQemuEngineBridge` JNI contract for Phase 2).
- **`:core:data`** (Android Library):
  - Room `LimboDatabase` (`machines`, `disk_images`, `snapshots`, `control_profiles`).
  - DataStore `AppSettingsRepository`.
  - `MachineConfigSerializer` (versioned JSON import/export).
  - `DefaultDownloadCatalog` & `UpdateCheckerService` (GitHub Releases API).
- **`:app`** (Android Application — `com.limbo.emu.plus.next`):
  - Single-activity Jetpack Compose + Material 3 + Navigation Compose.
  - Uncompressed, page-aligned `jniLibs` packaging (`useLegacyPackaging = false`).
  - Scoped Storage / SAF `OpenDocument` & `OpenDocumentTree` with `takePersistableUriPermission`.

## 2. Data Flow

```text
Compose UI Screens
       │  (StateFlow / Events)
       ▼
AppContainer (Repository + SettingsRepository + QemuEngine)
   ├── Room DB (LimboDatabase)
   ├── DataStore Preferences
   └── QemuEngine ──► QemuCommandBuilder / QmpProtocol
                  └── (Phase 2) NativeQemuEngineBridge (JNI + libqemu-system-*.so)
```

## 3. Compatibility & Security Decisions

- **No legacy storage permissions**: Never requests `READ/WRITE_EXTERNAL_STORAGE` or `MANAGE_EXTERNAL_STORAGE`. All user media goes through SAF URIs.
- **Side-by-side install**: Uses `com.limbo.emu.plus.next` (and `.debug` suffix for debug builds) so users can keep legacy `com.limbo.emu.plus` installed.
- **16KB Page Size Ready**: AGP `8.11.1`, `useLegacyPackaging = false`, and `native/CMakeLists.txt` sets `-Wl,-z,max-page-size=16384`.
