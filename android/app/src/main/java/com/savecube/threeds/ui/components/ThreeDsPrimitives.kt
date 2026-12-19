package com.savecube.threeds.ui.components

import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.savecube.threeds.model.CloudHealthInfo
import com.savecube.threeds.model.ConsoleFolderSummary
import com.savecube.threeds.model.ConsoleType
import com.savecube.threeds.model.SaveEntry
import com.savecube.threeds.model.SyncState
import com.savecube.threeds.model.ThreeDsThemeId
import com.savecube.threeds.storage.CoverImageCache
import com.savecube.threeds.ui.theme.LocalThreeDsPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

fun formatBytes(bytes: Long): String {
    if (bytes < 1024L) return "${bytes}B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(Locale.US, "%.2f MB", mb)
    return String.format(Locale.US, "%.2f GB", mb / 1024.0)
}

fun formatTimeShort(ms: Long?): String {
    if (ms == null || ms <= 0L) return "--"
    val sdf = SimpleDateFormat("MM/dd HH:mm", Locale.CHINA)
    return sdf.format(Date(ms))
}

fun formatDateTimeFull(ms: Long?): String {
    if (ms == null || ms <= 0L) return "暂无记录"
    val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA)
    return sdf.format(Date(ms))
}

/**
 * Loads HD ROM box cover art asynchronously on IO thread with LRU cache & smooth fade-in!
 */
@Composable
fun rememberAsyncCover(path: String?, maxPx: Int = 280): ImageBitmap? {
    var bmp by remember(path) { mutableStateOf(path?.let { CoverImageCache.get(it) }) }
    LaunchedEffect(path) {
        if (path != null && bmp == null) {
            bmp = withContext(Dispatchers.IO) {
                CoverImageCache.loadSync(path, maxPx)
            }
        }
    }
    return bmp
}

@Composable
fun ThreeDsWallpaper(modifier: Modifier = Modifier) {
    val palette = LocalThreeDsPalette.current
    val infinite = rememberInfiniteTransition(label = "wallpaper")
    val drift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(26000, easing = LinearEasing), RepeatMode.Restart),
        label = "drift"
    )

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(palette.canvasBg, palette.canvasBgSecondary)
                )
            )
    ) {
        val w = size.width
        val h = size.height

        if (palette.id == ThreeDsThemeId.ANIMAL_BREEZE) {
            val offsetY = drift * h * 0.25f
            val motifs = listOf(
                Triple(0.08f, 0.16f, 0),
                Triple(0.24f, 0.72f, 1),
                Triple(0.35f, 0.26f, 2),
                Triple(0.68f, 0.14f, 2),
                Triple(0.84f, 0.30f, 1),
                Triple(0.92f, 0.68f, 3),
                Triple(0.14f, 0.86f, 1),
                Triple(0.56f, 0.82f, 0),
                Triple(0.74f, 0.76f, 3),
                Triple(0.45f, 0.48f, 4)
            )
            motifs.forEachIndexed { idx, (fx, fy, kind) ->
                val cx = w * fx
                val cy = ((h * fy + offsetY * (if (idx % 2 == 0) 0.35f else -0.25f)) % (h + 80f) + (h + 80f)) % (h + 80f) - 40f
                when (kind) {
                    0 -> drawCircle(Color(0x186E7C74), radius = 18.dp.toPx(), center = Offset(cx, cy))
                    1 -> {
                        val r = 14.dp.toPx()
                        drawLine(
                            color = Color(0x382E8B45),
                            start = Offset(cx - r * 1.15f, cy + r * 0.45f),
                            end = Offset(cx - r * 0.65f, cy + r * 0.1f),
                            strokeWidth = 3.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        val path = Path().apply {
                            moveTo(cx - r * 0.7f, cy + r * 0.1f)
                            cubicTo(cx - r * 0.55f, cy - r * 1.05f, cx + r * 0.85f, cy - r * 0.95f, cx + r * 0.95f, cy - r * 0.05f)
                            cubicTo(cx + r * 0.9f, cy + r * 0.85f, cx - r * 0.35f, cy + r * 0.95f, cx - r * 0.7f, cy + r * 0.1f)
                            close()
                        }
                        drawPath(path, Color(0x302E8B45))
                        drawCircle(palette.canvasBg, radius = r * 0.28f, center = Offset(cx + r * 0.62f, cy - r * 0.48f))
                    }
                    2 -> {
                        val s = 11.dp.toPx()
                        drawRoundRect(
                            color = Color(0x30F2B600),
                            topLeft = Offset(cx - s, cy - s * 0.5f),
                            size = Size(s * 2f, s * 1.6f),
                            cornerRadius = CornerRadius(4.dp.toPx())
                        )
                        val roof = Path().apply {
                            moveTo(cx - s * 1.25f, cy - s * 0.45f)
                            lineTo(cx, cy - s * 1.45f)
                            lineTo(cx + s * 1.25f, cy - s * 0.45f)
                            close()
                        }
                        drawPath(roof, Color(0x30F2B600))
                    }
                    3 -> {
                        drawCircle(Color(0x2CE84D1C), radius = 12.dp.toPx(), center = Offset(cx, cy))
                        drawCircle(Color(0x3543A047), radius = 3.5.dp.toPx(), center = Offset(cx + 3.dp.toPx(), cy - 11.dp.toPx()))
                    }
                    else -> {
                        drawCircle(Color(0x3AF2B600), radius = 5.dp.toPx(), center = Offset(cx - 24.dp.toPx(), cy))
                        drawCircle(Color(0x3A2E8B45), radius = 4.dp.toPx(), center = Offset(cx + 32.dp.toPx(), cy + 16.dp.toPx()))
                    }
                }
            }
        } else {
            val step = 26.dp.toPx()
            val dotColor = if (palette.isDark) Color(0x16FFFFFF) else Color(0x142A4058)
            var y = 0f
            while (y < h) {
                var x = 0f
                while (x < w) {
                    drawCircle(dotColor, radius = 1.6.dp.toPx(), center = Offset(x, y))
                    x += step
                }
                y += step
            }
        }
    }
}

