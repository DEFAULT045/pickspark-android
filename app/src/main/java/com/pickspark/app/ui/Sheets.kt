package com.pickspark.app.ui

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import com.pickspark.app.core.Appearance
import com.pickspark.app.core.BgTone
import com.pickspark.app.core.decodeSampledBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.pickspark.app.APP_REPO_URL
import com.pickspark.app.APP_VERSION
import com.pickspark.app.AppState
import com.pickspark.app.ColorChoice
import com.pickspark.app.MODEL_DEFS
import com.pickspark.app.MODEL_KEYS
import com.pickspark.app.Sheet
import com.pickspark.app.core.ApiCfg
import com.pickspark.app.core.SelChar
import com.pickspark.app.core.Settings
import com.pickspark.app.core.StyleItem
import java.math.BigDecimal
import java.math.RoundingMode

@Stable
class SheetDragState(
    val scope: CoroutineScope,
    val offset: Animatable<Float, AnimationVector1D>,
    val dismissThreshold: Float,
    val onDismiss: () -> Unit,
) {
    /**
     * 列表滚动保护（思路同 olbyine-music 的 SheetContentScrollConnection）：
     *  - 列表已经滚动过 / 惯性回弹到顶时的余量（SideEffect）绝不会把面板拉下来；
     *  - 只有手指按住时列表本来就在顶部、继续向下拉，多余的位移才转成面板下拉（onPostScroll 的 UserInput 余量）；
     *  - 面板已被拉下一截时，向上推先把手势还给面板，避免列表跳一下。
     */
    val connection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (source == NestedScrollSource.UserInput && available.y < 0f && offset.value > 0f) {
                val d = offset.value
                val use = maxOf(available.y, -d)
                scope.launch { offset.snapTo((d + use).coerceAtLeast(0f)) }
                return Offset(0f, use)
            }
            return Offset.Zero
        }

        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            if (source == NestedScrollSource.UserInput && available.y > 0f) {
                scope.launch { offset.snapTo(offset.value + available.y) }
                return Offset(0f, available.y)
            }
            return Offset.Zero
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            if (offset.value > 0f) settle(available.y)
            return Velocity.Zero
        }
    }

    fun settle(velocityY: Float) {
        scope.launch {
            if (offset.value > dismissThreshold || velocityY > 900f) {
                onDismiss()
            } else {
                offset.animateTo(0f, if (velocityY > 60f) PsMotion.sheet() else PsMotion.bouncy(), initialVelocity = velocityY)
            }
        }
    }
}

val LocalSheetDrag = compositionLocalOf<SheetDragState?> { null }

/** 设置页在全屏设置界面（顶部下拉功能面板 → 设置）里时复用同一套内容，由 SheetPanel 切换为全屏布局 */
internal val LocalFullPanel = compositionLocalOf { false }

private fun Modifier.sheetDrag(drag: SheetDragState): Modifier = this.pointerInput(drag) {
    val tracker = VelocityTracker()
    detectVerticalDragGestures(
        onDragStart = { tracker.resetTracking() },
        onVerticalDrag = { change, amount ->
            change.consume()
            tracker.addPosition(change.uptimeMillis, change.position)
            drag.scope.launch { drag.offset.snapTo((drag.offset.value + amount).coerceAtLeast(0f)) }
        },
        onDragEnd = { drag.settle(tracker.calculateVelocity().y) },
        onDragCancel = {
            drag.scope.launch { drag.offset.animateTo(0f, PsMotion.snappy()) }
        },
    )
}

@Composable
fun SheetHost(state: AppState) {
    val ps = Ps
    val reduce = LocalReduceMotion.current
    val scope = rememberCoroutineScope()
    var last by remember { mutableStateOf<Sheet?>(null) }
    val s = state.sheet
    if (s != null) last = s
    var mounted by remember { mutableStateOf(false) }
    val progress = remember { Animatable(0f) }
    val dragOff = remember { Animatable(0f) }

    LaunchedEffect(s != null) {
        if (s != null) {
            mounted = true
            dragOff.snapTo(0f)
            progress.animateTo(1f, if (reduce) tween(160, easing = PsMotion.EaseOut) else PsMotion.sheet())
        } else if (mounted) {
            // 退出与进入同路径：向下滑出 + 淡出
            progress.animateTo(0f, tween(if (reduce) 120 else 220, easing = PsMotion.EaseInOut))
            mounted = false
            dragOff.snapTo(0f)
        }
    }
    if (!mounted) return
    val cur = last ?: return
    val navPad = WindowNavInset()
    val threshold = with(LocalDensity.current) { 110.dp.toPx() }
    val dragState = remember(scope, threshold) {
        SheetDragState(scope, dragOff, threshold, onDismiss = { state.sheet = null })
    }
    Box(Modifier.fillMaxSize()) {
        // 遮罩：按主题浓淡渐显
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = progress.value * if (ps.dark) 0.66f else 0.34f }
                .background(Color.Black)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { state.sheet = null }
        )
        // 面板：弹簧滑入，拖拽时跟手
        Box(
            Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .graphicsLayer {
                    val p = progress.value
                    translationY = (1f - p) * (size.height + 120f) + dragOff.value
                    if (!reduce) {
                        // 材质落位：从 0.96 放大到 1，避免从无到有
                        val s = 1f - 0.035f * (1f - p)
                        scaleX = s; scaleY = s
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
                    }
                }
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
        ) {
            CompositionLocalProvider(LocalSheetDrag provides dragState) {
                Box(Modifier.padding(bottom = navPad)) {
                    when (cur) {
                        is Sheet.Color -> ColorSheet(state, cur)
                        is Sheet.Weight -> WeightSheet(state, cur)
                        is Sheet.TagDetail -> TagDetailSheet(state, cur)
                        is Sheet.Confirm -> ConfirmSheet(state, cur)
                        is Sheet.RoleEdit -> RoleEditSheet(state, cur)
                        is Sheet.Picker -> PickerSheet(state, cur)
                        is Sheet.Update -> UpdateSheet(state, cur)
                        Sheet.Settings -> SettingsSheet(state)
                        Sheet.About -> AboutSheet(state)
                        Sheet.PrefModels -> PrefModelsSheet(state)
                        Sheet.GenOptions -> GenOptionsSheet(state)
                        Sheet.StyleLib -> StyleLibSheet(state)
                        Sheet.Api -> ApiSheet(state)
                    }
                }
            }
        }
    }
}

@Composable
fun SheetPanel(
    state: AppState,
    title: String,
    kicker: String = "",
    tall: Boolean = false,
    noPad: Boolean = false,
    locked: Boolean = false,
    onBack: (() -> Unit)? = null,
    onClose: (() -> Unit)? = null,
    foot: (@Composable RowScope.() -> Unit)? = null,
    lazyContent: (LazyListScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    if (LocalFullPanel.current) {
        FullPanelLayout(
            title = title, kicker = kicker, onBack = onBack, onClose = onClose,
            foot = foot, lazyContent = lazyContent, content = content,
        )
        return
    }
    val ps = Ps
    val drag = LocalSheetDrag.current
    val cfg = LocalConfiguration.current
    val maxH = (cfg.screenHeightDp * (if (tall) 0.9f else 0.86f)).dp
    val shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(max = maxH)
            .then(if (drag != null && !locked) Modifier.nestedScroll(drag.connection) else Modifier)
            .clip(shape)
            .background(ps.sheetBg)
            .clip(shape),
    ) {
        // 把手 + 标题区：可下拉关闭（像 iOS sheet）
        Box(Modifier.fillMaxWidth().then(if (drag != null && !locked) Modifier.sheetDrag(drag) else Modifier)) {
            Column(Modifier.fillMaxWidth()) {
                Box(Modifier.padding(top = 8.dp).align(Alignment.CenterHorizontally).width(38.dp).height(5.dp).clip(RoundedCornerShape(3.dp)).background(ps.text3.copy(alpha = 0.4f)))
                Row(
                    Modifier.fillMaxWidth().padding(start = if (onBack != null) 14.dp else 20.dp, end = 16.dp, top = if (locked) 12.dp else 10.dp, bottom = 8.dp),
                    verticalAlignment = if (onBack != null) Alignment.CenterVertically else Alignment.Top,
                ) {
                    if (onBack != null) {
                        Box(
                            Modifier.size(34.dp).pressClick(scaleDown = 0.9f) { onBack() }.clip(CircleShape).background(ps.fill)
                                .semantics { contentDescription = "返回" },
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Rounded.ArrowBack, null, tint = ps.text2, modifier = Modifier.size(18.dp)) }
                        Spacer(Modifier.width(10.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        if (kicker.isNotEmpty()) Text(kicker, color = ps.text3, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp, modifier = Modifier.padding(bottom = 2.dp))
                        Text(title, color = ps.text, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.3).sp, lineHeight = 26.sp)
                    }
                    if (!locked && onClose != null) {
                        Box(
                            Modifier.size(32.dp).pressClick(scaleDown = 0.9f) { onClose() }.clip(CircleShape).background(ps.fill),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Rounded.Close, null, tint = ps.text2, modifier = Modifier.size(18.dp)) }
                    }
                }
            }
        }
        if (lazyContent != null) {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = if (noPad) 0.dp else 20.dp, end = if (noPad) 0.dp else 20.dp, top = 4.dp, bottom = 16.dp
                ),
            ) { lazyContent() }
        } else {
            Column(
                Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = if (noPad) 0.dp else 20.dp, end = if (noPad) 0.dp else 20.dp, top = 4.dp, bottom = 16.dp),
                content = content,
            )
        }
        if (foot != null) {
            Box(Modifier.fillMaxWidth().height(0.5.dp).background(ps.sep))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) { if (foot != null) foot() }
        }
    }
}

