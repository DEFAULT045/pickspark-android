package com.pickspark.app.core

data class AppInfo(
    var hair: String = "",
    var eyes: String = "",
    var outfit: String = "",
    var body: String = "",
    var chest: String = "",
    var hair_en: List<String> = emptyList(),
    var eyes_en: List<String> = emptyList(),
    var outfit_en: List<String> = emptyList(),
) {
    fun hasText(): Boolean = hair.isNotEmpty() || eyes.isNotEmpty() || outfit.isNotEmpty() || body.isNotEmpty() || chest.isNotEmpty()
    fun blank(): AppInfo = AppInfo(hair, eyes, outfit, body, chest)
    fun field(k: String): String = when (k) {
        "hair" -> hair
        "eyes" -> eyes
        "outfit" -> outfit
        "body" -> body
        "chest" -> chest
        else -> ""
    }
}

data class CharsAppEntry(val zh: String = "", val app: AppInfo = AppInfo())

data class TagEntry(
    var zh: String,
    var en: String,
    var cat: String = "",
    var sub: String = "",
    var nsfw: Boolean = false,
    var app: AppInfo? = null,
    var custom: Boolean = false,
    var from: String? = null,
) {
    var series: String = ""
}

/** 生成请求中的带权重标签 */
data class WeightedTag(var tag: String = "", var weight: Double = 1.0)

data class GenChar(
    var name: String = "",
    var zh: String = "",
    var en: String = "",
    var tag_en: String = "",
    var pos: String = "",
    var app: AppInfo? = null,
    var desc: String = "",
    var tags: MutableList<WeightedTag> = mutableListOf(),
)

data class GenReq(
    var tags: MutableList<WeightedTag> = mutableListOf(),
    var chars: MutableList<GenChar> = mutableListOf(),
    var libTags: List<TagEntry> = emptyList(),
    var density: String = "normal",
    var nsfw: Boolean = false,
    var neg: String = "full",
    var negLevel: String = "",
    /** 已选 LoRA 的触发词（按选择顺序，生成时放到正向提示词最前面） */
    var loraTriggers: List<String> = emptyList(),
)

data class GenRes(
    var moss: String = "",
    var neg_moss: String = "",
    var neg_zh: String = "",
    var wai: String = "",
    var neg: String = "",
    var pony: String = "",
    var neg_pony: String = "",
    var krea: String = "",
    var neg_krea: String = "",
    var anima: String = "",
    var neg_anima: String = "",
    var negLevel: String = "full",
    var note: String = "本地生成",
)

data class ParsedFeature(val zh: String, val en: String)

data class ParsedChar(
    val zh: String,
    val name: String,
    val tag: String,
    val features: List<String>,
    val features_en: List<String>,
    val desc: String,
    val app: AppInfo?,
)

data class ParseResult(val chars: List<ParsedChar>, val tags: List<ParsedFeature>, val expanded: String = "")

data class ExpandPrompt(val names: List<String>, val hint: String, val prompt: String)

data class ExpandPrep(
    val src: String,
    val guard: String,
    val names: List<String>,
    val hint: String,
    val prompt: String,
    val hdrNames: List<String>,
    val hdrDesc: Map<String, String>,
    val system: String,
)

data class ExpandFinal(val expanded: String, val filtered: Int)
