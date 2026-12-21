package com.pickspark.app.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/** 一个本地 LoRA 模型（SAF 文档 URI + 展示信息 + 用户设置的分组 / 封面） */
data class LoraItem(
    val uri: String = "",
    val name: String = "",
    val fileName: String = "",
    val size: Long = 0,
    val group: String = "",
    val cover: String = "",
    /** 用户为该 LoRA 设置的触发词（生成提示词时放到最前面） */
    val trigger: String = "",
    /** 应用内重命名（只改变显示，不改变 name / fileName 与源文件） */
    val alias: String = "",
)

/** 应用内显示名称：有重命名用重命名，否则用原名称 */
val LoraItem.displayName: String get() = alias.ifBlank { name }

/** 用户创建的 Lora 组合：多个 LoRA 作为一个整体选中；cover 为空时用成员封面从左到右均分拼接 */
data class LoraCombo(
    val id: String = "",
    val name: String = "",
    /** 成员 LoRA 的 URI（按组合顺序） */
    val members: List<String> = emptyList(),
    /** 自定义组合图片（系统相册选择后复制到私有目录）；空 = 成员封面拼接 */
    val cover: String = "",
)

/** 长按判定：按住这么久才识别为长按（此前抬起算单击） */
const val LORA_PRESS_DELAY_MS = 300L
/** 识别为长按后，蓝色填充从下往上的时长（由慢到快） */
const val LORA_FILL_MS = 500L
/** 从按下到长按完成（触发管理菜单）的总时长 */
const val LORA_HOLD_MS = LORA_PRESS_DELAY_MS + LORA_FILL_MS

/** Nightmare 软件存放 LoRA 的固定目录 */
const val NIGHTMARE_LORA_DIR = "/storage/emulated/0/Download/Nightmare/models/_loras"

/** 可分配的分组（「全部」只作为筛选入口，不能作为分组） */
val LORA_GROUPS = listOf("画风", "人物", "场景", "道具", "光影", "其他")

private const val LORA_SUFFIX = ".safetensors"

fun isLoraFile(fileName: String): Boolean = fileName.endsWith(LORA_SUFFIX, ignoreCase = true)

/** 去掉 .safetensors 后缀作为 LoRA 名称：96yottea画风.safetensors → 96yottea画风 */
fun loraNameFromFile(fileName: String): String =
    if (isLoraFile(fileName)) fileName.dropLast(LORA_SUFFIX.length).trim() else fileName.trim()

private fun trimDecimals(v: Double, digits: Int): String {
    val s = String.format(Locale.US, "%.${digits}f", v)
    return if (s.contains('.')) s.trimEnd('0').trimEnd('.') else s
}

/** 卡片右下角大小：≥100MB 取整，其余保留 1 位小数并去掉多余的 .0 */
fun formatLoraCardSize(bytes: Long): String {
    val mb = bytes.coerceAtLeast(0L) / (1024.0 * 1024.0)
    return if (mb >= 100.0) "${(mb + 0.5).toLong()} MB" else "${trimDecimals(mb, 1)} MB"
}

/** 顶部合计大小：≥1024MB 转 GB（最多 2 位小数） */
fun formatLoraTotalSize(bytes: Long): String {
    val mb = bytes.coerceAtLeast(0L) / (1024.0 * 1024.0)
    return if (mb >= 1024.0) "${trimDecimals(mb / 1024.0, 2)} GB" else "${mb.roundToLong()} MB"
}

/** 搜索 + 分组筛选：都按不区分大小写匹配显示名称 / 原名称 / 文件名 */
fun filterLoras(items: List<LoraItem>, group: String, query: String): List<LoraItem> {
    val q = query.trim().lowercase(Locale.ROOT)
    return items.filter { item ->
        if (group.isNotEmpty() && item.group != group) return@filter false
        if (q.isEmpty()) return@filter true
        item.displayName.lowercase(Locale.ROOT).contains(q) ||
            item.name.lowercase(Locale.ROOT).contains(q) ||
            item.fileName.lowercase(Locale.ROOT).contains(q)
    }
}

