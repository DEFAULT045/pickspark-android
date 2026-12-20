package com.pickspark.app.core

import android.content.Context
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/* ============================ 数据模型 ============================ */

data class Settings(
    val density: String = "normal",
    val neg: String = "full",
    val polish: String = "tmpl",
    val nsfwMode: Boolean = false,
    val showNsfw: Boolean = false,
    val favTop: Boolean = false,
    val theme: String = "apple",
    val colorMode: String = "auto",
    val models: List<String>? = null,
    val resultNeg: Boolean = true,
    val copyScope: String = "selected",
    val dailyNotify: Boolean = true,
    val dailyTime: String = "09:00",
    val civitaiKey: String = "",
    val previewCache: Boolean = true,
    val checkUpdate: Boolean = true,
    /** 液态玻璃（底栏 / 顶栏按钮 / 生成 Dock）：默认关闭，需在 设置 → 外观 手动开启 */
    val glass: Boolean = false,
    /** 启动动画（2 秒 PickSpark 逐字入场）：默认开启；关闭后直接进入主界面并开始加载 */
    val bootAnim: Boolean = true,
)

data class ApiCfg(
    val url: String = "https://api.deepseek.com",
    val model: String = "deepseek-chat",
    val key: String = "",
)

data class DailyItem(
    val id: Long = 0,
    val imageUrl: String = "",
    val pageUrl: String = "",
    val prompt: String = "",
    val negativePrompt: String = "",
    val steps: String = "",
    val cfg: String = "",
    val seed: String = "",
    val sampler: String = "",
    val model: String = "",
    val author: String = "",
    val size: String = "",
    val likes: Long? = null,
    val nsfwLevel: String = "None",
)

data class DailyState(
    val loading: Boolean = false,
    val error: String = "",
    val notice: String = "",
    val date: String = "",
    val sig: String = "",
    val period: String = "",
    val pool: List<DailyItem> = emptyList(),
    val index: Int = 0,
    val item: DailyItem? = null,
    val fetchedAt: Long = 0,
)

data class SelTag(
    var zh: String = "",
    var en: String = "",
    var w: Double = 1.0,
    var cg: String? = null,
    var cgc: String = "",
    var hex: String = "",
    var short: String = "",
    var cat: String = "",
    var sub: String = "",
    var hc: Boolean = false,
    var ec: Boolean = false,
)

data class SelChar(
    var name: String = "",
    var en: String = "",
    var app: AppInfo? = null,
    var desc: String = "",
    var tags: List<SelTag> = emptyList(),
)

data class HistItem(val t: String = "", val text: String = "")

data class ResultRec(val res: GenRes, val onlyMoss: Boolean, val ts: Long)

data class PreviewPool(val items: List<PreviewImage>, val index: Int = 0)

data class PreviewImage(val id: String, val url: String, val preview: String)

/* ============================ 编解码 ============================ */

object Codec {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun jstr(el: kotlinx.serialization.json.JsonElement?): String = when {
        el == null || el is JsonNull -> ""
        else -> el.jsonPrimitive.contentOrNull ?: ""
    }

