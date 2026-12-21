package com.pickspark.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.animateColorAsState
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.pickspark.app.AppState
import com.pickspark.app.EntryRow
import com.pickspark.app.PAGE_SIZE
import com.pickspark.app.SERIES_KINDS
import com.pickspark.app.SeriesStat
import com.pickspark.app.core.MyTag
import com.pickspark.app.core.TagEntry
import com.pickspark.app.core.parseMyTagPrompt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.min

/** 角色行：按住 0.3 秒识别为长按，随后蓝条加速填充 0.5 秒；此前抬起算单击 */
const val ROLE_HOLD_MS = 300L
const val ROLE_FILL_MS = 500L

/** 角色行全局按压锁：同一时间只允许一行响应按住 / 单击 / 长按 */
private object RolePressLock { var owner: String? = null }

/** 等待手指抬起（2）或移动取消（1） */
private suspend fun AwaitPointerEventScope.roleUpOrCancel(down: PointerInputChange, slop: Float): Int {
    while (true) {
        val event = awaitPointerEvent()
        val c = event.changes.firstOrNull { it.id == down.id }
        if (c == null || !c.pressed) return 2
        if ((c.position - down.position).getDistance() > slop) return 1
    }
}

@Composable
fun LibraryScreen(state: AppState) {
    val ps = Ps
    val nav = WindowNavInset()
    val bottomPad = nav + 112.dp
    val counts = remember(state.dataVersion, state.settings.showNsfw, state.lib) { state.catCounts() }
    val subList = remember(state.dataVersion, state.settings.showNsfw, state.cat, state.lib) { state.subsForCat(state.cat) }
    if (state.sub != "全部" && !subList.contains(state.sub)) state.sub = "全部"
    if (state.cat != "角色") state.series = null

    val q = state.q
    val rows: List<EntryRow> = remember(state.dataVersion, state.cat, state.sub, state.q, state.settings.showNsfw, state.settings.favTop, state.favs, state.lib) {
        if (state.cat == "角色") emptyList() else state.computeList()
    }
    // 分类/搜索/作品变化时列表重新做一次交错进场；收藏不变顺序时不重播
    val epoch = "${state.dataVersion}|${state.cat}|${state.sub}|${state.q}|${state.settings.showNsfw}|${state.settings.favTop}|${state.series}"
    val played = remember { mutableSetOf<String>() }
    if (played.size > 600) played.clear()

    // 分页：非角色分类的行列表每页固定 20 行；角色目录/搜索结果共用同一页码
    val listState = rememberLazyListState()
    // 「我的」入口：除「角色 → 游戏」外，其他分类与子标签都显示，且排在子标签行第一个（保留「全部」）
    val showMyChip = !(state.cat == "角色" && state.sub == "游戏")
    val totalPages = maxOf(1, (rows.size + PAGE_SIZE - 1) / PAGE_SIZE)
    val curPage = state.page.coerceIn(1, totalPages)
    LaunchedEffect(state.page, state.cat, state.sub, state.q, state.series) {
        if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0) {
            listState.scrollToItem(0)
        }
    }

    LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = bottomPad)) {
        item(key = "head") {
            Column(Modifier.padding(horizontal = 16.dp)) {
                val ph = if (state.cat == "角色") "搜角色 / 作品名 / English" else "搜中文 / English / 分类名"
                SearchBox(value = state.q, onChange = { state.setQuery(it.trim()) }, placeholder = ph)
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val total = counts.values.sum()
                    com.pickspark.app.CATS.forEach { c ->
                        val n = if (c == "全部") total else (counts[c] ?: 0)
                        if (n == 0 && c != "全部") return@forEach
                        PsChip(text = if (c == "自定义") "其他" else c, on = state.cat == c, suffix = state.fmtInt(n)) {
                            state.chooseCat(c)
                            state.setQuery("")
                            state.series = null
                        }
                    }
                }
                if (subList.size > 1 || showMyChip) {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (showMyChip) {
                            PsChip(text = "我的", on = state.myView, sub = true) { state.toggleMyView() }
                        }
                        subList.forEach { s ->
                            PsChip(text = s, on = !state.myView && state.sub == s, sub = true) { state.chooseSub(s) }
                        }
                        if (state.cat == "角色") {
                            PsChip(text = "＋ 新角色", sub = true) { state.openNewRole() }
                        }
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    val countText = when {
                        state.myView -> {
                            val c = state.myTags.count { state.cat == "全部" || it.cat == state.cat }
                            "我的标签 · ${state.fmtInt(c)} 个"
                        }
                        state.cat != "角色" -> "${state.fmtInt(rows.size)} 项 / 共 ${state.fmtInt(state.lib.size)} 词条"
                        state.series != null -> "${state.matchedRolesByQuery("", state.series).size} 位角色 · ${state.series}"
                        state.q.isNotEmpty() -> {
                            val st = state.seriesStats().count { state.matchSubSeries(it.kind, it.name) && it.name.contains(state.q, true) }
                            val rl = state.matchedRolesByQuery(state.q, null)
                            "${st} 部作品 · ${rl.size} 位角色"
                        }
                        else -> {
                            val stats = state.seriesStats().filter { state.matchSubSeries(it.kind, it.name) }
                            "${stats.size} 部作品 · ${stats.sumOf { it.count }} 位角色"
                        }
                    }
                    Text(countText, color = ps.text3, fontSize = 12.sp, maxLines = 1, modifier = Modifier.weight(1f))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val on = state.settings.favTop
                        Row(
                            Modifier
                                .height(30.dp)
                                .pressClick(scaleDown = 0.94f) { state.updateSettings(state.settings.copy(favTop = !on)) }
                                .clip(RoundedCornerShape(15.dp))
                                .background(if (on) Color(0x1FFF9F0A) else Color.Transparent)
                                .border(1.dp, if (on) Color(0x73FF9F0A) else ps.sepStrong, RoundedCornerShape(15.dp))
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("★ 收藏", color = if (on) Color(0xFFFF9F0A) else ps.text2, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                        Row(
                            Modifier
                                .height(30.dp)
                                .pressClick(scaleDown = 0.94f) { state.sheet = com.pickspark.app.Sheet.StyleLib }
                                .clip(RoundedCornerShape(15.dp))
                                .border(1.dp, ps.sepStrong, RoundedCornerShape(15.dp))
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Image, null, tint = ps.text2, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("画风", color = ps.text2, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                        if (state.settings.showNsfw) {
                            Text(
                                "NSFW 已开", color = Color(0xFFFF453A), fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clip(RoundedCornerShape(9.dp)).background(Color(0x1FFF453A)).padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
                if (state.update != null && !state.isUpdateDismissed()) {
                    UpdateBanner(state, Modifier.padding(top = 4.dp, bottom = 8.dp))
                }
            }
        }
        if (state.myView) {
            myTagArea(state) { state.openMyTagDialog() }
        } else if (state.cat == "角色") {
            roleArea(state, epoch, played)
        } else {
            if (rows.isEmpty()) {
                item(key = "empty") { EmptyHint("没有匹配的结果", "换个关键词，或切换分类试试") }
            } else {
                val baseIdx = (curPage - 1) * PAGE_SIZE
                val shownRows = rows.drop(baseIdx).take(PAGE_SIZE)
                itemsIndexed(
                    items = shownRows,
                    key = { idx, r -> rowKey(r) + "#" + (baseIdx + idx) },
                    contentType = { _, r -> if (r is EntryRow.GroupRow) 0 else 1 },
                ) { idx, r ->
                    val ps2 = Ps
                    val key = "$epoch:${rowKey(r)}"
                    val a = rememberEnter(key, idx, played)
                    val shape = cardRowShape(idx, shownRows.lastIndex)
                    Column(
                        Modifier
                            .padding(horizontal = 16.dp)
                            .fillMaxWidth()
                            .animateItem(placementSpec = PsMotion.snappy(), fadeInSpec = tween(220, easing = PsMotion.EaseOut), fadeOutSpec = tween(140, easing = PsMotion.EaseInOut))
                            .graphicsLayer {
                                alpha = a.value
                                translationY = (1f - a.value) * 26f
                            }
                            .clip(shape)
                            .background(ps2.cardSolid)
                    ) {
                        when (r) {
                            is EntryRow.GroupRow -> ColorGroupRow(state, r)
                            is EntryRow.PlainRow -> TagRow(state, r.e)
                        }
                        if (idx != shownRows.lastIndex) {
                            Box(Modifier.fillMaxWidth().padding(start = 14.dp).height(0.5.dp).background(ps2.sep))
                        }
                    }
                }
                if (totalPages > 1) {
                    item(key = "pager") {
                        PagerBar(page = curPage, totalPages = totalPages, totalCount = rows.size, modifier = Modifier.padding(top = 4.dp)) { state.page = it }
                    }
                }
            }
        }
    }
}

/* ---------------- 「我的」标签 ---------------- */

private fun LazyListScope.myTagArea(
    state: AppState,
    onNew: () -> Unit,
) {
    val q = state.q.trim()
    val all = state.myTags.filter { state.cat == "全部" || it.cat == state.cat }
    val list = if (q.isEmpty()) all else all.filter {
        it.name.contains(q, true) || it.content.contains(q, true) || it.tags.any { t -> t.contains(q, true) }
    }
    item(key = "my_head") {
        val ps = Ps
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("我的标签", color = ps.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text("把常用提示词组合存成自己的标签，单击即可整组加入 / 移出已选。", color = ps.text3, fontSize = 11.5.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 2.dp))
            }
            Spacer(Modifier.width(8.dp))
            PsBtn("＋ 新建标签", size = 1, kind = BtnKind.Primary, modifier = Modifier.testTag("my_new_tag")) { onNew() }
        }
    }
    if (list.isEmpty()) {
        item(key = "my_empty") {
            EmptyHint(
                if (all.isEmpty()) "还没有我的标签" else "没有匹配的我的标签",
                if (all.isEmpty()) "点「＋ 新建标签」，填写标签名称和提示词内容（支持多个提示词与权重写法）。" else "换个关键词，或新建一个我的标签",
            )
        }
    } else {
        itemsIndexed(
            items = list,
            key = { _, t -> "mytag:" + t.id },
            contentType = { _, _ -> 1 },
        ) { idx, t ->
            MyTagRow(state, t, idx != list.lastIndex)
        }
    }
}

@Composable
private fun MyTagRow(state: AppState, t: MyTag, showGapAfter: Boolean) {
    val ps = Ps
    val selected = state.myTagSelected(t)
    val bg by animateColorAsState(if (selected) ps.accentSoft else Color.Transparent, tween(PsMotion.FAST_MS, easing = PsMotion.EaseOut), label = "myTagBg")
    Column(Modifier.padding(horizontal = 16.dp)) {
        Column(
            Modifier
                .fillMaxWidth()
                .psCard(16.dp)
                .background(bg, RoundedCornerShape(16.dp))
                .pressClick(scaleDown = 0.985f) { state.toggleMyTag(t) }
                .testTag("my_tag_${t.id}")
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(t.name, color = if (selected) ps.accentDeep else ps.text, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        t.tags.joinToString(", "),
                        color = if (selected) ps.accentDeep else ps.text2,
                        fontSize = 12.5.sp, lineHeight = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier.size(27.dp).clip(CircleShape).background(if (selected) ps.accent else Color.Transparent)
                        .border(1.5.dp, if (selected) ps.accent else ps.sepStrong, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (selected) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(15.dp))
                    else Text("＋", color = ps.text3, fontSize = 15.sp)
                }
                Spacer(Modifier.width(4.dp))
                Box(
                    Modifier.size(34.dp).pressClick(scaleDown = 0.88f) { state.deleteMyTag(t.id) }
                        .clip(CircleShape)
                        .testTag("my_tag_del_${t.id}")
                        .semantics { contentDescription = "删除我的标签：${t.name}" },
                    contentAlignment = Alignment.Center,
                ) { Text("×", color = ps.text3, fontSize = 18.sp) }
            }
            Text(
                "${t.tags.size} 个标签" + if (t.cat.isNotEmpty()) " · ${if (t.cat == "自定义") "其他" else t.cat}" else "",
                color = ps.text3, fontSize = 10.5.sp, modifier = Modifier.padding(top = 4.dp),
            )
        }
        if (showGapAfter) Spacer(Modifier.height(8.dp))
    }
}

@Composable
internal fun NewMyTagDialog(onDismiss: () -> Unit, onConfirm: (String, String) -> Unit) {
    val ps = Ps
    var name by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    val parsed = remember(content) { parseMyTagPrompt(content) }
    BackHandler(onBack = onDismiss)
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.42f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismiss() }
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(ps.sheetBg)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .verticalScroll(rememberScrollState())
                .padding(18.dp)
                .testTag("my_tag_dialog"),
        ) {
            Text("新建我的标签", color = ps.text, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            Text("保存后可在「我的」里一键加入或移出已选标签。", color = ps.text3, fontSize = 11.5.sp, modifier = Modifier.padding(top = 3.dp, bottom = 14.dp))
            Text("标签名称", color = ps.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 6.dp))
            PsInput(
                value = name, onChange = { if (it.length <= 40) name = it },
                modifier = Modifier.fillMaxWidth().testTag("my_tag_name"),
                placeholder = "例如：肤色丝袜组合",
            )
            Spacer(Modifier.height(12.dp))
            Text("提示词内容", color = ps.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 6.dp))
            PsInput(
                value = content, onChange = { content = it },
                modifier = Modifier.fillMaxWidth().testTag("my_tag_content"),
                placeholder = "beige tights 或 (flesh-colored pantyhose:1.4), (beige tights:1.5)",
                singleLine = false, minHeight = 92.dp, fontSize = 14.sp,
            )
            Text("支持单个或多个提示词，用中英文逗号 / 换行分隔；带权重的写法会自动去掉权重并去重。", color = ps.text3, fontSize = 11.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 6.dp))
            if (parsed.isNotEmpty()) {
                Text(
                    "将解析为：${parsed.joinToString(", ")}",
                    color = ps.accent, fontSize = 11.5.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(top = 6.dp).testTag("my_tag_preview"),
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PsBtn("取消", modifier = Modifier.weight(1f).testTag("my_tag_cancel")) { onDismiss() }
                PsBtn("确认", kind = BtnKind.Primary, modifier = Modifier.weight(1f).testTag("my_tag_confirm")) { onConfirm(name, content) }
            }
        }
    }
}

