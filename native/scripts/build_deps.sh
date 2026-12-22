#!/usr/bin/env bash
set -euo pipefail

# Cross-compiles QEMU runtime dependencies (libffi, pixman, libslirp, glib, SDL2)
# for a single Android ABI with 16KB page-size alignment.
# Usage: ./build_deps.sh <arm64-v8a|armeabi-v7a|x86_64|x86>

ABI="${1:-arm64-v8a}"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
NATIVE_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"
source "${SCRIPT_DIR}/versions.env"

OUT_ROOT="${NATIVE_ROOT}/out"
SRC_DIR="${OUT_ROOT}/src"
BUILD_DIR="${OUT_ROOT}/build/${ABI}"
PREFIX_DIR="${OUT_ROOT}/prefix/${ABI}"
CROSS_FILE="${BUILD_DIR}/android-${ABI}.meson"
JOBS="${JOBS:-$(nproc)}"

mkdir -p "${SRC_DIR}" "${BUILD_DIR}" "${PREFIX_DIR}"
"${SCRIPT_DIR}/generate_meson_cross.sh" "${ABI}" "${CROSS_FILE}" "${PREFIX_DIR}"

NDK_ROOT="${ANDROID_NDK_HOME:-${ANDROID_HOME:-/opt/android-sdk}/ndk/${NDK_VERSION}}"
TOOLCHAIN="${NDK_ROOT}/toolchains/llvm/prebuilt/linux-x86_64"

case "${ABI}" in
  arm64-v8a)   TRIPLE="aarch64-linux-android"; API_TRIPLE="aarch64-linux-android${ANDROID_API}" ;;
  armeabi-v7a) TRIPLE="arm-linux-androideabi"; API_TRIPLE="armv7a-linux-androideabi${ANDROID_API}" ;;
  x86_64)      TRIPLE="x86_64-linux-android";  API_TRIPLE="x86_64-linux-android${ANDROID_API}" ;;
  x86)         TRIPLE="i686-linux-android";    API_TRIPLE="i686-linux-android${ANDROID_API}" ;;
  *) echo "Unsupported ABI: ${ABI}" >&2; exit 1 ;;
esac

export CC="${TOOLCHAIN}/bin/${API_TRIPLE}-clang"
export CXX="${TOOLCHAIN}/bin/${API_TRIPLE}-clang++"
export AR="${TOOLCHAIN}/bin/llvm-ar"
export RANLIB="${TOOLCHAIN}/bin/llvm-ranlib"
export STRIP="${TOOLCHAIN}/bin/llvm-strip"
export CFLAGS="${COMMON_CFLAGS} -I${PREFIX_DIR}/include"
export LDFLAGS="-L${PREFIX_DIR}/lib ${PAGE_SIZE_LDFLAGS}"
export PKG_CONFIG_LIBDIR="${PREFIX_DIR}/lib/pkgconfig"

fetch_extract() {
  local name="$1" url="$2" archive="${SRC_DIR}/$(basename "$2")"
  if [[ ! -d "${SRC_DIR}/${name}" ]]; then
    echo ">>> Fetching ${name}..."
    curl -fSL "${url}" -o "${archive}"
    mkdir -p "${SRC_DIR}/${name}"
    tar -xf "${archive}" -C "${SRC_DIR}/${name}" --strip-components=1
  fi
}

# 1. libffi
fetch_extract "libffi-${LIBFFI_VERSION}" \
  "https://github.com/libffi/libffi/releases/download/v${LIBFFI_VERSION}/libffi-${LIBFFI_VERSION}.tar.gz"
if [[ ! -f "${PREFIX_DIR}/lib/pkgconfig/libffi.pc" ]]; then
  echo ">>> Building libffi (${ABI})..."
  mkdir -p "${BUILD_DIR}/libffi"
  pushd "${BUILD_DIR}/libffi" >/dev/null
  "${SRC_DIR}/libffi-${LIBFFI_VERSION}/configure" \
    --host="${TRIPLE}" --prefix="${PREFIX_DIR}" --enable-shared --disable-static --disable-docs
  make -j"${JOBS}"
  make install
  popd >/dev/null
