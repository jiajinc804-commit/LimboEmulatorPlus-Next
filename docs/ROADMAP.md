# Development Roadmap

## Phase 1 — Modern App Foundation & MVP (Current)
- [x] New standalone repository & clean CI/Git hygiene (no committed `.gradle/` caches, no `jcenter()`).
- [x] Multi-module Kotlin + Compose + Material 3 project (`compileSdk 36`, `targetSdk 36`, `minSdk 26`).
- [x] Room database, DataStore preferences, JSON VM export/import.
- [x] Full architecture catalog (`x86`, `x86_64`, `ARM`, `ARM64`, `PPC`, `PPC64`, `SPARC`, `SPARC64`) + one-tap presets.
- [x] Scoped Storage / SAF pickers with persistable URI grants.
- [x] Storage & Snapshot manager UI + `qemu-img` command planner + legacy partitioned QCOW2 templates.
- [x] Interactive VM console MVP (`SimulatedQemuEngine`), telemetry HUD, QMP JSON-RPC console, floating quick-keys bar, D-pad, mouse mode switch.
- [x] Built-in open-source OS download catalog & GitHub Releases update checker.
- [x] Traditional Chinese / Simplified Chinese / English base localization.
- [x] Unit tests for `QemuCommandBuilder`, `QmpProtocol`, `Qcow2Planner`, `SimulatedQemuEngine`, and `MachineConfigSerializer`.

## Phase 2 — Real QEMU 9.x/10.x Native Engine
- [ ] Set up reproducible Docker/GitHub Actions cross-compilation for `libslirp`, `glib`, `pixman`, `SDL2/SDL3`, and QEMU.
- [ ] Bundle 16KB-aligned `arm64-v8a` & `x86_64` shared libraries (Play Feature Delivery / per-arch split APKs for `arm`, `ppc`, `sparc`).
- [ ] Connect `ContentResolver.openFileDescriptor` detached FDs to QEMU `/proc/self/fd/<N>`.
- [ ] Real `qemu-img` JNI utility for on-device QCOW2 creation, resizing, and conversion.
- [ ] Foreground Service with ongoing notification for background VM execution.

## Phase 3 — Pro Controls & Experience
- [ ] Drag-and-drop visual touch key layout editor with per-VM saved profiles.
- [ ] Full physical keyboard capture & gamepad axis-to-mouse cursor support.
- [ ] Built-in VNC canvas client (or SurfaceView SDL3 integration) with integer scaling & CRT/sharp filters.
- [ ] In-app resumable HTTP downloader with SHA-256 verification.
- [ ] Optional VirGL / Zink 3D acceleration experiment on supported GPUs.