/** 全屏设置页容器：返回 / 关闭 / 标题 + 可滚动内容 + 底部操作栏，外观与弹层设置页共用 */
@Composable
private fun FullPanelLayout(
    title: String,
    kicker: String,
    onBack: (() -> Unit)?,
    onClose: (() -> Unit)?,
    foot: (@Composable RowScope.() -> Unit)?,
    lazyContent: (LazyListScope.() -> Unit)?,
    content: @Composable ColumnScope.() -> Unit,
) {
    val ps = Ps
    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                Box(
                    Modifier.size(38.dp).pressClick(scaleDown = 0.9f) { onBack() }
                        .clip(CircleShape).background(ps.cardBrush)
                        .border(0.6.dp, ps.sep, CircleShape)
                        .semantics { contentDescription = "返回" },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.ArrowBack, null, tint = ps.text, modifier = Modifier.size(19.dp)) }
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                if (kicker.isNotEmpty()) {
                    Text(kicker, color = ps.text3, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp, modifier = Modifier.padding(bottom = 2.dp))
                }
                Text(title, color = ps.text, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.3).sp, lineHeight = 28.sp)
            }
            if (onClose != null) {
                Box(
                    Modifier.size(34.dp).pressClick(scaleDown = 0.9f) { onClose() }
                        .clip(CircleShape).background(ps.fill)
                        .semantics { contentDescription = "关闭" },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Close, null, tint = ps.text2, modifier = Modifier.size(18.dp)) }
            }
        }
        if (lazyContent != null) {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 16.dp),
            ) { lazyContent() }
        } else {
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 16.dp),
                content = content,
            )
        }
        if (foot != null) {
            Box(Modifier.fillMaxWidth().height(0.5.dp).background(ps.sep))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) { foot() }
        }
    }
}

/* ==================== 通用小件 ==================== */

@Composable
fun SheetField(label: String, value: String, onChange: (String) -> Unit, placeholder: String = "", hint: String? = null, password: Boolean = false) {
    val ps = Ps
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Text(label, color = ps.text2, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 5.dp))
        PsInput(value = value, onChange = onChange, placeholder = placeholder, password = password)
        if (hint != null) Text(hint, color = ps.text3, fontSize = 11.5.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 5.dp))
    }
}

@Composable
fun SegRow(options: List<Pair<String, String>>, value: String, onChange: (String) -> Unit) {
    PsSeg(options.map { it.first to it.second }, value, onChange = onChange)
}

/* ==================== 首次模型选择 ==================== */

@Composable
private fun PrefModelsSheet(state: AppState) {
    var chosen by remember { mutableStateOf(MODEL_KEYS.toSet()) }
    SheetPanel(
        state, title = "选择常用模型", kicker = "WELCOME", locked = true,
        foot = {
            PsBtn("开始使用", kind = BtnKind.Primary, modifier = Modifier.weight(1f)) {
                if (chosen.isEmpty()) { state.toast("至少选择一个模型"); return@PsBtn }
                state.updateSettings(state.settings.copy(models = MODEL_KEYS.filter { chosen.contains(it) }))
                state.sheet = null
                state.toast("已保存模型偏好", 1300)
            }
        },
    ) {
        Text("第一次使用，先选一下你会用到的模型（可多选）。生成结果只显示所选模型的提示词，之后可在「设置」里随时修改。", color = Ps.text2, fontSize = 13.sp, lineHeight = 21.sp, modifier = Modifier.padding(bottom = 12.dp, top = 2.dp))
        MODEL_DEFS.forEach { m ->
            val on = chosen.contains(m.key)
            val ps = Ps
            Row(
                Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(15.dp))
                    .background(if (on) SolidColor(ps.accentSoft) else ps.cardBrush)
                    .border(1.5.dp, if (on) ps.accent else ps.sep, RoundedCornerShape(15.dp))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        chosen = if (on) chosen - m.key else chosen + m.key
                    }
                    .padding(horizontal = 13.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(24.dp).clip(RoundedCornerShape(8.dp)).background(if (on) ps.accent else Color.Transparent)
                        .border(1.5.dp, if (on) ps.accent else ps.sepStrong, RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center,
                ) { if (on) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(15.dp)) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(m.name, color = ps.text, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                    Text(m.desc, color = ps.text3, fontSize = 12.sp)
                }
            }
        }
    }
}

/* ==================== 选色 ==================== */

