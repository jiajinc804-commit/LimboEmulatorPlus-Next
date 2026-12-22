package com.limbo.emu.plus.next.core.qemu

import com.limbo.emu.plus.next.core.model.EngineTelemetry
import com.limbo.emu.plus.next.core.model.MachineConfig
import com.limbo.emu.plus.next.core.model.VmStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Abstraction over the underlying QEMU execution backend.
 * Implementations can be swapped cleanly between [SimulatedQemuEngine] (used before native
 * cross-compiled `libqemu-system-*.so` binaries are bundled) and a real JNI/NDK backend.
 */
interface QemuEngine {
    val telemetry: StateFlow<EngineTelemetry>
    val consoleLogs: StateFlow<List<String>>

    suspend fun start(config: MachineConfig): Result<Unit>
    suspend fun pause(): Result<Unit>
    suspend fun resume(): Result<Unit>
    suspend fun reset(): Result<Unit>
    suspend fun stop(): Result<Unit>
    suspend fun sendKey(qemuKeyCode: String): Result<String>
    suspend fun sendMouseMove(dx: Float, dy: Float, isAbsolute: Boolean): Result<Unit>
    suspend fun sendMouseClick(button: Int): Result<Unit>
    suspend fun executeQmp(jsonCommand: String): Result<String>
}

/**
 * JNI contract for the next-generation 16KB page-size compatible native QEMU library.
 */
interface NativeQemuEngineBridge {
    fun isLibraryLoaded(archBinary: String): Boolean
    fun nativeStart(args: Array<String>, qmpSocketPath: String): Int
    fun nativeSendQmp(jsonCommand: String): String
    fun nativeStop(): Int
    fun nativeGetVersion(): String
}

/**
 * Interactive preview engine that exercises the full VM Console, QMP protocol,
 * telemetry dashboard, and control overlay without requiring bundled native `.so` files.
 */