@Composable
fun ThreeDsStatusBar(
    cloudHealth: CloudHealthInfo,
    isSyncing: Boolean,
    compact: Boolean = false,
    onCloudClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalThreeDsPalette.current
    val context = LocalContext.current

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var batteryPct by remember { mutableIntStateOf(100) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            if (intent != null) {
                val lvl = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, 100)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                batteryPct = (lvl * 100 / scale).coerceIn(0, 100)
            }
            delay(15_000)
        }
    }

    val cal = remember(nowMs) { Calendar.getInstance().apply { timeInMillis = nowMs } }
    val weekday = when (cal.get(Calendar.DAY_OF_WEEK)) {
        Calendar.SUNDAY -> "日"
        Calendar.MONDAY -> "一"
        Calendar.TUESDAY -> "二"
        Calendar.WEDNESDAY -> "三"
        Calendar.THURSDAY -> "四"
        Calendar.FRIDAY -> "五"
        else -> "六"
    }
    val dateStr = remember(nowMs) {
        String.format(
            Locale.CHINA,
            "%02d/%02d(%s) %02d:%02d",
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
            weekday,
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE)
        )
    }

    val pillTop = if (cloudHealth.connected) palette.statusPillTop else palette.statusPillOfflineTop
    val pillBottom = if (cloudHealth.connected) palette.statusPillBottom else palette.statusPillOfflineBottom
    val barHeight = if (compact) 30.dp else 36.dp

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(barHeight)
            .padding(horizontal = if (compact) 10.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Canvas(modifier = Modifier.size(width = 20.dp, height = 16.dp)) {
                val barW = size.width / 5.5f
                val gap = barW * 0.45f
                val activeColor = if (cloudHealth.connected) Color(0xFF28A9E6) else Color(0xFF9AA8B2)
                for (i in 0 until 4) {
                    val bh = size.height * (0.3f + i * 0.23f)
                    drawRoundRect(
                        color = activeColor,
                        topLeft = Offset(i * (barW + gap), size.height - bh),
                        size = Size(barW, bh),
                        cornerRadius = CornerRadius(2.dp.toPx())
                    )
                }
            }

            Box(
                modifier = Modifier
                    .height(if (compact) 22.dp else 25.dp)
                    .shadow(2.dp, RoundedCornerShape(7.dp))
                    .clip(RoundedCornerShape(7.dp))
                    .background(Brush.verticalGradient(listOf(pillTop, pillBottom)))
                    .border(1.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(7.dp))
                    .clickable(onClick = onCloudClick)
                    .padding(horizontal = if (compact) 10.dp else 14.dp),
                contentAlignment = Alignment.Center
            ) {
                val label = when {
                    isSyncing -> "云同步中…"
                    cloudHealth.connected -> "${cloudHealth.backend.shortLabel} · 在线"
                    else -> "${cloudHealth.backend.shortLabel} · 未连接"
                }
                Text(
                    text = label,
                    color = Color.White,
                    fontSize = if (compact) 11.sp else 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp)
        ) {
            Text(
                text = dateStr,
                color = palette.textPrimary,
                fontSize = if (compact) 12.sp else 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "$batteryPct%",
                color = palette.textPrimary,
                fontSize = if (compact) 12.sp else 14.sp,
                fontWeight = FontWeight.Bold
            )
            Canvas(modifier = Modifier.size(width = 28.dp, height = 15.dp)) {
                val bodyW = size.width - 4.dp.toPx()
                val strokeColor = palette.textPrimary.copy(alpha = 0.85f)
                drawRoundRect(
                    color = strokeColor,
                    topLeft = Offset(0f, 1.dp.toPx()),
                    size = Size(bodyW, size.height - 2.dp.toPx()),
                    cornerRadius = CornerRadius(3.dp.toPx()),
                    style = Stroke(width = 1.8.dp.toPx())
                )
                drawRoundRect(
                    color = strokeColor,
                    topLeft = Offset(bodyW + 1.dp.toPx(), size.height * 0.28f),
                    size = Size(3.dp.toPx(), size.height * 0.44f),
                    cornerRadius = CornerRadius(1.5.dp.toPx())
                )
                val fillColor = when {
                    batteryPct <= 20 -> Color(0xFFE53935)
                    batteryPct <= 45 -> Color(0xFFFB8C00)
                    else -> Color(0xFF2CB5E8)
                }
                val pad = 3.dp.toPx()
                val fillW = ((bodyW - pad * 2) * (batteryPct / 100f)).coerceAtLeast(2f)
                drawRoundRect(
                    color = fillColor,
                    topLeft = Offset(pad, pad + 0.5.dp.toPx()),
                    size = Size(fillW, size.height - pad * 2 - 1.dp.toPx()),
                    cornerRadius = CornerRadius(1.5.dp.toPx())
                )
            }
        }
    }
}

