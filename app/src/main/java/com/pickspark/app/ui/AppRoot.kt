package com.pickspark.app.ui

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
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
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun PickSparkRoot(state: AppState) {
    // 背景自动配色：根据图片明暗覆盖深/浅主题（仅在有背景图 + 自动开启 + 分析完成时生效）
    val base = resolvePs(state.settings, state.autoDark)
    val hasBg = state.appearance.bg.isNotEmpty()
    val ps = if (hasBg) base.withBackgroundImage() else base
    val glassOn = state.settings.glass && GlassAvailable
    val reduceGlobal = LocalReduceMotion.current
    // 启动页动画播完之前不组合主界面、也不放行词库装填，避免和入场动画抢 UI 线程；
    // 设置里关闭启动动画时直接放行，只留一个静态等待层
    val bootAnim = state.settings.bootAnim
    // 本次启动是否播放动画在进入界面时就定下来：运行中再切换开关不会让启动遮罩重新冒出来
    val bootOverlayEnabled = remember { bootAnim }
    var introDone by remember { mutableStateOf(!bootAnim) }
    LaunchedEffect(bootAnim) { if (!bootAnim) introDone = true }
    LaunchedEffect(introDone) { if (introDone) state.startContentLoad() }
    PickSparkTheme(state.settings, ps) {
        val appSource = rememberBackdropSource()
        Box(Modifier.fillMaxSize()) {
            if (state.ready && introDone) {
                // 长按角色面板打开时：主界面整体虚化（Android 12+ 实时模糊，低版本用遮罩代替）
                val roleBlur = animateFloatAsState(
                    targetValue = if (state.roleFocus != null) 15f else 0f,
                    animationSpec = tween(if (reduceGlobal) 80 else 300, easing = PsMotion.EaseOut),
                    label = "roleBlur",
                )
                Box(
                    Modifier.fillMaxSize().graphicsLayer {
                        if (Build.VERSION.SDK_INT >= 31) {
                            val b = roleBlur.value
                            renderEffect = if (b > 0.05f) BlurEffect(b * density, b * density, TileMode.Clamp) else null
                        }
                    }
                ) {
                    CompositionLocalProvider(LocalMotionPaused provides (state.sheet != null || state.roleFocus != null)) {
                        val nav = WindowNavInset()
                        if (state.loraOpen) {
                            // Lora Manager：沿用应用自定义背景（不覆盖、不虚化、不启用液态玻璃）
                            AppBackground(state)
                            LoraManagerScreen(state)
                        } else if (state.fullSettings) {
                            // 全屏设置界面（由顶部下拉功能面板进入）：沿用自定义背景 + 半透明蒙层
                            AppBackground(state)
                            FullSettingsScreen(state)
                        } else {
                            if (!glassOn) {
                                AppBackground(state)
                                Column(Modifier.fillMaxSize().statusBarsPadding()) {
                                    TopBar(state)
                                    TabContent(state, Modifier.weight(1f).fillMaxWidth())
                                }
                            } else {
                                // 液态玻璃：背景 + 主体内容录进一个共享图层，底栏 / 顶栏按钮 / Dock chips 只采样自己那一小块
                                val density = LocalDensity.current
                                var topBarH by remember { mutableIntStateOf(0) }
                                val topSolid = WindowTopInset() + with(density) { topBarH.toDp() }
                                Box(Modifier.fillMaxSize().backdropSource(appSource)) {
                                    AppBackground(state)
                                    Column(Modifier.fillMaxSize().statusBarsPadding()) {
                                        Spacer(Modifier.height(with(density) { topBarH.toDp() }))
                                        TabContent(state, Modifier.weight(1f).fillMaxWidth())
                                    }
                                }
                                // 顶部渐进模糊分界：状态栏 + 顶栏整段磨砂，往下 26dp 渐隐到内容里，替代硬切边 / 分割线
                                Box(
                                    Modifier
                                        .align(Alignment.TopCenter)
                                        .fillMaxWidth()
                                        .height(topSolid + 26.dp)
                                        .gradualBlur(
                                            appSource, BlurEdge.TOP, strength = 18.dp, layers = 4,
                                            tint = ps.bgSolid.copy(alpha = 0.34f), solid = topSolid,
                                        )
                                )
                                Column(Modifier.fillMaxSize().statusBarsPadding()) {
                                    TopBar(state, appSource, Modifier.onSizeChanged { topBarH = it.height })
                                }
                            }
                            // 底部渐进模糊分界：底栏区域整段磨砂，往上 26dp 渐隐到滚动内容里（仅液态玻璃开启时）
                            if (glassOn) {
                                val barH = nav + 72.dp
                                Box(
                                    Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .height(barH + 26.dp)
                                        .gradualBlur(
                                            appSource, BlurEdge.BOTTOM, strength = 12.dp, layers = 4,
                                            tint = ps.bgSolid.copy(alpha = 0.22f), solid = barH,
                                        )
                                )
                            }
                            if (state.tab == "selected") {
                                GenDock(
                                    state,
                                    if (glassOn) appSource else null,
                                    Modifier.align(Alignment.BottomCenter).padding(bottom = nav + 84.dp),
                                )
                            }
                            TabBar(state, if (glassOn) appSource else null)
                        }
                    }
                }
                FunctionPanel(state)
                if (state.myTagDialog) {
                    NewMyTagDialog(
                        onDismiss = { state.closeMyTagDialog() },
                        onConfirm = { name, content -> if (state.addMyTag(name, content)) state.closeMyTagDialog() },
                    )
                }
                SheetHost(state)
                ToastHost(state, Modifier.align(Alignment.BottomCenter))
                BusyHost(state)
                LoraGuideHost(state)
                state.roleFocus?.let { f -> RoleFocusOverlay(state, f) }
            }
            // 启动遮罩常驻最上层：动画播完、词库就绪后才淡出揭开主界面
            BootOverlay(state, introDone, enabled = bootOverlayEnabled, onIntroDone = { introDone = true })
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
        "draft" -> if (state.selectedModels().contains("moss")) DraftScreen(state) else LibraryScreen(state)
        else -> LibraryScreen(state)
    }
}

@Composable
fun WindowNavInset(): Dp {
    val d = LocalDensity.current
    val insets = WindowInsets.navigationBars
    return with(d) { insets.getBottom(this).toDp() }
}

@Composable
fun WindowTopInset(): Dp {
    val d = LocalDensity.current
    return with(d) { WindowInsets.statusBars.getTop(this).toDp() }
}

/* ==================== 背景层 ==================== */

@Composable
private fun AppBackground(state: AppState) {
    val ps = Ps
    val ap = state.appearance
    // 用主题底色实色打底：背景图解码淡入前、或背景模式下半透明间隙都不会露出窗口默认白底
    Box(Modifier.fillMaxSize().background(ps.bgBrush ?: SolidColor(ps.bgSolid))) {
        if (ap.bg.isNotEmpty()) {
            BgImage(state)
            val tone = state.bgTone
            if (ap.autoTone && tone != null) {
                // 自动配色：亮图叠纸色雾化保住深色文字，暗图叠黑雾保住浅色文字，强度由平均亮度反推
                val scrim = if (tone.dark) Color(0xFF08080C) else Color(0xFFF2F2F7)
                if (tone.scrim > 0f) Box(Modifier.fillMaxSize().background(scrim.copy(alpha = tone.scrim)))
            } else if (ap.dim > 0) {
                // 关闭自动配色时沿用原来的手动压暗
                Box(Modifier.fillMaxSize().background(Color(0xFF18150F).copy(alpha = ap.dim / 100f)))
            }
            // 顶栏 / 底栏文字保护渐变：使用主题底色实色（背景模式下 ps.bg 是透明的）
            val solid = ps.bgSolid
            val top = solid.copy(alpha = if (ps.dark) 0.78f else 0.90f)
            val bottom = solid.copy(alpha = if (ps.dark) 0.82f else 0.82f)
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to top,
                            0.18f to Color.Transparent,
                            0.76f to Color.Transparent,
                            1f to bottom,
                        )
                    )
                )
            )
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

