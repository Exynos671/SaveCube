package com.savecube.threeds.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.savecube.threeds.model.CloudBackendType
import com.savecube.threeds.model.CloudConfig
import com.savecube.threeds.model.ConsoleType
import com.savecube.threeds.model.LayoutMode
import com.savecube.threeds.model.LocalBackupInfo
import com.savecube.threeds.model.SaveEntry
import com.savecube.threeds.model.ThreeDsThemeId
import com.savecube.threeds.state.ActiveModal
import com.savecube.threeds.state.AppUiState
import com.savecube.threeds.state.SyncFilter
import com.savecube.threeds.sync.SyncEngine
import com.savecube.threeds.ui.components.SyncStateChip
import com.savecube.threeds.ui.components.ThreeDsActionButton
import com.savecube.threeds.ui.components.formatBytes
import com.savecube.threeds.ui.components.formatDateTimeFull
import com.savecube.threeds.ui.components.formatTimeShort
import com.savecube.threeds.ui.theme.LocalThreeDsPalette

@Composable
fun ActiveModalOverlay(
    state: AppUiState,
    onClose: () -> Unit,
    onSaveCloudConfig: (CloudConfig) -> Unit,
    onTestCloudConfig: (CloudConfig) -> Unit,
    onStartOneDriveLogin: (String, String) -> Unit,
    onUploadSave: (SaveEntry) -> Unit,
    onDownloadSave: (SaveEntry, Int?) -> Unit,
    onUploadGameGroup: (com.savecube.threeds.model.GameSaveGroup) -> Unit,
    onDownloadGameGroup: (com.savecube.threeds.model.GameSaveGroup) -> Unit,
    onDeleteCloudOnly: (SaveEntry) -> Unit,
    onDeleteLocalOnly: (SaveEntry) -> Unit,
    onDeleteBoth: (SaveEntry) -> Unit,
    onRestoreLocalBackup: (SaveEntry, LocalBackupInfo) -> Unit,
    onToggleSavePlayed: (SaveEntry) -> Unit,
    onSetTheme: (ThreeDsThemeId) -> Unit,
    onSetLayoutMode: (LayoutMode) -> Unit,
    onAddCustomPath: (String, String, String, Boolean) -> Unit,
    onRemoveCustomPath: (String) -> Unit,
    onSetSearchQuery: (String) -> Unit,
    onSetFilter: (SyncFilter) -> Unit,
    onRequestStoragePermission: () -> Unit
) {
    val visible = state.activeModal != ActiveModal.NONE
    var lastModal by remember { mutableStateOf(ActiveModal.NONE) }
    if (visible) lastModal = state.activeModal

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(200)),
        exit = fadeOut(tween(160))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.48f))
                .clickable(onClick = onClose)
                .padding(14.dp),
            contentAlignment = Alignment.Center
        ) {
            val palette = LocalThreeDsPalette.current
            Column(
                modifier = Modifier
                    .animateEnterExit(
                        enter = scaleIn(initialScale = 0.90f, animationSpec = tween(220, easing = FastOutSlowInEasing)),
                        exit = scaleOut(targetScale = 0.92f, animationSpec = tween(150))
                    )
                    .fillMaxWidth(0.95f)
                    .fillMaxHeight(0.92f)
                    .shadow(16.dp, RoundedCornerShape(20.dp))
                    .clip(RoundedCornerShape(20.dp))
                    .background(palette.canvasBg)
                    .border(2.dp, palette.accentBarBorder.copy(alpha = 0.65f), RoundedCornerShape(20.dp))
                    .clickable(enabled = false) {}
            ) {
                val modalToShow = if (visible) state.activeModal else lastModal
                val headerTitle = when (modalToShow) {
                    ActiveModal.CLOUD_CONFIG -> "云端存储配置 (服务器 / WebDAV / OneDrive)"
                    ActiveModal.SAVE_DETAIL -> "存档新旧对比、同步与备份恢复"
                    ActiveModal.SETTINGS -> "显示适配、游玩识别与目录设置"
                    ActiveModal.LOGS_AND_DEVICES -> "同步日志与关联掌机"
                    ActiveModal.SEARCH_FILTER -> "搜索与状态筛选"
                    ActiveModal.NONE -> ""
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(palette.accentBarTop, palette.accentBarBottom)))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = headerTitle,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.22f))
                            .clickable(onClick = onClose),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "关闭", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(14.dp)
                ) {
                    when (modalToShow) {
                        ActiveModal.CLOUD_CONFIG -> CloudConfigModalBody(
                            state = state,
                            onSave = {
                                onSaveCloudConfig(it)
                                onClose()
                            },
                            onTest = onTestCloudConfig,
                            onStartOneDriveLogin = onStartOneDriveLogin
                        )
                        ActiveModal.SAVE_DETAIL -> SaveDetailModalBody(
                            state = state,
                            onUpload = onUploadSave,
                            onDownload = onDownloadSave,
                            onUploadGroup = onUploadGameGroup,
                            onDownloadGroup = onDownloadGameGroup,
                            onDeleteCloudOnly = onDeleteCloudOnly,
                            onDeleteLocalOnly = onDeleteLocalOnly,
                            onDeleteBoth = onDeleteBoth,
                            onRestoreLocalBackup = onRestoreLocalBackup,
                            onToggleSavePlayed = onToggleSavePlayed
                        )
                        ActiveModal.SETTINGS -> SettingsModalBody(
                            state = state,
                            onSetTheme = onSetTheme,
                            onSetLayoutMode = onSetLayoutMode,
                            onSaveConfig = onSaveCloudConfig,
                            onAddCustomPath = onAddCustomPath,
                            onRemoveCustomPath = onRemoveCustomPath,
                            onRequestStoragePermission = onRequestStoragePermission
                        )
                        ActiveModal.LOGS_AND_DEVICES -> LogsAndDevicesModalBody(state = state)
                        ActiveModal.SEARCH_FILTER -> SearchFilterModalBody(
                            state = state,
                            onSetSearchQuery = onSetSearchQuery,
                            onSetFilter = onSetFilter,
                            onClose = onClose
                        )
                        ActiveModal.NONE -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun CloudConfigModalBody(
    state: AppUiState,
    onSave: (CloudConfig) -> Unit,
    onTest: (CloudConfig) -> Unit,
    onStartOneDriveLogin: (String, String) -> Unit
) {
    val palette = LocalThreeDsPalette.current
    val context = LocalContext.current
    var selectedTab by remember(state.config.activeBackend) { mutableStateOf(state.config.activeBackend) }
    var serverUrl by remember(state.config.serverUrl) { mutableStateOf(state.config.serverUrl) }
    var serverToken by remember(state.config.serverToken) { mutableStateOf(state.config.serverToken) }
    var webDavUrl by remember(state.config.webDavUrl) { mutableStateOf(state.config.webDavUrl) }
    var webDavUser by remember(state.config.webDavUser) { mutableStateOf(state.config.webDavUser) }
    var webDavPassword by remember(state.config.webDavPassword) { mutableStateOf(state.config.webDavPassword) }
    var webDavBase by remember(state.config.webDavBasePath) { mutableStateOf(state.config.webDavBasePath) }
    var odClientId by remember(state.config.oneDriveClientId) { mutableStateOf(state.config.oneDriveClientId) }
    var odBasePath by remember(state.config.oneDriveBasePath) { mutableStateOf(state.config.oneDriveBasePath) }

    fun buildCandidate(): CloudConfig = state.config.copy(
        activeBackend = selectedTab,
        serverUrl = serverUrl,
        serverToken = serverToken,
        webDavUrl = webDavUrl,
        webDavUser = webDavUser,
        webDavPassword = webDavPassword,
        webDavBasePath = webDavBase,
        oneDriveClientId = odClientId,
        oneDriveBasePath = odBasePath
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CloudBackendType.entries.forEach { b ->
                val active = selectedTab == b
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (active) Brush.verticalGradient(listOf(palette.accentBarTop, palette.accentBarBottom))
                            else Brush.verticalGradient(listOf(palette.cardBg, palette.canvasBgSecondary))
                        )
                        .border(1.5.dp, if (active) palette.accentBarBorder else palette.cardBorder, RoundedCornerShape(12.dp))
                        .clickable { selectedTab = b }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = b.displayName,
                        color = if (active) Color.White else palette.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(if (state.cloudHealth.connected) Color(0x1E2E9E5B) else Color(0x1EE53935))
                .border(
                    1.dp,
                    if (state.cloudHealth.connected) Color(0xFF2E9E5B) else Color(0xFFE53935),
                    RoundedCornerShape(12.dp)
                )
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "当前状态：${state.cloudHealth.message}",
                color = palette.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            if (state.cloudHealth.connected) {
                Text(
                    text = "${state.cloudHealth.latencyMs}ms · 云端 ${state.cloudHealth.remoteSaveCount} 档",
                    color = Color(0xFF2E9E5B),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        when (selectedTab) {
            CloudBackendType.MY_SERVER -> {
                Text(
                    text = "连接你自建的 SaveCube 云端同步服务端（支持 HTTPS / 局域网 IP），具备 SHA-256 校验、自动封面同步与 10 版历史快照回滚。",
                    color = palette.textSecondary,
                    fontSize = 12.sp
                )
                OutlinedTextField(
                    value = serverUrl,
                    onValueChange = { serverUrl = it },
                    label = { Text("服务器地址 (例: https://your-domain.com/savesync)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = serverToken,
                    onValueChange = { serverToken = it },
                    label = { Text("API 访问令牌 (Bearer Token)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            CloudBackendType.WEBDAV -> {
                Text(
                    text = "支持标准 WebDAV（Nextcloud / Alist / 坚果云 / 群晖 NAS 等）。",
                    color = palette.textSecondary,
                    fontSize = 12.sp
                )
                OutlinedTextField(
                    value = webDavUrl,
                    onValueChange = { webDavUrl = it },
                    label = { Text("WebDAV 服务器地址 (例: https://dav.jianguoyun.com/dav)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = webDavUser,
                        onValueChange = { webDavUser = it },
                        label = { Text("用户名") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = webDavPassword,
                        onValueChange = { webDavPassword = it },
                        label = { Text("应用密码") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = webDavBase,
                    onValueChange = { webDavBase = it },
                    label = { Text("远端保存路径") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            CloudBackendType.ONEDRIVE -> {
                Text(
                    text = "通过 Microsoft Graph API + 设备码授权连接 OneDrive。在 Azure 应用注册中开启「允许公共客户端流」并填入 Client ID。",
                    color = palette.textSecondary,
                    fontSize = 12.sp
                )
                OutlinedTextField(
                    value = odClientId,
                    onValueChange = { odClientId = it },
                    label = { Text("Azure App Client ID (应用程序 ID)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = odBasePath,
                    onValueChange = { odBasePath = it },
                    label = { Text("OneDrive 存档目录") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThreeDsActionButton(
                        text = "获取微软设备登录码",
                        icon = Icons.Rounded.Cloud,
                        accentOverride = Color(0xFF0078D4),
                        onClick = { onStartOneDriveLogin(odClientId, odBasePath) }
                    )
                    if (state.config.oneDriveAccessToken.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0x222E9E5B))
                                .padding(horizontal = 10.dp, vertical = 9.dp)
                        ) {
                            Text("已保存 OAuth 令牌", color = Color(0xFF2E9E5B), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                state.oneDriveDeviceCode?.let { dc ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x180078D4))
                            .border(1.5.dp, Color(0xFF0078D4), RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("登录验证码：", color = palette.textSecondary, fontSize = 12.sp)
                        Text(
                            text = dc.userCode,
                            color = Color(0xFF0078D4),
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace
                        )
                        ThreeDsActionButton(
                            text = "打开 ${dc.verificationUri}",
                            icon = Icons.Rounded.OpenInBrowser,
                            compact = true,
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(dc.verificationUri)))
                                }
                            }
                        )
                    }
                }
                if (state.oneDriveAuthStatus.isNotBlank()) {
                    Text(state.oneDriveAuthStatus, color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ThreeDsActionButton(
                text = "测试连接",
                icon = Icons.Rounded.Refresh,
                primary = false,
                onClick = { onTest(buildCandidate()) },
                modifier = Modifier.weight(1f)
            )
            ThreeDsActionButton(
                text = "保存并切换此云端",
                icon = Icons.Rounded.Check,
                primary = true,
                onClick = { onSave(buildCandidate()) },
                modifier = Modifier.weight(1.4f)
            )
        }
    }
}

@Composable
private fun SaveDetailModalBody(
    state: AppUiState,
    onUpload: (SaveEntry) -> Unit,
    onDownload: (SaveEntry, Int?) -> Unit,
    onUploadGroup: (com.savecube.threeds.model.GameSaveGroup) -> Unit,
    onDownloadGroup: (com.savecube.threeds.model.GameSaveGroup) -> Unit,
    onDeleteCloudOnly: (SaveEntry) -> Unit,
    onDeleteLocalOnly: (SaveEntry) -> Unit,
    onDeleteBoth: (SaveEntry) -> Unit,
    onRestoreLocalBackup: (SaveEntry, LocalBackupInfo) -> Unit,
    onToggleSavePlayed: (SaveEntry) -> Unit
) {
    val palette = LocalThreeDsPalette.current
    val group = state.selectedGameGroup
    val entry = state.selectedSaveEntry
    if (entry == null) {
        Text("未选中存档", color = palette.textSecondary)
        return
    }
    var pendingDeleteMode by remember(entry.saveKey) { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(entry.consoleType.accentHex))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(entry.consoleType.shortName, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(entry.gameName, color = palette.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                Text(entry.subtitle, color = palette.textSecondary, fontSize = 11.sp)
            }
            SyncStateChip(entry.syncState, fontSize = 12.sp)
        }

        // Prominent New/Old Comparison Verdict Banner!
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(entry.syncState.badgeHex).copy(alpha = 0.14f))
                .border(1.5.dp, Color(entry.syncState.badgeHex).copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Rounded.Shield, contentDescription = null, tint = Color(entry.syncState.badgeHex), modifier = Modifier.size(18.dp))
            Text(
                text = SyncEngine.describeTimeDiff(entry),
                color = palette.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // Local vs Cloud comparison cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.cardBg)
                    .border(1.dp, palette.cardBorder, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("本地存档", color = Color(0xFF2B8CE5), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                Text("大小：${entry.localSizeBytes?.let { formatBytes(it) } ?: "未下载"}", color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("修改：${formatDateTimeFull(entry.localMtimeMs)}", color = palette.textSecondary, fontSize = 11.sp)
                Text("识别：${entry.playStatusLabel}", color = if (entry.isPlayed) Color(0xFF2E9E5B) else Color(0xFF607D8B), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text("路径：${entry.localAbsolutePath ?: "尚未下载"}", color = palette.textSecondary, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.cardBg)
                    .border(1.dp, palette.cardBorder, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("云端记录 (${state.config.activeBackend.shortLabel})", color = Color(0xFF2E9E5B), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                if (entry.remote != null) {
                    Text("大小：${formatBytes(entry.remote.sizeBytes)} · v${entry.remote.version}", color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text("存档时间：${formatDateTimeFull(entry.remote.mtimeMs)}", color = palette.textSecondary, fontSize = 11.sp)
                    Text("上传时间：${formatDateTimeFull(entry.remote.updatedAtMs)}", color = palette.textSecondary, fontSize = 11.sp)
                    Text("来源设备：${entry.remote.deviceName.ifBlank { "未知设备" }}", color = palette.textSecondary, fontSize = 11.sp)
                } else {
                    Text("云端暂无此存档", color = palette.textSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Action Buttons (syncs primary save + all attached multi-emulator / save states together!)
        val hasAttached = (group != null && group.attachedStates.isNotEmpty())
        val allAttachedAreStates = hasAttached && group!!.attachedStates.all { it.kind == com.savecube.threeds.model.SaveKind.SAVE_STATE }
        val attachUnit = if (allAttachedAreStates) "即时档" else "关联档"
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ThreeDsActionButton(
                text = if (hasAttached) "上传整套存档 (含${group!!.stateCount}$attachUnit)" else "上传本地 → 云端",
                icon = Icons.Rounded.CloudUpload,
                accentOverride = Color(0xFF2B8CE5),
                enabled = (group?.allEntries?.any { it.localAbsolutePath != null } == true || entry.localAbsolutePath != null) && !state.syncProgress.active,
                onClick = { if (hasAttached) onUploadGroup(group!!) else onUpload(entry) },
                modifier = Modifier.weight(1f)
            )
            ThreeDsActionButton(
                text = if (hasAttached) "拉取整套存档 (含${group!!.stateCount}$attachUnit)" else "拉取云端 → 本地",
                icon = Icons.Rounded.CloudDownload,
                accentOverride = Color(0xFF2E9E5B),
                enabled = (group?.allEntries?.any { it.remote != null } == true || entry.remote != null) && !state.syncProgress.active,
                onClick = { if (hasAttached) onDownloadGroup(group!!) else onDownload(entry, null) },
                modifier = Modifier.weight(1f)
            )
        }

        // Attached Save States / Multi-Emulator Saves List
        if (hasAttached) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0x121A73E8))
                    .border(1.dp, Color(0x441A73E8), RoundedCornerShape(12.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (allAttachedAreStates) {
                        "挂靠的即时存档 (${group!!.attachedStates.size} 个 · 同步本游戏时将一同上传/拉取)"
                    } else {
                        "合并的多模拟器 / 关联存档 (${group!!.attachedStates.size} 个 · 同步本游戏时将一同上传/拉取)"
                    },
                    color = Color(0xFF1A73E8),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                group.attachedStates.forEach { st ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.cardBg)
                            .border(1.dp, palette.cardBorder, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = st.slotLabel.ifBlank { st.fileName },
                                    color = palette.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                SyncStateChip(st.syncState, fontSize = 9.5.sp)
                            }
                            Text(
                                text = "${st.fileName} · ${formatBytes(st.displaySizeBytes)} · ${formatTimeShort(st.latestTimeMs)}",
                                color = palette.textSecondary,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (st.localAbsolutePath != null) {
                            ThreeDsActionButton(
                                text = "上传",
                                primary = false,
                                compact = true,
                                enabled = !state.syncProgress.active,
                                onClick = { onUpload(st) }
                            )
                        }
                        if (st.remote != null) {
                            ThreeDsActionButton(
                                text = "拉取",
                                primary = false,
                                compact = true,
                                enabled = !state.syncProgress.active,
                                onClick = { onDownload(st, null) }
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "删除即时档",
                            tint = Color(0xFFE53935),
                            modifier = Modifier.size(19.dp).clickable { onDeleteBoth(st) }
                        )
                    }
                }
            }
        }

        // Manual Played / Sync-inclusion override row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.cardBg)
                .border(1.dp, palette.cardBorder, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("纳入自动同步（标记为已游玩）", color = palette.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                Text("当前状态：${entry.playStatusLabel}", color = palette.textSecondary, fontSize = 11.sp)
            }
            Switch(
                checked = entry.isPlayed,
                onCheckedChange = { onToggleSavePlayed(entry) }
            )
        }

        // Delete Save Section with safe 2-step inline confirmation!
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0x10E53935))
                .border(1.dp, Color(0x44E53935), RoundedCornerShape(12.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("删除存档管理", color = Color(0xFFD32F2F), fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ThreeDsActionButton(
                    text = "仅删云端",
                    icon = Icons.Rounded.Delete,
                    accentOverride = Color(0xFFEF6C00),
                    enabled = entry.remote != null && !state.syncProgress.active,
                    compact = true,
                    onClick = { pendingDeleteMode = "cloud" },
                    modifier = Modifier.weight(1f)
                )
                ThreeDsActionButton(
                    text = "仅删本地",
                    icon = Icons.Rounded.Delete,
                    accentOverride = Color(0xFFD84315),
                    enabled = entry.localAbsolutePath != null && !state.syncProgress.active,
                    compact = true,
                    onClick = { pendingDeleteMode = "local" },
                    modifier = Modifier.weight(1f)
                )
                ThreeDsActionButton(
                    text = "双端删除",
                    icon = Icons.Rounded.Delete,
                    accentOverride = Color(0xFFC62828),
                    enabled = (entry.remote != null || entry.localAbsolutePath != null) && !state.syncProgress.active,
                    compact = true,
                    onClick = { pendingDeleteMode = "both" },
                    modifier = Modifier.weight(1f)
                )
            }
            if (pendingDeleteMode != null) {
                val warnText = when (pendingDeleteMode) {
                    "cloud" -> "确认删除云端上的「${entry.gameName}」及历史版本？（本地保留）"
                    "local" -> "确认删除本地的「${entry.gameName}」？（将先自动备份至 SaveCubeBackups）"
                    else -> "确认同时删除本地和云端的「${entry.gameName}」？"
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0x22C62828))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(warnText, color = palette.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    ThreeDsActionButton(
                        text = "取消",
                        primary = false,
                        compact = true,
                        onClick = { pendingDeleteMode = null }
                    )
                    ThreeDsActionButton(
                        text = "确认删除",
                        accentOverride = Color(0xFFC62828),
                        compact = true,
                        onClick = {
                            val mode = pendingDeleteMode
                            pendingDeleteMode = null
                            when (mode) {
                                "cloud" -> onDeleteCloudOnly(entry)
                                "local" -> onDeleteLocalOnly(entry)
                                "both" -> onDeleteBoth(entry)
                            }
                        }
                    )
                }
            }
        }

        // Local Safety Backups (one-tap rollback if overwritten!)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.Rounded.Backup, contentDescription = null, tint = Color(0xFFEF7F1A), modifier = Modifier.size(16.dp))
            Text(
                text = "本地防覆盖安全备份 (${state.detailLocalBackups.size})",
                color = palette.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
        if (state.detailLocalBackups.isEmpty()) {
            Text(
                text = "每次从云端覆盖本地存档前，都会自动在 /sdcard/SaveCubeBackups/ 留存一份安全备份，发现旧档覆盖可随时一键还原。",
                color = palette.textSecondary,
                fontSize = 11.sp
            )
        } else {
            state.detailLocalBackups.forEach { bk ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x16EF7F1A))
                        .border(1.dp, Color(0x66EF7F1A), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("本地备份 · ${bk.displayName}", color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("${formatDateTimeFull(bk.createdAtMs)} · ${formatBytes(bk.sizeBytes)}", color = palette.textSecondary, fontSize = 11.sp)
                    }
                    ThreeDsActionButton(
                        text = "还原备份",
                        icon = Icons.Rounded.Restore,
                        accentOverride = Color(0xFFEF7F1A),
                        compact = true,
                        onClick = { onRestoreLocalBackup(entry, bk) }
                    )
                }
            }
        }

        // Cloud Version Snapshots
        Text(
            text = "云端历史版本快照 (${state.detailVersions.size})",
            color = palette.textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold
        )
        if (state.isLoadingVersions) {
            Text("正在读取云端历史版本…", color = palette.textSecondary, fontSize = 12.sp)
        } else if (state.detailVersions.isEmpty()) {
            Text("暂无云端快照（上传后自动保留最近 10 个版本）", color = palette.textSecondary, fontSize = 12.sp)
        } else {
            state.detailVersions.forEach { v ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.cardBg)
                        .border(1.dp, palette.cardBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "版本 v${v.version} · ${formatBytes(v.sizeBytes)}",
                            color = palette.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${formatTimeShort(v.uploadedAtMs)} · ${v.deviceName} · ${v.sha256.take(10)}",
                            color = palette.textSecondary,
                            fontSize = 11.sp
                        )
                    }
                    ThreeDsActionButton(
                        text = "恢复此版本",
                        icon = Icons.Rounded.Restore,
                        primary = false,
                        compact = true,
                        onClick = { onDownload(entry, v.version) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsModalBody(
    state: AppUiState,
    onSetTheme: (ThreeDsThemeId) -> Unit,
    onSetLayoutMode: (LayoutMode) -> Unit,
    onSaveConfig: (CloudConfig) -> Unit,
    onAddCustomPath: (String, String, String, Boolean) -> Unit,
    onRemoveCustomPath: (String) -> Unit,
    onRequestStoragePermission: () -> Unit
) {
    val palette = LocalThreeDsPalette.current
    var deviceName by remember(state.config.deviceName) { mutableStateOf(state.config.deviceName) }
    var autoBackup by remember(state.config.autoBackupBeforeOverwrite) { mutableStateOf(state.config.autoBackupBeforeOverwrite) }
    var syncOnlyPlayed by remember(state.config.syncOnlyPlayed) { mutableStateOf(state.config.syncOnlyPlayed) }
    var showPrepackaged by remember(state.config.showPrepackagedSaves) { mutableStateOf(state.config.showPrepackagedSaves) }
    var customLabel by remember { mutableStateOf("") }
    var customPath by remember { mutableStateOf("/sdcard/") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Smart Played-Save Recognition Settings
        Text("智能游玩识别与安全备份", color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("一键同步仅上传实机游玩存档", color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("自动排除空白档及整合包批量解压的预置模板存档", color = palette.textSecondary, fontSize = 11.sp)
            }
            Switch(
                checked = syncOnlyPlayed,
                onCheckedChange = {
                    syncOnlyPlayed = it
                    onSaveConfig(state.config.copy(syncOnlyPlayed = it))
                }
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("列表中显示整合包预置/空白存档", color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("当前已识别：实机游玩 ${state.totalPlayedCount} 档 / 预置 ${state.totalPrepackagedCount} 档", color = palette.textSecondary, fontSize = 11.sp)
            }
            Switch(
                checked = showPrepackaged,
                onCheckedChange = {
                    showPrepackaged = it
                    onSaveConfig(state.config.copy(showPrepackagedSaves = it))
                }
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("云端覆盖本地前自动备份", color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("自动存至 /sdcard/SaveCubeBackups/，可在存档详情一键还原", color = palette.textSecondary, fontSize = 11.sp)
            }
            Switch(
                checked = autoBackup,
                onCheckedChange = {
                    autoBackup = it
                    onSaveConfig(state.config.copy(autoBackupBeforeOverwrite = it))
                }
            )
        }

        // Screen / Display Layout Mode
        Text("屏幕比例与双屏适配模式", color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            LayoutMode.entries.forEach { mode ->
                val active = state.layoutMode == mode
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) palette.accentBarBottom.copy(alpha = 0.14f) else palette.cardBg)
                        .border(1.5.dp, if (active) palette.accentBarBottom else palette.cardBorder, RoundedCornerShape(12.dp))
                        .clickable { onSetLayoutMode(mode) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(mode.displayName, color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(mode.subtitle, color = palette.textSecondary, fontSize = 11.sp)
                    }
                    if (active) {
                        Icon(Icons.Rounded.Check, contentDescription = null, tint = palette.accentBarBottom)
                    }
                }
            }
        }

        // 3DS Themes
        Text("3DS 主题风格", color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ThreeDsThemeId.entries.forEach { t ->
                val active = state.themeId == t
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) palette.accentBarBottom else palette.cardBg)
                        .border(1.5.dp, if (active) palette.accentBarBorder else palette.cardBorder, RoundedCornerShape(12.dp))
                        .clickable { onSetTheme(t) }
                        .padding(vertical = 9.dp, horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = t.displayName.substringBefore(" "),
                        color = if (active) Color.White else palette.textPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }

        // Device Name
        Text("当前掌机名称", color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = deviceName,
                onValueChange = { deviceName = it },
                label = { Text("用于区分多台掌机") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            ThreeDsActionButton(
                text = "保存",
                compact = true,
                onClick = { onSaveConfig(state.config.copy(deviceName = deviceName)) }
            )
        }

        if (!state.hasStoragePermission) {
            ThreeDsActionButton(
                text = "授予全部文件访问权限",
                accentOverride = Color(0xFFE53935),
                onClick = onRequestStoragePermission,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Custom Paths
        Text("自定义扩展存档目录 (${state.customPaths.size})", color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = customLabel,
                onValueChange = { customLabel = it },
                label = { Text("名称") },
                singleLine = true,
                modifier = Modifier.weight(0.4f)
            )
            OutlinedTextField(
                value = customPath,
                onValueChange = { customPath = it },
                label = { Text("路径 (/sdcard/...)") },
                singleLine = true,
                modifier = Modifier.weight(0.6f)
            )
            ThreeDsActionButton(
                text = "添加",
                icon = Icons.Rounded.Add,
                compact = true,
                onClick = {
                    onAddCustomPath(ConsoleType.CUSTOM.id, customLabel, customPath, false)
                    customLabel = ""
                }
            )
        }
        state.customPaths.forEach { cp ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.cardBg)
                    .border(1.dp, palette.cardBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(cp.label, color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(cp.path, color = palette.textSecondary, fontSize = 10.sp)
                }
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = "删除",
                    tint = Color(0xFFE53935),
                    modifier = Modifier.size(20.dp).clickable { onRemoveCustomPath(cp.id) }
                )
            }
        }
    }
}

@Composable
private fun LogsAndDevicesModalBody(state: AppUiState) {
    val palette = LocalThreeDsPalette.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("已连接掌机设备 (${state.devices.size})", color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
        if (state.devices.isEmpty()) {
            Text("同步后将在此显示参与云同步的所有掌机设备。", color = palette.textSecondary, fontSize = 12.sp)
        } else {
            state.devices.forEach { d ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.cardBg)
                        .border(1.dp, palette.cardBorder, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Devices, contentDescription = null, tint = palette.accentBarBottom)
                        Column {
                            Text(d.deviceName, color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text("最近在线：${formatTimeShort(d.lastSeenMs)}", color = palette.textSecondary, fontSize = 11.sp)
                        }
                    }
                    Text("同步 ${d.syncCount} 次", color = Color(0xFF2E9E5B), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Text("最近同步活动日志", color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
        state.logs.take(30).forEach { log ->
            val tagColor = when (log.level) {
                "OK" -> Color(0xFF2E9E5B)
                "WARN" -> Color(0xFFEF7F1A)
                "ERR" -> Color(0xFFE53935)
                else -> Color(0xFF2B8CE5)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.cardBg)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(log.level, color = tagColor, fontSize = 10.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
                Text(log.message, color = palette.textPrimary, fontSize = 11.sp, modifier = Modifier.weight(1f))
                Text(formatTimeShort(log.timestampMs), color = palette.textSecondary, fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun SearchFilterModalBody(
    state: AppUiState,
    onSetSearchQuery: (String) -> Unit,
    onSetFilter: (SyncFilter) -> Unit,
    onClose: () -> Unit
) {
    val palette = LocalThreeDsPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = onSetSearchQuery,
            label = { Text("按游戏名称或文件名搜索存档") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Text("按同步状态筛选", color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SyncFilter.entries.forEach { f ->
                val active = state.syncFilter == f
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) palette.accentBarBottom else palette.cardBg)
                        .border(1.dp, if (active) palette.accentBarBorder else palette.cardBorder, RoundedCornerShape(10.dp))
                        .clickable { onSetFilter(f) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(f.label, color = if (active) Color.White else palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        ThreeDsActionButton(
            text = "应用并返回",
            icon = Icons.Rounded.Search,
            onClick = onClose,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