@Composable
private fun ColorSheet(state: AppState, s: Sheet.Color) {
    val ps = Ps
    val d = s.data
    SheetPanel(state, title = d.title, kicker = d.kicker, onClose = { state.sheet = null }) {
        Text(d.sub, color = ps.text2, fontSize = 12.5.sp, lineHeight = 20.sp, modifier = Modifier.padding(start = 2.dp, end = 2.dp, bottom = 12.dp))
        d.choices.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { c ->
                    val on = if (c.en.isEmpty()) (c.base && d.selectedEn.isEmpty() && (d.kind == "hair" || d.kind == "eye")) else c.en == d.selectedEn
                    ColorCell(c, on, Modifier.weight(1f)) { state.applyColorFromSheet(c) }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun ColorCell(c: ColorChoice, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val ps = Ps
    Column(modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onClick() }.padding(horizontal = 2.dp, vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(if (c.base && c.hex.isEmpty()) ps.fill else parseHex(c.hex, ps.fill))
                    .then(
                        if (on) Modifier.border(4.dp, ps.accent, CircleShape)
                        else if (c.base && c.hex.isEmpty()) Modifier.border(1.dp, ps.sepStrong, CircleShape)
                        else Modifier.border(1.dp, Color(0x14000000), CircleShape)
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (c.base && c.hex.isEmpty()) Text("∅", color = ps.text2, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                if (on) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            c.short, color = if (on) ps.text else ps.text2, fontSize = 11.sp, lineHeight = 14.sp, textAlign = TextAlign.Center,
            fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
    }
}

/* ==================== 权重 ==================== */

@Composable
private fun WeightSheet(state: AppState, s: Sheet.Weight) {
    val ps = Ps
    val item = state.weightItem(s.kind, s.i, s.j)
    if (item == null) { state.sheet = null; return }
    var w by remember(s.kind, s.i, s.j) { mutableStateOf(item.w) }
    fun apply(v: Double) {
        val nv = v.coerceIn(0.1, 2.0)
        val rounded = Math.round(nv * 10.0) / 10.0
        w = rounded
        state.setWeightFromSheet(rounded)
    }
    SheetPanel(
        state, title = item.zh.ifEmpty { item.en }, kicker = if (s.kind == "g") "GLOBAL TAG · 权重" else "CHARACTER TAG · 权重",
        onClose = { state.sheet = null },
        foot = {
            PsBtn("移除标签", kind = BtnKind.Danger, modifier = Modifier.weight(1f)) { state.removeWeightItem() }
            PsBtn("完成", kind = BtnKind.Primary, modifier = Modifier.weight(1f)) { state.sheet = null }
        },
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(fmtWLocal(w), color = ps.accent, fontSize = 48.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp)
            Text("WEIGHT · 0.1 – 2.0", color = ps.text3, fontSize = 10.5.sp, letterSpacing = 1.4.sp)
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PsBtn("− 0.1", modifier = Modifier.weight(1f)) { apply(w - 0.1) }
            Text(item.en, color = ps.text3, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.weight(1.2f))
            PsBtn("＋ 0.1", modifier = Modifier.weight(1f)) { apply(w + 0.1) }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
            listOf(0.6, 0.8, 1.0, 1.2, 1.4, 1.6).forEach { v ->
                PsChip(fmtWLocal(v), on = kotlin.math.abs(w - v) < 0.01, mini = true) { apply(v) }
            }
        }
        Text(
            if (kotlin.math.abs(w - 1.0) < 0.01) "默认权重（不加括号）" else "生成时会写成 (${item.en}:${fmtWLocal(w)})",
            color = ps.text3, fontSize = 11.5.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        )
    }
}

private fun fmtWLocal(w: Double): String = BigDecimal(w).setScale(1, RoundingMode.HALF_UP).toPlainString()

/* ==================== 标签详情 ==================== */

@Composable
private fun TagDetailSheet(state: AppState, s: Sheet.TagDetail) {
    val ps = Ps
    val e = state.libByEn[s.en]
    SheetPanel(state, title = e?.zh ?: s.en, kicker = "TAG DETAIL", onClose = { state.sheet = null },
        foot = { PsBtn("完成", kind = BtnKind.Primary, modifier = Modifier.weight(1f)) { state.sheet = null } }) {
        if (e == null) { Text("未找到该标签", color = ps.text3); return@SheetPanel }
        Text(e.en, color = ps.accent, fontSize = 13.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(bottom = 8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 10.dp)) {
            CatBadge(e.cat)
            if (e.sub.isNotEmpty()) { Spacer(Modifier.width(8.dp)); Text(e.sub, color = ps.text3, fontSize = 12.sp) }
            if (e.nsfw) { Spacer(Modifier.width(8.dp)); Text("NSFW", color = Color(0xFFFF453A), fontSize = 11.sp, fontWeight = FontWeight.Bold) }
        }
        val st = state.tagRowState(e)
        Text(if (st.selected) "已加入已选" else "尚未选择", color = ps.text2, fontSize = 13.sp, modifier = Modifier.padding(bottom = 12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PsBtn("复制英文", icon = Icons.Rounded.ContentCopy) { state.copy(e.en, "已复制英文标签") }
            if (e.cat == "角色") PsBtn("加入角色框") { state.toggleTag(e.en); state.sheet = null }
            else PsBtn(if (st.selected) "取消选择" else "加入已选") { state.routeTagClick(e.en); state.sheet = null }
        }
    }
}

@Composable
private fun ConfirmSheet(state: AppState, s: Sheet.Confirm) {
    val ps = Ps
    SheetPanel(
        state, title = s.title, kicker = "CONFIRM", onClose = { state.sheet = null },
        foot = {
            PsBtn("取消", modifier = Modifier.weight(1f)) { state.sheet = null }
            PsBtn("确定", kind = BtnKind.Primary, modifier = Modifier.weight(1f)) { state.sheet = null; s.onYes() }
        },
    ) {
        Text(s.text, color = ps.text2, fontSize = 14.sp, lineHeight = 23.sp, modifier = Modifier.padding(top = 4.dp, bottom = 6.dp))
    }
}

/* ==================== 角色编辑 ==================== */

@Composable
private fun RoleEditSheet(state: AppState, s: Sheet.RoleEdit) {
    val ps = Ps
    val isNew = s.mode == "new"
    val c = state.chars.getOrNull(s.charIdx)
    var name by remember(s.charIdx, s.mode) { mutableStateOf(if (isNew) s.initName else (c?.name ?: s.initName)) }
    var work by remember(s.charIdx, s.mode) { mutableStateOf(if (isNew) s.initWork else (c?.name?.let { "" } ?: "")) }
    var hair by remember(s.charIdx, s.mode) { mutableStateOf(c?.app?.hair ?: "") }
    var eyes by remember(s.charIdx, s.mode) { mutableStateOf(c?.app?.eyes ?: "") }
    var outfit by remember(s.charIdx, s.mode) { mutableStateOf(c?.app?.outfit ?: "") }
    var body by remember(s.charIdx, s.mode) { mutableStateOf(c?.app?.body ?: "") }
    var chest by remember(s.charIdx, s.mode) { mutableStateOf(c?.app?.chest ?: "") }
    SheetPanel(
        state, title = if (isNew) "新建自定义角色" else "编辑角色：${c?.name ?: s.initName}", kicker = "CHARACTER PROFILE",
        onClose = { state.sheet = null },
        foot = {
            if (!isNew) PsBtn("取消", modifier = Modifier.weight(1f)) { state.sheet = null }
            PsBtn("保存", kind = BtnKind.Primary, modifier = Modifier.weight(1f)) {
                val app = com.pickspark.app.core.AppInfo(hair = hair.trim(), eyes = eyes.trim(), outfit = outfit.trim(), body = body.trim(), chest = chest.trim())
                state.saveRoleEdit(s.mode, s.charIdx, name, work, app)
            }
        },
    ) {
        if (isNew) {
            SheetField("中文名（必填）", name, { name = it }, "例如：初音未来")
            SheetField("作品", work, { work = it }, "例如：龙与虎 / 明日方舟；留空归「自定义」")
        }
        SheetField("发色 / 发型", hair, { hair = it }, "例如：蓝色长双马尾")
        SheetField("眼睛", eyes, { eyes = it }, "例如：青色眼睛")
        SheetField("服装", outfit, { outfit = it }, "例如：白色连衣裙")
        SheetField("体型", body, { body = it }, "例如：娇小 / 纤细 / 高挑")
        SheetField("胸围", chest, { chest = it }, "例如：贫乳 / 标准 / 巨乳")
        Text("外观会写进该角色的提示词与 MOSS 描述。", color = ps.text3, fontSize = 11.5.sp)
    }
}

/* ==================== 选择器 ==================== */

@Composable
private fun PickerSheet(state: AppState, s: Sheet.Picker) {
    val ps = Ps
    val isRole = s.roleMode
    val target = state.chars.getOrNull(s.charIdx)
    var q by remember { mutableStateOf("") }
    val rows = remember(q, state.dataVersion, state.settings.showNsfw, state.chars, state.global) {
        val nq = q.trim().lowercase().replace(Regex("[\\s_\\-()（）]"), "")
        val out = ArrayList<com.pickspark.app.core.TagEntry>()
        val seen = HashSet<String>()
        for (e in state.lib) {
            val key = e.en.ifEmpty { e.zh }
            if (!seen.add(key)) continue
            if (isRole) { if (e.cat != "角色") continue } else {
                if (e.cat == "角色") continue
                if (state.cg?.hidden?.contains(key) == true) continue
                if (!state.settings.showNsfw && e.nsfw) continue
            }
            if (nq.isNotEmpty()) {
                val hay = e.zh.lowercase().replace(Regex("[\\s_\\-()（）]"), "") + "|" + e.en.lowercase() + "|" + e.sub.lowercase() + "|" + (state.alias[key] ?: "")
                if (!hay.contains(nq)) continue
            }
            out.add(e)
            if (out.size >= 80) break
        }
        out
    }
    val added = if (isRole) state.chars.map { it.name }.toSet() else (target?.tags?.map { it.en.ifEmpty { it.zh } }?.toSet() ?: emptySet())
    SheetPanel(
        state, title = if (isRole) "添加角色框" else "给「${target?.name ?: ""}」加标签",
        kicker = if (isRole) "ROLE PICKER" else "TAG PICKER · 仅影响这个角色", tall = true, noPad = true,
        onClose = { state.sheet = null },
        foot = { PsBtn("完成", kind = BtnKind.Primary, modifier = Modifier.weight(1f)) { state.sheet = null } },
    ) {
        Box(Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
            SearchBox(value = q, onChange = { q = it }, placeholder = if (isRole) "搜角色名 / 作品名 / 英文 tag" else "搜标签，如 蓝发 / long hair")
        }
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 460.dp).padding(horizontal = 20.dp, vertical = 6.dp)) {
            items(rows.size, key = { idx -> rows[idx].en.ifEmpty { rows[idx].zh } }) { idx ->
                val e = rows[idx]
                val en = e.en.ifEmpty { e.zh }
                val isAdded = if (isRole) added.contains(e.zh) else added.contains(en)
                Row(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isAdded) ps.accentSoft else Color.Transparent)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            if (isRole) {
                                if (state.chars.any { it.name == e.zh }) { state.toast("已在角色框里"); return@clickable }
                                state.chars = state.chars + SelChar(name = e.zh, en = e.en, app = e.app?.blank(), desc = "", tags = emptyList())
                                state.saveSel()
                            } else {
                                val i = s.charIdx
                                val ch = state.chars.getOrNull(i) ?: return@clickable
                                if (ch.tags.any { it.en.ifEmpty { it.zh } == en }) {
                                    state.toast("已在该角色框里")
                                } else state.addCharTag(i, e)
                            }
                        }
                        .padding(horizontal = 6.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(e.zh, color = ps.text, fontSize = 14.5.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                            Spacer(Modifier.width(5.dp))
                            CatBadge(e.cat)
                        }
                        val sub = listOf(e.en, if (isRole) e.sub else "").filter { it.isNotEmpty() }.joinToString(" · ")
                        Text(sub, color = ps.text3, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                    }
                    Box(
                        Modifier.size(26.dp).clip(CircleShape).background(if (isAdded) ps.accent else ps.fill),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isAdded) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(14.dp))
                        else Text("＋", color = ps.text2, fontSize = 14.sp)
                    }
                }
                Box(Modifier.fillMaxWidth().height(0.5.dp).background(ps.sep))
            }
            if (rows.isEmpty()) item { EmptyHint("没有匹配项", "换个关键词试试") }
        }
    }
}