private const val BOOT_INTRO_MS = 2000
private const val BOOT_WORD = "PickSpark"
// 收尾动效：最后一个字母在归一化时间 0.835（约 1.67s）落定，之后 0.15（约 0.3s）做 P 跳 + 其余字母依次微颤
internal const val BOOT_LAND_ALL = 0.835f
internal const val BOOT_FINISH_DUR = 0.15f
internal const val BOOT_SHAKE_STAGGER = 0.0095f
internal const val BOOT_SHAKE_DUR = 0.075f

internal data class BootPose(
    val yDp: Float = 0f, val sx: Float = 1f, val sy: Float = 1f, val rot: Float = 0f,
)

/** P 字母的灵动小跳：预蹲蓄力 → 划弧起跳（轻微前倾 + 拉伸）→ 落地压扁 → 小回弹，首尾都回到原位 */
internal fun bootHopPose(u: Float): BootPose {
    fun ramp(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }
    val sy: Float = when {
        u < 0.14f -> 1f - 0.10f * sin(Math.PI * 0.5 * (u / 0.14f)).toFloat()
        u < 0.28f -> 0.90f + 0.18f * ramp((u - 0.14f) / 0.14f)
        u < 0.55f -> 1.08f - 0.08f * ramp((u - 0.28f) / 0.27f)
        u < 0.80f -> 1f
        u < 0.90f -> 1f - 0.10f * sin(Math.PI * ((u - 0.80f) / 0.10f)).toFloat()
        else -> 1f + 0.035f * sin(Math.PI * ((u - 0.90f) / 0.10f)).toFloat()
    }
    val sx = 1f + 0.65f * (1f - sy)
    val yDp: Float = when {
        u < 0.14f -> 0.9f * sin(Math.PI * 0.5 * (u / 0.14f)).toFloat()
        u < 0.80f -> {
            val j = (u - 0.14f) / 0.66f
            0.9f * (1f - j) - 6.8f * sin(Math.PI * j).toFloat()
        }
        u < 0.90f -> 0f
        else -> -1.2f * sin(Math.PI * ((u - 0.90f) / 0.10f)).toFloat()
    }
    val rot: Float = when {
        u < 0.14f -> 0f
        u < 0.80f -> -8f * sin(Math.PI * ((u - 0.14f) / 0.66f)).toFloat()
        u < 0.90f -> 2.2f * sin(Math.PI * ((u - 0.80f) / 0.10f)).toFloat()
        else -> -1.6f * sin(Math.PI * ((u - 0.90f) / 0.10f)).toFloat()
    }
    return BootPose(yDp = yDp, sx = sx, sy = sy, rot = rot)
}

