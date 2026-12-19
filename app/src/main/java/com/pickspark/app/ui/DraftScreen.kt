package com.pickspark.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pickspark.app.AppState

@Composable
fun DraftScreen(state: AppState) {
    val ps = Ps
    val nav = WindowNavInset()
    val scroll = rememberScrollState()
    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(start = 16.dp, end = 16.dp, bottom = nav + 112.dp)) {
        Text("04 / DRAFT & EXPAND", color = ps.text3, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, modifier = Modifier.padding(top = 14.dp))
        Spacer(Modifier.height(4.dp))
        Text("草稿与扩写", color = ps.text, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp)
        Text("粘贴一段中文描述：拆成标签进入已选，或交给 API 扩写成完整分镜。也可直接从草稿生成 MOSS。", color = ps.text2, fontSize = 13.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 5.dp))

        // 草稿输入
        Box(
            Modifier.fillMaxWidth().padding(top = 10.dp).psCard(16.dp).padding(horizontal = 14.dp, vertical = 13.dp)
        ) {
            if (state.draft.isEmpty()) {
                Text("例：2个角色 初音未来 洛天依\n初音未来：蓝色长双马尾，青色眼睛，穿白色连衣裙，站在窗边，微笑\n场景：教室，午后阳光斜照进来", color = ps.text3, fontSize = 14.sp, lineHeight = 23.sp)
            }
            BasicTextField(
                value = state.draft,
                onValueChange = { state.applyDraft(it) },
                textStyle = TextStyle(color = ps.text, fontSize = 14.sp, lineHeight = 23.sp),
                cursorBrush = SolidColor(ps.accent),
                modifier = Modifier.fillMaxWidth().heightIn(min = 150.dp),
            )
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PsBtn("拆成标签", kind = BtnKind.Primary, modifier = Modifier.weight(1f)) { state.parseDraftAction() }
            PsBtn("AI 扩写", kind = BtnKind.Ink, icon = Icons.Rounded.AutoAwesome, modifier = Modifier.weight(1f)) { state.expandDraftAction() }
        }
        PsBtn("用草稿生成 MOSS 草稿", modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { state.draftMossAction() }

        val pi = state.parseInfo
        var lastPi by remember { mutableStateOf<com.pickspark.app.ParseInfo?>(null) }
        if (pi != null) lastPi = pi
        AnimatedVisibility(
            visible = pi != null,
            enter = expandVertically(tween(240, easing = PsMotion.EaseOut)) + fadeIn(tween(180)),
            exit = shrinkVertically(tween(180, easing = PsMotion.EaseInOut)) + fadeOut(tween(120)),
        ) {
            val cur = lastPi ?: return@AnimatedVisibility
            Row(
                Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(ps.accentSoft).padding(horizontal = 12.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("已拆出 ${cur.chars} 个角色、${cur.tags} 个标签", color = ps.text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(cur.text, color = ps.text2, fontSize = 12.5.sp, lineHeight = 19.sp)
                }
                Spacer(Modifier.width(8.dp))
                PsBtn("去已选 →", size = 2) { state.switchTab("selected") }
            }
        }
        val exp = state.expandOut
        var lastExp by remember { mutableStateOf<com.pickspark.app.ExpandOut?>(null) }
        if (exp != null) lastExp = exp
        AnimatedVisibility(
            visible = exp != null,
            enter = expandVertically(tween(260, easing = PsMotion.EaseOut)) + fadeIn(tween(200)),
            exit = shrinkVertically(tween(180, easing = PsMotion.EaseInOut)) + fadeOut(tween(120)),
        ) {
            val cur = lastExp ?: return@AnimatedVisibility
            Column(Modifier.padding(top = 10.dp).fillMaxWidth().psCard(18.dp).padding(horizontal = 14.dp, vertical = 13.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("AI 扩写结果", color = ps.text, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text(listOf(cur.engine, if (cur.filtered > 0) "过滤 ${cur.filtered} 处" else "").filter { it.isNotEmpty() }.joinToString(" · "), color = ps.text3, fontSize = 12.sp)
                }
                Text(cur.text, color = ps.text, fontSize = 13.5.sp, lineHeight = 23.sp, modifier = Modifier.padding(top = 7.dp))
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PsBtn("填入草稿", size = 2) { state.fillDraftFromExpand() }
                    PsBtn("拆成标签", size = 2) { state.applyDraft(cur.text); state.parseDraftAction() }
                }
            }
        }

        // 历史
        Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("历史记录", color = ps.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(7.dp))
            Text("${state.hist.size} / 30", color = ps.text3, fontSize = 11.5.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(ps.fill).padding(horizontal = 7.dp, vertical = 1.dp))
            Spacer(Modifier.weight(1f))
            if (state.hist.isNotEmpty()) {
                Text("清空", color = Color(0xFFFF3B30), fontSize = 13.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        state.openConfirm("清空历史记录", "最近 30 条 AI 扩写记录会全部删除。") {
                            state.clearHist(); state.toast("已清空历史")
                        }
                    }.padding(4.dp))
            }
        }
        if (state.hist.isEmpty()) {
            Column(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(14.dp)).border(1.dp, ps.sepStrong, RoundedCornerShape(14.dp)).padding(14.dp)) {
                Text("还没有扩写记录", color = ps.text2, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                Text("AI 扩写完成的结果会自动保存在这里，最多 30 条", color = ps.text3, fontSize = 12.5.sp, lineHeight = 20.sp)
            }
        } else {
            Column(Modifier.fillMaxWidth().psCard(18.dp).clip(RoundedCornerShape(18.dp))) {
                state.hist.forEachIndexed { i, h ->
                    Row(
                        Modifier.fillMaxWidth().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            state.applyDraft(h.text); state.toast("已回填到草稿")
                        }.padding(horizontal = 13.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(h.t, color = ps.text3, fontSize = 11.sp, modifier = Modifier.width(40.dp))
                        Text(h.text, color = ps.text2, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Icon(Icons.Rounded.ChevronRight, null, tint = ps.text3, modifier = Modifier.size(16.dp))
                    }
                    if (i != state.hist.lastIndex) Box(Modifier.fillMaxWidth().height(0.5.dp).background(ps.sep))
                }
            }
        }
    }
}
