package com.pickspark.app.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pickspark.app.AppState
import com.pickspark.app.core.LoraItem
import com.pickspark.app.core.displayName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * 全屏「触发词」设置页：
 * - 从被选中的 LoRA 卡片位置与尺寸弹簧放大到全屏（圆角逐渐收平）
 * - 背景为 Apple Music 流光（Fluid-Background-Lab-YJ 模式 A：封面/程序化色图复制多层旋转 + 模糊 + 提饱和）
 * - 中间输入框，下方确认保存；返回 / 保存时原路缩回卡片
 */
@Composable
fun LoraTriggerOverlay(
    state: AppState,
    item: LoraItem,
    from: Rect,
    modifier: Modifier = Modifier,
) {
    val reduce = LocalReduceMotion.current
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    var rootSize by remember { mutableStateOf(IntSize.Zero) }
    var input by remember(item.uri) { mutableStateOf(item.trigger) }
    // t：放大进度（卡片 → 全屏）；flow：放大完成后流光淡入与黑色变浅的进度
    val t = remember(item.uri) { Animatable(if (reduce) 1f else 0f) }
    val flow = remember(item.uri) { Animatable(if (reduce) 1f else 0f) }
    var zoomed by remember(item.uri) { mutableStateOf(reduce) }
    var closing by remember(item.uri) { mutableStateOf(false) }

    LaunchedEffect(item.uri) {
        if (!reduce) {
            t.animateTo(1f, PsMotion.appleSpring(response = 0.52f, damping = 0.78f))
        }
        zoomed = true
        if (!reduce) flow.animateTo(1f, tween(460, easing = PsMotion.EaseOut))
    }

    fun finish(commit: Boolean) {
        if (closing) return
        closing = true
        if (reduce) {
            if (commit) state.saveLoraTrigger(item.uri, input) else state.closeLoraTrigger()
            return
        }
        scope.launch {
            launch { flow.animateTo(0f, tween(200, easing = PsMotion.EaseInOut)) }
            t.animateTo(0f, tween(230, easing = PsMotion.EaseInOut))
            if (commit) state.saveLoraTrigger(item.uri, input) else state.closeLoraTrigger()
        }
    }

    BackHandler(enabled = !closing) { finish(false) }

    Box(modifier.fillMaxSize().onSizeChanged { rootSize = it }) {
        // 吃掉空白处点击，避免动画过程中误触下层
        Box(
            Modifier.fillMaxSize().clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {}
        )
        if (Build.VERSION.SDK_INT < 31) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = 0.32f * t.value.coerceIn(0f, 1f) * (1f - flow.value.coerceIn(0f, 1f))
                    }
                    .background(Color.Black)
            )
        }
        val size = rootSize
        if (size.width > 0 && size.height > 0) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = t.value.coerceIn(0f, 1.05f)
                        val pc = p.coerceIn(0f, 1f)
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        val sx0 = if (from.width > 0f) (from.width / w).coerceIn(0.05f, 1f) else 1f
                        val sy0 = if (from.height > 0f) (from.height / h).coerceIn(0.05f, 1f) else 1f
                        scaleX = sx0 + (1f - sx0) * pc
                        scaleY = sy0 + (1f - sy0) * pc
                        translationX = from.left * (1f - pc)
                        translationY = from.top * (1f - pc)
                        transformOrigin = TransformOrigin(0f, 0f)
                        shape = RoundedCornerShape((22f * (1f - pc)).dp)
                        clip = true
                    }
            ) {
                // 封面打底：放大阶段只显示静态图；全屏后才淡入并启动 Apple Music 流光
                // 动画进度全部在图层 / 绘制阶段读取，避免每帧重组整页（动画更顺滑）
                LoraFluidBackground(
                    item, Modifier.fillMaxSize(), flowing = zoomed, flowAlpha = { flow.value },
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = flow.value.coerceIn(0f, 1f) }
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.26f),
                                0.40f to Color.Transparent,
                                1f to Color.Black.copy(alpha = 0.52f),
                            )
                        )
                )
                // 放大时背景逐渐变黑（0 → 1）；放大结束后黑色变浅（1 → 0.22）露出流光
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = loraTriggerMaskAlpha(t.value, flow.value) }
                        .background(Color.Black)
                )
                Column(
                    Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .imePadding()
                        .graphicsLayer { alpha = loraTriggerUiAlpha(flow.value) }
                        .padding(horizontal = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.28f))
                                .border(1.dp, Color.White.copy(alpha = 0.26f), CircleShape)
                                .pressClick(enabled = !closing, scaleDown = 0.92f) { finish(false) }
                                .semantics { contentDescription = "返回" },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.ArrowBack, null, tint = Color.White, modifier = Modifier.size(19.dp))
                        }
                        Spacer(Modifier.weight(1f))
                        Row(
                            Modifier
                                .height(30.dp)
                                .clip(RoundedCornerShape(15.dp))
                                .background(Color.Black.copy(alpha = 0.26f))
                                .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(15.dp))
                                .padding(horizontal = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .border(1.4.dp, Color.White.copy(alpha = 0.92f), CircleShape)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("LoRA 触发词", color = Color.White.copy(alpha = 0.92f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Column(
                        Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f))
                                .border(1.dp, Color.White.copy(alpha = 0.34f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Bolt, null, tint = Color.White, modifier = Modifier.size(27.dp))
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(
                            "触发词",
                            color = Color.White.copy(alpha = 0.74f),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.4.sp,
                        )
                        Spacer(Modifier.height(7.dp))
                        Text(
                            item.displayName,
                            color = Color.White,
                            fontSize = 25.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.5).sp,
                            lineHeight = 30.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "输入这个 LoRA 的触发词。生成提示词时会自动放到最前面，与其他标签用英文逗号分隔。",
                            color = Color.White.copy(alpha = 0.74f),
                            fontSize = 12.5.sp,
                            lineHeight = 19.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp),
                        )
                        Spacer(Modifier.height(24.dp))
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                                .background(Color.Black.copy(alpha = 0.28f))
                                .border(1.dp, Color.White.copy(alpha = 0.30f), RoundedCornerShape(22.dp))
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            BasicTextField(
                                value = input,
                                onValueChange = { if (it.length <= 300) input = it },
                                textStyle = TextStyle(
                                    color = Color.White,
                                    fontSize = 17.sp,
                                    lineHeight = 24.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                cursorBrush = SolidColor(Color.White),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 62.dp)
                                    .semantics { contentDescription = "触发词输入框" },
                                decorationBox = { inner ->
                                    Box(contentAlignment = Alignment.TopStart) {
                                        if (input.isEmpty()) {
                                            Text(
                                                "例如：my_style, trigger_word",
                                                color = Color.White.copy(alpha = 0.46f),
                                                fontSize = 16.sp,
                                                lineHeight = 24.sp,
                                            )
                                        }
                                        inner()
                                    }
                                },
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            if (input.isBlank()) "留空保存即可清除触发词" else "每个 LoRA 的触发词会作为一个独立标签",
                            color = Color.White.copy(alpha = 0.62f),
                            fontSize = 11.5.sp,
                        )
                    }

                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .clip(RoundedCornerShape(27.dp))
                            .background(Color.White)
                            .pressClick(enabled = !closing, scaleDown = 0.97f) {
                                PsHaptics.confirm(view)
                                finish(true)
                            }
                            .semantics { contentDescription = "确认保存" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Check, null, tint = Color(0xFF141417), modifier = Modifier.size(19.dp))
                            Spacer(Modifier.width(7.dp))
                            Text("确认保存", color = Color(0xFF141417), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                }
            }
        }
    }
}

