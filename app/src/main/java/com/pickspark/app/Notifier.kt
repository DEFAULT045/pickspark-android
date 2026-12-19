package com.pickspark.app

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import java.util.Calendar

/** 每日一图本地定时通知（AlarmManager + NotificationManager） */
object Notifier {
    const val CHANNEL_ID = "daily"
    const val ACTION_DAILY = "com.pickspark.app.DAILY_ALARM"
    private const val REQ_CODE = 1201

    private fun alarmIntent(app: Context): PendingIntent {
        val intent = Intent(app, DailyAlarmReceiver::class.java).setAction(ACTION_DAILY)
        return PendingIntent.getBroadcast(app, REQ_CODE, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    fun schedule(app: Application, hour: Int, minute: Int) {
        try {
            val am = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
            }
            am.setInexactRepeating(AlarmManager.RTC_WAKEUP, cal.timeInMillis, AlarmManager.INTERVAL_DAY, alarmIntent(app))
        } catch (e: Exception) { /* ignore */ }
    }

    fun cancel(app: Application) {
        try {
            val am = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.cancel(alarmIntent(app))
        } catch (e: Exception) { /* ignore */ }
    }

    fun showNow(context: Context) {
        try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= 26) {
                nm.createNotificationChannel(NotificationChannel(CHANNEL_ID, "每日一图提醒", NotificationManager.IMPORTANCE_DEFAULT))
            }
            if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
            val intent = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            val pi = PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val n = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("PickSpark · 每日一图")
                .setContentText("今日的 Civitai 图片已更新，点开看看提示词")
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build()
            nm.notify(REQ_CODE, n)
        } catch (e: Exception) { /* ignore */ }
    }
}

class DailyAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        Notifier.showNow(context)
    }
}
