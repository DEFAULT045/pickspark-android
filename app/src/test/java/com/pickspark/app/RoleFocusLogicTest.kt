package com.pickspark.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import com.pickspark.app.core.Codec
import com.pickspark.app.core.SelTag
import com.pickspark.app.core.Settings

class RoleFocusLogicTest {
    @Test
    fun bootAnimDefaultsOnAndRoundTrips() {
        assertTrue(Settings().bootAnim)
        // 老版本设置里没有 bootAnim 字段：保持开启
        assertTrue(Codec.settingsFromJson("""{"colorMode":"dark","glass":true}""").bootAnim)
        val off = Settings(bootAnim = false, glass = true)
        val back = Codec.settingsFromJson(Codec.settingsToJson(off))
        assertFalse(back.bootAnim)
        assertTrue(back.glass)
        // 开启状态也能正常往返
        assertTrue(Codec.settingsFromJson(Codec.settingsToJson(Settings(bootAnim = true))).bootAnim)
    }

    @Test
    fun roleFrameTagFilterKeepsOrderAndWeights() {
        val tags = listOf(
            SelTag(zh = "蓝发", en = "blue_hair", w = 1.3),
            SelTag(zh = "长发", en = "long_hair", w = 0.8),
            SelTag(zh = "红瞳", en = "red_eyes", w = 1.0),
        )
        val all = tags.map { roleTagKey(it) }.toSet()
        assertEquals(setOf("blue_hair", "long_hair", "red_eyes"), all)

        // 取消中间一条：顺序与权重保持不变
        val kept = filterRoleFrameTags(tags, all - "long_hair")
        assertEquals(listOf("blue_hair", "red_eyes"), kept.map { it.en })
        assertEquals(1.3, kept[0].w, 0.001)

        // 再点回来恢复原顺序
        assertEquals(tags, filterRoleFrameTags(tags, all))
        // 全部取消
        assertTrue(filterRoleFrameTags(tags, emptySet()).isEmpty())
        // 英文为空时用中文兜底
        val zhOnly = SelTag(zh = "仅中文", en = "")
        assertEquals("仅中文", roleTagKey(zhOnly))
    }
}
