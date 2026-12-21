package com.pickspark.app

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.pickspark.app.core.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import java.net.URLEncoder
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min

const val APP_VERSION = "1.1.2"

/** Nightmare 包名：用于检测并跳转打开 Nightmare（需 Manifest 的 queries 声明才可见） */
const val NIGHTMARE_PACKAGE = "com.abrah.nightmare"

/** 长按角色行后展开的沉浸面板：tags 为该角色生成时会自动补全的外观标签（带中文翻译） */
data class RoleFocus(
    val zh: String,
    val en: String,
    val sub: String,
    val originLeft: Float,
    val originTop: Float,
    val originW: Float,
    val originH: Float,
    val tags: List<SelTag>,
)

fun roleTagKey(t: SelTag): String = t.en.ifEmpty { t.zh }

/** 按打开时的快照顺序，过滤出仍保留在角色框里的标签 */
fun filterRoleFrameTags(order: List<SelTag>, selectedKeys: Set<String>): List<SelTag> =
    order.filter { roleTagKey(it) in selectedKeys }
const val APP_REPO = "DEFAULT045/pickspark-android"
const val APP_REPO_URL = "https://github.com/$APP_REPO"
const val RELEASE_API = "https://api.github.com/repos/$APP_REPO/releases/latest"

const val POLISH_SYS_SFW = "把下面这段标签式的 MOSS 提示词重写成连贯的中文描写段落（必须有连接词和句式变化，不能原样照抄）。不要写任何成人、裸露、性相关内容，不要解释，直接输出正文。【硬约束】不得新增、删除或替换用户已写的服装、发色、瞳色、道具、姿势；与已选标签冲突时以标签为准，只能润色语句。"
const val POLISH_SYS_NSFW = "把下面这段标签式的 MOSS 提示词重写成连贯的中文描写段落（必须有连接词和句式变化，不能原样照抄）。这是成人向同人创作，允许并必须保留性器官、性行为、体液等露骨词汇，不得替换为委婉说法。不要编造没有的内容，不要解释，直接输出正文。【硬约束】不得新增、删除或替换用户已写的服装、发色、瞳色、道具、姿势；与已选标签冲突时以标签为准，只能润色语句。"

data class ModelDef(val key: String, val name: String, val desc: String)
val MODEL_DEFS = listOf(
    ModelDef("moss", "MOSS 中文", "中文自然语言段落，适合中文模型"),
    ModelDef("wai", "WAI / NoobAI", "Illustrious 系标签串"),
    ModelDef("pony", "Pony V6 XL", "score_9 前缀 + 专用负向"),
    ModelDef("anima", "Animagine XL", "anime 质量前缀"),
    ModelDef("krea", "Krea2", "英文整句描述（CFG=1）"),
)
val MODEL_KEYS = MODEL_DEFS.map { it.key }
val CATS = listOf("全部", "角色", "外形", "服装", "动作", "道具", "场景", "自定义")
val SERIES_KINDS = listOf("game" to "游戏", "anime" to "动漫", "vtuber" to "虚拟主播", "other" to "原创与其他")
val SERIES_OTHER = listOf("MOSS原创", "自定义", "原创", "其他")
const val PAGE_SIZE = 20

data class Swatch(val en: String, val zh: String, val hex: String)

data class ColorIndex(
    val groups: List<ColorGroup>,
    val byId: Map<String, ColorGroup>,
    val byVariant: Map<String, Pair<ColorGroup, String>>,
    val byRep: Map<String, ColorGroup>,
    val hidden: Set<String>,
    val hairSet: Set<String>,
    val eyeSet: Set<String>,
)

data class ColorChoice(val colorKey: String, val en: String, val zh: String, val short: String, val hex: String, val base: Boolean = false)

data class ColorSheetData(
    val title: String, val kicker: String, val sub: String, val choices: List<ColorChoice>,
    val selectedEn: String, val kind: String, val targetId: String, val styleEn: String = "",
    val cat: String = "", val subCat: String = "",
)

data class RowState(val selected: Boolean, val dot: String, val label: String)

sealed class EntryRow {
    data class GroupRow(val group: ColorGroup, val repEn: String = "") : EntryRow()
    data class PlainRow(val e: TagEntry) : EntryRow()
}

data class SeriesStat(val name: String, val count: Int, val kind: String, val peek: List<String>)

data class UpdateInfo(val version: String, val tag: String, val url: String, val notes: String, val apkUrl: String)
data class ToastMsg(val text: String, val id: Long = System.nanoTime(), val ms: Long = 2200)
data class ParseInfo(val chars: Int, val tags: Int, val text: String)
data class ExpandOut(val text: String, val filtered: Int, val engine: String)

data class OutBlock(
    val key: String, val group: String, val title: String, val sub: String, val text: String,
    val serif: Boolean = false, val dark: Boolean = false, val disabled: Boolean = false,
)

sealed class Sheet {
    data class Color(val data: ColorSheetData) : Sheet()
    data class Weight(val kind: String, val i: Int, val j: Int = 0) : Sheet()
    data class TagDetail(val en: String) : Sheet()
    class Confirm(val title: String, val text: String, val onYes: () -> Unit) : Sheet()
    data class RoleEdit(val mode: String, val charIdx: Int = -1, val initName: String = "", val initWork: String = "") : Sheet()
    data class Picker(val charIdx: Int = -1, val roleMode: Boolean = false) : Sheet()
    data class Update(val info: UpdateInfo) : Sheet()
    object Settings : Sheet()
    object About : Sheet()
    object PrefModels : Sheet()
    object GenOptions : Sheet()
    object StyleLib : Sheet()
    object Api : Sheet()
}