private fun rowKey(r: EntryRow): String = when (r) {
    is EntryRow.GroupRow -> "g:" + r.group.id
    is EntryRow.PlainRow -> "t:" + r.e.en.ifEmpty { r.e.zh } + "|" + r.e.cat
}

private fun cardRowShape(idx: Int, last: Int): RoundedCornerShape = RoundedCornerShape(
    topStart = if (idx == 0) 18.dp else 0.dp,
    topEnd = if (idx == 0) 18.dp else 0.dp,
    bottomStart = if (idx == last) 18.dp else 0.dp,
    bottomEnd = if (idx == last) 18.dp else 0.dp,
)

/**
 * 行进场：只给首次出现的条目播放，前 16 条按 32ms 交错（emil 建议 30–80ms），其余直接出现。
 * 滚动回收后再回来不重播；减少动态时直接到位。
 */
@Composable
private fun rememberEnter(key: String, index: Int, played: MutableSet<String>): State<Float> {
    val reduce = LocalReduceMotion.current
    val anim = remember(key) { Animatable(1f) }
    LaunchedEffect(key) {
        if (reduce) { anim.snapTo(1f); return@LaunchedEffect }
        if (played.add(key)) {
            anim.snapTo(0f)
            if (index < 16) delay(min(index, 15) * 32L)
            anim.animateTo(1f, tween(PsMotion.ENTER_MS, easing = PsMotion.EaseOut))
        }
    }
    return anim.asState()
}