enum class CornerTabPosition { TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT }

@Composable
fun ThreeDsCornerTab(
    position: CornerTabPosition,
    useAccent: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalThreeDsPalette.current
    val shape = when (position) {
        CornerTabPosition.TOP_LEFT -> RoundedCornerShape(bottomEnd = 20.dp)
        CornerTabPosition.TOP_RIGHT -> RoundedCornerShape(bottomStart = 20.dp)
        CornerTabPosition.BOTTOM_LEFT -> RoundedCornerShape(topEnd = 18.dp)
        CornerTabPosition.BOTTOM_RIGHT -> RoundedCornerShape(topStart = 18.dp)
    }
    val bgBrush = if (useAccent) {
        Brush.verticalGradient(listOf(palette.accentBarTop, palette.accentBarBottom))
    } else {
        Brush.verticalGradient(listOf(palette.cornerEarBg.copy(alpha = 0.96f), palette.cornerEarBg))
    }
    val borderColor = if (useAccent) palette.accentBarBorder.copy(alpha = 0.55f) else palette.cardBorder

    Box(
        modifier = modifier
            .shadow(4.dp, shape)
            .clip(shape)
            .background(bgBrush)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
        content = content
    )
}

@Composable
fun ThreeDsStickerButton(
    icon: ImageVector,
    tint: Color,
    contentDescription: String,
    badgeCount: Int = 0,
    compact: Boolean = false,
    spinning: Boolean = false,
    onClick: () -> Unit
) {
    val palette = LocalThreeDsPalette.current
    val size = if (compact) 34.dp else 42.dp
    val spinDeg = if (spinning) {
        val inf = rememberInfiniteTransition(label = "stickerSpin")
        val deg by inf.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
            label = "deg"
        )
        deg
    } else 0f
    Box(
        modifier = Modifier
            .size(size)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.size(size - 2.dp),
            shape = RoundedCornerShape(12.dp),
            color = palette.stickerOutline,
            shadowElevation = 4.dp,
            border = BorderStroke(2.dp, tint.copy(alpha = 0.85f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                if (palette.isDark) Color(0xFF2D3846) else Color.White,
                                tint.copy(alpha = if (palette.isDark) 0.18f else 0.10f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = tint,
                    modifier = Modifier
                        .size(if (compact) 19.dp else 23.dp)
                        .graphicsLayer { rotationZ = spinDeg }
                )
            }
        }
        if (badgeCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFF04E23))
                    .border(1.5.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (badgeCount > 99) "99" else "$badgeCount",
                    color = Color.White,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

@Composable
fun ThreeDsUtilityStrip(
    pendingCount: Int,
    compact: Boolean = false,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onSyncAll: () -> Unit,
    onOpenCloud: () -> Unit,
    onOpenLogs: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ThreeDsStickerButton(
            icon = Icons.Rounded.Refresh,
            tint = Color(0xFF0097A7),
            contentDescription = "刷新本地与云端存档",
            compact = compact,
            spinning = isRefreshing,
            onClick = onRefresh
        )
        ThreeDsStickerButton(
            icon = Icons.Rounded.Sync,
            tint = Color(0xFF2EAA5B),
            contentDescription = "全部同步",
            badgeCount = pendingCount,
            compact = compact,
            onClick = onSyncAll
        )
        ThreeDsStickerButton(
            icon = Icons.Rounded.Cloud,
            tint = Color(0xFF268CE6),
            contentDescription = "云端配置",
            compact = compact,
            onClick = onOpenCloud
        )
        ThreeDsStickerButton(
            icon = Icons.Rounded.History,
            tint = Color(0xFFF28B1D),
            contentDescription = "日志与设备",
            compact = compact,
            onClick = onOpenLogs
        )
        ThreeDsStickerButton(
            icon = Icons.Rounded.Search,
            tint = Color(0xFF00A79D),
            contentDescription = "搜索筛选",
            compact = compact,
            onClick = onOpenSearch
        )
        ThreeDsStickerButton(
            icon = Icons.Rounded.Settings,
            tint = Color(0xFF5D768E),
            contentDescription = "显示与设置",
            compact = compact,
            onClick = onOpenSettings
        )
    }
}

