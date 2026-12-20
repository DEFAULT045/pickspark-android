package com.pickspark.app

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pickspark.app.core.Daily
import com.pickspark.app.core.DailyItem
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
class UiSmokeTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun state(): AppState = (rule.activity.application as PickSparkApp).state

    private fun waitText(text: String, ms: Long = 15000, substring: Boolean = false) {
        rule.waitUntil(ms) { rule.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun bootsAndShowsLibrary() {
        waitText("词库")
        rule.onNodeWithText("词库").assertExists()
        rule.onNodeWithText("PickSpark").assertExists()
    }

    @Test
    fun coreFlowsRenderWithoutCrash() {
        waitText("词库")
        val st = state()
        // 选一个全局标签
        rule.runOnUiThread {
            val e = st.lib.first { it.cat == "服装" && st.colorPromptKind(it).isEmpty() && !it.nsfw }
            st.toggleTag(e.en)
        }
        rule.waitForIdle()
        // 已选页
        rule.runOnUiThread { st.switchTab("selected") }
        waitText("待生成", substring = true)
        rule.onNodeWithText("全局标签").assertExists()
        // 生成
        rule.runOnUiThread { st.runGenerate() }
        waitText("复制全部", substring = true)
        rule.waitForIdle()
        // 草稿页
        rule.runOnUiThread { st.switchTab("draft") }
        waitText("草稿与扩写", substring = true)
        // 各设置类弹层
        listOf(
            Sheet.Settings to "外观与动效",
            Sheet.GenOptions to "负向档位",
            Sheet.About to "应用仓库",
            Sheet.StyleLib to "画风库",
            Sheet.Api to "接口地址",
        ).forEach { (s, marker) ->
            rule.runOnUiThread { st.sheet = s }
            waitText(marker, 8000, substring = true)
            rule.waitForIdle()
            rule.runOnUiThread { st.sheet = null }
            rule.waitForIdle()
        }
        // 深色主题切一遍
        rule.runOnUiThread { st.updateSettings(st.settings.copy(colorMode = "dark")) }
        waitText("草稿与扩写", substring = true)
        rule.runOnUiThread { st.updateSettings(st.settings.copy(colorMode = "light")) }
        rule.waitForIdle()
        // 选色弹层（发色）
        val hair = rule.runOnUiThread {
            val style = st.lib.firstOrNull { st.colorPromptKind(it) == "hair" && it.en.isNotEmpty() }
            if (style != null) st.openHairSheet(style.en) else st.openNewRole()
            style != null
        }
        if (hair) waitText("选发色", 8000, substring = true) else waitText("新建自定义角色", 8000, substring = true)
        rule.runOnUiThread { st.sheet = null }
        rule.waitForIdle()
    }

    @Test
    fun dailyAndMoreSheetsRender() {
        waitText("词库")
        val st = state()
        rule.runOnUiThread {
            val item = DailyItem(
                id = 1, imageUrl = "", pageUrl = "https://civitai.com/images/1", prompt = "1girl, solo, smile",
                negativePrompt = "bad hands", steps = "28", cfg = "5", seed = "123456", sampler = "Euler a",
                model = "MOSS", author = "tester", size = "1024x1024", likes = 42,
            )
            st.daily = st.daily.copy(date = Daily.todayKey(), period = "Week", pool = listOf(item), item = item, index = 0)
            st.online = true
            st.tab = "daily"
        }
        waitText("每日一图", substring = true)
        rule.onNodeWithText("换一张").assertExists()
        rule.onNodeWithText("复制全部").assertExists()
        // 其余弹层
        val e = rule.runOnUiThread {
            val tag = st.lib.first { it.cat == "服装" && st.colorPromptKind(it).isEmpty() && !it.nsfw }
            st.toggleTag(tag.en)
            tag
        }
        rule.runOnUiThread { st.sheet = Sheet.Weight("g", 0) }
        waitText("WEIGHT", 8000, substring = true)
        rule.runOnUiThread { st.sheet = Sheet.Picker(roleMode = true) }
        waitText("添加角色框", 8000, substring = true)
        rule.runOnUiThread { st.sheet = Sheet.Picker(charIdx = 0) }
        rule.waitForIdle()
        rule.runOnUiThread { st.openConfirm("测试确认", "确认内容") { } }
        waitText("测试确认", 8000)
        rule.runOnUiThread { st.openNewRole() }
        waitText("新建自定义角色", 8000, substring = true)
        rule.runOnUiThread { st.sheet = Sheet.Update(UpdateInfo("9.9.9", "v9.9.9", "https://example.com", "更新说明内容", "")) }
        waitText("发现新版本", 8000, substring = true)
        rule.runOnUiThread { st.sheet = null }
        rule.waitForIdle()
        // 角色框 + 自定义角色流程
        rule.runOnUiThread {
            st.toggleTag(st.lib.first { it.cat == "角色" && it.en.isNotEmpty() }.en)
            st.switchTab("selected")
        }
        waitText("待生成", substring = true)
        rule.onNodeWithText("全局标签").assertExists()
    }
}
