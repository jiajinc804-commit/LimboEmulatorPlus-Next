# QEMU Native Migration Guide (Android NDK r27+ & 16KB Page Size)

Legacy `LimboEmulatorPlus` relied on `ndk-build`, GCC-era flags, QEMU `2.9.1`/`5.1.0`, and `targetSdk 29`.

For **LimboEmulatorPlus-Next** Phase 2, the native layer moves to a reproducible CMake/Meson pipeline:

## Key Requirements

1. **NDK**: r27c or newer (Clang toolchain, native 16KB page-size linker support).
2. **Alignment flags**: `-Wl,-z,max-page-size=16384` for every `.so` bundled under `app/src/main/jniLibs/<abi>/`.
3. **Target QEMU**: QEMU 9.2 LTS / 10.x built with Meson cross-files for `arm64-v8a`, `armeabi-v7a`, `x86_64`, and optionally `x86`.
4. **Dependencies**: `glib-2.0`, `pixman`, `libffi`, `libslirp` (separated from QEMU since 7.2), `SDL2`/`SDL3` (display + AAudio sound backend), `libepoxy`/`virglrenderer` (optional 3D acceleration).
5. **SAF File Descriptors**: Android opens `content://` URIs via `ContentResolver.openFileDescriptor(uri, mode)`, passes detached FD integers to native code, and `QemuCommandBuilder` references `/proc/self/fd/<N>`.
6. **Packaging**: Keep `jniLibs.useLegacyPackaging = false` in `app/build.gradle.kts` so Android loads aligned `.so` directly from the APK.

## Wiring the Real Backend

Implement `NativeQemuEngineBridge` in `:core:qemu-engine` (or a new `:native-bridge` Android module), load the matching `libqemu-system-<arch>.so`, and swap `SimulatedQemuEngine()` in `AppContainer.kt` when native libraries are present.