@Composable
private fun UpdateBanner(state: AppState, modifier: Modifier = Modifier) {
    val ps = Ps
    val u = state.update ?: return
    Row(
        modifier.fillMaxWidth().psCard(16.dp).padding(start = 11.dp, end = 6.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(30.dp).clip(RoundedCornerShape(10.dp)).background(ps.accentSoft), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Refresh, null, tint = ps.accent, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text("发现新版本 v${u.version}", color = ps.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text("点开查看更新说明并下载", color = ps.text3, fontSize = 11.sp)
        }
        PsBtn("查看", size = 2, kind = BtnKind.Primary) { state.sheet = com.pickspark.app.Sheet.Update(u) }
        Box(
            Modifier.size(28.dp).pressClick(scaleDown = 0.88f) { state.dismissUpdate() }.clip(CircleShape),
            contentAlignment = Alignment.Center,
        ) { Text("×", color = ps.text3, fontSize = 18.sp) }
    }
}

/* ---------------- 收藏 / 选中 微交互 ---------------- */

@Composable
fun FavStar(fav: Boolean, onClick: () -> Unit) {
    val ps = Ps
    val scope = rememberCoroutineScope()
    val bounce = remember { Animatable(1f) }
    val tint by animateColorAsState(if (fav) Color(0xFFFF9F0A) else ps.text3, tween(PsMotion.FAST_MS, easing = PsMotion.EaseOut), label = "favTint")
    Box(
        Modifier.size(34.dp).pressClick(scaleDown = 0.88f) {
            scope.launch {
                bounce.snapTo(0.72f)
                bounce.animateTo(1f, PsMotion.bouncy())
            }
            onClick()
        },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (fav) Icons.Rounded.Star else Icons.Rounded.StarBorder, null, tint = tint,
            modifier = Modifier.size(19.dp).graphicsLayer { scaleX = bounce.value; scaleY = bounce.value },
        )
    }
}

