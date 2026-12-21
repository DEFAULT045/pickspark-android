package com.pickspark.app

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import com.pickspark.app.core.LoraCombo
import com.pickspark.app.core.LoraItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
class LoraComboUiTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun state(): AppState = (rule.activity.application as PickSparkApp).state

    private fun waitText(text: String, ms: Long = 15000, substring: Boolean = false) {
        rule.waitUntil(ms) { rule.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun mb(v: Double): Long = (v * 1024.0 * 1024.0).toLong()

    private fun sampleLoras(): List<LoraItem> = listOf(
        LoraItem("content://lora/a", "Alpha Style", "Alpha Style.safetensors", mb(72.6), group = "画风", trigger = "alphaTrg"),
        LoraItem("content://lora/b", "Beta Long Name For Width Test", "Beta Long Name For Width Test.safetensors", mb(144.0), trigger = "betaTrg"),
        LoraItem("content://lora/c", "Gamma", "Gamma.safetensors", mb(221.0), group = "场景", trigger = "gammaTrg, sharedTrg"),
    )

    private fun seedAndOpen(items: List<LoraItem> = sampleLoras()) {
        waitText("词库")
        rule.runOnUiThread {
            val st = state()
            if (st.sheet is Sheet.PrefModels) st.sheet = null
            st.loraSearchOverride = null
            st.online = true
            st.loras = items
            st.loraSelected = emptyList()
            st.loraCombos = emptyList()
            st.loraComboSelected = ""
            st.loraCompact = false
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
    fun longPressRenameChangesDisplayOnly() {
        seedAndOpen()
        longPressCard("Alpha Style")
        waitText("重命名", 4000)
        waitText("只改应用内显示名称", 4000, substring = true)
        rule.onNodeWithContentDescription("重命名").performSemanticsAction(SemanticsActions.OnClick)
        waitText("重命名 LoRA", 4000)
        waitText("不会修改源文件名称", 4000, substring = true)
        rule.waitForIdle()

        rule.onAllNodes(hasSetTextAction()).onLast().performTextReplacement("我的画风")
        rule.waitForIdle()
        rule.onNodeWithText("保存").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()

        val st = state()
        rule.waitUntil(4000) { rule.runOnUiThread { st.loras.first { it.uri == "content://lora/a" }.alias == "我的画风" } }
        val item = st.loras.first { it.uri == "content://lora/a" }
        assertEquals("Alpha Style", item.name)
        assertEquals("Alpha Style.safetensors", item.fileName)
        waitText("我的画风", 4000)
        assertTrue(rule.onAllNodesWithText("Alpha Style", substring = false).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun compactLayoutShowsNameBarsWithSameActions() {
        seedAndOpen()
        rule.onNodeWithContentDescription("切换为小横条排版").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertTrue(state().loraCompact)
        waitText("Alpha Style", 4000)
        waitText("Beta Long Name For Width Test", 4000)

        // 单击选中
        rule.onNodeWithContentDescription("Alpha Style", substring = true)
            .performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertEquals(listOf("content://lora/a"), state().loraSelected)

        // 长按弹出同样的选项（含重命名）
        rule.onNodeWithContentDescription("Alpha Style", substring = true)
            .performSemanticsAction(SemanticsActions.OnLongClick)
        waitText("选择/更换预览", 4000)
        waitText("重命名", 4000)
        waitText("分组", 4000)
        waitText("选择触发词", 4000)
        waitText("删除此 Lora", 4000)
    }

    @Test
    fun createSelectAndGenerateComboWithExclusivity() {
        seedAndOpen()
        val st = state()
        rule.onNodeWithContentDescription("Lora 组合").performSemanticsAction(SemanticsActions.OnClick)
        waitText("还没有 Lora 组合", 5000)
        rule.onNodeWithContentDescription("添加 Lora").performSemanticsAction(SemanticsActions.OnClick)
        waitText("组合名称（必填）", 5000)
        rule.waitForIdle()

        // 命名
        rule.onAllNodes(hasSetTextAction()).onFirst().performTextInput("双人画风")
        rule.waitForIdle()
        // 选 Alpha / Beta / Gamma，再取消 Gamma
        rule.onNodeWithContentDescription("Alpha Style，未选择", substring = true).performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Beta Long Name For Width Test，未选择", substring = true).performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Gamma，未选择", substring = true).performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        waitText("已选 3 个 LoRA", 4000)
        rule.onNodeWithContentDescription("Gamma，已选择", substring = true).performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        waitText("已选 2 个 LoRA", 4000)

        // 创建组合
        rule.onNodeWithText("创建 Lora 组合（2）").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitUntil(5000) { rule.runOnUiThread { st.loraCombos.size == 1 } }
        val combo = st.loraCombos.single()
        assertEquals("双人画风", combo.name)
        assertEquals(listOf("content://lora/a", "content://lora/b"), combo.members)
        waitText("双人画风", 4000)
        waitText("2 个 LoRA", 4000)

        // 选中组合
        rule.onNodeWithContentDescription("Lora 组合：双人画风", substring = true)
            .performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertEquals(combo.id, st.loraComboSelected)
        assertEquals(listOf("Alpha Style", "Beta Long Name For Width Test"), st.selectedLoras().map { it.name })
        assertEquals(listOf("alphaTrg", "betaTrg"), st.selectedLoraTriggerTags())

        // 选中组合后不能选其他组合
        rule.runOnUiThread { st.addLoraCombo("另一个", listOf("content://lora/c")) }
        waitText("另一个", 4000)
        rule.onNodeWithContentDescription("Lora 组合：另一个", substring = true)
            .performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertEquals(combo.id, st.loraComboSelected)
        waitText("请先取消", 4000, substring = true)

        // 选中组合后不能单选 LoRA
        rule.onNodeWithContentDescription("返回").performSemanticsAction(SemanticsActions.OnClick)
        waitText("Lora Manager", 4000)
        val alpha = rule.onNodeWithContentDescription("Alpha Style", substring = true)
        alpha.performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertTrue(st.loraSelected.isEmpty())
        assertEquals(combo.id, st.loraComboSelected)
        waitText("请先取消组合再选择 LoRA", 4000, substring = true)

        // 生成提示词包含组合内全部 LoRA 的触发词
        rule.runOnUiThread { st.runGenerate() }
        rule.waitUntil(8000) { st.result != null }
        assertTrue(st.result!!.res.wai.startsWith("alphaTrg, betaTrg, "))

        // 已选页展示组合整体，取消后恢复单选
        rule.runOnUiThread {
            st.loraOpen = false
            st.tab = "selected"
        }
        waitText("已选 Lora 组合", 5000)
        waitText("双人画风", 5000)
        rule.waitUntil(5000) {
            rule.onAllNodesWithContentDescription("取消选择 Lora 组合：双人画风", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithContentDescription("取消选择 Lora 组合：双人画风")
            .performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertEquals("", st.loraComboSelected)
        assertTrue(st.selectedLoras().isEmpty())
    }

    @Test
    fun comboLongPressRenameAndDelete() {
        seedAndOpen()
        val st = state()
        rule.runOnUiThread {
            st.loraCombos = listOf(
                LoraCombo("combo_1", "旧组合", listOf("content://lora/a", "content://lora/b")),
            )
        }
        rule.onNodeWithContentDescription("Lora 组合").performSemanticsAction(SemanticsActions.OnClick)
        waitText("旧组合", 5000)
        rule.waitForIdle()

        rule.onNodeWithContentDescription("Lora 组合：旧组合", substring = true)
            .performSemanticsAction(SemanticsActions.OnLongClick)
        waitText("重命名组合", 4000)
        waitText("更换组合图片", 4000)
        waitText("删除此 Lora 组合", 4000)
        rule.onNodeWithContentDescription("重命名组合").performSemanticsAction(SemanticsActions.OnClick)
        waitText("重命名 Lora 组合", 4000)
        rule.waitForIdle()
        rule.onAllNodes(hasSetTextAction()).onFirst().performTextReplacement("新组合")
        rule.waitForIdle()
        rule.onNodeWithText("保存").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitUntil(4000) { rule.runOnUiThread { st.loraCombos.single().name == "新组合" } }
        waitText("新组合", 4000)

        rule.onNodeWithContentDescription("Lora 组合：新组合", substring = true)
            .performSemanticsAction(SemanticsActions.OnLongClick)
        waitText("删除此 Lora 组合", 4000)
        rule.onNodeWithContentDescription("删除此 Lora 组合").performSemanticsAction(SemanticsActions.OnClick)
        waitText("删除此 Lora 组合？", 4000)
        rule.onNodeWithText("删除").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitUntil(4000) { rule.runOnUiThread { st.loraCombos.isEmpty() } }
        waitText("还没有 Lora 组合", 4000)
        assertEquals(3, st.loras.size)
    }

    @Test
    fun editComboAddsAndRemovesMembers() {
        seedAndOpen()
        val st = state()
        rule.runOnUiThread {
            st.loraCombos = listOf(LoraCombo("combo_1", "旧组合", listOf("content://lora/a")))
            st.loraComboSelected = "combo_1"
        }
        rule.onNodeWithContentDescription("Lora 组合").performSemanticsAction(SemanticsActions.OnClick)
        waitText("旧组合", 5000)
        rule.waitForIdle()

        rule.onNodeWithContentDescription("Lora 组合：旧组合", substring = true)
            .performSemanticsAction(SemanticsActions.OnLongClick)
        waitText("更改组合", 4000)
        waitText("在现有基础上增加或移除 LoRA", 4000)
        rule.onNodeWithContentDescription("更改组合").performSemanticsAction(SemanticsActions.OnClick)
        waitText("更改 Lora 组合", 4000)
        waitText("已选 1 个 LoRA", 4000)
        rule.waitForIdle()

        // 原成员 Alpha 已预选：追加 Beta，再移除 Alpha
        rule.onNodeWithContentDescription("Beta Long Name For Width Test，未选择", substring = true)
            .performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        waitText("已选 2 个 LoRA", 4000)
        rule.onNodeWithContentDescription("Alpha Style，已选择", substring = true)
            .performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        waitText("已选 1 个 LoRA", 4000)

        rule.onNodeWithText("保存更改（1）").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitUntil(5000) { rule.runOnUiThread { st.loraCombos.single().members == listOf("content://lora/b") } }
        assertEquals("旧组合", st.loraCombos.single().name)
        // 组合保持选中，触发词随新成员实时变化
        assertEquals("combo_1", st.loraComboSelected)
        assertEquals(listOf("betaTrg"), st.selectedLoraTriggerTags())
        waitText("已更新 Lora 组合", 4000, substring = true)
        waitText("1 个 LoRA", 4000)
    }

    @Test
    fun comboPickerSupportsSearchGroupAndLongPressActions() {
        seedAndOpen()
        val st = state()
        rule.onNodeWithContentDescription("Lora 组合").performSemanticsAction(SemanticsActions.OnClick)
        waitText("还没有 Lora 组合", 5000)
        rule.onNodeWithContentDescription("添加 Lora").performSemanticsAction(SemanticsActions.OnClick)
        waitText("组合名称（必填）", 5000)
        rule.waitForIdle()

        // 分组筛选：只有「画风」分组的 Alpha
        rule.onNodeWithText("画风").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertTrue(rule.onAllNodesWithText("Alpha Style", substring = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(rule.onAllNodesWithText("Gamma", substring = true).fetchSemanticsNodes().isEmpty())

        // 搜索：与分组叠加时无结果，切回「全部」后命中 Beta
        rule.onAllNodes(hasSetTextAction()).onLast().performTextInput("Beta")
        rule.waitForIdle()
        waitText("没有找到这个 LoRA", 4000)
        rule.onNodeWithText("全部").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertTrue(rule.onAllNodesWithText("Beta Long Name For Width Test", substring = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(rule.onAllNodesWithText("Alpha Style", substring = true).fetchSemanticsNodes().isEmpty())

        // 选择页内长按：弹出与主界面相同的管理面板
        rule.onNodeWithContentDescription("Beta Long Name For Width Test，未选择", substring = true)
            .performSemanticsAction(SemanticsActions.OnLongClick)
        waitText("选择/更换预览", 4000)
        waitText("重命名", 4000)
        waitText("分组", 4000)
        waitText("选择触发词", 4000)
        waitText("删除此 Lora", 4000)

        rule.onNodeWithContentDescription("重命名").performSemanticsAction(SemanticsActions.OnClick)
        waitText("重命名 LoRA", 4000)
        rule.waitForIdle()
        rule.onAllNodes(hasSetTextAction()).onLast().performTextReplacement("改名Beta")
        rule.waitForIdle()
        rule.onNodeWithText("保存").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitUntil(4000) { rule.runOnUiThread { st.loras.first { it.uri == "content://lora/b" }.alias == "改名Beta" } }
        rule.waitForIdle()
        waitText("改名Beta", 4000)

        // 长按设置触发词，保存后仍停留在选择页
        rule.onNodeWithContentDescription("改名Beta，未选择", substring = true)
            .performSemanticsAction(SemanticsActions.OnLongClick)
        waitText("选择触发词", 4000)
        rule.onNodeWithContentDescription("选择触发词").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitUntil(5000) { st.loraTriggerId == "content://lora/b" }
        waitText("输入这个 LoRA 的触发词", 5000, substring = true)
        rule.onNodeWithContentDescription("触发词输入框").performTextReplacement("pickerTrg")
        rule.waitForIdle()
        rule.onNodeWithContentDescription("确认保存").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitUntil(5000) { rule.runOnUiThread { st.loraTriggerId == null } }
        rule.waitUntil(4000) { rule.runOnUiThread { st.loras.first { it.uri == "content://lora/b" }.trigger == "pickerTrg" } }
        rule.waitForIdle()
        assertTrue(st.loraCombos.isEmpty())
        waitText("添加 Lora", 4000)
    }

    @Test
    fun comboPickerTogglesRepeatedlyWithTouchInput() {
        seedAndOpen()
        val st = state()
        rule.runOnUiThread {
            st.loraCombos = listOf(LoraCombo("combo_1", "旧组合", listOf("content://lora/a")))
        }
        rule.onNodeWithContentDescription("Lora 组合").performSemanticsAction(SemanticsActions.OnClick)
        waitText("旧组合", 5000)
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Lora 组合：旧组合", substring = true)
            .performSemanticsAction(SemanticsActions.OnLongClick)
        waitText("更改组合", 4000)
        rule.onNodeWithContentDescription("更改组合").performSemanticsAction(SemanticsActions.OnClick)
        waitText("更改 Lora 组合", 4000)
        waitText("已选 1 个 LoRA", 4000)
        rule.waitForIdle()

        fun tap(desc: String) {
            rule.onNodeWithContentDescription(desc, substring = true).performTouchInput { click() }
            rule.waitForIdle()
        }

        // 已选 Alpha：取消后还能再次选中
        tap("Alpha Style，已选择")
        waitText("已选 0 个 LoRA", 4000)
        tap("Alpha Style，未选择")
        waitText("已选 1 个 LoRA", 4000)

        // 未选 Beta：选中后能取消，重复点按不会重复计数
        tap("Beta Long Name For Width Test，未选择")
        waitText("已选 2 个 LoRA", 4000)
        tap("Beta Long Name For Width Test，已选择")
        waitText("已选 1 个 LoRA", 4000)
        tap("Beta Long Name For Width Test，未选择")
        waitText("已选 2 个 LoRA", 4000)

        rule.onNodeWithText("保存更改（2）").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitUntil(5000) { rule.runOnUiThread { st.loraCombos.single().members == listOf("content://lora/a", "content://lora/b") } }
    }
}