fun loraGroupCounts(items: List<LoraItem>): Map<String, Int> =
    LORA_GROUPS.associateWith { g -> items.count { it.group == g } }

/** 重新扫描同一文件夹时保留已有分组 / 封面（优先按 URI，其次按文件名） */
fun mergeLoraItems(scanned: List<LoraItem>, existing: List<LoraItem>): List<LoraItem> {
    val byUri = existing.associateBy { it.uri }
    val byName = existing.associateBy { it.fileName }
    return scanned.map { n ->
        val old = byUri[n.uri] ?: byName[n.fileName]
        if (old != null) n.copy(
            group = old.group.takeIf { it in LORA_GROUPS } ?: "",
            cover = old.cover,
            trigger = old.trigger,
            alias = old.alias,
        ) else n
    }.sortedWith(compareBy({ it.name.lowercase(Locale.ROOT) }, { it.fileName.lowercase(Locale.ROOT) }))
}

/** 触发词规整：去掉首尾空白与多余逗号 */
fun normalizeLoraTrigger(text: String): String =
    splitLoraTrigger(text).joinToString(", ")

/** 把一个 LoRA 的触发词拆成独立标签（支持英文 / 中文逗号） */
fun splitLoraTrigger(text: String): List<String> =
    text.replace("\n", ",").split(",", "，").map { it.trim() }.filter { it.isNotEmpty() }

/**
 * 把已选 LoRA 的触发词按选择顺序放到正向提示词最前面：
 * 每个触发词是独立标签，用英文逗号与其他提示词分隔；空列表原样返回。
 */
fun prependLoraTriggers(triggers: List<String>, prompt: String): String {
    val seen = HashSet<String>()
    val tags = mutableListOf<String>()
    for (t in triggers) {
        for (tag in splitLoraTrigger(t)) {
            if (seen.add(tag.lowercase(Locale.ROOT))) tags.add(tag)
        }
    }
    if (tags.isEmpty()) return prompt
    val head = tags.joinToString(", ")
    val body = prompt.trim().trimStart(',', '，').trim()
    return if (body.isEmpty()) head else "$head, $body"
}

object LoraCodec {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private fun itemJson(i: LoraItem): JsonObject = buildJsonObject {
        put("uri", kotlinx.serialization.json.JsonPrimitive(i.uri))
        put("name", kotlinx.serialization.json.JsonPrimitive(i.name))
        put("fileName", kotlinx.serialization.json.JsonPrimitive(i.fileName))
        put("size", kotlinx.serialization.json.JsonPrimitive(i.size))
        if (i.group.isNotEmpty()) put("group", kotlinx.serialization.json.JsonPrimitive(i.group))
        if (i.cover.isNotEmpty()) put("cover", kotlinx.serialization.json.JsonPrimitive(i.cover))
        if (i.trigger.isNotEmpty()) put("trigger", kotlinx.serialization.json.JsonPrimitive(i.trigger))
        if (i.alias.isNotEmpty()) put("alias", kotlinx.serialization.json.JsonPrimitive(i.alias))
    }

    private fun itemFrom(o: JsonObject): LoraItem = LoraItem(
        uri = Codec.jstr(o["uri"]),
        name = Codec.jstr(o["name"]),
        fileName = Codec.jstr(o["fileName"]),
        size = Codec.jlong(o["size"]),
        group = Codec.jstr(o["group"]).takeIf { it in LORA_GROUPS } ?: "",
        cover = Codec.jstr(o["cover"]),
        trigger = normalizeLoraTrigger(Codec.jstr(o["trigger"])),
        alias = Codec.jstr(o["alias"]).trim(),
    )

    fun itemsToJson(items: List<LoraItem>): String = buildJsonObject {
        put("items", buildJsonArray { items.forEach { add(itemJson(it)) } })
    }.toString()

