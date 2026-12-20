package com.pickspark.app.ui

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.pickspark.app.AppState
import com.pickspark.app.core.LORA_FILL_MS
import com.pickspark.app.core.LORA_GROUPS
import com.pickspark.app.core.LORA_PRESS_DELAY_MS
import com.pickspark.app.core.LoraItem
import com.pickspark.app.core.filterLoras
import com.pickspark.app.core.formatLoraCardSize
import com.pickspark.app.core.formatLoraTotalSize
import com.pickspark.app.core.loraGroupCounts
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

/* ==================== 长按手势 ==================== */

/** 全局按压锁：同一时间只允许一张卡片响应按住 / 单击 / 长按 */
private class PressLock {
    var owner: String? = null
}

/** 等待手指抬起（返回 2）或移动超出阈值（返回 1） */
private suspend fun AwaitPointerEventScope.awaitLoraUpOrCancel(down: PointerInputChange, slop: Float): Int {
    while (true) {
        val event = awaitPointerEvent()
        val c = event.changes.firstOrNull { it.id == down.id }
        if (c == null || !c.pressed) return 2
        if ((c.position - down.position).getDistance() > slop) return 1
    }
}

private sealed interface LoraPanel {
    val id: String

    data class Action(override val id: String) : LoraPanel
    data class Source(override val id: String) : LoraPanel
    data class Group(override val id: String) : LoraPanel
    data class Civitai(override val id: String) : LoraPanel
    data class Delete(override val id: String) : LoraPanel
}

/* ==================== Lora Manager 主界面 ==================== */

