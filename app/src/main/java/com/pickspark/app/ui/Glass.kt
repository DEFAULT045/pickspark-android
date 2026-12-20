package com.pickspark.app.ui

import android.graphics.ColorMatrixColorFilter
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import java.util.WeakHashMap
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.round
import kotlin.math.sin

/**
 * 小面积液态玻璃（底栏胶囊 / 顶栏按钮 / 生成 Dock chips）。
 *
 * 思路来自 DEFAULT045/olbyine-music 的 Backdrop.kt（原仓库 AGPL-3.0），其透镜 / 色散 / 高光 AGSL 移植自
 * Kyant0/AndroidLiquidGlass（Apache-2.0）。关键安全约束与 olbyine 一致：
 *  - 只对被采样的那一小块区域（自身尺寸 + 2 倍模糊 padding）做离屏录制与 RenderEffect，
 *    绝不对整屏或滚动大面板挂整屏模糊/着色器（那是之前闪退的根源）；
 *  - 模糊半径决定降采样倍率（≥24px → 1/4，≥10px → 1/2），静止时复用缓存的 RenderEffect；
 *  - API < 31 直接回退到半透明实色；AGSL 仅在 API 33+ 创建；所有着色器/效果创建都包了 runCatching；
 *  - 采样失败、坐标未就绪时同样回退到接近不透明的主题色，保证文字可读。
 */

/** 当前设备是否支持实时背景模糊（Android 12+） */
val GlassAvailable: Boolean get() = Build.VERSION.SDK_INT >= 31

@Stable
class BackdropSource {
    internal var layer: GraphicsLayer? = null
    internal var coordinates: LayoutCoordinates? = null
    internal var placement by mutableIntStateOf(0)
}

@Composable
fun rememberBackdropSource(): BackdropSource {
    val layer = rememberGraphicsLayer()
    return remember(layer) { BackdropSource().also { it.layer = layer } }
}

/** 把整块背景 + 内容录进一个共享 GraphicsLayer，供所有玻璃元素采样 */
fun Modifier.backdropSource(source: BackdropSource): Modifier = this
    .onGloballyPositioned {
        source.coordinates = it
        source.placement++
    }
    .drawWithContent {
        val layer = source.layer
        if (layer == null) {
            drawContent()
        } else {
            layer.record { this@drawWithContent.drawContent() }
            drawLayer(layer)
            // 内容每次重绘（滚动 / 切页 / 图片淡入）后通知玻璃元素下一帧重新采样，避免停在旧画面
            source.placement++
        }
    }

@Stable
data class GlassStyle(
    val cornerRadius: Dp,
    val blur: Dp,
    val tint: Color,
    val saturation: Float = 1.4f,
    val lens: Boolean = false,
    val refractionHeight: Dp = 16.dp,
    val refractionAmount: Dp = 16.dp,
    val dispersion: Boolean = false,
    val highlight: Color = Color.Transparent,
    val highlightWidth: Dp = 0.8.dp,
    val shadow: Dp = 0.dp,
    val fallback: Color = Color.White,
)

fun Modifier.glass(source: BackdropSource?, style: GlassStyle): Modifier = composed {
    if (source == null) return@composed this
    val effectLayer = rememberGraphicsLayer()
    val coordinates = remember { arrayOfNulls<LayoutCoordinates>(1) }
    var placement by remember { mutableIntStateOf(0) }
    val shaders = remember(style.lens, style.dispersion, style.highlight.alpha > 0f) {
        if (Build.VERSION.SDK_INT >= 33) {
            runCatching { GlassShaders(style.lens, style.dispersion, style.highlight.alpha > 0f) }.getOrNull()
        } else null
    }
    val shape = RoundedCornerShape(style.cornerRadius)
    this
        .then(
            if (style.shadow > 0.dp) Modifier.shadow(
                elevation = style.shadow, shape = shape, clip = false,
                ambientColor = Color.Black.copy(alpha = 0.26f),
                spotColor = Color.Black.copy(alpha = 0.30f),
            ) else Modifier
        )
        .clip(shape)
        .onGloballyPositioned {
            coordinates[0] = it
            placement++
        }
        .drawWithContent {
            placement
            source.placement
            val own = coordinates[0]
            val radius = style.cornerRadius.toPx().coerceIn(0f, size.minDimension / 2f)
            val region = Rect(0f, 0f, size.width, size.height)
            val sampled = try {
                drawGlassSample(effectLayer, source, own, style, radius, shaders, region)
            } catch (e: Exception) {
                false
            }
            if (sampled) {
                drawRect(style.tint)
            } else {
                drawRect(style.fallback.copy(alpha = maxOf(style.fallback.alpha, 0.97f)))
            }
            drawGlassHighlight(style, radius, shaders)
            drawContent()
        }
}

