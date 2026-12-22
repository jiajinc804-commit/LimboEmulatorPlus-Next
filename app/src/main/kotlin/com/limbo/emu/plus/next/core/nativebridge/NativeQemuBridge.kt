package com.limbo.emu.plus.next.core.nativebridge

/**
 * Kotlin JNI entry point backed by `liblimbo_next_bridge.so` (16KB page-size aligned).
 * Fails safely if the native library cannot be loaded on a host/test environment.
 */
object NativeQemuBridge {

    val isBridgeLoaded: Boolean = runCatching {
        System.loadLibrary("limbo_next_bridge")
    }.isSuccess

    fun getVersionSafe(): String = if (isBridgeLoaded) {
        runCatching { nativeGetVersion() }.getOrElse { "bridge-error: ${it.message}" }
    } else {
        "bridge-unavailable"
    }

    fun getHostPageSizeSafe(): Int = if (isBridgeLoaded) {
        runCatching { nativeGetHostPageSize() }.getOrDefault(0)
    } else {
        0
    }

    fun isLibraryAvailableSafe(archBinary: String): Boolean = if (isBridgeLoaded) {
        runCatching { nativeIsLibraryAvailable(archBinary) }.getOrDefault(false)
    } else {
        false
    }

    fun validateFdSafe(fd: Int): Boolean = if (isBridgeLoaded) {
        runCatching { nativeValidateFd(fd) }.getOrDefault(false)
    } else {
        false
    }

    fun isRunningSafe(): Boolean = if (isBridgeLoaded) {
        runCatching { nativeIsRunning() }.getOrDefault(false)
    } else {
        false
    }

    fun startNative(args: Array<String>): Int = if (isBridgeLoaded) {
        nativeStart(args)
    } else {
        ERR_BRIDGE_UNAVAILABLE
    }

    fun stopNative(): Int = if (isBridgeLoaded) {
        nativeStop()
    } else {
        0
    }

    private external fun nativeGetVersion(): String
    private external fun nativeGetHostPageSize(): Int
    private external fun nativeIsLibraryAvailable(archBinary: String): Boolean
    private external fun nativeValidateFd(fd: Int): Boolean
    private external fun nativeIsRunning(): Boolean
    private external fun nativeStart(args: Array<String>): Int
    private external fun nativeStop(): Int

    const val ERR_BRIDGE_UNAVAILABLE = -1
    const val ERR_LIBRARY_NOT_FOUND = -2
    const val ERR_SYMBOL_MISSING = -3
    const val ERR_ALREADY_RUNNING = -4
}
