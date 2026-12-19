package com.pickspark.app

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performScrollToNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
class PaginationTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun state(): AppState = (rule.activity.application as PickSparkApp).state
    private fun waitText(t: String, ms: Long = 15000, sub: Boolean = false) {
        rule.waitUntil(ms) { rule.onAllNodesWithText(t, substring = sub).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun libraryPaginatesByTwenty() {
        waitText("词库 NBC".substring(0, 2))
        assertEquals(20, PAGE_SIZE)
        val st = state()
        val cat = rule.runOnUiThread {
            val hit = listOf("服装", "外形", "动作", "道具", "场景", "全部").firstOrNull { c ->
                st.chooseCat(c)
                st.computeList().size > PAGE_SIZE
            } ?: "全部"
            st.chooseCat(hit)
            st.setQuery("")
            hit
        }
        rule.waitForIdle()
        assertEquals(1, st.page)
        assertTrue(st.computeList().size > PAGE_SIZE)
        // 第一页底部出现分页条（只选垂直列表，避开横向滚动行）
        val list = rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange) and hasScrollToIndexAction())
        list.performScrollToNode(hasText("下一页"))
        rule.waitForIdle()
        rule.onNodeWithText("下一页").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertEquals(2, st.page)
        // 翻页后回到列表顶部，再滚到底部验证分页条已显示第 2 页
        list.performScrollToNode(hasText("第 2 /", substring = true))
        rule.waitForIdle()
        rule.onNodeWithText("第 2 /", substring = true).assertExists()
        // 翻回第一页
        list.performScrollToNode(hasText("上一页"))
        rule.waitForIdle()
        rule.onNodeWithText("上一页").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertEquals(1, st.page)
        // 切换分类后页码归 1
        rule.runOnUiThread { st.page = 2; st.chooseCat(cat) }
        rule.waitForIdle()
        assertEquals(1, st.page)
    }
}