enum class BlurEdge { TOP, BOTTOM }

/**
 * 渐进模糊分界带：把 source（共享的内容 / 背景层）按多级模糊逐层叠加，越靠近边缘越糊，
 * 用来替代硬切边和分割线（底栏、顶栏）。思路移植自 olbyine Backdrop.kt 的 gradualBlur（原仓库 AGPL-3.0）。
 *
 * @param solid 靠边缘一侧保持满强度模糊的高度（底栏自身高度 / 状态栏+顶栏高度），其余部分为渐变过渡区
 * @param tint  叠在模糊上的主题底色，越靠边缘越浓，保证标题与图标可读
 */
fun Modifier.gradualBlur(
    source: BackdropSource?,
    edge: BlurEdge,
    strength: Dp = 18.dp,
    layers: Int = 4,
    tint: Color = Color.Transparent,
    solid: Dp = 0.dp,
): Modifier = composed {
    if (source == null) return@composed this
    val n = layers.coerceIn(2, 6)
    val levels = List(n) { rememberGraphicsLayer() }
    val coordinates = remember { arrayOfNulls<LayoutCoordinates>(1) }
    var placement by remember { mutableIntStateOf(0) }
    this
        .onGloballyPositioned {
            coordinates[0] = it
            placement++
        }
        .drawWithContent {
            drawContent()
            placement
            source.placement
            if (Build.VERSION.SDK_INT < 31 || size.height < 1f || size.width < 1f) return@drawWithContent
            val own = coordinates[0] ?: return@drawWithContent
            if (!own.isAttached) return@drawWithContent
            val full = Rect(0f, 0f, size.width, size.height)
            val h = size.height
            val ramp = (h - solid.toPx().coerceIn(0f, h)).coerceIn(1f, h)
            fun yAt(u: Float) = if (edge == BlurEdge.BOTTOM) u * ramp else h - u * ramp
            val strengthPx = strength.toPx().coerceAtLeast(0f)
            for (i in 0 until n) {
                val u0 = i.toFloat() / n
                val u1 = (i + 1f) / n
                // 指数曲线 (2^(4t)-1)/15 把强度拉开层次，逐层叠加成连续过渡
                val level = ((Math.pow(2.0, 4.0 * u1.toDouble()).toFloat() - 1f) / 15f).coerceIn(0f, 1f)
                val blurPx = strengthPx * level
                if (blurPx < 0.5f) continue
                drawContext.canvas.saveLayer(full, Paint())
                val sampled = try {
                    drawBlurBand(levels[i], source, own, blurPx, full)
                } catch (e: Exception) {
                    false
                }
                if (sampled) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            0f to Color.Transparent,
                            1f to Color.Black,
                            startY = yAt(u0),
                            endY = yAt(u1),
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                }
                drawContext.canvas.restore()
            }
            if (tint.alpha > 0f) {
                // 五次平滑曲线：头部尾部都很软，不会出现明显的明暗分界
                val stops = Array(9) { k ->
                    val u = k / 8f
                    val a = u * u * u * (u * (u * 6f - 15f) + 10f)
                    u to tint.copy(alpha = tint.alpha * a)
                }
                drawRect(
                    brush = Brush.verticalGradient(*stops, startY = yAt(0f), endY = yAt(1f)),
                )
            }
        }
}

private val bandBlurStyle = GlassStyle(
    cornerRadius = 0.dp, blur = 0.dp, tint = Color.Transparent, saturation = 1.08f,
)

