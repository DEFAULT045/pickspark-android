package com.pickspark.app

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.getBoundsInRoot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
class TabNavigationTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun state(): AppState = (rule.activity.application as PickSparkApp).state

    private fun waitText(t: String, ms: Long = 15000, sub: Boolean = false) {
        rule.waitUntil(ms) { rule.onAllNodesWithText(t, substring = sub).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun tabsOrderAndDraftHiddenWithoutMoss() {
        waitText("词库")
        val st = state()
        rule.runOnUiThread {
            if (st.sheet is Sheet.PrefModels) st.sheet = null
            st.updateSettings(st.settings.copy(models = MODEL_KEYS))
        }
        rule.waitForIdle()

        // 默认偏好包含 MOSS：四个页签按顺序排列，没有每日一图
        val keys = listOf("library", "selected", "results", "draft")
        val lefts = keys.map { rule.onNodeWithTag("tab_$it").getBoundsInRoot().left.value }
        assertEquals(lefts.sorted(), lefts)
        assertTrue(rule.onAllNodesWithTag("tab_daily").fetchSemanticsNodes().isEmpty())

        // 只能通过底部导航栏切换
        rule.onNodeWithTag("tab_selected").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertEquals("selected", st.tab)
        waitText("去词库挑标签", sub = true)

        rule.onNodeWithTag("tab_library").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertEquals("library", st.tab)
        waitText("词库")

        // 主体区域左右滑动不再切换页面
        rule.onRoot().performTouchInput { swipeLeft() }
        rule.waitForIdle()
        assertEquals("library", st.tab)

        // 草稿页可进入
        rule.onNodeWithTag("tab_draft").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertEquals("draft", st.tab)
        waitText("草稿与扩写", sub = true)

        // 偏好模型不含 MOSS：隐藏草稿页签并回退到词库
        rule.runOnUiThread { st.updateSettings(st.settings.copy(models = listOf("wai"))) }
        rule.waitForIdle()
        assertEquals("library", st.tab)
        assertTrue(rule.onAllNodesWithTag("tab_draft").fetchSemanticsNodes().isEmpty())
        rule.runOnUiThread { st.switchTab("draft") }
        rule.waitForIdle()
        assertEquals("library", st.tab)

        // 偏好包含 MOSS 时恢复
        rule.runOnUiThread { st.updateSettings(st.settings.copy(models = MODEL_KEYS)) }
        rule.waitForIdle()
        rule.onNodeWithTag("tab_draft").assertExists()
    }
}
