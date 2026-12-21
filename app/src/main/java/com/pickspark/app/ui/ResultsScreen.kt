package com.pickspark.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Send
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pickspark.app.AppState
import com.pickspark.app.PAGE_SIZE
import com.pickspark.app.OutBlock
import kotlinx.coroutines.delay

@Composable
fun ResultsScreen(state: AppState) {
    val ps = Ps
    val reduce = LocalReduceMotion.current
    val nav = WindowNavInset()
    val rec = state.result
    if (rec == null) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            ViewTitle("结果", "在「已选」里挑好标签或角色，点击生成，这里会出现所选模型的提示词。")
            Column(Modifier.fillMaxWidth().psCard(20.dp).padding(horizontal = 22.dp, vertical = 34.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(64.dp).clip(RoundedCornerShape(20.dp)).background(ps.accentSoft), contentAlignment = Alignment.Center) {
                    Text("✦", color = ps.accent, fontSize = 28.sp)
                }
                Spacer(Modifier.size(14.dp))
                Text("还没有生成结果", color = ps.text, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.size(6.dp))
                Text("当前使用：${state.selectedModels().joinToString(" · ") { state.modelShortName(it) }}", color = ps.text2, fontSize = 13.sp)
                Spacer(Modifier.size(16.dp))
                PsBtn("去已选生成 →", kind = BtnKind.Primary) { state.switchTab("selected") }
            }
        }
        return
    }
    val res = rec.res
    val ms = state.selectedModels()
    val validFilter = if (state.resultFilter == "all" || ms.contains(state.resultFilter)) state.resultFilter else "all"
    val blocks = state.visibleResultBlocks(res).filter { validFilter == "all" || it.group == validFilter }
    var copiedKey by remember { mutableStateOf("") }
    LaunchedEffect(copiedKey) { if (copiedKey.isNotEmpty()) { delay(1600); copiedKey = "" } }
    // 提示词分页：每页固定 20 个区块
    val listState = rememberLazyListState()
    var page by remember(rec.ts, validFilter, state.settings.resultNeg) { mutableStateOf(1) }
    val totalPages = maxOf(1, (blocks.size + PAGE_SIZE - 1) / PAGE_SIZE)
    val curPage = page.coerceIn(1, totalPages)
    val baseIdx = (curPage - 1) * PAGE_SIZE
    val pageBlocks = blocks.drop(baseIdx).take(PAGE_SIZE)
    LaunchedEffect(curPage, validFilter) { if (listState.firstVisibleItemIndex > 0) listState.scrollToItem(0) }
    LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, bottom = nav + 112.dp)) {
        item(key = "head") {
            Column(Modifier.padding(top = 14.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("结果", color = ps.text, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (state.settings.resultNeg) "含负向" else "仅正向",
                                color = if (state.settings.resultNeg) ps.accent else ps.text2, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.clip(RoundedCornerShape(999.dp))
                                    .background(if (state.settings.resultNeg) ps.accentSoft else ps.fill).padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                        Text(state.resultSummary(), color = ps.text2, fontSize = 13.sp, modifier = Modifier.padding(top = 5.dp))
                        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            val note = res.note.ifEmpty { "模板拼接" }
                            val (bg, fg) = when {
                                note.contains("失败") -> Color(0x1FFF453A) to Color(0xFFFF453A)
                                note.contains("API") -> ps.accentSoft to ps.accent
                                else -> ps.fill to ps.text2
                            }
                            Text(note, color = fg, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(bg).padding(horizontal = 8.dp, vertical = 2.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(state.dateTime(rec.ts), color = ps.text2.copy(alpha = 0.72f), fontSize = 11.5.sp)
                        }
                    }
                    Column(modifier = Modifier.padding(top = 6.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PsBtn("再生成", size = 2, icon = Icons.Rounded.Refresh) { state.runGenerate(onlyMoss = rec.onlyMoss) }
                            PsBtn("复制全部", size = 2, kind = BtnKind.Primary, icon = Icons.Rounded.ContentCopy) { state.copyAllResult() }
                        }
                    }
                }
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 10.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PsChip("全部", on = validFilter == "all", mini = true) { state.resultFilter = "all" }
                    ms.forEach { k ->
                        PsChip(state.modelShortName(k), on = validFilter == k, mini = true) { state.resultFilter = k }
                    }
                }
            }
        }
        if (blocks.isEmpty()) {
            item(key = "empty") {
                Column(Modifier.fillMaxWidth().psCard(18.dp).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("这个筛选下没有内容", color = ps.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.size(4.dp))
                    Text(if (state.settings.resultNeg) "换个模型筛选看看" else "负向提示词已在设置里关闭", color = ps.text2, fontSize = 13.sp)
                }
            }
        } else {
            pageBlocks.forEachIndexed { idx, b ->
                item(key = b.key) {
                    val a = remember(rec.ts, b.key) { Animatable(0f) }
                    LaunchedEffect(rec.ts, b.key) {
                        if (reduce) { a.snapTo(1f); return@LaunchedEffect }
                        if (idx < 8) delay(idx * 45L)
                        a.animateTo(1f, tween(PsMotion.ENTER_MS, easing = PsMotion.EaseOut))
                    }
                    Box(
                        Modifier
                            .animateItem(placementSpec = PsMotion.snappy(), fadeInSpec = tween(220, easing = PsMotion.EaseOut), fadeOutSpec = tween(140, easing = PsMotion.EaseInOut))
                            .graphicsLayer { alpha = a.value; translationY = (1f - a.value) * 24f }
                    ) {
                        ResultBlock(
                            state, b, baseIdx + idx + 1,
                            copied = copiedKey == b.key,
                            onCopy = {
                                if (state.copyText(b.text)) {
                                    copiedKey = b.key
                                    state.toast("已复制：${b.title}")
                                } else state.toast("复制失败，请长按文本手动复制")
                            },
                            onSend = { state.copyAndOpenNightmare(b) },
                        )
                    }
                }
            }
            if (totalPages > 1) {
                item(key = "pager") {
                    PagerBar(page = curPage, totalPages = totalPages, totalCount = blocks.size, unit = "个提示词区块") { page = it }
                }
            }
        }
    }
}

