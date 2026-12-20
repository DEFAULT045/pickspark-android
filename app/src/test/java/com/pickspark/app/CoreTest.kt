package com.pickspark.app

import com.pickspark.app.core.*
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class CoreTest {
    companion object {
        private val dataDir: File by lazy {
            val a = File("src/main/assets/data")
            if (a.exists()) a else File("app/src/main/assets/data")
        }
        val tags: List<TagEntry> by lazy { DataParser.parseTags(File(dataDir, "tags_cn.json").readText()) }
        val extra: List<TagEntry> by lazy { DataParser.parseExtra(File(dataDir, "chars_extra.json").readText()) }
        val charsApp: Map<String, CharsAppEntry> by lazy { DataParser.parseCharsApp(File(dataDir, "chars_app.json").readText()) }
        val lib: List<TagEntry> by lazy { buildLibrary(tags, extra, charsApp, emptyList()) }
    }

    private fun resource(name: String): String = javaClass.classLoader!!.getResource(name)!!.readText()
    private fun json(name: String): JsonObject = Json.parseToJsonElement(resource(name)).jsonObject

    private fun jstr(el: JsonElement?): String = when {
        el == null || el is JsonNull -> ""
        else -> el.jsonPrimitive.contentOrNull ?: ""
    }

    private fun parseReq(o: JsonObject): GenReq {
        val tags = (o["tags"] as? JsonArray)?.map { t ->
            val to = t.jsonObject
            WeightedTag(
                tag = jstr(to["tag"]),
                weight = to["weight"]?.jsonPrimitive?.doubleOrNull ?: 1.0,
            )
        }?.toMutableList() ?: mutableListOf()
        val chars = (o["chars"] as? JsonArray)?.map { c ->
            val co = c.jsonObject
            GenChar(
                name = jstr(co["name"]), zh = jstr(co["zh"]), en = jstr(co["en"]),
                tag_en = jstr(co["tag_en"]), pos = jstr(co["pos"]),
                app = (co["app"] as? JsonObject)?.let { DataParser.parseApp(it) },
                desc = jstr(co["desc"]),
                tags = (co["tags"] as? JsonArray)?.map { t ->
                    val to = t.jsonObject
                    WeightedTag(jstr(to["tag"]), to["weight"]?.jsonPrimitive?.doubleOrNull ?: 1.0)
                }?.toMutableList() ?: mutableListOf(),
            )
        }?.toMutableList() ?: mutableListOf()
        return GenReq(
            tags = tags, chars = chars,
            density = jstr(o["density"]).ifEmpty { "normal" },
            nsfw = o["nsfw"]?.jsonPrimitive?.contentOrNull == "true",
            neg = jstr(o["neg"]).ifEmpty { "full" },
            negLevel = jstr(o["negLevel"]),
        )
    }

    private fun parsedJson(d: ParseResult): JsonElement = buildJsonObject {
        put("chars", buildJsonArray {
            for (c in d.chars) add(buildJsonObject {
                put("zh", JsonPrimitive(c.zh)); put("name", JsonPrimitive(c.name)); put("tag", JsonPrimitive(c.tag))
                put("features", buildJsonArray { c.features.forEach { add(JsonPrimitive(it)) } })
                put("features_en", buildJsonArray { c.features_en.forEach { add(JsonPrimitive(it)) } })
                put("desc", JsonPrimitive(c.desc))
                if (c.app != null) put("app", appInfoJson(c.app)) else put("app", JsonNull)
            })
        })
        put("tags", buildJsonArray {
            for (t in d.tags) add(buildJsonObject { put("zh", JsonPrimitive(t.zh)); put("en", JsonPrimitive(t.en)) })
        })
        put("expanded", JsonPrimitive(d.expanded))
    }

    private fun checkGenerates(casesFile: String, goldenFile: String): Int {
        val cases = json(casesFile)
        val golden = json(goldenFile)
        val genCases = cases["generate"]!!.jsonArray
        val genGolden = golden["generate"]!!.jsonObject
        var bad = 0
        for (c in genCases) {
            val co = c.jsonObject
            val name = jstr(co["name"])
            val req = parseReq(co["req"]!!.jsonObject)
            val res = prepareGenerate(req, lib, charsApp, tags).second
            val g = genGolden[name]?.jsonObject ?: continue
            val actual = linkedMapOf(
                "moss" to res.moss, "neg_moss" to res.neg_moss, "neg_zh" to res.neg_zh, "wai" to res.wai,
                "neg" to res.neg, "pony" to res.pony, "neg_pony" to res.neg_pony, "krea" to res.krea,
                "neg_krea" to res.neg_krea, "anima" to res.anima, "neg_anima" to res.neg_anima,
                "negLevel" to res.negLevel, "note" to res.note,
            )
            for ((k, v) in actual) {
                if (!g.containsKey(k)) continue
                val exp = jstr(g[k])
                if (exp != v) {
                    bad++
                    if (bad <= 12) println("DIFF generate/$name/$k\n  EXP: ${exp.take(300)}\n  ACT: ${v.take(300)}")
                }
            }
        }
        return bad
    }

    @Test
    fun casesGenerateMatchGolden() {
        val bad = checkGenerates("cases.json", "golden.json")
        assertEquals("generate diffs", 0, bad)
    }

    @Test
    fun casesParseMatchGolden() {
        val cases = json("cases.json")
        val golden = json("golden.json")
        val parseCases = cases["parse"]!!.jsonArray
        val parseGolden = golden["parse"]!!.jsonObject
        var bad = 0
        for (i in parseCases.indices) {
            val text = jstr(parseCases[i])
            val d = parseText(text, lib, IDX)
            val exp = parseGolden[i.toString()]
            if (exp == null) continue
            val act = parsedJson(d)
            // 金标可能没有 expanded 字段，比较前忽略
            val expObj = exp.jsonObject
            val aObj = act.jsonObject
            if (expObj["chars"] != aObj["chars"] || expObj["tags"] != aObj["tags"]) {
                bad++
                println("DIFF parse/$i\n  EXP: ${exp.toString().take(500)}\n  ACT: ${act.toString().take(500)}")
            }
        }
        assertEquals("parse diffs", 0, bad)
    }

    @Test
    fun casesGuardAndSanitizeMatchGolden() {
        val cases = json("cases.json")
        val golden = json("golden.json")
        var bad = 0
        val guardCases = cases["guard"]!!.jsonArray
        val guardGolden = golden["guard"]!!.jsonObject
        for (i in guardCases.indices) {
            val act = buildCharGuard(jstr(guardCases[i]), lib)
            val exp = jstr(guardGolden[i.toString()])
            if (act != exp) {
                bad++
                println("DIFF guard/$i\n  EXP: ${exp.take(200)}\n  ACT: ${act.take(200)}")
            }
        }
        val sCases = cases["sanitize"]!!.jsonArray
        val sGolden = golden["sanitize"]!!.jsonObject
        for (i in sCases.indices) {
            val r = sanitizeNsfwText(jstr(sCases[i]), tags)
            val g = sGolden[i.toString()]!!.jsonObject
            if (jstr(g["text"]) != r.first || g["hits"]!!.jsonPrimitive.contentOrNull != r.second.toString()) {
                bad++
                println("DIFF sanitize/$i\n  EXP: ${g}\n  ACT: ${r.first} / ${r.second}")
            }
        }
        assertEquals("guard/sanitize diffs", 0, bad)
    }

    @Test
    fun fuzzGenerateMatchesGolden() {
        val bad = checkGenerates("fuzz_cases.json", "fuzz_golden.json")
        assertEquals("fuzz generate diffs", 0, bad)
    }

    @Test
    fun fuzzParseAndPolishMatchGolden() {
        val cases = json("fuzz_cases.json")
        val golden = json("fuzz_golden.json")
        var bad = 0
        val pCases = cases["parse"]!!.jsonArray
        val pGolden = golden["parse"]!!.jsonObject
        for (i in pCases.indices) {
            val d = parseText(jstr(pCases[i]), lib, IDX)
            val g = pGolden[i.toString()]?.jsonObject ?: continue
            val act = parsedJson(d).jsonObject
            if (g["chars"] != act["chars"] || g["tags"] != act["tags"]) {
                bad++
                println("DIFF fuzz parse/$i\n  EXP: ${g.toString().take(500)}\n  ACT: ${act.toString().take(500)}")
            }
        }
        val polCases = cases["polish"]?.jsonArray ?: JsonArray(emptyList())
        val polGolden = golden["polish"]?.jsonArray ?: JsonArray(emptyList())
        for (i in polCases.indices) {
            val c = polCases[i].jsonObject
            val g = polGolden.getOrNull(i)?.jsonObject ?: continue
            val names = (c["names"] as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull }
            val act = polishModelOutput(jstr(c["raw"]), names, jstr(c["hint"]))
            val exp = jstr(g["out"])
            if (act != exp) {
                bad++
                println("DIFF fuzz polish/$i\n  EXP: ${exp.take(300)}\n  ACT: ${act.take(300)}")
            }
        }
        assertEquals("fuzz parse/polish diffs", 0, bad)
    }

    @Test
    fun roleAutoTagsMatchGenerationForHakureiReimu() {
        // 角色长按面板展示的标签必须与生成时自动补全完全一致（用户样例：博丽灵梦）
        val role = lib.first { it.cat == "角色" && it.en == "hakurei_reimu" }
        assertEquals(
            listOf("big_ribbon", "white_apron", "miko", "long_hair", "petite", "black_hair", "red_eyes", "red_bow"),
            roleAutoAppTags(role, lib),
        )
        // 无外观数据的角色返回空列表，不应抛异常
        assertEquals(emptyList<String>(), roleAutoAppTags(TagEntry("空角色", "empty_role", "角色"), lib))
    }
}
