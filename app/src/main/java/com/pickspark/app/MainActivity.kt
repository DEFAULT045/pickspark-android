package com.pickspark.app

import android.Manifest
import android.animation.ValueAnimator
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.pickspark.app.ui.LocalReduceMotion
import com.pickspark.app.ui.PickSparkRoot
import com.pickspark.app.ui.resolvePs
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private val state: AppState by lazy { (application as PickSparkApp).state }
    private val askNotify = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) {
            state.toast("未开启通知权限，可在系统设置里允许通知", 2400)
        } else {
            state.syncDailyNotify()
        }
    }

    private fun reduceMotion(): Boolean =
        if (Build.VERSION.SDK_INT >= 26) !ValueAnimator.areAnimatorsEnabled() else false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        state.boot()
        setContent {
            val ps = resolvePs(state.settings, state.autoDark)
            val reduce = remember { reduceMotion() }
            SideEffect {
                val c = WindowInsetsControllerCompat(window, window.decorView)
                c.isAppearanceLightStatusBars = !ps.dark
                c.isAppearanceLightNavigationBars = !ps.dark
            }
            // 界面稳定存活 3 秒才清掉启动保护计数；若启动即崩，下次启动会进入安全模式
            LaunchedEffect(Unit) {
                delay(3000)
                CrashLog.resetBootCount(application)
            }
            LaunchedEffect(state.ready) {
                if (state.ready) {
                    state.syncDailyNotify()
                    if (state.settings.dailyNotify && Build.VERSION.SDK_INT >= 33 &&
                        ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) {
                        askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }
            BackHandler(enabled = state.sheet != null) { state.sheet = null }
            CompositionLocalProvider(LocalReduceMotion provides reduce) {
                PickSparkRoot(state)
            }
        }
    }
}