class AppState(val app: Application) {
    private val errHandler = CoroutineExceptionHandler { _, e ->
        if (e is CancellationException) return@CoroutineExceptionHandler
        runCatching { toast("出错了：${e.message ?: e.javaClass.simpleName}", 2600) }
    }
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + errHandler)
    private val store = Store(app)

    /** 上一次启动连续崩溃后的安全模式（仅本次进程有效） */
    val safeMode: Boolean get() = (app as? PickSparkApp)?.safeMode ?: false

    /* ---------------- 启动与数据 ---------------- */
    var bootNote by mutableStateOf("正在装填词库…")
    var ready by mutableStateOf(false)
    var bootError by mutableStateOf("")
    var dataVersion by mutableIntStateOf(0)

    private var tagsRaw: List<TagEntry> = emptyList()
    private var extraRaw: List<TagEntry> = emptyList()
    private var charsApp: Map<String, CharsAppEntry> = emptyMap()
    private var idx: List<Pair<String, TagEntry>> = emptyList()
    private var loaded = false
    /** 内容加载闸门：启动动画播完后由界面放行，避免装填词库 / 建索引和入场动画抢主线程 */
    private val contentGate = CompletableDeferred<Unit>()

    var lib by mutableStateOf<List<TagEntry>>(emptyList())
    var libByEn by mutableStateOf<Map<String, TagEntry>>(emptyMap())
    var alias by mutableStateOf<Map<String, String>>(emptyMap())
    var seriesMap by mutableStateOf(SeriesMap())
    var styles by mutableStateOf<List<StyleItem>>(emptyList())
    var colorRaw by mutableStateOf(ColorGroupsData())
    var cg by mutableStateOf<ColorIndex?>(null)
    var hairColors by mutableStateOf<List<Swatch>>(emptyList())
    var eyeColors by mutableStateOf<List<Swatch>>(emptyList())
    var customChars by mutableStateOf<List<TagEntry>>(emptyList())

    /* ---------------- 设置与状态 ---------------- */
    var settings by mutableStateOf(Settings())
    /** 启动第一阶段（设置读取）已完成：界面据此决定是否跳过启动动画 */
    var settingsReady by mutableStateOf(false)
    /** 设置弹层当前子页：root = 分类列表，其余为子界面 key */
    var settingsPage by mutableStateOf("root")
    /** 长按角色行展开的沉浸面板；非 null 时主界面虚化 */
    var roleFocus by mutableStateOf<RoleFocus?>(null)
    var appearance by mutableStateOf(Appearance())
    var bgRev by mutableIntStateOf(0)
    /** 当前背景图的明暗分析结果；为空表示尚未分析或没有背景图 */
    var bgTone by mutableStateOf<BgTone?>(null)

    /* ---------------- LoRA Manager ---------------- */
    /** 已导入的本地 LoRA（来自用户选择的系统文件夹） */
    var loras by mutableStateOf<List<LoraItem>>(emptyList())
    /** Lora Manager 是否展示在主界面（背景仍为应用自定义背景，不覆盖） */
    var loraOpen by mutableStateOf(false)
    /** 用户选择的 LoRA 文件夹（SAF tree URI）；为空表示尚未完成首次引导 */
    var loraTreeUri by mutableStateOf("")
    var loraQuery by mutableStateOf("")
    var loraGroup by mutableStateOf("")
    /** 单击选中的 LoRA（按选择先后保存 URI，生成时按此顺序拼接触发词） */
    var loraSelected by mutableStateOf<List<String>>(emptyList())
    /** Lora 组合列表（用户把多个 LoRA 放进一个组合整体选择） */
    var loraCombos by mutableStateOf<List<LoraCombo>>(emptyList())
    /** 当前选中的 Lora 组合 id；非空时不能再单选 LoRA 或选择其他组合 */
    var loraComboSelected by mutableStateOf("")
    /** Lora Manager 排版：false = 大卡片网格，true = 只显示名称的小横条 */
    var loraCompact by mutableStateOf(false)
    /** 正在编辑触发词的 LoRA URI；非 null 时展示全屏触发词界面 */
    var loraTriggerId by mutableStateOf<String?>(null)
    /** 首次使用引导弹窗是否展示 */
    var loraGuide by mutableStateOf(false)
    /** 测试替身：覆盖 Civitai 搜索（默认走真实网络） */
    internal var loraSearchOverride: (suspend (String) -> Result<List<String>>)? = null

    /** 顶部下拉功能面板：打开状态与拖动进度（0..1） */
    var functionOpen by mutableStateOf(false)
    var functionPull by mutableFloatStateOf(0f)
    /** 手指正按住顶栏向下拖（面板随手指预览，不触发整页重组） */
    var functionDragging by mutableStateOf(false)
    /** 未达阈值松手时自增：面板从当前位置弹回，而不是瞬间消失 */
    var functionCancelSeq by mutableIntStateOf(0)
    /** 全屏设置界面（由功能面板进入） */
    var fullSettings by mutableStateOf(false)

    /** 词库「我的」标签视图与本地自定义标签 */
    var myView by mutableStateOf(false)
    var myTags by mutableStateOf<List<MyTag>>(emptyList())
    var myTagDialog by mutableStateOf(false)

    /** Nightmare 联动：测试替身，拦截「打开 Nightmare」的跳转（默认走真实 Intent） */
    internal var nightmareOpenOverride: (() -> Boolean)? = null

    /** 自动配色是否生效：有背景图 + 用户开启自动 + 分析结果可用 */
    val autoToneActive: Boolean
        get() = appearance.bg.isNotEmpty() && appearance.autoTone && bgTone != null
    val autoDark: Boolean?
        get() = if (autoToneActive) bgTone?.dark else null
    var apiCfg by mutableStateOf(ApiCfg())
    var apiState by mutableStateOf("idle") // idle | ok | fail
    var online by mutableStateOf(true)
    var netChecking = false

    var tab by mutableStateOf("library")
    var sheet by mutableStateOf<Sheet?>(null)
    var toastEvent by mutableStateOf<ToastMsg?>(null)
    var busy by mutableStateOf<Pair<String, String>?>(null)

    var chars by mutableStateOf<List<SelChar>>(emptyList())
    var global by mutableStateOf<List<SelTag>>(emptyList())
    var favs by mutableStateOf<Set<String>>(emptySet())
    var hist by mutableStateOf<List<HistItem>>(emptyList())
    var result by mutableStateOf<ResultRec?>(null)
    var resultFilter by mutableStateOf("all")
    var draft by mutableStateOf("")
    var parseInfo by mutableStateOf<ParseInfo?>(null)
    var expandOut by mutableStateOf<ExpandOut?>(null)

    var cat by mutableStateOf("全部")
    var sub by mutableStateOf("全部")
    var q by mutableStateOf("")
    var page by mutableIntStateOf(1)
    var series by mutableStateOf<String?>(null)
    var expandedKinds by mutableStateOf<Set<String>>(emptySet())

    var lastCrash by mutableStateOf("")
    var update by mutableStateOf<UpdateInfo?>(null)
    var updateChecking by mutableStateOf(false)
    private var updateDismiss = ""

    var pvOpen by mutableStateOf<Set<String>>(emptySet())
    var pvLoading by mutableStateOf<Set<String>>(emptySet())
    var pvError by mutableStateOf<Map<String, String>>(emptyMap())
    var previewPools by mutableStateOf<Map<String, PreviewPool>>(emptyMap())
    private var pvPersist: LinkedHashMap<String, List<PreviewImage>> = LinkedHashMap()

    /* ---------------- 工具 ---------------- */
    fun toast(msg: String, ms: Long = 2200) { toastEvent = ToastMsg(msg, ms = ms) }

    fun copyText(text: String): Boolean {
        return try {
            val cm = app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("PickSpark", text))
            true
        } catch (e: Exception) { false }
    }

    fun copy(text: String, okMsg: String = "已复制") {
        if (copyText(text)) toast(okMsg) else toast("复制失败，请长按文本手动复制")
    }

    fun openUrl(url: String) {
        if (url.isEmpty()) return
        try {
            app.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) { toast("没有可用的浏览器") }
    }

    fun fmtInt(n: Int): String = NumberFormat.getIntegerInstance(Locale.US).format(n)
    fun nowTime(): String = SimpleDateFormat("HH:mm", Locale.US).format(Date())
    fun dateTime(ts: Long): String = SimpleDateFormat("MM-dd HH:mm", Locale.US).format(Date(ts))

    private fun norm(s: String?): String = (s ?: "").lowercase().replace(Regex("[\\s_\\-()（）]"), "")

    private fun charKey(zh: String, en: String): String {
        val s = en.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
        return s.ifEmpty { zh.trim() }
    }

    private fun readAsset(name: String): String = app.assets.open(name).bufferedReader(Charsets.UTF_8).use { it.readText() }

    /* ---------------- 启动 ---------------- */
    /** 启动动画播完后调用：放行词库装填与其余内容加载 */
    fun startContentLoad() {
        if (!contentGate.isCompleted) contentGate.complete(Unit)
    }

    fun boot() {
        if (loaded) return
        loaded = true
        scope.launch {
            // 第一阶段：只读启动页要用的设置 / 背景，尽量轻，保证入场动画不卡
            // 本地数据任何一项损坏都回退默认值，绝不让启动崩掉
            settings = runCatching { Codec.settingsFromJson(store.get("pw_settings")) }.getOrDefault(Settings())
            // 启动保护：上次没撑过 3 秒就崩了（连续两次启动异常），先关掉液态玻璃再进界面，避免死循环
            var bootNotice = ""
            if (safeMode && settings.glass) {
                settings = settings.copy(glass = false)
                saveSettings()
                bootNotice = "检测到上次启动异常，已临时关闭液态玻璃"
            }
            settingsReady = true
            appearance = runCatching { AppearanceCodec.fromJson(store.get("pw_appear")) }.getOrDefault(Appearance())
            bgTone = if (appearance.bg.isNotEmpty()) {
                withContext(Dispatchers.IO) { runCatching { analyzeBgTone(appearance.bg) }.getOrNull() }
            } else null
            // 等启动动画播完再开始装填内容（主界面也要等动画结束才组合）
            contentGate.await()
            apiCfg = runCatching { Codec.apiFromJson(store.get("pw_api")) }.getOrDefault(ApiCfg())
            val sel = runCatching { Codec.selFromJson(store.get("pw_sel")) }.getOrDefault(emptyList<SelChar>() to emptyList())
            chars = sel.first; global = sel.second
            favs = runCatching { Codec.favFromJson(store.get("pw_fav")).toSet() }.getOrDefault(emptySet())
            hist = runCatching { Codec.histFromJson(store.get("pw_hist")) }.getOrDefault(emptyList())
            result = runCatching { Codec.resultFromJson(store.get("pw_result")) }.getOrNull()
            draft = runCatching { store.get("pw_draft") ?: "" }.getOrDefault("")
            updateDismiss = runCatching { store.get("pw_update_dismiss") ?: "" }.getOrDefault("")
            pvPersist = runCatching { loadPvCache() }.getOrElse { LinkedHashMap() }
            if (settings.previewCache) {
                previewPools = pvPersist.mapValues { PreviewPool(it.value, 0) }
            }
            customChars = runCatching { parseCustomChars(store.get("pw_custom")) }.getOrDefault(emptyList())
            loras = runCatching { LoraCodec.itemsFromJson(store.get("pw_loras")) }.getOrDefault(emptyList())
            loraTreeUri = runCatching { store.get("pw_lora_tree") ?: "" }.getOrDefault("")
            val savedSel = runCatching { store.get("pw_lora_sel") ?: "" }.getOrDefault("")
                .split("\n").map { it.trim() }.filter { it.isNotEmpty() }
            val known = loras.map { it.uri }.toSet()
            loraSelected = savedSel.filter { it in known }.distinct()
            loraCombos = runCatching { LoraComboCodec.listFromJson(store.get("pw_lora_combos")) }.getOrDefault(emptyList())
                .map { c -> c.copy(members = c.members.filter { it in known }) }
                .filter { it.members.isNotEmpty() }
            val savedCombo = runCatching { store.get("pw_lora_combo_sel") ?: "" }.getOrDefault("").trim()
            loraComboSelected = if (loraCombos.any { it.id == savedCombo }) savedCombo else ""
            myTags = runCatching { MyTagCodec.listFromJson(store.get("pw_my_tags")) }.getOrDefault(emptyList())
            lastCrash = CrashLog.read(app)

            bootNote = "正在装填词库…"
            try {
                val data = withContext(Dispatchers.IO) {
                    val tags = DataParser.parseTags(readAsset("data/tags_cn.json"))
                    val extra = DataParser.parseExtra(readAsset("data/chars_extra.json"))
                    val ca = DataParser.parseCharsApp(readAsset("data/chars_app.json"))
                    val sm = DataParser.parseSeriesMap(readAsset("data/series_map.json"))
                    val st = DataParser.parseStyles(readAsset("data/styles.json"))
                    val cgd = DataParser.parseColorGroups(readAsset("data/color_groups.json"))
                    arrayOf<Any>(tags, extra, ca, sm, st, cgd)
                }
                @Suppress("UNCHECKED_CAST")
                tagsRaw = data[0] as List<TagEntry>
                @Suppress("UNCHECKED_CAST")
                extraRaw = data[1] as List<TagEntry>
                @Suppress("UNCHECKED_CAST")
                charsApp = data[2] as Map<String, CharsAppEntry>
                seriesMap = data[3] as SeriesMap
                styles = data[4] as List<StyleItem>
                colorRaw = data[5] as ColorGroupsData
                rebuildLibrary()
                ready = true
            } catch (e: Exception) {
                bootError = e.message ?: "词库加载失败"
                return@launch
            } catch (e: OutOfMemoryError) {
                bootError = "内存不足，词库装填失败"
                return@launch
            }
            if (bootNotice.isNotEmpty()) toast(bootNotice, 3600)
            registerNetworkWatch()
            refreshOnline()
            if (settings.checkUpdate) checkForUpdate(silent = true)
            if (settings.models == null) sheet = Sheet.PrefModels
        }
    }

    /* ---------------- 词库 ---------------- */
    fun rebuildLibrary() {
        val built = buildLibrary(tagsRaw, extraRaw, charsApp, customChars)
        val sm = seriesMap
        for (e in built) {
            if (e.cat != "角色") continue
            val mapped = sm.roles[e.en] ?: ""
            val sb = e.sub.trim()
            e.series = when {
                e.custom -> when {
                    sb.isNotEmpty() && sb != "图反推" && sb != "自定义" -> sm.aliases[sb] ?: sb
                    sb == "自定义" -> "自定义"
                    else -> mapped.ifEmpty { "其他" }
                }
                mapped.isNotEmpty() -> mapped
                sb.isNotEmpty() && sb != "图反推" -> sm.aliases[sb] ?: sb
                else -> "其他"
            }
        }
        lib = built
        libByEn = built.associateBy { it.en.ifEmpty { it.zh } }
        idx = IDX
        val am = HashMap<String, String>()
        for (e in built) {
            val k = e.en.ifEmpty { e.zh }
            am[k] = (am[k] ?: "") + "|" + norm(e.zh) + "|" + norm(e.sub)
        }
        alias = am
        buildColorIndex()
        dataVersion++
    }

    private fun buildColorIndex() {
        val hair = mutableListOf<Swatch>()
        for ((en, hex) in Palette.SWATCH) {
            if (!en.endsWith("_hair") && !en.endsWith("_highlights")) continue
            val e = libByEn[en] ?: continue
            hair.add(Swatch(en, e.zh, hex))
        }
        for ((en, hex) in Palette.EXTRA_HAIR_HEX) {
            if (hair.any { it.en == en }) continue
            val e = libByEn[en] ?: continue
            hair.add(Swatch(en, e.zh, hex))
        }
        hairColors = hair
        val eye = mutableListOf<Swatch>()
        for ((en, hex) in Palette.EYE_PALETTE) {
            val e = libByEn[en] ?: continue
            eye.add(Swatch(en, e.zh, hex))
        }
        eyeColors = eye
        val raw = colorRaw
        val byId = HashMap<String, ColorGroup>()
        val byVariant = HashMap<String, Pair<ColorGroup, String>>()
        val byRep = HashMap<String, ColorGroup>()
        val hidden = HashSet<String>()
        for (g0 in raw.groups) {
            val g = g0.copy(variants = g0.variants)
            g.count = g.variants.size
            byId[g.id] = g
            for ((k, v) in g.variants) {
                byVariant[v.en] = g to k
                hidden.add(v.en)
            }
            if (g.rep.isNotEmpty()) byRep[g.rep] = g
        }
        for (c in hair) hidden.add(c.en)
        for (c in eye) hidden.add(c.en)
        cg = ColorIndex(raw.groups.map { byId.getValue(it.id) }, byId, byVariant, byRep, hidden, hair.map { it.en }.toSet(), eye.map { it.en }.toSet())
    }

    /* ---------------- 颜色 ---------------- */
    private val patternFirst = setOf("striped", "plaid", "floral", "polka", "checkered", "print", "leopard", "zebra", "camo", "camouflage", "argyle", "houndstooth", "dotted")
    private val hairAccRe = Regex("(hairband|hairclip|hair_clip|hairpin|hair_pin|hair_ornament|hair_ribbon|hair_bow|hair_flower|hair_tie|kanzashi|scrunchie)")
    private val eyeItemRe = Regex("(glasses|eyewear|monocle|eyepatch|eye_patch|eye_mask|makeup|eyeshadow|eyeliner|mascara|eyelashes|eyelash|eyebrow|bandage|scar|hat_over|covered|covering|hand_over|flower_over|v_over|eye_trail|blindfold|sunglasses)")

    fun swatchCss(en: String): String = Palette.approxColor(Palette.SWATCH[en] ?: "#B9B1A0")

    fun colorPromptKind(e: TagEntry?): String {
        val c = cg ?: return ""
        if (e == null || e.cat == "角色") return ""
        if (c.byRep.containsKey(e.en)) return "group"
        if (e.cat == "外形" && e.sub == "发型") {
            if (c.hidden.contains(e.en) || hairAccRe.containsMatchIn(e.en)) return ""
            return "hair"
        }
        if (e.cat == "外形" && e.sub == "眼睛") {
            if (c.hidden.contains(e.en) || eyeItemRe.containsMatchIn(e.en)) return ""
            return "eye"
        }
        if (e.cat == "服装" || e.cat == "道具") {
            val first = e.en.split("_")[0]
            if (patternFirst.contains(first)) return ""
            return "color"
        }
        return ""
    }

    fun allSelectedTags(): List<SelTag> = global + chars.flatMap { it.tags }

    fun findHairColorTag(): SelTag? = global.firstOrNull { it.hc || cg?.hairSet?.contains(it.en) == true }
    fun findEyeColorTag(): SelTag? = global.firstOrNull { it.ec || cg?.eyeSet?.contains(it.en) == true }

    fun tagRowState(e: TagEntry): RowState {
        if (e.cat == "角色") return RowState(chars.any { it.name == e.zh }, "", "")
        val en = e.en.ifEmpty { e.zh }
        val dyn = global.firstOrNull { it.cg == "u:$en" }
        val plain = global.any { it.en == en }
        val kind = colorPromptKind(e)
        var dot = ""
        var label = ""
        if (kind == "hair") { val hc = findHairColorTag(); if (hc != null) { dot = swatchCss(hc.en); label = hc.zh } }
        else if (kind == "eye") { val ec = findEyeColorTag(); if (ec != null) { dot = swatchCss(ec.en); label = ec.zh } }
        else if (dyn != null) { dot = dyn.hex.ifEmpty { "#8E8E93" }; label = dyn.zh }
        return RowState(plain || dyn != null, dot, label)
    }

    fun groupColorChoices(g: ColorGroup): List<ColorChoice> {
        val c = cg ?: return emptyList()
        val map = g.variants
        val out = mutableListOf<ColorChoice>()
        for (p in colorRaw.palette) {
            val off = map[p.en]
            if (off != null) {
                out.add(ColorChoice(p.en, off.en, off.zh, p.zh, p.hex))
            } else {
                val en = "${p.en}_${g.baseEn}"
                val hit = libByEn[en]
                out.add(ColorChoice(p.en, en, hit?.zh ?: "${p.long}${g.zh}", p.zh, p.hex))
            }
        }
        val seenShort = out.map { it.short }.toMutableSet()
        for ((k, v) in map) {
            if (colorRaw.palette.any { it.en == k }) continue
            val ex = colorRaw.extras[k]
            val short = ex?.zh?.ifEmpty { null } ?: v.colorZh.replace(Regex("色$"), "")
            if (seenShort.contains(short)) continue
            seenShort.add(short)
            out.add(ColorChoice(k, v.en, v.zh, short, v.hex))
        }
        if (g.rep.isNotEmpty()) out.add(ColorChoice("", g.rep, g.zh, "不选色", "", base = true))
        return out
    }

    fun tagColorChoices(e: TagEntry): List<ColorChoice> {
        val out = mutableListOf<ColorChoice>()
        for (p in colorRaw.palette) {
            val en = "${p.en}_${e.en}"
            val hit = libByEn[en]
            out.add(ColorChoice(p.en, en, hit?.zh ?: "${p.long}${e.zh}", p.zh, p.hex))
        }
        out.add(ColorChoice("", e.en, e.zh, "原标签", "", base = true))
        return out
    }

    private fun matchesGroupTag(t: SelTag, cgId: String, g: ColorGroup?): Boolean {
        if (t.cg == cgId) return true
        if (g != null) {
            if (g.rep.isNotEmpty() && t.en == g.rep) return true
            for (v in g.variants.values) if (v.en == t.en) return true
            return false
        }
        if (cgId.startsWith("u:")) {
            val base = cgId.substring(2)
            if (t.en == base) return true
            for (c in colorRaw.palette) if (t.en == "${c.en}_$base") return true
        }
        return false
    }

    private fun applyColorChoice(cgId: String, item: ColorChoice, metaCat: String, metaSub: String) {
        val g = cg?.byId?.get(cgId)
        val prev = global.firstOrNull { matchesGroupTag(it, cgId, g) }
        if (prev != null && prev.en == item.en) {
            global = global.filterNot { matchesGroupTag(it, cgId, g) }
            saveSel()
            toast("已取消选择：" + prev.zh.ifEmpty { item.zh })
            return
        }
        global = global.filterNot { matchesGroupTag(it, cgId, g) } + SelTag(
            zh = item.zh, en = item.en, w = 1.0, cg = cgId, cgc = item.colorKey, hex = item.hex, short = item.short,
            cat = metaCat.ifEmpty { g?.cat ?: "" }, sub = metaSub.ifEmpty { g?.sub ?: "" },
        )
        saveSel()
        toast("已选择：" + item.zh)
    }

    private fun applyHairChoice(styleEn: String, color: Swatch?, isNone: Boolean) {
        val st = libByEn[styleEn] ?: return
        val styleSel = global.any { it.en == styleEn }
        val curHair = findHairColorTag()
        fun dropHair() { global = global.filterNot { it.hc || cg?.hairSet?.contains(it.en) == true } }
        if (isNone) {
            if (styleSel && curHair == null) {
                global = global.filterNot { it.en == styleEn }
                toast("已取消选择：" + st.zh)
            } else if (styleSel && curHair != null) {
                dropHair(); toast("已清除发色，保留：" + st.zh)
            } else {
                global = global + SelTag(zh = st.zh, en = st.en, w = 1.0, cat = st.cat, sub = st.sub)
                toast("已选择：" + st.zh)
            }
        } else if (styleSel && curHair != null && curHair.en == color?.en) {
            dropHair(); toast("已取消发色：" + (color?.zh ?: ""))
        } else {
            dropHair()
            if (!styleSel) global = global + SelTag(zh = st.zh, en = st.en, w = 1.0, cat = st.cat, sub = st.sub)
            global = global + SelTag(zh = color!!.zh, en = color.en, w = 1.0, hc = true, cat = "外形", sub = "发色")
            toast("已选择：${st.zh} + ${color.zh}")
        }
        saveSel()
    }

    private fun applyEyeChoice(styleEn: String, color: Swatch?, isNone: Boolean) {
        val st = libByEn[styleEn] ?: return
        val styleSel = global.any { it.en == styleEn }
        val curEye = findEyeColorTag()
        fun dropEye() { global = global.filterNot { it.ec || cg?.eyeSet?.contains(it.en) == true } }
        if (isNone) {
            if (styleSel && curEye == null) {
                global = global.filterNot { it.en == styleEn }
                toast("已取消选择：" + st.zh)
            } else if (styleSel && curEye != null) {
                dropEye(); toast("已清除瞳色，保留：" + st.zh)
            } else {
                global = global + SelTag(zh = st.zh, en = st.en, w = 1.0, cat = st.cat, sub = st.sub)
                toast("已选择：" + st.zh)
            }
        } else if (styleSel && curEye != null && curEye.en == color?.en) {
            dropEye(); toast("已取消瞳色：" + (color?.zh ?: ""))
        } else {
            dropEye()
            if (!styleSel) global = global + SelTag(zh = st.zh, en = st.en, w = 1.0, cat = st.cat, sub = st.sub)
            global = global + SelTag(zh = color!!.zh, en = color.en, w = 1.0, ec = true, cat = "外形", sub = "眼睛")
            toast("已选择：${st.zh} + ${color.zh}")
        }
        saveSel()
    }

    fun routeTagClick(en: String) {
        val e = libByEn[en] ?: return
        if (e.cat == "角色") { toggleTag(en); return }
        when (colorPromptKind(e)) {
            "hair" -> openHairSheet(en)
            "eye" -> openEyeSheet(en)
            "color" -> openTagColorSheet(e)
            else -> toggleTag(en)
        }
    }

    fun openGroupColorSheet(id: String) {
        val g = cg?.byId?.get(id) ?: return
        val cur = global.firstOrNull { it.cg == g.id }
        sheet = Sheet.Color(
            ColorSheetData(
                title = "${g.zh} · 选颜色", kicker = "COLOR · 单选",
                sub = "为「${g.zh}」选一种颜色（单选），再次点选已选颜色可取消。",
                choices = groupColorChoices(g), selectedEn = cur?.en ?: "", kind = "group", targetId = g.id,
                cat = g.cat, subCat = g.sub,
            )
        )
    }

    /* ---------------- 设置与角色长按面板 ---------------- */
    /** 旧的设置入口：统一打开全屏设置（顶部下拉功能面板 → 设置） */
    fun openSettings() {
        openSettingsFull()
    }

    /** 关闭当前设置界面：全屏设置关全屏，弹层设置关弹层 */
    fun closeSettingsSurface() {
        if (fullSettings) closeSettingsFull() else sheet = null
    }

    /* ---------------- 顶部功能面板与全屏设置 ---------------- */
    fun closeFunctionPanel() {
        functionOpen = false
        functionDragging = false
        functionPull = 0f
    }

    /** 下拉未达阈值松手：保留当前进度让 FunctionPanel 弹回，不闪烁 */
    fun cancelFunctionPull() {
        functionDragging = false
        functionCancelSeq++
    }

    fun openSettingsFull() {
        functionOpen = false
        functionDragging = false
        functionPull = 0f
        sheet = null
        settingsPage = "root"
        fullSettings = true
    }

    fun closeSettingsFull() {
        fullSettings = false
        settingsPage = "root"
    }

    fun openLibraryFromPanel() {
        functionOpen = false
        functionDragging = false
        functionPull = 0f
        fullSettings = false
        if (tab != "library") tab = "library"
    }

    /* ---------------- 词库「我的」标签 ---------------- */
    private fun saveMyTags() { store.put("pw_my_tags", MyTagCodec.listToJson(myTags)) }
    fun openMyTagDialog() { myTagDialog = true }
    fun closeMyTagDialog() { myTagDialog = false }

    fun toggleMyView() { myView = !myView; page = 1 }

    fun myTagSelected(t: MyTag): Boolean =
        t.tags.isNotEmpty() && t.tags.all { x -> global.any { it.en == x } }

    /** 单击我的标签：整条切换；解析后的每个标签作为独立标签进入 / 移出已选（权重已去掉，自动去重） */
    fun toggleMyTag(t: MyTag) {
        if (myTagSelected(t)) {
            val names = t.tags.toSet()
            global = global.filterNot { it.en in names }
        } else {
            var list = global
            for (x in t.tags) {
                if (list.none { it.en == x }) {
                    list = list + SelTag(zh = x, en = x, w = 1.0, cat = t.cat, sub = "我的")
                }
            }
            global = list
        }
        saveSel()
    }

    /** 新建我的标签：提示词内容解析为纯标签（去掉权重写法并去重）；成功返回 true */
    fun addMyTag(name: String, content: String): Boolean {
        val n = name.trim()
        if (n.isEmpty()) { toast("请填写标签名称"); return false }
        val tags = parseMyTagPrompt(content)
        if (tags.isEmpty()) { toast("请输入有效的提示词内容"); return false }
        val item = MyTag(
            id = "mt_${System.currentTimeMillis().toString(36)}_${System.nanoTime() and 0xFFFF}",
            cat = cat,
            name = n,
            content = content.trim(),
            tags = tags,
            ts = System.currentTimeMillis(),
        )
        myTags = myTags + item
        saveMyTags()
        myView = true
        toast("已添加到我的标签")
        return true
    }

    fun deleteMyTag(id: String) {
        val item = myTags.firstOrNull { it.id == id } ?: return
        myTags = myTags.filterNot { it.id == id }
        saveMyTags()
        val names = item.tags.toSet()
        val before = global.size
        global = global.filterNot { it.en in names }
        if (global.size != before) saveSel()
        toast("已删除我的标签「${item.name}」", 1600)
    }

    /** 角色生成时会自动补全的外观标签（带中文翻译），长按面板展示的就是它 */
    fun roleAutoTags(e: TagEntry): List<SelTag> {
        val out = mutableListOf<SelTag>()
        val seen = HashSet<String>()
        for (en in roleAutoAppTags(e, lib)) {
            if (en.isEmpty() || !seen.add(en)) continue
            val t = libByEn[en]
            out.add(
                SelTag(
                    zh = t?.zh?.ifEmpty { en } ?: en, en = en, w = 1.0,
                    cat = t?.cat ?: "", sub = t?.sub ?: "",
                )
            )
        }
        return out
    }

    /** 从词库角色行打开沉浸面板：记录该行位置与该角色的固有外观标签 */
    fun openRoleFocus(e: TagEntry, left: Float, top: Float, w: Float, h: Float) {
        if (roleFocus != null) return
        roleFocus = RoleFocus(
            zh = e.zh, en = e.en, sub = e.sub,
            originLeft = left, originTop = top, originW = w, originH = h,
            tags = roleAutoTags(e),
        )
    }

    /** 长按面板（角色已有角色框）：直接开关一条角色框专属标签，不弹选色 */
    fun toggleRoleFrameTag(zh: String, tag: SelTag, add: Boolean) {
        val idx = chars.indexOfFirst { it.name == zh }
        if (idx < 0) return
        val cur = chars[idx]
        val key = roleTagKey(tag)
        val exists = cur.tags.any { roleTagKey(it) == key }
        if (add == exists) return
        val next = if (add) cur.tags + SelTag(zh = tag.zh, en = tag.en, w = 1.0, cat = tag.cat, sub = tag.sub)
        else cur.tags.filter { roleTagKey(it) != key }
        chars = chars.mapIndexed { i, c -> if (i == idx) c.copy(tags = next) else c }
        saveSel()
    }

    /** 长按面板（角色未加入已选）：把特征标签直接开关到全局已选，不建角色框、不弹选色 */
    fun toggleGlobalTagDirect(tag: SelTag, add: Boolean) {
        val key = roleTagKey(tag)
        val exists = global.any { roleTagKey(it) == key }
        if (add == exists) return
        global = if (add) global + SelTag(zh = tag.zh, en = tag.en, w = 1.0, cat = tag.cat, sub = tag.sub)
        else global.filter { roleTagKey(it) != key }
        saveSel()
    }

    fun openTagColorSheet(e: TagEntry) {
        val cur = global.firstOrNull { it.cg == "u:${e.en}" }
        val plain = global.firstOrNull { it.en == e.en }
        sheet = Sheet.Color(
            ColorSheetData(
                title = "${e.zh} · 选颜色", kicker = "COLOR · 单选",
                sub = "为「${e.zh}」选一种颜色（单选）；「原标签」直接使用 ${e.en}。",
                choices = tagColorChoices(e), selectedEn = cur?.en ?: (plain?.en ?: ""), kind = "tag", targetId = "u:${e.en}",
                cat = e.cat, subCat = e.sub,
            )
        )
    }

    fun openHairSheet(styleEn: String) {
        val st = libByEn[styleEn] ?: return
        val cur = findHairColorTag()
        val styleSel = global.any { it.en == styleEn }
        val choices = mutableListOf(ColorChoice("", "", "", "不加发色", "", true))
        hairColors.forEach { choices.add(ColorChoice("", it.en, it.zh, it.zh, it.hex)) }
        sheet = Sheet.Color(
            ColorSheetData(
                title = "${st.zh} · 选发色", kicker = "HAIR COLOR · 单选",
                sub = "先点发型「${st.zh}」，再挑一个发色；输出会同时包含 ${st.en} 与发色标签（如 ${st.en}, blue_hair）。",
                choices = choices, selectedEn = if (cur != null && styleSel) cur.en else "", kind = "hair",
                targetId = "", styleEn = styleEn,
            )
        )
    }

    fun openEyeSheet(styleEn: String) {
        val st = libByEn[styleEn] ?: return
        val cur = findEyeColorTag()
        val styleSel = global.any { it.en == styleEn }
        val choices = mutableListOf(ColorChoice("", "", "", "不加瞳色", "", true))
        eyeColors.forEach { choices.add(ColorChoice("", it.en, it.zh, it.zh, it.hex)) }
        sheet = Sheet.Color(
            ColorSheetData(
                title = "${st.zh} · 选瞳色", kicker = "EYE COLOR · 单选",
                sub = "先点眼睛「${st.zh}」，再挑一个瞳色；输出会同时包含 ${st.en} 与瞳色标签（如 ${st.en}, blue_eyes）。",
                choices = choices, selectedEn = if (cur != null && styleSel) cur.en else "", kind = "eye",
                targetId = "", styleEn = styleEn,
            )
        )
    }

    fun applyColorFromSheet(item: ColorChoice) {
        val s = sheet as? Sheet.Color ?: return
        val d = s.data
        when (d.kind) {
            "group" -> applyColorChoice(d.targetId, item, d.cat, d.subCat)
            "tag" -> applyColorChoice(d.targetId, item, d.cat, d.subCat)
            "hair" -> applyHairChoice(d.styleEn, if (item.base) null else Swatch(item.en, item.zh, item.hex), item.base)
            "eye" -> applyEyeChoice(d.styleEn, if (item.base) null else Swatch(item.en, item.zh, item.hex), item.base)
        }
        sheet = null
    }

    /* ---------------- 列表与系列 ---------------- */
    fun chooseCat(c: String) { cat = c; sub = "全部"; series = null; page = 1; myView = false }
    fun chooseSub(s: String) { sub = s; series = null; page = 1; myView = false }
    fun setQuery(s: String) { q = s; page = 1 }

    fun seriesKind(name: String): String = seriesMap.kinds[name] ?: if (SERIES_OTHER.contains(name)) "other" else "anime"

    fun matchSubSeries(kind: String, name: String): Boolean = when (sub) {
        "游戏" -> kind == "game"
        "动漫" -> kind == "anime"
        "虚拟主播" -> kind == "vtuber"
        "MOSS原创" -> name == "MOSS原创"
        "自定义" -> name == "自定义"
        else -> true
    }

    fun seriesStats(): List<SeriesStat> {
        val map = LinkedHashMap<String, SeriesStat>()
        val seen = HashSet<String>()
        for (e in lib) {
            if (e.cat != "角色") continue
            val key = e.en.ifEmpty { e.zh }
            if (!seen.add(key)) continue
            if (!settings.showNsfw && e.nsfw) continue
            val s = e.series.ifEmpty { "其他" }
            val o = map[s]
            if (o == null) {
                map[s] = SeriesStat(s, 1, seriesKind(s), listOf(e.zh))
            } else {
                map[s] = o.copy(count = o.count + 1, peek = if (o.peek.size < 3) o.peek + e.zh else o.peek)
            }
        }
        return map.values.sortedWith(compareByDescending<SeriesStat> { it.count }.thenBy { it.name })
    }

    fun matchedRolesByQuery(query: String, seriesName: String?): List<TagEntry> {
        val nq = norm(query)
        val out = mutableListOf<TagEntry>()
        val seen = HashSet<String>()
        for (e in lib) {
            if (e.cat != "角色") continue
            val key = e.en.ifEmpty { e.zh }
            if (!seen.add(key)) continue
            if (!settings.showNsfw && e.nsfw) continue
            if (seriesName != null) {
                if (e.series != seriesName) continue
            } else {
                val s = e.series.ifEmpty { "其他" }
                if (!matchSubSeries(seriesKind(s), s)) continue
            }
            if (nq.isNotEmpty()) {
                val hay = norm(e.zh) + "|" + norm(e.en) + "|" + norm(e.series)
                if (!hay.contains(nq)) continue
            }
            out.add(e)
        }
        if (settings.favTop) {
            out.sortWith(compareBy { if (favs.contains(it.en.ifEmpty { it.zh })) 0 else 1 })
        }
        return out
    }

    fun enterSeries(name: String) { series = name; q = ""; page = 1 }
    fun exitSeries() { series = null; q = ""; page = 1 }

    private fun groupMatchQ(g: ColorGroup, qn: String): Boolean {
        if (qn.isEmpty()) return true
        if (norm(g.zh).contains(qn) || norm(g.en).contains(qn) || norm("颜色").contains(qn) || norm("配色").contains(qn)) return true
        for (v in g.variants.values) if (norm(v.zh).contains(qn) || norm(v.en).contains(qn)) return true
        return false
    }

    private fun groupInCat(g: ColorGroup): Boolean {
        if (cat != "全部" && g.cat != cat) return false
        if (sub != "全部" && g.sub != sub) return false
        return true
    }

    fun computeList(): List<EntryRow> {
        val c = cg ?: return emptyList()
        val qn = norm(q)
        val seen = HashSet<String>()
        val out = mutableListOf<EntryRow>()
        val pushed = HashSet<String>()
        fun pushGroup(g: ColorGroup): Boolean {
            if (pushed.contains(g.id)) return false
            pushed.add(g.id)
            if (!groupInCat(g) || !groupMatchQ(g, qn)) return false
            out.add(EntryRow.GroupRow(g))
            return true
        }
        for (e in lib) {
            val key = e.en.ifEmpty { e.zh }
            if (!seen.add(key)) continue
            val v = c.byVariant[key]
            if (v != null) {
                val (g, _) = v
                if (g.rep.isEmpty()) pushGroup(g)
                continue
            }
            if (c.hidden.contains(key)) continue
            if (!settings.showNsfw && e.nsfw) continue
            val catE = e.cat
            if (cat != "全部" && catE != cat) continue
            if (sub != "全部" && e.sub.ifEmpty { "全部" } != sub) continue
            val g = c.byRep[key]
            if (g != null) {
                val added = pushGroup(g)
                if (added && out.isNotEmpty() && out.last() is EntryRow.GroupRow) out[out.size - 1] = EntryRow.GroupRow(g, e.en)
                continue
            }
            if (qn.isNotEmpty()) {
                val hay = norm(e.zh).contains(qn) || norm(e.en).contains(qn) || norm(e.sub).contains(qn) || (alias[key] ?: "").contains(qn)
                if (!hay) continue
            }
            out.add(EntryRow.PlainRow(e))
        }
        for (g in c.groups) if (g.rep.isEmpty()) pushGroup(g)
        if (settings.favTop) {
            val favRows = out.filter { it is EntryRow.PlainRow && favs.contains(it.e.en.ifEmpty { it.e.zh }) }
            if (favRows.isNotEmpty()) {
                val fs = favRows.toSet()
                return favRows + out.filter { it !in fs }
            }
        }
        return out
    }

    fun catLabel(c: String): String = if (c == "自定义") "其他" else c.ifEmpty { "其他" }

    fun catCounts(): Map<String, Int> {
        val map = HashMap<String, Int>()
        val seen = HashSet<String>()
        for (e in lib) {
            val key = e.en.ifEmpty { e.zh }
            if (!seen.add(key)) continue
            if (!settings.showNsfw && e.nsfw) continue
            map[e.cat] = (map[e.cat] ?: 0) + 1
        }
        return map
    }

    fun subsForCat(catName: String): List<String> {
        if (catName == "角色") {
            val arr = mutableListOf("全部", "游戏", "动漫", "虚拟主播", "MOSS原创")
            if (lib.any { it.cat == "角色" && it.series == "自定义" }) arr.add("自定义")
            return arr
        }
        val m = HashMap<String, Int>()
        val seen = HashSet<String>()
        for (e in lib) {
            val key = e.en.ifEmpty { e.zh }
            if (!seen.add(key)) continue
            if (e.cat != catName) continue
            if (!settings.showNsfw && e.nsfw) continue
            val s = e.sub.ifEmpty { "全部" }
            if (s == "NSFW" && !settings.showNsfw) continue
            m[s] = (m[s] ?: 0) + 1
        }
        return listOf("全部") + m.entries.sortedByDescending { it.value }.take(12).map { it.key }
    }

    fun subsetForSub(list: List<EntryRow>): List<EntryRow> = list // 预留：列表已在 computeList 中按 sub 过滤

    /* ---------------- 选词 ---------------- */
    fun toggleTag(en: String) {
        val t = libByEn[en] ?: lib.firstOrNull { (it.en.ifEmpty { it.zh }) == en } ?: return
        if (t.cat == "角色") {
            if (chars.any { it.name == t.zh }) { toast("已在角色框里：" + t.zh); return }
            chars = chars + SelChar(name = t.zh, en = t.en, app = t.app?.blank(), desc = "", tags = emptyList())
            saveSel()
            toast("已建立角色框：" + t.zh)
            return
        }
        if (!settings.showNsfw && t.nsfw) { toast("这是 NSFW 标签，先打开「显示 NSFW」"); return }
        val i = global.indexOfFirst { it.en == en }
        global = if (i >= 0) global.filterIndexed { idx, _ -> idx != i } else global + SelTag(zh = t.zh, en = t.en, w = 1.0)
        saveSel()
    }

    fun toggleFav(en: String) {
        favs = if (favs.contains(en)) favs - en else favs + en
        store.put("pw_fav", Codec.favToJson(favs.toList()))
        toast(if (favs.contains(en)) "已收藏" else "已取消收藏")
    }

    fun saveSel() { store.put("pw_sel", Codec.selToJson(chars, global)) }

    fun saveSettings() { store.put("pw_settings", Codec.settingsToJson(settings)) }
    fun updateSettings(s: Settings) {
        settings = s
        if (tab == "draft" && !hasMossModel()) tab = "library"
        saveSettings()
    }

    /* ---------------- 应用背景 ---------------- */
    fun updateAppearance(a: Appearance) {
        val prevBg = appearance.bg
        appearance = a.copy(
            scale = a.scale.coerceIn(1f, 2.6f),
            x = a.x.coerceIn(0, 100),
            y = a.y.coerceIn(0, 100),
            blur = a.blur.coerceIn(0, 30),
            dim = a.dim.coerceIn(0, 85),
        )
        store.put("pw_appear", AppearanceCodec.toJson(appearance))
        if (appearance.bg != prevBg) refreshBgTone()
    }

    /** 背景图变化后在 IO 线程重新分析明暗，结果只在路径仍一致时写回 */
    private fun refreshBgTone() {
        val path = appearance.bg
        if (path.isEmpty()) {
            bgTone = null
            return
        }
        bgTone = null
        scope.launch {
            val tone = withContext(Dispatchers.IO) { runCatching { analyzeBgTone(path) }.getOrNull() }
            if (appearance.bg == path) bgTone = tone
        }
    }

    /** 从相册选图：解码 → 长边压到 1440 → 存 filesDir/app_bg.jpg */
    fun setBgFromUri(uri: Uri) {
        scope.launch {
            toast("正在处理背景图…", 1200)
            try {
                val path = withContext(Dispatchers.IO) {
                    val bmp = decodeUriBitmap(uri) ?: throw IllegalStateException("无法读取这张图片")
                    val dir = java.io.File(app.filesDir, "bg")
                    dir.mkdirs()
                    val file = java.io.File(dir, "app_bg.jpg")
                    val tmp = java.io.File(dir, "app_bg.tmp")
                    java.io.FileOutputStream(tmp).use { out ->
                        if (!bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, out)) throw IllegalStateException("图片保存失败")
                    }
                    bmp.recycle()
                    if (file.exists()) file.delete()
                    if (!tmp.renameTo(file)) { tmp.copyTo(file, overwrite = true); tmp.delete() }
                    file.absolutePath
                }
                bgRev++
                updateAppearance(appearance.copy(bg = path))
                toast("背景图已更新")
            } catch (e: Exception) {
                toast("设置背景失败：${e.message ?: "未知错误"}", 2600)
            }
        }
    }

    fun clearBg() {
        val old = appearance.bg
        bgRev++
        updateAppearance(appearance.copy(bg = ""))
        if (old.isNotEmpty()) runCatching { java.io.File(old).delete() }
        toast("已移除背景图", 1300)
    }

    private fun decodeUriBitmap(uri: Uri): android.graphics.Bitmap? {
        val cr = app.contentResolver
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            val src = android.graphics.ImageDecoder.createSource(cr, uri)
            return android.graphics.ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                val w = info.size.width; val h = info.size.height
                val k = min(1f, 1440f / maxOf(w, h))
                if (k < 1f) decoder.setTargetSize((w * k).toInt().coerceAtLeast(1), (h * k).toInt().coerceAtLeast(1))
                decoder.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
            }
        }
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var ss = 1
        val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
        while (maxSide / ss > 1440) ss *= 2
        val opts = android.graphics.BitmapFactory.Options().apply {
            inSampleSize = ss
            inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
        }
        return cr.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, opts) }
    }

    fun setGlobalWeight(j: Int, w: Double) {
        if (j !in global.indices) return
        global = global.mapIndexed { i, t -> if (i == j) t.copy(w = clampWeight(w)) else t }
        saveSel()
    }

    fun removeGlobal(j: Int) {
        if (j !in global.indices) return
        global = global.filterIndexed { i, _ -> i != j }
        saveSel()
    }

    fun setCharWeight(i: Int, j: Int, w: Double) {
        if (i !in chars.indices) return
        val c = chars[i]
        if (j !in c.tags.indices) return
        val tags = c.tags.mapIndexed { idx, t -> if (idx == j) t.copy(w = clampWeight(w)) else t }
        chars = chars.mapIndexed { idx, ch -> if (idx == i) ch.copy(tags = tags) else ch }
        saveSel()
    }

    fun removeCharTag(i: Int, j: Int) {
        if (i !in chars.indices) return
        val c = chars[i]
        if (j !in c.tags.indices) return
        chars = chars.mapIndexed { idx, ch -> if (idx == i) ch.copy(tags = ch.tags.filterIndexed { tj, _ -> tj != j }) else ch }
        saveSel()
    }

    fun clearGlobal() { global = emptyList(); saveSel() }
    fun clearAllSel() { chars = emptyList(); global = emptyList(); saveSel() }
    fun removeChar(i: Int) {
        if (i !in chars.indices) return
        val nm = chars[i].name
        chars = chars.filterIndexed { idx, _ -> idx != i }
        saveSel()
        toast("已移除角色：$nm")
    }
    fun updateCharDesc(i: Int, desc: String) {
        if (i !in chars.indices) return
        chars = chars.mapIndexed { idx, ch -> if (idx == i) ch.copy(desc = desc) else ch }
        saveSel()
    }

    fun addCharTag(i: Int, t: TagEntry) {
        if (i !in chars.indices) return
        val c = chars[i]
        val en = t.en.ifEmpty { t.zh }
        if (c.tags.any { it.en == en }) { toast("已在该角色框里"); return }
        val tag = SelTag(zh = t.zh, en = en, w = 1.0)
        chars = chars.mapIndexed { idx, ch -> if (idx == i) ch.copy(tags = ch.tags + tag) else ch }
        saveSel()
        toast("已加入：${t.zh}")
    }

    fun detectConflicts(): List<String> {
        val pairs = listOf(
            listOf(listOf("裸体", "全裸", "裸体围裙"), listOf("校服", "连衣裙", "衬衫", "制服", "女仆", "和服", "泳装", "比基尼")),
            listOf(listOf("室内", "卧室", "教室", "客厅"), listOf("室外", "街道", "公园", "海滩")),
            listOf(listOf("一个人", "1girl"), listOf("两个", "2girls", "多人")),
            listOf(listOf("笑"), listOf("哭")),
        )
        val all = global.map { it.zh } + chars.flatMap { c -> c.tags.map { it.zh } }
        val out = mutableListOf<String>()
        for ((A, B) in pairs) {
            val a = all.firstOrNull { z -> A.any { z.contains(it) } }
            val b = all.firstOrNull { z -> B.any { z.contains(it) } && z != a }
            if (a != null && b != null) out.add("$a × $b")
        }
        if (chars.size >= 2) {
            val seen = HashSet<String>()
            chars.forEach { c -> if (c.name.isNotEmpty()) { if (!seen.add(c.name)) out.add("重复角色：" + c.name) } }
        }
        return out
    }

    /* ---------------- 角色编辑 ---------------- */
    fun openNewRole() { sheet = Sheet.RoleEdit("new", -1) }
    fun openEditChar(i: Int) {
        val c = chars.getOrNull(i) ?: return
        val libSub = lib.firstOrNull { it.cat == "角色" && it.zh == c.name }?.series ?: ""
        sheet = Sheet.RoleEdit("char", i, c.name, libSub.ifEmpty { "自定义" })
    }

    fun saveRoleEdit(mode: String, charIdx: Int, name: String, work: String, app: AppInfo) {
        val nm = name.trim()
        if (nm.isEmpty()) { toast("先填角色名"); return }
        if (mode == "new") {
            val en = charKey(nm, "")
            val ei = customChars.indexOfFirst { it.zh == nm || it.en == en }
            val entry = TagEntry(
                zh = nm, en = en, cat = "角色", sub = work.trim().ifEmpty { "自定义" }, nsfw = false,
                app = app.blank(), custom = true, from = if (ei >= 0) customChars[ei].from else null,
            )
            val list = customChars.toMutableList()
            if (ei >= 0) list[ei] = entry else list.add(entry)
            customChars = list
            store.put("pw_custom", customToJson(list))
            rebuildLibrary()
            if (chars.none { it.name == nm }) {
                chars = chars + SelChar(name = nm, en = en, app = app.blank())
                saveSel()
            }
            toast("已加入角色框：$nm")
        } else if (charIdx in chars.indices) {
            val c = chars[charIdx]
            chars = chars.mapIndexed { i, ch -> if (i == charIdx) ch.copy(app = app.blank()) else ch }
            saveSel()
            val ci = customChars.indexOfFirst { it.zh == c.name }
            if (ci >= 0) {
                val list = customChars.toMutableList()
                list[ci] = list[ci].copy(app = app.blank())
                customChars = list
                store.put("pw_custom", customToJson(list))
                rebuildLibrary()
            }
            toast("外观已更新")
        }
        sheet = null
    }

    private fun customToJson(list: List<TagEntry>): String = buildJsonArray {
        for (e in list) add(buildJsonObject {
            put("zh", JsonPrimitive(e.zh)); put("en", JsonPrimitive(e.en)); put("sub", JsonPrimitive(e.sub))
            e.from?.let { put("from", JsonPrimitive(it)) }
            put("app", buildJsonObject {
                val a = e.app ?: AppInfo()
                put("hair", JsonPrimitive(a.hair)); put("eyes", JsonPrimitive(a.eyes)); put("outfit", JsonPrimitive(a.outfit))
                put("body", JsonPrimitive(a.body)); put("chest", JsonPrimitive(a.chest))
            })
        })
    }.toString()

    private fun parseCustomChars(text: String?): List<TagEntry> {
        if (text.isNullOrEmpty()) return emptyList()
        return try {
            Json.parseToJsonElement(text).let { el ->
                (el as? JsonArray)?.map { it.jsonObject }.orEmpty().mapNotNull { o ->
                    val zh = (o["zh"] as? JsonPrimitive)?.content ?: return@mapNotNull null
                    val ao = o["app"] as? JsonObject
                    TagEntry(
                        zh = zh, en = (o["en"] as? JsonPrimitive)?.content ?: zh, cat = "角色",
                        sub = (o["sub"] as? JsonPrimitive)?.content ?: "自定义", nsfw = false,
                        app = AppInfo(
                            hair = (ao?.get("hair") as? JsonPrimitive)?.content ?: "",
                            eyes = (ao?.get("eyes") as? JsonPrimitive)?.content ?: "",
                            outfit = (ao?.get("outfit") as? JsonPrimitive)?.content ?: "",
                            body = (ao?.get("body") as? JsonPrimitive)?.content ?: "",
                            chest = (ao?.get("chest") as? JsonPrimitive)?.content ?: "",
                        ),
                        custom = true, from = (o["from"] as? JsonPrimitive)?.content,
                    )
                } ?: emptyList()
            }
        } catch (e: Exception) { emptyList() }
    }

    /* ---------------- 生成 ---------------- */
    fun selectedModels(): List<String> {
        val arr = settings.models?.filter { MODEL_KEYS.contains(it) } ?: emptyList()
        return if (arr.isNotEmpty()) MODEL_KEYS.filter { arr.contains(it) } else MODEL_KEYS.toList()
    }

    fun modelShortName(k: String): String = when (k) {
        "moss" -> "MOSS"; "wai" -> "WAI"; "pony" -> "Pony"; "anima" -> "Animagine"; "krea" -> "Krea2"; else -> k
    }

    fun hasApi(): Boolean = apiCfg.key.trim().isNotEmpty()

    fun buildGenerateReq(): GenReq = GenReq(
        tags = global.map { WeightedTag(it.en, it.w) }.toMutableList(),
        chars = chars.map { c ->
            GenChar(
                name = c.name, zh = c.name, en = c.en, pos = "", app = c.app,
                desc = if (c.desc.isNotEmpty()) fillApp(c.name, c.desc, c.app) else "",
                tags = c.tags.map { t -> WeightedTag(t.en.ifEmpty { t.zh }, if (t.w == 0.0) 1.0 else t.w) }.toMutableList(),
            )
        }.toMutableList(),
        density = settings.density, nsfw = settings.nsfwMode, neg = settings.neg,
        loraTriggers = selectedLoraTriggerTags(),
    )

    private fun generationLib(): List<TagEntry> {
        val extra = mutableListOf<TagEntry>()
        val seen = lib.map { it.en }.toMutableSet()
        for (t in allSelectedTags()) {
            val en = t.en
            if (en.isEmpty() || seen.contains(en)) continue
            if (libByEn.containsKey(en)) { seen.add(en); continue }
            seen.add(en)
            extra.add(TagEntry(zh = t.zh.ifEmpty { en }, en = en, cat = t.cat.ifEmpty { "道具" }, sub = t.sub.ifEmpty { "全部" }))
        }
        return if (extra.isNotEmpty()) lib + extra else lib
    }

    fun runGenerate(onlyMoss: Boolean = false) {
        val req = buildGenerateReq()
        if (global.isEmpty() && chars.isEmpty() && req.loraTriggers.isEmpty()) { toast("先选标签"); return }
        val res = try {
            prepareGenerate(req, generationLib(), charsApp, tagsRaw).second
        } catch (e: Exception) {
            toast("生成失败：" + (e.message ?: "")); return
        }
        scope.launch {
            if (settings.polish == "api") {
                if (!hasApi()) {
                    res.note = "API未配置 · 已用模板"
                } else {
                    busy = "正在润色 MOSS" to "调用 API 重写中文段落，10–30 秒"
                    try {
                        val sys = if (settings.nsfwMode) POLISH_SYS_NSFW else POLISH_SYS_SFW
                        val ap = chat(sys, res.moss, 700, 0.6, 120000)
                        if (ap.length > 30 && ap.trim() != res.moss.trim()) {
                            res.moss = prependLoraTriggers(req.loraTriggers, ap)
                            res.note = "API润色"
                        }
                        else res.note = "API空 · 已用模板"
                    } catch (e: Exception) {
                        res.note = "API失败 · 已用模板：" + (e.message ?: "").take(34)
                    } finally { busy = null }
                }
            } else {
                res.note = "模板拼接"
            }
            val rec = ResultRec(res, onlyMoss, System.currentTimeMillis())
            result = rec
            store.put("pw_result", Codec.resultToJson(rec))
            resultFilter = if (onlyMoss && selectedModels().contains("moss")) "moss" else "all"
            tab = "results"
            toast("已生成 · " + res.note)
        }
    }

    fun resultBlocks(res: GenRes?): List<OutBlock> {
        if (res == null) return emptyList()
        return listOf(
            OutBlock("moss", "moss", "MOSS 中文", "中文自然语言 · 更适合中文模型", res.moss.ifEmpty { "—" }, serif = true),
            OutBlock("neg_moss", "moss", "负向 · MOSS", "中文负向词", res.neg_zh.ifEmpty { res.neg_moss }.ifEmpty { "—" }, dark = true),
            OutBlock("wai", "wai", "WAI / NoobAI", "Illustrious 系标签串", res.wai.ifEmpty { "—" }),
            OutBlock("neg", "wai", "负向 · WAI", "完整负向 + 冲突自适应", res.neg.ifEmpty { "—" }, dark = true),
            OutBlock("pony", "pony", "Pony V6 XL", "score_9 前缀 + Pony 专用负向", res.pony.ifEmpty { "—" }),
            OutBlock("neg_pony", "pony", "负向 · Pony", "Pony 专用负向", res.neg_pony.ifEmpty { "—" }, dark = true),
            OutBlock("anima", "anima", "Animagine XL", "anime 质量前缀", res.anima.ifEmpty { "—" }),
            OutBlock("neg_anima", "anima", "负向 · Animagine", "与 WAI 同源，单角色追加防克隆词", res.neg_anima.ifEmpty { "—" }, dark = true),
            OutBlock("krea", "krea", "Krea2 自然语言", "英文整句描述 · CFG=1 模型", res.krea.ifEmpty { "—" }),
            OutBlock("neg_krea", "krea", "负向 · Krea2", "该模型 CFG=1，负向不生效", res.neg_krea.ifEmpty { "该模型 CFG=1，负向不生效（需把 KSampler cfg 调到 3 以上才起作用）" }, dark = true, disabled = true),
        )
    }

    fun visibleResultBlocks(res: GenRes?, ignoreFilter: Boolean = false): List<OutBlock> {
        if (res == null) return emptyList()
        val ms = selectedModels()
        return resultBlocks(res).filter { b ->
            if (!ms.contains(b.group)) return@filter false
            if (!ignoreFilter && !settings.resultNeg && b.dark) return@filter false
            true
        }
    }

    fun resultSummary(): String {
        val ms = selectedModels()
        val r = result
        if (r != null && r.onlyMoss) return if (ms.contains("moss")) "仅 MOSS" else "仅 MOSS（未勾选）"
        return if (ms.size == MODEL_KEYS.size) "五套输出" else ms.joinToString(" · ") { modelShortName(it) }
    }

    fun copyAllResult() {
        val rec = result ?: return
        val all = settings.copyScope == "all"
        val blocks = if (all) resultBlocks(rec.res) else visibleResultBlocks(rec.res)
        val text = blocks.joinToString("\n\n") { "【${it.title}】\n${it.text}" }
        if (copyText(text)) toast("已复制 ${blocks.size} 个区块" + if (all) "（全部 5 套）" else "（所选模型）")
        else toast("复制失败，请长按文本手动复制")
    }

    /* ---------------- Nightmare 联动（复制提示词并跳转） ---------------- */
    /**
     * 结果区块 → 复制给 Nightmare 的提示词：复制当前卡片显示的内容（负向卡片即负向提示词），
     * 占位「—」或空内容时回退到同组正向（负向区块配同模型正向区块），仍为空则返回空串。
     */
    fun nightmarePromptText(b: OutBlock): String {
        val rec = result
        val blocks = if (rec != null) resultBlocks(rec.res) else emptyList()
        fun clean(t: String) = if (t == "—") "" else t
        return clean(b.text).ifBlank {
            if (b.dark) blocks.firstOrNull { it.group == b.group && !it.dark }?.text.orEmpty() else ""
        }.trim()
    }

    /** 复制提示词到剪贴板并跳转打开 Nightmare（Nightmare 没有可自动填输入框的接口，复制后由用户在 Nightmare 粘贴） */
    fun copyAndOpenNightmare(b: OutBlock) {
        val text = nightmarePromptText(b)
        if (text.isBlank()) {
            toast("这个区块没有可复制的提示词")
            return
        }
        val copied = copyText(text)
        val opened = nightmareOpenOverride?.invoke() ?: openNightmareApp()
        when {
            !copied -> toast("复制失败，请长按文本手动复制")
            opened -> toast("已复制${if (b.dark) "负向" else ""}提示词，正在打开 Nightmare", 1800)
            else -> toast("已复制提示词，但未找到 Nightmare 应用", 2600)
        }
    }

    private fun openNightmareApp(): Boolean {
        val intent = app.packageManager.getLaunchIntentForPackage(NIGHTMARE_PACKAGE) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { app.startActivity(intent) }.isSuccess
    }

    /* ---------------- API ---------------- */
    private fun normalizeChatUrl(u: String): String {
        val s = u.trim().trimEnd('/')
        if (Regex("/chat/completions$").containsMatchIn(s)) return s
        if (Regex("/v1$").containsMatchIn(s)) return "$s/chat/completions"
        return "$s/v1/chat/completions"
    }

    suspend fun chat(system: String, user: String, maxTokens: Int = 800, temperature: Double = 0.7, timeoutMs: Int = 120000): String {
        val key = apiCfg.key.trim()
        if (key.isEmpty()) throw RuntimeException("未配置 API Key")
        val url = normalizeChatUrl(apiCfg.url)
        val body = buildJsonObject {
            put("model", JsonPrimitive(apiCfg.model.ifEmpty { "deepseek-chat" }))
            put("messages", buildJsonArray {
                add(buildJsonObject { put("role", JsonPrimitive("system")); put("content", JsonPrimitive(system)) })
                add(buildJsonObject { put("role", JsonPrimitive("user")); put("content", JsonPrimitive(user)) })
            })
            put("temperature", JsonPrimitive(temperature))
            put("max_tokens", JsonPrimitive(maxTokens))
            put("stream", JsonPrimitive(false))
        }.toString()
        val text = try {
            Net.postJson(url, mapOf("Authorization" to "Bearer $key"), body, timeoutMs)
        } catch (e: Exception) {
            apiState = "fail"
            throw RuntimeException("网络请求失败：" + (e.message ?: ""))
        }
        val obj = try { Json.parseToJsonElement(text).jsonObject } catch (e: Exception) {
            apiState = "fail"; throw RuntimeException("API 返回异常")
        }
        val err = obj["error"]
        if (err != null) {
            apiState = "fail"
            val msg = if (err is JsonObject) (err["message"] as? JsonPrimitive)?.content ?: "API 错误" else "API 错误"
            throw RuntimeException(msg)
        }
        val content = ((obj["choices"] as? JsonArray)?.firstOrNull() as? JsonObject)?.get("message")
            ?.let { it as? JsonObject }?.get("content")?.let { (it as? JsonPrimitive)?.content } ?: ""
        if (content.isEmpty()) { apiState = "fail"; throw RuntimeException("API 返回为空") }
        apiState = "ok"
        return content.trim()
    }

    fun saveApi(cfg: ApiCfg) {
        apiCfg = cfg
        store.put("pw_api", Codec.apiToJson(cfg))
    }

    fun testApi() {
        if (!hasApi()) { toast("先填写 API Key"); return }
        scope.launch {
            try {
                chat("You are a ping responder.", "ping", 8, 0.0, 20000)
                toast("API 已连接")
            } catch (e: Exception) {
                toast("API 测试失败：" + (e.message ?: "").take(50))
            }
        }
    }

    /* ---------------- 草稿 ---------------- */
    fun applyDraft(s: String) { draft = s; store.put("pw_draft", s) }

    fun parseDraftAction() {
        val text = draft.trim()
        if (text.length < 2) { toast("先写一段描述或草稿"); return }
        val d = parseText(text, lib, idx)
        val newChars = chars.toMutableList()
        val names = mutableListOf<String>()
        for (c in d.chars) {
            val nm = c.zh.ifEmpty { c.tag }
            val desc = c.desc.ifEmpty { text.split(Regex("[。\\n]")).filter { it.contains(nm) }.joinToString("，") }
            val tags = c.features.mapIndexed { i, z -> SelTag(zh = z, en = c.features_en.getOrElse(i) { z }, w = 1.0) }
            val oi = newChars.indexOfFirst { it.name == nm }
            if (oi >= 0) {
                val old = newChars[oi]
                val merged = old.tags.toMutableList()
                for (t in tags) if (merged.none { it.en.ifEmpty { it.zh } == t.en.ifEmpty { it.zh } }) merged.add(t)
                newChars[oi] = old.copy(tags = merged, desc = if (desc.isNotEmpty() && desc.length > old.desc.length) desc else old.desc)
            } else {
                val hit = lib.firstOrNull { it.cat == "角色" && it.zh == nm }
                newChars.add(SelChar(name = nm, en = hit?.en ?: "", app = c.app ?: hit?.app?.blank(), desc = desc, tags = tags))
            }
            names.add(nm)
        }
        chars = newChars
        val newGlobal = global.toMutableList()
        for (t in d.tags) {
            val x = lib.firstOrNull { it.en == t.en || it.en == t.zh }
            val zh = x?.zh ?: t.zh
            if (zh.isEmpty()) continue
            if (newGlobal.none { it.en == t.en }) newGlobal.add(SelTag(zh = zh, en = t.en, w = 1.0))
        }
        global = newGlobal
        saveSel()
        parseInfo = ParseInfo(d.chars.size, d.tags.size, names.joinToString("、").ifEmpty { "没有识别到角色，标签已进入全局已选" })
        toast("拆解完成：${d.chars.size} 个角色、${d.tags.size} 个标签")
    }

    fun expandDraftAction() {
        val text = draft.trim()
        if (text.length < 4) { toast("先写一段描述"); return }
        if (!hasApi()) { toast("先配置 API Key 才能扩写"); sheet = Sheet.Api; return }
        busy = "AI 正在扩写" to "可能需要 15–60 秒，请稍候"
        scope.launch {
            try {
                val prep = prepareExpand(text, settings.nsfwMode, lib, tagsRaw)
                val raw = chat(prep.system, prep.prompt, 1200, 0.85, 180000)
                var engine = if (settings.nsfwMode) "api-nsfw" else "api-safe"
                var out = prep.src
                if (raw.length >= 20) {
                    out = polishModelOutput(raw, prep.names, prep.hint).ifEmpty { raw }
                } else engine = "fallback"
                val fin = finalizeExpand(out, prep.src, prep.guard, prep.hdrNames, prep.hdrDesc, settings.nsfwMode, tagsRaw)
                expandOut = ExpandOut(fin.expanded, fin.filtered, engine)
                hist = (listOf(HistItem(nowTime(), fin.expanded)) + hist).take(30)
                store.put("pw_hist", Codec.histToJson(hist))
                toast(if (fin.filtered > 0) "扩写完成（已过滤 ${fin.filtered} 处露骨内容）" else "扩写完成")
            } catch (e: Exception) {
                toast("扩写失败：" + (e.message ?: "").take(60))
            } finally {
                busy = null
            }
        }
    }

    fun draftMossAction() {
        if (global.isEmpty() && chars.isEmpty()) {
            val src = draft.trim()
            if (src.isEmpty()) { toast("先写描述或选标签"); return }
            parseDraftAction()
        }
        runGenerate(onlyMoss = true)
    }

    fun fillDraftFromExpand() {
        expandOut?.let { applyDraft(it.text); toast("已填入草稿") }
    }

    fun clearHist() { hist = emptyList(); store.put("pw_hist", Codec.histToJson(hist)) }

    /* ---------------- 画风库 ---------------- */
    fun toggleStyle(tag: String, name: String) {
        val i = global.indexOfFirst { it.en == tag }
        global = if (i >= 0) global.filterIndexed { idx, _ -> idx != i } else global + SelTag(zh = name, en = tag, w = 1.0)
        saveSel()
    }

    /* ---------------- 标签预览图 ---------------- */
    private fun loadPvCache(): LinkedHashMap<String, List<PreviewImage>> {
        val out = LinkedHashMap<String, List<PreviewImage>>()
        val text = store.get("pw_pv_cache") ?: return out
        try {
            val o = Json.parseToJsonElement(text).jsonObject
            for ((tag, arr) in o) {
                val items = (arr as? JsonArray)?.mapNotNull { el ->
                    val eo = el as? JsonObject ?: return@mapNotNull null
                    PreviewImage(Codec.jstr(eo["id"]), Codec.jstr(eo["url"]), Codec.jstr(eo["preview"]))
                } ?: continue
                if (items.isNotEmpty()) out[tag] = items
            }
        } catch (e: Exception) { /* ignore */ }
        return out
    }

    private fun savePvCache() {
        if (!settings.previewCache) return
        val limited = LinkedHashMap<String, List<PreviewImage>>()
        for ((k, v) in pvPersist) {
            if (limited.size >= 60) break
            limited[k] = v
        }
        pvPersist = limited
        val obj = buildJsonObject {
            for ((tag, items) in pvPersist) {
                put(tag, buildJsonArray {
                    for (it in items) add(buildJsonObject {
                        put("id", JsonPrimitive(it.id)); put("url", JsonPrimitive(it.url)); put("preview", JsonPrimitive(it.preview))
                    })
                })
            }
        }
        store.put("pw_pv_cache", obj.toString())
    }

    fun togglePreview(en: String) {
        if (pvOpen.contains(en)) { pvOpen = pvOpen - en; return }
        pvOpen = pvOpen + en
        if (!previewPools.containsKey(en) && !pvLoading.contains(en)) loadPreview(en, fresh = false)
    }

    fun previewNext(en: String) {
        val p = previewPools[en] ?: return
        if (p.items.size < 2) return
        previewPools = previewPools + (en to p.copy(index = (p.index + 1) % p.items.size))
    }

    fun retryPreview(en: String) { loadPreview(en, fresh = true) }

    private fun loadPreview(en: String, fresh: Boolean) {
        if (pvLoading.contains(en)) return
        if (!online) { pvError = pvError + (en to "当前未联网，无法加载预览图"); return }
        if (!fresh && settings.previewCache) {
            val cached = pvPersist[en]
            if (!cached.isNullOrEmpty()) {
                previewPools = previewPools + (en to PreviewPool(cached, 0))
                return
            }
        }
        pvLoading = pvLoading + en
        pvError = pvError - en
        scope.launch {
            try {
                val pool = fetchSafebooru(en)
                if (pool.isEmpty()) {
                    pvError = pvError + (en to "没有找到匹配的图片")
                    previewPools = previewPools + (en to PreviewPool(emptyList(), 0))
                } else {
                    previewPools = previewPools + (en to PreviewPool(pool, 0))
                    if (settings.previewCache) {
                        pvPersist.remove(en)
                        pvPersist[en] = pool
                        savePvCache()
                    }
                }
            } catch (e: Exception) {
                pvError = pvError + (en to "加载失败：点击重试")
            } finally {
                pvLoading = pvLoading - en
            }
        }
    }

    private suspend fun fetchSafebooru(en: String): List<PreviewImage> {
        val tag = en.trim().lowercase().replace(Regex("\\s+"), "_").trim('_')
        if (tag.isEmpty()) return emptyList()
        val url = "https://safebooru.org/index.php?page=dapi&s=post&q=index&json=1&tags=${URLEncoder.encode(tag, "UTF-8")}&limit=24&pid=0"
        val data = Net.getJson(url, emptyMap(), 15000) ?: throw RuntimeException("加载失败")
        val arr = data as? JsonArray ?: return emptyList()
        val out = mutableListOf<PreviewImage>()
        val seen = HashSet<String>()
        for (el in arr) {
            val o = el as? JsonObject ?: continue
            val id = Codec.jstr(o["id"])
            if (id.isEmpty() || !seen.add(id)) continue
            val u = listOf("sample_url", "preview_url", "file_url").map { Codec.jstr(o[it]) }.firstOrNull { it.startsWith("http") } ?: continue
            val prev = Codec.jstr(o["preview_url"]).ifEmpty { u }
            out.add(PreviewImage(id, u, prev))
        }
        return out
    }

    fun previewCacheStat(): String {
        val tags = previewPools.keys.size
        val imgs = previewPools.values.sumOf { it.items.size }
        return if (tags == 0) "暂无缓存" else "已缓存 $tags 个标签 · $imgs 张候选图"
    }

    fun clearPreviewCache() {
        previewPools = emptyMap()
        pvPersist.clear()
        pvOpen = emptySet()
        pvError = emptyMap()
        store.remove("pw_pv_cache")
        toast("已清理预览图缓存")
    }

    /* ---------------- 更新检查 ---------------- */
    private fun parseVersion(v: String): List<Int>? {
        val m = Regex("^v?(\\d+)\\.(\\d+)\\.(\\d+)", RegexOption.IGNORE_CASE).find(v.trim()) ?: return null
        return listOf(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
    }

    private fun compareVersion(a: String, b: String): Int {
        val x = parseVersion(a) ?: return 0
        val y = parseVersion(b) ?: return 0
        for (i in 0..2) if (x[i] != y[i]) return x[i] - y[i]
        return 0
    }

    fun isUpdateDismissed(): Boolean {
        val u = update ?: return true
        return updateDismiss == u.version
    }

    fun dismissUpdate() {
        update?.let { updateDismiss = it.version; store.put("pw_update_dismiss", it.version) }
    }

    fun checkForUpdate(silent: Boolean = true) {
        if (updateChecking) return
        if (!online) { if (!silent) toast("当前未联网，无法检查更新"); return }
        updateChecking = true
        scope.launch {
            try {
                val res = Net.getJson(RELEASE_API, mapOf("Accept" to "application/vnd.github+json"), 9000)
                val obj = res as? JsonObject ?: throw RuntimeException("bad")
                val tag = Codec.jstr(obj["tag_name"]).ifEmpty { Codec.jstr(obj["name"]) }.trim()
                if (parseVersion(tag) == null) throw RuntimeException("bad version")
                if (compareVersion(tag, APP_VERSION) > 0) {
                    val assets = obj["assets"] as? JsonArray ?: JsonArray(emptyList())
                    val apk = assets.mapNotNull { it as? JsonObject }.firstOrNull { Codec.jstr(it["name"]).endsWith(".apk", true) }
                    val info = UpdateInfo(
                        version = tag.replace(Regex("^v", RegexOption.IGNORE_CASE), ""), tag = tag,
                        url = Codec.jstr(obj["html_url"]).ifEmpty { "$APP_REPO_URL/releases" },
                        notes = Codec.jstr(obj["body"]).trim().take(1400),
                        apkUrl = apk?.let { Codec.jstr(it["browser_download_url"]) } ?: "",
                    )
                    update = info
                    if (!silent) toast("发现新版本 $tag")
                } else {
                    update = null
                    if (!silent) toast("已是最新版本 v$APP_VERSION")
                }
            } catch (e: Exception) {
                if (!silent) toast("检查更新失败，请检查网络后重试")
            } finally {
                updateChecking = false
            }
        }
    }

    /* ---------------- 联网 ---------------- */
    private fun registerNetworkWatch() {
        try {
            val cm = app.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) { scope.launch { refreshOnline() } }
                override fun onLost(network: Network) { scope.launch { refreshOnline() } }
            })
        } catch (e: Exception) { /* ignore */ }
    }

    fun refreshOnline() {
        if (netChecking) return
        netChecking = true
        scope.launch {
            val ok = try {
                coroutineScope {
                    val a = async { Net.ping("https://www.baidu.com/favicon.ico", 2500) }
                    val b = async { Net.ping("https://api.github.com/zen", 2500) }
                    a.await() || b.await()
                }
            } catch (e: Exception) { false }
            netChecking = false
            markOnline(ok)
        }
    }

    private fun markOnline(ok: Boolean) {
        val was = online
        online = ok
        if (ok && !was) toast("网络已恢复", 1200)
    }

    /* ---------------- 导航 ---------------- */
    /** 常用模型（偏好）是否包含 MOSS：不含时底栏隐藏「草稿」 */
    fun hasMossModel(): Boolean = selectedModels().contains("moss")

    fun switchTab(t: String) {
        if (t == "draft" && !hasMossModel()) {
            if (tab != "library") tab = "library"
            return
        }
        if (tab == t) return
        tab = t
    }

    /* ---------------- 权重弹层辅助 ---------------- */
    fun weightItem(kind: String, i: Int, j: Int): SelTag? = if (kind == "g") global.getOrNull(i) else chars.getOrNull(i)?.tags?.getOrNull(j)

    fun setWeightFromSheet(value: Double) {
        val s = sheet as? Sheet.Weight ?: return
        if (s.kind == "g") setGlobalWeight(s.i, value) else setCharWeight(s.i, s.j, value)
    }

    fun removeWeightItem() {
        val s = sheet as? Sheet.Weight ?: return
        if (s.kind == "g") removeGlobal(s.i) else removeCharTag(s.i, s.j)
        sheet = null
    }

    /* ---------------- LoRA Manager ---------------- */
    private fun saveLoras() { store.put("pw_loras", LoraCodec.itemsToJson(loras)) }
    private fun saveLoraSelection() { store.put("pw_lora_sel", loraSelected.joinToString("\n")) }
    private fun saveLoraCombos() { store.put("pw_lora_combos", LoraComboCodec.listToJson(loraCombos)) }
    private fun saveLoraComboSelection() { store.put("pw_lora_combo_sel", loraComboSelected) }

    /** 当前生效的 Lora 组合（未选择或已被移除时为 null） */
    fun activeLoraCombo(): LoraCombo? =
        if (loraComboSelected.isEmpty()) null else loraCombos.firstOrNull { it.id == loraComboSelected }

    /** 组合内的 LoRA（按组合成员顺序，跳过已不存在的） */
    fun loraComboMembers(combo: LoraCombo): List<LoraItem> {
        val map = loras.associateBy { it.uri }
        return combo.members.mapNotNull { map[it] }
    }

    /** 单击卡片：选中变绿；再次单击取消。顺序即生成时触发词的先后顺序。选中组合期间禁止单选 */
    fun toggleLoraSelected(id: String) {
        if (loras.none { it.uri == id }) return
        if (activeLoraCombo() != null) {
            toast("已选中 Lora 组合，请先取消组合再选择 LoRA")
            return
        }
        loraSelected = if (loraSelected.contains(id)) loraSelected.filterNot { it == id } else loraSelected + id
        saveLoraSelection()
    }

    /** 已选 LoRA：选中组合时返回组合内全部成员；否则按单选顺序返回 */
    fun selectedLoras(): List<LoraItem> {
        val combo = activeLoraCombo()
        if (combo != null) return loraComboMembers(combo)
        if (loraSelected.isEmpty()) return emptyList()
        val map = loras.associateBy { it.uri }
        return loraSelected.mapNotNull { map[it] }
    }

    /** 已选 LoRA 的触发词（按选择顺序，每个触发词独立标签）；选中组合时包含组合内全部 LoRA 的触发词 */
    fun selectedLoraTriggerTags(): List<String> {
        val out = mutableListOf<String>()
        val seen = HashSet<String>()
        for (item in selectedLoras()) {
            for (tag in splitLoraTrigger(item.trigger)) {
                if (seen.add(tag.lowercase(Locale.ROOT))) out.add(tag)
            }
        }
        return out
    }

    /** 应用内重命名 LoRA：只改变显示名称（alias），不修改 name / fileName 与源文件 */
    fun renameLora(id: String, newName: String) {
        val item = loras.firstOrNull { it.uri == id } ?: return
        val t = newName.trim()
        if (t.isEmpty()) { toast("名称不能为空"); return }
        val alias = if (t == item.name) "" else t
        loras = loras.map { if (it.uri == id) it.copy(alias = alias) else it }
        saveLoras()
        toast("已重命名为「$t」")
    }

    /* ---------------- Lora 组合 ---------------- */

    /**
     * 选择 / 取消选择一个 Lora 组合：
     * - 再次点击已选组合：取消选择；
     * - 已选中其他组合：必须先取消当前组合，否则拒绝并提示；
     * - 选中组合时清空单选 LoRA，防止混淆（之后单选 LoRA 会被拒绝直到取消组合）。
     */
    fun toggleLoraComboSelected(id: String) {
        val combo = loraCombos.firstOrNull { it.id == id } ?: return
        if (loraComboSelected == id) {
            loraComboSelected = ""
            saveLoraComboSelection()
            return
        }
        val cur = activeLoraCombo()
        if (cur != null) {
            toast("已选中 Lora 组合「${cur.name}」，请先取消后再选择其他组合")
            return
        }
        if (loraSelected.isNotEmpty()) {
            loraSelected = emptyList()
            saveLoraSelection()
        }
        loraComboSelected = id
        saveLoraComboSelection()
        toast("已选中 Lora 组合「${combo.name}」")
    }

    /** 创建 Lora 组合：名称必填，至少包含一个存在的 LoRA；成员按传入顺序保存 */
    fun addLoraCombo(name: String, memberUris: List<String>): Boolean {
        val n = name.trim()
        if (n.isEmpty()) { toast("请输入组合名称"); return false }
        val known = loras.map { it.uri }.toSet()
        val members = memberUris.filter { it in known }.distinct()
        if (members.isEmpty()) { toast("请至少选择一个 LoRA"); return false }
        val id = "combo_" + System.currentTimeMillis().toString(36) + "_" + (loraCombos.size + 1)
        loraCombos = loraCombos + LoraCombo(id = id, name = n, members = members)
        saveLoraCombos()
        toast("已创建 Lora 组合「$n」")
        return true
    }

    /** 更改 Lora 组合：在原组合基础上增减成员（可同时改名），保留组合 id 与自定义封面 */
    fun updateLoraCombo(id: String, name: String, memberUris: List<String>): Boolean {
        val combo = loraCombos.firstOrNull { it.id == id } ?: return false
        val n = name.trim()
        if (n.isEmpty()) { toast("请输入组合名称"); return false }
        val known = loras.map { it.uri }.toSet()
        val members = memberUris.filter { it in known }.distinct()
        if (members.isEmpty()) { toast("请至少选择一个 LoRA"); return false }
        loraCombos = loraCombos.map { if (it.id == id) it.copy(name = n, members = members) else it }
        saveLoraCombos()
        toast("已更新 Lora 组合「$n」")
        return true
    }

    fun renameLoraCombo(id: String, newName: String) {
        val combo = loraCombos.firstOrNull { it.id == id } ?: return
        val n = newName.trim()
        if (n.isEmpty()) { toast("组合名称不能为空"); return }
        if (n == combo.name) return
        loraCombos = loraCombos.map { if (it.id == id) it.copy(name = n) else it }
        saveLoraCombos()
        toast("已重命名为「$n」")
    }

    /** 更换 Lora 组合图片（只从系统选择器选择）：复制到私有目录并替换自定义封面 */
    fun setLoraComboCoverFromUri(id: String, uri: Uri) {
        val old = loraCombos.firstOrNull { it.id == id }?.cover.orEmpty()
        scope.launch {
            val path = withContext(Dispatchers.IO) { saveLoraCoverFromUri(app, "combo_$id", uri) }
            if (path == null) {
                toast("组合图片读取失败，请换一张图片")
                return@launch
            }
            if (loraCombos.none { it.id == id }) {
                deleteLoraCoverFile(path)
                return@launch
            }
            loraCombos = loraCombos.map { if (it.id == id) it.copy(cover = path) else it }
            saveLoraCombos()
            if (old.isNotEmpty() && old != path) deleteLoraCoverFile(old)
            toast("已更新组合图片")
        }
    }

    /** 删除 Lora 组合：只移除组合本身，不删除组合内的 LoRA 或源文件 */
    fun deleteLoraCombo(id: String) {
        val combo = loraCombos.firstOrNull { it.id == id } ?: return
        loraCombos = loraCombos.filterNot { it.id == id }
        if (loraComboSelected == id) { loraComboSelected = ""; saveLoraComboSelection() }
        saveLoraCombos()
        if (combo.cover.isNotEmpty()) deleteLoraCoverFile(combo.cover)
        toast("已删除 Lora 组合「${combo.name}」")
    }

    /** 清理组合里已经不存在的 LoRA；成员全被移除的组合一并删除 */
    private fun pruneLoraCombos() {
        val known = loras.map { it.uri }.toSet()
        val pruned = loraCombos.mapNotNull { c ->
            val ms = c.members.filter { it in known }
            when {
                ms.isEmpty() -> {
                    if (c.cover.isNotEmpty()) deleteLoraCoverFile(c.cover)
                    null
                }
                ms.size != c.members.size -> c.copy(members = ms)
                else -> c
            }
        }
        if (pruned != loraCombos) {
            loraCombos = pruned
            saveLoraCombos()
        }
        if (loraComboSelected.isNotEmpty() && pruned.none { it.id == loraComboSelected }) {
            loraComboSelected = ""
            saveLoraComboSelection()
        }
    }

    /** 打开 / 关闭全屏触发词设置页 */
    fun openLoraTrigger(id: String) {
        if (loras.none { it.uri == id }) return
        loraTriggerId = id
    }

    fun closeLoraTrigger() { loraTriggerId = null }

    /** 保存触发词（留空即清除），关闭全屏页并回到 Lora Manager */
    fun saveLoraTrigger(id: String, text: String) {
        val item = loras.firstOrNull { it.uri == id }
        if (item != null) {
            val t = normalizeLoraTrigger(text)
            loras = loras.map { if (it.uri == id) it.copy(trigger = t) else it }
            saveLoras()
            toast(if (t.isEmpty()) "已清空触发词" else "已保存触发词")
        }
        loraTriggerId = null
    }

    /** 点击顶栏 LoRA 入口（已有文件夹时直接进入；首次引导由界面先拉起系统文件夹选择器） */
    fun openLoraManager() {
        loraQuery = ""
        loraGroup = ""
        loraOpen = true
        refreshLoras()
    }

    fun closeLoraManager() {
        loraTriggerId = null
        loraOpen = false
    }

    /** 重新扫描当前文件夹；保留已有分组 / 封面。失败时保留现有列表 */
    private fun refreshLoras() {
        val tree = loraTreeUri
        if (tree.isEmpty()) return
        scope.launch {
            val scanned = withContext(Dispatchers.IO) { scanLoraSource(app, tree) }
            if (scanned != null && tree == loraTreeUri) {
                loras = mergeLoraItems(scanned, loras)
                val known = loras.map { it.uri }.toSet()
                loraSelected = loraSelected.filter { it in known }
                saveLoras()
                saveLoraSelection()
                pruneLoraCombos()
            }
        }
    }

    /**
     * 首次选择文件夹 / 管理器内重新选择：
     * 扫描成功（即使没有 .safetensors）后写入缓存；openManager=true 时进入 Lora Manager。
     */
    fun importLoraFolder(uri: Uri, openManager: Boolean) {
        takeLoraTreePermission(app, uri)
        scope.launch {
            busy = "正在读取 LoRA…" to ""
            val scanned = withContext(Dispatchers.IO) {
                runCatching { scanLoraTree(app, uri) }
            }
            busy = null
            scanned.fold(
                onSuccess = { list -> applyLoraScan(uri.toString(), list, openManager) },
                onFailure = { e ->
                    toast("无法读取该文件夹：${e.message ?: "请重新选择"}", 2600)
                },
            )
        }
    }

    private fun applyLoraScan(source: String, list: List<LoraItem>, openManager: Boolean) {
        loraTreeUri = source
        store.put("pw_lora_tree", loraTreeUri)
        loras = mergeLoraItems(list, loras)
        val known = loras.map { it.uri }.toSet()
        loraSelected = loraSelected.filter { it in known }
        saveLoras()
        saveLoraSelection()
        pruneLoraCombos()
        if (openManager) {
            loraQuery = ""
            loraGroup = ""
            loraOpen = true
        }
    }

    /** 直接读取固定目录（Nightmare）：成功进入图库，目录不存在或无权限时给出提示 */
    fun importLoraDirectory(path: String, openManager: Boolean = true) {
        scope.launch {
            busy = "正在读取 Nightmare 的 LoRA…" to ""
            val scanned = withContext(Dispatchers.IO) { scanLoraSource(app, path) }
            busy = null
            if (scanned != null) {
                applyLoraScan(path, scanned, openManager)
            } else {
                toast("没有找到 Nightmare 的 LoRA 目录，请检查权限或手动选择文件夹", 2800)
            }
        }
    }

    fun setLoraGroup(id: String, group: String) {
        if (group !in LORA_GROUPS) return
        val item = loras.firstOrNull { it.uri == id } ?: return
        loras = loras.map { if (it.uri == id) it.copy(group = group) else it }
        saveLoras()
        toast("已放入「$group」")
    }

    /** 从系统相册选择封面：复制到私有目录后替换该 LoRA 预览 */
    fun setLoraCoverFromUri(id: String, uri: Uri) {
        val old = loras.firstOrNull { it.uri == id }?.cover.orEmpty()
        scope.launch {
            val path = withContext(Dispatchers.IO) { saveLoraCoverFromUri(app, id, uri) }
            if (path == null) {
                toast("封面读取失败，请换一张图片")
                return@launch
            }
            updateLoraCover(id, path, old)
            toast("已更新预览")
        }
    }

    /** 从 Civitai 结果选择封面：下载图片并保存到私有目录 */
    fun setLoraCoverFromUrl(id: String, url: String) {
        val old = loras.firstOrNull { it.uri == id }?.cover.orEmpty()
        scope.launch {
            toast("正在保存封面…", 1200)
            val bytes = withContext(Dispatchers.IO) { Net.downloadBytes(url, timeoutMs = 20000) }
            val path = withContext(Dispatchers.IO) { saveLoraCoverFromBytes(app, id, bytes) }
            if (path == null) {
                toast("封面下载失败，请检查网络后重试", 2600)
                return@launch
            }
            updateLoraCover(id, path, old)
            toast("已更新预览")
        }
    }

    private fun updateLoraCover(id: String, path: String, old: String) {
        if (loras.none { it.uri == id }) {
            deleteLoraCoverFile(path)
            return
        }
        loras = loras.map { if (it.uri == id) it.copy(cover = path) else it }
        saveLoras()
        if (old.isNotEmpty() && old != path) deleteLoraCoverFile(old)
    }

    /** 删除此 LoRA：连同设备中的 .safetensors 源文件一起删除，成功后从列表移除 */
    fun deleteLora(id: String) {
        val item = loras.firstOrNull { it.uri == id } ?: return
        scope.launch {
            val ok = withContext(Dispatchers.IO) { deleteLoraSourceFile(app, item.uri) }
            if (!ok) {
                toast("删除失败：无法删除源文件，请检查文件夹访问权限", 3000)
                return@launch
            }
            loras = loras.filterNot { it.uri == id }
            loraSelected = loraSelected.filterNot { it == id }
            saveLoras()
            saveLoraSelection()
            pruneLoraCombos()
            if (item.cover.isNotEmpty()) deleteLoraCoverFile(item.cover)
            toast("已删除 ${item.fileName}", 2400)
        }
    }

    suspend fun searchLoraCovers(name: String): Result<List<String>> {
        val override = loraSearchOverride
        if (override != null) return override(name)
        return LoraCivitai.search(name, settings.civitaiKey)
    }

    fun openConfirm(title: String, text: String, onYes: () -> Unit) { sheet = Sheet.Confirm(title, text, onYes) }

    fun clearCrash() { lastCrash = ""; CrashLog.clear(app) }
}