    fun itemsFromJson(text: String?): List<LoraItem> {
        if (text.isNullOrEmpty()) return emptyList()
        return try {
            val o = json.parseToJsonElement(text).jsonObject
            val arr = o["items"] as? JsonArray ?: JsonArray(emptyList())
            arr.mapNotNull { (it as? JsonObject)?.let(::itemFrom) }.filter { it.uri.isNotEmpty() || it.name.isNotEmpty() }
        } catch (e: Exception) {
            emptyList()
        }
    }
}

object LoraComboCodec {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private fun comboJson(c: LoraCombo): JsonObject = buildJsonObject {
        put("id", kotlinx.serialization.json.JsonPrimitive(c.id))
        put("name", kotlinx.serialization.json.JsonPrimitive(c.name))
        put("members", buildJsonArray { c.members.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) } })
        if (c.cover.isNotEmpty()) put("cover", kotlinx.serialization.json.JsonPrimitive(c.cover))
    }

    private fun comboFrom(o: JsonObject): LoraCombo = LoraCombo(
        id = Codec.jstr(o["id"]),
        name = Codec.jstr(o["name"]).trim(),
        members = runCatching {
            (o["members"] as? JsonArray)?.mapNotNull { el -> Codec.jstr(el).trim().ifEmpty { null } } ?: emptyList()
        }.getOrDefault(emptyList()).distinct(),
        cover = Codec.jstr(o["cover"]),
    )

    fun listToJson(items: List<LoraCombo>): String = buildJsonObject {
        put("items", buildJsonArray { items.forEach { add(comboJson(it)) } })
    }.toString()

    fun listFromJson(text: String?): List<LoraCombo> {
        if (text.isNullOrEmpty()) return emptyList()
        return try {
            val o = json.parseToJsonElement(text).jsonObject
            val arr = o["items"] as? JsonArray ?: JsonArray(emptyList())
            arr.mapNotNull { (it as? JsonObject)?.let(::comboFrom) }
                .filter { it.id.isNotEmpty() && it.name.isNotEmpty() && it.members.isNotEmpty() }
        } catch (e: Exception) {
            emptyList()
        }
    }
}

/* ==================== 系统文件夹（SAF）读取 / 删除 ==================== */

/** 申请并持久化文件夹读写权限；部分提供方不支持持久化时忽略 */
fun takeLoraTreePermission(context: Context, treeUri: Uri) {
    runCatching {
        context.contentResolver.takePersistableUriPermission(
            treeUri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
        )
    }
}

private data class SafChild(val docId: String, val name: String, val size: Long, val isDir: Boolean)

/** 递归扫描 SAF 文件夹，只识别 .safetensors，返回按名称排序的 LoRA 列表 */
fun scanLoraTree(context: Context, treeUri: Uri): List<LoraItem> {
    val cr = context.contentResolver
    val rootId = DocumentsContract.getTreeDocumentId(treeUri)
    val out = mutableListOf<LoraItem>()
    val seenDirs = HashSet<String>()
    val maxDepth = 5
    val maxFiles = 3000

    fun childrenOf(docId: String): List<SafChild> {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
        val proj = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
        )
        val list = mutableListOf<SafChild>()
        cr.query(childrenUri, proj, null, null, null)?.use { c ->
            val idIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
            val sizeIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
            while (c.moveToNext()) {
                val id = if (idIdx >= 0) c.getString(idIdx) else null ?: continue
                val name = if (nameIdx >= 0) c.getString(nameIdx) else null ?: continue
                val mime = if (mimeIdx >= 0) c.getString(mimeIdx) else ""
                val size = if (sizeIdx >= 0 && !c.isNull(sizeIdx)) c.getLong(sizeIdx) else 0L
                list.add(SafChild(id, name, size, mime == DocumentsContract.Document.MIME_TYPE_DIR))
            }
        }
        return list
    }

    fun walk(docId: String, depth: Int) {
        if (depth > maxDepth || out.size >= maxFiles || !seenDirs.add(docId)) return
        val kids = runCatching { childrenOf(docId) }.getOrDefault(emptyList())
        for (k in kids) {
            if (out.size >= maxFiles) return
            if (k.isDir) {
                if (!k.name.startsWith(".")) walk(k.docId, depth + 1)
            } else if (isLoraFile(k.name)) {
                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, k.docId)
                val display = loraNameFromFile(k.name).ifEmpty { k.name }
                out.add(
                    LoraItem(
                        uri = docUri.toString(),
                        name = display,
                        fileName = k.name,
                        size = k.size.coerceAtLeast(0L),
                    )
                )
            }
        }
    }

    walk(rootId, 0)
    return out.sortedWith(compareBy({ it.name.lowercase(Locale.ROOT) }, { it.fileName.lowercase(Locale.ROOT) }))
}

