package com.pickspark.app.ui

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pickspark.app.AppState
import com.pickspark.app.Sheet
import com.pickspark.app.core.decodeSampledBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun PickSparkRoot(state: AppState) {
    val base = resolvePs(state.settings)
    val hasBg = state.appearance.bg.isNotEmpty()
    val ps = if (hasBg) base.withBackgroundImage() else base
    PickSparkTheme(state.settings, ps) {
        Box(Modifier.fillMaxSize()) {
            if (!state.ready) {
                AppBackground(state)
                BootScreen(state)
                return@Box
            }
            AppBackground(state)
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                TopBar(state)
                TabContent(state, Modifier.weight(1f).fillMaxWidth())
            }

            val nav = WindowNavInset()
            if (state.tab == "selected") {
                GenDock(state, Modifier.align(Alignment.BottomCenter).padding(bottom = nav + 84.dp))
            }
            TabBar(state)
            SheetHost(state)
            ToastHost(state, Modifier.align(Alignment.BottomCenter))
            BusyHost(state)
        }
    }
}

/** 主体界面切换：淡入淡出 + 虚化，任何两个板块之间都走同一套动画 */
@Composable
private fun TabContent(state: AppState, modifier: Modifier = Modifier) {
    val reduce = LocalReduceMotion.current
    val holder = rememberSaveableStateHolder()
    val target = state.tab
    var current by remember { mutableStateOf(target) }
    var leaving by remember { mutableStateOf<String?>(null) }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(target) {
        if (target == current) return@LaunchedEffect
        leaving = current
        current = target
        progress.snapTo(0f)
        progress.animateTo(1f, tween(if (reduce) 140 else 300, easing = PsMotion.EaseOut))
        leaving = null
    }
    Box(modifier) {
        val leaveKey = leaving
        if (leaveKey != null && leaveKey != current) {
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    val p = progress.value
                    alpha = 1f - p
                    tabBlur(if (reduce) 0f else (1f - p) * 12.dp.toPx())
                }
            ) {
                holder.SaveableStateProvider(leaveKey) { TabScreen(leaveKey, state) }
            }
        }
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                val p = if (leaving == null) 1f else progress.value
                alpha = if (leaving == null) 1f else p
                tabBlur(if (reduce || leaving == null) 0f else (1f - p) * 12.dp.toPx())
            }
        ) {
            holder.SaveableStateProvider(current) { TabScreen(current, state) }
        }
    }
}

private fun GraphicsLayerScope.tabBlur(radiusPx: Float) {
    if (Build.VERSION.SDK_INT >= 31) {
        renderEffect = if (radiusPx > 0.5f) BlurEffect(radiusPx, radiusPx, TileMode.Clamp) else null
    }
}

@Composable
private fun TabScreen(key: String, state: AppState) {
    when (key) {
        "library" -> LibraryScreen(state)
        "selected" -> SelectedScreen(state)
        "results" -> ResultsScreen(state)
        "draft" -> DraftScreen(state)
        else -> DailyScreen(state)
    }
}

@Composable
fun WindowNavInset(): Dp {
    val d = LocalDensity.current
    val insets = WindowInsets.navigationBars
    return with(d) { insets.getBottom(this).toDp() }
}

/* ==================== 背景层 ==================== */

@Composable
private fun AppBackground(state: AppState) {
    val ps = Ps
    val ap = state.appearance
    Box(Modifier.fillMaxSize().background(ps.bgBrush ?: SolidColor(ps.bg))) {
        if (ap.bg.isNotEmpty()) {
            BgImage(state)
            if (ap.dim > 0) {
                Box(Modifier.fillMaxSize().background(Color(0xFF18150F).copy(alpha = ap.dim / 100f)))
            }
            // 主题色上下渐变，保证顶栏与底部页签区域的可读性
            val top = ps.bg.copy(alpha = if (ps.dark) 0.30f else 0.06f)
            val bottom = ps.bg.copy(alpha = if (ps.dark) 0.62f else 0.24f)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(top, Color.Transparent, bottom))))
        }
    }
}

