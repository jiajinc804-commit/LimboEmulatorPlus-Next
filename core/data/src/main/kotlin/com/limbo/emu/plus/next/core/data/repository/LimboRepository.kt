package com.limbo.emu.plus.next.core.data.repository

import com.limbo.emu.plus.next.core.data.local.ControlProfileEntity
import com.limbo.emu.plus.next.core.data.local.DiskImageEntity
import com.limbo.emu.plus.next.core.data.local.LimboDatabase
import com.limbo.emu.plus.next.core.data.local.MachineEntity
import com.limbo.emu.plus.next.core.data.local.SnapshotEntity
import com.limbo.emu.plus.next.core.model.ControlProfile
import com.limbo.emu.plus.next.core.model.DiskFormat
import com.limbo.emu.plus.next.core.model.DiskImageInfo
import com.limbo.emu.plus.next.core.model.DownloadCatalogItem
import com.limbo.emu.plus.next.core.model.GuestArch
import com.limbo.emu.plus.next.core.model.MachineConfig
import com.limbo.emu.plus.next.core.model.SnapshotInfo
import com.limbo.emu.plus.next.core.model.UpdateCheckResult
import com.limbo.emu.plus.next.core.model.VmPresets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

object MachineConfigSerializer {
    val json: Json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(config: MachineConfig): String = json.encodeToString(config)

    fun decode(raw: String): Result<MachineConfig> = runCatching {
        json.decodeFromString<MachineConfig>(raw)
    }
}

class LimboRepository(private val db: LimboDatabase) {

    private val json = MachineConfigSerializer.json

    val machines: Flow<List<MachineConfig>> = db.machineDao().observeAll().map { rows ->
        rows.mapNotNull { row -> MachineConfigSerializer.decode(row.configJson).getOrNull() }
    }

    val disks: Flow<List<DiskImageInfo>> = db.diskImageDao().observeAll().map { rows ->
        rows.mapNotNull { row -> runCatching { json.decodeFromString<DiskImageInfo>(row.payloadJson) }.getOrNull() }
    }

    val snapshots: Flow<List<SnapshotInfo>> = db.snapshotDao().observeAll().map { rows ->
        rows.mapNotNull { row -> runCatching { json.decodeFromString<SnapshotInfo>(row.payloadJson) }.getOrNull() }
    }

    val controlProfiles: Flow<List<ControlProfile>> = db.controlProfileDao().observeAll().map { rows ->
        rows.mapNotNull { row -> runCatching { json.decodeFromString<ControlProfile>(row.payloadJson) }.getOrNull() }
    }

    suspend fun seedInitialDataIfEmpty() {
        val now = System.currentTimeMillis()
        if (db.machineDao().count() == 0) {
            val starterIds = listOf("alpine_x86_64", "debian_arm64", "freedos_x86")
            VmPresets.all.filter { it.id in starterIds }.forEachIndexed { idx, preset ->
                val vm = preset.machineConfig(UUID.randomUUID().toString(), now - idx * 60_000L)
                saveMachine(vm)
            }
        }
        if (db.diskImageDao().count() == 0) {
            saveDisk(
                DiskImageInfo(
                    id = UUID.randomUUID().toString(),
                    name = "alpine-virt-8g.qcow2",
                    format = DiskFormat.QCOW2,
                    virtualSizeGb = 8,
                    actualSizeMb = 2,
                    uriOrPath = "app://disks/alpine-virt-8g.qcow2",
                    isPartitionedTemplate = false,
                    filesystemHint = "ext4 / VirtIO",
                    createdAtEpochMs = now,
                ),
            )
            saveDisk(
                DiskImageInfo(
                    id = UUID.randomUUID().toString(),
                    name = "hdfat32g.qcow2",
                    format = DiskFormat.QCOW2,
                    virtualSizeGb = 32,
                    actualSizeMb = 1,
                    uriOrPath = "app://templates/hdfat32g.qcow2",
                    isPartitionedTemplate = true,
                    filesystemHint = "FAT32 Partitioned Template",
                    createdAtEpochMs = now - 120_000L,
                ),
            )
        }
        if (db.controlProfileDao().count() == 0) {
            saveControlProfile(
                ControlProfile(
                    id = "default_desktop",
                    name = "Desktop Default",
                ),
            )
        }
    }

