package com.savecube.threeds.state

import android.content.Context
import android.os.Build
import android.os.Environment
import android.view.KeyEvent
import com.savecube.threeds.model.CloudBackendType
import com.savecube.threeds.model.CloudConfig
import com.savecube.threeds.model.CloudHealthInfo
import com.savecube.threeds.model.ConsoleFolderSummary
import com.savecube.threeds.model.ConsoleType
import com.savecube.threeds.model.CustomScanPath
import com.savecube.threeds.model.DeviceRecord
import com.savecube.threeds.model.LayoutMode
import com.savecube.threeds.model.LocalBackupInfo
import com.savecube.threeds.model.LocalSaveInfo
import com.savecube.threeds.model.OneDriveDeviceCodeInfo
import com.savecube.threeds.model.RemoteSaveMeta
import com.savecube.threeds.model.SaveEntry
import com.savecube.threeds.model.SaveVersionInfo
import com.savecube.threeds.model.SyncLogEntry
import com.savecube.threeds.model.SyncProgressState
import com.savecube.threeds.model.SyncState
import com.savecube.threeds.model.ThreeDsThemeId
import com.savecube.threeds.storage.ConfigStore
import com.savecube.threeds.storage.CoverArtResolver
import com.savecube.threeds.storage.SaveBundler
import com.savecube.threeds.storage.SaveScanner
import com.savecube.threeds.sync.OneDriveBackend
import com.savecube.threeds.sync.SyncEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

enum class ActiveModal {
    NONE,
    CLOUD_CONFIG,
    SAVE_DETAIL,
    SETTINGS,
    LOGS_AND_DEVICES,
    SEARCH_FILTER
}

enum class SyncFilter(val label: String) {
    ALL("全部"),
    PENDING("待同步"),
    SYNCED("已同步"),
    CONFLICT("冲突")
}

data class AppUiState(
    val hasStoragePermission: Boolean = false,
    val isScanning: Boolean = false,
    val config: CloudConfig = CloudConfig(),
    val themeId: ThreeDsThemeId = ThreeDsThemeId.ANIMAL_BREEZE,
    val layoutMode: LayoutMode = LayoutMode.AUTO,
    val gridDensity: Int = 2,
    val hasSecondaryDisplay: Boolean = false,
    val consoles: List<ConsoleFolderSummary> = emptyList(),
    val allSaves: List<SaveEntry> = emptyList(),
    val openConsole: ConsoleType? = null,
    val selectedFolderIndex: Int = 0,
    val selectedSaveIndex: Int = 0,
    val searchQuery: String = "",
    val syncFilter: SyncFilter = SyncFilter.ALL,
    val cloudHealth: CloudHealthInfo = CloudHealthInfo(false, CloudBackendType.MY_SERVER, "等待连接…"),
    val devices: List<DeviceRecord> = emptyList(),
    val syncProgress: SyncProgressState = SyncProgressState(),
    val activeModal: ActiveModal = ActiveModal.NONE,
    val activeDetailSaveKey: String? = null,
    val activeDetailGroupKey: String? = null,
    val detailVersions: List<SaveVersionInfo> = emptyList(),
    val detailLocalBackups: List<LocalBackupInfo> = emptyList(),
    val isLoadingVersions: Boolean = false,
    val customPaths: List<CustomScanPath> = emptyList(),
    val logs: List<SyncLogEntry> = emptyList(),
    val toastMessage: String? = null,
    val oneDriveDeviceCode: OneDriveDeviceCodeInfo? = null,
    val oneDriveAuthStatus: String = ""
) {
    val visibleGameGroupsInOpenConsole: List<com.savecube.threeds.model.GameSaveGroup>
        get() {
            val base = if (openConsole != null) {
                consoles.firstOrNull { it.consoleType == openConsole }?.gameGroups.orEmpty()
            } else {
                emptyList()
            }
            return base.filter { grp ->
                val matchPlayed = config.showPrepackagedSaves || grp.isPlayed
                val matchQuery = searchQuery.isBlank() ||
                    grp.gameName.contains(searchQuery, ignoreCase = true) ||
                    grp.allEntries.any {
                        it.subtitle.contains(searchQuery, ignoreCase = true) ||
                            it.fileName.contains(searchQuery, ignoreCase = true)
                    }
                val matchFilter = when (syncFilter) {
                    SyncFilter.ALL -> true
                    SyncFilter.PENDING -> grp.syncState != SyncState.SYNCED
                    SyncFilter.SYNCED -> grp.syncState == SyncState.SYNCED
                    SyncFilter.CONFLICT -> grp.syncState == SyncState.CONFLICT
                }
                matchPlayed && matchQuery && matchFilter
            }
        }

    val selectedConsoleSummary: ConsoleFolderSummary?
        get() = if (openConsole != null) {
            consoles.firstOrNull { it.consoleType == openConsole }
        } else {
            consoles.getOrNull(selectedFolderIndex)
        }

    val selectedGameGroup: com.savecube.threeds.model.GameSaveGroup?
        get() {
            if (activeDetailGroupKey != null) {
                consoles.asSequence().flatMap { it.gameGroups.asSequence() }
                    .firstOrNull { it.groupKey == activeDetailGroupKey }
                    ?.let { return it }
            }
            return if (openConsole != null) {
                visibleGameGroupsInOpenConsole.getOrNull(selectedSaveIndex)
            } else {
                null
            }
        }

    val selectedSaveEntry: SaveEntry?
        get() {
            if (activeDetailSaveKey != null) {
                allSaves.firstOrNull { it.saveKey == activeDetailSaveKey }?.let { return it }
            }
            return selectedGameGroup?.primarySave
        }

    val totalPlayedCount: Int get() = consoles.sumOf { it.playedCount }
    val totalPrepackagedCount: Int get() = consoles.sumOf { (it.totalCount - it.playedCount).coerceAtLeast(0) }
    val totalPendingCount: Int
        get() = consoles.sumOf { it.pendingUploadCount + it.pendingDownloadCount + it.conflictCount }

    val effectiveDualScreen: Boolean
        get() = when (layoutMode) {
            LayoutMode.DUAL_SCREEN -> hasSecondaryDisplay
            LayoutMode.AUTO -> hasSecondaryDisplay
            else -> false
        }
}