@Composable
fun LoraManagerScreen(state: AppState) {
    val ps = Ps
    val reduce = LocalReduceMotion.current
    val scope = rememberCoroutineScope()
    val nav = WindowNavInset()
    val gridState = rememberLazyGridState()

    val folderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) state.importLoraFolder(uri, openManager = false)
    }
    var albumFor by remember { mutableStateOf<String?>(null) }
    val albumLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val id = albumFor
        albumFor = null
        if (uri != null && id != null) state.setLoraCoverFromUri(id, uri)
    }

    var panel by remember { mutableStateOf<LoraPanel?>(null) }
    var closing by remember { mutableStateOf(false) }
    val pressLock = remember { PressLock() }
    val cardRects = remember { mutableStateMapOf<String, Rect>() }
    var triggerFrom by remember { mutableStateOf(Rect.Zero) }
    val triggerItem = remember(state.loras, state.loraTriggerId) {
        state.loras.firstOrNull { it.uri == state.loraTriggerId }
    }
    val triggerBlur by animateFloatAsState(
        targetValue = if (state.loraTriggerId != null) 15f else 0f,
        animationSpec = tween(if (reduce) 60 else 320, easing = PsMotion.EaseOut),
        label = "loraTriggerBlur",
    )
    val enter = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reduce) enter.animateTo(1f, tween(300, easing = PsMotion.EaseOut))
    }

    fun dismissPanel() {
        val cur = panel
        panel = if (cur is LoraPanel.Delete) LoraPanel.Action(cur.id) else null
    }

    fun requestClose() {
        if (closing) return
        if (reduce) {
            state.closeLoraManager()
            return
        }
        closing = true
        panel = null
        scope.launch {
            enter.animateTo(0f, tween(190, easing = PsMotion.EaseInOut))
            state.closeLoraManager()
        }
    }

    fun openAlbum(id: String) {
        albumFor = id
        panel = null
        try {
            albumLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } catch (e: Exception) {
            albumFor = null
            state.toast("无法打开系统相册")
        }
    }

    BackHandler {
        if (closing || state.loraTriggerId != null) return@BackHandler
        if (panel != null) dismissPanel() else requestClose()
    }

    val visible = remember(state.loras, state.loraGroup, state.loraQuery) {
        filterLoras(state.loras, state.loraGroup, state.loraQuery)
    }
    LaunchedEffect(state.loraGroup, state.loraQuery) {
        if (visible.isNotEmpty() && (gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 0)) {
            gridState.scrollToItem(0)
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                translationX = (1f - enter.value) * 42.dp.toPx()
                alpha = enter.value
            }
    ) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().graphicsLayer {
                if (Build.VERSION.SDK_INT >= 31) {
                    val b = triggerBlur
                    renderEffect = if (b > 0.05f) BlurEffect(b * density, b * density, TileMode.Clamp) else null
                }
            }
        ) {
            // 头部：左侧返回，右侧标题 Lora Manager
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(40.dp)
                        .shadow(
                            6.dp, CircleShape,
                            ambientColor = Color.Black.copy(alpha = 0.10f), spotColor = Color.Black.copy(alpha = 0.14f),
                        )
                        .clip(CircleShape)
                        .background(ps.cardBrush)
                        .pressClick(enabled = !closing, scaleDown = 0.92f) { requestClose() }
                        .semantics { contentDescription = "返回" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.ArrowBack, null, tint = ps.text, modifier = Modifier.size(19.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Text(
                        "Lora Manager", color = ps.text, fontSize = 27.sp, fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.8).sp, lineHeight = 30.sp, maxLines = 1,
                    )
                    Text(
                        "${visible.size} 个 LoRA · ${formatLoraTotalSize(visible.sumOf { it.size })}",
                        color = ps.text3, fontSize = 11.5.sp, maxLines = 1,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                }
            }

            SearchBox(
                value = state.loraQuery,
                onChange = { state.loraQuery = it },
                placeholder = "搜索 LoRA",
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp),
            )

            // 分组筛选：全部 + 六个可分配分组（带数量）
            val counts = remember(state.loras) { loraGroupCounts(state.loras) }
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                PsChip("全部", on = state.loraGroup.isEmpty(), suffix = "${state.loras.size}", mini = true) {
                    state.loraGroup = ""
                }
                LORA_GROUPS.forEach { g ->
                    PsChip(g, on = state.loraGroup == g, suffix = "${counts[g] ?: 0}", mini = true) {
                        state.loraGroup = g
                    }
                }
            }

            if (visible.isEmpty()) {
                LoraEmptyView(
                    state = state,
                    onReselect = {
                        try {
                            folderLauncher.launch(null)
                        } catch (e: Exception) {
                            state.toast("无法打开文件夹选择器")
                        }
                    },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    state = gridState,
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 11.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = nav + 26.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    itemsIndexed(visible, key = { _, item -> item.uri }) { index, item ->
                        LoraCard(
                            item = item,
                            index = index,
                            enabled = !closing && panel == null && state.loraTriggerId == null,
                            selected = state.loraSelected.contains(item.uri),
                            lock = pressLock,
                            onBounds = { cardRects[item.uri] = it },
                            onClick = { state.toggleLoraSelected(item.uri) },
                            onLongPress = {
                                if (!closing) {
                                    panel = LoraPanel.Action(item.uri)
                                }
                            },
                        )
                    }
                }
            }
        }

        LoraPanelHost(
            state = state,
            panel = panel,
            onDismiss = { dismissPanel() },
            onPanel = { panel = it },
            onOpenAlbum = { openAlbum(it) },
            onCivitaiPick = { id, url ->
                panel = null
                state.setLoraCoverFromUrl(id, url)
            },
            onTrigger = { id ->
                triggerFrom = cardRects[id] ?: Rect.Zero
                panel = null
                state.openLoraTrigger(id)
            },
        )

        val ti = triggerItem
        if (ti != null) {
            LoraTriggerOverlay(
                state = state,
                item = ti,
                from = triggerFrom,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun LoraEmptyView(state: AppState, onReselect: () -> Unit, modifier: Modifier = Modifier) {
    val ps = Ps
    val noLoras = state.loras.isEmpty()
    val query = state.loraQuery.trim()
    val title: String
    val desc: String
    val icon: ImageVector
    when {
        noLoras -> {
            title = "没有 LoRA"
            desc = "没有找到 .safetensors 文件，请选择包含 LoRA 模型的文件夹。"
            icon = Icons.Rounded.FolderOpen
        }
        query.isNotEmpty() -> {
            title = "没有找到这个 LoRA"
            desc = "换个关键词试试，或者清空搜索查看全部。"
            icon = Icons.Rounded.SearchOff
        }
        else -> {
            title = "「${state.loraGroup}」分组还没有 LoRA"
            desc = "长按任意 LoRA 卡片，选择「分组」放进这里。"
            icon = Icons.Rounded.Folder
        }
    }
    Column(
        modifier.fillMaxSize().padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier
                .size(62.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(ps.fill),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = ps.text3, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.height(13.dp))
        Text(title, color = ps.text, fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(desc, color = ps.text3, fontSize = 11.5.sp, lineHeight = 19.sp, textAlign = TextAlign.Center)
        if (noLoras) {
            Spacer(Modifier.height(15.dp))
            Box(
                Modifier
                    .height(38.dp)
                    .shadow(
                        4.dp, RoundedCornerShape(19.dp),
                        ambientColor = Color.Black.copy(alpha = 0.10f), spotColor = Color.Black.copy(alpha = 0.14f),
                    )
                    .clip(RoundedCornerShape(19.dp))
                    .background(ps.cardBrush)
                    .pressClick(scaleDown = 0.96f) { onReselect() }
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("重新选择文件夹", color = ps.accent, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/* ==================== 卡片：单击选中；长按 0.3s 识别 + 0.5s 加速上染 ==================== */

@Composable
private fun LoraCard(
    item: LoraItem,
    index: Int,
    enabled: Boolean,
    selected: Boolean,
    lock: PressLock,
    onBounds: (Rect) -> Unit,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
) {
    val ps = Ps
    val reduce = LocalReduceMotion.current
    val view = LocalView.current
    val enabledNow = rememberUpdatedState(enabled)
    val holdProg = remember { Animatable(0f) }
    var pressed by remember { mutableStateOf(false) }
    var filling by remember { mutableStateOf(false) }
    var holdDone by remember { mutableStateOf(false) }
    val enter = remember(item.uri) { Animatable(if (reduce) 1f else 0f) }

    LaunchedEffect(item.uri) {
        if (!reduce) {
            if (index <= 15) delay(index * 30L)
            enter.animateTo(1f, tween(PsMotion.ENTER_MS, easing = PsMotion.EaseOut))
        }
    }
    LaunchedEffect(filling, holdDone) {
        when {
            filling -> holdProg.animateTo(1f, tween(LORA_FILL_MS.toInt(), easing = Easing { it * it }))
            holdDone -> holdProg.snapTo(1f)
            holdProg.value > 0f -> holdProg.animateTo(0f, tween(160, easing = PsMotion.EaseOut))
        }
    }
    LaunchedEffect(enabled) {
        if (!enabled) {
            pressed = false
            filling = false
            holdDone = false
            holdProg.snapTo(0f)
        }
    }
    val pressScale by animateFloatAsState(if (pressed) 0.965f else 1f, PsMotion.press(), label = "loraPressScale")
    val shape = RoundedCornerShape(22.dp)
    val green = Color(0xFF34C759)
    val phColors = if (ps.dark) {
        listOf(Color(0xFF3A3A3C), Color(0xFF2C2C2E), Color(0xFF1C1C1E))
    } else {
        listOf(Color(0xFFECECF0), Color(0xFFD1D1D6), Color(0xFFA9A9B2))
    }
    val coverModel: Any? = remember(item.cover) {
        when {
            item.cover.isEmpty() -> null
            item.cover.startsWith("http://") || item.cover.startsWith("https://") -> item.cover
            else -> File(item.cover)
        }
    }

    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(4f / 5f)
            .onGloballyPositioned { onBounds(it.boundsInRoot()) }
            .graphicsLayer {
                val e = enter.value
                alpha = e
                translationY = (1f - e) * 16.dp.toPx()
                val s = pressScale * (0.965f + 0.035f * e)
                scaleX = s
                scaleY = s
                transformOrigin = TransformOrigin(0.5f, 0.5f)
            }
            .shadow(
                9.dp, shape, clip = false,
                ambientColor = Color.Black.copy(alpha = 0.16f), spotColor = Color.Black.copy(alpha = 0.20f),
            )
            .clip(shape)
            .background(Brush.linearGradient(phColors))
            .pointerInput(item.uri) {
                val slop = viewConfiguration.touchSlop * 1.5f
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val owner = lock.owner
                    if (!enabledNow.value || (owner != null && owner != item.uri)) {
                        // 别的卡片正被按住，或当前不可操作：吃掉这次手势，直到抬起，不做任何响应
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == down.id }
                            if (ch == null || !ch.pressed) break
                        }
                        return@awaitEachGesture
                    }
                    lock.owner = item.uri
                    pressed = true
                    PsHaptics.tick(view)
                    try {
                        val early = withTimeoutOrNull(LORA_PRESS_DELAY_MS) { awaitLoraUpOrCancel(down, slop) }
                        when {
                            early == null -> {
                                // 满 0.3 秒：识别为长按，蓝条从下往上由慢到快填充 0.5 秒
                                filling = true
                                val during = withTimeoutOrNull(LORA_FILL_MS) { awaitLoraUpOrCancel(down, slop) }
                                if (during == null) {
                                    filling = false
                                    holdDone = true
                                    pressed = false
                                    PsHaptics.confirm(view)
                                    onLongPress()
                                } else {
                                    filling = false
                                }
                            }
                            early == 2 -> {
                                pressed = false
                                PsHaptics.click(view)
                                onClick()
                            }
                        }
                    } finally {
                        if (lock.owner == item.uri) lock.owner = null
                        pressed = false
                    }
                }
            }
            .semantics {
                contentDescription = "${item.name}，${formatLoraCardSize(item.size)}，${if (selected) "已选择" else "未选择"}，长按管理"
                onClick(label = if (selected) "取消选择" else "选择") {
                    if (enabledNow.value) {
                        onClick()
                        true
                    } else false
                }
                onLongClick(label = "长按管理") {
                    if (enabledNow.value) {
                        onLongPress()
                        true
                    } else false
                }
            }
    ) {
        if (coverModel != null) {
            AsyncImage(
                model = coverModel,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        // 底部渐变压暗，保证白字可读
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.42f to Color.Transparent,
                    0.82f to Color.Black.copy(alpha = 0.44f),
                    1f to Color.Black.copy(alpha = 0.68f),
                )
            )
        )
        // 单击选中：整张卡片染绿
        if (selected) {
            Box(Modifier.fillMaxSize().background(green.copy(alpha = if (ps.dark) 0.34f else 0.26f)))
        }
        // 长按染色：蓝色从卡片底部向上填充，染色前沿带一条亮蓝进度线
        Box(
            Modifier.fillMaxSize().drawBehind {
                val p = holdProg.value.coerceIn(0f, 1f)
                if (p <= 0f) return@drawBehind
                val h = size.height * p
                val top = size.height - h
                drawRect(
                    color = ps.accent.copy(alpha = if (ps.dark) 0.40f else 0.30f),
                    topLeft = Offset(0f, top),
                    size = Size(size.width, h),
                )
                if (p < 0.995f) {
                    val lineH = 2.dp.toPx()
                    drawRect(
                        color = ps.accent.copy(alpha = 0.95f),
                        topLeft = Offset(0f, (top - lineH).coerceAtLeast(0f)),
                        size = Size(size.width, lineH),
                    )
                }
            }
        )
        Box(
            Modifier.fillMaxSize().border(
                if (selected) 2.5.dp else 1.dp,
                if (selected) green else (if (ps.dark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.38f)),
                shape,
            )
        )
        // 有触发词的 LoRA：左上角显示一个小空心圆标记
        if (item.trigger.isNotEmpty()) {
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 9.dp, top = 9.dp)
                    .size(11.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.22f))
                    .border(1.5.dp, Color.White.copy(alpha = 0.96f), CircleShape)
                    .semantics { contentDescription = "已有触发词" }
            )
        }
        // 已选择标记：右上角绿色对勾
        if (selected) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(green)
                    .semantics { contentDescription = "已选择标记" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(15.dp))
            }
        }
        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, bottom = 11.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                item.name,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(
                    color = Color.White,
                    fontSize = 13.sp,
                    lineHeight = 16.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    shadow = Shadow(Color.Black.copy(alpha = 0.38f), Offset(0f, 1f), 7f),
                ),
            )
            Text(
                formatLoraCardSize(item.size),
                modifier = Modifier.padding(bottom = 1.dp),
                maxLines = 1,
                style = TextStyle(
                    color = Color.White.copy(alpha = 0.84f),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                    shadow = Shadow(Color.Black.copy(alpha = 0.38f), Offset(0f, 1f), 6f),
                ),
            )
        }
    }
}

