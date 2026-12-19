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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.savecube.threeds.model.ConsoleType
import com.savecube.threeds.model.LayoutMode
import com.savecube.threeds.model.SaveEntry
import com.savecube.threeds.state.ActiveModal
import com.savecube.threeds.state.AppUiState
import com.savecube.threeds.state.SyncFilter
import com.savecube.threeds.sync.SyncEngine
import com.savecube.threeds.ui.components.Console3DModelView
import com.savecube.threeds.ui.components.CornerTabPosition
import com.savecube.threeds.ui.components.SyncStateChip
import com.savecube.threeds.ui.components.ThreeDsActionButton
import com.savecube.threeds.ui.components.ThreeDsBottomDock
import com.savecube.threeds.ui.components.ThreeDsCornerTab
import com.savecube.threeds.ui.components.ThreeDsFloatingHeroEmblem
import com.savecube.threeds.ui.components.ThreeDsPearlMetricSquare
import com.savecube.threeds.ui.components.ThreeDsStatusBar
import com.savecube.threeds.ui.components.ThreeDsUtilityStrip
import com.savecube.threeds.ui.components.ThreeDsWallpaper
import com.savecube.threeds.ui.components.formatBytes
import com.savecube.threeds.ui.components.formatTimeShort
import com.savecube.threeds.ui.theme.LocalThreeDsPalette
import kotlin.math.abs

private enum class AspectBucket { WIDE_16_9, BALANCED_3_2, CLASSIC_4_3 }

