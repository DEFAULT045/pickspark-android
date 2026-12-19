package com.pickspark.app.core

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 每日一图（Civitai 公开图片接口）——移植自 src/daily.js */
object Daily {
    private val DAILY_MODEL_RE: Map<String, Regex> = mapOf(
        "moss" to Regex("\\bmoss\\b", RegexOption.IGNORE_CASE),
        "wai" to Regex("illustrious|noob[\\s_-]*ai|\\bwai\\b", RegexOption.IGNORE_CASE),
        "pony" to Regex("\\bpony\\b", RegexOption.IGNORE_CASE),
        "anima" to Regex("\\banima(?:gine)?\\b", RegexOption.IGNORE_CASE),
        "krea" to Regex("\\bkrea\\b", RegexOption.IGNORE_CASE),
    )
    val PERIOD_STEPS = listOf("Week", "Month", "AllTime")

    fun todayKey(d: Date = Date()): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(d)

    fun dateLabel(key: String): String {
        val m = Regex("^(\\d{4})-(\\d{2})-(\\d{2})$").matchEntire(key) ?: return key
        return "${m.groupValues[2].toInt()} 月 ${m.groupValues[3].toInt()} 日"
    }

    fun seedOf(str: String): Long {
        var h = -2128831035 // 2166136261
        for (ch in str) {
            h = h xor ch.code
            h *= 16777619
        }
        return h.toLong() and 0xFFFFFFFFL
    }

    fun pickIndex(len: Int, key: String): Int {
        if (len < 1) return 0
        return (seedOf(key) % len).toInt()
    }

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

    fun buildImagesUrl(period: String = "Week", nsfw: String = "None", cursor: String = ""): String {
        val sb = StringBuilder("https://civitai.com/api/v1/images?")
        sb.append("limit=100&withMeta=true&sort=").append(enc("Most Reactions"))
        sb.append("&period=").append(enc(period))
        sb.append("&nsfw=").append(enc(nsfw))
        if (cursor.isNotEmpty()) sb.append("&cursor=").append(enc(cursor))
        return sb.toString()
    }

    fun scaleUrl(url: String, width: Int = 720): String {
        if (url.isEmpty()) return ""
        return if (url.contains("/original=true/")) url.replace("/original=true/", "/width=$width/") else url
    }

    private fun str(o: JsonObject?, k: String): String {
        val el = o?.get(k) ?: return ""
        return if (el is JsonPrimitive) (el.contentOrNull ?: "") else ""
    }

    fun isImageCandidate(it: JsonObject, models: List<String>, allowSoft: Boolean = false): Boolean {
        if (str(it, "type") != "image") return false
        val meta = it["meta"] as? JsonObject
        val prompt = str(meta, "prompt")
        if (prompt.trim().isEmpty()) return false
        var level = str(it, "nsfwLevel")
        if (level.isEmpty()) level = if (Codec.jbool(it["nsfw"])) "Mature" else "None"
        if (!allowSoft) {
            if (level != "None") return false
        } else if (level != "None" && level != "Soft") return false
        val hay = StringBuilder()
        hay.append(str(it, "baseModel")).append(' ')
        hay.append(str(meta, "baseModel")).append(' ')
        val res = meta?.get("resources") as? JsonArray
        res?.forEach { r -> hay.append(str(r as? JsonObject, "name")).append(' ') }
        val text = hay.toString()
        return models.any { k -> DAILY_MODEL_RE[k]?.containsMatchIn(text) == true }
    }

    private fun numStr(o: JsonObject?, keys: List<String>): String {
        if (o == null) return ""
        for (k in keys) {
            val el = o[k] ?: continue
            if (el is JsonPrimitive && el.contentOrNull != null) return el.contentOrNull!!
        }
        return ""
    }