/* ==================== 长按菜单 / 分组 / 来源 / Civitai / 删除 ==================== */

@Composable
private fun BoxScope.LoraPanelHost(
    state: AppState,
    panel: LoraPanel?,
    onDismiss: () -> Unit,
    onPanel: (LoraPanel?) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onCivitaiPick: (String, String) -> Unit,
    onTrigger: (String) -> Unit,
) {
    val ps = Ps
    val reduce = LocalReduceMotion.current
    var shown by remember { mutableStateOf<LoraPanel?>(null) }
    if (panel != null) shown = panel
    val current = panel ?: shown

    // 遮罩：点击空白 / 返回键关闭（删除确认时取消并回到长按菜单）
    AnimatedVisibility(
        visible = panel != null,
        enter = fadeIn(tween(if (reduce) 80 else 180)),
        exit = fadeOut(tween(if (reduce) 60 else 160)),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (ps.dark) 0.55f else 0.34f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { onDismiss() }
        )
    }

    val bottomVisible = panel != null && panel !is LoraPanel.Delete
    AnimatedVisibility(
        visible = bottomVisible,
        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
        enter = slideInVertically(tween(if (reduce) 120 else 280, easing = PsMotion.EaseOut)) { it } +
            fadeIn(tween(if (reduce) 80 else 160)),
        exit = slideOutVertically(tween(if (reduce) 90 else 190, easing = PsMotion.EaseInOut)) { it } +
            fadeOut(tween(if (reduce) 70 else 140)),
    ) {
        val cur = current
        if (cur != null && cur !is LoraPanel.Delete) {
            val item = state.loras.firstOrNull { it.uri == cur.id }
            if (item != null) {
                when (cur) {
                    is LoraPanel.Action -> ActionSheetContent(item, onPanel, onTrigger)
                    is LoraPanel.Source -> SourceSheetContent(state, item, onPanel, onOpenAlbum)
                    is LoraPanel.Group -> GroupSheetContent(state, item, onPanel)
                    is LoraPanel.Civitai -> CivitaiSheetContent(state, item, onDismiss, onCivitaiPick)
                    else -> {}
                }
            }
        }
    }

    val deleteVisible = panel != null && panel is LoraPanel.Delete
    AnimatedVisibility(
        visible = deleteVisible,
        modifier = Modifier.align(Alignment.Center),
        enter = fadeIn(tween(if (reduce) 90 else 140)) +
            scaleIn(initialScale = 0.94f, animationSpec = PsMotion.bouncy()),
        exit = fadeOut(tween(if (reduce) 70 else 120)) + scaleOut(targetScale = 0.96f, animationSpec = tween(120)),
    ) {
        val cur = current as? LoraPanel.Delete
        val item = cur?.let { c -> state.loras.firstOrNull { it.uri == c.id } }
        if (cur != null && item != null) {
            DeleteDialogContent(
                item = item,
                onCancel = { onPanel(LoraPanel.Action(cur.id)) },
                onConfirm = {
                    onPanel(null)
                    state.deleteLora(cur.id)
                },
            )
        }
    }
}