/** 把 source 中对应本区域的一块按缩放 + 模糊画回来，供渐进模糊带逐层采样 */
private fun DrawScope.drawBlurBand(
    effectLayer: GraphicsLayer,
    source: BackdropSource,
    own: LayoutCoordinates,
    blurPx: Float,
    region: Rect,
): Boolean {
    if (Build.VERSION.SDK_INT < 31) return false
    val layer = source.layer ?: return false
    val coordinates = source.coordinates ?: return false
    if (!coordinates.isAttached) return false
    val origin = coordinates.localPositionOf(own, Offset.Zero)
    val scaleX = (coordinates.localPositionOf(own, Offset(1f, 0f)).x - origin.x).takeIf { abs(it) > 0.01f } ?: 1f
    val scaleY = (coordinates.localPositionOf(own, Offset(0f, 1f)).y - origin.y).takeIf { abs(it) > 0.01f } ?: 1f
    val padding = ceil(maxOf(blurPx * 2f, 2f)).toInt()
    val left = region.left.toInt()
    val top = region.top.toInt()
    val width = ceil(region.width).toInt().coerceAtLeast(1)
    val height = ceil(region.height).toInt().coerceAtLeast(1)
    val outW = width + padding * 2
    val outH = height + padding * 2
    val down = when {
        blurPx >= 24f -> 0.25f
        blurPx >= 10f -> 0.5f
        else -> 1f
    }

    fun recordInto(size: IntSize, scaleDown: Float) {
        effectLayer.record(size = size) {
            scale(scaleDown, scaleDown, pivot = Offset.Zero) {
                translate((padding - left).toFloat(), (padding - top).toFloat()) {
                    scale(1f / scaleX, 1f / scaleY, pivot = Offset.Zero) {
                        translate(-origin.x, -origin.y) { drawLayer(layer) }
                    }
                }
            }
        }
    }

    val effect = try {
        cachedBlurEffect(effectLayer, bandBlurStyle, blurPx * down)
    } catch (e: Exception) {
        null
    }
    if (effect == null) {
        effectLayer.renderEffect = null
        effectLayer.topLeft = IntOffset(left - padding, top - padding)
        recordInto(IntSize(outW, outH), 1f)
        drawLayer(effectLayer)
        return true
    }
    if (down < 1f) {
        val sw = ceil(outW * down).toInt().coerceAtLeast(1)
        val sh = ceil(outH * down).toInt().coerceAtLeast(1)
        effectLayer.renderEffect = effect
        effectLayer.topLeft = IntOffset.Zero
        recordInto(IntSize(sw, sh), down)
        translate((left - padding).toFloat(), (top - padding).toFloat()) {
            scale(1f / down, 1f / down, pivot = Offset.Zero) { drawLayer(effectLayer) }
        }
        return true
    }
    effectLayer.renderEffect = effect
    effectLayer.topLeft = IntOffset(left - padding, top - padding)
    recordInto(IntSize(outW, outH), 1f)
    drawLayer(effectLayer)
    return true
}

private fun DrawScope.drawGlassHighlight(style: GlassStyle, radius: Float, shaders: GlassShaders?) {
    if (style.highlight.alpha <= 0f) return
    if (Build.VERSION.SDK_INT >= 33 && shaders?.highlight != null) {
        val c = style.highlight
        val ready = runCatching {
            shaders.highlight.setFloatUniform("size", size.width, size.height)
            shaders.highlight.setFloatUniform("radius", radius)
            shaders.highlight.setFloatUniform("lightDir", LIGHT_X, LIGHT_Y)
            shaders.highlight.setFloatUniform("falloff", 1f)
            shaders.highlight.setFloatUniform("color", c.red, c.green, c.blue, c.alpha)
        }.isSuccess
        if (ready) {
            drawRoundRect(
                brush = ShaderBrush(shaders.highlight),
                cornerRadius = CornerRadius(radius),
                style = Stroke(style.highlightWidth.toPx() * 2f),
                blendMode = BlendMode.Plus,
            )
            return
        }
    }
    // API 31/32 或着色器不可用：用一圈淡描边模拟高光
    drawRoundRect(
        color = style.highlight.copy(alpha = style.highlight.alpha * 0.45f),
        cornerRadius = CornerRadius(radius),
        style = Stroke(style.highlightWidth.toPx().coerceAtLeast(1f)),
    )
}

