package com.pickspark.app.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class SeriesMap(
    val aliases: Map<String, String> = emptyMap(),
    val roles: Map<String, String> = emptyMap(),
    val kinds: Map<String, String> = emptyMap(),
)

data class StyleItem(val name: String, val desc: String, val tag: String, val img: String)

data class PaletteColor(val en: String, val zh: String, val long: String, val hex: String)
data class ExtraColor(val zh: String = "", val long: String = "", val hex: String = "")
data class ColorVariant(val en: String = "", val zh: String = "", val colorZh: String = "", val hex: String = "")
data class ColorGroup(
    val id: String,
    val en: String,
    val baseEn: String,
    val rep: String,
    val zh: String,
    val cat: String,
    val sub: String,
    val variants: LinkedHashMap<String, ColorVariant>,
) {
    var count: Int = 0
}

data class ColorGroupsData(
    val palette: List<PaletteColor> = emptyList(),
    val extras: Map<String, ExtraColor> = emptyMap(),
    val groups: List<ColorGroup> = emptyList(),
)

internal fun JsonObject.str(k: String): String = this[k]?.let { el -> if (el is JsonNull) null else el.jsonPrimitive.contentOrNull } ?: ""
internal fun JsonObject.bool(k: String): Boolean = this[k]?.jsonPrimitive?.booleanOrNull ?: false
internal fun JsonObject.num(k: String): Double? = this[k]?.jsonPrimitive?.doubleOrNull ?: null
internal fun JsonObject.strList(k: String): List<String> =
    (this[k] as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList()
internal fun JsonObject.obj(k: String): JsonObject? = (this[k] as? JsonObject)
internal fun JsonObject.arr(k: String): JsonArray? = this[k] as? JsonArray

object DataParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parseApp(o: JsonObject): AppInfo = AppInfo(
        hair = o.str("hair"), eyes = o.str("eyes"), outfit = o.str("outfit"), body = o.str("body"), chest = o.str("chest"),
        hair_en = o.strList("hair_en"), eyes_en = o.strList("eyes_en"), outfit_en = o.strList("outfit_en"),
    )

    fun entry(o: JsonObject): TagEntry = TagEntry(
        zh = o.str("zh"), en = o.str("en"), cat = o.str("cat"), sub = o.str("sub"), nsfw = o.bool("nsfw"),
        app = o.obj("app")?.let { parseApp(it) },
    )

    fun parseTags(tagsJson: String): List<TagEntry> {
        val root = json.parseToJsonElement(tagsJson).jsonObject
        return (root["tags"] as JsonArray).map { entry(it.jsonObject) }
    }

    fun parseExtra(text: String): List<TagEntry> =
        json.parseToJsonElement(text).jsonArray.map { entry(it.jsonObject) }

    fun parseCharsApp(text: String): Map<String, CharsAppEntry> {
        val obj = json.parseToJsonElement(text).jsonObject
        val out = LinkedHashMap<String, CharsAppEntry>()
        for ((k, v) in obj) {
            val o = v.jsonObject
            out[k] = CharsAppEntry(o.str("zh"), parseApp(o))
        }
        return out
    }

    fun parseSeriesMap(text: String): SeriesMap {
        val o = json.parseToJsonElement(text).jsonObject
        fun smap(name: String): Map<String, String> {
            val m = o.obj(name) ?: return emptyMap()
            val r = LinkedHashMap<String, String>()
            for ((k, v) in m) r[k] = if (v is JsonNull) "" else (v.jsonPrimitive.contentOrNull ?: "")
            return r
        }
        return SeriesMap(smap("aliases"), smap("roles"), smap("kinds"))
    }

    fun parseStyles(text: String): List<StyleItem> =
        json.parseToJsonElement(text).jsonArray.map {
            val o = it.jsonObject
            StyleItem(o.str("name"), o.str("desc"), o.str("tag"), o.str("img"))
        }

    fun parseColorGroups(text: String): ColorGroupsData {
        val o = json.parseToJsonElement(text).jsonObject
        val palette = (o.arr("palette") ?: JsonArray(emptyList())).map {
            val p = it.jsonObject
            PaletteColor(p.str("en"), p.str("zh"), p.str("long"), p.str("hex"))
        }
        val extras = LinkedHashMap<String, ExtraColor>()
        o.obj("extras")?.forEach { (k, v) ->
            val e = v.jsonObject
            extras[k] = ExtraColor(e.str("zh"), e.str("long"), e.str("hex"))
        }
        val groups = (o.arr("groups") ?: JsonArray(emptyList())).map { gel ->
            val g = gel.jsonObject
            val variants = LinkedHashMap<String, ColorVariant>()
            g.obj("variants")?.forEach { (k, v) ->
                val vo = v.jsonObject
                variants[k] = ColorVariant(vo.str("en"), vo.str("zh"), vo.str("colorZh"), vo.str("hex"))
            }
            ColorGroup(
                id = g.str("id"), en = g.str("en"), baseEn = g.str("baseEn"), rep = g.str("rep"),
                zh = g.str("zh"), cat = g.str("cat"), sub = g.str("sub"), variants = variants,
            ).also { it.count = variants.size }
        }
        return ColorGroupsData(palette, extras, groups)
    }
}

/** 把 AppInfo 转 JsonElement（仅 5 个中文外观字段，供测试与持久化使用） */
fun appInfoJson(a: AppInfo): JsonObject = JsonObject(
    linkedMapOf(
        "hair" to JsonPrimitive(a.hair), "eyes" to JsonPrimitive(a.eyes), "outfit" to JsonPrimitive(a.outfit),
        "body" to JsonPrimitive(a.body), "chest" to JsonPrimitive(a.chest),
    )
)

@Suppress("unused")
fun unusedJsonNull(): JsonElement = JsonNull