/* ==================== 更新 ==================== */

@Composable
private fun UpdateSheet(state: AppState, s: Sheet.Update) {
    val ps = Ps
    val u = s.info
    SheetPanel(
        state, title = "发现新版本 v${u.version}", kicker = "UPDATE · GITHUB RELEASES", onClose = { state.sheet = null },
        foot = {
            PsBtn("稍后", modifier = Modifier.weight(1f)) { state.sheet = null }
            PsBtn("前往下载", kind = BtnKind.Primary, modifier = Modifier.weight(1f)) { state.openUrl(u.apkUrl.ifEmpty { u.url }) }
        },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 10.dp)) {
            Text("当前 v$APP_VERSION", color = ps.text3, fontSize = 13.sp)
            Text("  →  ", color = ps.text3, fontSize = 13.sp)
            Text("v${u.version}", color = ps.accent, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
        }
        if (u.notes.isNotEmpty()) {
            SectionLabel("更新说明", Modifier.padding(top = 0.dp, start = 0.dp))
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(ps.fill).padding(horizontal = 12.dp, vertical = 11.dp)) {
                Text(u.notes, color = ps.text2, fontSize = 12.5.sp, lineHeight = 21.sp)
            }
        }
        Text("安装包来自 GitHub Releases，下载后覆盖安装即可，本机词库与设置会保留；也可在「功能面板 → 设置 → 应用与更新 → 关于 PickSpark」里随时手动检查更新。", color = ps.text3, fontSize = 11.5.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
    }
}

/* ==================== 生成设置 ==================== */

@Composable
private fun GenOptionsSheet(state: AppState) {
    val ps = Ps
    val st = state.settings
    val densNote = "精简：每个角色最多 8 个标签，全局最多 6 个。".let { if (st.density == "compact") it else if (st.density == "complex") "复杂：与「标准」输出一致（保留兼容档位）。" else "标准：不截断，按已选顺序全部拼入。" }
    val negNote = when (st.neg) {
        "simple" -> "精简：只保留核心质量、畸形与水印词。"
        "off" -> "关：不输出负向区块。"
        else -> "完整：完整质量与畸形负向；单角色会自动追加防克隆词。"
    }
    val polishNote = if (st.polish == "api") {
        if (state.hasApi()) "调用 DeepSeek 把 MOSS 改写成通顺中文段落；失败会自动保留模板结果。" else "尚未配置 API Key：选 API 时生成会自动退回模板拼接。"
    } else "本地规则拼接，瞬间完成，与已选标签一一对应。"
    SheetPanel(
        state, title = "生成设置", kicker = "GENERATE OPTIONS", onClose = { state.sheet = null },
        foot = { PsBtn("完成", kind = BtnKind.Primary, modifier = Modifier.weight(1f)) { state.sheet = null } },
    ) {
        SectionLabel("密度", Modifier.padding(top = 0.dp, start = 0.dp))
        SegRow(listOf("compact" to "精简", "normal" to "标准", "complex" to "复杂"), st.density) { state.updateSettings(st.copy(density = it)) }
        Text(densNote, color = ps.text3, fontSize = 11.5.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 7.dp))
        SectionLabel("负向档位", Modifier.padding(start = 0.dp, end = 0.dp, top = 14.dp, bottom = 4.dp))
        SegRow(listOf("full" to "完整", "simple" to "精简", "off" to "关"), st.neg) { state.updateSettings(st.copy(neg = it)) }
        Text(negNote, color = ps.text3, fontSize = 11.5.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 7.dp))
        SectionLabel("MOSS 润色", Modifier.padding(start = 0.dp, end = 0.dp, top = 14.dp, bottom = 4.dp))
        SegRow(listOf("tmpl" to "模板拼接", "api" to "API 润色"), st.polish) { state.updateSettings(st.copy(polish = it)) }
        Text(polishNote, color = ps.text3, fontSize = 11.5.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 7.dp))
        SectionLabel("内容", Modifier.padding(start = 0.dp, end = 0.dp, top = 14.dp, bottom = 2.dp))
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("NSFW 模式", color = ps.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text("关闭时过滤 NSFW 标签并追加裸露负向词；开启后不做这些过滤，MOSS 负向不追加。", color = ps.text3, fontSize = 11.5.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 2.dp))
            }
            Spacer(Modifier.width(12.dp))
            PsSwitch(st.nsfwMode) { state.updateSettings(st.copy(nsfwMode = it)) }
        }
    }
}

/* ==================== 画风库 ==================== */