    suspend fun getMachine(id: String): MachineConfig? =
        db.machineDao().getById(id)?.let { MachineConfigSerializer.decode(it.configJson).getOrNull() }

    suspend fun saveMachine(config: MachineConfig) {
        val now = System.currentTimeMillis()
        val updated = config.copy(
            createdAtEpochMs = if (config.createdAtEpochMs == 0L) now else config.createdAtEpochMs,
            updatedAtEpochMs = now,
        )
        db.machineDao().upsert(
            MachineEntity(
                id = updated.id,
                name = updated.name,
                arch = updated.arch.name,
                configJson = MachineConfigSerializer.encode(updated),
                updatedAtEpochMs = updated.updatedAtEpochMs,
            ),
        )
    }

    suspend fun cloneMachine(source: MachineConfig): MachineConfig {
        val now = System.currentTimeMillis()
        val cloned = source.copy(
            id = UUID.randomUUID().toString(),
            name = "${source.name} (Copy)",
            activeSnapshotName = null,
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
        )
        saveMachine(cloned)
        return cloned
    }

    suspend fun deleteMachine(id: String) {
        db.snapshotDao().deleteByMachine(id)
        db.machineDao().deleteById(id)
    }

    fun exportMachineJson(config: MachineConfig): String = MachineConfigSerializer.encode(config)

    suspend fun importMachineJson(rawJson: String): Result<MachineConfig> {
        return MachineConfigSerializer.decode(rawJson).mapCatching { decoded ->
            val now = System.currentTimeMillis()
            val imported = decoded.copy(
                id = UUID.randomUUID().toString(),
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
            )
            saveMachine(imported)
            imported
        }
    }

    suspend fun saveDisk(disk: DiskImageInfo) {
        db.diskImageDao().upsert(
            DiskImageEntity(
                id = disk.id,
                name = disk.name,
                payloadJson = json.encodeToString(disk),
                createdAtEpochMs = if (disk.createdAtEpochMs == 0L) System.currentTimeMillis() else disk.createdAtEpochMs,
            ),
        )
    }

    suspend fun deleteDisk(id: String) {
        db.diskImageDao().deleteById(id)
    }

    suspend fun saveSnapshot(snapshot: SnapshotInfo) {
        db.snapshotDao().upsert(
            SnapshotEntity(
                id = snapshot.id,
                machineId = snapshot.machineId,
                name = snapshot.name,
                payloadJson = json.encodeToString(snapshot),
                createdAtEpochMs = if (snapshot.createdAtEpochMs == 0L) System.currentTimeMillis() else snapshot.createdAtEpochMs,
            ),
        )
    }

    suspend fun deleteSnapshot(id: String) {
        db.snapshotDao().deleteById(id)
    }

    suspend fun saveControlProfile(profile: ControlProfile) {
        db.controlProfileDao().upsert(
            ControlProfileEntity(
                id = profile.id,
                name = profile.name,
                payloadJson = json.encodeToString(profile),
            ),
        )
    }
}

/**
 * Curated open-source & freely redistributable OS images, firmware, and disk templates.
 */
