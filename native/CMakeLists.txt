cmake_minimum_required(VERSION 3.22.1)
project(limbo_next_bridge LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

# Android 15 / 16 16KB page-size alignment requirement
add_link_options(-Wl,-z,max-page-size=16384)

# Placeholder target for Phase 2 JNI integration with cross-compiled libqemu-system-*.so
# See docs/QEMU_NATIVE_MIGRATION.md for full Meson/NDK r27+ build instructions.
message(STATUS "limbo_next_bridge skeleton configured with 16KB page size alignment.")
