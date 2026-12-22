# Native Layer (Phase 2)

This directory holds the CMake skeleton for the next-generation native QEMU bridge.
The app currently builds and runs with `SimulatedQemuEngine` so UI, storage, QMP,
and control workflows can be developed and tested immediately.

See [../docs/QEMU_NATIVE_MIGRATION.md](../docs/QEMU_NATIVE_MIGRATION.md) for the
full QEMU 9.x/10.x + NDK r27+ + 16KB page-size compilation plan.