/**
 * 触发词页遮罩不透明度：
 * - 放大阶段（flow = 0）：随 zoom 从 0 增到 1，背景逐渐变黑
 * - 放大完成后（zoom = 1）：随 flow 从 1 降到 0.22，黑色变浅露出流光
 */
internal fun loraTriggerMaskAlpha(zoom: Float, flow: Float): Float =
    (1f - 0.78f * flow.coerceIn(0f, 1f)) * zoom.coerceIn(0f, 1f)

/** 触发词页界面内容淡入：等放大完成、黑色开始变浅后（flow > 0.35）才出现 */
internal fun loraTriggerUiAlpha(flow: Float): Float =
    ((flow.coerceIn(0f, 1f) - 0.35f) / 0.65f).coerceIn(0f, 1f)

/* ==================== Apple Music 流光（模式 A） ==================== */

/**
 * Fluid-Background-Lab-YJ 模式 A（Apple Music 流光原版观感）：
 * 封面图（无封面时按名称生成程序化色图）复制多层按不同周期 / 方向旋转，
 * 整体做 30dp 实时模糊、提饱和、略压暗；颜色全部来自封面，持续缓慢流动。
 * 该背景只挂在独立的触发词全屏页内部，页面不打开时完全不会创建（无额外开销）。
 */
