package com.savecube.threeds.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.savecube.threeds.model.ConsoleFolderSummary
import com.savecube.threeds.model.SaveEntry
import com.savecube.threeds.state.AppUiState
import com.savecube.threeds.sync.SyncEngine
import com.savecube.threeds.ui.components.Console3DModelView
import com.savecube.threeds.ui.components.CornerTabPosition
import com.savecube.threeds.ui.components.KeyCapGlyph
import com.savecube.threeds.ui.components.SyncStateChip
import com.savecube.threeds.ui.components.ThreeDsCornerTab
import com.savecube.threeds.ui.components.ThreeDsFloatingHeroEmblem
import com.savecube.threeds.ui.components.ThreeDsPearlMetricSquare
import com.savecube.threeds.ui.components.ThreeDsStatusBar
import com.savecube.threeds.ui.components.ThreeDsWallpaper
import com.savecube.threeds.ui.components.formatBytes
import com.savecube.threeds.ui.components.formatTimeShort
import com.savecube.threeds.ui.theme.LocalThreeDsPalette

@Composable
fun TopScreenView(
    state: AppUiState,
    onOpenCloud: () -> Unit,
    onOpenSettings: () -> Unit,
    onSyncAll: () -> Unit,
    onTogglePauseSync: () -> Unit,
    onStopSync: () -> Unit
) {
    val palette = LocalThreeDsPalette.current
    val selectedSave = state.selectedSaveEntry
    val selectedFolder = state.selectedConsoleSummary

    Box(modifier = Modifier.fillMaxSize()) {
        ThreeDsWallpaper()

        Column(modifier = Modifier.fillMaxSize()) {
            ThreeDsStatusBar(
                cloudHealth = state.cloudHealth,
                isSyncing = state.syncProgress.active,
                compact = false,
                onCloudClick = onOpenCloud
            )

            AnimatedVisibility(
                visible = state.syncProgress.active,
                enter = slideInVertically { -it } + fadeIn(tween(220)),
                exit = slideOutVertically { -it } + fadeOut(tween(200))
            ) {
                com.savecube.threeds.ui.components.ThreeDsSyncProgressBanner(
                    progress = state.syncProgress,
                    onTogglePause = onTogglePauseSync,
                    onStop = onStopSync,
                    compact = false,
                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 4.dp)
                )
            }

            // Silky AnimatedContent Hero Stage (smoothly transitions between consoles & saves!)
            val stageKey = when {
                selectedSave != null -> "save:${selectedSave.saveKey}:${selectedSave.syncState}:${selectedSave.isPlayed}"
                selectedFolder != null -> "folder:${selectedFolder.consoleType.id}:${selectedFolder.syncedCount}:${selectedFolder.playedCount}"
                else -> "empty:${state.isScanning}"
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = stageKey,
                    transitionSpec = {
                        (fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                            scaleIn(initialScale = 0.94f, animationSpec = tween(240, easing = FastOutSlowInEasing)) +
                            slideInVertically(tween(240)) { it / 18 }) togetherWith
                            (fadeOut(tween(150)) + scaleOut(targetScale = 1.03f, animationSpec = tween(150)))
                    },
                    label = "topHeroStage"
                ) { _ ->
                    when {
                        selectedSave != null -> TopSaveDetailStage(entry = selectedSave, state = state)
                        selectedFolder != null -> TopConsoleFolderStage(
                            folder = selectedFolder,
                            state = state,
                            onSyncAll = onSyncAll,
                            onOpenCloud = onOpenCloud,
                            onOpenSettings = onOpenSettings
                        )
                        else -> TopEmptyWelcomeStage(state = state)
                    }
                }
            }

            Spacer(modifier = Modifier.height(34.dp))
        }

        ThreeDsCornerTab(
            position = CornerTabPosition.BOTTOM_LEFT,
            useAccent = false,
            onClick = onSyncAll,
            modifier = Modifier.align(Alignment.BottomStart)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Folder,
                    contentDescription = null,
                    tint = palette.cornerEarContent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (state.openConsole != null) "${state.openConsole.shortName} · L/R 切机种" else "已游玩 ${state.totalPlayedCount} 档 · ${state.consoles.size} 机种",
                    color = palette.cornerEarContent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        ThreeDsCornerTab(
            position = CornerTabPosition.BOTTOM_RIGHT,
            useAccent = false,
            onClick = onOpenCloud,
            modifier = Modifier.align(Alignment.BottomEnd)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 4.dp)
            ) {
                KeyCapGlyph("Y", compact = true, darkStyle = !palette.isDark)
                Text(
                    text = state.cloudHealth.backend.shortLabel,
                    color = palette.cornerEarContent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = null,
                    tint = palette.cornerEarContent,
                    modifier = Modifier.size(17.dp)
                )
            }
        }

        AnimatedVisibility(
            visible = state.toastMessage != null,
            enter = slideInVertically { it } + fadeIn(tween(200)),
            exit = slideOutVertically { it } + fadeOut(tween(200)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp)
        ) {
            Box(
                modifier = Modifier
                    .shadow(6.dp, RoundedCornerShape(20.dp))
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xE8243028))
                    .padding(horizontal = 18.dp, vertical = 8.dp)
            ) {
                Text(state.toastMessage.orEmpty(), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun TopConsoleFolderStage(
    folder: ConsoleFolderSummary,
    state: AppUiState,
    onSyncAll: () -> Unit,
    onOpenCloud: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val palette = LocalThreeDsPalette.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxWidth()
    ) {
        Console3DModelView(
            consoleType = folder.consoleType,
            syncState = folder.healthState,
            size = 166.dp
        )

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ThreeDsPearlMetricSquare(
                icon = Icons.Rounded.SdStorage,
                iconTint = Color(0xFF2EAA5B),
                value = "${folder.playedCount}",
                label = "已游玩档"
            )
            ThreeDsPearlMetricSquare(
                icon = Icons.Rounded.CheckCircle,
                iconTint = Color(0xFF1F9CE6),
                value = "${folder.syncedCount}",
                label = "已云同步"
            )
            ThreeDsPearlMetricSquare(
                icon = Icons.Rounded.CloudUpload,
                iconTint = Color(0xFFEF7F1A),
                value = "${folder.pendingUploadCount}",
                label = "待上传",
                onClick = onSyncAll
            )
            ThreeDsPearlMetricSquare(
                icon = Icons.Rounded.CloudDownload,
                iconTint = Color(0xFF8E54E9),
                value = "${folder.pendingDownloadCount}",
                label = "云端待拉",
                onClick = onOpenCloud
            )
            ThreeDsPearlMetricSquare(
                icon = if (folder.conflictCount > 0) Icons.Rounded.Warning else Icons.Rounded.CloudDone,
                iconTint = if (folder.conflictCount > 0) Color(0xFFE53935) else Color(0xFF009688),
                value = formatBytes(folder.totalLocalBytes),
                label = if (folder.conflictCount > 0) "${folder.conflictCount}冲突" else "有效占用",
                onClick = onOpenSettings
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = folder.consoleType.displayName,
            color = palette.textPrimary,
            fontSize = 30.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = folder.consoleType.subtitle,
                color = palette.textSecondary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
            Text("·", color = palette.textSecondary)
            SyncStateChip(folder.healthState, fontSize = 12.sp)
            Text("·", color = palette.textSecondary)
            Text(
                text = state.cloudHealth.message,
                color = if (state.cloudHealth.connected) Color(0xFF2E9E5B) else palette.textSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun TopSaveDetailStage(
    entry: SaveEntry,
    state: AppUiState
) {
    val palette = LocalThreeDsPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(26.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(175.dp)
        ) {
            ThreeDsFloatingHeroEmblem(
                consoleType = entry.consoleType,
                title = entry.gameName,
                syncState = entry.syncState,
                iconFilePath = entry.iconFilePath,
                size = 130.dp
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SyncStateChip(entry.syncState, fontSize = 11.sp)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (entry.isPlayed) Color(0x1E2E9E5B) else Color(0x22607D8B))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = entry.playStatusLabel,
                        color = if (entry.isPlayed) Color(0xFF2E9E5B) else Color(0xFF546E7A),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .shadow(5.dp, RoundedCornerShape(18.dp))
                .clip(RoundedCornerShape(18.dp))
                .background(palette.cardBg)
                .border(1.5.dp, palette.cardBorder, RoundedCornerShape(18.dp))
                .padding(18.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(entry.consoleType.accentHex))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(entry.consoleType.shortName, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                }
                Text(entry.kind.label, color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                val attachedCount = state.selectedGameGroup?.stateCount ?: 0
                if (attachedCount > 0) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0x1F1A73E8))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "+${attachedCount} 个挂靠即时档",
                            color = Color(0xFF1A73E8),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                Text(entry.emulatorName, color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = entry.gameName,
                color = palette.textPrimary,
                fontSize = 23.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = entry.subtitle,
                color = palette.textSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(8.dp))
            // Clear Comparison Verdict Strip
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(entry.syncState.badgeHex).copy(alpha = 0.11f))
                    .border(1.dp, Color(entry.syncState.badgeHex).copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = SyncEngine.describeTimeDiff(entry),
                    color = palette.textPrimary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("本地存档", color = Color(0xFF2B8CE5), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = entry.localSizeBytes?.let { formatBytes(it) } ?: "未下载到本地",
                        color = palette.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text("修改：${formatTimeShort(entry.localMtimeMs)}", color = palette.textSecondary, fontSize = 11.sp)
                    entry.localSha256?.take(12)?.let { h ->
                        Text("SHA: $h", color = palette.textSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    }
                }

                Box(modifier = Modifier.width(1.dp).height(62.dp).background(palette.divider))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "云端 (${state.config.activeBackend.shortLabel})",
                        color = Color(0xFF2E9E5B),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    if (entry.remote != null) {
                        Text(
                            text = "${formatBytes(entry.remote.sizeBytes)} · v${entry.remote.version}",
                            color = palette.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text("更新：${formatTimeShort(entry.remote.updatedAtMs)}", color = palette.textSecondary, fontSize = 11.sp)
                        Text(
                            text = "来源：${entry.remote.deviceName.ifBlank { "云端" }}",
                            color = palette.textSecondary,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text("尚未上传云端", color = palette.textSecondary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("按 Ⓧ 一键同步到云端", color = palette.textSecondary, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun TopEmptyWelcomeStage(state: AppUiState) {
    val palette = LocalThreeDsPalette.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        ThreeDsFloatingHeroEmblem(consoleType = null, title = "云档盒", syncState = null, size = 110.dp)
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = if (state.isScanning) "正在扫描本地机种与游戏封面…" else "云档盒",
            color = palette.textPrimary,
            fontSize = 26.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = when {
                !state.hasStoragePermission -> "请在下方授予全文件访问权限以扫描掌机存档"
                state.isScanning -> "正在识别实机游玩存档并加载 TF 卡 ROM 封面…"
                else -> "未发现已游玩存档，可点击「含预置」查看全部或去设置添加目录"
            },
            color = palette.textSecondary,
            fontSize = 14.sp,
            textAlign = TextAlign.Center
        )
    }
}