private fun DrawScope.drawGlassSample(
    effectLayer: GraphicsLayer,
    source: BackdropSource,
    own: LayoutCoordinates?,
    style: GlassStyle,
    radius: Float,
    shaders: GlassShaders?,
    region: Rect,
): Boolean {
    if (own == null || !own.isAttached) return false
    if (Build.VERSION.SDK_INT < 31) return false
    val layer = source.layer ?: return false
    val coordinates = source.coordinates ?: return false
    if (!coordinates.isAttached) return false
    val origin = coordinates.localPositionOf(own, Offset.Zero)
    val scaleX = (coordinates.localPositionOf(own, Offset(1f, 0f)).x - origin.x).takeIf { abs(it) > 0.01f } ?: 1f
    val scaleY = (coordinates.localPositionOf(own, Offset(0f, 1f)).y - origin.y).takeIf { abs(it) > 0.01f } ?: 1f
    val blurPx = style.blur.toPx()
    val padding = ceil(maxOf(blurPx * 2f, 2f)).toInt()
    val left = region.left.toInt()
    val top = region.top.toInt()
    val width = ceil(region.width).toInt().coerceAtLeast(1)
    val height = ceil(region.height).toInt().coerceAtLeast(1)
    val outW = width + padding * 2
    val outH = height + padding * 2

    fun recordInto(size: IntSize, down: Float, target: GraphicsLayer) {
        target.record(size = size) {
            scale(down, down, pivot = Offset.Zero) {
                translate((padding - left).toFloat(), (padding - top).toFloat()) {
                    scale(1f / scaleX, 1f / scaleY, pivot = Offset.Zero) {
                        translate(-origin.x, -origin.y) { drawLayer(layer) }
                    }
                }
            }
        }
    }

    val lensActive = Build.VERSION.SDK_INT >= 33 && style.lens && shaders?.lens != null
    if (lensActive) {
        val effect = try {
            cachedLensEffect(effectLayer, style, blurPx, left - padding, top - padding, shaders!!, radius, width.toFloat(), height.toFloat())
        } catch (e: Exception) {
            null
        }
        if (effect != null) {
            effectLayer.renderEffect = effect
            effectLayer.topLeft = IntOffset(left - padding, top - padding)
            recordInto(IntSize(outW, outH), 1f, effectLayer)
            drawLayer(effectLayer)
            return true
        }
    }

    val down = when {
        blurPx >= 24f -> 0.25f
        blurPx >= 10f -> 0.5f
        else -> 1f
    }
    val effect = try {
        cachedBlurEffect(effectLayer, style, blurPx * down)
    } catch (e: Exception) {
        null
    }
    if (effect == null) {
        // 连模糊效果都建不出来：按原分辨率直接抠一块贴回来，至少还有半透明底
        effectLayer.renderEffect = null
        effectLayer.topLeft = IntOffset(left - padding, top - padding)
        recordInto(IntSize(outW, outH), 1f, effectLayer)
        drawLayer(effectLayer)
        return true
    }
    if (down < 1f) {
        val sw = ceil(outW * down).toInt().coerceAtLeast(1)
        val sh = ceil(outH * down).toInt().coerceAtLeast(1)
        effectLayer.renderEffect = effect
        effectLayer.topLeft = IntOffset.Zero
        recordInto(IntSize(sw, sh), down, effectLayer)
        translate((left - padding).toFloat(), (top - padding).toFloat()) {
            scale(1f / down, 1f / down, pivot = Offset.Zero) { drawLayer(effectLayer) }
        }
        return true
    }
    effectLayer.renderEffect = effect
    effectLayer.topLeft = IntOffset(left - padding, top - padding)
    recordInto(IntSize(outW, outH), 1f, effectLayer)
    drawLayer(effectLayer)
    return true
}

private class CachedEffect(val blur: Float, val saturation: Float, val effect: RenderEffect)
private val effectCache = WeakHashMap<GraphicsLayer, CachedEffect>()