object DefaultDownloadCatalog {
    val items: List<DownloadCatalogItem> = listOf(
        DownloadCatalogItem(
            id = "alpine_virt_x86_64",
            title = "Alpine Linux Virtual ISO",
            version = "3.21",
            arch = GuestArch.X86_64,
            category = "Linux",
            sizeLabel = "~65 MB",
            license = "MIT / GPL",
            downloadUrl = "https://alpinelinux.org/downloads/",
            description = "Ultra-lightweight security-oriented Linux with VirtIO support. Ideal first test VM.",
        ),
        DownloadCatalogItem(
            id = "freedos_13",
            title = "FreeDOS LiveCD",
            version = "1.3 / 1.4",
            arch = GuestArch.X86,
            category = "DOS / Retro",
            sizeLabel = "~400 MB",
            license = "GPL-2.0",
            downloadUrl = "https://www.freedos.org/download/",
            description = "Open-source DOS-compatible OS for classic x86 utilities and retro games.",
        ),
        DownloadCatalogItem(
            id = "tinycore_x86",
            title = "Tiny Core Linux (CorePlus)",
            version = "15.x",
            arch = GuestArch.X86,
            category = "Linux",
            sizeLabel = "~24–250 MB",
            license = "GPL-2.0",
            downloadUrl = "http://tinycorelinux.net/downloads.html",
            description = "Minimal graphical desktop Linux that boots smoothly even with 128 MiB RAM.",
        ),
        DownloadCatalogItem(
            id = "debian_arm64_netinst",
            title = "Debian Netinst (ARM64)",
            version = "12 Bookworm",
            arch = GuestArch.ARM64,
            category = "Linux",
            sizeLabel = "~550 MB",
            license = "DFSG / GPL",
            downloadUrl = "https://www.debian.org/distrib/netinst",
            description = "Standard AArch64 installer for QEMU virt machines with UEFI firmware.",
        ),
        DownloadCatalogItem(
            id = "alpine_aarch64",
            title = "Alpine Linux Virtual (ARM64)",
            version = "3.21",
            arch = GuestArch.ARM64,
            category = "Linux",
            sizeLabel = "~62 MB",
            license = "MIT / GPL",
            downloadUrl = "https://alpinelinux.org/downloads/",
            description = "Fast ARM64 virtual machine ISO tuned for low-memory environments.",
        ),
        DownloadCatalogItem(
            id = "qemu_ppc_openbios",
            title = "Debian Ports PowerPC Info",
            version = "Rolling",
            arch = GuestArch.PPC,
            category = "PowerPC",
            sizeLabel = "Web Guide",
            license = "DFSG / GPL",
            downloadUrl = "https://www.debian.org/ports/powerpc/",
            description = "Community installers & OpenBIOS setup notes for mac99 PowerPC VMs.",
        ),
        DownloadCatalogItem(
            id = "qemu_sparc_info",
            title = "QEMU SPARC System Docs",
            version = "Latest",
            arch = GuestArch.SPARC,
            category = "SPARC",
            sizeLabel = "Web Guide",
            license = "GPL-2.0",
            downloadUrl = "https://www.qemu.org/docs/master/system/target-sparc.html",
            description = "Hardware compatibility notes for SS-5/SS-20/sun4u SPARC guests.",
        ),
        DownloadCatalogItem(
            id = "partitioned_qcow2",
            title = "QemuPartitionedQcow2 Templates",
            version = "Legacy Plus",
            arch = GuestArch.X86_64,
            category = "Disk Templates",
            sizeLabel = "1–512 GB sparse",
            license = "MIT",
            downloadUrl = "https://github.com/Poempoat/QemuPartitionedQcow2",
            description = "Pre-partitioned FAT32 sparse QCOW2 disk templates from LimboEmulatorPlus.",
            isTemplate = true,
        ),
    )
}

/**
 * Checks GitHub Releases for newer versions of LimboEmulatorPlus-Next.
 */
class UpdateCheckerService(
    private val repoSlug: String = "jiajinc804-commit/LimboEmulatorPlus-Next",
) {
    suspend fun checkLatestRelease(currentVersion: String): Result<UpdateCheckResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = URL("https://api.github.com/repos/$repoSlug/releases/latest")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 6_000
                    readTimeout = 6_000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "LimboEmulatorPlus-Next/$currentVersion")
                }
                try {
                    val code = conn.responseCode
                    if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                        return@runCatching UpdateCheckResult(
                            currentVersion = currentVersion,
                            latestVersion = currentVersion,
                            hasUpdate = false,
                            releaseUrl = "https://github.com/$repoSlug/releases",
                            releaseNotes = "No formal release published yet. You are running the latest development build.",
                            checkedAtEpochMs = System.currentTimeMillis(),
                        )
                    }
                    if (code !in 200..299) {
                        error("GitHub API returned HTTP $code")
                    }
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val root = Json.parseToJsonElement(body).jsonObject
                    val tag = root["tag_name"]?.jsonPrimitive?.content ?: currentVersion
                    val htmlUrl = root["html_url"]?.jsonPrimitive?.content
                        ?: "https://github.com/$repoSlug/releases"
                    val notes = root["body"]?.jsonPrimitive?.content ?: ""
                    val normalizedLatest = tag.removePrefix("v")
                    val normalizedCurrent = currentVersion.removePrefix("v")
                    UpdateCheckResult(
                        currentVersion = currentVersion,
                        latestVersion = normalizedLatest,
                        hasUpdate = normalizedLatest != normalizedCurrent,
                        releaseUrl = htmlUrl,
                        releaseNotes = notes,
                        checkedAtEpochMs = System.currentTimeMillis(),
                    )
                } finally {
                    conn.disconnect()
                }
            }
        }
}