@Composable
private fun BgImage(state: AppState) {
    val ap = state.appearance
    val image by produceState<ImageBitmap?>(initialValue = null, ap.bg, state.bgRev) {
        value = withContext(Dispatchers.IO) {
            runCatching { decodeSampledBitmap(ap.bg, 1440)?.asImageBitmap() }.getOrNull()
        }
    }
    val fade by animateFloatAsState(if (image != null) 1f else 0f, tween(420, easing = PsMotion.EaseOut), label = "bgFade")
    val img = image ?: return
    val blurMod = if (ap.blur > 0) Modifier.blur(ap.blur.dp, BlurredEdgeTreatment.Unbounded) else Modifier
    Canvas(Modifier.fillMaxSize().then(blurMod).graphicsLayer { alpha = fade }) {
        val bw = img.width.toFloat()
        val bh = img.height.toFloat()
        if (bw <= 0f || bh <= 0f) return@Canvas
        val k = maxOf(size.width / bw, size.height / bh) * ap.scale
        val dw = bw * k
        val dh = bh * k
        val left = (size.width - dw) * (ap.x / 100f)
        val top = (size.height - dh) * (ap.y / 100f)
        drawImage(
            image = img,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(img.width, img.height),
            dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
            dstSize = IntSize(dw.roundToInt().coerceAtLeast(1), dh.roundToInt().coerceAtLeast(1)),
            filterQuality = FilterQuality.Medium,
        )
    }
}

/* ==================== 启动页 ==================== */

@Composable
private fun BootScreen(state: AppState) {
    val ps = Ps
    var inAnim by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { inAnim = true }
    val scale by animateFloatAsState(if (inAnim) 1f else 0.88f, PsMotion.bouncy(), label = "bootScale")
    val alpha by animateFloatAsState(if (inAnim) 1f else 0f, tween(260, easing = PsMotion.EaseOut), label = "bootAlpha")
    Column(
        Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier.size(64.dp).graphicsLayer { scaleX = scale; scaleY = scale }.clip(RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(com.pickspark.app.R.drawable.ic_splash_mark),
                contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
            )
        }
        Spacer(Modifier.height(14.dp))
        Text("PickSpark", color = ps.text, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(10.dp))
        if (state.bootError.isNotEmpty()) {
            Text("词库加载失败：${state.bootError}", color = ps.negative, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 24.dp))
        } else {
            val tr = androidx.compose.animation.core.rememberInfiniteTransition(label = "boot")
            val x by tr.animateFloat(-0.3f, 1.3f, infiniteRepeatable(tween(1200, easing = LinearEasing)), label = "x")
            Box(Modifier.width(132.dp).height(4.dp).clip(RoundedCornerShape(4.dp)).background(ps.fill)) {
                Box(
                    Modifier
                        .fillMaxWidth(0.42f)
                        .height(4.dp)
                        .graphicsLayer { translationX = x * 132.dp.toPx() }
                        .clip(RoundedCornerShape(4.dp))
                        .background(ps.accent)
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(state.bootNote, color = ps.text3, fontSize = 12.5.sp)
        }
    }
}

/* ==================== 顶栏 ==================== */

