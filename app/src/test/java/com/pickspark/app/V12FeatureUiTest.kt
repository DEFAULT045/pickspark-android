package com.pickspark.app

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
class V12FeatureUiTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun state(): AppState = (rule.activity.application as PickSparkApp).state

    private fun waitText(text: String, ms: Long = 15000, substring: Boolean = false) {
        rule.waitUntil(ms) { rule.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun pullingDownTopBarOpensFunctionPanel() {
        waitText("词库")
        val st = state()
        rule.runOnUiThread { if (st.sheet is Sheet.PrefModels) st.sheet = null }
        rule.waitForIdle()
        rule.onNodeWithTag("top_bar").performTouchInput {
            swipeDown(startY = top + 4f, endY = bottom + 160f, durationMillis = 220)
        }
        rule.waitUntil(8000) { rule.runOnUiThread { st.functionOpen } }
        waitText("选择要打开的功能", 8000)
        assertTrue(rule.runOnUiThread { st.functionOpen })
    }

    @Test
    fun functionPanelOpensFullSettingsAndReturnsToLibrary() {
        waitText("词库")
        val st = state()
        rule.runOnUiThread {
            if (st.sheet is Sheet.PrefModels) st.sheet = null
            st.functionOpen = true
        }
        waitText("选择要打开的功能", 8000)
        waitText("设置", 8000)
        waitText("词库", 8000)

        // 点「设置」进入全屏设置
        rule.onNodeWithTag("fn_settings").performSemanticsAction(SemanticsActions.OnClick)
        waitText("外观与动效", 8000)
        assertTrue(rule.runOnUiThread { st.fullSettings && !st.functionOpen })
        waitText("应用与更新", 8000)
        rule.waitForIdle()
        assertTrue("每日一图分类应已删除", rule.onAllNodesWithText("每日一图").fetchSemanticsNodes().isEmpty())

        // 进入外观子页，返回键先回设置首页，再返回关闭全屏
        rule.onNodeWithText("外观与动效").performSemanticsAction(SemanticsActions.OnClick)
        waitText("应用背景", 8000, substring = true)
        assertEquals("appearance", st.settingsPage)
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        waitText("按分类进入子界面", 8000, substring = true)
        assertEquals("root", st.settingsPage)
        assertTrue(rule.runOnUiThread { st.fullSettings })
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitUntil(8000) { rule.runOnUiThread { !st.fullSettings } }
        rule.waitForIdle()

        // 再打开功能面板，点「词库」回到首页
        rule.runOnUiThread { st.switchTab("selected") }
        rule.waitForIdle()
        rule.runOnUiThread { st.functionOpen = true }
        waitText("选择要打开的功能", 8000)
        rule.onNodeWithTag("fn_library").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitUntil(8000) { rule.runOnUiThread { !st.functionOpen && st.tab == "library" } }
        rule.waitForIdle()
        assertTrue(rule.runOnUiThread { !st.fullSettings })
    }

    @Test
    fun myTagChipVisibilityRules() {
        waitText("词库")
        val st = state()
        rule.runOnUiThread { if (st.sheet is Sheet.PrefModels) st.sheet = null }
        rule.waitForIdle()

        // 默认「全部」分类：显示「我的」，并保留「全部」
        waitText("我的", 8000)
        assertTrue(rule.onAllNodesWithText("全部").fetchSemanticsNodes().isNotEmpty())

        // 其他分类显示
        rule.runOnUiThread { st.chooseCat("服装") }
        rule.waitForIdle()
        waitText("我的", 8000)

        // 角色 → 游戏：隐藏「我的」
        rule.runOnUiThread { st.chooseCat("角色") }
        rule.waitForIdle()
        waitText("我的", 8000)
        rule.runOnUiThread { st.chooseSub("游戏") }
        rule.waitForIdle()
        assertTrue(rule.onAllNodesWithText("我的").fetchSemanticsNodes().isEmpty())

        // 角色 → 其他子分类：显示
        rule.runOnUiThread { st.chooseSub("动漫") }
        rule.waitForIdle()
        waitText("我的", 8000)
        rule.runOnUiThread { st.chooseSub("全部") }
        rule.waitForIdle()
        waitText("我的", 8000)
    }

    @Test
    fun myTagCreateParsesWeightsDedupesAndTogglesSelection() {
        waitText("词库")
        val st = state()
        rule.runOnUiThread {
            if (st.sheet is Sheet.PrefModels) st.sheet = null
            st.global = emptyList()
            st.myTags = emptyList()
            st.chooseCat("服装")
        }
        rule.waitForIdle()
        // 点「我的」进入我的标签视图
        rule.onNodeWithText("我的").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertTrue(rule.runOnUiThread { st.myView })
        waitText("＋ 新建标签", 8000)

        // 打开新建表单：两个输入框 + 确认 / 取消
        rule.onNodeWithTag("my_new_tag").performSemanticsAction(SemanticsActions.OnClick)
        waitText("新建我的标签", 5000)
        waitText("标签名称", 5000)
        waitText("提示词内容", 5000)
        waitText("确认", 5000)
        waitText("取消", 5000)

        rule.onNodeWithTag("my_tag_name").performTextInput("肤色丝袜组合")
        rule.onNodeWithTag("my_tag_content").performTextInput(
            "(flesh-colored pantyhose:1.4), (beige tights:1.5), (sheer matte fabric texture:1.2)"
        )
        rule.waitForIdle()
        waitText("将解析为：flesh-colored pantyhose, beige tights, sheer matte fabric texture", 5000, substring = true)

        rule.onNodeWithTag("my_tag_confirm").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        val expected = listOf("flesh-colored pantyhose", "beige tights", "sheer matte fabric texture")
        rule.waitUntil(5000) { rule.runOnUiThread { st.myTags.size == 1 } }
        val tag = st.myTags.first()
        assertEquals("肤色丝袜组合", tag.name)
        assertEquals("服装", tag.cat)
        assertEquals(expected, tag.tags)
        assertTrue("确认后应回到我的视图", st.myView)
        waitText("肤色丝袜组合", 5000)
        waitText("flesh-colored pantyhose, beige tights, sheer matte fabric texture", 5000)

        // 单击加入已选：去掉权重、三个独立标签
        rule.onNodeWithTag("my_tag_${tag.id}").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        val picked = st.global.filter { it.en in expected }
        assertEquals(3, picked.size)
        assertTrue(picked.all { it.w == 1.0 })
        assertTrue(rule.runOnUiThread { st.myTagSelected(tag) })

        // 再点一次移出已选
        rule.onNodeWithTag("my_tag_${tag.id}").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertTrue(st.global.none { it.en in expected })

        // 删除我的标签
        rule.onNodeWithTag("my_tag_del_${tag.id}").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertTrue(rule.runOnUiThread { st.myTags.isEmpty() })
        waitText("还没有我的标签", 5000)
    }

    @Test
    fun cancelNewTagDialogKeepsTagsUntouched() {
        waitText("词库")
        val st = state()
        rule.runOnUiThread {
            if (st.sheet is Sheet.PrefModels) st.sheet = null
            st.myTags = emptyList()
            st.chooseCat("外形")
            st.openMyTagDialog()
        }
        waitText("新建我的标签", 5000)
        rule.onNodeWithTag("my_tag_cancel").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertTrue(rule.runOnUiThread { !st.myTagDialog && st.myTags.isEmpty() })
        assertTrue("取消不应新增标签", rule.onAllNodesWithText("新建我的标签").fetchSemanticsNodes().isEmpty())
    }
}
