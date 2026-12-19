package com.savecube.threeds.model

enum class ConsoleType(
    val id: String,
    val shortName: String,
    val displayName: String,
    val subtitle: String,
    val accentHex: Long,
    val secondaryHex: Long,
    val folderLabel: String
) {
    N3DS("3DS", "3DS", "Nintendo 3DS", "Azahar / Citra", 0xFFE53935, 0xFFFF7043, "3DS"),
    NDS("NDS", "NDS", "Nintendo DS", "DraStic / melonDS", 0xFF1E88E5, 0xFF42A5F5, "NDS"),
    GBA("GBA", "GBA", "Game Boy Advance", "mGBA / RetroArch", 0xFF5E35B1, 0xFF9575CD, "GBA"),
    GBC("GBC", "GBC", "Game Boy / Color", "Gambatte / G&W", 0xFF43A047, 0xFF81C784, "GBC"),
    PSP("PSP", "PSP", "PlayStation Portable", "PPSSPP", 0xFF263238, 0xFF546E7A, "PSP"),
    PS2("PS2", "PS2", "PlayStation 2", "ARMSX2 / AetherSX2", 0xFF1565C0, 0xFF29B6F6, "PS2"),
    NGC("NGC", "NGC", "Nintendo GameCube", "Dolphin MMJR2", 0xFF6A1B9A, 0xFFAB47BC, "NGC"),
    WII("WII", "WII", "Nintendo Wii", "Dolphin MMJR2", 0xFF00ACC1, 0xFF4DD0E1, "WII"),
    PS1("PS1", "PS1", "PlayStation", "SwanStation / DuckStation", 0xFF546E7A, 0xFF90A4AE, "PS1"),
    SFC("SFC", "SFC", "Super Famicom / SNES", "Snes9x", 0xFF7B1FA2, 0xFFBA68C8, "SFC"),
    FC("FC", "FC", "Famicom / NES", "FCEUmm / Mesen", 0xFFD32F2F, 0xFFEF5350, "FC"),
    N64("N64", "N64", "Nintendo 64", "M64PlusFZ / RetroArch", 0xFF2E7D32, 0xFF66BB6A, "N64"),
    DC("DC", "DC", "Sega Dreamcast", "Flycast / Reicast", 0xFFEF6C00, 0xFFFFA726, "DC"),
    SS("SS", "SS", "Sega Saturn", "YabaSanshiro / Beetle Saturn", 0xFF283593, 0xFF5C6BC0, "SS"),
    MD("MD", "MD", "Sega Mega Drive / GG", "Genesis Plus GX / PicoDrive", 0xFF1A237E, 0xFF3F51B5, "MD"),
    PCE("PCE", "PCE", "PC Engine / PC-FX", "Beetle PCE / PC-FX", 0xFFF57C00, 0xFFFFB74D, "PCE"),
    WS("WS", "WS", "WonderSwan / NGP", "Beetle WS / NeoPop", 0xFF00838F, 0xFF4DD0E1, "WS"),
    VB("VB", "VB", "Virtual Boy", "Beetle VB", 0xFFB71C1C, 0xFFE57373, "VB"),
    ARCADE("ARCADE", "ARC", "街机 / Arcade", "FBNeo / MAME / NeoCD", 0xFFC62828, 0xFFEF5350, "街机"),
    DOS("DOS", "DOS", "DOS 经典电脑", "DOSBox-Pure", 0xFF4E342E, 0xFF8D6E63, "DOS"),
    T3DO("3DO", "3DO", "3DO Interactive", "Opera", 0xFF37474F, 0xFF78909C, "3DO"),
    ATARI("ATARI", "ATR", "Atari 复古主机", "Stella / Handy / ProSystem", 0xFFBF360C, 0xFFFF7043, "雅达利"),
    RETRO("RETRO", "RA", "其他模拟器", "未分类存档", 0xFF455A64, 0xFF78909C, "其他"),
    CUSTOM("CUSTOM", "自定", "自定义目录", "用户扩展存档路径", 0xFF00897B, 0xFF4DB6AC, "自定");

    companion object {
        fun fromId(id: String): ConsoleType =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: RETRO
    }
}

enum class SyncState(val label: String, val badgeHex: Long) {
    SYNCED("已同步", 0xFF2E9E5B),
    LOCAL_ONLY("仅本地", 0xFF2B8CE5),
    CLOUD_ONLY("仅云端", 0xFF8E54E9),
    LOCAL_NEWER("本地较新", 0xFFEF7F1A),
    CLOUD_NEWER("云端较新", 0xFF00A5B8),
    CONFLICT("存在冲突", 0xFFE53935),
    SYNCING("同步中…", 0xFF19A0E6)
}

