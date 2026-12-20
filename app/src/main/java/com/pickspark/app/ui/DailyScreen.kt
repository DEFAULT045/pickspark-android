package com.pickspark.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import coil.request.ImageRequest
import kotlinx.coroutines.delay as kdelay
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.pickspark.app.AppState
import com.pickspark.app.core.Daily
import com.pickspark.app.core.DailyItem

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DailyScreen(state: AppState) {
    val ps = Ps
    val nav = WindowNavInset()
    val d = state.daily
    val today = Daily.todayKey()
    val scroll = rememberScrollState()
    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(start = 16.dp, end = 16.dp, bottom = nav + 112.dp)) {
        Column(Modifier.padding(top = 14.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("每日一图", color = ps.text, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp)
                if (d.item != null && d.period.isNotEmpty()) {
                    Spacer(Modifier.width(8.dp))
                    Text(Daily.periodLabel(d.period), color = ps.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(ps.accentSoft).padding(horizontal = 8.dp, vertical = 2.dp))
                }
            }
            Text("${Daily.dateLabel(today)} · 按常用模型挑选：${state.selectedModels().joinToString(" / ") { state.modelShortName(it) }}", color = ps.text2, fontSize = 13.sp, modifier = Modifier.padding(top = 5.dp))
        }
        AnimatedContent(
            targetState = d.item,
            transitionSpec = {
                (fadeIn(tween(240, easing = PsMotion.EaseOut)) + slideInHorizontally(tween(280, easing = PsMotion.EaseOut)) { it / 6 }) togetherWith
                    (fadeOut(tween(160, easing = PsMotion.EaseInOut)) + slideOutHorizontally(tween(200, easing = PsMotion.EaseInOut)) { -it / 8 })
            },
            label = "dailyCard",
        ) { item ->
            when {
                d.loading && item == null -> DailySkeleton()
                d.error.isNotEmpty() && item == null -> DailyError(state, d.error)
                item != null -> DailyCard(state, item)
                else -> DailyEmpty(state)
            }
        }
    }
}

@Composable
private fun ShimmerBox(modifier: Modifier = Modifier) {
    val ps = Ps
    val paused = LocalMotionPaused.current || LocalReduceMotion.current
    val x = if (paused) 0.5f else {
        val tr = rememberInfiniteTransition(label = "sh")
        val v by tr.animateFloat(-0.4f, 1.4f, infiniteRepeatable(tween(1300, easing = LinearEasing)), label = "x")
        v
    }
    val base = ps.fillStrong.copy(alpha = 0.32f)
    val hi = ps.fillStrong.copy(alpha = 0.82f)
    // x 在绘制阶段读取：只触发重绘，不触发重组
    Box(
        modifier.drawBehind {
            val cx = x * size.width
            drawRect(
                Brush.linearGradient(
                    colors = listOf(base, hi, base),
                    start = Offset(cx - size.width * 0.28f, 0f),
                    end = Offset(cx + size.width * 0.28f, 0f),
                )
            )
        }
    )
}