/* ---------------- 标签行 ---------------- */

@Composable
fun TagRow(state: AppState, e: TagEntry, inCard: Boolean = true) {
    val ps = Ps
    val en = e.en.ifEmpty { e.zh }
    val st = state.tagRowState(e)
    val role = e.cat == "角色"
    val kind = if (role) "" else state.colorPromptKind(e)
    val fav = state.favs.contains(en)
    val previewOpen = state.pvOpen.contains(en)
    val appTxt = if (role && e.app != null) listOf(e.app!!.hair, e.app!!.eyes, e.app!!.outfit).filter { it.isNotEmpty() }.joinToString(" / ") else ""
    val selScale by animateFloatAsState(if (st.selected) 1f else 0.88f, PsMotion.bouncy(), label = "selScale")
    val selBg by animateColorAsState(if (st.selected) ps.accent else Color.Transparent, tween(PsMotion.FAST_MS, easing = PsMotion.EaseOut), label = "selBg")
    val selBorder by animateColorAsState(if (st.selected) ps.accent else ps.sepStrong, tween(PsMotion.FAST_MS, easing = PsMotion.EaseOut), label = "selBorder")
    val pvTint by animateColorAsState(if (previewOpen) ps.accent else ps.text3, tween(PsMotion.FAST_MS, easing = PsMotion.EaseOut), label = "pvTint")

    // 角色行：与 LoRA 卡片同一套防误触判定——按住 0.3 秒识别长按并加速填充 0.5 秒后打开面板；
    // 此前抬起即单击，切换加入 / 移出已选；移动取消不响应
    val view = LocalView.current
    val holdProg = remember { Animatable(0f) }
    var filling by remember { mutableStateOf(false) }
    var holdDone by remember { mutableStateOf(false) }
    var rowBounds by remember { mutableStateOf(Rect.Zero) }
    LaunchedEffect(state.roleFocus) {
        if (state.roleFocus == null) {
            filling = false
            holdDone = false
            holdProg.snapTo(0f)
        }
    }
    LaunchedEffect(filling, holdDone) {
        when {
            filling -> holdProg.animateTo(1f, tween(ROLE_FILL_MS.toInt(), easing = Easing { it * it }))
            holdDone -> holdProg.snapTo(1f)
            holdProg.value > 0f -> holdProg.animateTo(0f, tween(160, easing = PsMotion.EaseOut))
        }
    }
    val rowInput: Modifier = if (role) {
        Modifier
            .pointerInput(en, role) {
                if (!role) return@pointerInput
                val slop = viewConfiguration.touchSlop * 1.5f
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    val owner = RolePressLock.owner
                    if (owner != null && owner != en) {
                        // 另一角色行正被按住：忽略这次按压，直到这根手指抬起
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == down.id }
                            if (ch == null || !ch.pressed) break
                        }
                        return@awaitEachGesture
                    }
                    RolePressLock.owner = en
                    PsHaptics.tick(view)
                    try {
                        val early = withTimeoutOrNull(ROLE_HOLD_MS) { roleUpOrCancel(down, slop) }
                        when {
                            early == null -> {
                                // 满 0.3 秒：识别为长按，蓝条加速填充 0.5 秒
                                filling = true
                                val during = withTimeoutOrNull(ROLE_FILL_MS) { roleUpOrCancel(down, slop) }
                                if (during == null) {
                                    filling = false
                                    holdDone = true
                                    PsHaptics.confirm(view)
                                    val b = rowBounds
                                    if (b.width > 0f && b.height > 0f && state.roleFocus == null) {
                                        state.openRoleFocus(e, b.left, b.top, b.width, b.height)
                                    }
                                } else {
                                    filling = false
                                }
                            }
                            early == 2 -> {
                                PsHaptics.click(view)
                                state.routeTagClick(en)
                            }
                        }
                    } finally {
                        if (RolePressLock.owner == en) RolePressLock.owner = null
                        if (!holdDone) filling = false
                    }
                }
            }
            .semantics {
                contentDescription = "角色：${e.zh}"
                onClick(label = "选择") { state.routeTagClick(en); true }
            }
    } else {
        Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { state.routeTagClick(en) }
    }

    Column(
        Modifier.fillMaxWidth()
            .onGloballyPositioned { if (role) rowBounds = it.boundsInRoot() }
            .background(if (st.selected) ps.accentSoft else Color.Transparent)
            .drawBehind {
                if (!role) return@drawBehind
                val p = holdProg.value
                if (p > 0f) {
                    // 按住进度：整行逐渐染蓝 + 底部进度条从左向右填满
                    drawRect(color = ps.accent.copy(alpha = (if (ps.dark) 0.34f else 0.24f) * p))
                    val h = 2.5.dp.toPx()
                    drawRect(
                        color = ps.accent,
                        topLeft = Offset(0f, size.height - h),
                        size = Size(size.width * p, h),
                    )
                }
            }
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .then(rowInput)
                .padding(start = 14.dp, end = 8.dp, top = 11.dp, bottom = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(e.zh, color = ps.text, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    Spacer(Modifier.width(6.dp))
                    CatBadge(e.cat)
                }
                val parts = listOf(e.en, if (e.sub.isNotEmpty() && e.sub != "全部") e.sub else "").filter { it.isNotEmpty() }.joinToString(" · ")
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 3.dp)) {
                    if (parts.isNotEmpty()) Text(parts, color = ps.text3, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    val hint = if (role) {
                        if (st.selected) "" else "双击加入"
                    } else when (kind) { "hair" -> "可配发色"; "eye" -> "可配瞳色"; "color" -> "可配色"; else -> "" }
                    if (hint.isNotEmpty()) {
                        Text(hint, color = ps.accent, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                            modifier = Modifier.padding(start = 5.dp).clip(RoundedCornerShape(6.dp)).background(ps.accentSoft).padding(horizontal = 6.dp, vertical = 1.dp))
                    }
                    if (st.dot.isNotEmpty()) {
                        Spacer(Modifier.width(6.dp))
                        Dot(parseHex(st.dot), 11.dp, ps.sepStrong)
                        Spacer(Modifier.width(4.dp))
                        Text(st.label, color = ps.text2, fontSize = 11.5.sp, maxLines = 1)
                    }
                }
                if (appTxt.isNotEmpty()) {
                    Text(appTxt, color = ps.text3.copy(alpha = 0.82f), fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                if (en.isNotEmpty()) {
                    Box(
                        Modifier.size(34.dp).pressClick(scaleDown = 0.88f) { state.togglePreview(en) }
                            .clip(CircleShape).background(if (previewOpen) ps.accentSoft else Color.Transparent),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.Image, null, tint = pvTint, modifier = Modifier.size(17.dp)) }
                }
                FavStar(fav) { state.toggleFav(en) }
                Box(
                    Modifier.size(27.dp)
                        .graphicsLayer { scaleX = selScale; scaleY = selScale }
                        .clip(CircleShape)
                        .background(selBg)
                        .border(1.5.dp, selBorder, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        st.selected -> Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(15.dp))
                        kind.isNotEmpty() -> Text("◐", color = ps.text3, fontSize = 11.sp)
                        else -> Text("＋", color = ps.text3, fontSize = 15.sp)
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = previewOpen,
            enter = expandVertically(animationSpec = tween(260, easing = PsMotion.EaseOut), expandFrom = Alignment.Top) + fadeIn(tween(180, easing = PsMotion.EaseOut)),
            exit = shrinkVertically(animationSpec = tween(200, easing = PsMotion.EaseInOut), shrinkTowards = Alignment.Top) + fadeOut(tween(140)),
        ) { PreviewPanel(state, en) }
    }
}