@Composable
private fun ResultBlock(
    state: AppState,
    b: OutBlock,
    no: Int,
    copied: Boolean,
    onCopy: () -> Unit,
    onSend: () -> Unit,
) {
    val ps = Ps
    var m = Modifier.fillMaxWidth().padding(bottom = 12.dp).psCard(18.dp)
    if (b.dark) m = m.then(Modifier.border(1.dp, Color(0x2EFF453A), RoundedCornerShape(18.dp)))
    Column(m) {
        Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 12.dp, top = 13.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(String.format("%02d", no), color = ps.text3, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(7.dp))
                    Text(b.title, color = if (b.dark) ps.negative else ps.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
                if (b.sub.isNotEmpty()) Text(b.sub, color = ps.text3, fontSize = 11.5.sp, modifier = Modifier.padding(top = 3.dp))
            }
            val copyBg by animateColorAsState(if (copied) Color(0x2934C759) else ps.accentSoft, tween(180), label = "copyBg")
            Row(
                Modifier
                    .pressClick(scaleDown = 0.93f) { onCopy() }
                    .clip(RoundedCornerShape(10.dp))
                    .background(copyBg)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(if (copied) Icons.Rounded.Refresh else Icons.Rounded.ContentCopy, null, tint = if (copied) Color(0xFF248A3D) else ps.accent, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (copied) "已复制" else "复制", color = if (copied) Color(0xFF248A3D) else ps.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Text(
            b.text,
            color = if (b.dark) ps.text2 else ps.text,
            fontSize = if (b.serif) 14.sp else 13.5.sp,
            lineHeight = if (b.serif) 25.sp else 22.sp,
            fontFamily = if (b.serif) FontFamily.Serif else FontFamily.Default,
            modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 9.dp, bottom = 10.dp),
        )
        // 复制并打开 Nightmare：把提示词复制到剪贴板后直接跳到 Nightmare，粘贴即可使用
        Row(
            Modifier.fillMaxWidth().padding(start = 14.dp, end = 12.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier
                    .pressClick(scaleDown = 0.94f) { onSend() }
                    .clip(RoundedCornerShape(10.dp))
                    .background(ps.accent)
                    .testTag("send_nightmare_${b.key}")
                    .semantics { contentDescription = "复制并打开 Nightmare：${b.title}" }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Send, null, tint = Color.White, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(5.dp))
                Text("复制并打开 Nightmare", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