@Composable
private fun DailySkeleton() {
    val ps = Ps
    Column(Modifier.fillMaxWidth().psCard(22.dp).clip(RoundedCornerShape(22.dp))) {
        ShimmerBox(Modifier.fillMaxWidth().aspectRatio(4f / 5f))
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            ShimmerBox(Modifier.fillMaxWidth(0.6f).height(12.dp).clip(RoundedCornerShape(6.dp)))
            Spacer(Modifier.height(9.dp))
            ShimmerBox(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)))
            Spacer(Modifier.height(9.dp))
            ShimmerBox(Modifier.fillMaxWidth(0.8f).height(12.dp).clip(RoundedCornerShape(6.dp)))
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Refresh, null, tint = ps.text2, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Text("正在从 Civitai 挑选今日图片…", color = ps.text2, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun DailyError(state: AppState, err: String) {
    val ps = Ps
    Column(Modifier.fillMaxWidth().psCard(20.dp).padding(horizontal = 22.dp, vertical = 34.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(64.dp).clip(RoundedCornerShape(20.dp)).background(ps.accentSoft), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.ErrorOutline, null, tint = ps.accent, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(14.dp))
        Text("今日图片没挑到", color = ps.text, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(6.dp))
        Text(err, color = ps.text2, fontSize = 13.sp, lineHeight = 20.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        PsBtn("重新加载", kind = BtnKind.Primary, icon = Icons.Rounded.Refresh) { state.loadDaily(force = true) }
    }
}

@Composable
private fun DailyEmpty(state: AppState) {
    val ps = Ps
    Column(Modifier.fillMaxWidth().psCard(20.dp).padding(horizontal = 22.dp, vertical = 34.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(64.dp).clip(RoundedCornerShape(20.dp)).background(ps.accentSoft), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Image, null, tint = ps.accent, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(14.dp))
        Text("每日一图", color = ps.text, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(6.dp))
        Text("每天从 Civitai 按你的常用模型挑一张带提示词的图片。点下面的按钮加载今日图片。", color = ps.text2, fontSize = 13.sp, lineHeight = 20.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        PsBtn("加载今日图片", kind = BtnKind.Primary, icon = Icons.Rounded.Refresh) { state.loadDaily(force = true) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DailyCard(state: AppState, it: DailyItem) {
    val ps = Ps
    var failed by remember(it.id) { mutableStateOf(false) }
    var loaded by remember(it.id) { mutableStateOf(false) }
    val fade by androidx.compose.animation.core.animateFloatAsState(if (loaded) 1f else 0f, tween(320, easing = PsMotion.EaseOut), label = "dailyImg")
    val ctx = LocalContext.current
    Column(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().psCard(22.dp).clip(RoundedCornerShape(22.dp))) {
            Box(Modifier.fillMaxWidth().background(Color(0x14000000)).heightIn(min = 120.dp), contentAlignment = Alignment.Center) {
                AsyncImage(
                    model = ImageRequest.Builder(ctx).data(it.imageUrl).size(1080).crossfade(false).build(),
                    contentDescription = "每日一图",
                    contentScale = ContentScale.Fit,
                    onSuccess = { loaded = true },
                    onError = { failed = true },
                    modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp).graphicsLayer {
                        alpha = fade
                        val s = 0.965f + 0.035f * fade
                        scaleX = s; scaleY = s
                    },
                )
                if (failed) {
                    Text("图片加载失败 · 点「换一张」试试", color = ps.text3, fontSize = 12.5.sp, modifier = Modifier.padding(18.dp))
                }
                if (it.model.isNotEmpty()) {
                    Text(
                        it.model, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.align(Alignment.BottomStart).padding(10.dp)
                            .clip(RoundedCornerShape(999.dp)).background(Color(0x85000000)).padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
            Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 10.dp)) {
                    val author = if (it.author.isNotEmpty()) "@${it.author}" else "Civitai"
                    Text(author, color = ps.text3, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                    if (it.likes != null) {
                        Text("  ·  ", color = ps.text3.copy(alpha = 0.5f), fontSize = 11.5.sp)
                        Text("♥ ${state.fmtInt(it.likes.toInt())}", color = ps.text3, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                    }
                    if (it.size.isNotEmpty()) {
                        Text("  ·  ", color = ps.text3.copy(alpha = 0.5f), fontSize = 11.5.sp)
                        Text(it.size, color = ps.text3, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                    }
                }
                PromptBox(state, "提示词", it.prompt, false, "prompt")
                if (it.negativePrompt.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    PromptBox(state, "负向提示词", it.negativePrompt, true, "neg")
                }
                val chips = buildList {
                    if (it.model.isNotEmpty()) add("模型" to it.model)
                    if (it.steps.isNotEmpty()) add("Steps" to it.steps)
                    if (it.cfg.isNotEmpty()) add("CFG" to it.cfg)
                    if (it.seed.isNotEmpty()) add("Seed" to it.seed)
                    if (it.sampler.isNotEmpty()) add("采样" to it.sampler)
                    if (it.size.isNotEmpty()) add("尺寸" to it.size)
                }
                if (chips.isNotEmpty()) {
                    FlowRow(Modifier.padding(top = 8.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        chips.forEach { (k, v) ->
                            Row(Modifier.clip(RoundedCornerShape(8.dp)).background(ps.fill).padding(horizontal = 8.dp, vertical = 4.dp)) {
                                Text(k, color = ps.text3, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.width(4.dp))
                                Text(v, color = ps.text2, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PsBtn("换一张", kind = BtnKind.Primary, size = 1, icon = Icons.Rounded.Refresh, modifier = Modifier.weight(1f)) { state.refreshDaily() }
                    PsBtn("复制全部", size = 1, icon = Icons.Rounded.ContentCopy, modifier = Modifier.weight(1f)) { state.copyDaily("all") }
                    PsBtn("原帖", size = 1, modifier = Modifier.weight(1f)) { state.openUrl(it.pageUrl) }
                }
            }
        }
        Column(Modifier.fillMaxWidth().padding(top = 12.dp, start = 6.dp, end = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                state.daily.notice.ifEmpty { "每天 0 点自动更新 · 点「换一张」切换候选图 · 图片来自 Civitai 公开接口" },
                color = ps.text3, fontSize = 11.5.sp, lineHeight = 18.sp, textAlign = TextAlign.Center,
            )
            if (state.settings.civitaiKey.trim().isEmpty()) {
                Text("想获得更大候选池？可在设置里填写 Civitai API 密钥。", color = ps.accent.copy(alpha = 0.85f), fontSize = 11.5.sp, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun PromptBox(state: AppState, label: String, text: String, negative: Boolean, kind: String) {
    val ps = Ps
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (negative) ps.badgeBg else ps.fill).padding(horizontal = 12.dp, vertical = 10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = if (negative) ps.negative else ps.text3, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Row(
                Modifier.clip(RoundedCornerShape(8.dp)).background(ps.accentSoft)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { state.copyDaily(kind) }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.ContentCopy, null, tint = ps.accent, modifier = Modifier.size(12.dp))
                Spacer(Modifier.width(3.dp))
                Text("复制", color = ps.accent, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Text(text, color = if (negative) ps.text2 else ps.text, fontSize = if (negative) 12.5.sp else 13.sp, lineHeight = 21.sp, modifier = Modifier.padding(top = 5.dp))
    }
}