enum class CloudBackendType(val id: String, val displayName: String, val shortLabel: String) {
    MY_SERVER("my_server", "自建云端服务器", "自建云"),
    WEBDAV("webdav", "WebDAV 网盘", "WebDAV"),
    ONEDRIVE("onedrive", "Microsoft OneDrive", "OneDrive");

    companion object {
        fun fromId(id: String): CloudBackendType =
            entries.firstOrNull { it.id == id } ?: MY_SERVER
    }
}

enum class LayoutMode(val id: String, val displayName: String, val subtitle: String) {
    AUTO("auto", "自动适配", "双屏设备自动分屏，单屏按比例适配"),
    DUAL_SCREEN("dual", "双屏模式 (RP Duo)", "上屏 16:9 详情展示 + 下屏 4:3 交互网格"),
    SINGLE_16_9("single_16_9", "单屏 16:9 模式", "宽屏分栏布局（适用 16:9 掌机 / 上屏调试）"),
    SINGLE_3_2("single_3_2", "单屏 3:2 模式", "3:2 紧凑双栏布局（带比例预览框）"),
    SINGLE_4_3("single_4_3", "单屏 4:3 模式", "经典 4:3 掌机布局（适用下屏 / 4:3 掌机）");

    companion object {
        fun fromId(id: String): LayoutMode =
            entries.firstOrNull { it.id == id } ?: AUTO
    }
}

enum class ThreeDsThemeId(val id: String, val displayName: String) {
    ANIMAL_BREEZE("animal_breeze", "森友清风 (默认)"),
    CLASSIC_SILVER("classic_silver", "3DS 经典白银"),
    MIDNIGHT_GLOSS("midnight_gloss", "午夜曜黑"),
    MINT_CREAM("mint_cream", "薄荷奶昔");

    companion object {
        fun fromId(id: String): ThreeDsThemeId =
            entries.firstOrNull { it.id == id } ?: ANIMAL_BREEZE
    }
}

enum class SaveKind(val label: String) {
    BATTERY_SAVE("机内存档"),
    SAVE_STATE("即时存档"),
    MEMORY_CARD("记忆卡"),
    TITLE_BUNDLE("存档包")
}

data class CustomScanPath(
    val id: String,
    val consoleId: String,
    val label: String,
    val path: String,
    val isDirectoryPerGame: Boolean = false
)

data class CloudConfig(
    val activeBackend: CloudBackendType = CloudBackendType.MY_SERVER,
    val serverUrl: String = "",
    val serverToken: String = "",
    val webDavUrl: String = "",
    val webDavUser: String = "",
    val webDavPassword: String = "",
    val webDavBasePath: String = "/SaveCube3DS",
    val oneDriveClientId: String = "",
    val oneDriveAccessToken: String = "",
    val oneDriveRefreshToken: String = "",
    val oneDriveExpiresAtMs: Long = 0L,
    val oneDriveBasePath: String = "/SaveCube3DS",
    val oneDriveAccountEmail: String = "",
    val deviceId: String = "",
    val deviceName: String = "Android Handheld",
    val autoBackupBeforeOverwrite: Boolean = true,
    val skipOversizedOverMb: Int = 80,
    val syncOnlyPlayed: Boolean = true,
    val showPrepackagedSaves: Boolean = false
)

data class LocalSaveInfo(
    val saveKey: String,
    val consoleType: ConsoleType,
    val gameName: String,
    val subtitle: String,
    val emulatorName: String,
    val relPath: String,
    val absolutePath: String,
    val fileName: String,
    val isBundle: Boolean,
    val kind: SaveKind,
    val sizeBytes: Long,
    val mtimeMs: Long,
    val sha256: String,
    val fileCount: Int = 1,
    val iconFilePath: String? = null,
    val isPlayed: Boolean = true,
    val playStatusLabel: String = "实机游玩",
    val gameGroupKey: String = "",
    val slotLabel: String = ""
)

data class RemoteSaveMeta(
    val saveKey: String,
    val consoleId: String,
    val gameName: String,
    val relPath: String,
    val fileName: String,
    val isBundle: Boolean,
    val sha256: String,
    val sizeBytes: Long,
    val mtimeMs: Long,
    val updatedAtMs: Long,
    val deviceId: String,
    val deviceName: String,
    val version: Int,
    val hasCover: Boolean = false
)

data class SaveVersionInfo(
    val version: Int,
    val sha256: String,
    val sizeBytes: Long,
    val mtimeMs: Long,
    val uploadedAtMs: Long,
    val deviceId: String,
    val deviceName: String
)

data class LocalBackupInfo(
    val filePath: String,
    val displayName: String,
    val createdAtMs: Long,
    val sizeBytes: Long,
    val isDirectory: Boolean
)

data class DeviceRecord(
    val deviceId: String,
    val deviceName: String,
    val lastSeenMs: Long,
    val syncCount: Int
)

