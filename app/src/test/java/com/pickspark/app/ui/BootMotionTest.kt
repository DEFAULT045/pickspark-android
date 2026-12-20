package com.pickspark.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class BootMotionTest {
    @Test
    fun hopStartsAndEndsAtRest() {
        val start = bootHopPose(0f)
        val end = bootHopPose(1f)
        assertEquals(0f, start.yDp, 0.001f)
        assertEquals(1f, start.sx, 0.001f)
        assertEquals(1f, start.sy, 0.001f)
        assertEquals(0f, start.rot, 0.001f)
        assertEquals(0f, end.yDp, 0.1f)
        assertEquals(1f, end.sx, 0.01f)
        assertEquals(1f, end.sy, 0.01f)
        assertEquals(0f, end.rot, 0.05f)
    }

    @Test
    fun hopHasPlayfulLiftAndSquash() {
        var minY = 0f
        var maxTilt = 0f
        var maxSquash = 0f
        var maxStretch = 0f
        for (i in 1 until 100) {
            val p = bootHopPose(i / 100f)
            minY = minOf(minY, p.yDp)
            maxTilt = maxOf(maxTilt, abs(p.rot))
            maxSquash = maxOf(maxSquash, 1f - p.sy)
            maxStretch = maxOf(maxStretch, p.sy - 1f)
        }
        // 跳起高度、前倾角度、压扁与拉伸都在「小跳」范围内
        assertTrue(minY < -5f && minY > -9f)
        assertTrue(maxTilt in 4f..12f)
        assertTrue(maxSquash in 0.05f..0.15f)
        assertTrue(maxStretch in 0.03f..0.12f)
    }

    @Test
    fun hopPoseIsContinuousAcrossPhases() {
        // 相邻采样点不出现跳变（段与段之间都连续过渡）
        var prev = bootHopPose(0f)
        for (i in 1..1000) {
            val cur = bootHopPose(i / 1000f)
            assertTrue(abs(cur.yDp - prev.yDp) < 0.4f)
            assertTrue(abs(cur.sy - prev.sy) < 0.02f)
            assertTrue(abs(cur.rot - prev.rot) < 0.4f)
            prev = cur
        }
    }

    @Test
    fun shakeIsSubtleAndFinishesWithinWindow() {
        var maxTilt = 0f
        var maxLift = 0f
        for (i in 0..100) {
            val p = bootShakePose(i / 100f)
            maxTilt = maxOf(maxTilt, abs(p.rot))
            maxLift = maxOf(maxLift, abs(p.yDp))
        }
        // 微微震动：角度不超过 2.5°，位移不超过 1.5dp
        assertTrue(maxTilt in 0.5f..2.5f)
        assertTrue(maxLift in 0.2f..1.5f)
        val s0 = bootShakePose(0f)
        val s1 = bootShakePose(1f)
        assertEquals(1f, s0.sx, 0.001f)
        assertEquals(1f, s1.sx, 0.001f)
        assertEquals(1f, s1.sy, 0.001f)
        assertEquals(0f, s1.rot, 0.001f)
        // 8 个其余字母依次起震，最后一个也在 0.3s 收尾窗口内结束
        val lastEnd = 7 * BOOT_SHAKE_STAGGER + BOOT_SHAKE_DUR
        assertTrue(lastEnd <= BOOT_FINISH_DUR)
        assertTrue(BOOT_FINISH_DUR * 2f in 0.25f..0.35f)
    }
}
