package com.pickspark.app

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
class UiSurfacesTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun state(): AppState = (rule.activity.application as PickSparkApp).state

    private fun waitText(text: String, ms: Long = 15000, substring: Boolean = false) {
        rule.waitUntil(ms) { rule.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun darkThemeRendersAllSurfaces() {
        waitText("词库")
        val st = state()
        rule.runOnUiThread {
            st.updateSettings(st.settings.copy(colorMode = "dark"))
            val e = st.lib.first { it.cat == "服装" && st.colorPromptKind(it).isEmpty() && !it.nsfw }
            st.toggleTag(e.en)
            st.switchTab("selected")
        }
        // 已选页 + 生成 Dock（液态玻璃 chips）
        waitText("生成提示词", substring = true)
        rule.waitForIdle()
        // 弹层（液态玻璃面板）
        listOf(
            Sheet.Settings to "外观与动效",
            Sheet.StyleLib to "画风库",
            Sheet.GenOptions to "负向档位",
            Sheet.About to "应用仓库",
        ).forEach { (s, marker) ->
            rule.runOnUiThread { st.sheet = s }
            waitText(marker, 8000, substring = true)
            rule.waitForIdle()
            rule.runOnUiThread { st.sheet = null }
            rule.waitForIdle()
        }
        // 其他页签
        rule.runOnUiThread { st.switchTab("results") }
        rule.waitForIdle()
        rule.runOnUiThread { st.switchTab("draft") }
        waitText("草稿与扩写", substring = true)
        rule.runOnUiThread { st.switchTab("daily") }
        rule.waitForIdle()
        rule.runOnUiThread { st.switchTab("library") }
        waitText("词库")
        // 恢复
        rule.runOnUiThread { st.updateSettings(st.settings.copy(colorMode = "light")) }
        rule.waitForIdle()
    }

    @Test
    fun glassEnabledRendersMainSurfaces() {
        waitText("词库")
        val st = state()
        rule.runOnUiThread {
            st.updateSettings(st.settings.copy(glass = true))
            val e = st.lib.first { it.cat == "服装" && st.colorPromptKind(it).isEmpty() && !it.nsfw }
            st.toggleTag(e.en)
            st.switchTab("selected")
        }
        // 液态玻璃底栏 + 生成 Dock chips
        waitText("生成提示词", substring = true)
        rule.waitForIdle()
        // 设置 → 外观与动效 里的液态玻璃开关行
        rule.runOnUiThread { st.sheet = Sheet.Settings }
        waitText("外观与动效", 8000, substring = true)
        rule.onNodeWithText("外观与动效").performClick()
        waitText("液态玻璃", 8000, substring = true)
        rule.waitForIdle()
        rule.runOnUiThread { st.sheet = null }
        rule.waitForIdle()
        // 各页签切换
        rule.runOnUiThread { st.switchTab("results") }
        rule.waitForIdle()
        rule.runOnUiThread { st.switchTab("draft") }
        waitText("草稿与扩写", substring = true)
        rule.runOnUiThread { st.switchTab("library") }
        waitText("词库")
        rule.runOnUiThread { st.updateSettings(st.settings.copy(glass = false)) }
        rule.waitForIdle()
    }

    @Test
    fun backgroundImageSettingRendersAndClears() {
        waitText("词库")
        val st = state()
        val ctx = rule.activity.application
        val f = java.io.File(ctx.filesDir, "test_bg.png")
        // 8x8 纯蓝 PNG（避免依赖 AWT）
        val png = java.util.Base64.getDecoder().decode("iVBORw0KGgoAAAANSUhEUgAAAAgAAAAICAYAAADED76LAAAAD0lEQVR42mNk+M9QzwAEAAgKAQG8gPdlAAAAAElFTkSuQmCC")
        f.writeBytes(png)
        rule.runOnUiThread {
            st.updateSettings(st.settings.copy(colorMode = "dark"))
            st.updateAppearance(st.appearance.copy(bg = f.absolutePath, scale = 1.2f, x = 30, y = 60, blur = 8, dim = 40))
        }
        waitText("词库")
        rule.waitForIdle()
        rule.runOnUiThread { st.sheet = Sheet.Settings }
        waitText("外观与动效", 8000, substring = true)
        rule.onNodeWithText("外观与动效").performClick()
        waitText("应用背景", 8000, substring = true)
        rule.waitForIdle()
        rule.runOnUiThread { st.sheet = null }
        rule.waitForIdle()
        rule.runOnUiThread {
            st.clearBg()
            st.updateSettings(st.settings.copy(colorMode = "light"))
        }
        rule.waitForIdle()
        rule.onNodeWithText("词库").assertExists()
    }
}
