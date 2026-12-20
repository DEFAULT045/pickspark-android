package com.pickspark.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pickspark.app.core.Settings

@Immutable
data class PsColors(
    val dark: Boolean = false,
    val bg: Color = Color(0xFFF2F2F7),
    val bgBrush: Brush? = null,
    val text: Color = Color(0xFF1C1C1E),
    val text2: Color = Color(0xFF6C6C70),
    val text3: Color = Color(0xFF8E8E93),
    val fill: Color = Color(0x1F767680),
    val fillStrong: Color = Color(0x38767680),
    val sep: Color = Color(0x29606043),
    val sepStrong: Color = Color(0x47606043),
    val accent: Color = Color(0xFF007AFF),
    val accentDeep: Color = Color(0xFF0066D6),
    val accentSoft: Color = Color(0x1F007AFF),
    val cardBrush: Brush = Brush.linearGradient(listOf(Color.White, Color.White)),
    val cardSolid: Color = Color.White,
    val cardShadow: Float = 0.05f,
    val stickyBg: Color = Color(0xE0F2F2F7),
    val barBg: Color = Color(0xDBF2F2F7),
    val tabBrush: Brush = Brush.linearGradient(listOf(Color(0xE0FFFFFF), Color(0xE0FFFFFF))),
    val tabBorder: Color = Color(0x0A000000),
    val tabActiveBg: Color = Color(0x1A007AFF),
    val segOnBg: Color = Color.White,
    val sheetBg: Color = Color(0xFFF2F2F7),
    val overlayBg: Color = Color(0x57000000),
    val genStart: Color = Color(0xFF1B8FFF),
    val genEnd: Color = Color(0xFF0071E3),
    val dockChipBg: Color = Color(0xE0FFFFFF),
    val inkBg: Color = Color(0xFF1C1C1E),
    val inkFg: Color = Color.White,
    val switchOff: Color = Color(0x4D787880),
    val negative: Color = Color(0xFFC93400),
    val toastBg: Color = Color(0xEB1C1C1E),
    val badgeBg: Color = Color(0x1F767680),
    val badgeFg: Color = Color(0xFF6C6C70),
) {
    val genBrush: Brush get() = Brush.verticalGradient(listOf(genStart, genEnd))
}

private fun rgba(r: Int, g: Int, b: Int, a: Float) = Color(r, g, b, (a * 255).toInt())

private val APPLE_LIGHT = PsColors()
private val APPLE_DARK = PsColors(
    dark = true,
    bg = Color(0xFF000000),
    text = Color.White,
    text2 = Color(0xFFAEAEB2),
    text3 = Color(0xFF8E8E93),
    fill = rgba(118, 118, 128, 0.24f),
    fillStrong = rgba(118, 118, 128, 0.38f),
    sep = rgba(84, 84, 88, 0.62f),
    sepStrong = rgba(120, 120, 128, 0.55f),
    accent = Color(0xFF0A84FF),
    accentDeep = Color(0xFF409CFF),
    accentSoft = rgba(10, 132, 255, 0.22f),
    cardBrush = Brush.linearGradient(listOf(Color(0xFF1C1C1E), Color(0xFF1C1C1E))),
    cardSolid = Color(0xFF1C1C1E),
    cardShadow = 0.35f,
    stickyBg = rgba(0, 0, 0, 0.86f),
    barBg = rgba(0, 0, 0, 0.82f),
    tabBrush = Brush.linearGradient(listOf(Color(0xE61C1C1E), Color(0xE61C1C1E))),
    tabBorder = rgba(255, 255, 255, 0.08f),
    tabActiveBg = rgba(10, 132, 255, 0.16f),
    segOnBg = Color(0xFF636366),
    sheetBg = Color(0xFF1C1C1E),
    overlayBg = rgba(0, 0, 0, 0.55f),
    genStart = Color(0xFF2E9BFF),
    genEnd = Color(0xFF0A7CFF),
    dockChipBg = rgba(44, 44, 46, 0.88f),
    inkBg = Color(0xFFF2F2F7),
    inkFg = Color(0xFF1C1C1E),
    switchOff = rgba(120, 120, 128, 0.42f),
    negative = Color(0xFFFF6961),
    toastBg = rgba(58, 58, 60, 0.95f),
    badgeBg = rgba(118, 118, 128, 0.26f),
    badgeFg = Color(0xFFAEAEB2),
)

val LocalPs = staticCompositionLocalOf { APPLE_LIGHT }

val Ps: PsColors
    @Composable get() = LocalPs.current

@Composable
fun resolvePs(settings: Settings, darkOverride: Boolean? = null): PsColors {
    val dark = if (darkOverride != null) {
        darkOverride
    } else {
        when (settings.colorMode) {
            "dark" -> true
            "light" -> false
            else -> isSystemInDarkTheme()
        }
    }
    return if (dark) APPLE_DARK else APPLE_LIGHT
}

/** 主题底色实色（背景图模式下 ps.bg 会变透明，渐变保护层等需要这个实色） */
val PsColors.bgSolid: Color
    get() = if (dark) Color(0xFF000000) else Color(0xFFF2F2F7)

@Composable
fun PickSparkTheme(settings: Settings, psOverride: PsColors? = null, content: @Composable () -> Unit) {
    val ps = psOverride ?: resolvePs(settings)
    CompositionLocalProvider(LocalPs provides ps, content = content)
}

/** 有背景图时：底色透明，卡片/栏位保留半透明让背景从间隙透出来，同时把灰色文字加深/提亮一档保证可读 */
fun PsColors.withBackgroundImage(): PsColors {
    val cardA = if (dark) 0.86f else 0.90f
    val cardHi = cardSolid.copy(alpha = cardA)
    val cardLo = cardSolid.copy(alpha = cardA * 0.92f)
    return copy(
        bg = Color.Transparent,
        text2 = if (dark) Color(0xFFC7C7CC) else Color(0xFF4A4A4E),
        text3 = if (dark) Color(0xFFAEAEB2) else Color(0xFF5E5E63),
        cardSolid = cardHi,
        cardBrush = Brush.linearGradient(listOf(cardHi, cardLo)),
        stickyBg = barBg.copy(alpha = 0.62f),
        barBg = barBg.copy(alpha = 0.60f),
        tabBrush = Brush.verticalGradient(
            listOf(cardSolid.copy(alpha = 0.90f), cardSolid.copy(alpha = 0.82f))
        ),
        dockChipBg = cardSolid.copy(alpha = 0.86f),
        sheetBg = sheetBg.copy(alpha = if (dark) 0.93f else 0.95f),
    )
}

/** 卡片外观：圆角渐变底 + 轻阴影 */
@Composable
fun Modifier.psCard(radius: Dp = 18.dp, alpha: Float = 1f): Modifier {
    val ps = Ps
    return this
        .shadow(
            elevation = 6.dp, shape = RoundedCornerShape(radius),
            ambientColor = Color.Black.copy(alpha = ps.cardShadow * 0.5f),
            spotColor = Color.Black.copy(alpha = ps.cardShadow * 0.5f),
        )
        .clip(RoundedCornerShape(radius))
        .background(ps.cardBrush, RoundedCornerShape(radius))
}

/** 解析 #RRGGBB / #AARRGGBB，失败时回退 */
fun parseHex(hex: String, fallback: Color = Color(0xFFB9B1A0)): Color {
    val h = hex.trim().removePrefix("#")
    return try {
        when (h.length) {
            6 -> Color(0xFF000000 or h.toLong(16))
            8 -> Color(h.toLong(16))
            else -> fallback
        }
    } catch (e: Exception) { fallback }
}