/**
 * High-contrast, unmistakable 3DS Gamepad Selection Cursor!
 * - Spring pop-up scale (1.07f) & elevation lift on focused tile vs subtle calm state (0.95f) on unfocused tiles
 * - Crisp double-ring halo: Pure White outer glow + Vivid Animated Golden-Amber/Coral border + Bold 4-corner L-brackets
 * - Bouncing 3DS triangular pointer indicator (▼) floating at top-center so focus is 100% obvious on ANY background color!
 */
@Composable
fun ThreeDsCursorWrapper(
    selected: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.07f else 0.96f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium),
        label = "tileScale"
    )
    val liftY by animateDpAsState(
        targetValue = if (selected) (-3).dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "tileLift"
    )
    val dimAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0.86f,
        animationSpec = tween(180),
        label = "tileAlpha"
    )

    val infinite = rememberInfiniteTransition(label = "cursorPulse")
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(640, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse"
    )

    Box(
        modifier = modifier
            .zIndex(if (selected) 4f else 0f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationY = liftY.toPx()
                alpha = dimAlpha
            }
            .padding(5.dp)
    ) {
        content()

        if (selected) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val expand = (pulse * 2.4f).dp.toPx()
                val l = -expand
                val t = -expand
                val r = size.width + expand
                val b = size.height + expand
                val rectW = r - l
                val rectH = b - t
                val rad = CornerRadius(15.dp.toPx())

                // 1. Soft glowing amber aura
                drawRoundRect(
                    color = Color(0x66FFB300),
                    topLeft = Offset(l - 2.dp.toPx(), t - 2.dp.toPx()),
                    size = Size(rectW + 4.dp.toPx(), rectH + 4.dp.toPx()),
                    cornerRadius = CornerRadius(17.dp.toPx()),
                    style = Stroke(width = 6.dp.toPx())
                )
                // 2. Crisp pure-white high-contrast outer outline (guarantees visibility on red/blue/dark!)
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(l, t),
                    size = Size(rectW, rectH),
                    cornerRadius = rad,
                    style = Stroke(width = 4.6.dp.toPx())
                )
                // 3. Vivid animated golden-orange inner border
                val borderTint = if (pulse > 0.5f) Color(0xFFFFB300) else Color(0xFFFF5722)
                drawRoundRect(
                    color = borderTint,
                    topLeft = Offset(l, t),
                    size = Size(rectW, rectH),
                    cornerRadius = rad,
                    style = Stroke(width = 2.6.dp.toPx())
                )

                // 4. Bold 3DS 4-corner L-brackets with white outline
                val arm = (size.minDimension * 0.21f).coerceIn(11.dp.toPx(), 19.dp.toPx())
                val brkOff = 2.5.dp.toPx()
                fun drawBracket(x: Float, y: Float, dx: Float, dy: Float) {
                    val p = Path().apply {
                        moveTo(x, y + dy * arm)
                        lineTo(x, y)
                        lineTo(x + dx * arm, y)
                    }
                    drawPath(p, Color.White, style = Stroke(width = 6.2.dp.toPx(), cap = StrokeCap.Round))
                    drawPath(p, Color(0xFFFF4B1F), style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round))
                }
                drawBracket(l - brkOff, t - brkOff, 1f, 1f)
                drawBracket(r + brkOff, t - brkOff, -1f, 1f)
                drawBracket(l - brkOff, b + brkOff, 1f, -1f)
                drawBracket(r + brkOff, b + brkOff, -1f, -1f)

                // 5. Bouncing 3DS triangular pointer arrow (▼) at top-center!
                val arrowBob = (pulse * 3.2f).dp.toPx()
                val ax = size.width / 2f
                val ay = t - 4.dp.toPx() - arrowBob
                val aw = 7.5.dp.toPx()
                val ah = 7.5.dp.toPx()
                val tri = Path().apply {
                    moveTo(ax, ay + ah)
                    lineTo(ax - aw, ay - ah * 0.4f)
                    lineTo(ax + aw, ay - ah * 0.4f)
                    close()
                }
                drawPath(tri, Color.White, style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round))
                drawPath(tri, Color(0xFFFFB300))
            }
        }
    }
}

