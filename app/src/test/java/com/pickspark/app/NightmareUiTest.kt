package com.pickspark.app

import android.content.ClipboardManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import com.pickspark.app.core.GenRes
import com.pickspark.app.core.ResultRec
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
class NightmareUiTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun state(): AppState = (rule.activity.application as PickSparkApp).state

    private fun waitText(text: String, ms: Long = 15000) {
        rule.waitUntil(ms) { rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun clipboardText(): String = rule.runOnUiThread {
        val cm = rule.activity.getSystemService(ClipboardManager::class.java)
        cm.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
    }

    private fun seedWaiResult(st: AppState) {
        st.updateSettings(st.settings.copy(models = listOf("wai")))
        st.result = ResultRec(
            GenRes(wai = "1girl, smile", neg = "bad hands", note = "本地生成"),
            onlyMoss = false,
            ts = 1_700_000_000_000L,
        )
        st.resultFilter = "all"
        st.tab = "results"
    }

    @Test
    fun resultBlockCopiesPromptAndOpensNightmare() {
        waitText("词库")
        val st = state()
        val opened = AtomicInteger(0)
        rule.runOnUiThread {
            if (st.sheet is Sheet.PrefModels) st.sheet = null
            seedWaiResult(st)
            st.nightmareOpenOverride = { opened.incrementAndGet(); true }
        }
        waitText("复制并打开 Nightmare", 8000)

        // 正向区块：复制正向提示词并跳转
        rule.onNodeWithTag("send_nightmare_wai").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertEquals("1girl, smile", clipboardText())
        assertEquals(1, opened.get())

        // 负向区块：复制负向提示词并再次跳转
        rule.onNodeWithTag("send_nightmare_neg").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertEquals("bad hands", clipboardText())
        assertEquals(2, opened.get())

        rule.runOnUiThread { st.nightmareOpenOverride = null }
        rule.waitForIdle()
    }

    @Test
    fun emptyNegativeBlockFallsBackToPositivePrompt() {
        waitText("词库")
        val st = state()
        rule.runOnUiThread {
            if (st.sheet is Sheet.PrefModels) st.sheet = null
            seedWaiResult(st)
            st.result = ResultRec(
                GenRes(wai = "1girl, smile", neg = "", note = "本地生成"),
                onlyMoss = false,
                ts = 1_700_000_000_000L,
            )
            st.nightmareOpenOverride = { true }
        }
        waitText("复制并打开 Nightmare", 8000)
        rule.onNodeWithTag("send_nightmare_neg").performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertEquals("1girl, smile", clipboardText())
        rule.runOnUiThread { st.nightmareOpenOverride = null }
        rule.waitForIdle()
    }
}
