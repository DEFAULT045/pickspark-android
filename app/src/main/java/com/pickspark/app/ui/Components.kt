package com.pickspark.app.ui

import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt

/**
 * 统一的按压反馈：按下立刻压下并给一次轻触觉，松手带回弹弹回 1。
 * 视觉按压至少维持 90ms（快速轻点也能看到完整反馈，而不是一闪而过）。
 */
@Composable
fun Modifier.pressClick(
    enabled: Boolean = true,
    scaleDown: Float = 0.96f,
    haptic: Boolean = true,
    onClick: () -> Unit,
): Modifier {
    val src = remember { MutableInteractionSource() }
    val view = LocalView.current
    var visual by remember { mutableStateOf(false) }
    LaunchedEffect(src) {
        var downAt = 0L
        src.interactions.collect { ev ->
            when (ev) {
                is PressInteraction.Press -> {
                    downAt = SystemClock.uptimeMillis()
                    visual = true
                    if (enabled && haptic) PsHaptics.tick(view)
                }
                is PressInteraction.Release, is PressInteraction.Cancel -> {
                    val held = SystemClock.uptimeMillis() - downAt
                    if (held < MIN_PRESS_MS) delay(MIN_PRESS_MS - held)
                    visual = false
                }
            }
        }
    }
    val s by animateFloatAsState(
        targetValue = if (visual && enabled) scaleDown else 1f,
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
    glassSource: BackdropSource? = null,
    onClick: () -> Unit,
) {
    val ps = Ps
    val shapeMod = when {
        !bg -> Modifier
        glassSource != null -> Modifier.glass(
            glassSource,
            GlassStyle(
                cornerRadius = size / 2, blur = 5.dp,
                tint = if (ps.dark) Color(0x4D1C1C1E) else Color(0x66FFFFFF),
                saturation = 1.3f, lens = true, refractionHeight = 8.dp, refractionAmount = 8.dp,
                highlight = if (ps.dark) Color.White.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.85f),
                highlightWidth = 0.7.dp, shadow = 5.dp,
                fallback = (if (ps.dark) Color(0xFF1C1C1E) else Color.White).copy(alpha = 0.97f),
            ),
        )
        else -> Modifier.clip(CircleShape).background(ps.cardBrush)
    }
    Box(
        modifier = modifier
            .size(size)
            .pressClick(scaleDown = 0.92f) { onClick() }
            .then(shapeMod),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(size * 0.55f))
    }
}

@Composable
fun PsSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    val ps = Ps
    val reduce = LocalReduceMotion.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val wDp = 50.dp
    val hDp = 31.dp
    val thumbDp = 27.dp
    val insetPx = with(density) { ((hDp - thumbDp) / 2).toPx() }
    val thumbPx = with(density) { thumbDp.toPx() }
    val travel = with(density) { wDp.toPx() } - thumbPx - insetPx * 2
    val stretchSpeed = with(density) { 600.dp.toPx() }
    val position = remember { Animatable(if (checked) 1f else 0f) }
    val swell = remember { Animatable(1f) }
    val stretch = remember { mutableFloatStateOf(1f) }
    var dragging by remember { mutableStateOf(false) }
    var wake by remember { mutableIntStateOf(0) }
    val curChecked by rememberUpdatedState(checked)
    val curChange by rememberUpdatedState(onChange)
    val track by animateColorAsState(
        targetValue = if (checked) Color(0xFF34C759) else ps.switchOff,
        animationSpec = tween(PsMotion.BASE_MS, easing = PsMotion.EaseInOut), label = "swTrack",
    )
    LaunchedEffect(checked, dragging) {
        if (dragging) return@LaunchedEffect
        wake++
        val target = if (checked) 1f else 0f
        if (reduce) position.snapTo(target) else position.animateTo(target, PsMotion.appleSpring(0.40f, 0.86f))
    }
    // 逐帧计算滑块速度并换算成挤压拉伸，体积守恒，静止后自动停下
    LaunchedEffect(wake) {
        if (wake == 0) return@LaunchedEffect
        var smooth = 0f
        var last = position.value
        var lastTime = 0L
        var quiet = 0
        while (quiet < 10) {
            withFrameNanos { now ->
                val dt = if (lastTime == 0L) 1f / 120f else ((now - lastTime) / 1e9f).coerceIn(1f / 240f, 1f / 20f)
                lastTime = now
                val v = (position.value - last) * travel / dt
                last = position.value
                smooth += (v - smooth) * (1f - exp(-dt * 16f))
                stretch.floatValue = if (reduce) 1f else 1f + minOf(0.32f, abs(smooth) / stretchSpeed) * 0.36f
                quiet = if (!dragging && abs(smooth) < 4f && !position.isRunning) quiet + 1 else 0
            }
        }
        stretch.floatValue = 1f
    }
    Box(
        Modifier
            .size(wDp, hDp)
            .semantics {
                role = Role.Switch
                stateDescription = if (checked) "开" else "关"
                onClick { curChange(!curChecked); true }
            }
            .clip(CircleShape)
            .background(track)
            .pointerInput(travel) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    dragging = true
                    wake++
                    scope.launch { swell.animateTo(1.06f, PsMotion.appleSpring(0.25f, 0.85f)) }
                    val grab = down.position.x - (insetPx + position.value * travel)
                    var moved = false
                    var cancelled = false
                    var lastOn = curChecked
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            if (moved) change.consume()
                            break
                        }
                        val dx = change.position.x - down.position.x
                        val dy = change.position.y - down.position.y
                        if (!moved) {
                            if (abs(dx) > viewConfiguration.touchSlop / 2 && abs(dx) >= abs(dy)) {
                                moved = true
                            } else if (abs(dy) > viewConfiguration.touchSlop / 2 && abs(dy) > abs(dx)) {
                                // 竖向滑动是在滚面板，不当作开关操作
                                cancelled = true
                                break
                            }
                        }
                        if (moved) {
                            change.consume()
                            val next = ((change.position.x - grab - insetPx) / travel).coerceIn(0f, 1f)
                            scope.launch { position.snapTo(next) }
                            val on = next > 0.5f
                            if (on != lastOn) {
                                lastOn = on
                                if (!reduce) PsHaptics.tick(view)
                                curChange(on)
                            }
                        }
                    }
                    scope.launch { swell.animateTo(1f, PsMotion.appleSpring(0.30f, 0.85f)) }
                    if (!moved && !cancelled) {
                        if (!reduce) PsHaptics.click(view)
                        curChange(!curChecked)
                    }
                    dragging = false
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .graphicsLayer {
                    translationX = insetPx + position.value * travel
                    val h = swell.value
                    val sc = stretch.floatValue
                    scaleX = sc * h
                    scaleY = h / sc
                }
                .size(thumbDp)
                .shadow(2.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}

