package com.pickspark.app

import android.app.Application
import android.content.Context
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 崩溃兜底：
 *  1) 未捕获异常写入 filesDir/crash_last.txt，下次启动可在「关于」里查看并复制，方便反馈；
 *  2) 启动计数 "pw_boot_guard"：进程启动 +1，界面稳定 3 秒后清零。
 *     若连续两次启动都没能稳定存活（典型如启动即崩的循环），下一次启动进入安全模式：
 *     记录上次崩溃堆栈，便于在「关于 → 上次异常日志」里定位问题。
 */
object CrashLog {
    private const val FILE_NAME = "crash_last.txt"
    private const val GUARD_KEY = "pw_boot_guard"
    private const val MAX_LEN = 12_000

    fun install(app: Application) {
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try {
                val sw = StringWriter()
                e.printStackTrace(PrintWriter(sw))
                val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
                val head = "PickSpark v$APP_VERSION\n设备: ${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\n" +
                    "时间: $time\n线程: ${t.name}\n\n"
                write(app, (head + sw.toString()).takeLast(MAX_LEN))
            } catch (_: Throwable) {
            }
            if (prev != null) prev.uncaughtException(t, e) else android.os.Process.killProcess(android.os.Process.myPid())
        }
    }

    private fun crashFile(app: Context): File = File(app.filesDir, FILE_NAME)

    private fun write(app: Context, text: String) {
        try {
            val f = crashFile(app)
            val tmp = File(app.filesDir, "$FILE_NAME.tmp")
            tmp.writeText(text)
            if (f.exists()) f.delete()
            if (!tmp.renameTo(f)) {
                tmp.copyTo(f, overwrite = true)
                tmp.delete()
            }
        } catch (_: Throwable) {
        }
    }

    fun read(app: Context): String = try {
        val f = crashFile(app)
        if (f.exists()) f.readText() else ""
    } catch (_: Throwable) {
        ""
    }

    fun clear(app: Context) {
        try {
            crashFile(app).delete()
        } catch (_: Throwable) {
        }
    }

    /** 进程启动计数 +1，返回当前计数（同步写入，避免还没落盘就被下一轮启动读到旧值） */
    fun bumpBootCount(app: Context): Int {
        return try {
            val p = app.getSharedPreferences("pickspark", Context.MODE_PRIVATE)
            val n = p.getInt(GUARD_KEY, 0) + 1
            p.edit().putInt(GUARD_KEY, n).commit()
            n
        } catch (_: Throwable) {
            0
        }
    }

    fun resetBootCount(app: Context) {
        try {
            app.getSharedPreferences("pickspark", Context.MODE_PRIVATE).edit().putInt(GUARD_KEY, 0).apply()
        } catch (_: Throwable) {
        }
    }
}
