package com.pickspark.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pickspark.app.AppState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * 顶部栏下拉拉出的全屏功能面板：只放「设置」和「词库」两个入口。
 * - 拖动阶段：进度直接映射到位移 / 圆角 / 遮罩，读取放在图层阶段，拖动不触发整页重组；
 * - 松手达阈值：欠阻尼弹簧带轻微过冲落位，标题与入口依次错峰淡入上移；
 * - 未达阈值：从当前位置弹回，而不是瞬间消失；
 * - 关闭：轻快收回。
 */
@Composable
fun FunctionPanel(state: AppState) {
    val ps = Ps
    val reduce = LocalReduceMotion.current
    var visible by remember { mutableStateOf(false) }
    val progress = remember { Animatable(0f) }
    val intro = remember { Animatable(0f) }

    LaunchedEffect(state.functionOpen) {
        if (state.functionOpen) {
            visible = true
            val start = state.functionPull.coerceIn(0f, 1f)
            state.functionPull = 0f
            state.functionDragging = false
            if (reduce) {
                progress.snapTo(1f)
                intro.snapTo(1f)
            } else {
                progress.snapTo(maxOf(progress.value, start).coerceIn(0f, 1f))
                intro.snapTo(0f)
                launch {
                    delay(80)
                    intro.animateTo(1f, tween(460, easing = PsMotion.EaseOut))
                }
                // 比原先更慢、带轻微过冲的弹簧，落位有回弹感
                progress.animateTo(1f, PsMotion.appleSpring(response = 0.62f, damping = 0.72f))
            }
        } else if (visible) {
            if (reduce) {
                progress.snapTo(0f)
                intro.snapTo(0f)
                visible = false
            } else {
                launch { intro.animateTo(0f, tween(110, easing = PsMotion.EaseInOut)) }
                progress.animateTo(0f, tween(280, easing = PsMotion.DrawerEase))
                visible = false
            }
        }
    }

    // 下拉未达阈值松手：从当前进度弹回 0（effect 须在提前 return 之前注册）
    LaunchedEffect(state.functionCancelSeq) {
        val seq = state.functionCancelSeq
        if (seq == 0) return@LaunchedEffect
        val from = state.functionPull.coerceIn(0f, 1f)
        if (from <= 0f) {
            visible = false
            return@LaunchedEffect
        }
        visible = true
        progress.snapTo(from)
        state.functionPull = 0f
        if (reduce) progress.snapTo(0f)
        else progress.animateTo(0f, PsMotion.appleSpring(response = 0.34f, damping = 0.82f))
        visible = false
    }

    if (!visible && !state.functionOpen && !state.functionDragging) return

    // 仅在组合阶段决定读动画还是拖动进度；实际数值在 graphicsLayer 中读取，拖动过程零重组
    val animated = state.functionOpen || visible
    fun readQ(): Float = if (animated) progress.value else state.functionPull.coerceIn(0f, 1f)

    // 错峰显现：0..1，stagger 越大越晚出现；在图层阶段调用，不触发重组
    val reveal: (Float) -> Float = { stagger ->
        val s = stagger.coerceIn(0f, 0.9f)
        val raw = ((intro.value - s) / (1f - s)).coerceIn(0f, 1f)
        raw * raw * (3f - 2f * raw)
    }

    BackHandler(enabled = state.functionOpen) { state.closeFunctionPanel() }

    Box(Modifier.fillMaxSize().testTag("function_panel_root")) {
        // 遮罩：随面板进度淡入，点空白关闭
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = (if (ps.dark) 0.56f else 0.34f) * readQ().coerceIn(0f, 1f) }
                .background(Color.Black)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                    if (state.functionOpen) state.closeFunctionPanel()
                }
        )
        // 全屏面板：从顶部下滑进入 / 上滑退出，带轻微缩放与圆角，像一张从顶部落下的卡片
        Column(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val q = readQ()
                    val c = q.coerceIn(0f, 1f)
                    // 位移：完全由手指/弹簧进度驱动；过冲只体现在缩放上，避免顶部露缝
                    translationY = -(1f - c) * size.height
                    val s = 0.93f + 0.07f * q.coerceIn(0f, 1.015f)
                    scaleX = s
                    scaleY = s
                    transformOrigin = TransformOrigin(0.5f, 0f)
                    // 1:1 跟手时前几十 dp 就要看得见面板，透明度快速到位
                    alpha = (c * 10f).coerceIn(0f, 1f)
                    if (c < 1f) {
                        val corner = 30f * (1f - c)
                        shape = RoundedCornerShape(topStart = corner.dp, topEnd = corner.dp)
                        clip = true
                    }
                }
                .background(ps.sheetBg)
                .statusBarsPadding()
                .navigationBarsPadding()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(horizontal = 20.dp)
                .testTag("function_panel"),
        ) {
            // 顶部把手 + 关闭
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
                    .graphicsLayer {
                        val a = reveal(0f)
                        alpha = a
                        translationY = (1f - a) * 10.dp.toPx()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.width(38.dp).height(5.dp).clip(RoundedCornerShape(3.dp)).background(ps.text3.copy(alpha = 0.4f)))
                Box(
                    Modifier
                        .align(Alignment.CenterEnd)
                        .size(34.dp)
                        .pressClick(scaleDown = 0.9f) { state.closeFunctionPanel() }
                        .clip(CircleShape)
                        .background(ps.fill)
                        .semantics { contentDescription = "关闭功能面板" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Close, null, tint = ps.text2, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(Modifier.height(18.dp))
            Column(
                Modifier.graphicsLayer {
                    val a = reveal(0.06f)
                    alpha = a
                    translationY = (1f - a) * 14.dp.toPx()
                }
            ) {
                Text("功能", color = ps.text3, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                Spacer(Modifier.height(4.dp))
                Text("选择要打开的功能", color = ps.text, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.4).sp)
                Text(
                    "顶部栏向下拉可随时唤出，返回手势或右上角关闭。",
                    color = ps.text3, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 4.dp),
                )
            }
            Spacer(Modifier.height(20.dp))
            FunctionTile(
                icon = Icons.Rounded.Settings,
                tint = Color(0xFF8E8E93),
                title = "设置",
                desc = "外观与动效、提示词与模型、标签与内容、应用与更新",
                tag = "fn_settings",
                reveal = reveal,
                stagger = 0.24f,
            ) { state.openSettingsFull() }
            Spacer(Modifier.height(12.dp))
            FunctionTile(
                icon = Icons.Rounded.GridView,
                tint = Color(0xFF007AFF),
                title = "词库",
                desc = "回到词库首页，搜索与挑选标签",
                tag = "fn_library",
                reveal = reveal,
                stagger = 0.40f,
            ) { state.openLibraryFromPanel() }
        }
    }
}

