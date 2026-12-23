package com.example.nutrition.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.content.edit
import java.time.DayOfWeek
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

/**
 * 纯函数时间计算器 —— 方便单元测试
 */
object ReminderTimeHelper {
    fun computeNextDailyTriggerMillis(
        now: ZonedDateTime,
        hour: Int = 21,
        minute: Int = 0
    ): Long {
        var candidate = now.withHour(hour).withMinute(minute).withSecond(0).withNano(0)
        if (!candidate.isAfter(now)) {
            candidate = candidate.plusDays(1)
        }
        return candidate.toInstant().toEpochMilli()
    }

    fun computeNextWeeklyTriggerMillis(
        now: ZonedDateTime,
        dayOfWeek: DayOfWeek = DayOfWeek.SUNDAY,
        hour: Int = 21,
        minute: Int = 0
    ): Long {
        var candidate = now
            .with(TemporalAdjusters.nextOrSame(dayOfWeek))
            .withHour(hour)
            .withMinute(minute)
            .withSecond(0)
            .withNano(0)
        if (!candidate.isAfter(now)) {
            candidate = candidate.plusWeeks(1)
        }
        return candidate.toInstant().toEpochMilli()
    }
}

/**
 * 纯本地定时提醒调度器（防断签提醒 + 周报提醒，默认全部关闭）
 */
object ReminderScheduler {
    private const val PREFS_NAME = "app_reminders"
    private const val KEY_DAILY_STREAK = "daily_streak_enabled"
    private const val KEY_WEEKLY_REPORT = "weekly_report_enabled"

    private const val REQ_DAILY_STREAK = 5101
    private const val REQ_WEEKLY_REPORT = 5102

    const val ACTION_DAILY_STREAK = "com.example.nutrition.reminder.ACTION_DAILY_STREAK"
    const val ACTION_WEEKLY_REPORT = "com.example.nutrition.reminder.ACTION_WEEKLY_REPORT"

    fun isDailyStreakEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_DAILY_STREAK, false)

    fun isWeeklyReportEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_WEEKLY_REPORT, false)

    fun setDailyStreakEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit { putBoolean(KEY_DAILY_STREAK, enabled) }
        if (enabled) scheduleDailyStreak(context) else cancelDailyStreak(context)
    }

    fun setWeeklyReportEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit { putBoolean(KEY_WEEKLY_REPORT, enabled) }
        if (enabled) scheduleWeeklyReport(context) else cancelWeeklyReport(context)
    }

    fun rescheduleAllEnabled(context: Context) {
        if (isDailyStreakEnabled(context)) scheduleDailyStreak(context)
        if (isWeeklyReportEnabled(context)) scheduleWeeklyReport(context)
    }

    fun scheduleDailyStreak(context: Context) {
        val triggerAt = ReminderTimeHelper.computeNextDailyTriggerMillis(ZonedDateTime.now())
        scheduleAlarm(context, ACTION_DAILY_STREAK, REQ_DAILY_STREAK, triggerAt)
    }

    fun scheduleWeeklyReport(context: Context) {
        val triggerAt = ReminderTimeHelper.computeNextWeeklyTriggerMillis(ZonedDateTime.now())
        scheduleAlarm(context, ACTION_WEEKLY_REPORT, REQ_WEEKLY_REPORT, triggerAt)
    }

    private fun cancelDailyStreak(context: Context) {
        cancelAlarm(context, ACTION_DAILY_STREAK, REQ_DAILY_STREAK)
    }

    private fun cancelWeeklyReport(context: Context) {
        cancelAlarm(context, ACTION_WEEKLY_REPORT, REQ_WEEKLY_REPORT)
    }

    private fun scheduleAlarm(context: Context, action: String, reqCode: Int, triggerAtMillis: Long) {
        try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val pi = buildPendingIntent(context, action, reqCode)
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        } catch (_: Exception) {
            // 调度失败不影响主流程
        }
    }

    private fun cancelAlarm(context: Context, action: String, reqCode: Int) {
        try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            alarmManager.cancel(buildPendingIntent(context, action, reqCode))
        } catch (_: Exception) {
            // 忽略取消异常
        }
    }

    private fun buildPendingIntent(context: Context, action: String, reqCode: Int): PendingIntent {
        val intent = Intent(context.applicationContext, ReminderReceiver::class.java).apply {
            this.action = action
        }
        return PendingIntent.getBroadcast(
            context.applicationContext,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
