package com.pickspark.app

import com.pickspark.app.core.Appearance
import com.pickspark.app.core.AppearanceCodec
import com.pickspark.app.core.BgToneAnalyzer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppearanceTest {
    @Test
    fun codecRoundTripAndClamp() {
        val a = Appearance(bg = "/data/x.jpg", scale = 1.35f, x = 20, y = 80, blur = 12, dim = 30)
        assertEquals(a, AppearanceCodec.fromJson(AppearanceCodec.toJson(a)))
        val d = AppearanceCodec.fromJson(null)
        assertEquals(Appearance(), d)
        val c = AppearanceCodec.fromJson("""{"bg":"p","scale":9.0,"x":999,"y":-5,"blur":90,"dim":200}""")
        assertEquals(2.6f, c.scale)
        assertEquals(100, c.x)
        assertEquals(0, c.y)
        assertEquals(30, c.blur)
        assertEquals(85, c.dim)
        // 损坏数据回退默认值
        assertEquals(Appearance(), AppearanceCodec.fromJson("not json{"))
    }

    @Test
    fun autoToneDefaultsOnAndRoundTrips() {
        // 旧数据没有 autoTone 字段：默认开启自动配色
        val old = AppearanceCodec.fromJson("""{"bg":"p","dim":30}""")
        assertEquals(true, old.autoTone)
        val off = Appearance(bg = "p", autoTone = false)
        assertEquals(off, AppearanceCodec.fromJson(AppearanceCodec.toJson(off)))
    }

    @Test
    fun bgToneChoosesThemeAndScrim() {
        // 纯白：浅色界面，不需要雾化
        val white = BgToneAnalyzer.fromLuma(1f)
        assertEquals(false, white.dark)
        assertEquals(0f, white.scrim, 0.001f)
        // 亮图：浅色界面 + 纸色雾化，有效亮度接近目标
        val bright = BgToneAnalyzer.fromLuma(0.62f)
        assertEquals(false, bright.dark)
        assertTrue(bright.scrim > 0.4f && bright.scrim <= BgToneAnalyzer.MAX_SCRIM)
        // 暗图：深色界面 + 黑雾压暗，有效亮度落到安全区
        val dark = BgToneAnalyzer.fromLuma(0.35f)
        assertEquals(true, dark.dark)
        val eff = 0.35f * (1f - dark.scrim)
        assertTrue(eff <= 0.23f && eff >= 0.15f)
        // 中等偏暗临界：一定是深色界面并带遮罩
        val mid = BgToneAnalyzer.fromLuma(0.51f)
        assertEquals(true, mid.dark)
        assertTrue(mid.scrim > 0.5f)
        // 像素统计：纯蓝偏暗、纯黄偏亮
        val blue = BgToneAnalyzer.fromPixels(IntArray(100) { 0xFF0000FF.toInt() })
        assertTrue(blue.dark)
        val yellow = BgToneAnalyzer.fromPixels(IntArray(100) { 0xFFFFFF00.toInt() })
        assertTrue(yellow.light)
    }
}
