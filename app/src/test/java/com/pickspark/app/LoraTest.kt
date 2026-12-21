package com.pickspark.app

import com.pickspark.app.core.LORA_GROUPS
import com.pickspark.app.core.LoraCivitai
import com.pickspark.app.core.LoraCodec
import com.pickspark.app.core.LoraCombo
import com.pickspark.app.core.LoraComboCodec
import com.pickspark.app.core.LoraItem
import com.pickspark.app.core.displayName
import com.pickspark.app.core.buildPositive
import com.pickspark.app.core.filterLoras
import com.pickspark.app.core.generate
import com.pickspark.app.core.GenReq
import com.pickspark.app.core.QUALITY
import com.pickspark.app.core.WeightedTag
import com.pickspark.app.core.normalizeLoraTrigger
import com.pickspark.app.core.prependLoraTriggers
import com.pickspark.app.core.scanLoraDirectory
import com.pickspark.app.core.splitLoraTrigger
import com.pickspark.app.core.formatLoraCardSize
import com.pickspark.app.core.formatLoraTotalSize
import com.pickspark.app.core.isLoraFile
import com.pickspark.app.core.loraGroupCounts
import com.pickspark.app.core.loraNameFromFile
import com.pickspark.app.core.mergeLoraItems
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LoraTest {
    private fun bytesOfMb(mb: Double): Long = (mb * 1024.0 * 1024.0).toLong()

    @Test
    fun safetensorsNameAndExtensionRules() {
        assertTrue(isLoraFile("96yottea画风.safetensors"))
        assertTrue(isLoraFile("STYLE.SAFETENSORS"))
        assertFalse(isLoraFile("model.ckpt"))
        assertFalse(isLoraFile("notes.txt"))

        // 名称取后缀前部分
        assertEquals("96yottea画风", loraNameFromFile("96yottea画风.safetensors"))
        assertEquals("Anime Lineart", loraNameFromFile("Anime Lineart.safetensors"))
        assertEquals("STYLE", loraNameFromFile("STYLE.SAFETENSORS"))
        // 非 LoRA 后缀不意外截断
        assertEquals("model.ckpt", loraNameFromFile("model.ckpt"))
    }

    @Test
    fun sizeFormattingMatchesDesign() {
        assertEquals("72.6 MB", formatLoraCardSize(bytesOfMb(72.6)))
        assertEquals("144 MB", formatLoraCardSize(bytesOfMb(144.0)))
        assertEquals("0 MB", formatLoraCardSize(0))
        assertEquals("18.4 MB", formatLoraCardSize(bytesOfMb(18.4)))

        assertEquals("934 MB", formatLoraTotalSize(bytesOfMb(934.0)))
        assertEquals("1.5 GB", formatLoraTotalSize((1.5 * 1024 * 1024 * 1024).toLong()))
        assertEquals("0 MB", formatLoraTotalSize(0))
    }

    @Test
    fun filterByGroupAndSearchMatchesNameOrFile() {
        val items = listOf(
            LoraItem("content://a", "96yottea画风", "96yottea画风.safetensors", bytesOfMb(72.6), group = "画风"),
            LoraItem("content://b", "Soft Film", "Soft Film.safetensors", bytesOfMb(144.0), group = "光影"),
            LoraItem("content://c", "Neon Tokyo", "neon_tokyo_v2.safetensors", bytesOfMb(221.0), group = "场景"),
        )
        // 全部（未筛选组）
        assertEquals(3, filterLoras(items, "", "").size)
        // 按分组
        assertEquals(listOf("Soft Film"), filterLoras(items, "光影", "").map { it.name })
        // 搜索不区分大小写，名称与文件名均可命中
        assertEquals(listOf("Soft Film"), filterLoras(items, "", "soft").map { it.name })
        assertEquals(listOf("Neon Tokyo"), filterLoras(items, "", "TOKYO_V2").map { it.name })
        // 分组 + 搜索同时生效
        assertTrue(filterLoras(items, "画风", "soft").isEmpty())

        val counts = loraGroupCounts(items)
        assertEquals(LORA_GROUPS, counts.keys.toList())
        assertEquals(1, counts["画风"])
        assertEquals(1, counts["光影"])
        assertEquals(1, counts["场景"])
        assertEquals(0, counts["人物"])
        assertEquals(0, counts["道具"])
        assertEquals(0, counts["其他"])
    }

    @Test
    fun mergePreservesGroupAndCoverAndSortsByName() {
        val existing = listOf(
            LoraItem("content://old-b", "Soft Film", "Soft Film.safetensors", 1, group = "光影", cover = "/tmp/cover_b.jpg"),
            LoraItem("content://a-renamed", "旧名字", "96yottea画风.safetensors", 1, group = "画风", cover = "/tmp/cover_a.jpg"),
        )
        val scanned = listOf(
            LoraItem("content://new-b", "Soft Film", "Soft Film.safetensors", 999, group = "", cover = ""),
            LoraItem("content://a-new", "96yottea画风", "96yottea画风.safetensors", 888, group = "", cover = ""),
        )
        val merged = mergeLoraItems(scanned, existing)
        assertEquals(listOf("96yottea画风", "Soft Film"), merged.map { it.name })
        val a = merged.first()
        assertEquals("画风", a.group)
        assertEquals("/tmp/cover_a.jpg", a.cover)
        assertEquals(888, a.size)
        val b = merged.last()
        assertEquals("光影", b.group)
        assertEquals("/tmp/cover_b.jpg", b.cover)
        assertEquals(999, b.size)
    }

    @Test
    fun codecRoundTripsItemsAndDropsInvalidGroups() {
        val items = listOf(
            LoraItem("content://doc/a", "96yottea画风", "96yottea画风.safetensors", 123456789, group = "画风", cover = "/data/cover.jpg"),
            LoraItem("content://doc/b", "无封面", "无封面.safetensors", 0),
        )
        val back = LoraCodec.itemsFromJson(LoraCodec.itemsToJson(items))
        assertEquals(items, back)

        // 未知分组与损坏数据安全降级
        val bad = LoraCodec.itemsFromJson("""{"items":[{"uri":"content://x","name":"X","fileName":"X.safetensors","size":5,"group":"不存在"}]}""")
        assertEquals(1, bad.size)
        assertEquals("", bad[0].group)
        assertTrue(LoraCodec.itemsFromJson("{broken").isEmpty())
        assertTrue(LoraCodec.itemsFromJson(null).isEmpty())
    }

    @Test
    fun civitaiParsesImageUrlsAndBuildsSearchUrl() {
        val url = LoraCivitai.searchUrl("96yottea画风")
        assertTrue(url.startsWith(LoraCivitai.API_BASE + "?query="))
        assertTrue(url.contains("types=LORA"))
        assertTrue(url.contains("96yottea%E7%94%BB%E9%A3%8E"))

        val sample = Json.parseToJsonElement(
            """
            {
              "items": [
                {
                  "modelVersions": [
                    {
                      "images": [
                        {"type": "image", "url": "https://img.example.com/a.jpg"},
                        {"type": "video", "url": "https://img.example.com/a.mp4"},
                        {"type": "image", "url": "https://img.example.com/b.png"},
                        {"type": "image", "url": "https://img.example.com/a.jpg"},
                        {"type": "image", "url": "https://img.example.com/movie.mp4"}
                      ]
                    },
                    {
                      "images": [
                        {"type": "image", "url": "https://img.example.com/other-version.jpg"}
                      ]
                    }
                  ]
                },
                {
                  "modelVersions": [
                    {
                      "images": [
                        {"url": "http://img.example.com/c.jpg"},
                        {"url": "not-a-url"}
                      ]
                    }
                  ]
                }
              ]
            }
            """.trimIndent()
        )
        assertEquals(
            listOf(
                "https://img.example.com/a.jpg",
                "https://img.example.com/b.png",
                "http://img.example.com/c.jpg",
            ),
            LoraCivitai.parseImageUrls(sample),
        )
        assertTrue(LoraCivitai.parseImageUrls(null).isEmpty())
        assertTrue(LoraCivitai.parseImageUrls(Json.parseToJsonElement("{}")).isEmpty())
    }
    @Test
    fun triggerNormalizationAndCodecRoundTrip() {
        assertEquals("alpha, beta", normalizeLoraTrigger("  alpha ， beta, , "))
        assertEquals(listOf("alpha", "beta"), splitLoraTrigger("alpha，beta"))
        assertEquals("alpha, beta, masterpiece", prependLoraTriggers(listOf("alpha", " beta"), "masterpiece"))
        assertEquals("masterpiece", prependLoraTriggers(emptyList(), "masterpiece"))
        val item = LoraItem("content://doc/a", "A", "A.safetensors", 1, trigger = "alpha, beta")
        assertEquals(listOf(item), LoraCodec.itemsFromJson(LoraCodec.itemsToJson(listOf(item))))
        val merged = mergeLoraItems(listOf(LoraItem("content://new", "A", "A.safetensors", 2)), listOf(item))
        assertEquals("alpha, beta", merged.first().trigger)
    }

    @Test
    fun directoryScanFindsSafetensorsRecursively() {
        val dir = File.createTempFile("lora_scan", "").also { it.delete(); it.mkdirs() }
        try {
            File(dir, "A.safetensors").writeText("x")
            File(dir, "readme.txt").writeText("x")
            val nested = File(dir, "nested").apply { mkdirs() }
            File(nested, "B.SAFETENSORS").writeText("xx")
            val list = scanLoraDirectory(dir.absolutePath)!!
            assertEquals(listOf("A", "B"), list.map { it.name }.sorted())
            assertTrue(list.all { it.uri.startsWith("file:") })
            assertEquals(1L, list.first { it.name == "A" }.size)
            assertNull(scanLoraDirectory(File(dir, "missing").absolutePath))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun aliasRenamesOnlyDisplayAndRoundTrips() {
        val item = LoraItem("content://doc/a", "Orig", "Orig.safetensors", 12, group = "画风", alias = "我的画风")
        assertEquals("我的画风", item.displayName)
        assertEquals("Orig", LoraItem(uri = "content://x", name = "Orig").displayName)

        // 搜索可按应用内显示名匹配，也可按原名匹配
        val items = listOf(item, LoraItem("content://doc/b", "Other", "Other.safetensors"))
        assertEquals(listOf("content://doc/a"), filterLoras(items, "", "我的").map { it.uri })
        assertEquals(listOf("content://doc/a"), filterLoras(items, "", "orig").map { it.uri })

        // 编解码保留 alias
        val back = LoraCodec.itemsFromJson(LoraCodec.itemsToJson(listOf(item)))
        assertEquals("我的画风", back[0].alias)
        assertEquals(item, back[0])

        // 重新扫描保留 alias，源文件名称不变
        val scanned = listOf(LoraItem("content://doc/a", "Orig", "Orig.safetensors", 12))
        val merged = mergeLoraItems(scanned, listOf(item)).single()
        assertEquals("我的画风", merged.alias)
        assertEquals("Orig", merged.name)
        assertEquals("Orig.safetensors", merged.fileName)
    }

    @Test
    fun comboCodecRoundTripsAndRejectsInvalid() {
        val combos = listOf(
            LoraCombo("combo_1", "三件套", listOf("content://a", "content://b", "content://c")),
            LoraCombo("combo_2", "自定义图", listOf("content://a"), cover = "/data/c.jpg"),
        )
        val back = LoraComboCodec.listFromJson(LoraComboCodec.listToJson(combos))
        assertEquals(combos, back)
        // 去重成员、丢弃缺关键字段的项
        val parsed = LoraComboCodec.listFromJson(
            """{"items":[{"id":"i","name":"N","members":["u1","u1","u2"]},{"id":"x","name":"","members":["u1"]},{"name":"noId","members":["u1"]},{"id":"y","name":"Y","members":[]}]}"""
        )
        assertEquals(1, parsed.size)
        assertEquals(listOf("u1", "u2"), parsed[0].members)
        assertTrue(LoraComboCodec.listFromJson("{bad").isEmpty())
        assertTrue(LoraComboCodec.listFromJson(null).isEmpty())
    }

    @Test
    fun triggersArePrependedToPositivePromptsOnly() {
        val tags = mutableListOf(WeightedTag("1girl", 1.0))
        val basic = buildPositive(emptyList(), tags, QUALITY, "", "normal", listOf("trigA", "trigB"))
        assertTrue(basic.startsWith("trigA, trigB, $QUALITY, 1girl"))

        val res = generate(
            GenReq(
                tags = tags,
                loraTriggers = listOf("trigA, trigB"),
                neg = "off",
            )
        )
        assertTrue(res.wai.startsWith("trigA, trigB, $QUALITY"))
        assertTrue(res.pony.startsWith("trigA, trigB, "))
        assertTrue(res.anima.startsWith("trigA, trigB, "))
        assertTrue(res.moss.startsWith("trigA, trigB, "))
        assertTrue(res.krea.startsWith("trigA, trigB, "))
        assertFalse(res.neg.startsWith("trigA"))
        assertFalse(res.neg_pony.startsWith("trigA"))

        val plain = generate(GenReq(tags = mutableListOf(WeightedTag("1girl", 1.0)), neg = "off"))
        assertTrue(plain.wai.startsWith(QUALITY))
    }
}