@Composable
private fun SheetBase(
    height: Dp? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val ps = Ps
    val shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .then(if (height != null) Modifier.height(height) else Modifier)
            .clip(shape)
            .background(ps.sheetBg.copy(alpha = 1f))
            .navigationBarsPadding(),
    ) {
        Box(
            Modifier.fillMaxWidth().height(18.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.width(38.dp).height(5.dp).clip(RoundedCornerShape(3.dp))
                    .background(ps.text3.copy(alpha = 0.40f))
            )
        }
        content()
    }
}

@Composable
private fun LoraSheetHead(title: String, sub: String, onClose: (() -> Unit)? = null) {
    val ps = Ps
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title, color = ps.text, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (sub.isNotEmpty()) {
                Text(
                    sub, color = ps.text3, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
        }
        if (onClose != null) {
            Spacer(Modifier.width(10.dp))
            Box(
                Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(ps.fill)
                    .pressClick(scaleDown = 0.90f) { onClose() }
                    .semantics { contentDescription = "关闭" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Close, null, tint = ps.text2, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun LoraActionRow(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    label: String,
    sub: String? = null,
    labelColor: Color = Ps.text,
    enabled: Boolean = true,
    chevron: Boolean = true,
    onClick: () -> Unit,
) {
    val ps = Ps
    Row(
        Modifier
            .fillMaxWidth()
            .pressClick(enabled = enabled, scaleDown = 0.985f) { onClick() }
            .alpha(if (enabled) 1f else 0.44f)
            .semantics {
                contentDescription = label
                if (!enabled) disabled()
            }
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(iconBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = iconTint, modifier = Modifier.size(17.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(label, color = labelColor, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 18.sp)
            if (sub != null) {
                Text(sub, color = ps.text3, fontSize = 11.5.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 2.dp))
            }
        }
        if (chevron) {
            Icon(
                Icons.Rounded.ChevronRight, null,
                tint = ps.text3.copy(alpha = 0.55f), modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun SheetDivider() {
    Box(
        Modifier.fillMaxWidth().padding(start = 56.dp, end = 14.dp).height(0.5.dp)
            .background(Ps.sep)
    )
}

@Composable
private fun ActionSheetContent(item: LoraItem, onPanel: (LoraPanel?) -> Unit, onTrigger: (String) -> Unit) {
    val ps = Ps
    val orange = Color(0xFFFF9F0A)
    val teal = Color(0xFF30B0C7)
    val red = Color(0xFFFF3B30)
    SheetBase {
        LoraSheetHead(
            title = item.name,
            sub = "${formatLoraCardSize(item.size)} · ${item.group.ifEmpty { "未分组" }}",
        )
        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp).padding(bottom = 10.dp)) {
            LoraActionRow(
                Icons.Rounded.Image, ps.accent, ps.accentSoft,
                "选择/更换预览", "从系统相册或 Civitai 选择封面",
            ) { onPanel(LoraPanel.Source(item.uri)) }
            SheetDivider()
            LoraActionRow(
                Icons.Rounded.Folder, orange, orange.copy(alpha = 0.16f),
                "分组", item.group.ifEmpty { "未分组" },
            ) { onPanel(LoraPanel.Group(item.uri)) }
            SheetDivider()
            LoraActionRow(
                Icons.Rounded.Bolt, teal, teal.copy(alpha = 0.16f),
                "选择触发词",
                if (item.trigger.isEmpty()) "设置生成时自动加在最前面的触发词" else "已设置：${item.trigger}",
            ) { onTrigger(item.uri) }
            SheetDivider()
            LoraActionRow(
                Icons.Rounded.Delete, red, red.copy(alpha = 0.12f),
                "删除此 Lora", "同时删除源文件 .safetensors",
                labelColor = red,
            ) { onPanel(LoraPanel.Delete(item.uri)) }
        }
    }
}

@Composable
private fun SourceSheetContent(
    state: AppState,
    item: LoraItem,
    onPanel: (LoraPanel?) -> Unit,
    onOpenAlbum: (String) -> Unit,
) {
    val ps = Ps
    val orange = Color(0xFFFF9F0A)
    val online = state.online
    SheetBase {
        LoraSheetHead(
            title = "选择/更换预览",
            sub = "${item.name} · 选择封面来源",
        )
        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp).padding(bottom = 10.dp)) {
            LoraActionRow(
                Icons.Rounded.PhotoLibrary, ps.accent, ps.accentSoft,
                "从系统相册选择", "打开系统相册，选一张图片作为封面",
            ) { onOpenAlbum(item.uri) }
            SheetDivider()
            LoraActionRow(
                Icons.Rounded.Public, orange, orange.copy(alpha = 0.16f),
                "从 Civitai 搜索",
                if (online) "按 LoRA 名称搜索封面" else "当前离线，无法连接 Civitai",
                enabled = online,
            ) {
                if (online) onPanel(LoraPanel.Civitai(item.uri))
            }
        }
    }
}

@Composable
private fun GroupSheetContent(state: AppState, item: LoraItem, onPanel: (LoraPanel?) -> Unit) {
    val ps = Ps
    SheetBase {
        LoraSheetHead(title = "分组", sub = "为「${item.name}」选择分组")
        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp)) {
            LORA_GROUPS.forEach { g ->
                val current = item.group == g
                val labelColor by androidx.compose.animation.animateColorAsState(
                    if (current) ps.accentDeep else ps.text,
                    tween(PsMotion.FAST_MS, easing = PsMotion.EaseOut),
                    label = "loraGroupLabel",
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (current) ps.accentSoft else Color.Transparent)
                        .pressClick(scaleDown = 0.985f) {
                            state.setLoraGroup(item.uri, g)
                            onPanel(null)
                        }
                        .semantics { contentDescription = "选择分组：$g" }
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        Modifier.size(10.dp).clip(CircleShape).background(groupColor(g))
                    )
                    Text(
                        g, color = labelColor, fontSize = 14.sp,
                        fontWeight = if (current) FontWeight.Bold else FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(if (current) ps.accent else Color.Transparent)
                            .border(1.5.dp, if (current) ps.accent else ps.fillStrong, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (current) {
                            Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(12.dp))
                        }
                    }
                }
            }
            Text(
                "分组后仍会同时显示在「全部」里",
                color = ps.text3, fontSize = 11.sp, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 12.dp),
            )
        }
    }
}