@Composable
fun LoraFluidBackground(
    item: LoraItem,
    modifier: Modifier = Modifier,
    flowing: Boolean = true,
    flowAlpha: () -> Float = { 1f },
) {
    val reduce = LocalReduceMotion.current
    val bitmap = rememberFluidBitmap(item)
    val satFilter = remember { ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.7f) }) }
    val transition = rememberInfiniteTransition(label = "loraFluid")
    // 保留 State 对象，在 Canvas 的绘制阶段读取：每帧只重绘不重组
    val a1 = transition.animateFloat(
        0f, 360f,
        infiniteRepeatable(tween(if (reduce) 900000 else 38000, easing = LinearEasing), RepeatMode.Restart),
        label = "fluidA1",
    )
    val a2 = transition.animateFloat(
        0f, -360f,
        infiniteRepeatable(tween(if (reduce) 900000 else 52000, easing = LinearEasing), RepeatMode.Restart),
        label = "fluidA2",
    )
    val a3 = transition.animateFloat(
        0f, 360f,
        infiniteRepeatable(tween(if (reduce) 900000 else 44000, easing = LinearEasing), RepeatMode.Restart),
        label = "fluidA3",
    )
    val a4 = transition.animateFloat(
        0f, -360f,
        infiniteRepeatable(tween(if (reduce) 900000 else 27000, easing = LinearEasing), RepeatMode.Restart),
        label = "fluidA4",
    )

    BoxWithConstraints(modifier.fillMaxSize().clipToBounds()) {
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                scaleX = 1.25f
                scaleY = 1.25f
                // 原版流光：整层 30dp 高斯模糊（仅当触发词页打开时才存在）
                if (Build.VERSION.SDK_INT >= 31) {
                    val r = 30f * density
                    renderEffect = BlurEffect(r, r, TileMode.Clamp)
                }
            }
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                if (w <= 0f || h <= 0f) return@Canvas
                // 静态封面打底，避免露黑
                drawImage(
                    image = bitmap,
                    dstSize = IntSize(w.roundToInt(), h.roundToInt()),
                    colorFilter = satFilter,
                    filterQuality = FilterQuality.Low,
                )
                // 放大阶段只显示静态封面；放大结束后旋转层随 flowAlpha 淡入，启动 Apple 流光
                if (flowing) {
                    val layerAlpha = flowAlpha().coerceIn(0f, 1f)
                    if (layerAlpha > 0f) {
                        fun layer(angle: Float, left: Float, top: Float, side: Float) {
                            val s = side.coerceAtLeast(1f)
                            val cx = left + s / 2f
                            val cy = top + s / 2f
                            withTransform({
                                translate(cx, cy)
                                rotate(angle, pivot = Offset.Zero)
                                translate(-cx, -cy)
                            }) {
                                drawImage(
                                    image = bitmap,
                                    dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                                    dstSize = IntSize(s.roundToInt(), s.roundToInt()),
                                    colorFilter = satFilter,
                                    filterQuality = FilterQuality.Low,
                                    alpha = layerAlpha,
                                )
                            }
                        }
                        // 与原实现相同的几层旋转构图：左右上下错开、尺寸与转向不一
                        layer(a1.value, -0.18f * w, -0.28f * h, 0.85f * w)
                        layer(a2.value, 0.44f * w, -0.12f * h, 0.78f * w)
                        layer(a3.value, 0.12f * w, h + 0.32f * h - 0.95f * w, 0.95f * w)
                        layer(a4.value, 0.28f * w, 0.12f * h, 0.55f * w)
                    }
                }
            }
        }
        // 略压暗（原效果 brightness 0.9）
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.10f)))
    }
}

@Composable
private fun rememberFluidBitmap(item: LoraItem): ImageBitmap {
    val fallback = remember(item.name) { proceduralFluidBitmap(item.name) }
    val loaded by produceState<ImageBitmap?>(initialValue = null, item.cover) {
        if (item.cover.isEmpty() || item.cover.startsWith("http")) {
            value = null
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(item.cover, bounds)
                val sample = maxOf(1, minOf(bounds.outWidth, bounds.outHeight) / 72)
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val src = BitmapFactory.decodeFile(item.cover, opts) ?: return@runCatching null
                val scaled = Bitmap.createScaledBitmap(src, 72, 72, true)
                if (scaled !== src) src.recycle()
                scaled.asImageBitmap()
            }.getOrNull()
        }
    }
    return loaded ?: fallback
}

/** 没有封面时按 LoRA 名称生成一张柔和的多色色图，作为流光颜色来源 */
private fun proceduralFluidBitmap(seed: String): ImageBitmap {
    val size = 72
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val hash = seed.hashCode()
    fun hue(shift: Int): Float = (((hash ushr shift) and 0x7FFFFFFF) % 360).toFloat()
    val c0 = android.graphics.Color.HSVToColor(floatArrayOf(hue(0), 0.72f, 0.86f))
    val c1 = android.graphics.Color.HSVToColor(floatArrayOf(hue(9), 0.68f, 0.80f))
    val c2 = android.graphics.Color.HSVToColor(floatArrayOf(hue(17), 0.78f, 0.64f))
    val c3 = android.graphics.Color.HSVToColor(floatArrayOf(hue(23), 0.70f, 0.95f))
    canvas.drawColor(c0)
    val paint = Paint().apply { isAntiAlias = true }
    fun blob(cx: Float, cy: Float, radius: Float, color: Int) {
        paint.shader = RadialGradient(
            cx, cy, radius,
            intArrayOf(color, color and 0x00FFFFFF),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
    }
    blob(size * 0.22f, size * 0.28f, size * 0.66f, c1)
    blob(size * 0.82f, size * 0.72f, size * 0.58f, c2)
    blob(size * 0.56f, size * 0.16f, size * 0.42f, c3)
    paint.shader = null
    return bmp.asImageBitmap()
}
