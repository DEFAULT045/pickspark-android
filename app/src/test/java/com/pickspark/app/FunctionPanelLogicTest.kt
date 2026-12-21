package com.pickspark.app

import com.pickspark.app.ui.shouldOpenFunctionPanel
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FunctionPanelLogicTest {
    private val density = 2f

    @Test
    fun opensByDistanceSlowDrag() {
        // 拖过整屏 30% 即使松手很慢也展开
        assertTrue(shouldOpenFunctionPanel(0.30f, 0f, density))
        assertTrue(shouldOpenFunctionPanel(0.50f, 0f, density))
        assertFalse(shouldOpenFunctionPanel(0.29f, 0f, density))
    }

    @Test
    fun opensByFastFling() {
        // 轻微下拉 + 快速下滑（≥450dp/s，即 900px/s @xhdpi）展开
        assertTrue(shouldOpenFunctionPanel(0.08f, 1000f, density))
        assertFalse(shouldOpenFunctionPanel(0.08f, 800f, density))
        // 几乎没有下拉时的高速抖动不算
        assertFalse(shouldOpenFunctionPanel(0.02f, 5000f, density))
    }
}