@RequiresApi(31)
private fun cachedBlurEffect(layer: GraphicsLayer, style: GlassStyle, blurPx: Float): RenderEffect? {
    val rounded = round(blurPx * 4f) / 4f
    effectCache[layer]?.let { if (it.blur == rounded && it.saturation == style.saturation) return it.effect }
    val effect = runCatching {
        var e = android.graphics.RenderEffect.createColorFilterEffect(
            ColorMatrixColorFilter(saturationMatrix(style.saturation)),
        )
        if (rounded >= 1f) {
            e = android.graphics.RenderEffect.createBlurEffect(rounded, rounded, e, Shader.TileMode.CLAMP)
        }
        e.asComposeRenderEffect()
    }.getOrNull() ?: return null
    effectCache[layer] = CachedEffect(rounded, style.saturation, effect)
    return effect
}

private data class LensKey(
    val blur: Float, val offsetX: Int, val offsetY: Int, val width: Float, val height: Float,
    val radius: Float, val style: GlassStyle, val density: Float,
)

private class CachedLens(val key: LensKey, val effect: RenderEffect)
private val lensCache = WeakHashMap<GraphicsLayer, CachedLens>()

@RequiresApi(31)
private fun DrawScope.cachedLensEffect(
    layer: GraphicsLayer,
    style: GlassStyle,
    blurPx: Float,
    offsetX: Int,
    offsetY: Int,
    shaders: GlassShaders,
    radius: Float,
    width: Float,
    height: Float,
): RenderEffect? {
    val key = LensKey(
        round(blurPx * 4f) / 4f, offsetX, offsetY, width, height, radius, style, density,
    )
    lensCache[layer]?.let { if (it.key == key) return it.effect }
    val effect = runCatching {
        var effect: android.graphics.RenderEffect = android.graphics.RenderEffect.createColorFilterEffect(
            ColorMatrixColorFilter(saturationMatrix(style.saturation)),
        )
        if (key.blur >= 1f) {
            effect = android.graphics.RenderEffect.createBlurEffect(key.blur, key.blur, effect, Shader.TileMode.CLAMP)
        }
        if (Build.VERSION.SDK_INT >= 33) {
            val lens = shaders.lens
            if (lens != null) {
                lens.setFloatUniform("size", width, height)
                lens.setFloatUniform("offset", offsetX.toFloat(), offsetY.toFloat())
                lens.setFloatUniform("radius", radius)
                val rh = style.refractionHeight.toPx().coerceIn(1f, minOf(width, height) / 2f)
                lens.setFloatUniform("refractionHeight", rh)
                lens.setFloatUniform("refractionAmount", -style.refractionAmount.toPx())
                lens.setFloatUniform("depthEffect", 0f)
                // 非色散着色器里没有用到 chromaticAberration，避免对被编译器裁掉的 uniform 赋值抛异常
                if (style.dispersion) lens.setFloatUniform("chromaticAberration", 1f)
                val lensEffect = android.graphics.RenderEffect.createRuntimeShaderEffect(lens, "content")
                effect = android.graphics.RenderEffect.createChainEffect(lensEffect, effect)
            }
        }
        effect.asComposeRenderEffect()
    }.getOrNull() ?: return null
    lensCache[layer] = CachedLens(key, effect)
    return effect
}

private fun saturationMatrix(saturation: Float): FloatArray {
    val inv = 1f - saturation
    val r = 0.213f * inv
    val g = 0.715f * inv
    val b = 0.072f * inv
    val s = saturation
    return floatArrayOf(
        r + s, g, b, 0f, 0f,
        r, g + s, b, 0f, 0f,
        r, g, b + s, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )
}

private val LIGHT_X = cos(Math.toRadians(45.0)).toFloat()
private val LIGHT_Y = sin(Math.toRadians(45.0)).toFloat()

@RequiresApi(33)
private class GlassShaders(lens: Boolean, dispersion: Boolean, highlight: Boolean) {
    val lens: RuntimeShader? = if (lens) RuntimeShader(if (dispersion) LENS_DISPERSION_AGSL else LENS_AGSL) else null
    val highlight: RuntimeShader? = if (highlight) RuntimeShader(HIGHLIGHT_AGSL) else null
}

private const val ROUNDED_RECT_SDF = """
float sdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    float outside = length(max(cornerCoord, 0.0)) - radius;
    float inside = min(max(cornerCoord.x, cornerCoord.y), 0.0);
    return outside + inside;
}

float2 gradSdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    if (cornerCoord.x >= 0.0 || cornerCoord.y >= 0.0) {
        return sign(coord) * normalize(max(cornerCoord, 0.0));
    } else {
        float gradX = step(cornerCoord.y, cornerCoord.x);
        return sign(coord) * float2(gradX, 1.0 - gradX);
    }
}

float circleMap(float x) {
    return 1.0 - sqrt(1.0 - x * x);
}
"""

