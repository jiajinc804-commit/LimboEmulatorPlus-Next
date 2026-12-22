#!/usr/bin/env bash
set -euo pipefail

# Cross-compiles QEMU 9.x LTS for Android with 16KB page-size alignment and stages
# shared libraries into app/src/main/jniLibs/<abi>/ (or custom STAGE_DIR).
# Usage: ./build_qemu.sh [arm64-v8a|armeabi-v7a|x86_64|x86]

ABI="${1:-arm64-v8a}"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
NATIVE_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"
REPO_ROOT="$(cd "${NATIVE_ROOT}/.." && pwd)"
source "${SCRIPT_DIR}/versions.env"

OUT_ROOT="${NATIVE_ROOT}/out"
SRC_DIR="${OUT_ROOT}/src"
BUILD_DIR="${OUT_ROOT}/build/${ABI}"
PREFIX_DIR="${OUT_ROOT}/prefix/${ABI}"
STAGE_DIR="${STAGE_DIR:-${REPO_ROOT}/app/src/main/jniLibs/${ABI}}"
CROSS_FILE="${BUILD_DIR}/android-${ABI}.meson"
JOBS="${JOBS:-$(nproc)}"

# Build dependencies first if missing
if [[ ! -f "${PREFIX_DIR}/lib/pkgconfig/slirp.pc" ]]; then
  "${SCRIPT_DIR}/build_deps.sh" "${ABI}"
fi

QEMU_SRC="${SRC_DIR}/qemu-${QEMU_VERSION}"
if [[ ! -d "${QEMU_SRC}" ]]; then
  mkdir -p "${SRC_DIR}"
  echo ">>> Downloading QEMU ${QEMU_VERSION}..."
  curl -fSL "https://download.qemu.org/qemu-${QEMU_VERSION}.tar.xz" -o "${SRC_DIR}/qemu-${QEMU_VERSION}.tar.xz"
  mkdir -p "${QEMU_SRC}"
  tar -xf "${SRC_DIR}/qemu-${QEMU_VERSION}.tar.xz" -C "${QEMU_SRC}" --strip-components=1
fi

export PKG_CONFIG_LIBDIR="${PREFIX_DIR}/lib/pkgconfig"

mkdir -p "${BUILD_DIR}/qemu"
pushd "${BUILD_DIR}/qemu" >/dev/null

echo ">>> Configuring QEMU ${QEMU_VERSION} for ${ABI} (targets: ${QEMU_TARGETS})..."
"${QEMU_SRC}/configure" \
  --cross-prefix="" \
  --target-list="${QEMU_TARGETS}" \
  --prefix="${PREFIX_DIR}" \
  --extra-cflags="${COMMON_CFLAGS} -I${PREFIX_DIR}/include" \
  --extra-ldflags="-L${PREFIX_DIR}/lib ${PAGE_SIZE_LDFLAGS}" \
  --enable-tcg \
  --enable-slirp \
  --enable-sdl \
  --enable-tools \
  --disable-docs \
  --disable-guest-agent \
  --disable-gtk \
  --disable-spice \
  --disable-curses \
  --disable-libusb \
  --disable-usb-redir \
  --disable-werror

echo ">>> Building QEMU (${ABI})..."
ninja -j"${JOBS}"

mkdir -p "${STAGE_DIR}"
echo ">>> Staging runtime shared libraries to ${STAGE_DIR}..."
find "${PREFIX_DIR}/lib" -maxdepth 1 -name '*.so*' -exec cp -L {} "${STAGE_DIR}/" \;
# Stage any produced qemu-system-* targets (when built as PIE shared modules)
find "${BUILD_DIR}/qemu" -maxdepth 2 -type f -name 'qemu-system-*' -exec cp {} "${STAGE_DIR}/" \; || true
cp -f "${BUILD_DIR}/qemu/qemu-img" "${STAGE_DIR}/qemu-img" 2>/dev/null || true

popd >/dev/null

echo ">>> Verifying 16KB ELF LOAD alignment..."
"${SCRIPT_DIR}/verify_16kb_alignment.sh" "${STAGE_DIR}"
echo ">>> Done building QEMU ${QEMU_VERSION} for ${ABI}."