class SimulatedQemuEngine : QemuEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var tickerJob: Job? = null
    private var activeConfig: MachineConfig? = null

    private val _telemetry = MutableStateFlow(EngineTelemetry())
    override val telemetry: StateFlow<EngineTelemetry> = _telemetry.asStateFlow()

    private val _consoleLogs = MutableStateFlow<List<String>>(emptyList())
    override val consoleLogs: StateFlow<List<String>> = _consoleLogs.asStateFlow()

    override suspend fun start(config: MachineConfig): Result<Unit> {
        tickerJob?.cancel()
        activeConfig = config

        val qmpPath = "/data/user/0/com.limbo.emu.plus.next/cache/qmp-${config.id.take(8)}.sock"
        val args = QemuCommandBuilder.buildArgs(config, qmpSocketPath = qmpPath)
        val cmdLine = QemuCommandBuilder.formatCommandLine(args)

        _consoleLogs.value = listOf(
            "[ENGINE] SimulatedQemuEngine active (native libqemu not yet bundled in this build).",
            "[EXEC] $cmdLine",
            "[QEMU] Initializing ${config.arch.displayName} machine '${config.machineType}' (${config.cpuCores} cores, ${config.memoryMb} MiB)...",
        )
        _telemetry.value = EngineTelemetry(
            status = VmStatus.STARTING,
            backendName = config.displayBackend.name,
            activeArch = config.arch,
            generatedCommand = cmdLine,
            qmpConnected = false,
            isSimulatedBackend = true,
        )

        delay(450)
        appendLog("[QMP] Connected on $qmpPath -> ${QmpProtocol.capabilities()}")
        appendLog("[BIOS] SeaBIOS / OpenBIOS / UEFI stub initialized for ${config.arch.family.label}.")
        appendLog("[BOOT] Boot order '${config.bootDevice.orderCode}' ready. Waiting for guest media or user input.")

        _telemetry.update {
            it.copy(
                status = VmStatus.RUNNING,
                fps = 59.4f,
                guestCpuPercent = 18.2f,
                hostRamUsedMb = (config.memoryMb * 0.42f).roundToInt().coerceAtLeast(128),
                uptimeSeconds = 0L,
                qmpConnected = config.enableQmp,
            )
        }

        startTelemetryLoop(config)
        return Result.success(Unit)
    }

    override suspend fun pause(): Result<Unit> {
        if (_telemetry.value.status != VmStatus.RUNNING) return Result.success(Unit)
        appendLog("[QMP] -> ${QmpProtocol.pause()}")
        appendLog("[QMP] <- {\"return\": {}} (VM paused)")
        _telemetry.update { it.copy(status = VmStatus.PAUSED, fps = 0f, guestCpuPercent = 0f) }
        return Result.success(Unit)
    }

    override suspend fun resume(): Result<Unit> {
        if (_telemetry.value.status != VmStatus.PAUSED) return Result.success(Unit)
        appendLog("[QMP] -> ${QmpProtocol.resume()}")
        appendLog("[QMP] <- {\"return\": {}} (VM resumed)")
        _telemetry.update { it.copy(status = VmStatus.RUNNING, fps = 58.9f, guestCpuPercent = 21.5f) }
        return Result.success(Unit)
    }

    override suspend fun reset(): Result<Unit> {
        appendLog("[QMP] -> ${QmpProtocol.reset()}")
        appendLog("[BIOS] Guest reset complete.")
        _telemetry.update { it.copy(status = VmStatus.RUNNING, uptimeSeconds = 0L) }
        return Result.success(Unit)
    }

    override suspend fun stop(): Result<Unit> {
        tickerJob?.cancel()
        tickerJob = null
        if (_telemetry.value.status != VmStatus.STOPPED) {
            appendLog("[QMP] -> ${QmpProtocol.quit()}")
            appendLog("[ENGINE] VM terminated cleanly.")
        }
        activeConfig = null
        _telemetry.update {
            EngineTelemetry(
                status = VmStatus.STOPPED,
                backendName = it.backendName,
                generatedCommand = it.generatedCommand,
                isSimulatedBackend = true,
            )
        }
        return Result.success(Unit)
    }

    override suspend fun sendKey(qemuKeyCode: String): Result<String> {
        val codes = if (qemuKeyCode == "ctrl-alt-delete") {
            listOf("ctrl", "alt", "delete")
        } else {
            listOf(qemuKeyCode)
        }
        val payload = QmpProtocol.sendKey(codes)
        appendLog("[INPUT] key -> $payload")
        return Result.success(payload)
    }

    override suspend fun sendMouseMove(dx: Float, dy: Float, isAbsolute: Boolean): Result<Unit> {
        // Avoid flooding the console log on every drag pixel.
        return Result.success(Unit)
    }

    override suspend fun sendMouseClick(button: Int): Result<Unit> {
        val label = when (button) {
            1 -> "LEFT"
            2 -> "MIDDLE"
            3 -> "RIGHT"
            else -> "BTN_$button"
        }
        appendLog("[INPUT] mouse_click ($label)")
        return Result.success(Unit)
    }

    override suspend fun executeQmp(jsonCommand: String): Result<String> {
        appendLog("[QMP] -> $jsonCommand")
        val response = when {
            jsonCommand.contains("query-status") -> {
                val running = _telemetry.value.status == VmStatus.RUNNING
                """{"return": {"running": $running, "singlestep": false, "status": "${if (running) "running" else "paused"}"}}"""
            }
            jsonCommand.contains("savevm") -> """{"return": "snapshot saved (simulated)"}"""
            jsonCommand.contains("loadvm") -> """{"return": "snapshot restored (simulated)"}"""
            else -> """{"return": {}}"""
        }
        appendLog("[QMP] <- $response")
        return Result.success(response)
    }

    private fun startTelemetryLoop(config: MachineConfig) {
        tickerJob = scope.launch {
            while (isActive) {
                delay(1000)
                _telemetry.update { state ->
                    if (state.status == VmStatus.RUNNING) {
                        val jitterFps = (56f + Random.nextFloat() * 4.5f)
                        val jitterCpu = (12f + Random.nextFloat() * 38f)
                        val ram = (config.memoryMb * (0.40f + Random.nextFloat() * 0.14f)).roundToInt()
                        state.copy(
                            fps = (jitterFps * 10).roundToInt() / 10f,
                            guestCpuPercent = (jitterCpu * 10).roundToInt() / 10f,
                            hostRamUsedMb = ram.coerceAtLeast(128),
                            uptimeSeconds = state.uptimeSeconds + 1L,
                        )
                    } else {
                        state
                    }
                }
            }
        }
    }

    private fun appendLog(line: String) {
        _consoleLogs.update { current ->
            (current + line).takeLast(200)
        }
    }
}