private const val LENS_UNIFORMS = """
uniform shader content;
uniform float2 size;
uniform float2 offset;
uniform float radius;
uniform float refractionHeight;
uniform float refractionAmount;
uniform float chromaticAberration;
uniform float depthEffect;
"""

private const val LENS_AGSL = LENS_UNIFORMS + ROUNDED_RECT_SDF + """
half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centeredCoord = (coord + offset) - halfSize;
    float sd = sdRoundedRect(centeredCoord, halfSize, radius);
    if (-sd >= refractionHeight) {
        return content.eval(coord);
    }
    sd = min(sd, 0.0);
    float d = circleMap(1.0 - -sd / refractionHeight) * refractionAmount;
    float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
    float2 grad = normalize(gradSdRoundedRect(centeredCoord, halfSize, gradRadius) + depthEffect * normalize(centeredCoord));
    return content.eval(coord + d * grad);
}
"""

private const val LENS_DISPERSION_AGSL = LENS_UNIFORMS + ROUNDED_RECT_SDF + """
half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centeredCoord = (coord + offset) - halfSize;
    float sd = sdRoundedRect(centeredCoord, halfSize, radius);
    if (-sd >= refractionHeight) {
        return content.eval(coord);
    }
    sd = min(sd, 0.0);
    float d = circleMap(1.0 - -sd / refractionHeight) * refractionAmount;
    float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
    float2 grad = normalize(gradSdRoundedRect(centeredCoord, halfSize, gradRadius) + depthEffect * normalize(centeredCoord));
    float2 refractedCoord = coord + d * grad;
    float dispersionIntensity = chromaticAberration *
        ((centeredCoord.x * centeredCoord.y) / (halfSize.x * halfSize.y));
    float2 dispersedCoord = d * grad * dispersionIntensity;

    half4 color = half4(0.0);
    half4 red = content.eval(refractedCoord + dispersedCoord);
    color.r += red.r / 3.5;
    color.a += red.a / 7.0;
    half4 orange = content.eval(refractedCoord + dispersedCoord * (2.0 / 3.0));
    color.r += orange.r / 3.5;
    color.g += orange.g / 7.0;
    color.a += orange.a / 7.0;
    half4 yellow = content.eval(refractedCoord + dispersedCoord * (1.0 / 3.0));
    color.r += yellow.r / 3.5;
    color.g += yellow.g / 3.5;
    color.a += yellow.a / 7.0;
    half4 green = content.eval(refractedCoord);
    color.g += green.g / 3.5;
    color.a += green.a / 7.0;
    half4 cyan = content.eval(refractedCoord - dispersedCoord * (1.0 / 3.0));
    color.g += cyan.g / 3.5;
    color.b += cyan.b / 3.0;
    color.a += cyan.a / 7.0;
    half4 blue = content.eval(refractedCoord - dispersedCoord * (2.0 / 3.0));
    color.b += blue.b / 3.0;
    color.a += blue.a / 7.0;
    half4 purple = content.eval(refractedCoord - dispersedCoord);
    color.r += purple.r / 7.0;
    color.b += purple.b / 3.0;
    color.a += purple.a / 7.0;
    return color;
}
"""

private const val HIGHLIGHT_AGSL = """
uniform float2 size;
uniform float radius;
uniform float2 lightDir;
uniform float falloff;
uniform half4 color;

float2 gradSdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    if (cornerCoord.x >= 0.0 || cornerCoord.y >= 0.0) {
        return sign(coord) * normalize(max(cornerCoord, 0.0));
    } else {
        float gradX = step(cornerCoord.y, cornerCoord.x);
        return sign(coord) * float2(gradX, 1.0 - gradX);
    }
}

half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centeredCoord = coord - halfSize;
    float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
    float2 grad = gradSdRoundedRect(centeredCoord, halfSize, gradRadius);
    float d = dot(grad, lightDir);
    float intensity = pow(abs(d), falloff);
    return color * half(intensity);
}
"""
