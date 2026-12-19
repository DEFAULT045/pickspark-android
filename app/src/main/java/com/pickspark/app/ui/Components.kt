package com.pickspark.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/**
 * 统一的按压反馈：监听 pointer-down 立刻压下（100ms 级），松手用轻微回弹弹回 1。
 * 监听源与 clickable 共用，保证动画真的会被触发。
 */
@Composable
fun Modifier.pressClick(enabled: Boolean = true, scaleDown: Float = 0.96f, onClick: () -> Unit): Modifier {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val s by animateFloatAsState(
        targetValue = if (pressed && enabled) scaleDown else 1f,
        animationSpec = PsMotion.press(),
        label = "press",
    )
    return this
        .graphicsLayer { scaleX = s; scaleY = s }
        .clickable(interactionSource = src, indication = null, enabled = enabled) { onClick() }
}

enum class BtnKind { Fill, Primary, Ink, Ghost, Danger }

@Composable
fun PsBtn(
    text: String,
    modifier: Modifier = Modifier,
    kind: BtnKind = BtnKind.Fill,
    size: Int = 0, // 0 = 常规(44), 1 = sm(36), 2 = xs(30)
    enabled: Boolean = true,
    icon: ImageVector? = null,
    onClick: () -> Unit,
) {
    val ps = Ps
    val h = when (size) { 1 -> 36.dp; 2 -> 30.dp; else -> 44.dp }
    val r = when (size) { 1 -> 11.dp; 2 -> 9.dp; else -> 13.dp }
    val fs = when (size) { 1 -> 13.5.sp; 2 -> 12.5.sp; else -> 15.sp }
    val px = when (size) { 1 -> 14.dp; 2 -> 10.dp; else -> 18.dp }
    val shape = RoundedCornerShape(r)
    val bg: Color = when (kind) {
        BtnKind.Primary -> ps.accent
        BtnKind.Ink -> ps.inkBg
        BtnKind.Ghost -> Color.Transparent
        BtnKind.Danger -> Color(0x1AFF3B30)
        else -> ps.fill
    }
    val fg: Color = when (kind) {
        BtnKind.Primary -> Color.White
        BtnKind.Ink -> ps.inkFg
        BtnKind.Ghost -> ps.accent
        BtnKind.Danger -> Color(0xFFFF3B30)
        else -> ps.text
    }
    Box(
        modifier = modifier
            .heightIn(min = h)
            .pressClick(enabled = enabled, scaleDown = 0.97f) { onClick() }
            .then(
                if (kind == BtnKind.Primary) Modifier.shadow(
                    elevation = 3.dp, shape = shape,
                    ambientColor = ps.genStart.copy(alpha = 0.45f), spotColor = ps.genEnd.copy(alpha = 0.45f),
                ) else Modifier
            )
            .clip(shape)
            .background(SolidColor(bg))
            .alphaIf(!enabled)
            .padding(horizontal = px, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            if (icon != null) {
                Icon(icon, null, tint = fg, modifier = Modifier.size(if (size == 2) 13.dp else 15.dp))
                Spacer(Modifier.width(4.dp))
            }
            Text(text, color = fg, fontSize = fs, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
        }
    }
}

@Suppress("FunctionName")
private fun BrushOrColor(c: Color) = SolidColor(c)

@Composable
fun Modifier.alphaIf(dim: Boolean): Modifier = if (dim) this.then(Modifier.graphicsLayer { alpha = 0.38f }) else this

@Composable
fun PsIconBtn(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    tint: Color = Ps.text,
    bg: Boolean = true,
    onClick: () -> Unit,
) {
    val ps = Ps
    Box(
        modifier = modifier
            .size(size)
            .pressClick(scaleDown = 0.92f) { onClick() }
            .then(if (bg) Modifier.clip(CircleShape).background(ps.cardBrush) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(size * 0.55f))
    }
}

@Composable
fun PsSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    val ps = Ps
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val track by animateColorAsState(
        targetValue = if (checked) Color(0xFF34C759) else ps.switchOff,
        animationSpec = tween(PsMotion.BASE_MS, easing = PsMotion.EaseInOut), label = "swTrack",
    )
    val off by animateDpAsState(if (checked) 20.dp else 2.dp, PsMotion.bouncy(), label = "swOff")
    val stretch by animateDpAsState(if (pressed) 4.dp else 0.dp, PsMotion.responsive(), label = "swStretch")
    Box(
        modifier = Modifier
            .size(50.dp, 31.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(track)
            .clickable(interactionSource = src, indication = null) { onChange(!checked) },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .graphicsLayer { translationX = off.toPx() }
                .size(width = 27.dp + stretch, height = 27.dp)
                .shadow(2.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

@Composable
fun <T> PsSeg(options: List<Pair<T, String>>, value: T, modifier: Modifier = Modifier, onChange: (T) -> Unit) {
    val ps = Ps
    val idx = remember(options, value) { options.indexOfFirst { it.first == value }.coerceAtLeast(0) }
    val pos by animateFloatAsState(if (options.isEmpty()) 0f else idx.toFloat(), PsMotion.snappy(), label = "segPos")
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(ps.fill)
            .padding(2.dp),
    ) {
        val n = options.size.coerceAtLeast(1)
        val slotPx = constraints.maxWidth / n.toFloat()
        val density = LocalDensity.current
        val slotDp = with(density) { slotPx.toDp() }
        // 滑块：只挪 transform，不触发布局
        Box(
            Modifier
                .graphicsLayer { translationX = pos * slotPx }
                .width(slotDp)
                .height(32.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(ps.segOnBg)
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(0.dp)) {
            options.forEachIndexed { i, (v, label) ->
                val on = i == idx
                val fg by animateColorAsState(if (on) ps.text else ps.text2, tween(PsMotion.FAST_MS, easing = PsMotion.EaseOut), label = "segFg")
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onChange(v) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, fontSize = 13.sp, maxLines = 1, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, color = fg)
                }
            }
        }
    }
}

@Composable
fun PsChip(
    text: String,
    on: Boolean = false,
    suffix: String? = null,
    sub: Boolean = false,
    mini: Boolean = false,
    onClick: () -> Unit,
) {
    val ps = Ps
    val h = if (mini) 30.dp else if (sub) 30.dp else 34.dp
    val bg by animateColorAsState(
        when {
            on && sub -> ps.accentSoft
            on -> ps.accent
            sub -> Color.Transparent
            else -> ps.fill
        },
        tween(PsMotion.FAST_MS, easing = PsMotion.EaseOut), label = "chipBg",
    )
    val fg by animateColorAsState(
        when {
            on && sub -> ps.accent
            on -> Color.White
            sub -> ps.text2
            else -> ps.text
        },
        tween(PsMotion.FAST_MS, easing = PsMotion.EaseOut), label = "chipFg",
    )
    Row(
        modifier = Modifier
            .height(h)
            .pressClick(scaleDown = 0.95f) { onClick() }
            .clip(RoundedCornerShape(h / 2))
            .background(bg)
            .then(if (sub && !on) Modifier.border(1.dp, ps.sepStrong, RoundedCornerShape(h / 2)) else Modifier)
            .padding(horizontal = if (mini) 11.dp else 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(text, color = fg, fontSize = if (mini || sub) 12.5.sp else 13.5.sp, fontWeight = if (on && sub) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1)
        if (suffix != null) {
            Text(suffix, color = if (on) Color(0xCCFFFFFF) else ps.text3, fontSize = 10.5.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
fun CatBadge(cat: String) {
    val ps = Ps
    val label = when (cat) { "自定义" -> "其他"; "" -> "其他"; else -> cat }
    val (bg, fg) = when (cat) {
        "角色" -> if (ps.dark) Color(0x24AF52DE) to Color(0xFFD8A6FF) else Color(0x24AF52DE) to Color(0xFF9A4CD0)
        "服装" -> if (ps.dark) Color(0x1F007AFF) to Color(0xFF79C0FF) else Color(0x1F007AFF) to Color(0xFF0A6FE0)
        "外形" -> if (ps.dark) Color(0x2432ADE6) to Color(0xFF7DD8F5) else Color(0x2432ADE6) to Color(0xFF087EA4)
        "动作" -> if (ps.dark) Color(0x26FF9500) to Color(0xFFFFB65C) else Color(0x26FF9500) to Color(0xFFC26A00)
        "道具" -> if (ps.dark) Color(0x2434C759) to Color(0xFF6EE59A) else Color(0x2434C759) to Color(0xFF1E8A43)
        "场景" -> if (ps.dark) Color(0x215856D6) to Color(0xFFA9A8FF) else Color(0x215856D6) to Color(0xFF514FD0)
        else -> ps.badgeBg to ps.badgeFg
    }
    Text(
        label, color = fg, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
fun PsInput(
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    password: Boolean = false,
    singleLine: Boolean = true,
    minHeight: Dp = 44.dp,
    keyboardType: KeyboardType = KeyboardType.Text,
    fontSize: TextUnit = 15.sp,
) {
    val ps = Ps
    BasicTextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier,
        singleLine = singleLine,
        textStyle = TextStyle(color = ps.text, fontSize = fontSize, lineHeight = fontSize * 1.5f),
        cursorBrush = SolidColor(ps.accent),
        keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else keyboardType),
        decorationBox = { inner ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = minHeight)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ps.fill)
                    .padding(horizontal = 13.dp, vertical = if (singleLine) 0.dp else 10.dp),
                contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart,
            ) {
                if (value.isEmpty()) {
                    Text(placeholder, color = ps.text3, fontSize = fontSize, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                inner()
            }
        },
    )
}

@Composable
fun SearchBox(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    height: Dp = 42.dp,
) {
    val ps = Ps
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(13.dp))
            .background(ps.fill)
            .padding(start = 12.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, null, tint = ps.text3, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) Text(placeholder, color = ps.text3, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(color = ps.text, fontSize = 15.sp),
                cursorBrush = SolidColor(ps.accent),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (value.isNotEmpty()) {
            Box(
                Modifier.size(28.dp).clip(CircleShape).background(ps.fillStrong)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onChange("") },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Close, null, tint = ps.text2, modifier = Modifier.size(16.dp)) }
        }
    }
}

@Composable
fun ViewTitle(title: String, desc: String? = null, kicker: String? = null, trailing: (@Composable RowScope.() -> Unit)? = null) {
    val ps = Ps
    Column(Modifier.fillMaxWidth().padding(start = 2.dp, end = 2.dp, bottom = 10.dp)) {
        if (kicker != null) {
            Text(kicker, color = ps.text3, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, modifier = Modifier.padding(bottom = 4.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = ps.text, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp, modifier = Modifier.weight(1f))
            if (trailing != null) trailing()
        }
        if (desc != null) {
            Text(desc, color = ps.text2, fontSize = 13.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 5.dp))
        }
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, color = Ps.text3, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = modifier.padding(start = 4.dp, end = 4.dp, top = 16.dp, bottom = 6.dp))
}

@Composable
fun Dot(color: Color, size: Dp = 8.dp, ring: Color? = null) {
    Box(
        Modifier
            .size(size).clip(CircleShape).background(color)
            .then(if (ring != null) Modifier.border(1.dp, ring, CircleShape) else Modifier)
    )
}

@Composable
fun EmptyHint(title: String, sub: String, modifier: Modifier = Modifier) {
    val ps = Ps
    Column(modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 38.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, color = ps.text2, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(3.dp))
        Text(sub, color = ps.text3, fontSize = 13.sp, lineHeight = 20.sp, textAlign = TextAlign.Center)
    }
}

@Composable
fun RowScope.WeightChipSpacer() = Spacer(Modifier.weight(1f))

/** 概览分页条：上一页 / 页码 / 下一页（词库每页固定 PAGE_SIZE=20 条） */
@Composable
fun PagerBar(
    page: Int,
    totalPages: Int,
    totalCount: Int,
    modifier: Modifier = Modifier,
    unit: String = "项",
    onPage: (Int) -> Unit,
) {
    if (totalPages <= 1) return
    val ps = Ps
    val fmt = remember { java.text.NumberFormat.getIntegerInstance(java.util.Locale.US) }
    Row(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PsBtn("上一页", size = 1, enabled = page > 1, modifier = Modifier.weight(1f)) { if (page > 1) onPage(page - 1) }
        Column(Modifier.weight(1.15f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("第 $page / $totalPages 页", color = ps.text, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            Text("共 ${fmt.format(totalCount)} $unit · 每页 ${com.pickspark.app.PAGE_SIZE} 条", color = ps.text3, fontSize = 10.5.sp)
        }
        PsBtn("下一页", size = 1, enabled = page < totalPages, modifier = Modifier.weight(1f)) { if (page < totalPages) onPage(page + 1) }
    }
}
