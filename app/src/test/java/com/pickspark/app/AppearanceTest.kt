package com.pickspark.app

import com.pickspark.app.core.Appearance
import com.pickspark.app.core.AppearanceCodec
import org.junit.Assert.assertEquals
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
}
