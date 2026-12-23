package com.example.nutrition.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.nutrition.MainActivity
import com.example.nutrition.NutritionApp
import com.example.nutrition.R
import com.example.nutrition.domain.usecase.DateUtils
import com.example.nutrition.widget.DailySummaryWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 本地定时提醒接收器 —— 防断签提醒（仅当日未录时通知）与周报提醒
 */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        when (intent.action) {
            ReminderScheduler.ACTION_DAILY_STREAK -> {
                if (!ReminderScheduler.isDailyStreakEnabled(appContext)) return
                val pending = goAsync()
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    try {
                        val today = DateUtils.today()
                        val repo = (appContext as? NutritionApp)?.repository
                        val isEmpty = try {
                            repo?.getDayRecords(today)?.first()?.isEmpty() ?: true
                        } catch (_: Exception) {
                            false
                        }
                        if (isEmpty) {
                            postReminder(
                                context = appContext,
                                notificationId = NOTIF_DAILY_STREAK,
                                title = "今天还没记录饮食哦",
                                text = "花 5 秒记一笔，保持你的连续打卡节奏。",
                                targetTab = DailySummaryWidgetProvider.TAB_RECORD
                            )
                        }
                    } finally {
                        ReminderScheduler.scheduleDailyStreak(appContext)
                        pending.finish()
                    }
                }
            }

            ReminderScheduler.ACTION_WEEKLY_REPORT -> {
                if (!ReminderScheduler.isWeeklyReportEnabled(appContext)) return
                postReminder(
                    context = appContext,
                    notificationId = NOTIF_WEEKLY_REPORT,
                    title = "本周趋势报告已就绪",
                    text = "看看这周达标了几天，也可以生成分享图打卡。",
                    targetTab = DailySummaryWidgetProvider.TAB_WEEKLY
                )
                ReminderScheduler.scheduleWeeklyReport(appContext)
            }
        }
    }

    private fun postReminder(
        context: Context,
        notificationId: Int,
        title: String,
        text: String,
        targetTab: String
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        try {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "防断签与周报生成温和提醒"
            }
            manager.createNotificationChannel(channel)

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(DailySummaryWidgetProvider.EXTRA_OPEN_TAB, targetTab)
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                notificationId,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .build()

            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (_: SecurityException) {
            // 权限撤销时静默跳过
        } catch (_: Exception) {
            // 忽略异常
        }
    }

    companion object {
        private const val CHANNEL_ID = "wedo_reminders"
        private const val CHANNEL_NAME = "打卡与周报提醒"
        private const val NOTIF_DAILY_STREAK = 3101
        private const val NOTIF_WEEKLY_REPORT = 3102
    }
}
