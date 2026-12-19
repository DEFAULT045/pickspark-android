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
        waitText("应用背景", 8000, sub = true)
        rule.waitForIdle()
        rule.runOnUiThread {
            st.updateSettings(st.settings.copy(colorMode = "dark"))
        }
        rule.waitForIdle()
        rule.runOnUiThread { st.sheet = null }
        rule.waitForIdle()
        rule.runOnUiThread { st.sheet = Sheet.Settings }
        waitText("应用背景", 8000, sub = true)
        rule.waitForIdle()
    }
}