@Composable
private fun TopBar(state: AppState) {
    val ps = Ps
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 10.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Column(Modifier.weight(1f)) {
            Text("PickSpark", color = ps.text, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.8).sp, lineHeight = 34.sp)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                val roles = remember(state.dataVersion) { state.lib.count { it.cat == "角色" } }
                Text("${state.fmtInt(state.lib.size)} 词条", color = ps.text3, fontSize = 11.5.sp)
                Text("  ·  ", color = ps.text3.copy(alpha = 0.55f), fontSize = 11.5.sp)
                Text("${state.fmtInt(roles)} 角色", color = ps.text3, fontSize = 11.5.sp)
                Text("  ·  ", color = ps.text3.copy(alpha = 0.55f), fontSize = 11.5.sp)
                Text("${state.styles.size} 画风", color = ps.text3, fontSize = 11.5.sp)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 2.dp)) {
            val dotColor = when (state.apiState) {
                "ok" -> Color(0xFF34C759)
                "fail" -> Color(0xFFFF453A)
                else -> ps.text3
            }
            val apiText = if (state.hasApi()) (state.apiCfg.model.ifEmpty { "API" }) else "API 未配置"
            Row(
                Modifier
                    .height(34.dp)
                    .pressClick(scaleDown = 0.95f) { state.sheet = Sheet.Api }
                    .clip(RoundedCornerShape(17.dp))
                    .background(ps.cardBrush)
                    .padding(horizontal = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Dot(dotColor, 7.dp)
                Spacer(Modifier.width(6.dp))
                Text(apiText, color = ps.text2, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, modifier = Modifier.width(72.dp))
            }
            PsIconBtn(Icons.Rounded.Settings, onClick = { state.sheet = Sheet.Settings })
        }
    }
}

/* ==================== 底部页签 ==================== */

private data class TabDef(val key: String, val name: String, val icon: ImageVector)

private val TABS = listOf(
    TabDef("library", "词库", Icons.Rounded.GridView),
    TabDef("selected", "已选", Icons.Rounded.Layers),
    TabDef("results", "结果", Icons.Rounded.Description),
    TabDef("draft", "草稿", Icons.Rounded.Edit),
    TabDef("daily", "每日", Icons.Rounded.PhotoLibrary),
)

