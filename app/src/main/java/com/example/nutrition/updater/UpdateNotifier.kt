package com.example.nutrition.updater

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import com.example.nutrition.MainActivity
import com.example.nutrition.R

/**
 * 新版本系统通知工具 —— 仅在已授予通知权限时静默推送，同一版本仅提醒一次
 */
object UpdateNotifier {
    const val EXTRA_OPEN_UPDATE_SHEET = "extra_open_update_sheet"
    private const val CHANNEL_ID = "wedo_updates"
    private const val CHANNEL_NAME = "版本更新通知"
    private const val NOTIFICATION_ID = 2026
    private const val KEY_NOTIFIED_VERSION = "notified_version_name"

    fun notifyNewVersionIfAllowed(context: Context, info: VersionInfo) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(UpdateManager.PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getString(KEY_NOTIFIED_VERSION, "") == info.versionName) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        try {
            val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "当检测到 WeDo健康 新版本时发送一次提醒"
            }
            manager.createNotificationChannel(channel)

            val launchIntent = Intent(appContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_UPDATE_SHEET, true)
            }
            val pendingIntent = PendingIntent.getActivity(
                appContext,
                NOTIFICATION_ID,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val contentText = info.changelog
                .lineSequence()
                .map { it.trim().removePrefix("-").trim() }
                .firstOrNull { it.isNotBlank() }
                ?: "点击打开应用内下载更新"

            val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("WeDo健康 发现新版本 v${info.versionName}")
                .setContentText(contentText)
                .setStyle(NotificationCompat.BigTextStyle().bigText(contentText))
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .build()

            NotificationManagerCompat.from(appContext).notify(NOTIFICATION_ID, notification)
            prefs.edit { putString(KEY_NOTIFIED_VERSION, info.versionName) }
        } catch (_: SecurityException) {
            // 权限撤销时静默跳过
        } catch (_: Exception) {
            // 通知失败不影响启动主流程
        }
    }
}
