package com.pickspark.app

import com.pickspark.app.core.MyTag
import com.pickspark.app.core.MyTagCodec
import com.pickspark.app.core.parseMyTagPrompt
import com.pickspark.app.ui.loraTriggerMaskAlpha
import com.pickspark.app.ui.loraTriggerUiAlpha
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MyTagTest {
    @Test
    fun parsesSingleAndMultipleWeightedPrompts() {
        assertEquals(listOf("beige tights"), parseMyTagPrompt("beige tights"))
        assertEquals(
            listOf("flesh-colored pantyhose", "beige tights", "sheer matte fabric texture"),
            parseMyTagPrompt("(flesh-colored pantyhose:1.4), (beige tights:1.5), (sheer matte fabric texture:1.2)"),
        )
    }

    @Test
    fun dedupesIgnoringCaseAndSupportsChineseCommaNewlineAndPlainWeight() {
        assertEquals(
            listOf("Beige Tights", "white dress", "red ribbon"),
            parseMyTagPrompt("Beige Tights:1.2，beige tights, (white dress:1.1)\nred ribbon"),
        )
    }

    @Test
    fun keepsInnerCommasAndStripsNestedWrappers() {
        assertEquals(listOf("long hair, ahoge"), parseMyTagPrompt("((long hair, ahoge):1.2)"))
        assertEquals(listOf("tag_a", "tag_b"), parseMyTagPrompt(" (tag_a:1.3) , tag_b ") )
        assertTrue(parseMyTagPrompt("   ").isEmpty())
        assertTrue(parseMyTagPrompt(":1.5, , ").isEmpty())
    }

    @Test
    fun codecRoundTripsAndSkipsBrokenItems() {
        val src = listOf(
            MyTag("mt_1", "服装", "肤色丝袜", "(flesh-colored pantyhose:1.4), (beige tights:1.5)", listOf("flesh-colored pantyhose", "beige tights"), 1700000000000L),
            MyTag("mt_2", "全部", "空权重", "beige tights", listOf("beige tights")),
        )
        val json = MyTagCodec.listToJson(src)
        assertEquals(src, MyTagCodec.listFromJson(json))
        assertTrue(MyTagCodec.listFromJson("").isEmpty())
        assertTrue(MyTagCodec.listFromJson("not json").isEmpty())
        assertTrue(MyTagCodec.listFromJson("""[{"id":"","name":"x","tags":["a"]},{"id":"a","name":"x","tags":[]}]""").isEmpty())
    }

    @Test
    fun loraTriggerMaskDarkensWhileZoomingThenLightensForFluid() {
        // 放大阶段：黑色遮罩随放大进度从透明到全黑
        assertEquals(0f, loraTriggerMaskAlpha(0f, 0f), 0.0001f)
        assertEquals(0.5f, loraTriggerMaskAlpha(0.5f, 0f), 0.0001f)
        assertEquals(1f, loraTriggerMaskAlpha(1f, 0f), 0.0001f)
        // 放大完成后：黑色从 1 逐步变浅到 0.22
        assertEquals(1f, loraTriggerMaskAlpha(1f, 0f), 0.0001f)
        assertEquals(0.61f, loraTriggerMaskAlpha(1f, 0.5f), 0.0001f)
        assertEquals(0.22f, loraTriggerMaskAlpha(1f, 1f), 0.0001f)
        // UI 在流光阶段才淡入
        assertEquals(0f, loraTriggerUiAlpha(0f), 0.0001f)
        assertEquals(0f, loraTriggerUiAlpha(0.35f), 0.0001f)
        assertEquals(1f, loraTriggerUiAlpha(1f), 0.0001f)
    }
}
