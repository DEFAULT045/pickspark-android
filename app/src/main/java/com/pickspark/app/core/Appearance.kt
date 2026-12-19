package com.pickspark.app.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject

/** 外观设置：背景图（本机文件路径）、缩放、取景位置、模糊、压暗 */
data class Appearance(
    val bg: String = "",
    val scale: Float = 1f,
    val x: Int = 50,
    val y: Int = 50,
    val blur: Int = 6,
    val dim: Int = 50,
)

object AppearanceCodec {
    fun toJson(a: Appearance): String = buildJsonObject {
        put("bg", JsonPrimitive(a.bg))
        put("scale", JsonPrimitive(a.scale.toDouble()))
        put("x", JsonPrimitive(a.x))
        put("y", JsonPrimitive(a.y))
        put("blur", JsonPrimitive(a.blur))
        put("dim", JsonPrimitive(a.dim))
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
