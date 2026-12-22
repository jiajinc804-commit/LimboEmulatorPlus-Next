#!/usr/bin/env bash
set -euo pipefail

# Verifies that all ELF shared objects in the given directory have LOAD segment alignment >= 16384 (0x4000)
# as required by Android 15 / 16 16KB page-size devices.
# Usage: ./verify_16kb_alignment.sh <dir_with_so_files>

TARGET_DIR="${1:?Usage: $0 <directory>}"
READELF_BIN="$(command -v llvm-readelf || command -v readelf || true)"

if [[ -z "${READELF_BIN}" ]]; then
  echo "ERROR: Neither llvm-readelf nor readelf found in PATH." >&2
  exit 1
fi

FAIL=0
COUNT=0

while IFS= read -r -d '' file; do
  COUNT=$((COUNT + 1))
  BAD_ALIGN="$("${READELF_BIN}" -lW "${file}" | awk '/LOAD/ { align = $NF; if (strtonum(align) < 16384) print align }')"
  if [[ -n "${BAD_ALIGN}" ]]; then
    echo "FAIL [16KB]: ${file} has LOAD segment alignment < 0x4000: ${BAD_ALIGN}"
    FAIL=1
  else
    echo "PASS [16KB]: ${file}"
  fi
done < <(find "${TARGET_DIR}" -type f -name '*.so' -print0)

if [[ "${COUNT}" -eq 0 ]]; then
  echo "WARN: No .so files found in ${TARGET_DIR}"
  exit 0
fi

if [[ "${FAIL}" -ne 0 ]]; then
  echo "ERROR: One or more shared libraries failed 16KB page-size alignment check!" >&2
  exit 1
fi

echo "SUCCESS: All ${COUNT} shared libraries satisfy 16KB page-size alignment."