    fun jbool(el: kotlinx.serialization.json.JsonElement?): Boolean = el?.jsonPrimitive?.booleanOrNull ?: false
    fun jdouble(el: kotlinx.serialization.json.JsonElement?, def: Double = 1.0): Double = el?.jsonPrimitive?.doubleOrNull ?: def
    fun jlong(el: kotlinx.serialization.json.JsonElement?, def: Long = 0): Long = el?.jsonPrimitive?.longOrNull ?: def
    fun jint(el: kotlinx.serialization.json.JsonElement?, def: Int = 0): Int = el?.jsonPrimitive?.intOrNull ?: def
    private fun jstrList(el: kotlinx.serialization.json.JsonElement?): List<String> =
        (el as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList()

    private fun appJson(a: AppInfo): JsonObject = buildJsonObject {
        put("hair", JsonPrimitive(a.hair)); put("eyes", JsonPrimitive(a.eyes)); put("outfit", JsonPrimitive(a.outfit))
        put("body", JsonPrimitive(a.body)); put("chest", JsonPrimitive(a.chest))
        if (a.hair_en.isNotEmpty()) put("hair_en", buildJsonArray { a.hair_en.forEach { add(JsonPrimitive(it)) } })
        if (a.eyes_en.isNotEmpty()) put("eyes_en", buildJsonArray { a.eyes_en.forEach { add(JsonPrimitive(it)) } })
        if (a.outfit_en.isNotEmpty()) put("outfit_en", buildJsonArray { a.outfit_en.forEach { add(JsonPrimitive(it)) } })
    }

    private fun appFrom(o: JsonObject): AppInfo = AppInfo(
        hair = jstr(o["hair"]), eyes = jstr(o["eyes"]), outfit = jstr(o["outfit"]), body = jstr(o["body"]), chest = jstr(o["chest"]),
        hair_en = jstrList(o["hair_en"]), eyes_en = jstrList(o["eyes_en"]), outfit_en = jstrList(o["outfit_en"]),
    )

    /* ----- 设置 ----- */
    fun settingsToJson(s: Settings): String = buildJsonObject {
        put("density", JsonPrimitive(s.density)); put("neg", JsonPrimitive(s.neg)); put("polish", JsonPrimitive(s.polish))
        put("nsfwMode", JsonPrimitive(s.nsfwMode)); put("showNsfw", JsonPrimitive(s.showNsfw)); put("favTop", JsonPrimitive(s.favTop))
        put("theme", JsonPrimitive(s.theme)); put("colorMode", JsonPrimitive(s.colorMode))
        if (s.models != null) put("models", buildJsonArray { s.models.forEach { add(JsonPrimitive(it)) } })
        put("resultNeg", JsonPrimitive(s.resultNeg)); put("copyScope", JsonPrimitive(s.copyScope))
        put("dailyNotify", JsonPrimitive(s.dailyNotify)); put("dailyTime", JsonPrimitive(s.dailyTime))
        put("civitaiKey", JsonPrimitive(s.civitaiKey)); put("previewCache", JsonPrimitive(s.previewCache))
        put("checkUpdate", JsonPrimitive(s.checkUpdate))
        put("glass", JsonPrimitive(s.glass))
        put("bootAnim", JsonPrimitive(s.bootAnim))
    }.toString()

    fun settingsFromJson(text: String?): Settings {
        if (text.isNullOrEmpty()) return Settings()
        return try {
            val o = json.parseToJsonElement(text).jsonObject
            val d = Settings()
            Settings(
                density = jstr(o["density"]).ifEmpty { d.density },
                neg = jstr(o["neg"]).ifEmpty { d.neg },
                polish = jstr(o["polish"]).ifEmpty { d.polish },
                nsfwMode = jbool(o["nsfwMode"]),
                showNsfw = jbool(o["showNsfw"]),
                favTop = jbool(o["favTop"]),
                theme = jstr(o["theme"]).ifEmpty { d.theme },
                colorMode = jstr(o["colorMode"]).ifEmpty { d.colorMode },
                models = if (o.containsKey("models")) jstrList(o["models"]) else null,
                resultNeg = if (o.containsKey("resultNeg")) jbool(o["resultNeg"]) else true,
                copyScope = jstr(o["copyScope"]).ifEmpty { d.copyScope },
                dailyNotify = if (o.containsKey("dailyNotify")) jbool(o["dailyNotify"]) else true,
                dailyTime = jstr(o["dailyTime"]).ifEmpty { d.dailyTime },
                civitaiKey = jstr(o["civitaiKey"]),
                previewCache = if (o.containsKey("previewCache")) jbool(o["previewCache"]) else true,
                checkUpdate = if (o.containsKey("checkUpdate")) jbool(o["checkUpdate"]) else true,
                glass = if (o.containsKey("glass")) jbool(o["glass"]) else false,
                bootAnim = if (o.containsKey("bootAnim")) jbool(o["bootAnim"]) else true,
            )
        } catch (e: Exception) {
            Settings()
        }
    }

    /* ----- API ----- */
    fun apiToJson(a: ApiCfg): String = buildJsonObject {
        put("url", JsonPrimitive(a.url)); put("model", JsonPrimitive(a.model)); put("key", JsonPrimitive(a.key))
    }.toString()

    fun apiFromJson(text: String?): ApiCfg {
        if (text.isNullOrEmpty()) return ApiCfg()
        return try {
            val o = json.parseToJsonElement(text).jsonObject
            val d = ApiCfg()
            ApiCfg(jstr(o["url"]).ifEmpty { d.url }, jstr(o["model"]).ifEmpty { d.model }, jstr(o["key"]))
        } catch (e: Exception) {
            ApiCfg()
        }
    }

    /* ----- 已选 ----- */
    private fun selTagJson(t: SelTag): JsonObject = buildJsonObject {
        put("zh", JsonPrimitive(t.zh)); put("en", JsonPrimitive(t.en)); put("w", JsonPrimitive(t.w))
        t.cg?.let { put("cg", JsonPrimitive(it)) }
        if (t.cgc.isNotEmpty()) put("cgc", JsonPrimitive(t.cgc))
        if (t.hex.isNotEmpty()) put("hex", JsonPrimitive(t.hex))
        if (t.short.isNotEmpty()) put("short", JsonPrimitive(t.short))
        if (t.cat.isNotEmpty()) put("cat", JsonPrimitive(t.cat))
        if (t.sub.isNotEmpty()) put("sub", JsonPrimitive(t.sub))
        if (t.hc) put("hc", JsonPrimitive(true))
        if (t.ec) put("ec", JsonPrimitive(true))
    }

    private fun selTagFrom(o: JsonObject): SelTag = SelTag(
        zh = jstr(o["zh"]), en = jstr(o["en"]), w = jdouble(o["w"], 1.0),
        cg = o["cg"]?.let { jstr(it) }, cgc = jstr(o["cgc"]), hex = jstr(o["hex"]), short = jstr(o["short"]),
        cat = jstr(o["cat"]), sub = jstr(o["sub"]), hc = jbool(o["hc"]), ec = jbool(o["ec"]),
    )

    fun selToJson(chars: List<SelChar>, global: List<SelTag>): String = buildJsonObject {
        put("chars", buildJsonArray {
            for (c in chars) add(buildJsonObject {
                put("name", JsonPrimitive(c.name)); put("en", JsonPrimitive(c.en)); put("desc", JsonPrimitive(c.desc))
                c.app?.let { put("app", appJson(it)) }
                put("tags", buildJsonArray { c.tags.forEach { add(selTagJson(it)) } })
            })
        })
        put("global", buildJsonArray { global.forEach { add(selTagJson(it)) } })
    }.toString()

    fun selFromJson(text: String?): Pair<List<SelChar>, List<SelTag>> {
        if (text.isNullOrEmpty()) return emptyList<SelChar>() to emptyList()
        return try {
            val o = json.parseToJsonElement(text).jsonObject
            val chars = (o["chars"] as? JsonArray)?.map {
                val co = it.jsonObject
                SelChar(
                    name = jstr(co["name"]), en = jstr(co["en"]), desc = jstr(co["desc"]),
                    app = (co["app"] as? JsonObject)?.let { a -> appFrom(a) },
                    tags = (co["tags"] as? JsonArray)?.map { t -> selTagFrom(t.jsonObject) } ?: emptyList(),
                )
            } ?: emptyList()
            val global = (o["global"] as? JsonArray)?.map { t -> selTagFrom(t.jsonObject) } ?: emptyList()
            chars to global
        } catch (e: Exception) {
            emptyList<SelChar>() to emptyList()
        }
    }

    /* ----- 结果 ----- */
    fun resultToJson(r: ResultRec): String = buildJsonObject {
        val g = r.res
        put("moss", JsonPrimitive(g.moss)); put("neg_moss", JsonPrimitive(g.neg_moss)); put("neg_zh", JsonPrimitive(g.neg_zh))
        put("wai", JsonPrimitive(g.wai)); put("neg", JsonPrimitive(g.neg)); put("pony", JsonPrimitive(g.pony))
        put("neg_pony", JsonPrimitive(g.neg_pony)); put("krea", JsonPrimitive(g.krea)); put("neg_krea", JsonPrimitive(g.neg_krea))
        put("anima", JsonPrimitive(g.anima)); put("neg_anima", JsonPrimitive(g.neg_anima)); put("negLevel", JsonPrimitive(g.negLevel))
        put("note", JsonPrimitive(g.note)); put("onlyMoss", JsonPrimitive(r.onlyMoss)); put("ts", JsonPrimitive(r.ts))
    }.toString()

    fun resultFromJson(text: String?): ResultRec? {
        if (text.isNullOrEmpty()) return null
        return try {
            val o = json.parseToJsonElement(text).jsonObject
            val res = GenRes(
                moss = jstr(o["moss"]), neg_moss = jstr(o["neg_moss"]), neg_zh = jstr(o["neg_zh"]),
                wai = jstr(o["wai"]), neg = jstr(o["neg"]), pony = jstr(o["pony"]), neg_pony = jstr(o["neg_pony"]),
                krea = jstr(o["krea"]), neg_krea = jstr(o["neg_krea"]), anima = jstr(o["anima"]),
                neg_anima = jstr(o["neg_anima"]), negLevel = jstr(o["negLevel"]).ifEmpty { "full" }, note = jstr(o["note"]),
            )
            ResultRec(res, jbool(o["onlyMoss"]), jlong(o["ts"], System.currentTimeMillis()))
        } catch (e: Exception) {
            null
        }
    }

    /* ----- 历史 ----- */
    fun histToJson(list: List<HistItem>): String = buildJsonArray {
        for (h in list) add(buildJsonObject { put("t", JsonPrimitive(h.t)); put("text", JsonPrimitive(h.text)) })
    }.toString()

    fun histFromJson(text: String?): List<HistItem> {
        if (text.isNullOrEmpty()) return emptyList()
        return try {
            json.parseToJsonElement(text).jsonArray.map { val o = it.jsonObject; HistItem(jstr(o["t"]), jstr(o["text"])) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    /* ----- 每日一图 ----- */
    private fun dailyItemJson(it: DailyItem): JsonObject = buildJsonObject {
        put("id", JsonPrimitive(it.id)); put("imageUrl", JsonPrimitive(it.imageUrl)); put("pageUrl", JsonPrimitive(it.pageUrl))
        put("prompt", JsonPrimitive(it.prompt)); put("negativePrompt", JsonPrimitive(it.negativePrompt))
        put("steps", JsonPrimitive(it.steps)); put("cfg", JsonPrimitive(it.cfg)); put("seed", JsonPrimitive(it.seed))
        put("sampler", JsonPrimitive(it.sampler)); put("model", JsonPrimitive(it.model)); put("author", JsonPrimitive(it.author))
        put("size", JsonPrimitive(it.size)); it.likes?.let { l -> put("likes", JsonPrimitive(l)) }
        put("nsfwLevel", JsonPrimitive(it.nsfwLevel))
    }

    private fun dailyItemFrom(o: JsonObject): DailyItem = DailyItem(
        id = jlong(o["id"]), imageUrl = jstr(o["imageUrl"]), pageUrl = jstr(o["pageUrl"]), prompt = jstr(o["prompt"]),
        negativePrompt = jstr(o["negativePrompt"]), steps = jstr(o["steps"]), cfg = jstr(o["cfg"]), seed = jstr(o["seed"]),
        sampler = jstr(o["sampler"]), model = jstr(o["model"]), author = jstr(o["author"]), size = jstr(o["size"]),
        likes = (o["likes"] as? JsonPrimitive)?.longOrNull, nsfwLevel = jstr(o["nsfwLevel"]).ifEmpty { "None" },
    )

    fun dailyToJson(d: DailyState): String = buildJsonObject {
        put("date", JsonPrimitive(d.date)); put("sig", JsonPrimitive(d.sig)); put("period", JsonPrimitive(d.period))
        put("index", JsonPrimitive(d.index)); put("fetchedAt", JsonPrimitive(d.fetchedAt))
        put("pool", buildJsonArray { d.pool.forEach { add(dailyItemJson(it)) } })
        d.item?.let { put("item", dailyItemJson(it)) }
    }.toString()

    fun dailyFromJson(text: String?): DailyState {
        if (text.isNullOrEmpty()) return DailyState()
        return try {
            val o = json.parseToJsonElement(text).jsonObject
            val pool = (o["pool"] as? JsonArray)?.map { dailyItemFrom(it.jsonObject) } ?: emptyList()
            DailyState(
                date = jstr(o["date"]), sig = jstr(o["sig"]), period = jstr(o["period"]),
                pool = pool, index = jint(o["index"]), item = (o["item"] as? JsonObject)?.let { dailyItemFrom(it) },
                fetchedAt = jlong(o["fetchedAt"]),
            )
        } catch (e: Exception) {
            DailyState()
        }
    }

    fun favToJson(list: List<String>): String = buildJsonArray { list.forEach { add(JsonPrimitive(it)) } }.toString()
    fun favFromJson(text: String?): List<String> = if (text.isNullOrEmpty()) emptyList() else try {
        json.parseToJsonElement(text).jsonArray.mapNotNull { it.jsonPrimitive.contentOrNull }
    } catch (e: Exception) { emptyList() }
}

class Store(context: Context) {
    private val prefs = context.getSharedPreferences("pickspark", Context.MODE_PRIVATE)
    fun get(k: String): String? = prefs.getString(k, null)
    fun put(k: String, v: String) { prefs.edit().putString(k, v).apply() }
    fun remove(k: String) { prefs.edit().remove(k).apply() }
}