private fun groupColor(name: String): Color = when (name) {
    "画风" -> Color(0xFFFF9F0A)
    "人物" -> Color(0xFFFF375F)
    "场景" -> Color(0xFF32ADE6)
    "道具" -> Color(0xFF8E8E93)
    "光影" -> Color(0xFFFFD60A)
    "其他" -> Color(0xFFBF5AF2)
    else -> Color(0xFF8E8E93)
}

@Composable
private fun CivitaiSheetContent(
    state: AppState,
    item: LoraItem,
    onDismiss: () -> Unit,
    onPick: (String, String) -> Unit,
) {
    val cfg = LocalConfiguration.current
    val sheetH = (cfg.screenHeightDp * 0.70f).dp
    var retry by remember(item.uri) { mutableStateOf(0) }
    var loading by remember(item.uri) { mutableStateOf(true) }
    var failed by remember(item.uri) { mutableStateOf(false) }
    var results by remember(item.uri) { mutableStateOf<List<String>?>(null) }

    LaunchedEffect(item.uri, retry) {
        loading = true
        failed = false
        results = null
        val r = state.searchLoraCovers(item.name)
        loading = false
        if (r.isSuccess) results = r.getOrNull().orEmpty() else failed = true
    }

    SheetBase(height = sheetH) {
        LoraSheetHead(title = "Civitai 搜索", sub = "搜索「${item.name}」", onClose = onDismiss)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                loading -> CivitaiLoading()
                failed -> CivitaiState(
                    icon = Icons.Rounded.CloudOff,
                    title = "目前网络无法连接 Civitai",
                    sub = "请检查网络后重试。",
                    action = "重试",
                ) { retry++ }
                results != null && results!!.isEmpty() -> CivitaiState(
                    icon = Icons.Rounded.SearchOff,
                    title = "没有找到匹配的封面",
                    sub = "可以换个更准确的名称，或改用系统相册选择。",
                    action = "重试",
                ) { retry++ }
                else -> CivitaiResults(results.orEmpty()) { url -> onPick(item.uri, url) }
            }
        }
    }
}

