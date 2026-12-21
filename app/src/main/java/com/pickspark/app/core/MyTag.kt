package com.pickspark.app.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.add
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/** 「我的」标签：用户在某分类下新建的标签（名称 + 提示词内容） */
data class MyTag(
    val id: String,
    val cat: String,
    val name: String,
    val content: String,
    val tags: List<String>,
    val ts: Long = 0L,
)

/**
 * 解析「我的」标签的提示词内容：
 * - 按英文 / 中文逗号（括号外）拆成多个标签
 * - 识别 `(标签:权重)` / `标签:1.4` 等权重写法，去掉括号与权重，只保留纯标签名
 * - 自动去重（忽略大小写，保留第一次出现的写法）
 * 例：`(flesh-colored pantyhose:1.4), (beige tights:1.5), (sheer matte fabric texture:1.2)`
 *   → `flesh-colored pantyhose`、`beige tights`、`sheer matte fabric texture`
 */
fun parseMyTagPrompt(raw: String): List<String> {
    if (raw.isBlank()) return emptyList()
    val parts = mutableListOf<String>()
    val sb = StringBuilder()
    var paren = 0
    var bracket = 0
    var brace = 0
    for (ch in raw) {
        when (ch) {
            '(' -> { paren++; sb.append(ch) }
            ')' -> { if (paren > 0) paren--; sb.append(ch) }
            '[' -> { bracket++; sb.append(ch) }
            ']' -> { if (bracket > 0) bracket--; sb.append(ch) }
            '{' -> { brace++; sb.append(ch) }
            '}' -> { if (brace > 0) brace--; sb.append(ch) }
            ',', '，', '\n' -> {
                if (paren == 0 && bracket == 0 && brace == 0) {
                    parts.add(sb.toString())
                    sb.clear()
                } else sb.append(ch)
            }
            else -> sb.append(ch)
        }
    }
    parts.add(sb.toString())

    val out = mutableListOf<String>()
    val seen = HashSet<String>()
    for (p in parts) {
        val tag = normalizeMyTagToken(p)
        if (tag.isEmpty()) continue
        if (seen.add(tag.lowercase())) out.add(tag)
    }
    return out
}

private fun normalizeMyTagToken(token: String): String {
    var s = token.trim()
    // 去掉整段被括号包裹的层（最多几层，防止异常输入死循环）
    var guard = 0
    while (guard++ < 4 && stripsWholeWrap(s)) {
        s = s.substring(1, s.length - 1).trim()
    }
    // 去掉末尾权重：tag:1.4 / tag：1.4
    val m = Regex("^(.*?)\\s*[:：]\\s*[0-9]*\\.?[0-9]+\\s*$").find(s)
    if (m != null) s = m.groupValues[1].trim()
    // 权重去掉后再剥一次（例如 ((tag):1.4)）
    guard = 0
    while (guard++ < 4 && stripsWholeWrap(s)) {
        s = s.substring(1, s.length - 1).trim()
    }
    return s
}

private fun stripsWholeWrap(s: String): Boolean {
    if (s.length < 2) return false
    val first = s.first()
    val last = s.last()
    val pair = when (first) {
        '(' -> ')'
        '[' -> ']'
        '{' -> '}'
        else -> return false
    }
    if (last != pair) return false
    // 首尾括号必须正好包住整段：中途深度不能提前归零
    var depth = 0
    for (i in s.indices) {
        when (s[i]) {
            '(', '[', '{' -> depth++
            ')', ']', '}' -> {
                depth--
                if (depth == 0 && i != s.lastIndex) return false
                if (depth < 0) return false
            }
        }
    }
    return depth == 0
}

object MyTagCodec {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun listToJson(list: List<MyTag>): String = buildJsonArray {
        for (t in list) add(
            buildJsonObject {
                put("id", t.id)
                put("cat", t.cat)
                put("name", t.name)
                put("content", t.content)
                put("ts", t.ts)
                putJsonArray("tags") { t.tags.forEach { add(it) } }
            }
        )
    }.toString()

    fun listFromJson(text: String?): List<MyTag> {
        if (text.isNullOrBlank()) return emptyList()
        val arr = runCatching { json.parseToJsonElement(text) as? JsonArray }.getOrNull() ?: return emptyList()
        val out = mutableListOf<MyTag>()
        for (el in arr) {
            val o = el as? JsonObject ?: continue
            val id = (o["id"] as? JsonPrimitive)?.contentOrNull ?: continue
            val name = (o["name"] as? JsonPrimitive)?.contentOrNull ?: continue
            val tags = (o["tags"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim() }
                ?.filter { it.isNotEmpty() } ?: emptyList()
            if (id.isEmpty() || name.isEmpty() || tags.isEmpty()) continue
            out.add(
                MyTag(
                    id = id,
                    cat = (o["cat"] as? JsonPrimitive)?.contentOrNull ?: "",
                    name = name,
                    content = (o["content"] as? JsonPrimitive)?.contentOrNull ?: "",
                    tags = tags,
                    ts = (o["ts"] as? JsonPrimitive)?.longOrNull ?: 0L,
                )
            )
        }
        return out
    }
}
