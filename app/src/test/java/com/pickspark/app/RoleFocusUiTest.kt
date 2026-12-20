package com.pickspark.app

import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.semantics.SemanticsActions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
class RoleFocusUiTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun state(): AppState = (rule.activity.application as PickSparkApp).state

    private fun waitText(text: String, ms: Long = 15000, substring: Boolean = false) {
        rule.waitUntil(ms) { rule.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun settingsCategoriesOpenSubpagesAndBack() {
        waitText("词库")
        val st = state()
        rule.runOnUiThread { st.openSettings() }
        waitText("外观与动效", 8000)
        waitText("提示词与模型", 8000)
        waitText("标签与内容", 8000)
        waitText("每日一图", 8000)
        waitText("应用与更新", 8000)
        rule.waitForIdle()
        rule.onNodeWithText("外观与动效").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        waitText("启动动画", 8000, substring = true)
        assertEquals("appearance", st.settingsPage)
        rule.onNodeWithContentDescription("返回").performSemanticsAction(SemanticsActions.OnClick)
        waitText("按分类进入子界面", 8000, substring = true)
        assertEquals("root", st.settingsPage)
        rule.runOnUiThread { st.sheet = null }
        rule.waitForIdle()
    }

    @Test
    fun roleFocusListsAutoTagsAndTogglesFrameTags() {
        waitText("词库")
        val st = state()
        val setup = rule.runOnUiThread {
            val role = st.lib.first { it.cat == "角色" && it.en == "hakurei_reimu" }
            st.toggleTag(role.en) // 建立角色框
            val ci = st.chars.indexOfFirst { it.name == role.zh }
            // 先放一条不在自动标签里的专属标签，验证面板不会动它
            val autoEns = st.roleAutoTags(role).map { it.en }.toSet()
            val extra = st.lib.first { it.cat == "道具" && st.colorPromptKind(it).isEmpty() && !it.nsfw && it.en.isNotEmpty() && it.en !in autoEns }
            st.addCharTag(ci, extra)
            st.openRoleFocus(role, 32f, 420f, 900f, 220f)
            Triple(role, extra, st.roleAutoTags(role))
        }
        val (role, extra, autos) = setup
        // 面板展示的必须就是生成时自动补全的那 8 个标签（与用户样例一致）
        assertEquals(
            listOf("big_ribbon", "white_apron", "miko", "long_hair", "petite", "black_hair", "red_eyes", "red_bow"),
            autos.map { it.en },
        )
        waitText("此人物包含的标签", 8000)
        waitText("点选加入角色框", 8000, substring = true)
        val first = autos.first()
        waitText(first.zh, 8000, substring = true)

        // 初始未选：角色框里还没有这条自动标签
        assertTrue(rule.runOnUiThread { st.chars.first { it.name == role.zh }.tags.none { it.en == first.en } })

        // 点选加入角色框（不弹选色面板），原有专属标签保留
        rule.onAllNodesWithText(first.zh, substring = true).onLast().performClick()
        rule.waitForIdle()
        val afterAdd = rule.runOnUiThread { st.chars.first { it.name == role.zh }.tags.map { it.en } }
        assertTrue(afterAdd.contains(first.en))
        assertTrue(afterAdd.contains(extra.en))
        assertFalse(rule.runOnUiThread { st.sheet is Sheet.Color })

        // 再点移出角色框
        rule.onAllNodesWithText(first.zh, substring = true).onLast().performClick()
        rule.waitForIdle()
        val afterRemove = rule.runOnUiThread { st.chars.first { it.name == role.zh }.tags.map { it.en } }
        assertFalse(afterRemove.contains(first.en))
        assertTrue(afterRemove.contains(extra.en))

        // 返回键关闭面板（与点击模糊处同一路径）
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitUntil(8000) { rule.runOnUiThread { st.roleFocus == null } }
        rule.waitForIdle()
    }

    @Test
    fun roleFocusWithoutFrameAddsGlobalTagsOnly() {
        waitText("词库")
        val st = state()
        val setup = rule.runOnUiThread {
            val role = st.lib.first { it.cat == "角色" && it.en == "hakurei_reimu" && st.chars.none { c -> c.name == it.zh } }
            st.openRoleFocus(role, 32f, 420f, 900f, 220f)
            role to st.roleAutoTags(role)
        }
        val (role, autos) = setup
        assertEquals(8, autos.size)
        waitText("点选加入全局已选", 8000, substring = true)
        val first = autos.first()
        assertTrue(rule.runOnUiThread { st.global.none { it.en == first.en } })

        // 长按未入框角色：点选特征标签直接进全局已选，且不创建角色框
        rule.onAllNodesWithText(first.zh, substring = true).onLast().performClick()
        rule.waitForIdle()
        assertTrue(rule.runOnUiThread { st.global.any { it.en == first.en } })
        assertTrue(rule.runOnUiThread { st.chars.none { it.name == role.zh } })

        // 再点一次取消全局已选
        rule.onAllNodesWithText(first.zh, substring = true).onLast().performClick()
        rule.waitForIdle()
        assertTrue(rule.runOnUiThread { st.global.none { it.en == first.en } })
        assertTrue(rule.runOnUiThread { st.chars.none { it.name == role.zh } })

        rule.runOnUiThread { st.roleFocus = null }
        rule.waitForIdle()
    }

    @Test
    fun roleRowSingleClickDoesNothingDoubleClickAdds() {
        waitText("词库")
        val st = state()
        val role = rule.runOnUiThread {
            val r = st.lib.first { it.cat == "角色" && it.en == "hakurei_reimu" }
            st.setQuery(r.zh)
            r
        }
        waitText(role.zh, 8000, substring = true)
        rule.waitForIdle()
        Thread.sleep(300)
        rule.waitForIdle()

        // 单击不再加入已选（也不是长按误触）
        rule.onAllNodesWithText(role.zh, substring = true).onLast().performTouchInput { click() }
        Thread.sleep(420)
        rule.waitForIdle()
        assertFalse(rule.runOnUiThread { st.chars.any { it.name == role.zh } })

        // 双击才加入已选
        rule.onAllNodesWithText(role.zh, substring = true).onLast().performTouchInput { doubleClick() }
        rule.waitForIdle()
        assertTrue(rule.runOnUiThread { st.chars.any { it.name == role.zh } })
    }

    @Test
    fun aboutSheetListsAllOpenSourceRepos() {
        waitText("词库")
        val st = state()
        rule.runOnUiThread { st.sheet = Sheet.About }
        waitText("来源与致谢", 8000)
        waitText("Overstar66/prompt-workbench", 8000, substring = true)
        waitText("DEFAULT045/olbyine-music", 8000, substring = true)
        waitText("Kyant0/AndroidLiquidGlass", 8000, substring = true)
        waitText("emilkowalski/skills", 8000, substring = true)
        waitText("androidx/androidx", 8000, substring = true)
        waitText("coil-kt/coil", 8000, substring = true)
        waitText("robolectric/robolectric", 8000, substring = true)
        waitText("junit-team/junit4", 8000, substring = true)
        rule.runOnUiThread { st.sheet = null }
        rule.waitForIdle()
    }
}