@Composable
private fun CivitaiLoading() {
    val ps = Ps
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        userScrollEnabled = false,
    ) {
        items(6) {
            Box(
                Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(16.dp))
                    .background(ps.fill)
            )
        }
        item(span = { GridItemSpan(2) }) {
            Text(
                "正在搜索 Civitai…",
                color = ps.text3, fontSize = 11.sp, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            )
        }
    }
}

@Composable
private fun CivitaiState(
    icon: ImageVector,
    title: String,
    sub: String,
    action: String,
    onAction: () -> Unit,
) {
    val ps = Ps
    Column(
        Modifier.fillMaxSize().padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier
                .size(70.dp)
                .shadow(
                    6.dp, RoundedCornerShape(22.dp),
                    ambientColor = Color.Black.copy(alpha = 0.10f), spotColor = Color.Black.copy(alpha = 0.14f),
                )
                .clip(RoundedCornerShape(22.dp))
                .background(ps.cardBrush),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = ps.text3, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(15.dp))
        Text(title, color = ps.text, fontSize = 16.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(7.dp))
        Text(sub, color = ps.text3, fontSize = 11.5.sp, lineHeight = 18.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(15.dp))
        PsBtn(action, kind = BtnKind.Primary, size = 1, icon = Icons.Rounded.Refresh) { onAction() }
    }
}

