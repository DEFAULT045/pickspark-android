package com.pickspark.app

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.getBoundsInRoot
import com.pickspark.app.core.Daily
import com.pickspark.app.core.DailyItem
import org.junit.Assert.assertEquals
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
    fun dailyIsLastTabClickOnly() {
        waitText("词库")
        val st = state()

        // 每日板块在最后一栏
        val keys = listOf("library", "selected", "results", "draft", "daily")
        val lefts = keys.map { rule.onNodeWithTag("tab_$it").getBoundsInRoot().left.value }
        assertEquals(lefts.sorted(), lefts)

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

        // 点最后一栏进入每日
        rule.runOnUiThread {
            val item = DailyItem(
                id = 1, imageUrl = "", pageUrl = "https://civitai.com/images/1", prompt = "1girl, solo",
                negativePrompt = "", steps = "28", cfg = "5", seed = "1", sampler = "Euler a",
                model = "MOSS", author = "tester", size = "1024x1024", likes = 1,
            )
            st.daily = st.daily.copy(
                date = Daily.todayKey(), sig = st.dailySig(), period = "Week",
                pool = listOf(item), item = item, index = 0, loading = false,
            )
            st.online = true
        }
        rule.onNodeWithTag("tab_daily").performSemanticsAction(SemanticsActions.OnClick)
        waitText("每日一图", sub = true)
        rule.waitForIdle()
        assertEquals("daily", st.tab)
    }
}