fi

# 2. pixman
fetch_extract "pixman-${PIXMAN_VERSION}" \
  "https://www.cairographics.org/releases/pixman-${PIXMAN_VERSION}.tar.gz"
if [[ ! -f "${PREFIX_DIR}/lib/pkgconfig/pixman-1.pc" ]]; then
  echo ">>> Building pixman (${ABI})..."
  meson setup "${BUILD_DIR}/pixman" "${SRC_DIR}/pixman-${PIXMAN_VERSION}" \
    --cross-file="${CROSS_FILE}" --prefix="${PREFIX_DIR}" \
    --buildtype=release -Ddefault_library=shared -Dtests=disabled -Ddemos=disabled
  ninja -C "${BUILD_DIR}/pixman" -j"${JOBS}" install
fi

# 3. libslirp (user-mode NAT networking)
fetch_extract "libslirp-${LIBSLIRP_VERSION}" \
  "https://gitlab.freedesktop.org/slirp/libslirp/-/archive/v${LIBSLIRP_VERSION}/libslirp-v${LIBSLIRP_VERSION}.tar.gz"

# 4. GLib (required by both libslirp and QEMU)
GLIB_MAJOR_MINOR="${GLIB_VERSION%.*}"
fetch_extract "glib-${GLIB_VERSION}" \
  "https://download.gnome.org/sources/glib/${GLIB_MAJOR_MINOR}/glib-${GLIB_VERSION}.tar.xz"
if [[ ! -f "${PREFIX_DIR}/lib/pkgconfig/glib-2.0.pc" ]]; then
  echo ">>> Building GLib (${ABI})..."
  meson setup "${BUILD_DIR}/glib" "${SRC_DIR}/glib-${GLIB_VERSION}" \
    --cross-file="${CROSS_FILE}" --prefix="${PREFIX_DIR}" \
    --buildtype=release -Ddefault_library=shared -Dtests=false -Dselinux=disabled -Dlibmount=disabled \
    -Dman-pages=disabled -Dintrospection=disabled
  ninja -C "${BUILD_DIR}/glib" -j"${JOBS}" install
fi

if [[ ! -f "${PREFIX_DIR}/lib/pkgconfig/slirp.pc" ]]; then
  echo ">>> Building libslirp (${ABI})..."
  meson setup "${BUILD_DIR}/libslirp" "${SRC_DIR}/libslirp-${LIBSLIRP_VERSION}" \
    --cross-file="${CROSS_FILE}" --prefix="${PREFIX_DIR}" \
    --buildtype=release -Ddefault_library=shared
  ninja -C "${BUILD_DIR}/libslirp" -j"${JOBS}" install
fi

# 5. SDL2 (Android Surface + AAudio backend)
fetch_extract "SDL2-${SDL2_VERSION}" \
  "https://github.com/libsdl-org/SDL/releases/download/release-${SDL2_VERSION}/SDL2-${SDL2_VERSION}.tar.gz"
if [[ ! -f "${PREFIX_DIR}/lib/pkgconfig/sdl2.pc" ]]; then
  echo ">>> Building SDL2 (${ABI})..."
  cmake -S "${SRC_DIR}/SDL2-${SDL2_VERSION}" -B "${BUILD_DIR}/sdl2" -G Ninja \
    -DCMAKE_TOOLCHAIN_FILE="${NDK_ROOT}/build/cmake/android.toolchain.cmake" \
    -DANDROID_ABI="${ABI}" \
    -DANDROID_PLATFORM="android-${ANDROID_API}" \
    -DCMAKE_INSTALL_PREFIX="${PREFIX_DIR}" \
    -DCMAKE_SHARED_LINKER_FLAGS="${PAGE_SIZE_LDFLAGS}" \
    -DCMAKE_BUILD_TYPE=Release \
    -DSDL_SHARED=ON -DSDL_STATIC=OFF -DSDL_TEST=OFF
  cmake --build "${BUILD_DIR}/sdl2" --parallel "${JOBS}"
  cmake --install "${BUILD_DIR}/sdl2"
fi

echo ">>> Dependencies built successfully for ${ABI} in ${PREFIX_DIR}"