@Composable
private fun FunctionTile(
    icon: ImageVector,
    tint: Color,
    title: String,
    desc: String,
    tag: String,
    reveal: (Float) -> Float,
    stagger: Float,
    onClick: () -> Unit,
) {
    val ps = Ps
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                val a = reveal(stagger)
                alpha = a
                translationY = (1f - a) * 18.dp.toPx()
                // 落位时从略小回弹到 1，增加一点灵动感
                val s = 0.97f + 0.03f * a
                scaleX = s
                scaleY = s
            }
            .shadow(6.dp, shape, clip = false, ambientColor = Color.Black.copy(alpha = 0.10f), spotColor = Color.Black.copy(alpha = 0.12f))
            .clip(shape)
            .background(ps.cardSolid)
            .border(0.6.dp, ps.sep, shape)
            .pressClick(scaleDown = 0.975f) { onClick() }
            .testTag(tag)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(tint.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = ps.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Text(desc, color = ps.text3, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 2.dp))
        }
        Spacer(Modifier.width(8.dp))
        Icon(Icons.Rounded.ChevronRight, null, tint = ps.text3, modifier = Modifier.size(20.dp))
    }
}

/** 全屏设置界面：内容与原设置弹层一致（外观、提示词、标签、应用与更新），全屏展示并保留推入 / 返回转场 */
@Composable
fun FullSettingsScreen(state: AppState) {
    val ps = Ps
    val reduce = LocalReduceMotion.current
    val page = state.settingsPage
    val hasBg = state.appearance.bg.isNotEmpty()

    BackHandler {
        if (page != "root") state.settingsPage = "root" else state.closeSettingsFull()
    }
    val appear = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) { if (!reduce) appear.animateTo(1f, tween(260, easing = PsMotion.EaseOut)) }

    Box(
        Modifier
            .fillMaxSize()
            .background(ps.bgSolid.copy(alpha = if (hasBg) 0.80f else 0.96f))
            .graphicsLayer { alpha = appear.value }
            .statusBarsPadding()
    ) {
        CompositionLocalProvider(LocalFullPanel provides true) {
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
                contentAlignment = Alignment.TopCenter,
                label = "fullSettingsPage",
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
    }
}
