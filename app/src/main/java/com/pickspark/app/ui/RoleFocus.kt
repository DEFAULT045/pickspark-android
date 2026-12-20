package com.pickspark.app.ui

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pickspark.app.AppState
import com.pickspark.app.RoleFocus
import com.pickspark.app.core.SelTag
import com.pickspark.app.roleTagKey
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 词库角色行长按 1 秒后展开的沉浸面板：
 *  - 主界面整体虚化（Android 12+ 实时模糊，低版本叠加深色遮罩）
 *  - 被按住的那一条从原位置弹簧上浮到屏幕上部（带挤压拉伸与回弹落脚）
 *  - 下方列出该角色生成时会自动补全的外观标签（中文 + 英文）：已有角色框时点选加入/移出角色框，
 *    未入框时点选直接加入/移出全局已选（不创建角色框）；都不弹选色面板
 *  - 点击任意模糊处 / 返回键：卡片沿原路回到原点，随后取消虚化
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoleFocusOverlay(state: AppState, focus: RoleFocus) {
    val ps = Ps
    val reduce = LocalReduceMotion.current
    val dn = LocalDensity.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val topInset = WindowTopInset()
    val navInset = WindowNavInset()

    val frame = state.chars.firstOrNull { it.name == focus.zh }
    // 已有角色框：以框内已有标签为初始状态；未入框：以全局已选为初始状态
    var selected by remember(focus) {
        mutableStateOf(
            if (frame != null) frame.tags.map { roleTagKey(it) }.toSet()
            else state.global.map { roleTagKey(it) }.toSet()
        )
    }
    val t = remember(focus) { Animatable(if (reduce) 1f else 0f) }
    val panel = remember(focus) { Animatable(0f) }
    var closing by remember(focus) { mutableStateOf(false) }

    LaunchedEffect(focus) {
        if (!reduce) t.animateTo(1f, PsMotion.appleSpring(0.62f, 0.64f))
    }
    LaunchedEffect(focus) {
        if (!reduce) delay(110)
        panel.animateTo(1f, tween(if (reduce) 60 else 260, easing = PsMotion.EaseOut))
    }

    fun closeOverlay(after: (() -> Unit)? = null) {
        if (closing) return
        closing = true
        scope.launch {
            panel.animateTo(0f, tween(if (reduce) 50 else 110))
            if (reduce) t.snapTo(0f) else t.animateTo(0f, tween(290, easing = PsMotion.EaseInOut))
            state.roleFocus = null
            after?.invoke()
        }
    }

    BackHandler(enabled = !closing) { closeOverlay() }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val screenW = maxWidth
        val screenH = maxHeight
        val targetLeft = 16.dp
        val targetW = screenW - 32.dp
        val targetTop = topInset + 14.dp
        val targetH = 102.dp
        val gap = 12.dp
        val panelTop = targetTop + targetH + gap
        val panelMaxH = (screenH - panelTop - navInset - 16.dp).coerceAtLeast(160.dp)

        val targetLeftPx = with(dn) { targetLeft.toPx() }
        val targetTopPx = with(dn) { targetTop.toPx() }
        val targetWPx = with(dn) { targetW.toPx() }
        val targetHPx = with(dn) { targetH.toPx() }
        val gapPx = with(dn) { gap.toPx() }
        val targetCx = targetLeftPx + targetWPx / 2f
        val targetCy = targetTopPx + targetHPx / 2f
        val originCx = focus.originLeft + focus.originW / 2f
        val originCy = focus.originTop + focus.originH / 2f
        val sxBase = if (targetWPx > 0f) focus.originW / targetWPx else 1f
        val syBase = if (targetHPx > 0f) focus.originH / targetHPx else 1f

        // 背景遮罩：覆盖全屏并吃掉所有触摸，点任意模糊处返回
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = t.value.coerceIn(0f, 1f) }
                .background(
                    Color.Black.copy(alpha = if (Build.VERSION.SDK_INT >= 31) (if (ps.dark) 0.26f else 0.14f) else 0.50f)
                )
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                    closeOverlay()
                }
        )

        // 上浮的角色卡片：以目标位置/尺寸排版，靠位移 + 缩放从原始行无缝长出来
        val app = remember(focus, state.dataVersion) {
            state.libByEn[focus.en]?.app ?: state.lib.firstOrNull { it.cat == "角色" && it.zh == focus.zh }?.app
        }
        val appTxt = remember(app) {
            listOfNotNull(app?.hair, app?.eyes, app?.outfit).filter { it.isNotBlank() }.joinToString(" / ")
        }
        Row(
            Modifier
                .align(Alignment.TopStart)
                .offset { IntOffset(targetLeftPx.roundToInt(), targetTopPx.roundToInt()) }
                .width(targetW)
                .height(targetH)
                .graphicsLayer {
                    val raw = t.value
                    val c = raw.coerceIn(0f, 1f)
                    val travel = if (reduce) 0f else sin((PI * c).toFloat())
                    val settle = raw - 1f
                    val syTarget = syBase + (1f - syBase) * raw
                    // 飞行中纵向拉伸、落地过冲时压扁回弹；横向反向补偿保持体积感
                    val sy = syTarget + if (reduce) 0f else (0.065f * travel - 0.11f * settle)
                    val sx = sxBase + (1f - sxBase) * raw + if (reduce) 0f else (-0.5f * (sy - syTarget))
                    translationX = (originCx - targetCx) * (1f - raw)
                    translationY = (originCy - targetCy) * (1f - raw)
                    scaleX = sx
                    scaleY = sy
                    rotationZ = if (reduce) 0f else (-2.4f * travel + 6f * settle)
                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                }
        ) {
            val cardShape = RoundedCornerShape(22.dp)
            Row(
                Modifier
                    .fillMaxSize()
                    .shadow(
                        16.dp, cardShape,
                        ambientColor = ps.accent.copy(alpha = 0.28f), spotColor = ps.accent.copy(alpha = 0.30f),
                    )
                    .clip(cardShape)
                    .background(ps.cardSolid)
                    .border(1.2.dp, ps.accent.copy(alpha = 0.42f), cardShape)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(54.dp).clip(RoundedCornerShape(17.dp)).background(ps.accentSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        focus.zh.take(1),
                        color = ps.accent, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            focus.zh, color = ps.text, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "角色", color = ps.accentDeep, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(ps.accentSoft).padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    val subLine = listOf(focus.en, focus.sub).filter { it.isNotEmpty() && it != "全部" }.joinToString(" · ")
                    if (subLine.isNotEmpty()) {
                        Text(
                            subLine, color = ps.text3, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    Text(
                        appTxt.ifEmpty { "长按已锁定 · 点空白处返回" },
                        color = ps.text3.copy(alpha = 0.85f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                }
                Spacer(Modifier.width(8.dp))
                val inFrame = frame != null
                Text(
                    if (inFrame) "已入框" else "未入框",
                    color = if (inFrame) ps.accentDeep else ps.text3,
                    fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(RoundedCornerShape(9.dp))
                        .background(if (inFrame) ps.accentSoft else ps.fill)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }

        // 下方标签面板：从卡片下方淡入上滑
        Column(
            Modifier
                .align(Alignment.TopStart)
                .offset { IntOffset(targetLeftPx.roundToInt(), (targetTopPx + targetHPx + gapPx).roundToInt()) }
                .width(targetW)
                .heightIn(max = panelMaxH)
                .graphicsLayer {
                    alpha = panel.value
                    translationY = (1f - panel.value) * 18.dp.toPx()
                }
        ) {
            val panelShape = RoundedCornerShape(22.dp)
            Column(
                Modifier
                    .fillMaxWidth()
                    .shadow(
                        14.dp, panelShape,
                        ambientColor = Color.Black.copy(alpha = 0.16f), spotColor = Color.Black.copy(alpha = 0.18f),
                    )
                    .clip(panelShape)
                    .background(ps.cardSolid.copy(alpha = if (ps.dark) 0.90f else 0.94f))
                    .border(0.7.dp, if (ps.dark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.65f), panelShape)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 13.dp)
            ) {
                val kept = focus.tags.count { roleTagKey(it) in selected }
                val inFrame = frame != null
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("此人物包含的标签", color = ps.text, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(7.dp))
                    if (focus.tags.isNotEmpty()) {
                        Text(
                            "$kept / ${focus.tags.size}",
                            color = ps.text3, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(ps.fill).padding(horizontal = 7.dp, vertical = 1.dp),
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    if (focus.tags.isNotEmpty()) {
                        Text(
                            if (inFrame) "点选加入角色框" else "点选加入全局已选",
                            color = ps.text3, fontSize = 10.5.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (focus.tags.isEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text("该角色没有可推导的外观标签", color = ps.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        if (inFrame) "到「已选」页该角色的卡片下点「＋ 专属标签」手动添加；添加后长按它就能在这里快速开关。"
                        else "可以双击角色把它加入已选，再到「已选」页的卡片下点「＋ 专属标签」手动添加。",
                        color = ps.text2, fontSize = 12.5.sp, lineHeight = 19.sp,
                    )
                } else {
                    Text(
                        if (inFrame) "生成时自动带上这些外观标签；点选可固定到角色框，不弹选色。"
                        else "生成时自动带上这些外观标签；点选直接加入全局已选，不弹选色。",
                        color = ps.text3, fontSize = 11.sp, lineHeight = 16.sp,
                        modifier = Modifier.padding(top = 5.dp),
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        focus.tags.forEach { tag ->
                            val key = roleTagKey(tag)
                            RoleFocusChip(
                                tag = tag,
                                on = key in selected,
                                enabled = !closing,
                                maxWidth = targetW - 28.dp,
                            ) {
                                if (closing) return@RoleFocusChip
                                val add = key !in selected
                                selected = if (add) selected + key else selected - key
                                if (inFrame) state.toggleRoleFrameTag(focus.zh, tag, add)
                                else state.toggleGlobalTagDirect(tag, add)
                                PsHaptics.tick(view)
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (inFrame) "再点一次可从角色框移出；已选页同步更新。"
                        else "该角色未加入已选：不会创建角色框；再点一次取消。",
                        color = ps.text3, fontSize = 11.sp, lineHeight = 17.sp,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun RoleFocusChip(
    tag: SelTag,
    on: Boolean,
    enabled: Boolean,
    maxWidth: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
) {
    val ps = Ps
    val zh = tag.zh.ifEmpty { tag.en }
    val en = tag.en
    val bg by animateColorAsState(
        if (on) ps.accentSoft else ps.fill.copy(alpha = 0.62f),
        tween(PsMotion.FAST_MS, easing = PsMotion.EaseOut), label = "roleChipBg",
    )
    val border by animateColorAsState(
        if (on) ps.accent.copy(alpha = 0.55f) else ps.sepStrong.copy(alpha = 0.35f),
        tween(PsMotion.FAST_MS, easing = PsMotion.EaseOut), label = "roleChipBorder",
    )
    val fg by animateColorAsState(
        if (on) ps.accentDeep else ps.text2,
        tween(PsMotion.FAST_MS, easing = PsMotion.EaseOut), label = "roleChipFg",
    )
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier
            .widthIn(max = maxWidth)
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .pressClick(enabled = enabled, scaleDown = 0.93f, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (on) {
            Icon(Icons.Rounded.Check, null, tint = ps.accent, modifier = Modifier.size(12.dp))
            Spacer(Modifier.width(4.dp))
        }
        Column {
            Text(zh, color = fg, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (en.isNotEmpty() && en != zh && en != "全部") {
                Text(
                    en, color = fg.copy(alpha = 0.62f), fontSize = 9.5.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
