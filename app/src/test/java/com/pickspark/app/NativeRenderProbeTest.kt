package com.pickspark.app

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
class NativeRenderProbeTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun state(): AppState = (rule.activity.application as PickSparkApp).state
    private fun waitText(t: String, ms: Long = 15000, sub: Boolean = false) {
        rule.waitUntil(ms) { rule.onAllNodesWithText(t, substring = sub).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun openSettingsRenders() {
        waitText("词库")
        val st = state()
        rule.runOnUiThread { st.sheet = Sheet.Settings }
        waitText("外观与动效", 8000, sub = true)
        rule.runOnUiThread { st.settingsPage = "appearance" }
        waitText("应用背景", 8000, sub = true)
        rule.waitForIdle()
        rule.runOnUiThread {
            st.updateSettings(st.settings.copy(colorMode = "dark"))
        }
        rule.waitForIdle()
        rule.runOnUiThread { st.sheet = null }
        rule.waitForIdle()
        rule.runOnUiThread { st.openSettings() }
        waitText("外观与动效", 8000, sub = true)
        rule.runOnUiThread { st.settingsPage = "appearance" }
        waitText("应用背景", 8000, sub = true)
        rule.waitForIdle()
        rule.runOnUiThread { st.closeSettingsSurface() }
        rule.waitForIdle()
    }

    @Test
    fun glassEnabledNativeRender() {
        waitText("词库")
        val st = state()
        rule.runOnUiThread {
            st.updateSettings(st.settings.copy(glass = true))
            val e = st.lib.first { it.cat == "服装" && st.colorPromptKind(it).isEmpty() && !it.nsfw }
            st.toggleTag(e.en)
            st.switchTab("selected")
        }
        waitText("生成提示词", sub = true)
        rule.waitForIdle()
        rule.runOnUiThread { st.openSettings() }
        waitText("外观与动效", 8000, sub = true)
        waitText("液态玻璃", 8000, sub = true)
        rule.runOnUiThread { st.settingsPage = "appearance" }
        rule.waitForIdle()
        rule.runOnUiThread {
            st.closeSettingsSurface()
            st.switchTab("library")
            st.updateSettings(st.settings.copy(glass = false))
        }
        waitText("词库")
        rule.waitForIdle()
    }
}