/** 其余字母的微微一颤：小幅摇摆 + 上下一颗像素的抖动，整体包络首尾为 0 */
internal fun bootShakePose(q: Float): BootPose {
    val env = sin(Math.PI * q).toFloat()
    val wob = sin(q * Math.PI.toFloat() * 3f) * env
    return BootPose(
        yDp = -1.0f * abs(wob),
        sx = 1f + 0.018f * wob,
        sy = 1f + 0.02f * env - 0.02f * wob,
        rot = 2.1f * wob,
    )
}

@Composable
private fun BootOverlay(state: AppState, introDone: Boolean, enabled: Boolean, onIntroDone: () -> Unit) {
    val reduce = LocalReduceMotion.current
    if (!enabled) {
        // 设置里关闭启动动画：不播放入场动画，只留一个静态等待层，词库就绪后立刻淡出
        var show by remember { mutableStateOf(!state.ready) }
        LaunchedEffect(state.ready) { if (state.ready) show = false }
        AnimatedVisibility(
            visible = show,
            exit = fadeOut(tween(if (reduce) 60 else 160, easing = PsMotion.EaseOut)),
        ) {
            Box(
                Modifier.fillMaxSize().pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) awaitPointerEvent().changes.forEach { it.consume() }
                    }
                }
            ) {
                AppBackground(state)
                BootStatic(state)
            }
        }
        return
    }
    var visible by remember { mutableStateOf(true) }
    // 动画播完 + 词库就绪后，主界面才在底下开始组合；等它画完首帧再淡出遮罩，避免露白
    LaunchedEffect(state.ready, introDone) {
        if (state.ready && introDone) {
            withFrameNanos { }
            visible = false
        }
    }
    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(tween(if (reduce) 90 else 240, easing = PsMotion.EaseOut)),
    ) {
        Box(
            Modifier.fillMaxSize().pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent().changes.forEach { it.consume() }
                }
            }
        ) {
            AppBackground(state)
            BootScreen(state, onIntroDone = onIntroDone)
        }
    }
}