data class SyncBaseline(
    val saveKey: String,
    val lastSha256: String,
    val lastLocalMtimeMs: Long,
    val lastRemoteMtimeMs: Long,
    val lastSyncedAtMs: Long
)

data class SaveEntry(
    val saveKey: String,
    val consoleType: ConsoleType,
    val gameName: String,
    val subtitle: String,
    val emulatorName: String,
    val relPath: String,
    val localAbsolutePath: String?,
    val fileName: String,
    val isBundle: Boolean,
    val kind: SaveKind,
    val localSizeBytes: Long?,
    val localMtimeMs: Long?,
    val localSha256: String?,
    val localFileCount: Int,
    val iconFilePath: String?,
    val remote: RemoteSaveMeta?,
    val syncState: SyncState,
    val isPlayed: Boolean = true,
    val playStatusLabel: String = "实机游玩",
    val gameGroupKey: String = "",
    val slotLabel: String = ""
) {
    val displaySizeBytes: Long get() = localSizeBytes ?: remote?.sizeBytes ?: 0L
    val latestTimeMs: Long get() = maxOf(localMtimeMs ?: 0L, remote?.mtimeMs ?: 0L)
}

/**
 * Unified Game Card aggregating one game's primary native save together with any attached
 * save states (and secondary slots) so each game appears as ONE crisp icon and syncs as a unit!
 */
data class GameSaveGroup(
    val groupKey: String,
    val consoleType: ConsoleType,
    val gameName: String,
    val coverFilePath: String?,
    val primarySave: SaveEntry,
    val attachedStates: List<SaveEntry>,
    val allEntries: List<SaveEntry>,
    val syncableEntries: List<SaveEntry> = allEntries
) {
    val isPlayed: Boolean get() = allEntries.any { it.isPlayed }
    val playStatusLabel: String
        get() = allEntries.firstOrNull { it.isPlayed }?.playStatusLabel ?: primarySave.playStatusLabel
    val totalDisplayBytes: Long get() = allEntries.sumOf { it.displaySizeBytes }
    val latestTimeMs: Long get() = allEntries.maxOfOrNull { it.latestTimeMs } ?: 0L
    val stateCount: Int get() = attachedStates.size
    val hasSyncableEntries: Boolean get() = syncableEntries.isNotEmpty()
    val syncState: SyncState
        get() {
            val target = syncableEntries.ifEmpty { allEntries }
            return when {
                target.any { it.syncState == SyncState.CONFLICT } -> SyncState.CONFLICT
                target.any { it.syncState == SyncState.CLOUD_NEWER } -> SyncState.CLOUD_NEWER
                target.any { it.syncState == SyncState.CLOUD_ONLY } -> SyncState.CLOUD_ONLY
                target.any { it.syncState == SyncState.LOCAL_NEWER } -> SyncState.LOCAL_NEWER
                target.any { it.syncState == SyncState.LOCAL_ONLY } -> SyncState.LOCAL_ONLY
                target.all { it.syncState == SyncState.SYNCED } -> SyncState.SYNCED
                else -> primarySave.syncState
            }
        }
}

data class ConsoleFolderSummary(
    val consoleType: ConsoleType,
    val saves: List<SaveEntry>,
    val gameGroups: List<GameSaveGroup>,
    val playedCount: Int,
    val syncedCount: Int,
    val pendingUploadCount: Int,
    val pendingDownloadCount: Int,
    val conflictCount: Int,
    val totalLocalBytes: Long
) {
    val totalCount: Int get() = gameGroups.size
    val healthState: SyncState
        get() = when {
            conflictCount > 0 -> SyncState.CONFLICT
            pendingDownloadCount > 0 -> SyncState.CLOUD_NEWER
            pendingUploadCount > 0 -> SyncState.LOCAL_NEWER
            playedCount > 0 && syncedCount >= playedCount -> SyncState.SYNCED
            totalCount > 0 && syncedCount == totalCount -> SyncState.SYNCED
            else -> SyncState.LOCAL_ONLY
        }
}

data class CloudHealthInfo(
    val connected: Boolean,
    val backend: CloudBackendType,
    val message: String,
    val latencyMs: Long = 0L,
    val remoteSaveCount: Int = 0,
    val usedBytes: Long = 0L,
    val freeBytes: Long = 0L
)

data class SyncProgressState(
    val active: Boolean = false,
    val paused: Boolean = false,
    val title: String = "",
    val detail: String = "",
    val current: Int = 0,
    val total: Int = 0
) {
    val fraction: Float get() = if (total > 0) (current.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
}

data class SyncLogEntry(
    val timestampMs: Long,
    val level: String,
    val message: String
)

data class OneDriveDeviceCodeInfo(
    val deviceCode: String,
    val userCode: String,
    val verificationUri: String,
    val expiresInSec: Int,
    val intervalSec: Int,
    val message: String
)