@Composable
fun <T> PsSeg(options: List<Pair<T, String>>, value: T, modifier: Modifier = Modifier, onChange: (T) -> Unit) {
    val ps = Ps
    val reduce = LocalReduceMotion.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val idx = remember(options, value) { options.indexOfFirst { it.first == value }.coerceAtLeast(0) }
    val n = options.size.coerceAtLeast(1)
    val pos = remember { Animatable(idx.toFloat()) }
    var dragging by remember { mutableStateOf(false) }
    var stretch by remember { mutableFloatStateOf(0f) }
    val curIdx by rememberUpdatedState(idx)
    val curOptions by rememberUpdatedState(options)
    val curOnChange by rememberUpdatedState(onChange)
    LaunchedEffect(idx) {
        if (!dragging) pos.animateTo(idx.toFloat(), if (reduce) tween(120) else PsMotion.appleSpring(0.34f, 0.82f))
    }
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(ps.fill)
            .padding(2.dp),
    ) {
        val slotPx = constraints.maxWidth / n.toFloat()
        val density = LocalDensity.current
        val slotDp = with(density) { slotPx.toDp() }
        val maxIdx = (n - 1).toFloat()
        val dragMod = Modifier.pointerInput(slotPx, n) {
            val tracker = VelocityTracker()
            fun settle(velocityPx: Float) {
                dragging = false
                stretch = 0f
                val projected = (pos.value + projectFling(velocityPx, 0.99f) / slotPx).coerceIn(0f, maxIdx)
                val target = projected.roundToInt().coerceIn(0, n - 1)
                if (target != curIdx) {
                    if (!reduce) PsHaptics.confirm(view)
                    curOnChange(curOptions[target].first)
                } else {
                    scope.launch {
                        pos.animateTo(
                            curIdx.toFloat(),
                            if (reduce) tween(120) else PsMotion.appleSpring(0.38f, 0.85f),
                            initialVelocity = if (reduce) 0f else velocityPx / slotPx,
                        )
                    }
                }
            }
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                tracker.resetTracking()
                tracker.addPosition(down.uptimeMillis, down.position)
                val startX = down.position.x
                var active = false
                var startVal = 0f
                var lastSlot = -1
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    tracker.addPosition(change.uptimeMillis, change.position)
                    val dx = change.position.x - startX
                    val dy = change.position.y - down.position.y
                    if (!active) {
                        if (abs(dx) > viewConfiguration.touchSlop && abs(dx) > abs(dy)) {
                            active = true
                            dragging = true
                            startVal = pos.value
                            lastSlot = pos.value.roundToInt()
                            stretch = if (reduce) 0f else 0.05f
                        } else if (abs(dx) > viewConfiguration.touchSlop && abs(dy) > abs(dx)) {
                            break
                        }
                    }
                    if (active) {
                        change.consume()
                        val raw = startVal + dx / slotPx
                        val clamped = rubberbandClamp(raw, 0f, maxIdx, slotPx * 0.35f)
                        scope.launch { pos.snapTo(clamped) }
                        val near = raw.roundToInt().coerceIn(0, n - 1)
                        if (near != lastSlot) {
                            lastSlot = near
                            if (!reduce) PsHaptics.tick(view)
                        }
                    }
                }
                if (active) settle(tracker.calculateVelocity().x)
            }
        }
        // 滑块：只挪 transform，不触发布局；拖动时轻微横向拉伸
        Box(
            Modifier
                .graphicsLayer {
                    translationX = pos.value * slotPx
                    val st = stretch
                    scaleX = 1f + st
                    scaleY = 1f - st * 0.3f
                }
                .width(slotDp)
                .height(32.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(ps.segOnBg)
        )
        Row(Modifier.fillMaxWidth().then(dragMod), horizontalArrangement = Arrangement.spacedBy(0.dp)) {
            options.forEachIndexed { i, (v, label) ->
                val on = i == idx
                val fg by animateColorAsState(if (on) ps.text else ps.text2, tween(PsMotion.FAST_MS, easing = PsMotion.EaseOut), label = "segFg")
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            if (i != idx) { if (!reduce) PsHaptics.tick(view); onChange(v) }
                        },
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
