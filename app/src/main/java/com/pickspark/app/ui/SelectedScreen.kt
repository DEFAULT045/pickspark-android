package com.pickspark.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.delay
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pickspark.app.AppState
import com.pickspark.app.Sheet
import com.pickspark.app.core.SelTag
import com.pickspark.app.core.displayName
import java.math.BigDecimal
import java.math.RoundingMode

fun fmtW(w: Double): String = BigDecimal(w).setScale(1, RoundingMode.HALF_UP).toPlainString()

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SelectedScreen(state: AppState) {
    val ps = Ps
    val nav = WindowNavInset()
    val count = state.global.size + state.chars.sumOf { it.tags.size }
    val scroll = rememberScrollState()
    Column(
        Modifier.fillMaxSize().verticalScroll(scroll).padding(start = 16.dp, end = 16.dp, bottom = nav + 206.dp)
    ) {
        if (count == 0 && state.chars.isEmpty() && state.selectedLoras().isEmpty()) {
            Text("02 / COMPOSE", color = ps.text3, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, modifier = Modifier.padding(top = 14.dp, bottom = 10.dp))
            Column(
                Modifier.fillMaxWidth().psCard(20.dp).padding(horizontal = 22.dp, vertical = 34.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(60.dp).clip(RoundedCornerShape(18.dp)).background(ps.accentSoft), contentAlignment = Alignment.Center) {
                    Text("选", color = ps.accent, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                }
                Spacer(Modifier.height(14.dp))
                Text("还没选任何东西", color = ps.text, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(6.dp))
                Text("去词库挑标签或角色，也可以新建一个自定义角色；选好后回到这里生成提示词。", color = ps.text2, fontSize = 13.sp, lineHeight = 21.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                PsBtn("去词库挑标签 →", kind = BtnKind.Primary, modifier = Modifier.fillMaxWidth()) { state.switchTab("library") }
                Spacer(Modifier.height(10.dp))
                PsBtn("＋ 新建自定义角色", kind = BtnKind.Ghost, size = 1) { state.openNewRole() }
            }
            return@Column
        }
        // 概览
        val conflicts = state.detectConflicts()
        Text("02 / COMPOSE", color = ps.text3, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
        Row(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("$count", color = ps.text, fontSize = 42.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp)
            Spacer(Modifier.width(8.dp))
            Text("已选\n条目", color = ps.text3, fontSize = 11.sp, lineHeight = 14.sp)
            Spacer(Modifier.width(12.dp))
            Text("待生成", color = ps.text, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
            val ok = conflicts.isEmpty()
            Text(
                if (ok) "无冲突" else "冲突 ${conflicts.size}",
                color = if (ok) (if (ps.dark) Color(0xFF4CD964) else Color(0xFF248A3D)) else (if (ps.dark) Color(0xFFFFB340) else Color(0xFFC25E00)),
                fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(RoundedCornerShape(20.dp))
                    .background(if (ok) Color(0x2434C759) else Color(0x28FF9500)).padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${state.global.size} 全局标签 · ${state.chars.size} 角色框", color = ps.text3, fontSize = 12.sp, modifier = Modifier.weight(1f))
            Text(
                "清空全部", color = Color(0xFFFF3B30), fontSize = 13.sp, fontWeight = FontWeight.Medium,
                modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                    state.openConfirm("清空全部已选？", "会移除所有角色框和全局标签，此操作不可撤销。") {
                        state.clearAllSel()
                        state.toast("已清空全部已选")
                    }
                }.padding(4.dp),
            )
        }
        AnimatedVisibility(
            visible = conflicts.isNotEmpty(),
            enter = expandVertically(tween(220, easing = PsMotion.EaseOut)) + fadeIn(tween(180)),
            exit = shrinkVertically(tween(180, easing = PsMotion.EaseInOut)) + fadeOut(tween(120)),
        ) {
            Row(
                Modifier.padding(bottom = 10.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0x24FF9500)).padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Text("!", color = if (ps.dark) Color(0xFFB340) else Color(0xFFFFB340), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                Text("检测到可能冲突：${conflicts.joinToString("；")}", color = if (ps.dark) Color(0xFFFFB340) else Color(0xFFB25000), fontSize = 12.5.sp, lineHeight = 19.sp)
            }
        }
        // 已选 LoRA / Lora 组合（生成时触发词会放在提示词最前面）
        val selLoras = state.selectedLoras()
        val activeCombo = state.activeLoraCombo()
        if (selLoras.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (activeCombo != null) "已选 Lora 组合" else "已选 LoRA", color = ps.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(7.dp))
                Text(
                    "${selLoras.size}",
                    color = ps.text3, fontSize = 11.5.sp,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(ps.fill).padding(horizontal = 7.dp, vertical = 1.dp),
                )
                Spacer(Modifier.weight(1f))
                Text("触发词生成时置顶", color = ps.text3, fontSize = 11.5.sp)
            }
            if (activeCombo != null) {
                // 组合整体展示为一个卡片；取消组合后才可以重新单选 LoRA 或其他组合
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 9.dp).psCard(16.dp).padding(horizontal = 12.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(30.dp).clip(CircleShape).background(Color(0x2434C759)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Check, null, tint = Color(0xFF34C759), modifier = Modifier.size(17.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(activeCombo.name, color = ps.text, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "组合内 ${selLoras.size} 个 LoRA：${selLoras.joinToString("、") { it.displayName }}",
                            color = ps.accentDeep, fontSize = 11.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                        Text(
                            "生成时包含组合内全部触发词",
                            color = ps.text3, fontSize = 11.sp, modifier = Modifier.padding(top = 1.dp),
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Box(
                        Modifier.size(28.dp).clip(CircleShape).background(ps.fill)
                            .pressClick(scaleDown = 0.88f) { state.toggleLoraComboSelected(activeCombo.id) }
                            .semantics { contentDescription = "取消选择 Lora 组合：${activeCombo.name}" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Close, null, tint = ps.text2, modifier = Modifier.size(15.dp))
                    }
                }
            } else selLoras.forEach { item ->
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 9.dp).psCard(16.dp).padding(horizontal = 12.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(30.dp).clip(CircleShape).background(Color(0x2434C759)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Check, null, tint = Color(0xFF34C759), modifier = Modifier.size(17.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(item.displayName, color = ps.text, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            if (item.trigger.isEmpty()) "未设置触发词 · 生成时跳过" else "触发词：${item.trigger}",
                            color = if (item.trigger.isEmpty()) ps.text3 else ps.accentDeep,
                            fontSize = 11.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Box(
                        Modifier.size(28.dp).clip(CircleShape).background(ps.fill)
                            .pressClick(scaleDown = 0.88f) { state.toggleLoraSelected(item.uri) }
                            .semantics { contentDescription = "取消选择 LoRA：${item.displayName}" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Close, null, tint = ps.text2, modifier = Modifier.size(15.dp))
                    }
                }
            }
        }
        // 角色卡
        val reduceMotion = LocalReduceMotion.current
        state.chars.forEachIndexed { i, c ->
            val libEntry = state.lib.firstOrNull { it.cat == "角色" && (it.zh == c.name || (c.en.isNotEmpty() && it.en == c.en)) }
            val sub = libEntry?.sub ?: ""
            val enter = remember(c.name) { Animatable(0f) }
            LaunchedEffect(c.name) {
                if (reduceMotion) { enter.snapTo(1f); return@LaunchedEffect }
                if (i < 8) delay(i * 40L)
                enter.animateTo(1f, tween(PsMotion.ENTER_MS, easing = PsMotion.EaseOut))
            }
            Column(
                Modifier.fillMaxWidth().padding(bottom = 12.dp)
                    .graphicsLayer { alpha = enter.value; translationY = (1f - enter.value) * 22f }
                    .psCard(18.dp).padding(horizontal = 14.dp, vertical = 13.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(String.format("%02d", i + 1), color = ps.text3, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(22.dp))
                    Column(Modifier.weight(1f)) {
                        Text(c.name, color = ps.text, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val subTxt = listOf(c.en, sub).filter { it.isNotEmpty() }.joinToString(" · ").ifEmpty { "自定义角色" }
                        Text(subTxt, color = ps.text3, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                    }
                    PsBtn("外观", kind = BtnKind.Fill, size = 2, icon = Icons.Rounded.Edit) { state.openEditChar(i) }
                    Spacer(Modifier.width(6.dp))
                    Box(
                        Modifier.size(30.dp).clip(CircleShape).background(ps.fill)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { state.removeChar(i) },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.Close, null, tint = ps.text2, modifier = Modifier.size(17.dp)) }
                }
                // 外观
                val app = c.app
                if (app != null && app.hasText()) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf("发" to app.hair, "眼" to app.eyes, "衣" to app.outfit, "体" to app.body, "胸" to app.chest).forEach { (lb, v) ->
                            if (v.isNotEmpty()) {
                                Row(Modifier.clip(RoundedCornerShape(8.dp)).background(ps.fill).padding(horizontal = 8.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(lb, color = ps.text, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.width(3.dp))
                                    Text(v, color = ps.text2, fontSize = 11.5.sp)
                                }
                            }
                        }
                    }
                } else {
                    Text("未设置外观，可点「外观」补全", color = ps.text3, fontSize = 11.5.sp, modifier = Modifier.padding(top = 10.dp, bottom = 8.dp))
                }
                // 描述
                Box(
                    Modifier.fillMaxWidth().padding(bottom = 9.dp).clip(RoundedCornerShape(12.dp)).background(ps.fill).padding(horizontal = 11.dp, vertical = 9.dp)
                ) {
                    if (c.desc.isEmpty()) Text("补充动作、表情、场景…（写进 MOSS 与角色描述）", color = ps.text3, fontSize = 13.5.sp)
                    BasicTextField(
                        value = c.desc,
                        onValueChange = { state.updateCharDesc(i, it) },
                        textStyle = TextStyle(color = ps.text, fontSize = 13.5.sp, lineHeight = 21.sp),
                        cursorBrush = SolidColor(ps.accent),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    c.tags.forEachIndexed { j, t ->
                        Row(
                            Modifier.clip(RoundedCornerShape(10.dp)).background(ps.accentSoft)
                                .pressClick(scaleDown = 0.94f) { state.sheet = Sheet.Weight("c", i, j) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(t.zh.ifEmpty { t.en }, color = ps.accentDeep, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                            Spacer(Modifier.width(5.dp))
                            Text(fmtW(t.w), color = ps.accentDeep.copy(alpha = 0.65f), fontSize = 10.sp)
                        }
                    }
                    Row(
                        Modifier.height(32.dp).clip(RoundedCornerShape(16.dp))
                            .pressClick(scaleDown = 0.94f) { state.sheet = Sheet.Picker(charIdx = i) }
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Add, null, tint = ps.text2, modifier = Modifier.size(15.dp))
                        Text("专属标签", color = ps.text2, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
        if (state.chars.isNotEmpty()) {
            Box(
                Modifier.fillMaxWidth().padding(top = 2.dp).height(42.dp).clip(RoundedCornerShape(14.dp))
                    .pressClick(scaleDown = 0.97f) { state.sheet = Sheet.Picker(roleMode = true) },
                contentAlignment = Alignment.Center,
            ) {
                Text("＋ 添加角色框", color = ps.text2, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
        // 全局标签
        Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("全局标签", color = ps.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(7.dp))
            Text("${state.global.size}", color = ps.text3, fontSize = 11.5.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(ps.fill).padding(horizontal = 7.dp, vertical = 1.dp))
            Spacer(Modifier.weight(1f))
            if (state.global.isNotEmpty()) {
                Text("清空", color = Color(0xFFFF3B30), fontSize = 13.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { state.clearGlobal() }.padding(4.dp))
            }
        }
        if (state.global.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                state.global.forEachIndexed { j, t -> GlobalChip(state, t, j) }
            }
        } else {
            Column(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(14.dp)).background(ps.fill.copy(alpha = 0.5f)).padding(14.dp)) {
                Text("全局标签还是空的", color = ps.text2, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                Text("点词库里的标签就会出现在这里，也可以给角色单独加标签", color = ps.text3, fontSize = 12.5.sp, lineHeight = 19.sp)
            }
        }
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PsBtn("＋ 去词库加标签", kind = BtnKind.Ghost, size = 1) { state.switchTab("library") }
            if (state.chars.isEmpty()) PsBtn("新建自定义角色", kind = BtnKind.Ghost, size = 1) { state.openNewRole() }
        }
    }
}

@Composable
private fun GlobalChip(state: AppState, t: SelTag, j: Int) {
    val ps = Ps
    Row(
        Modifier
            .height(36.dp)
            .psCard(12.dp)
            .padding(start = 12.dp, end = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.pressClick(scaleDown = 0.95f) { state.sheet = Sheet.Weight("g", j) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(t.zh.ifEmpty { t.en }, color = ps.text, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            Spacer(Modifier.width(6.dp))
            val one = kotlin.math.abs(t.w - 1.0) < 0.01
            Text(if (one) "★" else fmtW(t.w), color = if (one) Color(0xFFFF9F0A) else ps.text3, fontSize = 10.5.sp,
                modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(ps.fill).padding(horizontal = 5.dp, vertical = 2.dp))
        }
        Spacer(Modifier.width(4.dp))
        Box(
            Modifier.size(24.dp).clip(RoundedCornerShape(8.dp)).background(ps.fill)
                .pressClick(scaleDown = 0.88f) { state.removeGlobal(j) },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.Close, null, tint = ps.text2, modifier = Modifier.size(14.dp)) }
    }
}
