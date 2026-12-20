package com.pickspark.app

import com.pickspark.app.core.Codec
import com.pickspark.app.core.Settings
import com.pickspark.app.ui.projectFling
import com.pickspark.app.ui.rubberband
import com.pickspark.app.ui.rubberbandClamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassSettingsTest {
    @Test
    fun glassDefaultsOffAndRoundTrips() {
        assertFalse(Settings().glass)
        // 老数据没有 glass 字段：默认关闭
        assertFalse(Codec.settingsFromJson("""{"colorMode":"dark","checkUpdate":true}""").glass)
        val on = Settings(glass = true, colorMode = "dark")
        assertTrue(Codec.settingsFromJson(Codec.settingsToJson(on)).glass)
    }

    @Test
    fun rubberbandResistsOverscroll() {
        assertEquals(0f, rubberband(0f, 100f), 0.0001f)
        val over = rubberband(400f, 100f)
        assertTrue(over > 0f && over < 400f)
        // 越界越多，增量越小
        val over2 = rubberband(800f, 100f)
        assertTrue(over2 - over < over)
        assertEquals(50f, rubberbandClamp(50f, 0f, 100f, 100f), 0.0001f)
        assertTrue(rubberbandClamp(-200f, 0f, 100f, 100f) < 0f)
    }

    @Test
    fun flingProjectionGrowsWithVelocity() {
        val slow = projectFling(1000f)
        val fast = projectFling(4000f)
        assertTrue(slow > 0f && fast > slow * 3f)
        assertEquals(0f, projectFling(0f), 0.0001f)
    }
}
