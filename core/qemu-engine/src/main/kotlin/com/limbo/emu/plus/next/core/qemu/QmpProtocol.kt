package com.limbo.emu.plus.next.core.qemu

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Type-safe QMP (QEMU Machine Protocol) JSON-RPC message builder.
 */
object QmpProtocol {

    fun capabilities(): String = buildJsonObject {
        put("execute", "qmp_capabilities")
    }.toString()

    fun queryStatus(): String = buildJsonObject {
        put("execute", "query-status")
    }.toString()

    fun pause(): String = buildJsonObject {
        put("execute", "stop")
    }.toString()

    fun resume(): String = buildJsonObject {
        put("execute", "cont")
    }.toString()

    fun reset(): String = buildJsonObject {
        put("execute", "system_reset")
    }.toString()

    fun powerDown(): String = buildJsonObject {
        put("execute", "system_powerdown")
    }.toString()

    fun quit(): String = buildJsonObject {
        put("execute", "quit")
    }.toString()

    fun sendKey(qcodes: List<String>, holdTimeMs: Int = 60): String = buildJsonObject {
        put("execute", "send-key")
        put("arguments", buildJsonObject {
            put("hold-time", holdTimeMs)
            put("keys", buildJsonArray {
                qcodes.forEach { code ->
                    add(buildJsonObject {
                        put("type", "qcode")
                        put("data", code)
                    })
                }
            })
        })
    }.toString()

    fun humanMonitorCommand(commandLine: String): String = buildJsonObject {
        put("execute", "human-monitor-command")
        put("arguments", buildJsonObject {
            put("command-line", commandLine)
        })
    }.toString()

    fun saveSnapshot(tag: String): String =
        humanMonitorCommand("savevm ${sanitizeTag(tag)}")

    fun loadSnapshot(tag: String): String =
        humanMonitorCommand("loadvm ${sanitizeTag(tag)}")

    fun deleteSnapshot(tag: String): String =
        humanMonitorCommand("delvm ${sanitizeTag(tag)}")

    private fun sanitizeTag(tag: String): String =
        tag.trim().replace(Regex("[^a-zA-Z0-9._-]"), "_")
}

/**
 * Helper to plan `qemu-img` operations for disk creation, resizing, and snapshots.
 */
object Qcow2Planner {

    fun buildCreateArgs(
        outputPath: String,
        sizeGb: Int,
        format: String = "qcow2",
        preallocateMetadata: Boolean = false,
    ): List<String> = buildList {
        add("qemu-img")
        add("create")
        add("-f")
        add(format)
        if (format == "qcow2" && preallocateMetadata) {
            add("-o")
            add("preallocation=metadata")
        }
        add(outputPath)
        add("${sizeGb.coerceIn(1, 2048)}G")
    }

    fun buildResizeArgs(imagePath: String, newSizeGb: Int): List<String> = listOf(
        "qemu-img",
        "resize",
        imagePath,
        "${newSizeGb.coerceIn(1, 4096)}G",
    )

    fun buildSnapshotArgs(action: String, imagePath: String, tag: String): List<String> = listOf(
        "qemu-img",
        "snapshot",
        when (action) {
            "create" -> "-c"
            "apply" -> "-a"
            "delete" -> "-d"
            else -> "-l"
        },
        tag.trim().replace(Regex("[^a-zA-Z0-9._-]"), "_"),
        imagePath,
    )

    /**
     * Standard partitioned qcow2 template sizes inherited from LimboEmulatorPlus legacy support.
     */
    val partitionedTemplateSizesGb: List<Int> = listOf(1, 2, 4, 10, 20, 32, 64, 128, 256, 512)
}
