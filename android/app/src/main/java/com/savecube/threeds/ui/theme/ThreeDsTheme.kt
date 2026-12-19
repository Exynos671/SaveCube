package com.savecube.threeds.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.savecube.threeds.model.ThreeDsThemeId

@Immutable
data class ThreeDsPalette(
    val id: ThreeDsThemeId,
    val isDark: Boolean,
    val canvasBg: Color,
    val canvasBgSecondary: Color,
    val accentBarTop: Color,
    val accentBarBottom: Color,
    val accentBarBorder: Color,
    val accentBarContent: Color,
    val cornerEarBg: Color,
    val cornerEarContent: Color,
    val tileFrameOuter: Color,
    val tileFrameInner: Color,
    val tileFrameShadow: Color,
    val tileSurface: Color,
    val folderBodyTop: Color,
    val folderBodyBottom: Color,
    val folderTab: Color,
    val cursorColor: Color,
    val cursorGlow: Color,
    val statusPillTop: Color,
    val statusPillBottom: Color,
    val statusPillOfflineTop: Color,
    val statusPillOfflineBottom: Color,
    val cardBg: Color,
    val cardBorder: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val divider: Color,
    val sideArrowBg: Color,
    val stickerOutline: Color
)

fun paletteFor(id: ThreeDsThemeId): ThreeDsPalette = when (id) {
    // 1:1 inspired by user's Retroid Pocket Duo 3DS desktop (Animal Crossing Crisp White + Sage Green + Cream Woven Tile Frames + Coral Cursor!)
    ThreeDsThemeId.ANIMAL_BREEZE -> ThreeDsPalette(
        id = id,
        isDark = false,
        canvasBg = Color(0xFFFCFCFA),
        canvasBgSecondary = Color(0xFFF3F6F0),
        accentBarTop = Color(0xFF618F6B),
        accentBarBottom = Color(0xFF477251),
        accentBarBorder = Color(0xFF395C41),
        accentBarContent = Color(0xFFFFFFFF),
        cornerEarBg = Color(0xFFEBEEEC),
        cornerEarContent = Color(0xFF3B443E),
        tileFrameOuter = Color(0xFFE7D8B6),
        tileFrameInner = Color(0xFFF6EED9),
        tileFrameShadow = Color(0x30554422),
        tileSurface = Color(0xFFFFFFFF),
        folderBodyTop = Color(0xFF81C784),
        folderBodyBottom = Color(0xFF5FA565),
        folderTab = Color(0xFF6BB770),
        cursorColor = Color(0xFFF04E23),
        cursorGlow = Color(0x55FF6B3D),
        statusPillTop = Color(0xFF43C1F8),
        statusPillBottom = Color(0xFF1A9BE3),
        statusPillOfflineTop = Color(0xFFA0AEB8),
        statusPillOfflineBottom = Color(0xFF7D8B96),
        cardBg = Color(0xF6FFFFFF),
        cardBorder = Color(0xFFDDE5DA),
        textPrimary = Color(0xFF2B332E),
        textSecondary = Color(0xFF67756B),
        divider = Color(0x26445544),
        sideArrowBg = Color(0xCC76AD82),
        stickerOutline = Color(0xFFFFFFFF)
    )

    // Classic Nintendo 3DS Pearl Silver & Sky Aqua
    ThreeDsThemeId.CLASSIC_SILVER -> ThreeDsPalette(
        id = id,
        isDark = false,
        canvasBg = Color(0xFFF4F6F9),
        canvasBgSecondary = Color(0xFFE6ECF3),
        accentBarTop = Color(0xFF4EB3E8),
        accentBarBottom = Color(0xFF288CC9),
        accentBarBorder = Color(0xFF1F70A3),
        accentBarContent = Color(0xFFFFFFFF),
        cornerEarBg = Color(0xFFE5EAF0),
        cornerEarContent = Color(0xFF2F3E4E),
        tileFrameOuter = Color(0xFFD5DCE5),
        tileFrameInner = Color(0xFFFAFCFF),
        tileFrameShadow = Color(0x2B243B53),
        tileSurface = Color(0xFFFFFFFF),
        folderBodyTop = Color(0xFF7BC7F2),
        folderBodyBottom = Color(0xFF47A3DC),
        folderTab = Color(0xFF62B6E8),
        cursorColor = Color(0xFF00A0E9),
        cursorGlow = Color(0x5538BDF8),
        statusPillTop = Color(0xFF3EC4F8),
        statusPillBottom = Color(0xFF1B96D8),
        statusPillOfflineTop = Color(0xFF9EAAB5),
        statusPillOfflineBottom = Color(0xFF798694),
        cardBg = Color(0xF6FFFFFF),
        cardBorder = Color(0xFFD0DBE8),
        textPrimary = Color(0xFF1F2B38),
        textSecondary = Color(0xFF5D6E80),
        divider = Color(0x22203040),
        sideArrowBg = Color(0xCC4DA8DF),
        stickerOutline = Color(0xFFFFFFFF)
    )

    // Nintendo 3DS Glossy Midnight Black
    ThreeDsThemeId.MIDNIGHT_GLOSS -> ThreeDsPalette(
        id = id,
        isDark = true,
        canvasBg = Color(0xFF191F27),
        canvasBgSecondary = Color(0xFF222A35),
        accentBarTop = Color(0xFF334152),
        accentBarBottom = Color(0xFF222C38),
        accentBarBorder = Color(0xFF4A5B70),
        accentBarContent = Color(0xFFF3F7FB),
        cornerEarBg = Color(0xFF28323F),
        cornerEarContent = Color(0xFFDCE5F0),
        tileFrameOuter = Color(0xFF3A4757),
        tileFrameInner = Color(0xFF27313D),
        tileFrameShadow = Color(0x66000000),
        tileSurface = Color(0xFF242D38),
        folderBodyTop = Color(0xFF3E7C6B),
        folderBodyBottom = Color(0xFF2A5B4E),
        folderTab = Color(0xFF346B5C),
        cursorColor = Color(0xFFFF6438),
        cursorGlow = Color(0x66FF784E),
        statusPillTop = Color(0xFF29B6F6),
        statusPillBottom = Color(0xFF0288D1),
        statusPillOfflineTop = Color(0xFF546373),
        statusPillOfflineBottom = Color(0xFF3C4957),
        cardBg = Color(0xEE232C37),
        cardBorder = Color(0xFF3A4859),
        textPrimary = Color(0xFFF0F4F8),
        textSecondary = Color(0xFF9CB0C4),
        divider = Color(0x33FFFFFF),
        sideArrowBg = Color(0xCC3C5269),
        stickerOutline = Color(0xFF334152)
    )

    // Pastel Mint Cream 3DS
    ThreeDsThemeId.MINT_CREAM -> ThreeDsPalette(
        id = id,
        isDark = false,
        canvasBg = Color(0xFFF2FBF7),
        canvasBgSecondary = Color(0xFFE3F5EC),
        accentBarTop = Color(0xFF3FA892),
        accentBarBottom = Color(0xFF2A8673),
        accentBarBorder = Color(0xFF1F695A),
        accentBarContent = Color(0xFFFFFFFF),
        cornerEarBg = Color(0xFFDDF0E7),
        cornerEarContent = Color(0xFF254D44),
        tileFrameOuter = Color(0xFFC2E5D8),
        tileFrameInner = Color(0xFFEFFAF5),
        tileFrameShadow = Color(0x281B5E4E),
        tileSurface = Color(0xFFFFFFFF),
        folderBodyTop = Color(0xFF66C9B3),
        folderBodyBottom = Color(0xFF42A892),
        folderTab = Color(0xFF54BA9F),
        cursorColor = Color(0xFFFF6B4A),
        cursorGlow = Color(0x55FF8566),
        statusPillTop = Color(0xFF3CC5A8),
        statusPillBottom = Color(0xFF209E84),
        statusPillOfflineTop = Color(0xFF95AAA3),
        statusPillOfflineBottom = Color(0xFF728A82),
        cardBg = Color(0xF6FFFFFF),
        cardBorder = Color(0xFFC5E4D9),
        textPrimary = Color(0xFF1E3832),
        textSecondary = Color(0xFF52736B),
        divider = Color(0x22205044),
        sideArrowBg = Color(0xCC4BB59E),
        stickerOutline = Color(0xFFFFFFFF)
    )
}

val LocalThreeDsPalette = staticCompositionLocalOf { paletteFor(ThreeDsThemeId.ANIMAL_BREEZE) }

@Composable
fun SaveCubeThreeDsTheme(
    themeId: ThreeDsThemeId,
    content: @Composable () -> Unit
) {
    val palette = paletteFor(themeId)
    CompositionLocalProvider(LocalThreeDsPalette provides palette) {
        content()
    }
}