@Composable
fun SingleScreenView(
    state: AppUiState,
    onRequestStoragePermission: () -> Unit,
    onSelectFolder: (Int) -> Unit,
    onOpenConsole: (ConsoleType) -> Unit,
    onCloseConsole: () -> Unit,
    onSelectSave: (Int) -> Unit,
    onOpenGameGroupDetail: (com.savecube.threeds.model.GameSaveGroup) -> Unit,
    onSmartSyncGameGroup: (com.savecube.threeds.model.GameSaveGroup) -> Unit,
    onSyncConsole: (ConsoleType) -> Unit,
    onSyncAll: () -> Unit,
    onRefresh: () -> Unit,
    onCycleZoom: () -> Unit,
    onOpenModal: (ActiveModal) -> Unit,
    onSetFilter: (SyncFilter) -> Unit,
    onToggleShowPrepackaged: () -> Unit,
    onTogglePauseSync: () -> Unit,
    onStopSync: () -> Unit,
    onGridColumnsChanged: (Int) -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF141816)),
        contentAlignment = Alignment.Center
    ) {
        val screenRatio = (maxWidth.value / maxHeight.value.coerceAtLeast(1f))

        val (targetBucket, forcedAspect) = when (state.layoutMode) {
            LayoutMode.SINGLE_16_9 -> AspectBucket.WIDE_16_9 to (if (abs(screenRatio - 16f / 9f) > 0.14f) 16f / 9f else null)
            LayoutMode.SINGLE_3_2 -> AspectBucket.BALANCED_3_2 to (if (abs(screenRatio - 3f / 2f) > 0.08f) 3f / 2f else null)
            LayoutMode.SINGLE_4_3 -> AspectBucket.CLASSIC_4_3 to (if (abs(screenRatio - 4f / 3f) > 0.10f) 4f / 3f else null)
            else -> {
                val autoBucket = when {
                    screenRatio >= 1.62f -> AspectBucket.WIDE_16_9
                    screenRatio >= 1.42f -> AspectBucket.BALANCED_3_2
                    else -> AspectBucket.CLASSIC_4_3
                }
                autoBucket to null
            }
        }

        val viewportModifier = if (forcedAspect != null) {
            val matchHeight = screenRatio > forcedAspect
            Modifier
                .then(if (matchHeight) Modifier.fillMaxHeight() else Modifier.fillMaxWidth())
                .aspectRatio(forcedAspect, matchHeightConstraintsFirst = matchHeight)
                .clip(RoundedCornerShape(14.dp))
                .border(2.dp, Color(0xFF477251), RoundedCornerShape(14.dp))
        } else {
            Modifier.fillMaxSize()
        }

        Box(modifier = viewportModifier) {
            ThreeDsWallpaper()

            when (targetBucket) {
                AspectBucket.WIDE_16_9 -> SingleWideOr32Layout(
                    state = state,
                    isThreeTwo = false,
                    onRequestStoragePermission = onRequestStoragePermission,
                    onSelectFolder = onSelectFolder,
                    onOpenConsole = onOpenConsole,
                    onCloseConsole = onCloseConsole,
                    onSelectSave = onSelectSave,
                    onOpenGameGroupDetail = onOpenGameGroupDetail,
                    onSmartSyncGameGroup = onSmartSyncGameGroup,
                    onSyncConsole = onSyncConsole,
                    onSyncAll = onSyncAll,
                    onRefresh = onRefresh,
                    onCycleZoom = onCycleZoom,
                    onOpenModal = onOpenModal,
                    onSetFilter = onSetFilter,
                    onToggleShowPrepackaged = onToggleShowPrepackaged,
                    onTogglePauseSync = onTogglePauseSync,
                    onStopSync = onStopSync,
                    onGridColumnsChanged = onGridColumnsChanged
                )
                AspectBucket.BALANCED_3_2 -> SingleWideOr32Layout(
                    state = state,
                    isThreeTwo = true,
                    onRequestStoragePermission = onRequestStoragePermission,
                    onSelectFolder = onSelectFolder,
                    onOpenConsole = onOpenConsole,
                    onCloseConsole = onCloseConsole,
                    onSelectSave = onSelectSave,
                    onOpenGameGroupDetail = onOpenGameGroupDetail,
                    onSmartSyncGameGroup = onSmartSyncGameGroup,
                    onSyncConsole = onSyncConsole,
                    onSyncAll = onSyncAll,
                    onRefresh = onRefresh,
                    onCycleZoom = onCycleZoom,
                    onOpenModal = onOpenModal,
                    onSetFilter = onSetFilter,
                    onToggleShowPrepackaged = onToggleShowPrepackaged,
                    onTogglePauseSync = onTogglePauseSync,
                    onStopSync = onStopSync,
                    onGridColumnsChanged = onGridColumnsChanged
                )
                AspectBucket.CLASSIC_4_3 -> Single43Layout(
                    state = state,
                    onRequestStoragePermission = onRequestStoragePermission,
                    onSelectFolder = onSelectFolder,
                    onOpenConsole = onOpenConsole,
                    onCloseConsole = onCloseConsole,
                    onSelectSave = onSelectSave,
                    onOpenGameGroupDetail = onOpenGameGroupDetail,
                    onSmartSyncGameGroup = onSmartSyncGameGroup,
                    onSyncConsole = onSyncConsole,
                    onSyncAll = onSyncAll,
                    onRefresh = onRefresh,
                    onCycleZoom = onCycleZoom,
                    onOpenModal = onOpenModal,
                    onSetFilter = onSetFilter,
                    onToggleShowPrepackaged = onToggleShowPrepackaged,
                    onTogglePauseSync = onTogglePauseSync,
                    onStopSync = onStopSync,
                    onGridColumnsChanged = onGridColumnsChanged
                )
            }

            AnimatedVisibility(
                visible = state.toastMessage != null,
                enter = slideInVertically { it } + fadeIn(tween(200)),
                exit = slideOutVertically { it } + fadeOut(tween(180)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 56.dp)
            ) {
                Box(
                    modifier = Modifier
                        .shadow(6.dp, RoundedCornerShape(20.dp))
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xE8243028))
                        .padding(horizontal = 16.dp, vertical = 7.dp)
                ) {
                    Text(state.toastMessage.orEmpty(), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun SingleWideOr32Layout(
    state: AppUiState,
    isThreeTwo: Boolean,
    onRequestStoragePermission: () -> Unit,
    onSelectFolder: (Int) -> Unit,
    onOpenConsole: (ConsoleType) -> Unit,
    onCloseConsole: () -> Unit,
    onSelectSave: (Int) -> Unit,
    onOpenGameGroupDetail: (com.savecube.threeds.model.GameSaveGroup) -> Unit,
    onSmartSyncGameGroup: (com.savecube.threeds.model.GameSaveGroup) -> Unit,
    onSyncConsole: (ConsoleType) -> Unit,
    onSyncAll: () -> Unit,
    onRefresh: () -> Unit,
    onCycleZoom: () -> Unit,
    onOpenModal: (ActiveModal) -> Unit,
    onSetFilter: (SyncFilter) -> Unit,
    onToggleShowPrepackaged: () -> Unit,
    onTogglePauseSync: () -> Unit,
    onStopSync: () -> Unit,
    onGridColumnsChanged: (Int) -> Unit
) {
    val palette = LocalThreeDsPalette.current
    val gridCols = if (isThreeTwo) {
        when (state.gridDensity) {
            1 -> 2
            2 -> 3
            3 -> 4
            else -> 4
        }
    } else {
        when (state.gridDensity) {
            1 -> 3
            2 -> 4
            3 -> 5
            else -> 6
        }
    }
    androidx.compose.runtime.LaunchedEffect(gridCols) { onGridColumnsChanged(gridCols) }

    Column(modifier = Modifier.fillMaxSize()) {
        ThreeDsStatusBar(
            cloudHealth = state.cloudHealth,
            isSyncing = state.syncProgress.active,
            compact = isThreeTwo,
            onCloudClick = { onOpenModal(ActiveModal.CLOUD_CONFIG) }
        )

        AnimatedVisibility(visible = state.syncProgress.active) {
            com.savecube.threeds.ui.components.ThreeDsSyncProgressBanner(
                progress = state.syncProgress,
                onTogglePause = onTogglePauseSync,
                onStop = onStopSync,
                compact = true,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 3.dp)
            )
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = if (isThreeTwo) 8.dp else 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(if (isThreeTwo) 8.dp else 14.dp)
        ) {
            val leftWeight = if (isThreeTwo) 0.37f else 0.36f
            val save = state.selectedSaveEntry
            val folder = state.selectedConsoleSummary
            val heroKey = save?.saveKey ?: folder?.consoleType?.id ?: "empty"

            Box(
                modifier = Modifier
                    .weight(leftWeight)
                    .fillMaxHeight()
                    .shadow(4.dp, RoundedCornerShape(18.dp))
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.cardBg)
                    .border(1.5.dp, palette.cardBorder, RoundedCornerShape(18.dp))
                    .padding(if (isThreeTwo) 10.dp else 14.dp)
            ) {
                AnimatedContent(
                    targetState = heroKey,
                    transitionSpec = {
                        (fadeIn(tween(220)) + scaleIn(initialScale = 0.95f, animationSpec = tween(220))) togetherWith
                            fadeOut(tween(140))
                    },
                    label = "singleLeftHero"
                ) { _ ->
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Spacer(modifier = Modifier.height(if (isThreeTwo) 2.dp else 4.dp))
                            if (save == null && folder != null) {
                                Console3DModelView(
                                    consoleType = folder.consoleType,
                                    syncState = folder.healthState,
                                    size = if (isThreeTwo) 104.dp else 128.dp
                                )
                            } else {
                                ThreeDsFloatingHeroEmblem(
                                    consoleType = save?.consoleType ?: folder?.consoleType,
                                    title = save?.gameName ?: folder?.consoleType?.displayName ?: "云档盒",
                                    syncState = save?.syncState ?: folder?.healthState,
                                    iconFilePath = save?.iconFilePath,
                                    size = if (isThreeTwo) 74.dp else 90.dp
                                )
                            }
                            Spacer(modifier = Modifier.height(5.dp))
                            Text(
                                text = save?.gameName ?: folder?.consoleType?.displayName ?: "云档盒",
                                color = palette.textPrimary,
                                fontSize = if (isThreeTwo) 15.sp else 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = save?.subtitle ?: folder?.consoleType?.subtitle ?: "掌机存档云同步",
                                color = palette.textSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            (save?.syncState ?: folder?.healthState)?.let { SyncStateChip(it, fontSize = 10.sp) }
                        }

                        if (save != null) {
                            val group = state.selectedGameGroup
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(palette.canvasBgSecondary.copy(alpha = 0.7f))
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = SyncEngine.describeTimeDiff(save),
                                    color = palette.textPrimary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val stateNote = if ((group?.stateCount ?: 0) > 0) " · +${group!!.stateCount}即时档" else ""
                                Text(
                                    text = "本地：${formatBytes(group?.totalDisplayBytes ?: save.displaySizeBytes)}$stateNote",
                                    color = palette.textSecondary,
                                    fontSize = 10.sp,
                                    maxLines = 1
                                )
                            }
                            ThreeDsActionButton(
                                text = if ((group?.stateCount ?: 0) > 0) "整套智能同步" else "智能同步",
                                icon = Icons.Rounded.Sync,
                                compact = true,
                                onClick = { group?.let(onSmartSyncGameGroup) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else if (folder != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                ThreeDsPearlMetricSquare(
                                    icon = Icons.Rounded.SdStorage,
                                    iconTint = Color(0xFF2EAA5B),
                                    value = "${folder.playedCount}",
                                    label = "已游玩",
                                    compact = true
                                )
                                ThreeDsPearlMetricSquare(
                                    icon = Icons.Rounded.CheckCircle,
                                    iconTint = Color(0xFF1F9CE6),
                                    value = "${folder.syncedCount}",
                                    label = "已同步",
                                    compact = true
                                )
                                ThreeDsPearlMetricSquare(
                                    icon = Icons.Rounded.CloudUpload,
                                    iconTint = Color(0xFFEF7F1A),
                                    value = "${folder.pendingUploadCount}",
                                    label = "待上传",
                                    compact = true
                                )
                            }
                            ThreeDsActionButton(
                                text = "同步 ${folder.consoleType.shortName}",
                                icon = Icons.Rounded.Sync,
                                compact = true,
                                onClick = { onSyncConsole(folder.consoleType) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            // RIGHT PANE
            Column(
                modifier = Modifier
                    .weight(1f - leftWeight)
                    .fillMaxHeight()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.accentBarBottom)
                            .clickable {
                                if (state.openConsole != null) onCloseConsole() else onOpenModal(ActiveModal.SETTINGS)
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (state.openConsole != null) Icons.AutoMirrored.Rounded.ArrowBack else Icons.Rounded.Home,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = state.openConsole?.shortName ?: if (isThreeTwo) "3:2 机种" else "机种列表",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    ThreeDsUtilityStrip(
                        pendingCount = state.totalPendingCount,
                        compact = true,
                        isRefreshing = state.isScanning,
                        onRefresh = onRefresh,
                        onSyncAll = onSyncAll,
                        onOpenCloud = { onOpenModal(ActiveModal.CLOUD_CONFIG) },
                        onOpenLogs = { onOpenModal(ActiveModal.LOGS_AND_DEVICES) },
                        onOpenSearch = { onOpenModal(ActiveModal.SEARCH_FILTER) },
                        onOpenSettings = { onOpenModal(ActiveModal.SETTINGS) }
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        val showPre = state.config.showPrepackagedSaves
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (showPre) Color(0xFF546E7A) else palette.accentBarBottom)
                                .clickable(onClick = onToggleShowPrepackaged)
                                .padding(horizontal = 7.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = if (showPre) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                contentDescription = "已游玩筛选",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.accentBarBottom)
                                .clickable(onClick = onCycleZoom)
                                .padding(horizontal = 7.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.Apps, contentDescription = "缩放", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                AnimatedVisibility(visible = state.openConsole != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        SyncFilter.entries.forEach { f ->
                            val active = state.syncFilter == f
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) palette.accentBarBottom else palette.cardBg)
                                    .border(1.dp, if (active) palette.accentBarBorder else palette.cardBorder, RoundedCornerShape(8.dp))
                                    .clickable { onSetFilter(f) }
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = f.label,
                                    color = if (active) Color.White else palette.textPrimary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (!state.hasStoragePermission) {
                        PermissionPromptCard(onGrant = onRequestStoragePermission)
                    } else {
                        AnimatedContent(
                            targetState = state.openConsole,
                            transitionSpec = {
                                (fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                                    scaleIn(initialScale = 0.90f, animationSpec = tween(220))) togetherWith
                                    (fadeOut(tween(150)) + scaleOut(targetScale = 1.06f, animationSpec = tween(150)))
                            },
                            label = "singleGridZoom"
                        ) { oc ->
                            if (oc == null) {
                                ConsoleFolderGrid(
                                    state = state,
                                    columns = gridCols,
                                    compact = isThreeTwo || gridCols >= 5,
                                    onSelect = onSelectFolder,
                                    onOpen = onOpenConsole,
                                    onRefresh = onRefresh
                                )
                            } else {
                                SaveItemsGrid(
                                    state = state,
                                    columns = gridCols,
                                    compact = isThreeTwo || gridCols >= 5,
                                    onSelect = onSelectSave,
                                    onOpenDetail = onOpenGameGroupDetail
                                )
                            }
                        }
                    }
                }
            }
        }

        val isFolderView = state.openConsole == null
        ThreeDsBottomDock(
            leftLabel = if (isFolderView) "同步已游玩" else "返回机种",
            leftKeyHint = if (isFolderView) "X" else "B",
            onLeftClick = { if (isFolderView) onSyncAll() else onCloseConsole() },
            rightLabel = if (isFolderView) {
                state.selectedConsoleSummary?.let { "打开 ${it.consoleType.shortName}" } ?: "扫描"
            } else {
                "存档详情与对比"
            },
            rightKeyHint = "A",
            onRightClick = {
                if (isFolderView) {
                    state.selectedConsoleSummary?.let { onOpenConsole(it.consoleType) } ?: onRefresh()
                } else {
                    state.selectedGameGroup?.let { onOpenGameGroupDetail(it) } ?: onRefresh()
                }
            },
            compact = isThreeTwo
        )
    }
}

@Composable
private fun Single43Layout(
    state: AppUiState,
    onRequestStoragePermission: () -> Unit,
    onSelectFolder: (Int) -> Unit,
    onOpenConsole: (ConsoleType) -> Unit,
    onCloseConsole: () -> Unit,
    onSelectSave: (Int) -> Unit,
    onOpenGameGroupDetail: (com.savecube.threeds.model.GameSaveGroup) -> Unit,
    onSmartSyncGameGroup: (com.savecube.threeds.model.GameSaveGroup) -> Unit,
    onSyncConsole: (ConsoleType) -> Unit,
    onSyncAll: () -> Unit,
    onRefresh: () -> Unit,
    onCycleZoom: () -> Unit,
    onOpenModal: (ActiveModal) -> Unit,
    onSetFilter: (SyncFilter) -> Unit,
    onToggleShowPrepackaged: () -> Unit,
    onTogglePauseSync: () -> Unit,
    onStopSync: () -> Unit,
    onGridColumnsChanged: (Int) -> Unit
) {
    val palette = LocalThreeDsPalette.current
    val gridCols = when (state.gridDensity) {
        1 -> 3
        2 -> 4
        3 -> 5
        else -> 6
    }
    androidx.compose.runtime.LaunchedEffect(gridCols) { onGridColumnsChanged(gridCols) }

    Column(modifier = Modifier.fillMaxSize()) {
        ThreeDsStatusBar(
            cloudHealth = state.cloudHealth,
            isSyncing = state.syncProgress.active,
            compact = true,
            onCloudClick = { onOpenModal(ActiveModal.CLOUD_CONFIG) }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            ThreeDsCornerTab(
                position = CornerTabPosition.TOP_LEFT,
                useAccent = true,
                onClick = { if (state.openConsole != null) onCloseConsole() else onOpenModal(ActiveModal.SETTINGS) }
            ) {
                Icon(
                    imageVector = if (state.openConsole != null) Icons.AutoMirrored.Rounded.ArrowBack else Icons.Rounded.Home,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }

            ThreeDsUtilityStrip(
                pendingCount = state.totalPendingCount,
                compact = true,
                isRefreshing = state.isScanning,
                onRefresh = onRefresh,
                onSyncAll = onSyncAll,
                onOpenCloud = { onOpenModal(ActiveModal.CLOUD_CONFIG) },
                onOpenLogs = { onOpenModal(ActiveModal.LOGS_AND_DEVICES) },
                onOpenSearch = { onOpenModal(ActiveModal.SEARCH_FILTER) },
                onOpenSettings = { onOpenModal(ActiveModal.SETTINGS) },
                modifier = Modifier.padding(top = 4.dp)
            )

            ThreeDsCornerTab(
                position = CornerTabPosition.TOP_RIGHT,
                useAccent = true,
                onClick = onCycleZoom
            ) {
                Icon(Icons.Rounded.Apps, contentDescription = "网格缩放", tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }

        AnimatedVisibility(visible = state.syncProgress.active) {
            com.savecube.threeds.ui.components.ThreeDsSyncProgressBanner(
                progress = state.syncProgress,
                onTogglePause = onTogglePauseSync,
                onStop = onStopSync,
                compact = true,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp)
            )
        }

        // Mini Hero Strip with AnimatedContent
        val save = state.selectedSaveEntry
        val folder = state.selectedConsoleSummary
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 5.dp)
                .shadow(3.dp, RoundedCornerShape(14.dp))
                .clip(RoundedCornerShape(14.dp))
                .background(palette.cardBg)
                .border(1.5.dp, palette.cardBorder, RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (save == null && folder != null) {
                Console3DModelView(
                    consoleType = folder.consoleType,
                    syncState = folder.healthState,
                    size = 62.dp
                )
            } else {
                ThreeDsFloatingHeroEmblem(
                    consoleType = save?.consoleType ?: folder?.consoleType,
                    title = save?.gameName ?: folder?.consoleType?.displayName ?: "云档盒",
                    syncState = save?.syncState ?: folder?.healthState,
                    iconFilePath = save?.iconFilePath,
                    size = 52.dp
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = save?.gameName ?: folder?.consoleType?.displayName ?: "云档盒",
                        color = palette.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    (save?.syncState ?: folder?.healthState)?.let { SyncStateChip(it, fontSize = 10.sp) }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (save != null) {
                        SyncEngine.describeTimeDiff(save)
                    } else if (folder != null) {
                        "已游玩 ${folder.playedCount} · 已同步 ${folder.syncedCount} · ${formatBytes(folder.totalLocalBytes)}"
                    } else {
                        state.cloudHealth.message
                    },
                    color = palette.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            ThreeDsActionButton(
                text = if (save != null) "同步" else "全同步",
                icon = Icons.Rounded.Sync,
                compact = true,
                onClick = {
                    val grp = state.selectedGameGroup
                    if (grp != null) onSmartSyncGameGroup(grp)
                    else if (folder != null) onSyncConsole(folder.consoleType)
                    else onSyncAll()
                }
            )
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (!state.hasStoragePermission) {
                PermissionPromptCard(onGrant = onRequestStoragePermission)
            } else {
                AnimatedContent(
                    targetState = state.openConsole,
                    transitionSpec = {
                        (fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                            scaleIn(initialScale = 0.90f, animationSpec = tween(220))) togetherWith
                            (fadeOut(tween(150)) + scaleOut(targetScale = 1.06f, animationSpec = tween(150)))
                    },
                    label = "single43Zoom"
                ) { oc ->
                    if (oc == null) {
                        ConsoleFolderGrid(
                            state = state,
                            columns = gridCols,
                            compact = gridCols >= 5,
                            onSelect = onSelectFolder,
                            onOpen = onOpenConsole,
                            onRefresh = onRefresh
                        )
                    } else {
                        SaveItemsGrid(
                            state = state,
                            columns = gridCols,
                            compact = gridCols >= 5,
                            onSelect = onSelectSave,
                            onOpenDetail = onOpenGameGroupDetail
                        )
                    }
                }
            }
        }

        val isFolderView = state.openConsole == null
        ThreeDsBottomDock(
            leftLabel = if (isFolderView) "同步机种" else "返回机种",
            leftKeyHint = if (isFolderView) "X" else "B",
            onLeftClick = {
                if (isFolderView) {
                    state.selectedConsoleSummary?.let { onSyncConsole(it.consoleType) } ?: onSyncAll()
                } else onCloseConsole()
            },
            rightLabel = if (isFolderView) "进入机种" else "详情与对比",
            rightKeyHint = "A",
            onRightClick = {
                if (isFolderView) {
                    state.selectedConsoleSummary?.let { onOpenConsole(it.consoleType) } ?: onRefresh()
                } else {
                    state.selectedGameGroup?.let { onOpenGameGroupDetail(it) } ?: onRefresh()
                }
            },
            compact = true
        )
    }
}
