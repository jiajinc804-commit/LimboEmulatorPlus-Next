# Native Layer (Phase 2)

This directory contains the **real NDK r27+ CMake bridge** (`liblimbo_next_bridge.so`) and the reproducible **Meson/CMake cross-compilation scripts** for QEMU 9.x LTS on Android with **16KB page-size ELF alignment**.

## Structure

- `CMakeLists.txt` — builds `liblimbo_next_bridge.so` with `-Wl,-z,max-page-size=16384` and `-Wl,-z,common-page-size=16384`.
- `src/limbo_next_jni.cpp` — JNI bridge supporting dynamic `dlopen()` of `libqemu-system-*.so`, runtime page-size inspection, and SAF FD validation (`fcntl`).
- `scripts/versions.env` — pinned versions (NDK `27.3.13750724`, QEMU `9.2.2`, GLib, Pixman, libffi, libslirp, SDL2).
- `scripts/generate_meson_cross.sh` — generates Meson cross-files for `arm64-v8a`, `armeabi-v7a`, `x86_64`, and `x86`.
- `scripts/build_deps.sh` — cross-compiles `libffi`, `pixman`, `glib`, `libslirp`, and `SDL2`.
- `scripts/build_qemu.sh` — cross-compiles QEMU and stages aligned libraries into `app/src/main/jniLibs/<abi>/`.
- `scripts/verify_16kb_alignment.sh` — checks every `.so` has `PT_LOAD` alignment `>= 0x4000` (16KB).
- `docker/Dockerfile` — reproducible Ubuntu 24.04 build container.

## Quickstart (Cross-compile QEMU)

```bash
# Local with NDK r27.3 + Meson + Ninja installed:
./native/scripts/build_qemu.sh arm64-v8a

# Or via Docker:
docker build -f native/docker/Dockerfile -t limbo-next-ndk .
docker run --rm -v "$PWD:/workspace" limbo-next-ndk /workspace/native/scripts/build_qemu.sh arm64-v8a
```

Once `libqemu-system-*.so` libraries are staged under `app/src/main/jniLibs/<abi>/`, the app automatically switches from `SimulatedQemuEngine` to `AndroidNativeQemuEngine`.