/**
 * Authentic 3DS Console Folder Tile with folded top ear, peeking paper, played/synced count, and crisp focus highlight.
 */
@Composable
fun ThreeDsFolderTile(
    folder: ConsoleFolderSummary,
    selected: Boolean,
    showPrepackaged: Boolean = false,
    compact: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalThreeDsPalette.current
    val console = folder.consoleType
    val accent = Color(console.accentHex)
    val accentLight = Color(console.secondaryHex)

    ThreeDsCursorWrapper(
        selected = selected,
        modifier = modifier
            .fillMaxSize()
            .clickable(onClick = onClick)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize().padding(3.dp)) {
            val tileW = maxWidth.value.coerceAtLeast(48f)
            val titleSp = (tileW * 0.21f).coerceIn(13f, 26f).sp
            val countSp = (tileW * 0.105f).coerceIn(8.5f, 12.5f).sp
            val badgeDp = (tileW * 0.20f).coerceIn(14f, 22f).dp
            val topPadDp = (tileW * 0.16f).coerceIn(10f, 20f).dp

            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val tabH = h * 0.16f
                val tabW = w * 0.44f
                val r = 10.dp.toPx()

                drawRoundRect(
                    color = if (selected) accent.copy(alpha = 0.42f) else palette.tileFrameShadow,
                    topLeft = Offset(2.dp.toPx(), tabH + 4.dp.toPx()),
                    size = Size(w - 2.dp.toPx(), h - tabH - 2.dp.toPx()),
                    cornerRadius = CornerRadius(r)
                )

                val backPath = Path().apply {
                    moveTo(0f, tabH + r)
                    lineTo(0f, r * 0.6f)
                    quadraticTo(0f, 0f, r * 0.6f, 0f)
                    lineTo(tabW - r * 0.5f, 0f)
                    quadraticTo(tabW, 0f, tabW + r * 0.6f, tabH * 0.72f)
                    lineTo(w - r, tabH * 0.72f)
                    quadraticTo(w, tabH * 0.72f, w, tabH + r)
                    lineTo(w, h - r)
                    quadraticTo(w, h, w - r, h)
                    lineTo(r, h)
                    quadraticTo(0f, h, 0f, h - r)
                    close()
                }
                drawPath(backPath, color = accent.copy(alpha = 0.85f))

                drawRoundRect(
                    color = Color.White.copy(alpha = 0.94f),
                    topLeft = Offset(w * 0.12f, tabH * 0.42f),
                    size = Size(w * 0.76f, h * 0.34f),
                    cornerRadius = CornerRadius(6.dp.toPx())
                )

                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(accentLight, accent)),
                    topLeft = Offset(0f, tabH * 1.05f),
                    size = Size(w, h - tabH * 1.05f),
                    cornerRadius = CornerRadius(r)
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = if (selected) 0.48f else 0.30f),
                    topLeft = Offset(4.dp.toPx(), tabH * 1.15f),
                    size = Size(w - 8.dp.toPx(), 4.dp.toPx()),
                    cornerRadius = CornerRadius(3.dp.toPx())
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = topPadDp, bottom = 5.dp, start = 5.dp, end = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = console.folderLabel,
                    color = Color.White,
                    fontSize = titleSp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.28f))
                        .padding(horizontal = 6.dp, vertical = 1.5.dp)
                ) {
                    val denominator = if (showPrepackaged) folder.totalCount else folder.playedCount
                    Text(
                        text = "${folder.syncedCount}/$denominator",
                        color = Color.White,
                        fontSize = countSp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            SyncStateCornerBadge(
                state = folder.healthState,
                size = badgeDp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 2.dp, end = 2.dp)
            )
        }
    }
}

/**
 * Authentic 3DS Warm Woven/Pearl Beveled Save Tile with real HD ROM Box Cover Art!
 */
