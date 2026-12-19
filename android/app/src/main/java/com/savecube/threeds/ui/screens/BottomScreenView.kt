package com.savecube.threeds.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CropSquare
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.savecube.threeds.model.ConsoleType
import com.savecube.threeds.model.SaveEntry
import com.savecube.threeds.model.SaveKind
import com.savecube.threeds.state.ActiveModal
import com.savecube.threeds.state.AppUiState
import com.savecube.threeds.state.SyncFilter
import com.savecube.threeds.ui.components.CornerTabPosition
import com.savecube.threeds.ui.components.ThreeDsActionButton
import com.savecube.threeds.ui.components.ThreeDsBottomDock
import com.savecube.threeds.ui.components.ThreeDsCornerTab
import com.savecube.threeds.ui.components.ThreeDsFolderTile
import com.savecube.threeds.ui.components.ThreeDsSaveTile
import com.savecube.threeds.ui.components.ThreeDsUtilityStrip
import com.savecube.threeds.ui.components.ThreeDsWallpaper
import com.savecube.threeds.ui.theme.LocalThreeDsPalette

@Composable
fun BottomScreenView(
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
    val gridColumns = when (state.gridDensity) {
        1 -> 3
        2 -> 4
        3 -> 5
        else -> 6
    }
    LaunchedEffect(gridColumns) { onGridColumnsChanged(gridColumns) }
    val compactTiles = gridColumns >= 5

    Box(modifier = Modifier.fillMaxSize()) {
        ThreeDsWallpaper()

        Column(modifier = Modifier.fillMaxSize()) {
            // Top Bar: Corner Ears + Utility Sticker Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ThreeDsCornerTab(
                    position = CornerTabPosition.TOP_LEFT,
                    useAccent = true,
                    onClick = {
                        if (state.openConsole != null) onCloseConsole()
                        else onOpenModal(ActiveModal.SETTINGS)
                    }
                ) {
                    Icon(
                        imageVector = if (state.openConsole != null) Icons.AutoMirrored.Rounded.ArrowBack else Icons.Rounded.Home,
                        contentDescription = "主页或返回",
                        tint = palette.accentBarContent,
                        modifier = Modifier.size(22.dp)
                    )
                }

                ThreeDsUtilityStrip(
                    pendingCount = state.totalPendingCount,
                    compact = false,
                    isRefreshing = state.isScanning,
                    onRefresh = onRefresh,
                    onSyncAll = onSyncAll,
                    onOpenCloud = { onOpenModal(ActiveModal.CLOUD_CONFIG) },
                    onOpenLogs = { onOpenModal(ActiveModal.LOGS_AND_DEVICES) },
                    onOpenSearch = { onOpenModal(ActiveModal.SEARCH_FILTER) },
                    onOpenSettings = { onOpenModal(ActiveModal.SETTINGS) },
                    modifier = Modifier.padding(top = 6.dp)
                )

                ThreeDsCornerTab(
                    position = CornerTabPosition.TOP_RIGHT,
                    useAccent = true,
                    onClick = onCycleZoom
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CropSquare,
                            contentDescription = "大图标",
                            tint = palette.accentBarContent.copy(alpha = if (gridColumns <= 4) 1f else 0.55f),
                            modifier = Modifier.size(18.dp)
                        )
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(16.dp)
                                .background(Color.White.copy(alpha = 0.45f))
                        )
                        Icon(
                            imageVector = Icons.Rounded.Apps,
                            contentDescription = "紧凑图标",
                            tint = palette.accentBarContent.copy(alpha = if (gridColumns >= 5) 1f else 0.55f),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            // Smart Played-Only vs All Strip + Console Breadcrumb
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (state.openConsole != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(state.openConsole.accentHex))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = state.openConsole.displayName,
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Text(
                            text = "${state.visibleGameGroupsInOpenConsole.size} 款游戏",
                            color = palette.textSecondary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else {
                        Text(
                            text = "实机游玩 ${state.totalPlayedCount} 档 · 预置 ${state.totalPrepackagedCount}",
                            color = palette.textSecondary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    // One-tap Played-only vs Include Prepackaged toggle pill!
                    val showPre = state.config.showPrepackagedSaves
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (showPre) Color(0xFF546E7A) else palette.accentBarBottom)
                            .clickable(onClick = onToggleShowPrepackaged)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (showPre) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = if (showPre) "含预置" else "仅已游玩",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    AnimatedVisibility(
                        visible = state.openConsole != null,
                        enter = fadeIn(tween(180)) + expandVertically(),
                        exit = fadeOut(tween(140)) + shrinkVertically()
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            SyncFilter.entries.forEach { f ->
                                val active = state.syncFilter == f
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (active) palette.accentBarBottom else palette.cardBg)
                                        .border(1.dp, if (active) palette.accentBarBorder else palette.cardBorder, RoundedCornerShape(8.dp))
                                        .clickable { onSetFilter(f) }
                                        .padding(horizontal = 7.dp, vertical = 3.dp)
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

            // Silky 3DS Folder-Zoom AnimatedContent between Console Folders & Save Items!
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (!state.hasStoragePermission) {
                    PermissionPromptCard(onGrant = onRequestStoragePermission)
                } else {
                    AnimatedContent(
                        targetState = state.openConsole,
                        transitionSpec = {
                            if (targetState != null && initialState == null) {
                                // Opening a 3DS folder: smooth zoom-in + fade!
                                (fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                                    scaleIn(initialScale = 0.88f, animationSpec = tween(240, easing = FastOutSlowInEasing))) togetherWith
                                    (fadeOut(tween(160)) + scaleOut(targetScale = 1.08f, animationSpec = tween(160)))
                            } else if (targetState == null && initialState != null) {
                                // Closing folder back to Home: smooth zoom-out + fade!
                                (fadeIn(tween(230, easing = FastOutSlowInEasing)) +
                                    scaleIn(initialScale = 1.08f, animationSpec = tween(230, easing = FastOutSlowInEasing))) togetherWith
                                    (fadeOut(tween(150)) + scaleOut(targetScale = 0.88f, animationSpec = tween(150)))
                            } else {
                                // Switching console with L1/R1: crisp crossfade + subtle scale
                                (fadeIn(tween(200)) + scaleIn(initialScale = 0.96f, animationSpec = tween(200))) togetherWith
                                    fadeOut(tween(140))
                            }
                        },
                        label = "folderToSavesZoom"
                    ) { openConsole ->
                        if (openConsole == null) {
                            ConsoleFolderGrid(
                                state = state,
                                columns = gridColumns,
                                compact = compactTiles,
                                onSelect = onSelectFolder,
                                onOpen = onOpenConsole,
                                onRefresh = onRefresh
                            )
                        } else {
                            SaveItemsGrid(
                                state = state,
                                columns = gridColumns,
                                compact = compactTiles,
                                onSelect = onSelectSave,
                                onOpenDetail = onOpenGameGroupDetail
                            )
                        }
                    }
                }
            }

            val isFolderView = state.openConsole == null
            val leftLabel = if (isFolderView) {
                val cur = state.consoles.getOrNull(state.selectedFolderIndex)
                if (cur != null) "同步 ${cur.consoleType.shortName}" else "刷新扫描"
            } else {
                "返回机种"
            }
            val rightLabel = if (isFolderView) {
                val cur = state.consoles.getOrNull(state.selectedFolderIndex)
                if (cur != null) "进入 ${cur.consoleType.shortName}" else "重新扫描"
            } else {
                val cur = state.visibleGameGroupsInOpenConsole.getOrNull(state.selectedSaveIndex)
                if (cur != null) "详情 / 对比 / 同步" else "刷新"
            }

            ThreeDsBottomDock(
                leftLabel = leftLabel,
                leftKeyHint = if (isFolderView) "X" else "B",
                onLeftClick = {
                    if (isFolderView) {
                        state.consoles.getOrNull(state.selectedFolderIndex)
                            ?.let { onSyncConsole(it.consoleType) } ?: onRefresh()
                    } else {
                        onCloseConsole()
                    }
                },
                rightLabel = rightLabel,
                rightKeyHint = "A",
                onRightClick = {
                    if (isFolderView) {
                        state.consoles.getOrNull(state.selectedFolderIndex)
                            ?.let { onOpenConsole(it.consoleType) } ?: onRefresh()
                    } else {
                        state.visibleGameGroupsInOpenConsole.getOrNull(state.selectedSaveIndex)
                            ?.let { onOpenGameGroupDetail(it) } ?: onRefresh()
                    }
                }
            )
        }

        AnimatedVisibility(
            visible = state.toastMessage != null,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 58.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xE8243028))
                    .padding(horizontal = 16.dp, vertical = 7.dp)
            ) {
                Text(state.toastMessage.orEmpty(), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/**
 * Silky-smooth 120fps linear-scaling animated grid!
 * When switching icon size with L2/R2 triggers or the zoom ear button, every single tile smoothly
 * interpolates its exact width, height, and (x, y) grid position in real time with zero snap or pop!
 */
@Composable
private fun <T> SmoothZoomGrid(
    items: List<T>,
    keyOf: (T) -> Any,
    columns: Int,
    selectedIndex: Int,
    aspectRatio: Float,
    padH: Dp = 12.dp,
    padTop: Dp = 10.dp,
    padBottom: Dp = 16.dp,
    hGap: Dp = 8.dp,
    vGap: Dp = 10.dp,
    itemContent: @Composable (idx: Int, item: T) -> Unit
) {
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val zoomSpec = tween<Dp>(durationMillis = 240, easing = FastOutSlowInEasing)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val safeCols = columns.coerceAtLeast(1)
        val availW = (maxWidth - padH * 2 - hGap * (safeCols - 1)).coerceAtLeast(48.dp)
        val targetTileW = availW / safeCols
        val targetTileH = targetTileW / aspectRatio

        val animTileW by animateDpAsState(targetValue = targetTileW, animationSpec = zoomSpec, label = "zoomTileW")
        val animTileH by animateDpAsState(targetValue = targetTileH, animationSpec = zoomSpec, label = "zoomTileH")

        val rowCount = (items.size + safeCols - 1) / safeCols
        val targetTotalH = (padTop + padBottom + if (rowCount > 0) targetTileH * rowCount + vGap * (rowCount - 1) else 0.dp)
            .coerceAtLeast(maxHeight)
        val animTotalH by animateDpAsState(targetValue = targetTotalH, animationSpec = zoomSpec, label = "zoomTotalH")

        // Keep selected tile smoothly scrolled into view on navigation or zoom
        LaunchedEffect(selectedIndex, safeCols, targetTileH, items.size) {
            if (items.isNotEmpty() && selectedIndex in items.indices) {
                val selRow = selectedIndex / safeCols
                with(density) {
                    val topPx = (padTop + (targetTileH + vGap) * selRow).toPx()
                    val botPx = topPx + targetTileH.toPx() + padBottom.toPx()
                    val viewH = maxHeight.toPx()
                    val curScroll = scrollState.value.toFloat()
                    when {
                        topPx < curScroll + 8f -> scrollState.animateScrollTo((topPx - padTop.toPx()).toInt().coerceAtLeast(0))
                        botPx > curScroll + viewH -> scrollState.animateScrollTo((botPx - viewH).toInt().coerceAtLeast(0))
                    }
                }
            }
        }

        val scrollTopDp = with(density) { scrollState.value.toDp() }
        val viewBottomDp = scrollTopDp + maxHeight
        val bufferDp = targetTileH * 2.5f + 120.dp

        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(animTotalH)
            ) {
                items.forEachIndexed { idx, item ->
                    val col = idx % safeCols
                    val row = idx / safeCols
                    val targetX = padH + (targetTileW + hGap) * col
                    val targetY = padTop + (targetTileH + vGap) * row

                    key(keyOf(item)) {
                        val animX by animateDpAsState(targetValue = targetX, animationSpec = zoomSpec, label = "tileX")
                        val animY by animateDpAsState(targetValue = targetY, animationSpec = zoomSpec, label = "tileY")

                        val inViewport = items.size <= 36 ||
                            (animY + animTileH >= scrollTopDp - bufferDp && animY <= viewBottomDp + bufferDp) ||
                            (targetY + targetTileH >= scrollTopDp - bufferDp && targetY <= viewBottomDp + bufferDp)

                        if (inViewport) {
                            Box(
                                modifier = Modifier
                                    .offset(x = animX, y = animY)
                                    .size(width = animTileW, height = animTileH)
                            ) {
                                itemContent(idx, item)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ConsoleFolderGrid(
    state: AppUiState,
    columns: Int,
    compact: Boolean,
    onSelect: (Int) -> Unit,
    onOpen: (ConsoleType) -> Unit,
    onRefresh: () -> Unit
) {
    val palette = LocalThreeDsPalette.current

    if (state.consoles.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Rounded.FolderOpen,
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(44.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (state.isScanning) "正在扫描机种与封面…" else "暂无已游玩机种（点右上角「仅已游玩」可看全部）",
                    color = palette.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(10.dp))
                ThreeDsActionButton(
                    text = "重新扫描",
                    icon = Icons.Rounded.Refresh,
                    onClick = onRefresh
                )
            }
        }
        return
    }

    SmoothZoomGrid(
        items = state.consoles,
        keyOf = { it.consoleType.id },
        columns = columns,
        selectedIndex = state.selectedFolderIndex,
        aspectRatio = 1.02f
    ) { idx, folder ->
        val selected = idx == state.selectedFolderIndex
        ThreeDsFolderTile(
            folder = folder,
            selected = selected,
            showPrepackaged = state.config.showPrepackagedSaves,
            compact = compact,
            onClick = {
                if (selected) onOpen(folder.consoleType) else onSelect(idx)
            }
        )
    }
}

@Composable
fun SaveItemsGrid(
    state: AppUiState,
    columns: Int,
    compact: Boolean,
    onSelect: (Int) -> Unit,
    onOpenDetail: (com.savecube.threeds.model.GameSaveGroup) -> Unit
) {
    val palette = LocalThreeDsPalette.current
    val items = state.visibleGameGroupsInOpenConsole

    if (items.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "当前筛选下无存档（可切换「含预置」查看全部）",
                color = palette.textSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        return
    }

    SmoothZoomGrid(
        items = items,
        keyOf = { it.groupKey },
        columns = columns,
        selectedIndex = state.selectedSaveIndex,
        aspectRatio = 0.92f
    ) { idx, group ->
        val selected = idx == state.selectedSaveIndex
        val allStates = group.attachedStates.isNotEmpty() && group.attachedStates.all { it.kind == SaveKind.SAVE_STATE }
        val badgeText = if (allStates) "+${group.stateCount}即时" else "+${group.stateCount}档"
        ThreeDsSaveTile(
            entry = group.primarySave,
            selected = selected,
            compact = compact,
            attachedStateCount = group.stateCount,
            attachedBadgeLabel = badgeText,
            displaySyncState = group.syncState,
            displayTitle = group.gameName,
            displayCoverPath = group.coverFilePath,
            displayIsPlayed = group.isPlayed,
            onClick = {
                if (selected) onOpenDetail(group) else onSelect(idx)
            }
        )
    }
}

@Composable
fun PermissionPromptCard(onGrant: () -> Unit) {
    val palette = LocalThreeDsPalette.current
    Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(18.dp))
                .background(palette.cardBg)
                .border(1.5.dp, palette.cardBorder, RoundedCornerShape(18.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "需要全部文件访问权限",
                color = palette.textPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "用于扫描本地模拟器存档与 TF 卡 ROM 媒体封面。",
                color = palette.textSecondary,
                fontSize = 12.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(14.dp))
            ThreeDsActionButton(
                text = "前往授权管理所有文件",
                onClick = onGrant
            )
        }
    }
}
