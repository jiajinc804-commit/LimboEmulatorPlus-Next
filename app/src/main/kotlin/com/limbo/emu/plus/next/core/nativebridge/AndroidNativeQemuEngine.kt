package com.limbo.emu.plus.next.core.nativebridge

import android.content.Context
import com.limbo.emu.plus.next.core.model.EngineTelemetry
import com.limbo.emu.plus.next.core.model.MachineConfig
import com.limbo.emu.plus.next.core.model.VmStatus
import com.limbo.emu.plus.next.core.qemu.QemuCommandBuilder
import com.limbo.emu.plus.next.core.qemu.QemuEngine
import com.limbo.emu.plus.next.core.qemu.QmpProtocol
import com.limbo.emu.plus.next.core.qemu.SimulatedQemuEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

/**
 * Production Android [QemuEngine] implementation backed by [NativeQemuBridge],
 * [SafFdManager], and [QmpSocketClient].
 *
 * When the cross-compiled `libqemu-system-*.so` for the requested guest architecture
 * is not bundled in `jniLibs/<abi>/`, it transparently delegates to [SimulatedQemuEngine]
 * so the app remains fully usable during Phase 2 development.
 */
class AndroidNativeQemuEngine(
    private val context: Context,
    private val fallback: SimulatedQemuEngine = SimulatedQemuEngine(),
) : QemuEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val safFdManager = SafFdManager(context)
    private var qmpClient: QmpSocketClient? = null
    private var usingFallback = true

    private val _telemetry = MutableStateFlow(EngineTelemetry())
    override val telemetry: StateFlow<EngineTelemetry> = _telemetry.asStateFlow()

    private val _consoleLogs = MutableStateFlow<List<String>>(emptyList())
    override val consoleLogs: StateFlow<List<String>> = _consoleLogs.asStateFlow()

    private var bridgeHeaderLogs: List<String> = emptyList()

    init {
        scope.launch {
            fallback.telemetry.collect { state ->
                if (usingFallback) {
                    _telemetry.value = state
                }
            }
        }
        scope.launch {
            fallback.consoleLogs.collect { logs ->
                if (usingFallback) {
                    _consoleLogs.value = bridgeHeaderLogs + logs
                }
            }
        }
    }

    val bridgeVersion: String
        get() = NativeQemuBridge.getVersionSafe()

    val hostPageSize: Int
        get() = NativeQemuBridge.getHostPageSizeSafe()

    override suspend fun start(config: MachineConfig): Result<Unit> {
        val archLibAvailable = NativeQemuBridge.isLibraryAvailableSafe(config.arch.qemuBinary)
        if (!archLibAvailable) {
            usingFallback = true
            bridgeHeaderLogs = listOf(
                "[BRIDGE] ${NativeQemuBridge.getVersionSafe()}",
                "[BRIDGE] '${config.arch.qemuBinary}' native .so not bundled — using SimulatedQemuEngine fallback.",
            )
            return fallback.start(config)
        }

        usingFallback = false
        val qmpSocketFile = File(context.cacheDir, "qmp-${config.id.take(8)}.sock").apply {
            if (exists()) delete()
        }
        val fdMap = safFdManager.openDrives(config.drives)
        fdMap.values.forEach { fd ->
            val ok = NativeQemuBridge.validateFdSafe(fd)
            if (!ok) appendLog("[SAF] WARNING: fd=$fd failed validation.")
        }

        val args = QemuCommandBuilder.buildArgs(
            config = config,
            qmpSocketPath = qmpSocketFile.absolutePath,
            fdResolver = { uri -> fdMap[uri] },
        )
        val cmdLine = QemuCommandBuilder.formatCommandLine(args)
        _consoleLogs.value = listOf(
            "[BRIDGE] ${NativeQemuBridge.getVersionSafe()} (pageSize=${hostPageSize})",
            "[SAF] Opened ${fdMap.size} content:// drive descriptor(s).",
            "[EXEC] $cmdLine",
        )
        _telemetry.value = EngineTelemetry(
            status = VmStatus.STARTING,
            backendName = config.displayBackend.name,
            activeArch = config.arch,
            generatedCommand = cmdLine,
            qmpConnected = false,
            isSimulatedBackend = false,
        )

        val rc = NativeQemuBridge.startNative(args.toTypedArray())
        if (rc != 0) {
            safFdManager.close()
            appendLog("[BRIDGE] Failed to start native QEMU (rc=$rc). Falling back to preview mode.")
            usingFallback = true
            val fb = fallback.start(config)
            _telemetry.value = fallback.telemetry.value
            return fb
        }

        var qmpOk = false
        if (config.enableQmp) {
            val client = QmpSocketClient(qmpSocketFile.absolutePath)
            client.connect()
                .onSuccess { greeting ->
                    qmpClient = client
                    qmpOk = true
                    appendLog("[QMP] Connected: $greeting")
                }
                .onFailure { err ->
                    appendLog("[QMP] Connection skipped/failed: ${err.message}")
                }
        }

        _telemetry.update {
            it.copy(
                status = VmStatus.RUNNING,
                qmpConnected = qmpOk,
                isSimulatedBackend = false,
            )
        }
        return Result.success(Unit)
    }

    override suspend fun pause(): Result<Unit> =
        if (usingFallback) {
            fallback.pause().also { syncFromFallback() }
        } else {
            executeQmp(QmpProtocol.pause()).map {
                _telemetry.update { state -> state.copy(status = VmStatus.PAUSED) }
            }
        }

    override suspend fun resume(): Result<Unit> =
        if (usingFallback) {
            fallback.resume().also { syncFromFallback() }
        } else {
            executeQmp(QmpProtocol.resume()).map {
                _telemetry.update { state -> state.copy(status = VmStatus.RUNNING) }
            }
        }

    override suspend fun reset(): Result<Unit> =
        if (usingFallback) {
            fallback.reset().also { syncFromFallback() }
        } else {
            executeQmp(QmpProtocol.reset()).map { Unit }
        }

    override suspend fun stop(): Result<Unit> {
        if (usingFallback) {
            return fallback.stop().also { syncFromFallback() }
        }
        runCatching { qmpClient?.sendCommand(QmpProtocol.quit()) }
        qmpClient?.close()
        qmpClient = null
        NativeQemuBridge.stopNative()
        safFdManager.close()
        _telemetry.update { it.copy(status = VmStatus.STOPPED, qmpConnected = false) }
        appendLog("[BRIDGE] Native QEMU session closed.")
        return Result.success(Unit)
    }

    override suspend fun sendKey(qemuKeyCode: String): Result<String> =
        if (usingFallback) {
            fallback.sendKey(qemuKeyCode).also { syncFromFallback() }
        } else {
            val codes = if (qemuKeyCode == "ctrl-alt-delete") listOf("ctrl", "alt", "delete") else listOf(qemuKeyCode)
            executeQmp(QmpProtocol.sendKey(codes))
        }

    override suspend fun sendMouseMove(dx: Float, dy: Float, isAbsolute: Boolean): Result<Unit> =
        if (usingFallback) fallback.sendMouseMove(dx, dy, isAbsolute) else Result.success(Unit)

    override suspend fun sendMouseClick(button: Int): Result<Unit> =
        if (usingFallback) fallback.sendMouseClick(button).also { syncFromFallback() } else Result.success(Unit)

    override suspend fun executeQmp(jsonCommand: String): Result<String> {
        if (usingFallback) {
            return fallback.executeQmp(jsonCommand).also { syncFromFallback() }
        }
        val client = qmpClient ?: return Result.failure(IllegalStateException("QMP not connected"))
        appendLog("[QMP] -> $jsonCommand")
        return client.sendCommand(jsonCommand).onSuccess { resp ->
            appendLog("[QMP] <- $resp")
        }
    }

    private fun syncFromFallback() {
        _telemetry.value = fallback.telemetry.value
        _consoleLogs.value = fallback.consoleLogs.value
    }

    private fun appendLog(line: String) {
        _consoleLogs.update { (it + line).takeLast(200) }
    }
}