/** 关闭启动动画时的静态等待页：图标 + 品牌名 + 装填进度，不做任何入场动效 */
@Composable
private fun BootStatic(state: AppState) {
    val ps = Ps
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier.size(64.dp).shadow(
                12.dp, RoundedCornerShape(19.dp), clip = false,
                ambientColor = Color.Black.copy(alpha = 0.16f), spotColor = Color.Black.copy(alpha = 0.18f),
            ).clip(RoundedCornerShape(19.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(com.pickspark.app.R.drawable.ic_splash_mark),
                contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
            )
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Pick", color = ps.text, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
            Text("Spark", color = ps.accent, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
        }
        Spacer(Modifier.height(16.dp))
        if (state.bootError.isNotEmpty()) {
            Text("词库加载失败：${state.bootError}", color = ps.negative, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 24.dp))
        } else {
            CircularProgressIndicator(color = ps.accent, strokeWidth = 2.6.dp, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(10.dp))
            Text(state.bootNote, color = ps.text3, fontSize = 12.5.sp)
        }
    }
}

@Composable
private fun BootScreen(state: AppState, onIntroDone: () -> Unit = {}) {
    val ps = Ps
    val reduce = LocalReduceMotion.current
    val clock = remember { Animatable(0f) }
    var introDone by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (reduce) clock.snapTo(1f) else clock.animateTo(1f, tween(BOOT_INTRO_MS, easing = LinearEasing))
        introDone = true
        onIntroDone()
    }
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier
                .size(68.dp)
                .graphicsLayer {
                    val e = PsMotion.EaseOut.transform((clock.value / 0.26f).coerceIn(0f, 1f))
                    alpha = e
                    val s = if (reduce) 1f else 0.82f + 0.18f * e
                    scaleX = s; scaleY = s
                    translationY = if (reduce) 0f else (1f - e) * 12.dp.toPx()
                }
                .shadow(
                    14.dp, RoundedCornerShape(20.dp), clip = false,
                    ambientColor = Color.Black.copy(alpha = 0.18f), spotColor = Color.Black.copy(alpha = 0.20f),
                )
                .clip(RoundedCornerShape(20.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(com.pickspark.app.R.drawable.ic_splash_mark),
                contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
            )
        }
        Spacer(Modifier.height(16.dp))
        // 逐字入场：0–2s 节奏——图标 0–520ms 落位，字母 360ms 起每 95ms 出现一个、单个 550ms 落定，约 1.67s 全部到位；
        // 最后一个字母落定后 0.3s 收尾：P 蓄力小跳一下落回原位，其余字母从左到右依次微微一颤
        Row(
            Modifier.clearAndSetSemantics { contentDescription = "PickSpark" },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BOOT_WORD.forEachIndexed { i, ch ->
                val isSpark = i >= 4
                Text(
                    text = ch.toString(),
                    color = if (isSpark) ps.accent else ps.text,
                    fontSize = 27.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.graphicsLayer {
                        val t = clock.value
                        val start = 0.18f + i * 0.0475f
                        val p = ((t - start) / 0.275f).coerceIn(0f, 1f)
                        val e = PsMotion.EaseOut.transform(p)
                        alpha = e
                        var sx = if (reduce) 1f else 0.90f + 0.10f * e
                        var sy = sx
                        var ty = if (reduce) 0f else (1f - e) * 18.dp.toPx()
                        var rot = 0f
                        if (!reduce) {
                            val u = (t - BOOT_LAND_ALL) / BOOT_FINISH_DUR
                            if (u > 0f && u < 1f) {
                                val pose = if (i == 0) {
                                    bootHopPose(u)
                                } else {
                                    val q = (u - (i - 1) * BOOT_SHAKE_STAGGER) / BOOT_SHAKE_DUR
                                    if (q > 0f && q < 1f) bootShakePose(q) else null
                                }
                                if (pose != null) {
                                    ty += pose.yDp.dp.toPx()
                                    sx *= pose.sx
                                    sy *= pose.sy
                                    rot += pose.rot
                                }
                            }
                        }
                        scaleX = sx; scaleY = sy
                        translationY = ty
                        rotationZ = rot
                    },
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        if (state.bootError.isNotEmpty()) {
            Text("词库加载失败：${state.bootError}", color = ps.negative, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 24.dp))
        } else {
            AnimatedVisibility(
                visible = introDone && !state.ready,
                enter = fadeIn(tween(if (reduce) 60 else 180, easing = PsMotion.EaseOut)),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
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
    }
}

/* ==================== 顶栏 ==================== */

/**
 * 下拉松手判定：面板与手指 1:1 跟手后，拖过整屏 30% 或「已经拉动一点 + 快速下滑（≥450dp/s）」即展开，
 * 否则从当前位置弹回。velocityPxPerSec 为手指竖直速度（px/s），density 用于换算 dp/s。
 */
internal fun shouldOpenFunctionPanel(fraction: Float, velocityPxPerSec: Float, density: Float): Boolean {
    if (fraction >= 0.30f) return true
    val dpPerSec = velocityPxPerSec / density.coerceAtLeast(0.01f)
    return fraction >= 0.05f && dpPerSec >= 450f
}


@Composable
private fun TopBar(state: AppState, glassSource: BackdropSource? = null, modifier: Modifier = Modifier) {
    val ps = Ps
    val view = LocalView.current
    // 在顶栏向下拉：拉出全屏功能面板（设置 / 词库）
    val pullMod = Modifier.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var pulling = false
            var prevY = down.position.y
            var prevT = down.uptimeMillis
            var velocityY = 0f
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val c = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!c.pressed) {
                    if (pulling) c.consume()
                    break
                }
                val curDy = c.position.y - down.position.y
                val curDx = c.position.x - down.position.x
                if (!pulling && curDy > viewConfiguration.touchSlop && curDy > abs(curDx)) {
                    pulling = true
                    state.functionDragging = true
                    prevY = c.position.y
                    prevT = c.uptimeMillis
                    PsHaptics.tick(view)
                }
                if (pulling) {
                    c.consume()
                    // 与手指 1:1 跟手：进度 = 手指下拉距离 / 整屏高度（面板位移 = 手指位移，读取在图层阶段）
                    val panelH = view.height.coerceAtLeast(1).toFloat()
                    state.functionPull = (curDy / panelH).coerceIn(0f, 1f)
                    val dt = (c.uptimeMillis - prevT).toFloat()
                    if (dt > 0f) {
                        val v = (c.position.y - prevY) / dt * 1000f
                        velocityY = if (velocityY == 0f) v else velocityY * 0.6f + v * 0.4f
                        prevY = c.position.y
                        prevT = c.uptimeMillis
                    }
                }
            }
            if (pulling) {
                val frac = state.functionPull
                if (shouldOpenFunctionPanel(frac, velocityY, density)) {
                    state.functionOpen = true
                    state.functionDragging = false
                    PsHaptics.confirm(view)
                } else {
                    // 未达阈值：交给面板从当前位置弹回，不直接把进度清零造成闪断
                    state.cancelFunctionPull()
                }
            }
        }
    }
    Row(
        modifier = modifier.fillMaxWidth().then(pullMod).padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 10.dp).testTag("top_bar"),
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
            val pillShape = if (glassSource != null) {
                Modifier.glass(
                    glassSource,
                    GlassStyle(
                        cornerRadius = 17.dp, blur = 5.dp,
                        tint = if (ps.dark) Color(0x4D1C1C1E) else Color(0x66FFFFFF),
                        saturation = 1.3f, lens = true, refractionHeight = 9.dp, refractionAmount = 9.dp,
                        highlight = if (ps.dark) Color.White.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.85f),
                        highlightWidth = 0.7.dp, shadow = 5.dp,
                        fallback = (if (ps.dark) Color(0xFF1C1C1E) else Color.White).copy(alpha = 0.97f),
                    ),
                )
            } else {
                Modifier.clip(RoundedCornerShape(17.dp)).background(ps.cardBrush)
            }
            Row(
                Modifier
                    .height(34.dp)
                    .pressClick(scaleDown = 0.95f) {
                        if (state.loraTreeUri.isNotEmpty()) {
                            state.openLoraManager()
                        } else {
                            state.loraGuide = true
                        }
                    }
                    .then(pillShape)
                    .semantics { contentDescription = "打开 Lora Manager" }
                    .padding(horizontal = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = ps.accent, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(5.dp))
                Text("LoRA", color = ps.text2, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            }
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
)