@Composable
fun ColorGroupRow(state: AppState, r: EntryRow.GroupRow) {
    val ps = Ps
    val g = r.group
    val cur = state.global.firstOrNull { it.cg == g.id }
    val variants = g.variants.values.toList()
    val favEn = r.repEn.ifEmpty { g.rep }.ifEmpty { g.baseEn }
    val fav = state.favs.contains(favEn)
    val previewOpen = state.pvOpen.contains(favEn)
    val sub = if (cur != null) "已选：${cur.zh}" else "${g.count} 种配色 · 点选颜色"
    val pvTint by animateColorAsState(if (previewOpen) ps.accent else ps.text3, tween(PsMotion.FAST_MS, easing = PsMotion.EaseOut), label = "pvTint")
    Column(Modifier.fillMaxWidth().background(if (cur != null) ps.accentSoft else Color.Transparent)) {
        Row(
            Modifier.fillMaxWidth().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { state.openGroupColorSheet(g.id) }
                .padding(start = 14.dp, end = 8.dp, top = 11.dp, bottom = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(g.zh, color = if (cur != null) ps.accentDeep else ps.text, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    Spacer(Modifier.width(6.dp))
                    CatBadge(g.cat)
                }
                Text(sub, color = if (cur != null) ps.accentDeep.copy(alpha = 0.8f) else ps.text3, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp), maxLines = 1)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Box(
                    Modifier.size(34.dp).pressClick(scaleDown = 0.88f) { state.togglePreview(favEn) }
                        .clip(CircleShape).background(if (previewOpen) ps.accentSoft else Color.Transparent),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Image, null, tint = pvTint, modifier = Modifier.size(17.dp)) }
                FavStar(fav) { state.toggleFav(favEn) }
                if (cur != null && cur.hex.isNotEmpty()) {
                    Dot(parseHex(cur.hex), 22.dp, ps.cardSolid)
                } else {
                    Row(Modifier.padding(start = 3.dp), horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                        variants.take(4).forEach { v ->
                            Box(Modifier.size(17.dp).clip(CircleShape).background(parseHex(v.hex, ps.fillStrong)).border(1.5.dp, ps.cardSolid, CircleShape))
                        }
                    }
                }
                Spacer(Modifier.width(2.dp))
                Icon(Icons.Rounded.ChevronRight, null, tint = ps.text3, modifier = Modifier.size(16.dp))
            }
        }
        AnimatedVisibility(
            visible = previewOpen,
            enter = expandVertically(animationSpec = tween(260, easing = PsMotion.EaseOut), expandFrom = Alignment.Top) + fadeIn(tween(180, easing = PsMotion.EaseOut)),
            exit = shrinkVertically(animationSpec = tween(200, easing = PsMotion.EaseInOut), shrinkTowards = Alignment.Top) + fadeOut(tween(140)),
        ) { PreviewPanel(state, favEn) }
    }
}