@Composable
fun ThreeDsSaveTile(
    entry: SaveEntry,
    selected: Boolean,
    compact: Boolean = false,
    attachedStateCount: Int = 0,
    attachedBadgeLabel: String = "+${attachedStateCount}档",
    displaySyncState: SyncState = entry.syncState,
    displayTitle: String = entry.gameName,
    displayCoverPath: String? = entry.iconFilePath,
    displayIsPlayed: Boolean = entry.isPlayed,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalThreeDsPalette.current
    val accent = Color(entry.consoleType.accentHex)
    val accentLight = Color(entry.consoleType.secondaryHex)
    val coverBitmap = rememberAsyncCover(displayCoverPath, maxPx = 240)

    ThreeDsCursorWrapper(
        selected = selected,
        modifier = modifier
            .fillMaxSize()
            .clickable(onClick = onClick)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val tileW = maxWidth.value.coerceAtLeast(48f)
            val titleSp = (tileW * 0.11f).coerceIn(8.5f, 12.5f).sp
            val badgeDp = (tileW * 0.19f).coerceIn(14f, 20f).dp
            val framePadDp = (tileW * 0.048f).coerceIn(3f, 5.5f).dp

            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(1f)
                        .shadow(if (selected) 8.dp else 3.dp, RoundedCornerShape(14.dp))
                        .clip(RoundedCornerShape(14.dp))
                        .background(Brush.linearGradient(listOf(palette.tileFrameInner, palette.tileFrameOuter)))
                        .border(
                            width = 1.5.dp,
                            color = if (selected) Color(0xFFFFB300) else palette.tileFrameOuter,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .padding(framePadDp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Brush.verticalGradient(listOf(accentLight.copy(alpha = 0.92f), accent)))
                            .border(1.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (coverBitmap != null) {
                            Image(
                                bitmap = coverBitmap,
                                contentDescription = displayTitle,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(3.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(Color.Black.copy(alpha = 0.60f))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = entry.consoleType.shortName,
                                    color = Color.White,
                                    fontSize = 7.5.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        } else {
                            ConsoleCartridgeArt(
                                consoleType = entry.consoleType,
                                title = displayTitle,
                                compact = compact
                            )
                        }

                        // Attached save-states / multi-emulator count badge
                        if (attachedStateCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(3.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(Color(0xDD1A73E8))
                                    .border(0.8.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(5.dp))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = attachedBadgeLabel,
                                    color = Color.White,
                                    fontSize = 7.5.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }

                        if (!displayIsPlayed) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(3.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(Color(0xCC455A64))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = "预置",
                                    color = Color.White,
                                    fontSize = 7.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    SyncStateCornerBadge(
                        state = displaySyncState,
                        size = badgeDp,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(1.dp)
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = displayTitle,
                    color = palette.textPrimary,
                    fontSize = titleSp,
                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp)
                )
            }
        }
    }
}

@Composable
fun ConsoleCartridgeArt(
    consoleType: ConsoleType,
    title: String,
    compact: Boolean = false
) {
    val monogram = remember(title) {
        val cleaned = title.replace(Regex("[\\[\\]()【】·\\-_ ]"), "")
        cleaned.take(2).ifEmpty { consoleType.shortName }
    }
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawOval(
                color = Color.White.copy(alpha = 0.22f),
                topLeft = Offset(-size.width * 0.2f, -size.height * 0.45f),
                size = Size(size.width * 1.4f, size.height * 0.85f)
            )
            val grooveY = size.height * 0.84f
            drawLine(
                color = Color.Black.copy(alpha = 0.18f),
                start = Offset(size.width * 0.18f, grooveY),
                end = Offset(size.width * 0.82f, grooveY),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(4.dp)
        ) {
            Text(
                text = monogram,
                color = Color.White,
                fontSize = if (compact) 16.sp else 20.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1
            )
            Box(
                modifier = Modifier
                    .padding(top = 2.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color.Black.copy(alpha = 0.25f))
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            ) {
                Text(
                    text = consoleType.shortName,
                    color = Color.White.copy(alpha = 0.95f),
                    fontSize = if (compact) 7.5.sp else 9.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

@Composable
fun SyncStateCornerBadge(
    state: SyncState,
    size: Dp = 18.dp,
    modifier: Modifier = Modifier
) {
    val bg = Color(state.badgeHex)
    val icon = when (state) {
        SyncState.SYNCED -> Icons.Rounded.CheckCircle
        SyncState.LOCAL_ONLY, SyncState.LOCAL_NEWER -> Icons.Rounded.CloudUpload
        SyncState.CLOUD_ONLY, SyncState.CLOUD_NEWER -> Icons.Rounded.CloudDownload
        SyncState.CONFLICT -> Icons.Rounded.Warning
        SyncState.SYNCING -> Icons.Rounded.Sync
    }
    Box(
        modifier = modifier
            .size(size)
            .shadow(2.dp, CircleShape)
            .clip(CircleShape)
            .background(bg)
            .border(1.5.dp, Color.White, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = state.label,
            tint = Color.White,
            modifier = Modifier.size(size * 0.65f)
        )
    }
}

@Composable
fun ThreeDsFloatingHeroEmblem(
    consoleType: ConsoleType?,
    title: String,
    syncState: SyncState?,
    iconFilePath: String? = null,
    size: Dp = 112.dp,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "hero3d")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
        label = "phase"
    )
    val bobY = sin(phase) * 7f
    val rotY = cos(phase) * 14f
    val shadowScale = 0.85f + (sin(phase) * -0.10f)

    val accent = Color(consoleType?.accentHex ?: 0xFF54815E)
    val accentLight = Color(consoleType?.secondaryHex ?: 0xFF7CB686)
    val coverBitmap = rememberAsyncCover(iconFilePath, maxPx = 360)

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    translationY = bobY
                    rotationY = rotY
                    cameraDistance = 14f * density
                }
                .shadow(14.dp, RoundedCornerShape(24.dp), ambientColor = accent, spotColor = accent)
                .clip(RoundedCornerShape(24.dp))
                .background(Brush.linearGradient(listOf(accentLight, accent)))
                .border(3.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(24.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (coverBitmap != null) {
                Image(
                    bitmap = coverBitmap,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().padding(4.dp).clip(RoundedCornerShape(19.dp))
                )
            } else {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawOval(
                        color = Color.White.copy(alpha = 0.28f),
                        topLeft = Offset(-this.size.width * 0.25f, -this.size.height * 0.42f),
                        size = Size(this.size.width * 1.5f, this.size.height * 0.8f)
                    )
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.20f),
                        topLeft = Offset(this.size.width * 0.14f, this.size.height * 0.78f),
                        size = Size(this.size.width * 0.72f, this.size.height * 0.10f),
                        cornerRadius = CornerRadius(6.dp.toPx())
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = consoleType?.shortName ?: "云档",
                        color = Color.White,
                        fontSize = (size.value * 0.30f).sp,
                        fontWeight = FontWeight.Black
                    )
                    if (consoleType != null) {
                        Text(
                            text = "SAVE",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = (size.value * 0.11f).sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 2.sp
                        )
                    }
                }
            }

            if (syncState != null) {
                SyncStateCornerBadge(
                    state = syncState,
                    size = (size.value * 0.25f).dp.coerceIn(15.dp, 28.dp),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding((size.value * 0.05f).dp.coerceIn(2.dp, 7.dp))
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Canvas(
            modifier = Modifier
                .width(size * 0.72f * shadowScale)
                .height(10.dp)
        ) {
            drawOval(color = Color.Black.copy(alpha = 0.14f))
        }
    }
}

@Composable
fun ThreeDsPearlMetricSquare(
    icon: ImageVector,
    iconTint: Color,
    value: String,
    label: String,
    compact: Boolean = false,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalThreeDsPalette.current
    val tileBg = if (palette.isDark) {
        Brush.verticalGradient(listOf(Color(0xFF344150), Color(0xFF252F3B)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFE7EAE4)))
    }
    Column(
        modifier = modifier
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 46.dp else 56.dp)
                .shadow(4.dp, RoundedCornerShape(14.dp))
                .clip(RoundedCornerShape(14.dp))
                .background(tileBg)
                .border(
                    1.5.dp,
                    if (palette.isDark) Color(0xFF4C5D72) else Color(0xFFD5DCD3),
                    RoundedCornerShape(14.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(if (compact) 18.dp else 22.dp)
                )
                Text(
                    text = value,
                    color = palette.textPrimary,
                    fontSize = if (compact) 10.sp else 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
            }
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            color = palette.textSecondary,
            fontSize = if (compact) 9.sp else 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
fun ThreeDsBottomDock(
    leftLabel: String,
    leftKeyHint: String? = null,
    onLeftClick: () -> Unit,
    rightLabel: String,
    rightKeyHint: String = "A",
    onRightClick: () -> Unit,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalThreeDsPalette.current
    val shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    val h = if (compact) 40.dp else 48.dp

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(h)
            .shadow(8.dp, shape)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(palette.accentBarTop, palette.accentBarBottom)))
            .border(1.dp, palette.accentBarBorder.copy(alpha = 0.7f), shape),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(0.38f)
                .fillMaxHeight()
                .clickable(onClick = onLeftClick)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (leftKeyHint != null) {
                KeyCapGlyph(leftKeyHint, compact)
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = leftLabel,
                color = palette.accentBarContent,
                fontSize = if (compact) 13.sp else 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Box(
            modifier = Modifier
                .width(1.5.dp)
                .fillMaxHeight(0.72f)
                .background(Color.Black.copy(alpha = 0.25f))
        )

        Row(
            modifier = Modifier
                .weight(0.62f)
                .fillMaxHeight()
                .clickable(onClick = onRightClick)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            KeyCapGlyph(rightKeyHint, compact)
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = rightLabel,
                color = palette.accentBarContent,
                fontSize = if (compact) 14.sp else 16.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun KeyCapGlyph(letter: String, compact: Boolean = false, darkStyle: Boolean = false) {
    val size = if (compact) 18.dp else 21.dp
    val fg = if (darkStyle) Color(0xFF303A34) else Color.White
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .border(1.6.dp, fg, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = letter,
            color = fg,
            fontSize = if (compact) 10.sp else 11.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

@Composable
fun SyncStateChip(state: SyncState, fontSize: TextUnit = 11.sp) {
    val color = Color(state.badgeHex)
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.16f))
            .border(1.dp, color.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = state.label,
            color = color,
            fontSize = fontSize,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
fun ThreeDsActionButton(
    text: String,
    icon: ImageVector? = null,
    primary: Boolean = true,
    accentOverride: Color? = null,
    enabled: Boolean = true,
    compact: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalThreeDsPalette.current
    val shape = RoundedCornerShape(12.dp)
    val bgBrush = when {
        !enabled -> Brush.verticalGradient(listOf(Color(0xFFB0B8B4), Color(0xFF96A09B)))
        accentOverride != null -> Brush.verticalGradient(listOf(accentOverride.copy(alpha = 0.88f), accentOverride))
        primary -> Brush.verticalGradient(listOf(palette.accentBarTop, palette.accentBarBottom))
        else -> Brush.verticalGradient(
            listOf(
                if (palette.isDark) Color(0xFF344150) else Color(0xFFFFFFFF),
                if (palette.isDark) Color(0xFF283340) else Color(0xFFEBEFE9)
            )
        )
    }
    val fg = if (primary || accentOverride != null || !enabled) Color.White else palette.textPrimary

    Row(
        modifier = modifier
            .shadow(if (enabled) 3.dp else 0.dp, shape)
            .clip(shape)
            .background(bgBrush)
            .border(
                1.dp,
                if (primary || accentOverride != null) Color.White.copy(alpha = 0.25f) else palette.cardBorder,
                shape
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(
                horizontal = if (compact) 10.dp else 14.dp,
                vertical = if (compact) 7.dp else 10.dp
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(if (compact) 15.dp else 17.dp))
            Spacer(modifier = Modifier.width(5.dp))
        }
        Text(
            text = text,
            color = fg,
            fontSize = if (compact) 12.sp else 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

/**
 * Reusable 3DS Sync Progress Bar with Pause/Resume & Stop controls so sync can NEVER get stuck!
 */
@Composable
fun ThreeDsSyncProgressBanner(
    progress: com.savecube.threeds.model.SyncProgressState,
    onTogglePause: () -> Unit,
    onStop: () -> Unit,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalThreeDsPalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(4.dp, RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .background(palette.cardBg)
            .border(
                1.5.dp,
                if (progress.paused) Color(0xFFEF7F1A).copy(alpha = 0.75f) else Color(0xFF2EA7E0).copy(alpha = 0.7f),
                RoundedCornerShape(14.dp)
            )
            .padding(horizontal = if (compact) 10.dp else 14.dp, vertical = if (compact) 7.dp else 9.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = (if (progress.paused) "[已暂停] " else "") + "${progress.title} · ${progress.detail}",
                    color = palette.textPrimary,
                    fontSize = if (compact) 11.5.sp else 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "进度：${progress.current} / ${progress.total}",
                    color = if (progress.paused) Color(0xFFEF7F1A) else Color(0xFF1990D6),
                    fontSize = if (compact) 10.sp else 11.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            ThreeDsActionButton(
                text = if (progress.paused) "继续" else "暂停",
                accentOverride = Color(0xFFEF7F1A),
                compact = true,
                onClick = onTogglePause
            )
            ThreeDsActionButton(
                text = "停止",
                accentOverride = Color(0xFFE53935),
                compact = true,
                onClick = onStop
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        androidx.compose.material3.LinearProgressIndicator(
            progress = { progress.fraction.coerceAtLeast(0.06f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) 5.dp else 7.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = if (progress.paused) Color(0xFFEF7F1A) else Color(0xFF28A9E6),
            trackColor = palette.divider
        )
    }
}