@Composable
fun BoxScope.TabBar(state: AppState) {
    val ps = Ps
    val reduce = LocalReduceMotion.current
    var resultSeen by remember { mutableStateOf(false) }
    var dailySeenKey by remember { mutableStateOf("") }
    LaunchedEffect(state.tab, state.result?.ts) { if (state.tab == "results") resultSeen = true }
    LaunchedEffect(state.tab, state.daily.date, state.daily.item?.id) {
        if (state.tab == "daily") dailySeenKey = state.daily.date + ":" + (state.daily.item?.id ?: 0)
    }
    val selCount = state.global.size + state.chars.sumOf { it.tags.size }
    val hasNewResult = state.result != null && !resultSeen
    val dailyKey = state.daily.date + ":" + (state.daily.item?.id ?: 0)
    val hasNewDaily = state.daily.item != null && dailySeenKey != dailyKey && state.online
    val index = TABS.indexOfFirst { it.key == state.tab }.coerceAtLeast(0)
    val pos by animateFloatAsState(
        targetValue = index.toFloat(),
        animationSpec = if (reduce) tween(120) else PsMotion.bouncy(),
        label = "tabPos",
    )
    val containerShape = RoundedCornerShape(26.dp)

    Box(
        Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(start = 12.dp, end = 12.dp, bottom = 10.dp)
            .fillMaxWidth()
            .height(62.dp),
    ) {
        Box(Modifier.matchParentSize().clip(containerShape).background(ps.tabBrush).border(1.dp, ps.tabBorder, containerShape))
        BoxWithConstraints(Modifier.fillMaxSize().padding(4.dp)) {
            val slotPx = constraints.maxWidth / TABS.size.toFloat()
            val slotDp = with(LocalDensity.current) { slotPx.toDp() }
            Box(
                Modifier
                    .graphicsLayer { translationX = pos * slotPx }
                    .width(slotDp)
                    .fillMaxHeight()
                    .padding(horizontal = 2.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(ps.tabActiveBg)
            )
            Row(Modifier.fillMaxSize()) {
                TABS.forEach { t ->
                    val active = state.tab == t.key
                    val offline = t.key == "daily" && !state.online
                    val act by animateFloatAsState(if (active) 1f else 0f, PsMotion.bouncy(), label = "tabAct")
                    val tint by animateColorAsState(if (active) ps.accent else ps.text3, tween(PsMotion.FAST_MS, easing = PsMotion.EaseOut), label = "tabTint")
                    val itemAlpha by animateFloatAsState(if (offline) 0.38f else 1f, tween(220), label = "tabAlpha")
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("tab_${t.key}")
                            .pressClick(scaleDown = 0.93f) { state.switchTab(t.key) }
                            .graphicsLayer { alpha = itemAlpha },
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            Icon(
                                t.icon, null, tint = tint,
                                modifier = Modifier.size(22.dp).graphicsLayer {
                                    if (!reduce) {
                                        val s = 1f + 0.14f * act
                                        scaleX = s; scaleY = s
                                        translationY = -2.dp.toPx() * act
                                    }
                                },
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(t.name, color = tint, fontSize = 10.5.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold)
                        }
                        val badge: Pair<String, Color>? = when {
                            t.key == "selected" && selCount > 0 -> state.fmtInt(selCount) to ps.accent
                            t.key == "results" && hasNewResult -> "新" to Color(0xFFFF3B30)
                            t.key == "daily" && offline -> "离线" to ps.text3
                            t.key == "daily" && hasNewDaily -> "新" to ps.accent
                            else -> null
                        }
                        AnimatedBadge(
                            visible = badge != null,
                            text = badge?.first ?: "",
                            bg = badge?.second ?: ps.accent,
                            modifier = Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AnimatedBadge(visible: Boolean, text: String, bg: Color, modifier: Modifier = Modifier) {
    androidx.compose.animation.AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(120)) + scaleIn(initialScale = 0.5f, animationSpec = PsMotion.bouncy()),
        exit = fadeOut(tween(100)) + scaleOut(targetScale = 0.6f, animationSpec = tween(120)),
        modifier = modifier,
    ) { Badge(text, bg) }
}

@Composable
fun Badge(text: String, bg: Color) {
    Box(
        Modifier
            .height(16.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Color.White, fontSize = if (text.length > 1) 9.5.sp else 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/* ==================== 生成 Dock ==================== */

@Composable
private fun BoxScope.GenDock(state: AppState, modifier: Modifier) {
    val ps = Ps
    val dens = when (state.settings.density) { "compact" -> "精简"; "complex" -> "复杂"; else -> "标准" }
    val neg = when (state.settings.neg) { "simple" -> "精简"; "off" -> "关"; else -> "完整" }
    val pol = if (state.settings.polish == "api") "API" else "模板"
    Column(modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            val chipShape = RoundedCornerShape(12.dp)
            val chipMod = Modifier.clip(chipShape).background(ps.dockChipBg)
            OptChip("密度", dens, chipMod, Modifier.weight(1f)) { state.sheet = Sheet.GenOptions }
            OptChip("负向", neg, chipMod, Modifier.weight(1f)) { state.sheet = Sheet.GenOptions }
            OptChip("润色", pol, chipMod, Modifier.weight(1f), highlight = if (state.settings.polish == "api") ps.accent else null) { state.sheet = Sheet.GenOptions }
            OptChip("NSFW", if (state.settings.nsfwMode) "开" else "关", chipMod, Modifier.weight(1f), highlight = if (state.settings.nsfwMode) Color(0xFFFF453A) else null) { state.sheet = Sheet.GenOptions }
        }
        GenerateButton(state)
    }
}

@Composable
private fun GenerateButton(state: AppState) {
    val ps = Ps
    val shape = RoundedCornerShape(18.dp)
    // 缓慢扫过的高光（只重绘按钮自身）
    val tr = androidx.compose.animation.core.rememberInfiniteTransition(label = "genSheen")
    val sx by tr.animateFloat(-0.35f, 1.35f, infiniteRepeatable(tween(2800, easing = LinearEasing), RepeatMode.Restart), label = "sx")
    val reduce = LocalReduceMotion.current
    Box(
        Modifier
            .fillMaxWidth()
            .height(54.dp)
            .pressClick(scaleDown = 0.975f) { state.runGenerate() }
            .shadow(
                elevation = 12.dp, shape = shape,
                ambientColor = ps.genStart.copy(alpha = 0.55f), spotColor = ps.genEnd.copy(alpha = 0.55f),
            )
            .clip(shape)
            .background(ps.genBrush),
    ) {
        if (!reduce) {
            Canvas(Modifier.matchParentSize()) {
                val x = sx * size.width
                val band = size.width * 0.26f
                drawRect(Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.38f), Color.White.copy(alpha = 0.22f), Color.Transparent),
                    startX = x - band, endX = x + band,
                ))
            }
        }
        // 顶部内高光（玻璃质感）
        Box(Modifier.fillMaxWidth().height(1.dp).background(Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.55f), Color.Transparent))))
        Row(
            Modifier.fillMaxSize().padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("生成提示词", color = Color.White, fontSize = 16.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${state.selectedModels().size} 套输出", color = Color.White.copy(alpha = 0.90f), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.width(4.dp))
                Text("→", color = Color.White.copy(alpha = 0.90f), fontSize = 14.sp)
            }
        }
    }
}

@Composable
private fun OptChip(label: String, value: String, chipMod: Modifier, modifier: Modifier = Modifier, highlight: Color? = null, onClick: () -> Unit) {
    val ps = Ps
    Row(
        modifier = modifier
            .height(33.dp)
            .pressClick(scaleDown = 0.94f) { onClick() }
            .then(chipMod)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(label, color = ps.text3, fontSize = 10.5.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        Spacer(Modifier.width(4.dp))
        Text(value, color = highlight ?: ps.text2, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

/* ==================== Toast / Busy ==================== */

@Composable
private fun ToastHost(state: AppState, modifier: Modifier = Modifier) {
    val ps = Ps
    var cur by remember { mutableStateOf<com.pickspark.app.ToastMsg?>(null) }
    LaunchedEffect(state.toastEvent?.id) {
        val ev = state.toastEvent ?: return@LaunchedEffect
        cur = ev
        delay(ev.ms)
        if (cur?.id == ev.id) cur = null
    }
    AnimatedVisibility(
        visible = cur != null,
        enter = fadeIn(tween(120)) + slideInVertically(
            animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.72f, stiffness = 460f), initialOffsetY = { it / 2 }
        ),
        exit = fadeOut(tween(140)) + slideOutVertically(tween(190, easing = PsMotion.EaseInOut)) { it / 3 },
        modifier = modifier.navigationBarsPadding().padding(bottom = 96.dp, start = 24.dp, end = 24.dp),
    ) {
        Text(
            cur?.text ?: "",
            color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium, lineHeight = 18.sp,
            modifier = Modifier
                .shadow(10.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black.copy(0.3f), spotColor = Color.Black.copy(0.3f))
                .clip(RoundedCornerShape(16.dp))
                .background(ps.toastBg)
                .padding(horizontal = 16.dp, vertical = 9.dp),
        )
    }
}

@Composable
private fun BusyHost(state: AppState) {
    val ps = Ps
    var last by remember { mutableStateOf<Pair<String, String>?>(null) }
    val b = state.busy
    if (b != null) last = b
    AnimatedVisibility(
        visible = b != null,
        enter = fadeIn(tween(140)) + scaleIn(initialScale = 0.93f, animationSpec = PsMotion.bouncy()),
        exit = fadeOut(tween(160)) + scaleOut(targetScale = 0.96f, animationSpec = tween(160)),
        modifier = Modifier.fillMaxSize(),
    ) {
        val cur = last ?: return@AnimatedVisibility
        Box(
            Modifier.fillMaxSize().background(ps.overlayBg).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier
                    .clip(RoundedCornerShape(22.dp))
                    .background(ps.sheetBg)
                    .padding(horizontal = 28.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator(color = ps.accent, strokeWidth = 3.dp, modifier = Modifier.size(26.dp))
                Spacer(Modifier.height(10.dp))
                Text(cur.first, color = ps.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                if (cur.second.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(cur.second, color = ps.text3, fontSize = 12.sp)
                }
            }
        }
    }
}
