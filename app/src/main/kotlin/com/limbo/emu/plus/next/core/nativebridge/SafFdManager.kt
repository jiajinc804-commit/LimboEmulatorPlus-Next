package com.limbo.emu.plus.next.core.nativebridge

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.limbo.emu.plus.next.core.model.DriveAttachment
import java.io.Closeable

/**
 * Manages Android Scoped Storage (SAF `content://`) file descriptors for QEMU.
 * Opens each attached drive via `ContentResolver.openFileDescriptor` and keeps the
 * [ParcelFileDescriptor] open for the lifetime of the VM so QEMU can read/write via
 * `/proc/self/fd/<fd>`.
 */
class SafFdManager(private val context: Context) : Closeable {

    private val openDescriptors = linkedMapOf<String, ParcelFileDescriptor>()

    /**
     * Opens all SAF drives in [drives] and returns a URI -> numeric FD map suitable
     * for passing into `QemuCommandBuilder.buildArgs(..., fdResolver = ...)`.
     */
    @Synchronized
    fun openDrives(drives: List<DriveAttachment>): Map<String, Int> {
        val result = mutableMapOf<String, Int>()
        drives.forEach { drive ->
            if (!drive.isSafUri && !drive.uriOrPath.startsWith("content://")) {
                return@forEach
            }
            val existing = openDescriptors[drive.uriOrPath]
            if (existing != null) {
                result[drive.uriOrPath] = existing.fd
                return@forEach
            }
            val mode = if (drive.readOnly) "r" else "rw"
            val uri = Uri.parse(drive.uriOrPath)
            val pfd = runCatching {
                context.contentResolver.openFileDescriptor(uri, mode)
                    ?: if (!drive.readOnly) context.contentResolver.openFileDescriptor(uri, "r") else null
            }.getOrNull()

            if (pfd != null) {
                openDescriptors[drive.uriOrPath] = pfd
                result[drive.uriOrPath] = pfd.fd
            }
        }
        return result
    }

    @Synchronized
    fun resolveFd(uri: String): Int? = openDescriptors[uri]?.fd

    @Synchronized
    fun activeCount(): Int = openDescriptors.size

    @Synchronized
    override fun close() {
        openDescriptors.values.forEach { pfd ->
            runCatching { pfd.close() }
        }
        openDescriptors.clear()
    }
}