@Composable
private fun StyleLibSheet(state: AppState) {
    SheetPanel(
        state, title = "画风库 · ${state.styles.size}", kicker = "STYLE LIBRARY · 点选加入全局标签",
        tall = true, noPad = true, onClose = { state.sheet = null },
        lazyContent = {
            // 两列懒加载：只解码屏幕内的画风图，避免一次把 50 张图全装进内存
            items(state.styles.chunked(2), key = { it.firstOrNull()?.tag ?: "" }) { pair ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    pair.forEach { style -> StyleCard(state, style, Modifier.weight(1f)) }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        },
    )
}

@Composable
private fun StyleCard(state: AppState, it: StyleItem, modifier: Modifier = Modifier) {
    val ps = Ps
    val on = state.global.any { x -> x.en == it.tag }
    var m = modifier.psCard(16.dp)
    if (on) m = m.border(2.dp, ps.accent, RoundedCornerShape(16.dp))
    val ctx = androidx.compose.ui.platform.LocalContext.current
    Column(
        m.clip(RoundedCornerShape(16.dp))
            .pressClick(scaleDown = 0.97f) { state.toggleStyle(it.tag, it.name) }
    ) {
        Box {
            AsyncImage(
                model = coil.request.ImageRequest.Builder(ctx).data("file:///android_asset/styles/${it.img}").size(360).crossfade(false).build(),
                contentDescription = it.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(170.dp),
            )
            if (on) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(8.dp).size(25.dp).clip(CircleShape).background(ps.accent),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(15.dp)) }
            }
        }
        Column(Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 10.dp)) {
            Text(it.name, color = ps.text, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(it.tag, color = ps.text3, fontSize = 10.5.sp, lineHeight = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (it.desc.isNotEmpty()) Text(it.desc, color = ps.text3, fontSize = 11.sp, lineHeight = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

/* ==================== API 设置 ==================== */

@Composable
private fun ApiSheet(state: AppState) {
    val ps = Ps
    val cfg0 = state.apiCfg
    var url by remember { mutableStateOf(cfg0.url) }
    var model by remember { mutableStateOf(cfg0.model) }
    var key by remember { mutableStateOf(cfg0.key) }
    var showKey by remember { mutableStateOf(false) }
    val masked = if (cfg0.key.isNotEmpty()) "已保存 Key（末四位 ${cfg0.key.takeLast(4)}）" else "尚未配置 Key"
    val statusText = when (state.apiState) { "ok" -> "连接正常"; "fail" -> "上次请求失败"; else -> masked }
    SheetPanel(state, title = "API 接入", kicker = "API · DEEPSEEK / OPENAI 兼容", onClose = { state.sheet = null }) {
        SectionLabel("API 接入", Modifier.padding(top = 0.dp, start = 0.dp))
        SheetField("接口地址", url, { url = it }, "https://api.deepseek.com", "默认 DeepSeek；也支持任意 OpenAI 兼容接口（会自动补 /v1/chat/completions）。")
        SheetField("模型", model, { model = it }, "deepseek-chat")
        Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
            Text("API Key", color = ps.text2, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 5.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { PsInput(key, { key = it }, placeholder = "sk-...", password = !showKey) }
                Spacer(Modifier.width(6.dp))
                PsIconBtn(if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, bg = false, tint = ps.text3) { showKey = !showKey }
            }
            Text("Key 只保存在本机，不会上传到除接口地址以外的任何地方。", color = ps.text3, fontSize = 11.5.sp, modifier = Modifier.padding(top = 5.dp))
        }
        val (sbg, sfg) = when (state.apiState) {
            "ok" -> Color(0x2434C759) to Color(0xFF248A3D)
            "fail" -> Color(0x1FFF453A) to Color(0xFFFF3B30)
            else -> ps.fill to ps.text2
        }
        Text("状态：$statusText", color = sfg, fontSize = 12.5.sp, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(sbg).padding(horizontal = 12.dp, vertical = 9.dp))
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PsBtn("测试连接", icon = Icons.Rounded.Refresh) {
                state.saveApi(ApiCfg(url.trim().ifEmpty { "https://api.deepseek.com" }, model.trim().ifEmpty { "deepseek-chat" }, key.trim()))
                state.testApi()
            }
            PsBtn("保存配置", kind = BtnKind.Primary) {
                state.saveApi(ApiCfg(url.trim().ifEmpty { "https://api.deepseek.com" }, model.trim().ifEmpty { "deepseek-chat" }, key.trim()))
                state.toast("API 配置已保存")
            }
        }
        SectionLabel("使用说明", Modifier.padding(start = 0.dp))
        Text(
            "· 在「已选 → 生成设置」里把 MOSS 润色切到「API 润色」，生成时会调用这里配置的接口改写中文段落。\n· 在「草稿」页点「AI 扩写」也会走这个接口；未配置 Key 时会提示先填写。\n· 未配置或调用失败时，所有规则拼接功能仍然完整可用，生成会自动退回模板。",
            color = ps.text3, fontSize = 11.5.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 4.dp),
        )
        SectionLabel("关于", Modifier.padding(start = 0.dp))
        Text(
            "PickSpark v$APP_VERSION · 基于 Overstar66/prompt-workbench（MIT）重构 · 更多来源见「关于 PickSpark」\n离线词库 18,296 条 · 角色 3,030 · 作品 356 部 · 画风 50 张 · 纯本机运行，无账号无云端同步。\n本地规则生成与原版逐字对拍一致；不含图反推与本地模型。",
            color = ps.text3, fontSize = 11.5.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
        )
    }
}

/* ==================== 关于 ==================== */

@Composable
private fun AboutSheet(state: AppState) {
    val ps = Ps
    var justChecked by remember { mutableStateOf(false) }
    LaunchedEffect(state.updateChecking) { if (!state.updateChecking) justChecked = true }
    SheetPanel(
        state, title = "关于 PickSpark", kicker = "ABOUT", onClose = { state.sheet = null },
        foot = { PsBtn("完成", kind = BtnKind.Primary, modifier = Modifier.weight(1f)) { state.sheet = null } },
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(com.pickspark.app.R.drawable.ic_splash_mark),
                contentDescription = null, modifier = Modifier.size(68.dp).clip(RoundedCornerShape(18.dp)),
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text("PickSpark", color = ps.text, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.width(8.dp))
                Text("v$APP_VERSION", color = ps.text3, fontSize = 12.sp)
            }
            Text(
                "AI 绘画提示词工作台：离线词库、颜色归组与多模型提示词生成，附带 LoRA Manager 与全屏触发词页、个人「我的」标签组合、复制提示词并打开 Nightmare、Safebooru 标签预览图和可选的 OpenAI 兼容 API 润色。纯本机运行，无账号、无云端同步。",
                color = ps.text2, fontSize = 13.sp, lineHeight = 22.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp),
            )
        }
        SectionLabel("应用仓库", Modifier.padding(start = 0.dp))
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(ps.fill).padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(APP_REPO_URL, color = ps.accent, fontSize = 12.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
            PsBtn("复制", size = 1, icon = Icons.Rounded.ContentCopy) { state.copy(APP_REPO_URL, "已复制仓库地址") }
        }
        AboutLink("版本发布与更新日志", "GitHub Releases · 安装包与历史版本") { state.openUrl("$APP_REPO_URL/releases") }
        SectionLabel("来源与致谢", Modifier.padding(start = 0.dp))
        AboutLink("prompt-workbench", "Overstar66/prompt-workbench · 词库、画风图与规则层（MIT）") { state.openUrl("https://github.com/Overstar66/prompt-workbench") }
        AboutLink("olbyine-music", "DEFAULT045/olbyine-music · 液态玻璃 Backdrop、渐进模糊分界与物理动效参考（AGPL-3.0）") { state.openUrl("https://github.com/DEFAULT045/olbyine-music") }
        AboutLink("AndroidLiquidGlass", "Kyant0/AndroidLiquidGlass · 透镜折射 / 色散 / 高光 AGSL 着色器（Apache-2.0）") { state.openUrl("https://github.com/Kyant0/AndroidLiquidGlass") }
        AboutLink("emilkowalski/skills", "emilkowalski/skills · 动效曲线与交互规范参考（MIT）") { state.openUrl("https://github.com/emilkowalski/skills") }
        AboutLink("Fluid-Background-Lab-YJ", "l-yanjunnn/Fluid-Background-Lab-YJ · Apple Music 流光背景（模式 A）参考（MIT）") { state.openUrl("https://github.com/l-yanjunnn/Fluid-Background-Lab-YJ") }
        SectionLabel("框架与开源库", Modifier.padding(start = 0.dp))
        AboutLink("AndroidX · Jetpack Compose", "androidx/androidx · 界面、状态与生命周期（Apache-2.0）") { state.openUrl("https://github.com/androidx/androidx") }
        AboutLink("Kotlin", "JetBrains/kotlin · 语言与编译器（Apache-2.0）") { state.openUrl("https://github.com/JetBrains/kotlin") }
        AboutLink("kotlinx.coroutines", "Kotlin/kotlinx.coroutines · 协程（Apache-2.0）") { state.openUrl("https://github.com/Kotlin/kotlinx.coroutines") }
        AboutLink("kotlinx.serialization", "Kotlin/kotlinx.serialization · JSON 序列化（Apache-2.0）") { state.openUrl("https://github.com/Kotlin/kotlinx.serialization") }
        AboutLink("Coil", "coil-kt/coil · 图片加载与缓存（Apache-2.0）") { state.openUrl("https://github.com/coil-kt/coil") }
        AboutLink("Robolectric", "robolectric/robolectric · 本地单元测试运行环境（MIT）") { state.openUrl("https://github.com/robolectric/robolectric") }
        AboutLink("JUnit 4", "junit-team/junit4 · 单元测试框架（EPL-1.0）") { state.openUrl("https://github.com/junit-team/junit4") }
        SectionLabel("版本信息", Modifier.padding(start = 0.dp))
        Column(Modifier.fillMaxWidth().psCard(16.dp).padding(horizontal = 14.dp, vertical = 2.dp)) {
            AboutRow("当前版本", "v$APP_VERSION")
            AboutRow("开源许可", "MIT（第三方组件遵循各自许可）")
            AboutRow("内容", "词库 18,296 · 角色 3,030 · 作品 356 · 画风 50")
            AboutRow("联网功能", "Civitai LoRA 封面搜索 · Safebooru 预览图 · 可选 AI 接口")
        }
        SectionLabel("检查更新", Modifier.padding(start = 0.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
            PsBtn(if (state.updateChecking) "检查中…" else "检查更新", icon = Icons.Rounded.Refresh) { state.checkForUpdate(silent = false) }
            Spacer(Modifier.width(10.dp))
            val msg = when {
                state.updateChecking -> "正在查询 GitHub Releases…"
                state.update != null -> "发现新版本 v${state.update!!.version}，可在上方链接下载"
                justChecked && state.online -> "已是最新版本 v$APP_VERSION"
                else -> "当前 v$APP_VERSION"
            }
            Text(msg, color = ps.text3, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.weight(1f))
        }
        Text("PickSpark 最初移植自 Overstar66/prompt-workbench（MIT），现由 DEFAULT045 维护：本地规则生成与原版逐字对拍一致，用 Kotlin + Compose 重写了界面与交互，并参考 olbyine-music 的液态玻璃、AndroidLiquidGlass 的 AGSL 着色器、emilkowalski/skills 的动效规范与 Fluid-Background-Lab-YJ 的 Apple Music 流光背景；不含图反推与本地模型。应用图标与启动图为原创生成，词库与画风图版权归原项目及各权利人所有。", color = ps.text3, fontSize = 11.5.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 2.dp, bottom = 4.dp))
        if (state.lastCrash.isNotEmpty()) {
            SectionLabel("上次异常日志", Modifier.padding(start = 0.dp))
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(ps.fill).padding(12.dp)) {
                Text(state.lastCrash.take(400) + if (state.lastCrash.length > 400) "…" else "", color = ps.text2, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace, lineHeight = 16.sp)
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PsBtn("复制日志", size = 2, icon = Icons.Rounded.ContentCopy) { state.copy(state.lastCrash, "已复制异常日志") }
                    PsBtn("清除", size = 2) { state.clearCrash() }
                }
            }
        }
    }
}