@Composable
fun BoxScope.TabBar(state: AppState, glassSource: BackdropSource? = null) {
    val ps = Ps
    val reduce = LocalReduceMotion.current
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    var resultSeen by remember { mutableStateOf(false) }
    LaunchedEffect(state.tab, state.result?.ts) { if (state.tab == "results") resultSeen = true }
    val selCount = state.global.size + state.chars.sumOf { it.tags.size }
    val hasNewResult = state.result != null && !resultSeen
    // 偏好模型里没有 MOSS 时隐藏底部「草稿」板块
    val tabs = if (state.selectedModels().contains("moss")) TABS else TABS.filterNot { it.key == "draft" }
    val index = tabs.indexOfFirst { it.key == state.tab }.coerceAtLeast(0)
    val indicator = remember { Animatable(index.toFloat()) }
    var dragging by remember { mutableStateOf(false) }
    var pendingTarget by remember { mutableIntStateOf(-1) }
    var stretch by remember { mutableFloatStateOf(0f) }
    val containerShape = RoundedCornerShape(26.dp)

    // 外部切换（点底栏 / 代码跳转）：弹簧跟随；拖拽松手由手势带初速度自己落位
    LaunchedEffect(index, tabs.size) {
        if (pendingTarget == index) {
            pendingTarget = -1
            return@LaunchedEffect
        }
        if (dragging) return@LaunchedEffect
        indicator.animateTo(index.toFloat(), if (reduce) tween(140) else PsMotion.appleSpring(0.42f, 0.82f))
    }

    Box(
        Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(start = 12.dp, end = 12.dp, bottom = 10.dp)
            .fillMaxWidth()
            .height(62.dp),
    ) {
        if (glassSource != null) {
            Box(
                Modifier.matchParentSize().glass(
                    glassSource,
                    GlassStyle(
                        cornerRadius = 26.dp, blur = 7.dp,
                        tint = if (ps.dark) Color(0x661C1C1E) else Color(0x66FFFFFF),
                        saturation = 1.35f, lens = true, refractionHeight = 22.dp, refractionAmount = 20.dp,
                        dispersion = true,
                        highlight = if (ps.dark) Color.White.copy(alpha = 0.52f) else Color.White.copy(alpha = 0.88f),
                        highlightWidth = 0.8.dp, shadow = 12.dp,
                        fallback = (if (ps.dark) Color(0xFF1C1C1E) else Color.White).copy(alpha = 0.96f),
                    ),
                )
            )
        } else {
            Box(Modifier.matchParentSize().clip(containerShape).background(ps.tabBrush).border(1.dp, ps.tabBorder, containerShape))
        }
        BoxWithConstraints(Modifier.fillMaxSize().padding(4.dp)) {
            val slotPx = constraints.maxWidth / tabs.size.toFloat()
            val slotDp = with(LocalDensity.current) { slotPx.toDp() }
            val maxIdx = (tabs.size - 1).toFloat()
            LaunchedEffect(slotPx, tabs.size) {
                if (!indicator.isRunning) indicator.snapTo(index.toFloat())
            }
            val dragMod = Modifier.pointerInput(slotPx, tabs.size, index) {
                val tracker = VelocityTracker()
                fun finish(velocityPx: Float) {
                    dragging = false
                    stretch = 0f
                    val projected = (indicator.value + projectFling(velocityPx, 0.99f) / slotPx).coerceIn(0f, maxIdx)
                    val target = projected.roundToInt().coerceIn(0, tabs.lastIndex)
                    val targetKey = tabs[target].key
                    pendingTarget = target
                    state.switchTab(targetKey)
                    scope.launch {
                        indicator.animateTo(
                            target.toFloat(),
                            if (reduce) tween(140) else PsMotion.appleSpring(0.46f, 0.86f),
                            initialVelocity = if (reduce) 0f else velocityPx / slotPx,
                        )
                        if (pendingTarget == target) pendingTarget = -1
                        PsHaptics.confirm(view)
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
                                // 没按在指示器上时先跳到手指所在槽位再跟手（同 olbyine 底栏手势）
                                val onIndicator = abs(down.position.x - (indicator.value * slotPx + slotPx / 2f)) < slotPx / 2f
                                val origin = ((down.position.x - slotPx / 2f) / slotPx).coerceIn(0f, maxIdx)
                                startVal = if (onIndicator) indicator.value else origin
                                if (abs(startVal - indicator.value) > 0.001f) scope.launch { indicator.snapTo(startVal) }
                                lastSlot = startVal.roundToInt()
                                stretch = if (reduce) 0f else 0.06f
                            } else if (abs(dx) > viewConfiguration.touchSlop && abs(dy) > abs(dx)) {
                                break // 竖向手势交给列表
                            }
                        }
                        if (active) {
                            change.consume()
                            val raw = startVal + dx / slotPx
                            val clamped = rubberbandClamp(raw, 0f, maxIdx, slotPx * 0.4f)
                            scope.launch { indicator.snapTo(clamped) }
                            val near = raw.roundToInt().coerceIn(0, tabs.lastIndex)
                            if (near != lastSlot) {
                                lastSlot = near
                                if (!reduce) PsHaptics.tick(view)
                            }
                        }
                    }
                    if (active) finish(tracker.calculateVelocity().x)
                }
            }
            val indicatorMod = if (glassSource != null) {
                Modifier.glass(
                    glassSource,
                    GlassStyle(
                        cornerRadius = 18.dp, blur = 3.dp,
                        tint = ps.accent.copy(alpha = if (ps.dark) 0.24f else 0.14f),
                        saturation = 1.35f, lens = true, refractionHeight = 14.dp, refractionAmount = 16.dp,
                        dispersion = false,
                        highlight = Color.White.copy(alpha = if (ps.dark) 0.55f else 0.85f),
                        highlightWidth = 0.8.dp, shadow = 5.dp,
                        fallback = (if (ps.dark) Color(0xFF1C1C1E) else Color.White).copy(alpha = 0.95f),
                    ),
                )
            } else {
                Modifier.clip(RoundedCornerShape(18.dp)).background(ps.tabActiveBg)
            }
            Box(
                Modifier
                    .graphicsLayer {
                        translationX = indicator.value * slotPx
                        val st = stretch
                        scaleX = 1f + st
                        scaleY = 1f - st * 0.35f
                    }
                    .width(slotDp)
                    .fillMaxHeight()
                    .padding(horizontal = 2.dp)
                    .then(indicatorMod)
            )
            Row(Modifier.fillMaxSize().then(dragMod)) {
                tabs.forEach { t ->
                    val active = state.tab == t.key
                    val act by animateFloatAsState(if (active) 1f else 0f, PsMotion.bouncy(), label = "tabAct")
                    val tint by animateColorAsState(if (active) ps.accent else ps.text3, tween(PsMotion.FAST_MS, easing = PsMotion.EaseOut), label = "tabTint")
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("tab_${t.key}")
                            .pressClick(scaleDown = 0.93f) { state.switchTab(t.key) },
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
private fun BoxScope.GenDock(state: AppState, glassSource: BackdropSource?, modifier: Modifier) {
    val ps = Ps
    val dens = when (state.settings.density) { "compact" -> "精简"; "complex" -> "复杂"; else -> "标准" }
    val neg = when (state.settings.neg) { "simple" -> "精简"; "off" -> "关"; else -> "完整" }
    val pol = if (state.settings.polish == "api") "API" else "模板"
    Column(modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            OptChip("密度", dens, glassSource, Modifier.weight(1f)) { state.sheet = Sheet.GenOptions }
            OptChip("负向", neg, glassSource, Modifier.weight(1f)) { state.sheet = Sheet.GenOptions }
            OptChip("润色", pol, glassSource, Modifier.weight(1f), highlight = if (state.settings.polish == "api") ps.accent else null) { state.sheet = Sheet.GenOptions }
            OptChip("NSFW", if (state.settings.nsfwMode) "开" else "关", glassSource, Modifier.weight(1f), highlight = if (state.settings.nsfwMode) Color(0xFFFF453A) else null) { state.sheet = Sheet.GenOptions }
        }
        GenerateButton(state)
    }
}

@Composable
private fun GenerateButton(state: AppState) {
    val ps = Ps
    val shape = RoundedCornerShape(18.dp)
    // 缓慢扫过的高光（只重绘按钮自身；被弹层盖住或系统减弱动画时停下）
    val reduce = LocalReduceMotion.current
    val paused = LocalMotionPaused.current || reduce
    val sx = if (paused) 0.6f else {
        val tr = androidx.compose.animation.core.rememberInfiniteTransition(label = "genSheen")
        val v by tr.animateFloat(-0.35f, 1.35f, infiniteRepeatable(tween(2800, easing = LinearEasing), RepeatMode.Restart), label = "sx")
        v
    }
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
        if (!paused) {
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
private fun OptChip(label: String, value: String, glassSource: BackdropSource?, modifier: Modifier = Modifier, highlight: Color? = null, onClick: () -> Unit) {
    val ps = Ps
    val base = modifier
        .height(33.dp)
        .pressClick(scaleDown = 0.94f) { onClick() }
    val shaped = if (glassSource != null) {
        base.glass(
            glassSource,
            GlassStyle(
                cornerRadius = 12.dp, blur = 4.dp,
                tint = if (ps.dark) Color(0x4D1C1C1E) else Color(0x59FFFFFF),
                saturation = 1.3f, lens = true, refractionHeight = 8.dp, refractionAmount = 8.dp,
                highlight = if (ps.dark) Color.White.copy(alpha = 0.42f) else Color.White.copy(alpha = 0.80f),
                highlightWidth = 0.65.dp, shadow = 4.dp,
                fallback = ps.dockChipBg.copy(alpha = maxOf(ps.dockChipBg.alpha, 0.97f)),
            ),
        )
    } else {
        base.clip(RoundedCornerShape(12.dp)).background(ps.dockChipBg)
    }
    Row(
        modifier = shaped.padding(horizontal = 6.dp),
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
