package com.savecube.threeds.sync

import android.content.Context
import android.os.Environment
import com.savecube.threeds.model.CloudBackendType
import com.savecube.threeds.model.CloudConfig
import com.savecube.threeds.model.ConsoleFolderSummary
import com.savecube.threeds.model.ConsoleType
import com.savecube.threeds.model.LocalSaveInfo
import com.savecube.threeds.model.RemoteSaveMeta
import com.savecube.threeds.model.SaveEntry
import com.savecube.threeds.model.SaveKind
import com.savecube.threeds.model.SyncBaseline
import com.savecube.threeds.model.SyncState
import com.savecube.threeds.storage.ConfigStore
import com.savecube.threeds.storage.CoverArtResolver
import com.savecube.threeds.storage.SaveBundler
import java.io.File
import kotlin.math.abs

class SyncEngine(
    private val context: Context,
    private val configStore: ConfigStore
) {
    fun buildBackend(config: CloudConfig, onConfigUpdate: (CloudConfig) -> Unit): CloudBackend =
        when (config.activeBackend) {
            CloudBackendType.MY_SERVER -> MyServerBackend(config)
            CloudBackendType.WEBDAV -> WebDavBackend(config)
            CloudBackendType.ONEDRIVE -> OneDriveBackend(config, onConfigUpdate)
        }

    fun reconcile(
        locals: List<LocalSaveInfo>,
        remotes: List<RemoteSaveMeta>,
        backend: CloudBackendType,
        coverResolver: CoverArtResolver? = null
    ): List<SaveEntry> {
        val baselines = configStore.loadBaselines(backend)
        val localByKey = locals.associateBy { it.saveKey }
        val remoteByKey = remotes.associateBy { it.saveKey }
        val allKeys = (localByKey.keys + remoteByKey.keys).toSortedSet()

        return allKeys.map { key ->
            val loc = localByKey[key]
            val rem = remoteByKey[key]
            val base = baselines[key]

            val state = computeSyncState(loc, rem, base)
            if (loc != null) {
                val effectivePlayed = loc.isPlayed || rem != null
                val effectivePlayLabel = if (rem != null && !loc.isPlayed) "云端已有" else loc.playStatusLabel
                val cachedCloudCover = if (loc.iconFilePath == null && rem?.hasCover == true) {
                    CoverArtResolver.cloudCoverCacheFile(context.cacheDir, key).takeIf { it.isFile && it.length() > 0L }?.absolutePath
                } else null
                SaveEntry(
                    saveKey = key,
                    consoleType = loc.consoleType,
                    gameName = loc.gameName,
                    subtitle = loc.subtitle,
                    emulatorName = loc.emulatorName,
                    relPath = loc.relPath,
                    localAbsolutePath = loc.absolutePath,
                    fileName = loc.fileName,
                    isBundle = loc.isBundle,
                    kind = loc.kind,
                    localSizeBytes = loc.sizeBytes,
                    localMtimeMs = loc.mtimeMs,
                    localSha256 = loc.sha256,
                    localFileCount = loc.fileCount,
                    iconFilePath = loc.iconFilePath ?: cachedCloudCover,
                    remote = rem,
                    syncState = state,
                    isPlayed = effectivePlayed,
                    playStatusLabel = effectivePlayLabel,
                    gameGroupKey = loc.gameGroupKey.ifBlank {
                        com.savecube.threeds.storage.SaveScanner.computeGroupKey(loc.consoleType, loc.gameName, loc.fileName)
                    },
                    slotLabel = loc.slotLabel.ifBlank {
                        com.savecube.threeds.storage.SaveScanner.computeSlotLabel(loc.kind, loc.fileName)
                    }
                )
            } else {
                val r = rem!!
                val cType = ConsoleType.fromId(r.consoleId)
                val isState = r.relPath.contains("/states/", true) ||
                    r.relPath.contains("savestates", true) ||
                    r.relPath.contains("PPSSPP_STATE", true) ||
                    r.fileName.endsWith(".dss", true) ||
                    r.fileName.endsWith(".ppst", true) ||
                    r.fileName.endsWith(".state", true) ||
                    r.fileName.endsWith(".state.auto", true) ||
                    Regex("\\.s\\d{2}$", RegexOption.IGNORE_CASE).containsMatchIn(r.fileName)
                val kind = when {
                    isState -> SaveKind.SAVE_STATE
                    r.isBundle -> SaveKind.TITLE_BUNDLE
                    else -> SaveKind.BATTERY_SAVE
                }
                val resolvedCnName = com.savecube.threeds.storage.SaveScanner.resolveKnownChineseTitle(cType, r.gameName, r.fileName)
                    ?: coverResolver?.resolveChineseTitle(cType, r.gameName, r.fileName)
                    ?: r.gameName
                val localCover = coverResolver?.resolve(cType, resolvedCnName, r.fileName)
                val cloudCover = if (localCover == null && r.hasCover) {
                    CoverArtResolver.cloudCoverCacheFile(context.cacheDir, key).takeIf { it.isFile && it.length() > 0L }?.absolutePath
                } else null
                val pspId = Regex("([A-Z]{4}\\d{5})").find(r.fileName.uppercase())?.groupValues?.getOrNull(1)
                val wiiId = if (cType == ConsoleType.WII || cType == ConsoleType.NGC) {
                    com.savecube.threeds.storage.SaveScanner.resolveWiiAsciiCode(r.fileName)
                } else null
                val relParts = r.relPath.split('/')
                val grpKey = when {
                    cType == ConsoleType.N3DS && relParts.size >= 3 -> "3DS|${relParts[2].lowercase()}"
                    cType == ConsoleType.PS2 -> {
                        val stem = r.fileName.substringBeforeLast('.').replace(Regex("[_\\-.]\\d{1,2}$"), "").lowercase()
                        "PS2|$stem"
                    }
                    cType == ConsoleType.PSP && pspId != null -> "PSP|$pspId"
                    (cType == ConsoleType.WII || cType == ConsoleType.NGC) && wiiId != null -> "${cType.id}|$wiiId"
                    else -> com.savecube.threeds.storage.SaveScanner.computeGroupKey(cType, resolvedCnName, r.fileName)
                }
                SaveEntry(
                    saveKey = key,
                    consoleType = cType,
                    gameName = resolvedCnName,
                    subtitle = "云端存档 · 来自 ${r.deviceName.ifBlank { "其他设备" }}",
                    emulatorName = r.consoleId,
                    relPath = r.relPath,
                    localAbsolutePath = null,
                    fileName = r.fileName,
                    isBundle = r.isBundle,
                    kind = kind,
                    localSizeBytes = null,
                    localMtimeMs = null,
                    localSha256 = null,
                    localFileCount = 0,
                    iconFilePath = localCover ?: cloudCover,
                    remote = r,
                    syncState = SyncState.CLOUD_ONLY,
                    isPlayed = true,
                    playStatusLabel = "云端存档",
                    gameGroupKey = grpKey,
                    slotLabel = com.savecube.threeds.storage.SaveScanner.computeSlotLabel(kind, r.fileName)
                )
            }
        }.sortedWith(
            compareBy<SaveEntry> { it.consoleType.ordinal }
                .thenByDescending { it.isPlayed }
                .thenByDescending { it.latestTimeMs }
                .thenBy { it.gameName.lowercase() }
        )
    }

    fun groupByConsole(
        entries: List<SaveEntry>,
        syncOnlyPlayed: Boolean,
        showPrepackaged: Boolean,
        skipOversizedOverMb: Int = 80
    ): List<ConsoleFolderSummary> {
        val maxBytes = skipOversizedOverMb.toLong() * 1024L * 1024L
        val grouped = entries.groupBy { it.consoleType }
        return grouped.entries
            .sortedBy { it.key.ordinal }
            .mapNotNull { (console, list) ->
                val gameGroups = buildGameGroups(console, list, syncOnlyPlayed, showPrepackaged, maxBytes)
                val playedGroups = gameGroups.filter { it.isPlayed }
                if (!showPrepackaged && playedGroups.isEmpty()) return@mapNotNull null
                val scopeForSync = (if (syncOnlyPlayed) playedGroups else gameGroups)
                    .filter { it.hasSyncableEntries }
                ConsoleFolderSummary(
                    consoleType = console,
                    saves = list,
                    gameGroups = gameGroups,
                    playedCount = playedGroups.size,
                    syncedCount = scopeForSync.count { it.syncState == SyncState.SYNCED },
                    pendingUploadCount = scopeForSync.count { it.syncState == SyncState.LOCAL_ONLY || it.syncState == SyncState.LOCAL_NEWER },
                    pendingDownloadCount = scopeForSync.count { it.syncState == SyncState.CLOUD_ONLY || it.syncState == SyncState.CLOUD_NEWER },
                    conflictCount = scopeForSync.count { it.syncState == SyncState.CONFLICT },
                    totalLocalBytes = (if (showPrepackaged) gameGroups else playedGroups).sumOf { g ->
                        g.allEntries.sumOf { it.localSizeBytes ?: 0L }
                    }
                )
            }
    }

    private fun buildGameGroups(
        console: ConsoleType,
        entries: List<SaveEntry>,
        syncOnlyPlayed: Boolean,
        showPrepackaged: Boolean,
        maxBytes: Long
    ): List<com.savecube.threeds.model.GameSaveGroup> {
        val byKey = LinkedHashMap<String, MutableList<SaveEntry>>()
        for (e in entries) {
            val gk = e.gameGroupKey.ifBlank {
                com.savecube.threeds.storage.SaveScanner.computeGroupKey(console, e.gameName, e.fileName)
            }
            byKey.getOrPut(gk) { mutableListOf() }.add(e)
        }
        return byKey.entries.map { (gk, rawMembers) ->
            // Prefer played native save (BATTERY_SAVE / TITLE_BUNDLE / MEMORY_CARD) as primary; fallback to newest state
            val primary = rawMembers
                .sortedWith(
                    compareByDescending<SaveEntry> { it.isPlayed }
                        .thenBy { if (it.kind == SaveKind.SAVE_STATE) 1 else 0 }
                        .thenByDescending { it.latestTimeMs }
                )
                .first()
            // Pick best Chinese title & best cover art across all members in the group
            val bestName = rawMembers
                .firstOrNull { it.gameName.any { ch -> ch.code in 0x4E00..0x9FFF } }
                ?.gameName ?: primary.gameName
            val bestCover = rawMembers
                .sortedBy { if (it.kind == SaveKind.SAVE_STATE) 1 else 0 }
                .firstNotNullOfOrNull { it.iconFilePath }

            val normalizedMembers = rawMembers.map { m ->
                m.copy(
                    gameName = bestName,
                    iconFilePath = m.iconFilePath ?: bestCover
                )
            }
            val normPrimary = normalizedMembers.first { it.saveKey == primary.saveKey }
            // Hide unplayed prepackaged secondary duplicates (e.g. untouched ARMSX2 blank memcard) unless showPrepackaged is on
            val attached = normalizedMembers
                .filter { it.saveKey != normPrimary.saveKey && (showPrepackaged || it.isPlayed) }
                .sortedWith(compareBy<SaveEntry> { it.kind.ordinal }.thenByDescending { it.latestTimeMs })
            val allInGroup = listOf(normPrimary) + attached
            // Only entries eligible for sync participate in the group's syncState and pending badge counts!
            val syncable = allInGroup.filter {
                (!syncOnlyPlayed || it.isPlayed) && it.displaySizeBytes <= maxBytes
            }

            com.savecube.threeds.model.GameSaveGroup(
                groupKey = gk,
                consoleType = console,
                gameName = bestName,
                coverFilePath = bestCover,
                primarySave = normPrimary,
                attachedStates = attached,
                allEntries = allInGroup,
                syncableEntries = syncable
            )
        }.sortedWith(
            compareByDescending<com.savecube.threeds.model.GameSaveGroup> { it.isPlayed }
                .thenByDescending { it.latestTimeMs }
                .thenBy { it.gameName.lowercase() }
        )
    }

    private fun computeSyncState(
        loc: LocalSaveInfo?,
        rem: RemoteSaveMeta?,
        base: SyncBaseline?
    ): SyncState {
        if (loc != null && rem == null) return SyncState.LOCAL_ONLY
        if (loc == null && rem != null) return SyncState.CLOUD_ONLY
        if (loc == null || rem == null) return SyncState.LOCAL_ONLY

        if (!loc.isBundle && loc.sha256.equals(rem.sha256, ignoreCase = true)) {
            return SyncState.SYNCED
        }

        if (base != null) {
            val localChanged = if (loc.isBundle) {
                base.lastSha256 != loc.sha256
            } else {
                !base.lastSha256.equals(loc.sha256, ignoreCase = true)
            }
            val remoteChanged = if (loc.isBundle) {
                base.lastRemoteMtimeMs != rem.updatedAtMs
            } else {
                !base.lastSha256.equals(rem.sha256, ignoreCase = true)
            }
            return when {
                !localChanged && !remoteChanged -> SyncState.SYNCED
                localChanged && !remoteChanged -> SyncState.LOCAL_NEWER
                !localChanged && remoteChanged -> SyncState.CLOUD_NEWER
                else -> SyncState.CONFLICT
            }
        }

        val delta = loc.mtimeMs - rem.mtimeMs
        return when {
            abs(delta) < 3000L && !loc.isBundle && loc.sizeBytes == rem.sizeBytes -> SyncState.SYNCED
            delta > 3000L -> SyncState.LOCAL_NEWER
            delta < -3000L -> SyncState.CLOUD_NEWER
            else -> SyncState.CONFLICT
        }
    }

    suspend fun uploadEntry(
        backend: CloudBackend,
        entry: SaveEntry
    ): RemoteSaveMeta {
        val localPath = entry.localAbsolutePath ?: throw IllegalStateException("本地不存在此存档")
        val target = File(localPath)
        if (!target.exists()) throw IllegalStateException("本地文件不存在: $localPath")

        val localInfo = LocalSaveInfo(
            saveKey = entry.saveKey,
            consoleType = entry.consoleType,
            gameName = entry.gameName,
            subtitle = entry.subtitle,
            emulatorName = entry.emulatorName,
            relPath = entry.relPath,
            absolutePath = localPath,
            fileName = entry.fileName,
            isBundle = entry.isBundle,
            kind = entry.kind,
            sizeBytes = entry.localSizeBytes ?: target.length(),
            mtimeMs = entry.localMtimeMs ?: target.lastModified(),
            sha256 = entry.localSha256 ?: "",
            fileCount = entry.localFileCount,
            iconFilePath = entry.iconFilePath,
            isPlayed = entry.isPlayed,
            playStatusLabel = entry.playStatusLabel
        )

        var tempZip: File? = null
        return try {
            val (payloadFile, payloadSha) = if (entry.isBundle && target.isDirectory) {
                SaveBundler.zipDirectoryToTemp(target, context.cacheDir).also { tempZip = it.first }
            } else {
                target to SaveBundler.sha256File(target)
            }

            val remoteMeta = backend.uploadSave(localInfo, payloadFile, payloadSha)

            // Compress & upload cover thumbnail (~15-35KB JPEG) so other handhelds display game art!
            var coverUploaded = remoteMeta.hasCover
            if (!entry.iconFilePath.isNullOrBlank()) {
                val tmpCover = CoverArtResolver.compressCoverToTempJpeg(entry.iconFilePath, context.cacheDir)
                if (tmpCover != null) {
                    try {
                        if (backend.uploadCover(entry.saveKey, tmpCover)) {
                            coverUploaded = true
                        }
                    } finally {
                        tmpCover.delete()
                    }
                }
            }

            val baselineHash = if (entry.isBundle) (entry.localSha256 ?: payloadSha) else payloadSha
            configStore.saveBaseline(
                backend.backendType,
                SyncBaseline(
                    saveKey = entry.saveKey,
                    lastSha256 = baselineHash,
                    lastLocalMtimeMs = localInfo.mtimeMs,
                    lastRemoteMtimeMs = remoteMeta.updatedAtMs,
                    lastSyncedAtMs = System.currentTimeMillis()
                )
            )
            remoteMeta.copy(hasCover = coverUploaded)
        } finally {
            tempZip?.delete()
        }
    }

    suspend fun downloadEntry(
        backend: CloudBackend,
        entry: SaveEntry,
        config: CloudConfig,
        version: Int? = null
    ): Pair<File, File?> {
        val destFileOrDir = entry.localAbsolutePath?.let { File(it) }
            ?: resolveTargetPathForRemote(entry.saveKey, entry.isBundle)

        var backupFile: File? = null
        if (config.autoBackupBeforeOverwrite && destFileOrDir.exists()) {
            backupFile = SaveBundler.createSafetyBackup(destFileOrDir, entry.consoleType.id, entry.gameName)
        }

        val tmp = File(context.cacheDir, "dl_${System.nanoTime()}.tmp")
        try {
            val meta = backend.downloadSave(entry.saveKey, tmp, version)
            if (entry.isBundle) {
                SaveBundler.unzipBundleIntoDirectory(tmp, destFileOrDir)
                val (dirSha, _, _) = SaveBundler.sha256Directory(destFileOrDir)
                configStore.saveBaseline(
                    backend.backendType,
                    SyncBaseline(
                        saveKey = entry.saveKey,
                        lastSha256 = dirSha,
                        lastLocalMtimeMs = destFileOrDir.lastModified(),
                        lastRemoteMtimeMs = entry.remote?.updatedAtMs ?: meta?.updatedAtMs ?: System.currentTimeMillis(),
                        lastSyncedAtMs = System.currentTimeMillis()
                    )
                )
            } else {
                destFileOrDir.parentFile?.mkdirs()
                tmp.copyTo(destFileOrDir, overwrite = true)
                val targetMtime = meta?.mtimeMs ?: entry.remote?.mtimeMs ?: System.currentTimeMillis()
                if (targetMtime > 0) destFileOrDir.setLastModified(targetMtime)
                val sha = SaveBundler.sha256File(destFileOrDir)
                configStore.saveBaseline(
                    backend.backendType,
                    SyncBaseline(
                        saveKey = entry.saveKey,
                        lastSha256 = sha,
                        lastLocalMtimeMs = destFileOrDir.lastModified(),
                        lastRemoteMtimeMs = entry.remote?.updatedAtMs ?: meta?.updatedAtMs ?: System.currentTimeMillis(),
                        lastSyncedAtMs = System.currentTimeMillis()
                    )
                )
            }
            return destFileOrDir to backupFile
        } finally {
            tmp.delete()
        }
    }

    fun deleteLocalSave(entry: SaveEntry, autoBackup: Boolean): File? {
        val localPath = entry.localAbsolutePath ?: return null
        val target = File(localPath)
        if (!target.exists()) return null
        val backup = if (autoBackup) {
            SaveBundler.createSafetyBackup(target, entry.consoleType.id, entry.gameName)
        } else null
        val deleted = if (target.isDirectory) target.deleteRecursively() else target.delete()
        if (!deleted && target.exists()) {
            throw IllegalStateException("无法删除本地文件：$localPath")
        }
        return backup
    }

    suspend fun deleteRemoteSave(backend: CloudBackend, entry: SaveEntry): Boolean {
        return backend.deleteSave(entry.saveKey)
    }

    suspend fun fetchCloudCoverIfMissing(backend: CloudBackend, saveKey: String): String? {
        val dest = CoverArtResolver.cloudCoverCacheFile(context.cacheDir, saveKey)
        if (dest.isFile && dest.length() > 0L) return dest.absolutePath
        return if (backend.downloadCover(saveKey, dest)) dest.absolutePath else null
    }

    fun resolveTargetPathForRemote(saveKey: String, isBundle: Boolean): File {
        val sdcard = Environment.getExternalStorageDirectory()
        val parts = saveKey.split('/')
        return when {
            saveKey.startsWith("NDS/DraStic/backup/") ->
                File(sdcard, "DraStic/backup/${saveKey.removePrefix("NDS/DraStic/backup/")}")
            saveKey.startsWith("NDS/DraStic/savestates/") ->
                File(sdcard, "DraStic/savestates/${saveKey.removePrefix("NDS/DraStic/savestates/")}")
            saveKey.startsWith("PSP/SAVEDATA/") ->
                File(sdcard, "PSP/SAVEDATA/${saveKey.removePrefix("PSP/SAVEDATA/")}")
            saveKey.startsWith("PSP/PPSSPP_STATE/") ->
                File(sdcard, "PSP/PPSSPP_STATE/${saveKey.removePrefix("PSP/PPSSPP_STATE/")}")
            saveKey.startsWith("3DS/azahar/") -> {
                val tid = parts.getOrNull(2) ?: "00000000"
                File(sdcard, "azahar/sdmc/Nintendo 3DS/00000000000000000000000000000000/00000000000000000000000000000000/title/00040000/$tid/data/00000001")
            }
            saveKey.startsWith("3DS/azadata/") -> {
                val tid = parts.getOrNull(2) ?: "00000000"
                File(sdcard, "azadata/sdmc/Nintendo 3DS/00000000000000000000000000000000/00000000000000000000000000000000/title/00040000/$tid/data/00000001")
            }
            saveKey.startsWith("3DS/citra/") -> {
                val tid = parts.getOrNull(2) ?: "00000000"
                File(sdcard, "citra-emu/sdmc/Nintendo 3DS/00000000000000000000000000000000/00000000000000000000000000000000/title/00040000/$tid/data/00000001")
            }
            saveKey.startsWith("PS2/armsx2/") ->
                File(sdcard, "armsx2/${saveKey.removePrefix("PS2/armsx2/")}")
            saveKey.startsWith("PS2/aethersx2/") ->
                File(sdcard, "aethersx2DATA/files/${saveKey.removePrefix("PS2/aethersx2/")}")
            saveKey.contains("/RetroArch/saves/") ->
                File(sdcard, "RetroArch/saves/${saveKey.substringAfter("/RetroArch/saves/")}")
            saveKey.contains("/RetroArch/states/") ->
                File(sdcard, "RetroArch/states/${saveKey.substringAfter("/RetroArch/states/")}")
            saveKey.startsWith("NGC/mmjr2-vbi/states/") ->
                File(sdcard, "mmjr2-vbi/StateSaves/${saveKey.removePrefix("NGC/mmjr2-vbi/states/")}")
            saveKey.startsWith("NGC/mmjr2-vbi/") ->
                File(sdcard, "mmjr2-vbi/GC/${saveKey.removePrefix("NGC/mmjr2-vbi/")}")
            saveKey.startsWith("WII/mmjr2-vbi/states/") ->
                File(sdcard, "mmjr2-vbi/StateSaves/${saveKey.removePrefix("WII/mmjr2-vbi/states/")}")
            saveKey.startsWith("WII/mmjr2-vbi/") -> {
                val hex = parts.getOrNull(2) ?: "00000000"
                File(sdcard, "mmjr2-vbi/Wii/title/00010000/$hex/data")
            }
            else -> File(sdcard, "SaveCubeDownloads/$saveKey")
        }
    }

    companion object {
        fun describeTimeDiff(entry: SaveEntry): String {
            val lTime = entry.localMtimeMs
            val rTime = entry.remote?.mtimeMs
            return when {
                lTime == null && rTime != null -> "仅云端存在（来自 ${entry.remote.deviceName.ifBlank { "其他掌机" }}），可直接拉取到本地"
                lTime != null && rTime == null -> "仅本地存在，尚未上传云端"
                entry.syncState == SyncState.SYNCED -> "本地与云端 SHA-256 完全一致，进度同步"
                lTime != null && rTime != null -> {
                    val diffMs = lTime - rTime
                    val absSec = abs(diffMs) / 1000L
                    val span = when {
                        absSec < 60 -> "${absSec}秒"
                        absSec < 3600 -> "${absSec / 60}分钟"
                        absSec < 86400 -> "${absSec / 3600}小时${(absSec % 3600) / 60}分"
                        else -> "${absSec / 86400}天${(absSec % 86400) / 3600}小时"
                    }
                    when {
                        entry.syncState == SyncState.CONFLICT && diffMs >= 0 ->
                            "双端均有修改：本地修改时间领先 $span（建议先确认或保留本地备份）"
                        entry.syncState == SyncState.CONFLICT ->
                            "双端均有修改：云端修改时间领先 $span（覆盖前会自动备份本地）"
                        diffMs > 3000 ->
                            "本地存档更新（比云端新 $span），建议上传至云端"
                        diffMs < -3000 ->
                            "云端存档更新（来自 ${entry.remote.deviceName.ifBlank { "其他掌机" }}，比本地新 $span），覆盖前会自动备份本地"
                        else -> "双方修改时间接近，但内容不同，请确认同步方向"
                    }
                }
                else -> "等待同步对比"
            }
        }
    }
}
