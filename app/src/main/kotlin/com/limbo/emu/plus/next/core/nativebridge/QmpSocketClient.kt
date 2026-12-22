package com.limbo.emu.plus.next.core.nativebridge

import android.net.LocalSocket
import android.net.LocalSocketAddress
import com.limbo.emu.plus.next.core.qemu.QmpProtocol
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.Closeable
import java.io.InputStreamReader
import java.io.OutputStreamWriter

/**
 * Lightweight Unix domain socket client for QEMU's QMP (QEMU Machine Protocol).
 */
class QmpSocketClient(private val socketPath: String) : Closeable {

    private var socket: LocalSocket? = null
    private var reader: BufferedReader? = null
    private var writer: BufferedWriter? = null

    val isConnected: Boolean
        get() = socket?.isConnected == true

    suspend fun connect(maxAttempts: Int = 15, delayMs: Long = 200L): Result<String> =
        withContext(Dispatchers.IO) {
            var lastError: Throwable? = null
            repeat(maxAttempts) {
                try {
                    val s = LocalSocket()
                    s.connect(LocalSocketAddress(socketPath, LocalSocketAddress.Namespace.FILESYSTEM))
                    s.soTimeout = 4_000
                    val r = BufferedReader(InputStreamReader(s.inputStream))
                    val w = BufferedWriter(OutputStreamWriter(s.outputStream))
                    val greeting = r.readLine().orEmpty()
                    w.write(QmpProtocol.capabilities())
                    w.newLine()
                    w.flush()
                    val capsReply = r.readLine().orEmpty()
                    socket = s
                    reader = r
                    writer = w
                    return@withContext Result.success(
                        if (greeting.isNotBlank()) greeting else capsReply,
                    )
                } catch (t: Throwable) {
                    lastError = t
                    close()
                    delay(delayMs)
                }
            }
            Result.failure(lastError ?: IllegalStateException("Unable to connect QMP socket at $socketPath"))
        }

    suspend fun sendCommand(jsonCommand: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val w = writer ?: error("QMP socket not connected")
            val r = reader ?: error("QMP socket not connected")
            w.write(jsonCommand.trim())
            w.newLine()
            w.flush()
            // Skip asynchronous event frames until a return/error response line arrives.
            var line = r.readLine()
            while (line != null && line.contains("\"event\"") && !line.contains("\"return\"") && !line.contains("\"error\"")) {
                line = r.readLine()
            }
            line ?: """{"error": {"desc": "EOF"}}"""
        }
    }

    override fun close() {
        runCatching { reader?.close() }
        runCatching { writer?.close() }
        runCatching { socket?.close() }
        reader = null
        writer = null
        socket = null
    }
}