class AppStateHolder(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val configStore = ConfigStore(context)
    private val syncEngine = SyncEngine(context, configStore)

    private var cachedLocals: List<LocalSaveInfo> = emptyList()
    private var cachedRemotes: List<RemoteSaveMeta> = emptyList()
    private var cachedCoverResolver: CoverArtResolver? = null
    private var oneDrivePollJob: Job? = null
    private var toastJob: Job? = null
    private var activeSyncJob: Job? = null
    private var activeBackendRef: com.savecube.threeds.sync.CloudBackend? = null
    @Volatile private var syncPausedFlag: Boolean = false
    @Volatile var currentGridColumns: Int = 4

    // Analog stick / hat repeat state so joystick navigation feels crisp like a native 3DS Circle Pad!
    private var lastAxisDirKey: Int = 0
    private var stickRepeatJob: Job? = null
    private var lastExitBackPressMs: Long = 0L
    private var lastBackgroundedAtMs: Long = 0L
    private var lastAutoRefreshAtMs: Long = 0L
    private var activeRefreshJob: Job? = null
    private var leftTriggerLatched: Boolean = false
    private var rightTriggerLatched: Boolean = false
    private var lastTriggerZoomMs: Long = 0L

    fun onAppBackgrounded() {
        lastBackgroundedAtMs = android.os.SystemClock.uptimeMillis()
    }

    /**
     * Automatically rescans local & cloud saves when returning from playing an emulator,
     * so newly written saves are discovered immediately without restarting the app!
     */
    fun onAppForegrounded() {
        val now = android.os.SystemClock.uptimeMillis()
        if (lastBackgroundedAtMs > 0L && (now - lastBackgroundedAtMs) >= 1200L && (now - lastAutoRefreshAtMs) >= 3000L) {
            lastBackgroundedAtMs = 0L
            lastAutoRefreshAtMs = now
            if (!_uiState.value.syncProgress.active && !_uiState.value.isScanning) {
                refreshAll(connectCloud = true, userInitiated = false)
            }
        }
    }

    /**
     * Unified Back / B-button handler across both screens:
     * 1. Close modal if open
     * 2. Close console folder if open
     * 3. On root Home: first press shows double-back confirmation toast;
     *    second press within 2s triggers onConfirmExit() to close BOTH screens together!
     */
    fun handleBackAction(onConfirmExit: () -> Unit): Boolean {
        val s = _uiState.value
        if (s.activeModal != ActiveModal.NONE) {
            closeModal()
            return true
        }
        if (s.openConsole != null) {
            closeConsoleFolder()
            return true
        }
        val now = android.os.SystemClock.uptimeMillis()
        if (now - lastExitBackPressMs <= 2000L) {
            lastExitBackPressMs = 0L
            onConfirmExit()
        } else {
            lastExitBackPressMs = now
            showToast("再按一次返回退出云档盒")
        }
        return true
    }

    private val _uiState = MutableStateFlow(
        AppUiState(
            hasStoragePermission = checkStoragePermission(),
            config = configStore.loadConfig(),
            themeId = configStore.loadTheme(),
            layoutMode = configStore.loadLayoutMode(),
            gridDensity = configStore.loadGridDensity(),
            customPaths = configStore.loadCustomPaths()
        )
    )
    val uiState: StateFlow<AppUiState> = _uiState.asStateFlow()

    var onLayoutModeChangedCallback: ((LayoutMode) -> Unit)? = null

    init {
        addLog("INFO", "云档盒启动就绪 · 设备: ${_uiState.value.config.deviceName}")
        refreshAll(connectCloud = true)
    }

    fun checkStoragePermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            true
        }
    }

    fun updateStoragePermissionState() {
        val granted = checkStoragePermission()
        val prev = _uiState.value.hasStoragePermission
        _uiState.update { it.copy(hasStoragePermission = granted) }
        if (granted && !prev) {
            addLog("OK", "已获得全部文件访问权限，开始扫描本地机种存档")
            refreshAll(connectCloud = true)
        }
    }

    fun setHasSecondaryDisplay(available: Boolean) {
        _uiState.update { it.copy(hasSecondaryDisplay = available) }
    }

    fun showToast(msg: String) {
        toastJob?.cancel()
        _uiState.update { it.copy(toastMessage = msg) }
        toastJob = scope.launch {
            delay(2800)
            _uiState.update { if (it.toastMessage == msg) it.copy(toastMessage = null) else it }
        }
    }

    private fun addLog(level: String, msg: String) {
        _uiState.update { s ->
            val next = (listOf(SyncLogEntry(System.currentTimeMillis(), level, msg)) + s.logs).take(120)
            s.copy(logs = next)
        }
    }

    fun refreshAll(connectCloud: Boolean = true, userInitiated: Boolean = false) {
        if (activeRefreshJob?.isActive == true) {
            if (userInitiated) showToast("正在刷新中，请稍候…")
            return
        }
        if (userInitiated) {
            showToast("正在刷新本地与云端存档…")
        }
        activeRefreshJob = scope.launch {
            val perm = checkStoragePermission()
            _uiState.update { it.copy(hasStoragePermission = perm, isScanning = true) }

            val cloudJob = if (connectCloud) {
                launch {
                    val cfg = _uiState.value.config
                    val backend = syncEngine.buildBackend(cfg) { updated ->
                        configStore.saveConfig(updated)
                        _uiState.update { it.copy(config = updated) }
                    }
                    val health = backend.testConnection()
                    _uiState.update { it.copy(cloudHealth = health) }
                    if (health.connected) {
                        runCatching { backend.fetchManifest() }
                            .onSuccess { manifest ->
                                cachedRemotes = manifest.saves
                                if (manifest.saves.isEmpty()) {
                                    configStore.clearBaselines(cfg.activeBackend)
                                }
                                _uiState.update { it.copy(devices = manifest.devices) }
                                rebuildEntries()
                                addLog("OK", "云端索引拉取成功 (${cfg.activeBackend.shortLabel})：云端 ${manifest.saves.size} 个存档 · 延迟 ${health.latencyMs}ms")
                                launch { fetchMissingCloudCovers(backend, manifest.saves) }
                            }
                            .onFailure { e ->
                                addLog("WARN", "拉取云端索引失败: ${e.message}")
                            }
                    } else {
                        addLog("WARN", "云端未连接: ${health.message}")
                    }
                }
            } else null

            val customPaths = _uiState.value.customPaths
            val overrides = configStore.loadPlayedOverrides()
            val (locals, coverRes) = withContext(Dispatchers.IO) {
                if (perm) {
                    val cRes = CoverArtResolver.buildFromDevice()
                    val scanned = SaveScanner.scanAllLocalSaves(customPaths, overrides, cRes)
                    scanned to cRes
                } else {
                    emptyList<LocalSaveInfo>() to null
                }
            }
            cachedCoverResolver = coverRes
            cachedLocals = locals
            rebuildEntries()
            val playedCnt = locals.count { it.isPlayed }
            val preCnt = locals.size - playedCnt
            val coverCnt = locals.count { it.iconFilePath != null }
            addLog("INFO", "扫描完成：识别 ${playedCnt} 个已游玩存档、${preCnt} 个预置/空白存档，已匹配 ${coverCnt} 张游戏封面")

            cloudJob?.join()
            rebuildEntries()
            _uiState.update { it.copy(isScanning = false) }
            if (userInitiated) {
                val st = _uiState.value
                val pending = st.totalPendingCount
                val suffix = if (pending > 0) " · ${pending} 项待同步" else " · 均已同步"
                showToast("刷新完成：${st.totalPlayedCount} 个已游玩游戏$suffix")
            }
        }
    }

    private suspend fun fetchMissingCloudCovers(
        backend: com.savecube.threeds.sync.CloudBackend,
        remotes: List<RemoteSaveMeta>
    ) {
        var downloadedAny = false
        for (r in remotes) {
            if (!r.hasCover) continue
            val alreadyHasLocal = _uiState.value.allSaves.firstOrNull { it.saveKey == r.saveKey }?.iconFilePath != null
            if (alreadyHasLocal) continue
            val path = syncEngine.fetchCloudCoverIfMissing(backend, r.saveKey)
            if (path != null) {
                downloadedAny = true
            }
        }
        if (downloadedAny) {
            rebuildEntries()
        }
    }

    private fun rebuildEntries() {
        val cfg = _uiState.value.config
        val entries = syncEngine.reconcile(cachedLocals, cachedRemotes, cfg.activeBackend, cachedCoverResolver)
        val folders = syncEngine.groupByConsole(entries, cfg.syncOnlyPlayed, cfg.showPrepackagedSaves, cfg.skipOversizedOverMb)
        _uiState.update { s ->
            val clampedFolder = s.selectedFolderIndex.coerceIn(0, (folders.size - 1).coerceAtLeast(0))
            val openC = s.openConsole?.takeIf { oc -> folders.any { it.consoleType == oc } }
            val next = s.copy(
                allSaves = entries,
                consoles = folders,
                openConsole = openC,
                selectedFolderIndex = clampedFolder
            )
            val visCount = next.visibleGameGroupsInOpenConsole.size
            next.copy(selectedSaveIndex = s.selectedSaveIndex.coerceIn(0, (visCount - 1).coerceAtLeast(0)))
        }
    }

    fun selectFolder(index: Int) {
        _uiState.update { s ->
            if (s.consoles.isEmpty()) s else s.copy(selectedFolderIndex = index.coerceIn(0, s.consoles.lastIndex))
        }
    }

    fun openConsoleFolder(console: ConsoleType) {
        val idx = _uiState.value.consoles.indexOfFirst { it.consoleType == console }.coerceAtLeast(0)
        _uiState.update {
            it.copy(
                openConsole = console,
                selectedFolderIndex = idx,
                selectedSaveIndex = 0
            )
        }
    }

    fun closeConsoleFolder() {
        _uiState.update {
            it.copy(
                openConsole = null,
                selectedSaveIndex = 0,
                searchQuery = "",
                syncFilter = SyncFilter.ALL
            )
        }
    }

    fun selectSave(index: Int) {
        _uiState.update { s ->
            val maxIdx = (s.visibleGameGroupsInOpenConsole.size - 1).coerceAtLeast(0)
            s.copy(selectedSaveIndex = index.coerceIn(0, maxIdx))
        }
    }

    fun toggleShowPrepackaged() {
        val nextCfg = _uiState.value.config.copy(showPrepackagedSaves = !_uiState.value.config.showPrepackagedSaves)
        configStore.saveConfig(nextCfg)
        _uiState.update { it.copy(config = nextCfg) }
        rebuildEntries()
        showToast(if (nextCfg.showPrepackagedSaves) "已显示全部（含整合包预置存档）" else "已切换：仅展示实机游玩存档")
    }

    fun toggleSavePlayedStatus(entry: SaveEntry) {
        val nextPlayed = !entry.isPlayed
        configStore.setPlayedOverride(entry.saveKey, nextPlayed)
        cachedLocals = cachedLocals.map {
            if (it.saveKey == entry.saveKey) {
                it.copy(isPlayed = nextPlayed, playStatusLabel = if (nextPlayed) "手动纳入" else "手动排除")
            } else it
        }
        rebuildEntries()
        showToast(if (nextPlayed) "已将「${entry.gameName}」纳入同步列表" else "已将「${entry.gameName}」从自动同步排除")
    }

    fun openGameGroupDetail(group: com.savecube.threeds.model.GameSaveGroup) {
        val entry = group.primarySave
        _uiState.update {
            it.copy(
                activeDetailGroupKey = group.groupKey,
                activeDetailSaveKey = entry.saveKey,
                activeModal = ActiveModal.SAVE_DETAIL,
                detailVersions = emptyList(),
                detailLocalBackups = emptyList(),
                isLoadingVersions = true
            )
        }
        scope.launch {
            val localBackups = withContext(Dispatchers.IO) {
                SaveBundler.listSafetyBackups(entry.consoleType.id, entry.gameName)
            }
            _uiState.update { it.copy(detailLocalBackups = localBackups) }

            val cfg = _uiState.value.config
            val backend = syncEngine.buildBackend(cfg) { updated ->
                configStore.saveConfig(updated)
                _uiState.update { it.copy(config = updated) }
            }
            val versions = runCatching { backend.listVersions(entry.saveKey) }.getOrDefault(emptyList())
            _uiState.update { it.copy(detailVersions = versions, isLoadingVersions = false) }
        }
    }

    fun restoreFromLocalBackup(entry: SaveEntry, backup: LocalBackupInfo) {
        scope.launch {
            val targetPath = entry.localAbsolutePath
                ?: syncEngine.resolveTargetPathForRemote(entry.saveKey, entry.isBundle).absolutePath
            runCatching {
                withContext(Dispatchers.IO) {
                    SaveBundler.restoreSafetyBackup(backup.filePath, targetPath, entry.isBundle)
                }
            }.onSuccess {
                addLog("OK", "已从本地安全备份还原：${entry.gameName} (${backup.displayName})")
                showToast("已从本地备份还原：${entry.gameName}")
                refreshAll(connectCloud = true)
            }.onFailure { e ->
                addLog("ERR", "本地备份还原失败: ${e.message}")
                showToast("还原失败：${e.message?.take(40)}")
            }
        }
    }

    fun openModal(modal: ActiveModal) {
        _uiState.update { it.copy(activeModal = modal) }
    }

    fun closeModal() {
        oneDrivePollJob?.cancel()
        _uiState.update { it.copy(activeModal = ActiveModal.NONE, activeDetailSaveKey = null, activeDetailGroupKey = null) }
    }

    fun setSearchQuery(q: String) {
        _uiState.update { it.copy(searchQuery = q, selectedSaveIndex = 0) }
    }

    fun setSyncFilter(filter: SyncFilter) {
        _uiState.update { it.copy(syncFilter = filter, selectedSaveIndex = 0) }
    }

    fun cycleGridDensity(delta: Int = 1) {
        val next = ((_uiState.value.gridDensity - 1 + delta + 4) % 4) + 1
        configStore.saveGridDensity(next)
        _uiState.update { it.copy(gridDensity = next) }
    }

    /**
     * Smooth clamped linear icon-size stepping for L2/R2 analog & digital triggers:
     * L2 (+1) -> smaller icons (more columns), R2 (-1) -> larger icons (fewer columns).
     */
    fun zoomGridClamped(delta: Int) {
        val now = android.os.SystemClock.uptimeMillis()
        if (now - lastTriggerZoomMs < 150L) return
        val cur = _uiState.value.gridDensity
        val next = (cur + delta).coerceIn(1, 4)
        if (next != cur) {
            lastTriggerZoomMs = now
            configStore.saveGridDensity(next)
            _uiState.update { it.copy(gridDensity = next) }
        }
    }

    fun handleGamepadTriggers(leftTrig: Float, rightTrig: Float) {
        if (_uiState.value.activeModal != ActiveModal.NONE) {
            leftTriggerLatched = false
            rightTriggerLatched = false
            return
        }
        if (leftTrig > 0.55f && !leftTriggerLatched) {
            leftTriggerLatched = true
            zoomGridClamped(+1) // L2: zoom out (smaller icons, more per row)
        } else if (leftTrig < 0.22f) {
            leftTriggerLatched = false
        }
        if (rightTrig > 0.55f && !rightTriggerLatched) {
            rightTriggerLatched = true
            zoomGridClamped(-1) // R2: zoom in (larger icons, fewer per row)
        } else if (rightTrig < 0.22f) {
            rightTriggerLatched = false
        }
    }

    fun setTheme(theme: ThreeDsThemeId) {
        configStore.saveTheme(theme)
        _uiState.update { it.copy(themeId = theme) }
        showToast("已切换主题：${theme.displayName}")
    }

    fun setLayoutMode(mode: LayoutMode) {
        configStore.saveLayoutMode(mode)
        _uiState.update { it.copy(layoutMode = mode) }
        onLayoutModeChangedCallback?.invoke(mode)
        showToast("屏幕布局：${mode.displayName}")
    }

    fun saveCloudConfig(newConfig: CloudConfig, testAfter: Boolean = true) {
        configStore.saveConfig(newConfig)
        _uiState.update { it.copy(config = newConfig) }
        rebuildEntries()
        addLog("INFO", "已保存配置 · 当前云端: ${newConfig.activeBackend.displayName}")
        if (testAfter) {
            refreshAll(connectCloud = true)
        }
    }

    fun testCloudConnectionOnly(candidate: CloudConfig) {
        scope.launch {
            _uiState.update {
                it.copy(cloudHealth = CloudHealthInfo(false, candidate.activeBackend, "正在连接测试…"))
            }
            val backend = syncEngine.buildBackend(candidate) { updated ->
                configStore.saveConfig(updated)
                _uiState.update { it.copy(config = updated) }
            }
            val health = backend.testConnection()
            _uiState.update { it.copy(cloudHealth = health) }
            showToast(if (health.connected) "连接成功 (${health.latencyMs}ms)" else health.message)
        }
    }

    fun addCustomPath(consoleId: String, label: String, path: String, isDirPerGame: Boolean) {
        if (path.isBlank()) return
        val next = _uiState.value.customPaths + CustomScanPath(
            id = UUID.randomUUID().toString().take(8),
            consoleId = consoleId,
            label = label.ifBlank { "自定义" },
            path = path.trim(),
            isDirectoryPerGame = isDirPerGame
        )
        configStore.saveCustomPaths(next)
        _uiState.update { it.copy(customPaths = next) }
        refreshAll(connectCloud = false)
        showToast("已添加自定义存档目录")
    }

    fun removeCustomPath(id: String) {
        val next = _uiState.value.customPaths.filterNot { it.id == id }
        configStore.saveCustomPaths(next)
        _uiState.update { it.copy(customPaths = next) }
        refreshAll(connectCloud = false)
    }

    fun startOneDriveDeviceLogin(clientId: String, basePath: String) {
        if (clientId.isBlank()) {
            showToast("请先填写 Azure 应用 Client ID")
            return
        }
        oneDrivePollJob?.cancel()
        val updatedCfg = _uiState.value.config.copy(
            oneDriveClientId = clientId.trim(),
            oneDriveBasePath = basePath.trim().ifEmpty { "/SaveCube3DS" }
        )
        configStore.saveConfig(updatedCfg)
        _uiState.update {
            it.copy(
                config = updatedCfg,
                oneDriveDeviceCode = null,
                oneDriveAuthStatus = "正在请求微软设备登录码…"
            )
        }
        oneDrivePollJob = scope.launch {
            runCatching { OneDriveBackend.requestDeviceCode(clientId) }
                .onSuccess { dc ->
                    _uiState.update {
                        it.copy(
                            oneDriveDeviceCode = dc,
                            oneDriveAuthStatus = "请在浏览器打开 ${dc.verificationUri} 并输入验证码 ${dc.userCode}"
                        )
                    }
                    val deadline = System.currentTimeMillis() + dc.expiresInSec * 1000L
                    while (System.currentTimeMillis() < deadline) {
                        delay(dc.intervalSec.coerceAtLeast(4) * 1000L)
                        val tokenRes = runCatching {
                            OneDriveBackend.pollDeviceCodeToken(clientId, dc.deviceCode)
                        }
                        if (tokenRes.isFailure) {
                            _uiState.update { it.copy(oneDriveAuthStatus = tokenRes.exceptionOrNull()?.message ?: "授权取消") }
                            break
                        }
                        val triple = tokenRes.getOrNull()
                        if (triple != null) {
                            val (access, refresh, expiresAt) = triple
                            val authedCfg = _uiState.value.config.copy(
                                activeBackend = CloudBackendType.ONEDRIVE,
                                oneDriveAccessToken = access,
                                oneDriveRefreshToken = refresh,
                                oneDriveExpiresAtMs = expiresAt
                            )
                            configStore.saveConfig(authedCfg)
                            _uiState.update {
                                it.copy(
                                    config = authedCfg,
                                    oneDriveDeviceCode = null,
                                    oneDriveAuthStatus = "OneDrive 授权成功！"
                                )
                            }
                            showToast("OneDrive 已连接！")
                            refreshAll(connectCloud = true)
                            break
                        }
                    }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(oneDriveAuthStatus = e.message ?: "请求设备码失败") }
                }
        }
    }

    fun togglePauseSync() {
        if (!_uiState.value.syncProgress.active) return
        syncPausedFlag = !syncPausedFlag
        _uiState.update { it.copy(syncProgress = it.syncProgress.copy(paused = syncPausedFlag)) }
        showToast(if (syncPausedFlag) "已暂停同步（点击继续恢复）" else "已恢复同步")
    }

    fun stopSync() {
        syncPausedFlag = false
        activeBackendRef?.cancelAllRequests()
        activeSyncJob?.cancel()
        activeSyncJob = null
        activeBackendRef = null
        _uiState.update { it.copy(syncProgress = SyncProgressState()) }
        addLog("WARN", "用户已手动停止当前同步任务")
        showToast("已停止同步")
    }

    fun deleteCloudOnly(entry: SaveEntry) {
        if (_uiState.value.syncProgress.active) return
        scope.launch {
            val cfg = _uiState.value.config
            val backend = syncEngine.buildBackend(cfg) { updated ->
                configStore.saveConfig(updated)
                _uiState.update { it.copy(config = updated) }
            }
            runCatching { syncEngine.deleteRemoteSave(backend, entry) }
                .onSuccess { ok ->
                    if (ok) {
                        cachedRemotes = cachedRemotes.filterNot { it.saveKey == entry.saveKey }
                        rebuildEntries()
                        if (_uiState.value.activeDetailSaveKey == entry.saveKey && entry.localAbsolutePath == null) {
                            closeModal()
                        } else {
                            _uiState.update { it.copy(detailVersions = emptyList()) }
                        }
                        addLog("OK", "已删除云端存档：${entry.consoleType.shortName} · ${entry.gameName}")
                        showToast("已删除云端存档：${entry.gameName}")
                    } else {
                        showToast("删除云端存档失败")
                    }
                }
                .onFailure { e ->
                    addLog("ERR", "删除云端失败: ${e.message}")
                    showToast("删除失败：${e.message?.take(36)}")
                }
        }
    }

    fun deleteLocalOnly(entry: SaveEntry) {
        if (_uiState.value.syncProgress.active) return
        scope.launch {
            val cfg = _uiState.value.config
            runCatching {
                withContext(Dispatchers.IO) {
                    syncEngine.deleteLocalSave(entry, cfg.autoBackupBeforeOverwrite)
                }
            }.onSuccess { bk ->
                cachedLocals = cachedLocals.filterNot { it.saveKey == entry.saveKey }
                rebuildEntries()
                if (_uiState.value.activeDetailSaveKey == entry.saveKey && entry.remote == null) {
                    closeModal()
                }
                val note = if (bk != null) "（已留存本地安全备份）" else ""
                addLog("OK", "已删除本地存档：${entry.gameName}$note")
                showToast("已删除本地存档$note")
            }.onFailure { e ->
                addLog("ERR", "删除本地失败: ${e.message}")
                showToast("删除本地失败：${e.message?.take(36)}")
            }
        }
    }

    fun deleteBothLocalAndCloud(entry: SaveEntry) {
        if (_uiState.value.syncProgress.active) return
        scope.launch {
            val cfg = _uiState.value.config
            if (entry.remote != null) {
                val backend = syncEngine.buildBackend(cfg) { updated ->
                    configStore.saveConfig(updated)
                    _uiState.update { it.copy(config = updated) }
                }
                runCatching { syncEngine.deleteRemoteSave(backend, entry) }
                cachedRemotes = cachedRemotes.filterNot { it.saveKey == entry.saveKey }
            }
            if (entry.localAbsolutePath != null) {
                runCatching {
                    withContext(Dispatchers.IO) {
                        syncEngine.deleteLocalSave(entry, cfg.autoBackupBeforeOverwrite)
                    }
                }
                cachedLocals = cachedLocals.filterNot { it.saveKey == entry.saveKey }
            }
            rebuildEntries()
            closeModal()
            addLog("OK", "已双端删除存档：${entry.gameName}")
            showToast("已删除本地与云端存档：${entry.gameName}")
        }
    }

    fun uploadSingleSave(entry: SaveEntry) {
        if (_uiState.value.syncProgress.active) return
        syncPausedFlag = false
        activeSyncJob = scope.launch {
            _uiState.update {
                it.copy(syncProgress = SyncProgressState(true, false, "正在上传存档", entry.gameName, 0, 1))
            }
            val cfg = _uiState.value.config
            val backend = syncEngine.buildBackend(cfg) { updated ->
                configStore.saveConfig(updated)
                _uiState.update { it.copy(config = updated) }
            }
            activeBackendRef = backend
            try {
                runCatching { syncEngine.uploadEntry(backend, entry) }
                    .onSuccess { meta ->
                        cachedRemotes = cachedRemotes.filterNot { it.saveKey == meta.saveKey } + meta
                        rebuildEntries()
                        addLog("OK", "上传成功：${entry.consoleType.shortName} · ${entry.gameName} (v${meta.version})")
                        showToast("已上传：${entry.gameName}")
                        if (_uiState.value.activeDetailSaveKey == entry.saveKey) {
                            val vers = runCatching { backend.listVersions(entry.saveKey) }.getOrDefault(emptyList())
                            _uiState.update { it.copy(detailVersions = vers) }
                        }
                    }
                    .onFailure { e ->
                        if (e !is kotlinx.coroutines.CancellationException) {
                            addLog("ERR", "上传失败 ${entry.gameName}: ${e.message}")
                            showToast("上传失败：${e.message?.take(42)}")
                        }
                    }
            } finally {
                activeBackendRef = null
                _uiState.update { it.copy(syncProgress = SyncProgressState()) }
            }
        }
    }

    fun downloadSingleSave(entry: SaveEntry, version: Int? = null) {
        if (_uiState.value.syncProgress.active) return
        syncPausedFlag = false
        activeSyncJob = scope.launch {
            _uiState.update {
                it.copy(
                    syncProgress = SyncProgressState(
                        active = true,
                        paused = false,
                        title = if (version != null) "正在回滚 v$version" else "正在拉取云端存档",
                        detail = entry.gameName,
                        current = 0,
                        total = 1
                    )
                )
            }
            val cfg = _uiState.value.config
            val backend = syncEngine.buildBackend(cfg) { updated ->
                configStore.saveConfig(updated)
                _uiState.update { it.copy(config = updated) }
            }
            activeBackendRef = backend
            try {
                runCatching { syncEngine.downloadEntry(backend, entry, cfg, version) }
                    .onSuccess { (_, backupFile) ->
                        val backupNote = if (backupFile != null) "（已自动备份原本地存档）" else ""
                        addLog("OK", "拉取成功：${entry.consoleType.shortName} · ${entry.gameName}$backupNote")
                        showToast("已同步到本地：${entry.gameName}$backupNote")
                        refreshAll(connectCloud = true)
                        if (_uiState.value.activeDetailSaveKey == entry.saveKey) {
                            val bks = withContext(Dispatchers.IO) {
                                SaveBundler.listSafetyBackups(entry.consoleType.id, entry.gameName)
                            }
                            _uiState.update { it.copy(detailLocalBackups = bks) }
                        }
                    }
                    .onFailure { e ->
                        if (e !is kotlinx.coroutines.CancellationException) {
                            addLog("ERR", "拉取失败 ${entry.gameName}: ${e.message}")
                            showToast("下载失败：${e.message?.take(42)}")
                        }
                    }
            } finally {
                activeBackendRef = null
                _uiState.update { it.copy(syncProgress = SyncProgressState()) }
            }
        }
    }

    fun smartSyncSingle(entry: SaveEntry) {
        when (entry.syncState) {
            SyncState.LOCAL_ONLY, SyncState.LOCAL_NEWER -> uploadSingleSave(entry)
            SyncState.CLOUD_ONLY, SyncState.CLOUD_NEWER -> downloadSingleSave(entry)
            SyncState.CONFLICT -> {
                _uiState.value.consoles.asSequence().flatMap { it.gameGroups.asSequence() }
                    .firstOrNull { g -> g.allEntries.any { it.saveKey == entry.saveKey } }
                    ?.let { openGameGroupDetail(it) }
            }
            SyncState.SYNCED -> uploadSingleSave(entry)
            SyncState.SYNCING -> Unit
        }
    }

    fun smartSyncGameGroup(group: com.savecube.threeds.model.GameSaveGroup) {
        if (group.syncState == SyncState.CONFLICT) {
            openGameGroupDetail(group)
            return
        }
        if (group.allEntries.size == 1) {
            smartSyncSingle(group.primarySave)
        } else {
            syncBatch(group.allEntries, "同步 ${group.gameName}", ignorePlayedFilter = true)
        }
    }

    fun uploadGameGroup(group: com.savecube.threeds.model.GameSaveGroup) {
        val uploadables = group.allEntries.filter { it.localAbsolutePath != null }
        if (uploadables.size <= 1) {
            uploadables.firstOrNull()?.let { uploadSingleSave(it) }
            return
        }
        if (_uiState.value.syncProgress.active) return
        syncPausedFlag = false
        activeSyncJob = scope.launch {
            val cfg = _uiState.value.config
            val backend = syncEngine.buildBackend(cfg) { updated ->
                configStore.saveConfig(updated)
                _uiState.update { it.copy(config = updated) }
            }
            activeBackendRef = backend
            var ok = 0
            try {
                for ((idx, item) in uploadables.withIndex()) {
                    while (syncPausedFlag) delay(200)
                    _uiState.update {
                        it.copy(syncProgress = SyncProgressState(true, syncPausedFlag, "上传 ${group.gameName}", item.slotLabel.ifBlank { item.fileName }, idx, uploadables.size))
                    }
                    val meta = syncEngine.uploadEntry(backend, item)
                    cachedRemotes = cachedRemotes.filterNot { it.saveKey == meta.saveKey } + meta
                    ok++
                }
                addLog("OK", "已上传 ${group.gameName}（原生存档+即时存档共 $ok 项）")
                showToast("已上传 ${group.gameName} ($ok 项)")
                refreshAll(connectCloud = true)
            } catch (e: Exception) {
                if (e !is kotlinx.coroutines.CancellationException) {
                    addLog("ERR", "上传失败 ${group.gameName}: ${e.message}")
                    showToast("上传失败：${e.message?.take(38)}")
                }
            } finally {
                activeBackendRef = null
                syncPausedFlag = false
                _uiState.update { it.copy(syncProgress = SyncProgressState()) }
            }
        }
    }

    fun downloadGameGroup(group: com.savecube.threeds.model.GameSaveGroup) {
        val downloadables = group.allEntries.filter { it.remote != null }
        if (downloadables.size <= 1) {
            downloadables.firstOrNull()?.let { downloadSingleSave(it, null) }
            return
        }
        if (_uiState.value.syncProgress.active) return
        syncPausedFlag = false
        activeSyncJob = scope.launch {
            val cfg = _uiState.value.config
            val backend = syncEngine.buildBackend(cfg) { updated ->
                configStore.saveConfig(updated)
                _uiState.update { it.copy(config = updated) }
            }
            activeBackendRef = backend
            var ok = 0
            try {
                for ((idx, item) in downloadables.withIndex()) {
                    while (syncPausedFlag) delay(200)
                    _uiState.update {
                        it.copy(syncProgress = SyncProgressState(true, syncPausedFlag, "拉取 ${group.gameName}", item.slotLabel.ifBlank { item.fileName }, idx, downloadables.size))
                    }
                    syncEngine.downloadEntry(backend, item, cfg, null)
                    ok++
                }
                addLog("OK", "已拉取 ${group.gameName}（原生存档+即时存档共 $ok 项）")
                showToast("已拉取 ${group.gameName} ($ok 项，原本地档已自动备份)")
                refreshAll(connectCloud = true)
            } catch (e: Exception) {
                if (e !is kotlinx.coroutines.CancellationException) {
                    addLog("ERR", "拉取失败 ${group.gameName}: ${e.message}")
                    showToast("拉取失败：${e.message?.take(38)}")
                }
            } finally {
                activeBackendRef = null
                syncPausedFlag = false
                _uiState.update { it.copy(syncProgress = SyncProgressState()) }
            }
        }
    }

    fun syncConsole(console: ConsoleType) {
        val targets = _uiState.value.consoles
            .firstOrNull { it.consoleType == console }
            ?.gameGroups
            ?.flatMap { it.syncableEntries }
            .orEmpty()
        syncBatch(targets, "同步 ${console.displayName}", ignorePlayedFilter = true)
    }

    fun syncAllSaves() {
        val targets = _uiState.value.consoles
            .flatMap { it.gameGroups }
            .flatMap { it.syncableEntries }
        syncBatch(targets, "同步已游玩存档", ignorePlayedFilter = true)
    }

    private fun syncBatch(entries: List<SaveEntry>, title: String, ignorePlayedFilter: Boolean = false) {
        if (_uiState.value.syncProgress.active) return
        val cfg = _uiState.value.config
        val maxBytes = cfg.skipOversizedOverMb.toLong() * 1024L * 1024L

        val filteredByPlayed = if (cfg.syncOnlyPlayed && !ignorePlayedFilter) entries.filter { it.isPlayed } else entries
        val skippedPrepackaged = entries.size - filteredByPlayed.size
        val conflicts = filteredByPlayed.count { it.syncState == SyncState.CONFLICT }

        val actionable = filteredByPlayed.filter {
            it.syncState in setOf(
                SyncState.LOCAL_ONLY,
                SyncState.LOCAL_NEWER,
                SyncState.CLOUD_ONLY,
                SyncState.CLOUD_NEWER
            ) && (it.displaySizeBytes <= maxBytes)
        }
        val skippedOversized = filteredByPlayed.count {
            it.syncState != SyncState.SYNCED && it.displaySizeBytes > maxBytes
        }

        if (actionable.isEmpty()) {
            val msg = when {
                conflicts > 0 -> "有 $conflicts 项冲突存档需手动确认新旧方向"
                skippedOversized > 0 -> "常规游玩存档均已同步（跳过 $skippedOversized 个超限包）"
                else -> "全部已游玩存档均为最新状态！"
            }
            showToast(msg)
            return
        }

        syncPausedFlag = false
        activeSyncJob = scope.launch {
            val backend = syncEngine.buildBackend(cfg) { updated ->
                configStore.saveConfig(updated)
                _uiState.update { it.copy(config = updated) }
            }
            activeBackendRef = backend
            var okCount = 0
            var failCount = 0
            try {
                for ((idx, entry) in actionable.withIndex()) {
                    while (syncPausedFlag) {
                        delay(200)
                    }
                    _uiState.update {
                        it.copy(
                            syncProgress = SyncProgressState(
                                active = true,
                                paused = syncPausedFlag,
                                title = title,
                                detail = "${entry.consoleType.shortName} · ${entry.gameName}",
                                current = idx,
                                total = actionable.size
                            )
                        )
                    }
                    val res = runCatching {
                        when (entry.syncState) {
                            SyncState.LOCAL_ONLY, SyncState.LOCAL_NEWER -> {
                                val meta = syncEngine.uploadEntry(backend, entry)
                                cachedRemotes = cachedRemotes.filterNot { it.saveKey == meta.saveKey } + meta
                            }
                            SyncState.CLOUD_ONLY, SyncState.CLOUD_NEWER -> {
                                syncEngine.downloadEntry(backend, entry, cfg)
                            }
                            else -> Unit
                        }
                    }
                    if (res.isSuccess) {
                        okCount++
                    } else if (res.exceptionOrNull() is kotlinx.coroutines.CancellationException) {
                        throw res.exceptionOrNull()!!
                    } else {
                        failCount++
                        addLog("ERR", "同步失败 ${entry.gameName}: ${res.exceptionOrNull()?.message}")
                    }
                }
                val extra = buildString {
                    if (skippedPrepackaged > 0) append("，已跳过预置/空白 ${skippedPrepackaged} 项")
                    if (conflicts > 0) append("，${conflicts} 项冲突待手动确认")
                }
                addLog("OK", "$title 完成：成功 $okCount 项，失败 $failCount 项$extra")
                showToast("同步完成：$okCount 成功" + if (conflicts > 0) " · $conflicts 项冲突待确认" else "")
                refreshAll(connectCloud = true)
            } finally {
                activeBackendRef = null
                syncPausedFlag = false
                _uiState.update { it.copy(syncProgress = SyncProgressState()) }
            }
        }
    }

    /**
     * Native 3DS Circle Pad / Analog Stick + D-pad Hat handler with deadzone & crisp repeat!
     */
    fun handleGamepadAxis(axisX: Float, axisY: Float, hatX: Float, hatY: Float): Boolean {
        if (_uiState.value.activeModal != ActiveModal.NONE) {
            stopStickRepeat()
            return false
        }
        val deadzone = 0.48f
        val dx = when {
            hatX > 0.5f || axisX > deadzone -> 1
            hatX < -0.5f || axisX < -deadzone -> -1
            else -> 0
        }
        val dy = when {
            hatY > 0.5f || axisY > deadzone -> 1
            hatY < -0.5f || axisY < -deadzone -> -1
            else -> 0
        }

        val dirKey = when {
            kotlin.math.abs(axisX) >= kotlin.math.abs(axisY) && dx != 0 ->
                if (dx > 0) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT
            dy != 0 ->
                if (dy > 0) KeyEvent.KEYCODE_DPAD_DOWN else KeyEvent.KEYCODE_DPAD_UP
            dx != 0 ->
                if (dx > 0) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT
            else -> 0
        }

        if (dirKey == 0) {
            stopStickRepeat()
            return true // Consume neutral stick event so Compose focus never jumps!
        }

        if (dirKey != lastAxisDirKey) {
            lastAxisDirKey = dirKey
            handleKeyDown(dirKey, currentGridColumns)
            stickRepeatJob?.cancel()
            stickRepeatJob = scope.launch {
                delay(280)
                while (lastAxisDirKey == dirKey && _uiState.value.activeModal == ActiveModal.NONE) {
                    handleKeyDown(dirKey, currentGridColumns)
                    delay(145)
                }
            }
        }
        return true
    }

    private fun stopStickRepeat() {
        lastAxisDirKey = 0
        stickRepeatJob?.cancel()
        stickRepeatJob = null
    }

    fun handleKeyDown(keyCode: Int, gridColumns: Int = 4): Boolean {
        val s = _uiState.value
        if (s.activeModal != ActiveModal.NONE) {
            if (keyCode == KeyEvent.KEYCODE_BUTTON_B || keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_ESCAPE) {
                closeModal()
                return true
            }
            return false
        }

        val isFolderView = s.openConsole == null
        val itemCount = if (isFolderView) s.consoles.size else s.visibleGameGroupsInOpenConsole.size
        val curIdx = if (isFolderView) s.selectedFolderIndex else s.selectedSaveIndex

        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                if (itemCount > 0) {
                    val next = (curIdx + 1).coerceAtMost(itemCount - 1)
                    if (isFolderView) selectFolder(next) else selectSave(next)
                }
                return true
            }
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                if (itemCount > 0) {
                    val next = (curIdx - 1).coerceAtLeast(0)
                    if (isFolderView) selectFolder(next) else selectSave(next)
                }
                return true
            }
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                if (itemCount > 0) {
                    val next = (curIdx + gridColumns).coerceAtMost(itemCount - 1)
                    if (isFolderView) selectFolder(next) else selectSave(next)
                }
                return true
            }
            KeyEvent.KEYCODE_DPAD_UP -> {
                if (itemCount > 0) {
                    val next = (curIdx - gridColumns).coerceAtLeast(0)
                    if (isFolderView) selectFolder(next) else selectSave(next)
                }
                return true
            }
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_DPAD_CENTER -> {
                if (isFolderView) {
                    s.consoles.getOrNull(curIdx)?.let { openConsoleFolder(it.consoleType) }
                } else {
                    s.visibleGameGroupsInOpenConsole.getOrNull(curIdx)?.let { openGameGroupDetail(it) }
                }
                return true
            }
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK -> {
                if (!isFolderView) {
                    closeConsoleFolder()
                    return true
                }
                return false
            }
            KeyEvent.KEYCODE_BUTTON_X -> {
                if (isFolderView) {
                    s.consoles.getOrNull(curIdx)?.let { syncConsole(it.consoleType) } ?: syncAllSaves()
                } else {
                    s.visibleGameGroupsInOpenConsole.getOrNull(curIdx)?.let { smartSyncGameGroup(it) }
                }
                return true
            }
            KeyEvent.KEYCODE_BUTTON_Y -> {
                openModal(ActiveModal.CLOUD_CONFIG)
                return true
            }
            KeyEvent.KEYCODE_BUTTON_L2 -> {
                zoomGridClamped(+1)
                return true
            }
            KeyEvent.KEYCODE_BUTTON_R2 -> {
                zoomGridClamped(-1)
                return true
            }
            KeyEvent.KEYCODE_BUTTON_L1 -> {
                if (!isFolderView && s.consoles.isNotEmpty()) {
                    val prev = (s.selectedFolderIndex - 1 + s.consoles.size) % s.consoles.size
                    openConsoleFolder(s.consoles[prev].consoleType)
                } else {
                    cycleGridDensity(-1)
                }
                return true
            }
            KeyEvent.KEYCODE_BUTTON_R1 -> {
                if (!isFolderView && s.consoles.isNotEmpty()) {
                    val next = (s.selectedFolderIndex + 1) % s.consoles.size
                    openConsoleFolder(s.consoles[next].consoleType)
                } else {
                    cycleGridDensity(1)
                }
                return true
            }
            KeyEvent.KEYCODE_BUTTON_START -> {
                openModal(ActiveModal.SETTINGS)
                return true
            }
            KeyEvent.KEYCODE_BUTTON_SELECT -> {
                val modes = LayoutMode.entries
                val next = modes[(modes.indexOf(s.layoutMode) + 1) % modes.size]
                setLayoutMode(next)
                return true
            }
        }
        return false
    }
}
