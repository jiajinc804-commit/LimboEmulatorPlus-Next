#!/usr/bin/env bash
set -euo pipefail

# Generates a Meson cross-file for cross-compiling QEMU 9.x / GLib / Pixman / libslirp to Android.
# Usage: ./generate_meson_cross.sh <abi> <output_file> <prefix_dir>

ABI="${1:?Usage: $0 <arm64-v8a|armeabi-v7a|x86_64|x86> <output_file> <prefix_dir>}"
OUT_FILE="${2:?Missing output file}"
PREFIX_DIR="${3:?Missing sysroot/prefix dir}"

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
source "${SCRIPT_DIR}/versions.env"

NDK_ROOT="${ANDROID_NDK_HOME:-${ANDROID_HOME:-/opt/android-sdk}/ndk/${NDK_VERSION}}"
if [[ ! -d "${NDK_ROOT}" ]]; then
  echo "ERROR: Android NDK not found at ${NDK_ROOT}" >&2
  exit 1
fi

HOST_OS="$(uname -s | tr '[:upper:]' '[:lower:]')"
TOOLCHAIN="${NDK_ROOT}/toolchains/llvm/prebuilt/${HOST_OS}-x86_64"

case "${ABI}" in
  arm64-v8a)
    TRIPLE="aarch64-linux-android"
    CLANG_TRIPLE="aarch64-linux-android${ANDROID_API}"
    MESON_CPU_FAMILY="aarch64"
    MESON_CPU="armv8-a"
    ;;
  armeabi-v7a)
    TRIPLE="arm-linux-androideabi"
    CLANG_TRIPLE="armv7a-linux-androideabi${ANDROID_API}"
    MESON_CPU_FAMILY="arm"
    MESON_CPU="armv7-a"
    ;;
  x86_64)
    TRIPLE="x86_64-linux-android"
    CLANG_TRIPLE="x86_64-linux-android${ANDROID_API}"
    MESON_CPU_FAMILY="x86_64"
    MESON_CPU="x86_64"
    ;;
  x86)
    TRIPLE="i686-linux-android"
    CLANG_TRIPLE="i686-linux-android${ANDROID_API}"
    MESON_CPU_FAMILY="x86"
    MESON_CPU="i686"
    ;;
  *)
    echo "ERROR: Unsupported ABI '${ABI}'" >&2
    exit 1
    ;;
esac

mkdir -p "$(dirname "${OUT_FILE}")"

cat > "${OUT_FILE}" <<EOF
[binaries]
c = '${TOOLCHAIN}/bin/${CLANG_TRIPLE}-clang'
cpp = '${TOOLCHAIN}/bin/${CLANG_TRIPLE}-clang++'
ar = '${TOOLCHAIN}/bin/llvm-ar'
strip = '${TOOLCHAIN}/bin/llvm-strip'
ranlib = '${TOOLCHAIN}/bin/llvm-ranlib'
pkg-config = 'pkg-config'

[properties]
sys_root = '${TOOLCHAIN}/sysroot'
pkg_config_libdir = '${PREFIX_DIR}/lib/pkgconfig'
needs_exe_wrapper = true

[built-in options]
c_args = ['-O2', '-fPIC', '-I${PREFIX_DIR}/include', '-D__ANDROID_API__=${ANDROID_API}']
cpp_args = ['-O2', '-fPIC', '-I${PREFIX_DIR}/include', '-D__ANDROID_API__=${ANDROID_API}']
c_link_args = ['-L${PREFIX_DIR}/lib', '-Wl,-z,max-page-size=16384', '-Wl,-z,common-page-size=16384']
cpp_link_args = ['-L${PREFIX_DIR}/lib', '-Wl,-z,max-page-size=16384', '-Wl,-z,common-page-size=16384']

[host_machine]
system = 'android'
cpu_family = '${MESON_CPU_FAMILY}'
cpu = '${MESON_CPU}'
endian = 'little'
EOF

echo "Generated Meson cross-file for ${ABI}: ${OUT_FILE}"