/* ---------------- 标签预览图 ---------------- */

@Composable
private fun ShimmerBrush(): Brush {
    val ps = Ps
    val paused = LocalMotionPaused.current || LocalReduceMotion.current
    val x = if (paused) 0.5f else {
        val tr = rememberInfiniteTransition(label = "shim")
        val v by tr.animateFloat(-0.4f, 1.4f, infiniteRepeatable(tween(1300, easing = LinearEasing)), label = "sx")
        v
    }
    val base = ps.fillStrong.copy(alpha = 0.35f)
    val hi = ps.fillStrong.copy(alpha = 0.85f)
    return Brush.linearGradient(
        colors = listOf(base, hi, base),
        start = Offset(x * 900f, 0f),
        end = Offset(x * 900f + 260f, 0f),
    )
}

@Composable
fun PreviewPanel(state: AppState, en: String) {
    val ps = Ps
    val ctx = LocalContext.current
    val pool = state.previewPools[en]
    val loading = state.pvLoading.contains(en)
    val err = state.pvError[en]
    var loadedUrl by remember(en) { mutableStateOf("") }
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 10.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 150.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(ps.fill),
            contentAlignment = Alignment.Center,
        ) {
            when {
                loading || (pool == null && err == null) -> {
                    Box(Modifier.fillMaxWidth().height(210.dp).background(ShimmerBrush()))
                }
                err != null -> Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 24.dp, horizontal = 14.dp)) {
                    Text(err, color = ps.text3, fontSize = 12.5.sp)
                    Spacer(Modifier.height(8.dp))
                    PsBtn("重试", size = 2, kind = BtnKind.Fill) { state.retryPreview(en) }
                }
                pool != null && pool.items.isEmpty() -> Text("没有找到匹配的图片", color = ps.text3, fontSize = 12.5.sp, modifier = Modifier.padding(vertical = 24.dp))
                pool != null && pool.items.isNotEmpty() -> {
                    val item = pool.items[pool.index % pool.items.size]
                    val loaded = loadedUrl == item.url
                    val a by animateFloatAsState(if (loaded) 1f else 0f, tween(300, easing = PsMotion.EaseOut), label = "pvFade")
                    Box(
                        Modifier.fillMaxWidth().heightIn(min = 150.dp, max = 360.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (!loaded) Box(Modifier.fillMaxWidth().height(210.dp).background(ShimmerBrush()))
                        AsyncImage(
                            model = ImageRequest.Builder(ctx).data(item.url).size(720).crossfade(false).build(),
                            contentDescription = en,
                            contentScale = ContentScale.Fit,
                            onSuccess = { loadedUrl = item.url },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp)
                                .graphicsLayer {
                                    alpha = a
                                    val s = 0.97f + 0.03f * a
                                    scaleX = s; scaleY = s
                                }
                                .clip(RoundedCornerShape(14.dp)),
                        )
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp, start = 2.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            val meta = when {
                loading -> "正在搜索图片…"
                err != null -> "加载失败"
                pool == null -> "正在搜索图片…"
                pool.items.isEmpty() -> "没有匹配图片"
                else -> "示例图 ${pool.index % pool.items.size + 1} / ${pool.items.size} · 来自 Safebooru"
            }
            Text(meta, color = ps.text3, fontSize = 11.5.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (pool != null && pool.items.size > 1) {
                Row(
                    Modifier.height(28.dp).pressClick(scaleDown = 0.93f) { state.previewNext(en) }
                        .clip(RoundedCornerShape(14.dp)).background(ps.accentSoft)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Refresh, null, tint = ps.accent, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("换一张", color = ps.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

/* ---------------- 角色目录 ---------------- */

private fun LazyListScope.roleArea(state: AppState, epoch: String, played: MutableSet<String>) {
    val q = state.q
    val series = state.series
    if (series != null) {
        val roles = state.matchedRolesByQuery("", series)
        item(key = "crumb") {
            val ps = Ps
            val kind = state.seriesKind(series)
            val kLabel = SERIES_KINDS.firstOrNull { it.first == kind }?.second ?: "其他"
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).psCard(16.dp).padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PsBtn("← 作品目录", size = 2, kind = BtnKind.Ghost) { state.exitSeries() }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("SERIES · $kLabel", color = ps.text3, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                    Text(series, color = ps.text, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text("${roles.size} 位", color = ps.text3, fontSize = 12.sp)
            }
        }
        roleListItems(state, roles, "rolelist", epoch, played)
        return
    }
    if (q.isNotEmpty()) {
        val stats = state.seriesStats().filter { state.matchSubSeries(it.kind, it.name) && it.name.contains(q, ignoreCase = true) }
        val roles = state.matchedRolesByQuery(q, null)
        if (stats.isEmpty() && roles.isEmpty()) {
            item(key = "empty") { EmptyHint("没有匹配的结果", "换个关键词，或切换作品类型试试") }
            return
        }
        if (stats.isNotEmpty()) {
            item(key = "srchstats") {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    DirBlockTitle("作品", stats.size)
                    SeriesGrid(state, stats)
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
        if (roles.isNotEmpty()) {
            item(key = "srchroles") {
                Column(Modifier.padding(horizontal = 16.dp)) { DirBlockTitle("角色", roles.size) }
            }
            roleListItems(state, roles, "rolelist", epoch, played)
        }
        return
    }
    val stats = state.seriesStats().filter { state.matchSubSeries(it.kind, it.name) }
    if (stats.isEmpty()) {
        item(key = "empty") { EmptyHint("这个分类下没有作品", "换个作品类型看看") }
        return
    }
    SERIES_KINDS.forEach { (k, label) ->
        val arr = stats.filter { it.kind == k }
        if (arr.isEmpty()) return@forEach
        val expanded = state.expandedKinds.contains(k)
        val limit = if (expanded) arr.size else 12
        item(key = "sec_$k") {
            val ps = Ps
            Column(Modifier.padding(horizontal = 16.dp)) {
                val dot = when (k) { "game" -> Color(0xFF007AFF); "anime" -> Color(0xFFAF52DE); "vtuber" -> Color(0xFF30B0C7); else -> Color(0xFF8E8E93) }
                Row(Modifier.padding(start = 3.dp, end = 3.dp, top = 4.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Dot(dot, 8.dp)
                    Spacer(Modifier.width(7.dp))
                    Text(label, color = ps.text, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text("${arr.size} 部 · ${state.fmtInt(arr.sumOf { it.count })} 位", color = ps.text3, fontSize = 11.5.sp)
                }
                SeriesGrid(state, arr.take(limit))
                val rest = arr.size - limit
                if (rest > 0) {
                    Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
                        PsBtn("展开其余 $rest 部作品", size = 1, kind = BtnKind.Ghost) { state.expandedKinds = state.expandedKinds + k }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }
}

private fun LazyListScope.roleListItems(state: AppState, roles: List<TagEntry>, keyPrefix: String, epoch: String, played: MutableSet<String>) {
    if (roles.isEmpty()) {
        item(key = "${keyPrefix}_empty") { EmptyHint("没有匹配的角色", "换个关键词试试") }
        return
    }
    val totalPages = maxOf(1, (roles.size + PAGE_SIZE - 1) / PAGE_SIZE)
    val curPage = state.page.coerceIn(1, totalPages)
    val baseIdx = (curPage - 1) * PAGE_SIZE
    val shown = roles.drop(baseIdx).take(PAGE_SIZE)
    itemsIndexed(
        items = shown,
        key = { idx, e -> "${keyPrefix}:" + e.en.ifEmpty { e.zh } + "#" + (baseIdx + idx) },
        contentType = { _, _ -> 1 },
    ) { idx, e ->
        val ps = Ps
        val key = "$epoch:$keyPrefix:${e.en.ifEmpty { e.zh }}"
        val a = rememberEnter(key, idx, played)
        val shape = cardRowShape(idx, shown.lastIndex)
        Column(
            Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth()
                .animateItem(placementSpec = PsMotion.snappy(), fadeInSpec = tween(220, easing = PsMotion.EaseOut), fadeOutSpec = tween(140, easing = PsMotion.EaseInOut))
                .graphicsLayer {
                    alpha = a.value
                    translationY = (1f - a.value) * 26f
                }
                .clip(shape)
                .background(ps.cardSolid)
        ) {
            TagRow(state, e)
            if (idx != shown.lastIndex) Box(Modifier.fillMaxWidth().padding(start = 14.dp).height(0.5.dp).background(ps.sep))
        }
    }
    if (totalPages > 1) {
        item(key = "${keyPrefix}_pager") {
            PagerBar(page = curPage, totalPages = totalPages, totalCount = roles.size, unit = "位角色") { state.page = it }
        }
    }
}

@Composable
private fun DirBlockTitle(label: String, n: Int) {
    val ps = Ps
    Row(Modifier.padding(start = 4.dp, top = 10.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = ps.text2, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.width(6.dp))
        Text("$n", color = ps.text3, fontSize = 11.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(ps.fill).padding(horizontal = 7.dp, vertical = 1.dp))
    }
}

@Composable
private fun SeriesGrid(state: AppState, stats: List<SeriesStat>) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        stats.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { x -> SeriesCard(state, x, Modifier.weight(1f)) }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SeriesCard(state: AppState, x: SeriesStat, modifier: Modifier = Modifier) {
    val ps = Ps
    val c = when (x.kind) { "game" -> Color(0xFF007AFF); "anime" -> Color(0xFFAF52DE); "vtuber" -> Color(0xFF30B0C7); else -> Color(0xFF8E8E93) }
    Box(
        modifier
            .psCard(16.dp)
            .pressClick(scaleDown = 0.96f) { state.enterSeries(x.name) }
    ) {
        Box(Modifier.align(Alignment.CenterStart).width(3.dp).height(58.dp).background(c))
        Column(Modifier.fillMaxWidth().padding(start = 15.dp, end = 12.dp, top = 12.dp, bottom = 11.dp)) {
            Text(x.name, color = ps.text, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 3.dp)) {
                Text("${x.count}", color = ps.text2, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                Text(" 位角色", color = ps.text3, fontSize = 11.5.sp)
            }
            Text(x.peek.joinToString(" · "), color = ps.text3.copy(alpha = 0.85f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp))
        }
    }
}
