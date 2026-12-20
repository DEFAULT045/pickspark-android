package com.pickspark.app.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import kotlin.math.PI
import kotlin.math.abs

/**
 * 动效 token（依据 emilkowalski/skills 的 animate / apple-design 规范，并参考 olbyine-music 的物理动画工具）
 *  - 进场/出场用强 ease-out：cubic-bezier(0.23, 1, 0.32, 1)
 *  - 屏幕上的位移/变形用强 ease-in-out：cubic-bezier(0.77, 0, 0.175, 1)
 *  - 抽屉/底部弹层曲线：cubic-bezier(0.32, 0.72, 0, 1)
 *  - UI 过渡 ≤ 300ms；弹层/抽屉/拖拽松手允许更长并交给弹簧
 *  - 默认临界阻尼（无过冲）；只有手势松手 / 按下回弹才给一点 bounce
 *  - 起始缩放绝不用 0：0.9–0.97 + 透明度
 */
object PsMotion {
    val EaseOut = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)
    val EaseInOut = CubicBezierEasing(0.77f, 0f, 0.175f, 1f)
    val DrawerEase = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

    const val PRESS_MS = 110
    const val FAST_MS = 160
    const val BASE_MS = 220
    const val ENTER_MS = 280

    /** 位置/尺寸变化：临界阻尼，稍快（≈ Apple response 0.30s） */
    fun <T> snappy(): SpringSpec<T> = spring(dampingRatio = 1f, stiffness = 440f)

    /** 按下/小件反馈：更快收住 */
    fun <T> responsive(): SpringSpec<T> = spring(dampingRatio = 1f, stiffness = 640f)

    /** 底部弹层：带一点点过冲但不弹跳，像真实的材质落位（damping 0.86） */
    fun <T> sheet(): SpringSpec<T> = spring(dampingRatio = 0.86f, stiffness = 330f)

    /** 手势松手 / 选中弹跳：允许 0.1–0.3 的 bounce */
    fun <T> bouncy(): SpringSpec<T> = spring(dampingRatio = 0.62f, stiffness = 420f)

    /** 按压回弹：瞬间压下、回弹一点 */
    fun <T> press(): SpringSpec<T> = spring(dampingRatio = 0.52f, stiffness = 900f)

    /** 以 iOS 的 response（响应时长，秒）+ dampingRatio 描述弹簧：stiffness = (2π/response)² */
    fun <T> appleSpring(response: Float, damping: Float = 1f, visibilityThreshold: T? = null): SpringSpec<T> {
        val omega = 2f * PI.toFloat() / response
        return spring(dampingRatio = damping, stiffness = omega * omega, visibilityThreshold = visibilityThreshold)
    }
}

/** 以 iOS 的 response（响应时长，秒）+ dampingRatio 描述弹簧：stiffness = (2π/response)² */
fun <T> appleSpring(response: Float, damping: Float = 1f, visibilityThreshold: T? = null): SpringSpec<T> {
    val omega = 2f * PI.toFloat() / response
    return spring(dampingRatio = damping, stiffness = omega * omega, visibilityThreshold = visibilityThreshold)
}

/** 惯性投影：松手时按速度预测还会滑行多远（is *iOS* 的 decelerationRate 公式） */
fun projectFling(velocityPerSecond: Float, decelerationRate: Float = 0.998f): Float =
    velocityPerSecond / 1000f * decelerationRate / (1f - decelerationRate)

/** iOS 橡皮筋：越拖越沉，永远不会真的拖出边界 */
fun rubberband(overshoot: Float, dimension: Float, constant: Float = 0.55f): Float {
    if (dimension <= 0f) return 0f
    return overshoot * dimension * constant / (dimension + constant * abs(overshoot))
}

/** 橡皮筋当前位置的导数：用于把越界拖动的速度换算成回弹初速度 */
fun rubberbandSlope(overshoot: Float, dimension: Float, constant: Float = 0.55f): Float {
    if (dimension <= 0f) return 0f
    val d = dimension + constant * abs(overshoot)
    return dimension * dimension * constant / (d * d)
}

fun rubberbandClamp(value: Float, min: Float, max: Float, dimension: Float): Float = when {
    value < min -> min + rubberband(value - min, dimension)
    value > max -> max + rubberband(value - max, dimension)
    else -> value
}

/** 按压视觉最短停留：快速轻点也能看到一次完整反馈 */
const val MIN_PRESS_MS = 90L

/** 系统开启「移除动画 / 动画时长缩放 0」时为 true：保留淡入淡出，去掉位移与缩放 */
val LocalReduceMotion = staticCompositionLocalOf { false }

/** 为 true 时这块界面被弹层等其它界面盖住：循环动效停在当前帧，露出后继续，不重新开始 */
val LocalMotionPaused = compositionLocalOf { false }

/** 轻触觉反馈（无权限要求，失败时静默忽略；测试环境无操作） */
object PsHaptics {
    fun tick(view: View) {
        runCatching { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
    }

    fun click(view: View) {
        runCatching { view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY) }
    }

    fun confirm(view: View) {
        runCatching {
            if (Build.VERSION.SDK_INT >= 30) view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
            else view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        }
    }
}