/** 直接扫描设备目录（Nightmare 目录），只识别 .safetensors；目录不存在或不可读返回 null */
fun scanLoraDirectory(path: String): List<LoraItem>? {
    val root = File(path)
    if (!root.exists() || !root.isDirectory || !root.canRead()) return null
    val out = mutableListOf<LoraItem>()
    val maxDepth = 5
    val maxFiles = 3000

    fun walk(dir: File, depth: Int) {
        if (depth > maxDepth || out.size >= maxFiles) return
        val kids = runCatching { dir.listFiles() }.getOrNull() ?: return
        for (f in kids) {
            if (out.size >= maxFiles) return
            if (f.isDirectory) {
                if (!f.name.startsWith(".")) walk(f, depth + 1)
            } else if (isLoraFile(f.name)) {
                out.add(
                    LoraItem(
                        uri = f.toURI().toString(),
                        name = loraNameFromFile(f.name).ifEmpty { f.name },
                        fileName = f.name,
                        size = f.length().coerceAtLeast(0L),
                    )
                )
            }
        }
    }

    walk(root, 0)
    return out.sortedWith(compareBy({ it.name.lowercase(Locale.ROOT) }, { it.fileName.lowercase(Locale.ROOT) }))
}

/** 按来源类型扫描：content:// 走 SAF，其余按本机目录处理；失败返回 null */
fun scanLoraSource(context: Context, source: String): List<LoraItem>? {
    if (source.isEmpty()) return null
    return if (source.startsWith("content://")) {
        runCatching { scanLoraTree(context, Uri.parse(source)) }.getOrNull()
    } else {
        scanLoraDirectory(if (source.startsWith("file://")) Uri.parse(source).path ?: return null else source)
    }
}

/** 删除源文件：删除成功或文件已不存在返回 true；权限不足 / 删除失败返回 false */
fun deleteLoraSourceFile(context: Context, uriString: String): Boolean {
    val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return false
    // 本机目录（Nightmare）直接按文件删除
    if (uri.scheme == "file" || uri.scheme.isNullOrEmpty()) {
        val path = uri.path ?: uriString
        val f = File(path)
        return try {
            if (!f.exists()) true else f.delete() || !f.exists()
        } catch (e: Exception) {
            !f.exists()
        }
    }
    val cr = context.contentResolver
    val isDoc = runCatching { DocumentsContract.isDocumentUri(context, uri) }.getOrDefault(false)
    if (isDoc) {
        val ok = runCatching { DocumentsContract.deleteDocument(cr, uri) }.getOrDefault(false)
        if (ok) return true
    } else {
        val ok = runCatching { cr.delete(uri, null, null) > 0 }.getOrDefault(false)
        if (ok) return true
    }
    // 删除失败后确认文件是否仍存在：已被外部移除时按已删除处理
    val exists = runCatching {
        cr.query(uri, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID), null, null, null)?.use { it.moveToFirst() } ?: false
    }.getOrDefault(false)
    return !exists
}

/* ==================== 封面文件 ==================== */

private fun coverDir(context: Context): File = File(context.filesDir, "lora_covers").apply { mkdirs() }