@Composable
private fun AboutLink(title: String, sub: String, onClick: () -> Unit) {
    val ps = Ps
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp).psCard(16.dp)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onClick() }
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = ps.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(sub, color = ps.text3, fontSize = 11.5.sp, modifier = Modifier.padding(top = 2.dp))
        }
        Text("→", color = ps.text3, fontSize = 16.sp)
    }
}

@Composable
private fun AboutRow(k: String, v: String) {
    val ps = Ps
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.Top) {
        Text(k, color = ps.text, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(86.dp))
        Text(v, color = ps.text3, fontSize = 12.5.sp, lineHeight = 19.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
    }
}

/* ==================== 设置 ==================== */

private data class SettingsCat(
    val key: String, val title: String, val desc: String, val icon: ImageVector, val tint: Color, val summary: String,
)

@Composable
private fun SettingsSheet(state: AppState) {
    val page = state.settingsPage
    val reduce = LocalReduceMotion.current
    BackHandler(enabled = page != "root") { state.settingsPage = "root" }
    // 手机式推入/返回转场：进入子页时子页从右侧轻滑入 + 淡入 + 微放大，旧页向左让位淡出；返回时反向
    AnimatedContent(
        targetState = page,
        transitionSpec = {
            val back = targetState == "root"
            if (reduce) {
                fadeIn(tween(120, easing = PsMotion.EaseOut)) togetherWith fadeOut(tween(90))
            } else {
                val enter = slideInHorizontally(tween(300, easing = PsMotion.EaseOut)) { w ->
                    if (back) -(w * 0.07f).roundToInt() else (w * 0.16f).roundToInt()
                } + fadeIn(
                    tween(200, delayMillis = if (back) 20 else 45, easing = PsMotion.EaseOut)
                ) + scaleIn(tween(300, easing = PsMotion.EaseOut), initialScale = 0.985f)
                val exit = slideOutHorizontally(tween(240, easing = PsMotion.EaseInOut)) { w ->
                    if (back) (w * 0.12f).roundToInt() else -(w * 0.05f).roundToInt()
                } + fadeOut(tween(130, delayMillis = 15))
                (enter togetherWith exit).using(
                    SizeTransform(clip = false) { _, _ -> tween(300, easing = PsMotion.EaseOut) }
                )
            }
        },
        contentAlignment = Alignment.BottomCenter,
        label = "settingsPage",
    ) { p ->
        when (p) {
            "appearance" -> AppearanceSettingsPage(state)
            "prompt" -> PromptSettingsPage(state)
            "content" -> ContentSettingsPage(state)
            "app" -> AppSettingsPage(state)
            else -> SettingsRootPage(state)
        }
    }
}

/* 设置首页：手机式分类列表，点开进入子界面 */
@Composable
internal fun SettingsRootPage(state: AppState) {
    val ps = Ps
    val st = state.settings
    val modeTxt = when (st.colorMode) { "light" -> "浅色"; "dark" -> "深色"; else -> "跟随系统" }
    val cats = listOf(
        SettingsCat(
            "appearance", "外观与动效", "显示模式、液态玻璃、应用背景、启动动画",
            Icons.Rounded.Palette, Color(0xFF007AFF),
            "$modeTxt · 液态玻璃${if (st.glass) "开" else "关"} · 启动动画${if (st.bootAnim) "开" else "关"}",
        ),
        SettingsCat(
            "prompt", "提示词与模型", "模型输出、负向提示词、复制范围",
            Icons.Rounded.Tune, Color(0xFFFF9500),
            "已选 ${state.selectedModels().size} 套模型 · ${if (st.resultNeg) "显示负向提示词" else "仅正向提示词"}",
        ),
        SettingsCat(
            "content", "标签与内容", "NSFW 标签显示、标签预览图缓存",
            Icons.Rounded.Label, Color(0xFF34C759),
            "NSFW ${if (st.showNsfw) "已开启" else "已隐藏"} · 预览图缓存${if (st.previewCache) "开" else "关"}",
        ),
        SettingsCat(
            "app", "应用与更新", "启动检查更新、关于 PickSpark、Civitai 密钥、API 接入",
            Icons.Rounded.Settings, Color(0xFF8E8E93),
            "v$APP_VERSION · 启动检查更新${if (st.checkUpdate) "开" else "关"}",
        ),
    )
    SheetPanel(
        state, title = "设置", kicker = "SETTINGS", tall = true,
        onClose = { state.closeSettingsSurface() },
        foot = { PsBtn("完成", kind = BtnKind.Primary, modifier = Modifier.weight(1f)) { state.closeSettingsSurface() } },
    ) {
        Text("按分类进入子界面，逐项调整。", color = ps.text3, fontSize = 12.sp, modifier = Modifier.padding(bottom = 10.dp))
        Column(Modifier.fillMaxWidth().psCard(16.dp).clip(RoundedCornerShape(16.dp))) {
            cats.forEachIndexed { i, c ->
                Row(
                    Modifier.fillMaxWidth()
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { state.settingsPage = c.key }
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(c.tint.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) { Icon(c.icon, null, tint = c.tint, modifier = Modifier.size(19.dp)) }
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text(c.title, color = ps.text, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                        Text(c.desc, color = ps.text3, fontSize = 11.5.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 1.dp))
                        Text(
                            c.summary, color = c.tint, fontSize = 11.sp, fontWeight = FontWeight.Medium,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.Rounded.ChevronRight, null, tint = ps.text3, modifier = Modifier.size(18.dp))
                }
                if (i != cats.lastIndex) Box(Modifier.fillMaxWidth().padding(start = 57.dp).height(0.5.dp).background(ps.sep))
            }
        }
        Text(
            "PickSpark v$APP_VERSION · 基于 Overstar66/prompt-workbench（MIT）重构 · 更多来源见「关于 PickSpark」\n离线词库 18,296 条 · 角色 3,030 · LoRA 触发词与「我的」标签 · 标签预览图（Safebooru，按需联网）。\n纯本机运行，无账号无云端同步。",
            color = ps.text3, fontSize = 11.5.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 12.dp),
        )
    }
}

@Composable
internal fun AppearanceSettingsPage(state: AppState) {
    val ps = Ps
    val st = state.settings
    SheetPanel(
        state, title = "外观与动效", kicker = "APPEARANCE & MOTION", tall = true,
        onBack = { state.settingsPage = "root" },
        onClose = { state.closeSettingsSurface() },
        foot = { PsBtn("完成", kind = BtnKind.Primary, modifier = Modifier.weight(1f)) { state.closeSettingsSurface() } },
    ) {
        SectionLabel("显示", Modifier.padding(top = 0.dp, start = 0.dp))
        Column(Modifier.fillMaxWidth().psCard(16.dp).padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text("显示模式", color = ps.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 8.dp))
            SegRow(listOf("auto" to "跟随系统", "light" to "浅色", "dark" to "深色"), st.colorMode) { state.updateSettings(st.copy(colorMode = it)) }
            val autoDark = state.autoDark
            if (autoDark != null) {
                Text(
                    "已开启「背景自动配色」：当前按背景图自动使用${if (autoDark) "深色界面" else "浅色界面"}；关闭自动配色后此处显示模式生效。",
                    color = ps.text3, fontSize = 11.5.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 8.dp),
                )
            }
            Box(Modifier.fillMaxWidth().padding(top = 2.dp).height(0.5.dp).background(ps.sep))
            SettingSwitchRow(
                "液态玻璃",
                if (Build.VERSION.SDK_INT >= 31) "底部导航、顶栏按钮与生成 Dock 使用实时背景模糊、边缘折射与高光，顶栏与底栏用渐进模糊分界；只作用于小面积控件，关闭后回到苹果风格。"
                else "当前系统低于 Android 12，无法实时模糊，开启后会回退为半透明磨砂。",
                st.glass,
            ) { state.updateSettings(st.copy(glass = it)) }
        }

        BackgroundSettings(state)

        SectionLabel("启动与动效")
        Column(Modifier.fillMaxWidth().psCard(16.dp).padding(horizontal = 14.dp, vertical = 4.dp)) {
            SettingSwitchRow(
                "启动动画",
                "启动时播放约 2 秒的 PickSpark 逐字入场与小跳收尾；关闭后直接进入主界面并开始加载，不播放入场动画。",
                st.bootAnim,
            ) { on ->
                state.updateSettings(state.settings.copy(bootAnim = on))
                state.toast(if (on) "已开启启动动画，下次启动生效" else "已关闭启动动画，下次启动生效", 1500)
            }
        }
    }
}

