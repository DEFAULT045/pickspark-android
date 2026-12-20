package com.pickspark.app.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject

/** 外观设置：背景图（本机文件路径）、缩放、取景位置、模糊、压暗、按图自动配色 */
data class Appearance(
    val bg: String = "",
    val scale: Float = 1f,
    val x: Int = 50,
    val y: Int = 50,
    val blur: Int = 6,
    val dim: Int = 50,
    val autoTone: Boolean = true,
)

object AppearanceCodec {
    fun toJson(a: Appearance): String = buildJsonObject {
        put("bg", JsonPrimitive(a.bg))
        put("scale", JsonPrimitive(a.scale.toDouble()))
        put("x", JsonPrimitive(a.x))
        put("y", JsonPrimitive(a.y))
        put("blur", JsonPrimitive(a.blur))
        put("dim", JsonPrimitive(a.dim))
        put("autoTone", JsonPrimitive(a.autoTone))
    }.toString()

    fun fromJson(raw: String?): Appearance {
        if (raw.isNullOrBlank()) return Appearance()
        return try {
            val o = Json.parseToJsonElement(raw).jsonObject
            val d = Appearance()
            Appearance(
                bg = o["bg"]?.let { (it as? JsonPrimitive)?.contentOrNull } ?: d.bg,
                scale = ((o["scale"] as? JsonPrimitive)?.floatOrNull ?: d.scale).coerceIn(1f, 2.6f),
                x = ((o["x"] as? JsonPrimitive)?.intOrNull ?: d.x).coerceIn(0, 100),
                y = ((o["y"] as? JsonPrimitive)?.intOrNull ?: d.y).coerceIn(0, 100),
                blur = ((o["blur"] as? JsonPrimitive)?.intOrNull ?: d.blur).coerceIn(0, 30),
                dim = ((o["dim"] as? JsonPrimitive)?.intOrNull ?: d.dim).coerceIn(0, 85),
                autoTone = (o["autoTone"] as? JsonPrimitive)?.booleanOrNull ?: d.autoTone,
            )
        } catch (e: Exception) {
            Appearance()
        }
    }
}

/** 按需采样读取本机背景图（避免整张原图解进内存） */
fun decodeSampledBitmap(path: String, maxSide: Int = 1440): android.graphics.Bitmap? {
    if (path.isEmpty()) return null
    return try {
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var ss = 1
        val big = maxOf(bounds.outWidth, bounds.outHeight)
        while (big / ss > maxSide) ss *= 2
        val opts = android.graphics.BitmapFactory.Options().apply {
            inSampleSize = ss
            inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
        }
        android.graphics.BitmapFactory.decodeFile(path, opts)
    } catch (e: Exception) {
        null
    } catch (e: OutOfMemoryError) {
        null
    }
}


/** 背景图色调分析结果：dark 表示该用深色界面（浅色文字），scrim 为自动遮罩不透明度（0..0.86） */
data class BgTone(val luma: Float, val dark: Boolean, val scrim: Float) {
    val light: Boolean get() = !dark
}

/**
 * 按背景图明暗自动配色：
 *  - 偏亮图 → 浅色界面 + 纸色雾化（把有效亮度抬到安全区，保证深色文字可读）
 *  - 偏暗图 → 深色界面 + 黑雾压暗（把有效亮度压到安全区，保证浅色文字可读）
 * 纯函数部分不依赖 Android，便于单测。
 */
object BgToneAnalyzer {
    const val DARK_THRESHOLD = 0.52f
    const val PAPER_LUMA = 0.95f
    const val LIGHT_TARGET = 0.86f
    const val DARK_TARGET = 0.20f
    const val MIN_SCRIM = 0.08f
    const val MAX_SCRIM = 0.86f

    fun lumaOf(argb: Int): Float {
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        return (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f
    }

    fun averageLuma(pixels: IntArray): Float {
        if (pixels.isEmpty()) return 0.5f
        var sum = 0f
        var n = 0
        for (p in pixels) {
            if (((p ushr 24) and 0xFF) < 16) continue
            sum += lumaOf(p)
            n++
        }
        return if (n == 0) 0.5f else (sum / n).coerceIn(0f, 1f)
    }

    fun fromLuma(luma: Float): BgTone {
        val l = luma.coerceIn(0f, 1f)
        val dark = l < DARK_THRESHOLD
        return if (!dark) {
            // 向纸色混合：有效亮度 = l*(1-a) + PAPER_LUMA*a → 解出 a；本身就足够亮时不遮罩
            val a = if (l >= LIGHT_TARGET) 0f else ((LIGHT_TARGET - l) / (PAPER_LUMA - l)).coerceIn(0f, MAX_SCRIM)
            BgTone(l, false, a)
        } else {
            // 向黑色混合：有效亮度 = l*(1-a) → 解出 a
            val a = ((l - DARK_TARGET) / l.coerceAtLeast(0.02f)).coerceIn(MIN_SCRIM, MAX_SCRIM)
            BgTone(l, true, a)
        }
    }

    fun fromPixels(pixels: IntArray): BgTone = fromLuma(averageLuma(pixels))
}

/** 读取本机背景图：缩到 96px 内取样分析明暗，内存开销可忽略 */
fun analyzeBgTone(path: String): BgTone? {
    if (path.isEmpty()) return null
    val bmp = decodeSampledBitmap(path, 96) ?: return null
    return try {
        val w = bmp.width
        val h = bmp.height
        if (w <= 0 || h <= 0) return null
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)
        BgToneAnalyzer.fromPixels(pixels)
    } catch (e: Exception) {
        null
    } finally {
        runCatching { bmp.recycle() }
    }
}
