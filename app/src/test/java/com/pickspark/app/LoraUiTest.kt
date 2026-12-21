package com.pickspark.app

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import com.pickspark.app.core.LoraItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
class LoraUiTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun state(): AppState = (rule.activity.application as PickSparkApp).state

    private fun waitText(text: String, ms: Long = 15000, substring: Boolean = false) {
        rule.waitUntil(ms) { rule.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun mb(v: Double): Long = (v * 1024.0 * 1024.0).toLong()

    private fun sampleLoras(): List<LoraItem> = listOf(
        LoraItem("content://lora/a", "96yottea画风", "96yottea画风.safetensors", mb(72.6), group = "画风"),
        LoraItem("content://lora/b", "Soft Film", "Soft Film.safetensors", mb(144.0)),
        LoraItem("content://lora/c", "Neon Tokyo", "Neon Tokyo.safetensors", mb(221.0), group = "场景"),
    )

    private fun seedAndOpen(items: List<LoraItem>) {
        waitText("词库")
        rule.runOnUiThread {
            val st = state()
            st.loraSearchOverride = null
            st.loras = items
            st.loraSelected = emptyList()
            st.loraTriggerId = null
            st.loraGuide = false
            st.loraTreeUri = "content://fake/tree"
            st.loraQuery = ""
            st.loraGroup = ""
            st.loraOpen = true
        }
        waitText("Lora Manager")
        rule.waitForIdle()
    }

    private fun longPressCard(name: String) {
        rule.onAllNodesWithContentDescription(name, substring = true).onFirst()
            .performSemanticsAction(SemanticsActions.OnLongClick)
        rule.waitForIdle()
    }

    @Test
    fun topBarShowsOnlyLoraEntryOnAllTabs() {
        waitText("词库")
        waitText("LoRA")
        val st = state()
        rule.runOnUiThread { if (st.sheet is Sheet.PrefModels) st.sheet = null }
        rule.waitForIdle()
        // 顶栏不再有 API 状态 pill（已删除每日一图）
        assertTrue(rule.onAllNodesWithText("API 未配置").fetchSemanticsNodes().isEmpty())
        // 切换页签后 LoRA 入口仍在
        rule.runOnUiThread { st.switchTab("selected") }
        waitText("LoRA", 5000)
        rule.waitForIdle()
        assertTrue(rule.onAllNodesWithText("API 未配置").fetchSemanticsNodes().isEmpty())
        rule.runOnUiThread { st.switchTab("library") }
        waitText("LoRA", 5000)
        rule.waitForIdle()
    }

    @Test
    fun managerFiltersGroupsShortTapSelectsAndNoMenu() {
        seedAndOpen(sampleLoras())
        waitText("3 个 LoRA", 5000, substring = true)
        waitText("96yottea画风")
        waitText("Soft Film")
        waitText("72.6 MB")
        waitText("144 MB")

        // 短按卡片：不触发菜单，而是切换选中（变绿）
        rule.onAllNodesWithContentDescription("96yottea画风", substring = true).onFirst()
            .performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertTrue(rule.onAllNodesWithText("选择/更换预览").fetchSemanticsNodes().isEmpty())
        assertEquals(listOf("content://lora/a"), state().loraSelected)
        rule.waitUntil(3000) {
            rule.onAllNodesWithContentDescription("已选择", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        // 再点一次取消选择
        rule.onAllNodesWithContentDescription("96yottea画风", substring = true).onFirst()
            .performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertTrue(state().loraSelected.isEmpty())

        // 分组筛选：画风
        rule.onAllNodesWithText("画风").onFirst().performSemanticsAction(SemanticsActions.OnClick)
        waitText("1 个 LoRA", 5000, substring = true)
        rule.waitForIdle()
        assertEquals("画风", state().loraGroup)
        assertFalse(rule.onAllNodesWithText("Soft Film").fetchSemanticsNodes().isNotEmpty())

        // 回到全部
        rule.onAllNodesWithText("全部").onFirst().performSemanticsAction(SemanticsActions.OnClick)
        waitText("3 个 LoRA", 5000, substring = true)
        assertEquals("", state().loraGroup)

        // 搜索框过滤
        rule.onNode(hasSetTextAction()).performTextInput("soft")
        waitText("1 个 LoRA", 5000, substring = true)
        waitText("Soft Film")
        assertTrue(rule.onAllNodesWithText("96yottea画风").fetchSemanticsNodes().isEmpty())

        // 搜不到的结果提示
        rule.runOnUiThread { state().loraQuery = "zzzz" }
        waitText("没有找到这个 LoRA", 5000)
        // 分组为空提示
        rule.runOnUiThread {
            state().loraQuery = ""
            state().loraGroup = "道具"
        }
        waitText("「道具」分组还没有 LoRA", 5000)
        rule.runOnUiThread { state().loraGroup = "" }
        waitText("3 个 LoRA", 5000, substring = true)
    }

    @Test
    fun longPressMenuGroupAndDeleteWithConfirmFlow() {
        seedAndOpen(sampleLoras())
        val st = state()

        longPressCard("96yottea画风")
        waitText("选择/更换预览")
        waitText("分组")
        waitText("选择触发词")
        waitText("删除此 Lora")

        // 分组：仅六个分组，不含全部
        rule.onNodeWithContentDescription("分组").performSemanticsAction(SemanticsActions.OnClick)
        waitText("为「96yottea画风」选择分组")
        listOf("画风", "人物", "场景", "道具", "光影", "其他").forEach {
            rule.onNodeWithContentDescription("选择分组：$it").assertExists()
        }
        rule.onNodeWithContentDescription("选择分组：光影").performSemanticsAction(SemanticsActions.OnClick)
        waitText("已放入「光影」", 4000)
        assertEquals("光影", st.loras.first { it.uri == "content://lora/a" }.group)
        rule.waitForIdle()

        // 删除：取消返回菜单，确认后连同源文件删除记录
        waitText("3 个 LoRA", 4000, substring = true)
        longPressCard("96yottea画风")
        waitText("删除此 Lora", 4000)
        rule.waitForIdle()
        rule.onNodeWithContentDescription("删除此 Lora").performSemanticsAction(SemanticsActions.OnClick)
        waitText("删除此 Lora？", 4000)
        waitText("96yottea画风.safetensors", 4000)
        waitText("源文件", 4000, substring = true)
        rule.waitForIdle()
        rule.onNodeWithText("取消").performSemanticsAction(SemanticsActions.OnClick)
        waitText("选择/更换预览", 4000)
        rule.waitForIdle()
        assertEquals(3, st.loras.size)

        rule.waitForIdle()
        rule.onNodeWithContentDescription("删除此 Lora").performSemanticsAction(SemanticsActions.OnClick)
        waitText("删除此 Lora？", 4000)
        rule.waitForIdle()
        rule.onNodeWithText("删除").performSemanticsAction(SemanticsActions.OnClick)
        Thread.sleep(500)
        rule.waitForIdle()
        rule.waitUntil(5000) { rule.runOnUiThread { st.loras.size == 2 } }
        waitText("2 个 LoRA", 5000, substring = true)
        rule.waitForIdle()
        assertTrue(rule.onAllNodesWithText("96yottea画风").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun sourceOfflineDisablesCivitaiAndErrorShowsRetry() {
        waitText("词库")
        // 等启动时的网络探测结束，避免它稍后把 online 改回 true 干扰离线断言
        rule.waitUntil(8000) { rule.runOnUiThread { !state().netChecking } }
        val st = state()
        rule.runOnUiThread {
            st.online = false
            st.loraSearchOverride = { Result.failure(IllegalStateException("no network")) }
            st.loras = listOf(
                LoraItem("content://lora/b", "Soft Film", "Soft Film.safetensors", mb(144.0))
            )
            st.loraTreeUri = "content://fake/tree"
            st.loraQuery = ""
            st.loraGroup = ""
            st.loraOpen = true
        }
        waitText("Lora Manager")
        rule.waitForIdle()
        rule.runOnUiThread { st.online = false }
        rule.waitForIdle()

        longPressCard("Soft Film")
        waitText("选择/更换预览", 4000)
        rule.waitForIdle()
        rule.onNodeWithContentDescription("选择/更换预览").performSemanticsAction(SemanticsActions.OnClick)
        waitText("从系统相册选择")
        waitText("当前离线，无法连接 Civitai")
        rule.onNodeWithContentDescription("从 Civitai 搜索").assertIsNotEnabled()

        // 网络恢复后按钮可点，进入搜索半屏；搜索失败显示异常文案和重试
        rule.runOnUiThread { st.online = true }
        waitText("按 LoRA 名称搜索封面", 4000)
        rule.onNodeWithContentDescription("从 Civitai 搜索").assertIsEnabled().performSemanticsAction(SemanticsActions.OnClick)
        waitText("Civitai 搜索")
        waitText("搜索「Soft Film」", substring = true)
        waitText("目前网络无法连接 Civitai", 5000)
        waitText("重试")

        // 重试成功展示结果
        rule.runOnUiThread {
            st.loraSearchOverride = {
                Result.success(listOf("https://example.com/a.jpg", "https://example.com/b.jpg"))
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText("重试").performSemanticsAction(SemanticsActions.OnClick)
        waitText("找到 2 张结果", 5000)
        waitText("选择一张设为封面")

        // 关闭半屏并返回原界面
        rule.onNodeWithContentDescription("关闭").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertTrue(rule.onAllNodesWithText("Civitai 搜索").fetchSemanticsNodes().isEmpty())
        rule.onNodeWithContentDescription("返回").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitUntil(5000) { rule.runOnUiThread { !st.loraOpen } }
        waitText("词库", 5000)
    }
    @Test
    fun firstTapShowsGuideWithTwoOptions() {
        waitText("词库")
        rule.waitForIdle()
        rule.onNodeWithContentDescription("打开 Lora Manager").performSemanticsAction(SemanticsActions.OnClick)
        waitText("选择 LoRA 文件夹", 5000)
        waitText("Nightmare", 5000)
        waitText("选择自己的 LoRA 储存位置", 5000)
        waitText("请问你使用的是哪款软件？", 5000, substring = true)
        rule.waitForIdle()
        assertFalse(state().loraOpen)
        rule.onNodeWithText("取消").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitUntil(5000) { rule.onAllNodesWithText("选择 LoRA 文件夹").fetchSemanticsNodes().isEmpty() }
        rule.waitForIdle()
        assertFalse(state().loraGuide)
        assertFalse(state().loraOpen)
    }
    @Test
    fun singleClickSelectsAndShowsInSelectedScreen() {
        seedAndOpen(sampleLoras())
        val st = state()
        rule.onAllNodesWithContentDescription("96yottea画风", substring = true).onFirst()
            .performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertEquals(listOf("content://lora/a"), st.loraSelected)
        rule.waitUntil(3000) { rule.onAllNodesWithContentDescription("已选择标记").fetchSemanticsNodes().isNotEmpty() }
        rule.runOnUiThread {
            st.loraOpen = false
            st.tab = "selected"
        }
        waitText("已选 LoRA", 5000)
        waitText("96yottea画风", 5000)
        waitText("未设置触发词", 5000, substring = true)
        rule.onNodeWithContentDescription("取消选择 LoRA：96yottea画风")
            .performSemanticsAction(SemanticsActions.OnClick)
        rule.waitUntil(5000) { st.loraSelected.isEmpty() }
        rule.waitForIdle()
    }
    @Test
    fun triggerEditorSavesEchoesAndGenerationPrependsTrigger() {
        seedAndOpen(sampleLoras())
        val st = state()
        rule.onAllNodesWithContentDescription("96yottea画风", substring = true).onFirst()
            .performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertEquals(listOf("content://lora/a"), st.loraSelected)

        longPressCard("96yottea画风")
        waitText("选择触发词", 4000)
        rule.onNodeWithContentDescription("选择触发词").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitUntil(5000) { st.loraTriggerId == "content://lora/a" }
        waitText("输入这个 LoRA 的触发词", 5000, substring = true)
        rule.waitForIdle()
        rule.onAllNodes(hasSetTextAction()).onLast().performTextInput("myTrigger")
        rule.waitForIdle()
        rule.onNodeWithContentDescription("确认保存").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitUntil(5000) { st.loraTriggerId == null }
        rule.waitUntil(5000) { st.loras.first { it.uri == "content://lora/a" }.trigger == "myTrigger" }
        rule.waitForIdle()
        waitText("Lora Manager", 4000)
        rule.waitUntil(3000) { rule.onAllNodesWithContentDescription("已有触发词").fetchSemanticsNodes().isNotEmpty() }

        longPressCard("96yottea画风")
        waitText("已设置：myTrigger", 4000)
        rule.onNodeWithContentDescription("选择触发词").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitUntil(5000) { st.loraTriggerId != null }
        rule.waitUntil(5000) {
            rule.onAllNodes(hasSetTextAction().and(hasText("myTrigger"))).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodesWithContentDescription("返回").onLast().performSemanticsAction(SemanticsActions.OnClick)
        rule.waitUntil(5000) { st.loraTriggerId == null }
        rule.waitForIdle()

        rule.runOnUiThread { st.runGenerate() }
        rule.waitUntil(8000) { st.result != null }
        assertTrue(st.result!!.res.wai.startsWith("myTrigger, "))
    }
    @Test
    fun nightmareDirectoryImportScansSafetensors() {
        waitText("词库")
        val st = state()
        val dir = File.createTempFile("nightmare_loras", "").also { it.delete(); it.mkdirs() }
        try {
            File(dir, "Direct.safetensors").writeText("12345")
            File(dir, "ignore.txt").writeText("x")
            rule.runOnUiThread { st.importLoraDirectory(dir.absolutePath, openManager = false) }
            Thread.sleep(400)
            rule.waitForIdle()
            rule.waitUntil(8000) { st.loras.any { it.name == "Direct" } }
            assertEquals(dir.absolutePath, st.loraTreeUri)
            assertTrue(st.loras.first { it.name == "Direct" }.uri.startsWith("file:"))
            assertTrue(st.loras.none { it.fileName == "ignore.txt" })
        } finally {
            dir.deleteRecursively()
        }
    }
}