@Composable
internal fun PromptSettingsPage(state: AppState) {
    val ps = Ps
    val st = state.settings
    SheetPanel(
        state, title = "提示词与模型", kicker = "PROMPT & MODELS", tall = true,
        onBack = { state.settingsPage = "root" },
        onClose = { state.closeSettingsSurface() },
        foot = { PsBtn("完成", kind = BtnKind.Primary, modifier = Modifier.weight(1f)) { state.closeSettingsSurface() } },
    ) {
        SectionLabel("提示词模型", Modifier.padding(top = 0.dp, start = 0.dp))
        Column(Modifier.fillMaxWidth().psCard(16.dp).clip(RoundedCornerShape(16.dp))) {
            MODEL_DEFS.forEachIndexed { idx, m ->
                val on = state.selectedModels().contains(m.key)
                Row(
                    Modifier.fillMaxWidth().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        val set = state.selectedModels().toMutableSet()
                        if (set.contains(m.key)) {
                            if (set.size <= 1) { state.toast("至少保留一个模型"); return@clickable }
                            set.remove(m.key)
                        } else set.add(m.key)
                        state.updateSettings(state.settings.copy(models = MODEL_KEYS.filter { set.contains(it) }))
                    }.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(22.dp).clip(CircleShape).background(if (on) ps.accent else Color.Transparent)
                            .border(1.5.dp, if (on) ps.accent else ps.sepStrong, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { if (on) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(13.dp)) }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(m.name, color = ps.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(m.desc, color = ps.text3, fontSize = 11.5.sp)
                    }
                }
                if (idx != MODEL_DEFS.lastIndex) Box(Modifier.fillMaxWidth().height(0.5.dp).background(ps.sep))
            }
            Text("结果页只显示勾选模型的提示词，至少保留一个。", color = ps.text3, fontSize = 11.5.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
        }

        SectionLabel("结果呈现")
        Column(Modifier.fillMaxWidth().psCard(16.dp).padding(horizontal = 14.dp, vertical = 4.dp)) {
            SettingSwitchRow("显示负向提示词", "关闭后每个模型只展示正向提示词。", st.resultNeg) { state.updateSettings(st.copy(resultNeg = it)) }
            Box(Modifier.fillMaxWidth().height(0.5.dp).background(ps.sep))
            Column(Modifier.padding(vertical = 10.dp)) {
                Text("「复制全部」范围", color = ps.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 8.dp))
                SegRow(listOf("selected" to "仅所选模型", "all" to "全部 5 套"), st.copyScope) { state.updateSettings(st.copy(copyScope = it)) }
            }
        }
    }
}

@Composable
internal fun ContentSettingsPage(state: AppState) {
    val ps = Ps
    val st = state.settings
    var pvStat by remember { mutableStateOf("正在统计…") }
    LaunchedEffect(state.previewPools) { pvStat = state.previewCacheStat() }
    SheetPanel(
        state, title = "标签与内容", kicker = "TAGS & CONTENT", tall = true,
        onBack = { state.settingsPage = "root" },
        onClose = { state.closeSettingsSurface() },
        foot = { PsBtn("完成", kind = BtnKind.Primary, modifier = Modifier.weight(1f)) { state.closeSettingsSurface() } },
    ) {
        SectionLabel("内容安全", Modifier.padding(top = 0.dp, start = 0.dp))
        Column(Modifier.fillMaxWidth().psCard(16.dp).padding(horizontal = 14.dp, vertical = 4.dp)) {
            SettingSwitchRow("显示 NSFW 标签", "开启后词库会显示成人向标签，开启前需要确认。生成用的 NSFW 模式仍在「生成设置」里。", st.showNsfw) { want ->
                if (want) {
                    state.openConfirm("开启 NSFW 标签显示？", "词库将显示成人向 / R18 标签，请确认你已成年并接受相关内容。") {
                        state.updateSettings(state.settings.copy(showNsfw = true))
                        state.toast("已开启 NSFW 标签显示", 1300)
                        if (!state.fullSettings) state.sheet = Sheet.Settings
                    }
                } else {
                    state.updateSettings(st.copy(showNsfw = false))
                    state.toast("已关闭 NSFW 标签显示", 1300)
                }
            }
        }

        SectionLabel("标签预览图")
        Column(Modifier.fillMaxWidth().psCard(16.dp).padding(horizontal = 14.dp, vertical = 4.dp)) {
            SettingSwitchRow("缓存预览图", "看过的标签预览图保存在本机，之后可离线查看；关闭后每次都会重新下载。", st.previewCache) { on ->
                state.updateSettings(state.settings.copy(previewCache = on))
                state.toast(if (on) "已开启预览图缓存" else "已关闭预览图缓存", 1300)
            }
            Box(Modifier.fillMaxWidth().height(0.5.dp).background(ps.sep))
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("清理预览图缓存", color = ps.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text(pvStat, color = ps.text3, fontSize = 11.5.sp, modifier = Modifier.padding(top = 2.dp))
                }
                Spacer(Modifier.width(10.dp))
                PsBtn("清理", size = 1) { state.clearPreviewCache(); pvStat = state.previewCacheStat() }
            }
            Text("预览图来自 Safebooru 全年龄插画站，仅在点击标签行的图片按钮时联网获取。", color = ps.text3, fontSize = 11.5.sp, lineHeight = 18.sp, modifier = Modifier.padding(bottom = 10.dp))
        }
    }
}

@Composable
internal fun AppSettingsPage(state: AppState) {
    val ps = Ps
    val st = state.settings
    SheetPanel(
        state, title = "应用与更新", kicker = "APP & UPDATE", tall = true,
        onBack = { state.settingsPage = "root" },
        onClose = { state.closeSettingsSurface() },
        foot = { PsBtn("完成", kind = BtnKind.Primary, modifier = Modifier.weight(1f)) { state.closeSettingsSurface() } },
    ) {
        SectionLabel("更新", Modifier.padding(top = 0.dp, start = 0.dp))
        Column(Modifier.fillMaxWidth().psCard(16.dp).padding(horizontal = 14.dp, vertical = 4.dp)) {
            SettingSwitchRow("启动时检查更新", "每次启动查询 GitHub Releases，有新版本时在词库页顶部提示。关闭后不自动检查，仍可在「关于」里手动检查。", st.checkUpdate) { on ->
                state.updateSettings(state.settings.copy(checkUpdate = on))
                if (on) { state.toast("已开启启动时检查更新", 1300); state.checkForUpdate(silent = true) }
                else state.toast("已关闭启动时检查更新", 1300)
            }
        }

        SectionLabel("Civitai 数据源（可选）")
        Column(Modifier.fillMaxWidth().psCard(16.dp).padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text("Civitai API 密钥", color = ps.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 8.dp))
            var civitaiKey by remember { mutableStateOf(st.civitaiKey) }
            PsInput(civitaiKey, { civitaiKey = it }, placeholder = "粘贴 Civitai API Key", password = true)
            Row(Modifier.padding(top = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("用于 LoRA 封面的 Civitai 搜索与候选池（不填也能用，仅全年龄内容；填写后放宽到 Soft 级并提高限额）。密钥只保存在本机。", color = ps.text3, fontSize = 11.5.sp, lineHeight = 18.sp, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                PsBtn("保存", size = 2) {
                    state.updateSettings(state.settings.copy(civitaiKey = civitaiKey.trim()))
                    state.toast(if (civitaiKey.trim().isNotEmpty()) "Civitai 密钥已保存" else "已清除 Civitai 密钥", 1300)
                }
            }
        }

        SectionLabel("关于与接入")
        PsBtn("关于 PickSpark", modifier = Modifier.fillMaxWidth(), kind = BtnKind.Fill) { state.sheet = Sheet.About }
        Spacer(Modifier.height(8.dp))
        PsBtn("API 接入（可选）", modifier = Modifier.fillMaxWidth(), kind = BtnKind.Fill) { state.sheet = Sheet.Api }
        Text(
            "PickSpark v$APP_VERSION · 基于 Overstar66/prompt-workbench（MIT）重构 · 更多来源见「关于 PickSpark」\n离线词库 18,296 条 · 角色 3,030 · 颜色归组 160 组 · LoRA 触发词与「我的」标签 · 标签预览图（Safebooru，按需联网）。\n纯本机运行，无账号无云端同步。",
            color = ps.text3, fontSize = 11.5.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 10.dp),
        )
    }
}