    fun simplifyItem(it: JsonObject): DailyItem {
        val meta = it["meta"] as? JsonObject
        val id = Codec.jlong(it["id"])
        val seedRaw = numStr(meta, listOf("seed"))
        val w = Codec.jlong(it["width"]).takeIf { it > 0 } ?: Codec.jlong(meta?.get("width"))
        val h = Codec.jlong(it["height"]).takeIf { it > 0 } ?: Codec.jlong(meta?.get("height"))
        val stats = it["stats"] as? JsonObject
        val likes = (stats?.get("likeCount") as? JsonPrimitive)?.let { p -> p.contentOrNull?.toLongOrNull() }
        return DailyItem(
            id = id,
            imageUrl = scaleUrl(str(it, "url"), 720),
            pageUrl = "https://civitai.com/images/$id",
            prompt = str(meta, "prompt").trim(),
            negativePrompt = str(meta, "negativePrompt").trim(),
            steps = numStr(meta, listOf("steps")),
            cfg = numStr(meta, listOf("cfgScale", "cfg")),
            seed = seedRaw,
            sampler = str(meta, "sampler"),
            model = str(it, "baseModel").ifEmpty { str(meta, "baseModel") },
            author = str(it, "username"),
            size = if (w > 0 && h > 0) "${w}×${h}" else "",
            likes = likes,
            nsfwLevel = str(it, "nsfwLevel").ifEmpty { "None" },
        )
    }

    fun promptCopyText(item: DailyItem?): String {
        if (item == null) return ""
        val parts = mutableListOf<String>()
        if (item.prompt.isNotEmpty()) parts.add(item.prompt)
        if (item.negativePrompt.isNotEmpty()) parts.add("Negative prompt: " + item.negativePrompt)
        val kv = mutableListOf<String>()
        if (item.steps.isNotEmpty()) kv.add("Steps: " + item.steps)
        if (item.cfg.isNotEmpty()) kv.add("CFG scale: " + item.cfg)
        if (item.seed.isNotEmpty()) kv.add("Seed: " + item.seed)
        if (item.size.isNotEmpty()) kv.add("Size: " + item.size.replace("×", "x"))
        if (item.sampler.isNotEmpty()) kv.add("Sampler: " + item.sampler)
        if (item.model.isNotEmpty()) kv.add("Model: " + item.model)
        if (kv.isNotEmpty()) parts.add(kv.joinToString(", "))
        return parts.joinToString("\n")
    }

    /** 依次从本周 → 本月 → 全站热门拉取，直到候选足够（最多 2 页/档） */
    suspend fun fetchDailyPool(models: List<String>, token: String = ""): Pair<List<DailyItem>, String> {
        val allowSoft = token.isNotEmpty()
        val nsfw = if (allowSoft) "Soft" else "None"
        val headers = if (allowSoft) mapOf("Authorization" to "Bearer $token") else emptyMap()
        val map = LinkedHashMap<Long, DailyItem>()
        var lastPeriod = PERIOD_STEPS[0]
        for (period in PERIOD_STEPS) {
            lastPeriod = period
            var cursor = ""
            for (page in 0 until 2) {
                val data = Net.getJson(buildImagesUrl(period, nsfw, cursor), headers, 20000) as? JsonObject ?: throw RuntimeException("网络不可用")
                val items = data["items"] as? JsonArray ?: JsonArray(emptyList())
                for (el in items) {
                    val it = el as? JsonObject ?: continue
                    val id = Codec.jlong(it["id"])
                    if (map.containsKey(id)) continue
                    if (!isImageCandidate(it, models, allowSoft)) continue
                    map[id] = simplifyItem(it)
                }
                cursor = str((data["metadata"] as? JsonObject), "nextCursor")
                if (cursor.isEmpty() || map.size >= 30) break
            }
            if (map.size >= 8) break
        }
        return map.values.toList() to lastPeriod
    }

    fun periodLabel(p: String): String = when (p) {
        "Week" -> "本周热门"
        "Month" -> "本月热门"
        "Day" -> "今日热门"
        "AllTime" -> "全站热门"
        else -> "本周热门"
    }
}