private fun coverFile(context: Context, id: String): File =
    File(coverDir(context), "cover_${abs(id.hashCode())}_${System.currentTimeMillis()}.jpg")

/** 把系统相册选中的图片复制到应用私有目录，返回本地路径；失败返回 null */
fun saveLoraCoverFromUri(context: Context, id: String, uri: Uri): String? {
    val out = coverFile(context, id)
    return try {
        val input = context.contentResolver.openInputStream(uri) ?: return null
        var total = 0L
        val limit = 32L * 1024 * 1024
        input.use { ins ->
            out.outputStream().use { os ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = ins.read(buf)
                    if (n < 0) break
                    total += n
                    if (total > limit) throw IllegalStateException("图片过大")
                    os.write(buf, 0, n)
                }
            }
        }
        if (out.length() <= 0L) { out.delete(); null } else out.absolutePath
    } catch (e: Exception) {
        runCatching { out.delete() }
        null
    }
}

/** 把下载到的 Civitai 图片写入应用私有目录，返回本地路径；失败返回 null */
fun saveLoraCoverFromBytes(context: Context, id: String, bytes: ByteArray?): String? {
    if (bytes == null || bytes.isEmpty()) return null
    return try {
        val out = coverFile(context, id)
        out.writeBytes(bytes)
        if (out.length() <= 0L) { out.delete(); null } else out.absolutePath
    } catch (e: Exception) {
        null
    }
}

/** 只清理应用自己的封面缓存，绝不动用户目录里的文件 */
fun deleteLoraCoverFile(path: String) {
    if (path.isEmpty()) return
    runCatching {
        val f = File(path)
        if (f.parentFile?.name == "lora_covers") f.delete()
    }
}

/* ==================== Civitai 搜索 ==================== */

object LoraCivitai {
    const val API_BASE = "https://civitai.com/api/v1/models"

    fun searchUrl(name: String): String {
        val q = URLEncoder.encode(name.trim(), "UTF-8")
        return "$API_BASE?query=$q&types=LORA&limit=8"
    }

    /** 从 Civitai models 响应里提取可用的图片地址（去重，优先图片类型） */
    fun parseImageUrls(root: JsonElement?): List<String> {
        val obj = root as? JsonObject ?: return emptyList()
        val items = obj["items"] as? JsonArray ?: return emptyList()
        val out = LinkedHashSet<String>()
        for (itemEl in items) {
            val item = itemEl as? JsonObject ?: continue
            val versions = item["modelVersions"] as? JsonArray ?: continue
            for (vEl in versions) {
                val v = vEl as? JsonObject ?: continue
                val images = v["images"] as? JsonArray ?: continue
                for (imgEl in images) {
                    val img = imgEl as? JsonObject ?: continue
                    val type = Codec.jstr(img["type"])
                    if (type.isNotEmpty() && type != "image") continue
                    val url = Codec.jstr(img["url"]).trim()
                    if (url.isEmpty()) continue
                    val low = url.lowercase(Locale.ROOT)
                    if (!low.startsWith("http://") && !low.startsWith("https://")) continue
                    if (low.endsWith(".mp4") || low.endsWith(".webm") || low.contains(".mp4?")) continue
                    out.add(url)
                    if (out.size >= 30) return out.toList()
                }
                // 同一模型只取第一个版本的图，避免结果被一个模型刷屏
                if (versions.size > 0) break
            }
            if (out.size >= 24) break
        }
        return out.toList()
    }

    suspend fun search(name: String, apiKey: String = ""): Result<List<String>> = withContext(Dispatchers.IO) {
        try {
            val headers = if (apiKey.isNotBlank()) mapOf("Authorization" to "Bearer $apiKey") else emptyMap()
            val json = Net.getJson(searchUrl(name), headers, timeoutMs = 12000)
                ?: throw IllegalStateException("无法连接 Civitai")
            val urls = parseImageUrls(json)
            Result.success(urls)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