@Composable
private fun SettingSwitchRow(title: String, desc: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val ps = Ps
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = ps.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(desc, color = ps.text3, fontSize = 11.5.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 2.dp))
        }
        Spacer(Modifier.width(12.dp))
        PsSwitch(checked, onChange)
    }
}


/* ==================== 应用背景 ==================== */

@Composable
private fun BackgroundSettings(state: AppState) {
    val ps = Ps
    val ap = state.appearance
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) state.setBgFromUri(uri)
    }
    SectionLabel("应用背景")
    Column(Modifier.fillMaxWidth().psCard(16.dp).padding(12.dp)) {
        // 取景预览
        Box(
            Modifier.fillMaxWidth().height(148.dp).clip(RoundedCornerShape(13.dp)).background(ps.fill),
            contentAlignment = Alignment.Center,
        ) {
            if (ap.bg.isEmpty()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("还没有背景图", color = ps.text2, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text("从相册挑一张图片", color = ps.text3, fontSize = 11.5.sp, modifier = Modifier.padding(top = 2.dp))
                }
            } else {
                val tone = state.bgTone
                val previewDark = if (ap.autoTone && tone != null) tone.dark else ps.dark
                val onColor = if (previewDark) Color.White else Color(0xFF1C1C1E)
                BgPreview(ap, state.bgRev, tone, previewDark)
                Column(Modifier.align(Alignment.TopStart).padding(14.dp)) {
                    Text("PickSpark", color = onColor, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.width(120.dp).height(8.dp).clip(RoundedCornerShape(4.dp)).background(onColor.copy(alpha = 0.55f)))
                    Spacer(Modifier.height(5.dp))
                    Box(Modifier.width(86.dp).height(8.dp).clip(RoundedCornerShape(4.dp)).background(onColor.copy(alpha = 0.4f)))
                    Spacer(Modifier.height(9.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        repeat(3) { Box(Modifier.width(34.dp).height(13.dp).clip(RoundedCornerShape(7.dp)).background(onColor.copy(alpha = 0.35f))) }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PsBtn(
                if (ap.bg.isEmpty()) "选择图片" else "更换图片",
                kind = BtnKind.Primary, size = 1, icon = Icons.Rounded.Image, modifier = Modifier.weight(1f),
            ) { launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
            if (ap.bg.isNotEmpty()) {
                PsBtn("移除背景", size = 1, modifier = Modifier.weight(1f)) { state.clearBg() }
            }
        }
        Text("图片只保存在本机，最长边会自动压缩到 1440px。", color = ps.text3, fontSize = 11.5.sp, modifier = Modifier.padding(top = 7.dp))
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("自动配色（跟随背景图）", color = ps.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text("按图片明暗自动切换深/浅文字并加柔和遮罩，避免文字与背景重合。", color = ps.text3, fontSize = 11.5.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 2.dp, end = 8.dp))
            }
            PsSwitch(ap.autoTone, { state.updateAppearance(ap.copy(autoTone = it)) })
        }
        val tone = state.bgTone
        if (ap.bg.isNotEmpty() && ap.autoTone && tone != null) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.Top) {
                Box(Modifier.padding(top = 6.dp).size(6.dp).clip(CircleShape).background(ps.accent))
                Spacer(Modifier.width(6.dp))
                Text(
                    if (tone.dark) "已识别偏暗背景 → 深色界面 / 浅色文字 · 自动遮罩 ${(tone.scrim * 100).roundToInt()}%"
                    else "已识别偏亮背景 → 浅色界面 / 深色文字 · 自动遮罩 ${(tone.scrim * 100).roundToInt()}%",
                    color = ps.text2, fontSize = 11.5.sp, lineHeight = 17.sp,
                )
            }
        }
    }
    Column(Modifier.fillMaxWidth().padding(top = 8.dp).psCard(16.dp).padding(horizontal = 14.dp, vertical = 4.dp)) {
        val has = ap.bg.isNotEmpty()
        ApSlider("显示范围 · 缩放", "${(ap.scale * 100).roundToInt()}%", ap.scale, 1f..2.6f, has,
            onChange = { state.appearance = ap.copy(scale = it) },
            onFinish = { state.updateAppearance(state.appearance) })
        ApSlider("水平位置", "${ap.x}%", ap.x.toFloat(), 0f..100f, has,
            onChange = { state.appearance = ap.copy(x = it.roundToInt()) },
            onFinish = { state.updateAppearance(state.appearance) })
        ApSlider("垂直位置", "${ap.y}%", ap.y.toFloat(), 0f..100f, has,
            onChange = { state.appearance = ap.copy(y = it.roundToInt()) },
            onFinish = { state.updateAppearance(state.appearance) })
        ApSlider("模糊", "${ap.blur} px", ap.blur.toFloat(), 0f..30f, has,
            onChange = { state.appearance = ap.copy(blur = it.roundToInt()) },
            onFinish = { state.updateAppearance(state.appearance) })
        if (has && ap.autoTone) {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("背景遮罩", color = ps.text2, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text(
                    state.bgTone?.let { "${(it.scrim * 100).roundToInt()}% · 自动" } ?: "分析中…",
                    color = ps.text3, fontSize = 12.sp,
                )
            }
        } else {
            ApSlider("压暗", "${ap.dim}%", ap.dim.toFloat(), 0f..85f, has,
                onChange = { state.appearance = ap.copy(dim = it.roundToInt()) },
                onFinish = { state.updateAppearance(state.appearance) })
        }
    }
}

@Composable
private fun BgPreview(ap: Appearance, rev: Int, tone: BgTone?, dark: Boolean) {
    val image by produceState<ImageBitmap?>(null, ap.bg, rev) {
        value = withContext(Dispatchers.IO) {
            runCatching { decodeSampledBitmap(ap.bg, 720)?.asImageBitmap() }.getOrNull()
        }
    }
    val img = image ?: return
    Box(Modifier.fillMaxSize().then(if (ap.blur > 0) Modifier.blur((ap.blur * 0.6f).dp, BlurredEdgeTreatment.Unbounded) else Modifier)) {
        Canvas(Modifier.fillMaxSize()) {
            val bw = img.width.toFloat(); val bh = img.height.toFloat()
            if (bw <= 0f || bh <= 0f) return@Canvas
            val k = maxOf(size.width / bw, size.height / bh) * ap.scale
            val dw = bw * k; val dh = bh * k
            val left = (size.width - dw) * (ap.x / 100f)
            val top = (size.height - dh) * (ap.y / 100f)
            drawImage(
                image = img,
                srcOffset = IntOffset.Zero, srcSize = IntSize(img.width, img.height),
                dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                dstSize = IntSize(dw.roundToInt().coerceAtLeast(1), dh.roundToInt().coerceAtLeast(1)),
                filterQuality = FilterQuality.Medium,
            )
        }
        val useAuto = ap.autoTone && tone != null
        val solid = if (dark) Color(0xFF08080C) else Color(0xFFF2F2F7)
        val scrimColor = if (useAuto) solid else Color(0xFF18150F)
        val scrimAlpha = if (useAuto) tone!!.scrim else ap.dim / 100f
        if (scrimAlpha > 0f) Box(Modifier.fillMaxSize().background(scrimColor.copy(alpha = scrimAlpha)))
        // 与主界面一致的顶 / 底文字保护渐变
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0f to solid.copy(alpha = if (dark) 0.78f else 0.90f),
                        0.34f to Color.Transparent,
                        0.76f to Color.Transparent,
                        1f to solid.copy(alpha = 0.82f),
                    )
                )
            )
        )
    }
}

@Composable
private fun ApSlider(
    label: String, valueText: String, value: Float, range: ClosedFloatingPointRange<Float>, enabled: Boolean,
    onChange: (Float) -> Unit, onFinish: () -> Unit,
) {
    val ps = Ps
    Column(Modifier.padding(top = 6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = if (enabled) ps.text else ps.text3, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(valueText, color = if (enabled) ps.text2 else ps.text3, fontSize = 12.sp)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            onValueChangeFinished = onFinish,
            valueRange = range,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = ps.accent,
                inactiveTrackColor = ps.fillStrong,
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent,
                disabledThumbColor = ps.text3.copy(alpha = 0.5f),
                disabledActiveTrackColor = ps.fillStrong,
                disabledInactiveTrackColor = ps.fill,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