@Composable
private fun CivitaiResults(urls: List<String>, onPick: (String) -> Unit) {
    val ps = Ps
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(span = { GridItemSpan(2) }) {
            Row(
                Modifier.fillMaxWidth().padding(start = 1.dp, end = 1.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("找到 ${urls.size} 张结果", color = ps.text3, fontSize = 11.sp, modifier = Modifier.weight(1f))
                Text("选择一张设为封面", color = ps.text3, fontSize = 11.sp)
            }
        }
        itemsIndexed(urls, key = { idx, url -> "$idx:$url" }) { _, url ->
            CivitaiResult(url, onPick)
        }
    }
}

@Composable
private fun CivitaiResult(url: String, onPick: (String) -> Unit) {
    val ps = Ps
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .shadow(
                8.dp, shape, clip = false,
                ambientColor = Color.Black.copy(alpha = 0.14f), spotColor = Color.Black.copy(alpha = 0.18f),
            )
            .clip(shape)
            .background(ps.fill)
            .pressClick(scaleDown = 0.965f) { onPick(url) }
    ) {
        AsyncImage(
            model = url,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.62f to Color.Transparent,
                    1f to Color.Black.copy(alpha = 0.30f),
                )
            )
        )
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp)
                .height(23.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0x94141416))
                .padding(horizontal = 9.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text("设为封面", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun DeleteDialogContent(
    item: LoraItem,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    val ps = Ps
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier
            .padding(horizontal = 16.dp)
            .widthIn(max = 288.dp)
            .fillMaxWidth()
            .shadow(
                24.dp, shape,
                ambientColor = Color.Black.copy(alpha = 0.30f), spotColor = Color.Black.copy(alpha = 0.34f),
            )
            .clip(shape)
            .background(ps.sheetBg.copy(alpha = 1f))
    ) {
        Column(
            Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 20.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("删除此 Lora？", color = ps.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(
                "将从设备中同时删除该 LoRA 及其源文件：",
                color = ps.text2, fontSize = 12.5.sp, lineHeight = 19.sp, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                item.fileName,
                color = ps.text, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold,
                lineHeight = 18.sp, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                "删除后无法恢复。",
                color = ps.text2, fontSize = 12.5.sp, lineHeight = 19.sp, textAlign = TextAlign.Center,
            )
        }
        Box(Modifier.fillMaxWidth().height(0.5.dp).background(ps.sep))
        Row(Modifier.fillMaxWidth().height(46.dp)) {
            Box(
                Modifier.weight(1f).fillMaxHeight().pressClick(scaleDown = 0.97f) { onCancel() },
                contentAlignment = Alignment.Center,
            ) {
                Text("取消", color = ps.accent, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            }
            Box(Modifier.width(0.5.dp).fillMaxHeight().background(ps.sep))
            Box(
                Modifier.weight(1f).fillMaxHeight().pressClick(scaleDown = 0.97f) { onConfirm() },
                contentAlignment = Alignment.Center,
            ) {
                Text("删除", color = Color(0xFFFF3B30), fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
