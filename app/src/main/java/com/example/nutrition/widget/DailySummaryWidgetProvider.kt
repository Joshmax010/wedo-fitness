package com.example.nutrition.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.nutrition.MainActivity
import com.example.nutrition.NutritionApp
import com.example.nutrition.R
import com.example.nutrition.domain.constants.NutrientConstants
import com.example.nutrition.domain.usecase.Calculator
import com.example.nutrition.domain.usecase.DateUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 桌面 4×2 极简每日总览小组件
 * 展示今日剩余/超出热量、总进度条、三大营养素与「+ 记一餐」直达按钮。
 */
class DailySummaryWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        if (appWidgetIds.isEmpty()) return
        val pending = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                updateWidgets(appContext, appWidgetManager, appWidgetIds)
            } finally {
                pending.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, DailySummaryWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                val pending = goAsync()
                val appContext = context.applicationContext
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    try {
                        updateWidgets(appContext, manager, ids)
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
    }

    private suspend fun updateWidgets(
        context: Context,
        manager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val today = DateUtils.today()
        val repo = (context.applicationContext as? NutritionApp)?.repository
        val targets = try {
            repo?.getTargets()?.first() ?: NutrientConstants.getDefaultTargets()
        } catch (_: Exception) {
            NutrientConstants.getDefaultTargets()
        }
        val day = try {
            repo?.getDayRecords(today)?.first()
        } catch (_: Exception) {
            null
        }
        val agg = day?.let { Calculator.aggregateDay(it) }
        val consumed = agg?.calories ?: 0
        val targetCal = targets.calories.roundToInt().coerceAtLeast(1)
        val diff = consumed - targetCal
        val progress = ((consumed.toDouble() / targetCal) * 100.0).roundToInt().coerceIn(0, 100)

        val protein = agg?.protein ?: 0.0
        val fat = agg?.fat ?: 0.0
        val carbs = agg?.carbs ?: 0.0

        val openHomeIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openHomePending = PendingIntent.getActivity(
            context,
            REQ_OPEN_HOME,
            openHomeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val openRecordIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TAB, TAB_RECORD)
        }
        val openRecordPending = PendingIntent.getActivity(
            context,
            REQ_OPEN_RECORD,
            openRecordIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val calValueText = if (diff == 0) "0" else abs(diff).toString()
        val calSubtitleText = when {
            diff > 0 -> "kcal 超出"
            diff < 0 -> "kcal 剩余"
            else -> "已达今日目标"
        }

        val pText = "蛋白 ${formatOne(protein)}/${formatOne(targets.protein)}g"
        val fText = "脂肪 ${formatOne(fat)}/${formatOne(targets.fat)}g"
        val cText = "碳水 ${formatOne(carbs)}/${formatOne(targets.carbs)}g"

        for (id in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_daily_summary).apply {
                setTextViewText(R.id.widget_date, today.substring(5).replace('-', '/'))
                setTextViewText(R.id.widget_calories_value, calValueText)
                setTextViewText(R.id.widget_calories_subtitle, calSubtitleText)
                setTextViewText(R.id.widget_consumed_label, "已摄 $consumed / $targetCal")
                setProgressBar(R.id.widget_progress, 100, progress, false)
                setTextViewText(R.id.widget_protein, pText)
                setTextViewText(R.id.widget_fat, fText)
                setTextViewText(R.id.widget_carbs, cText)
                setOnClickPendingIntent(R.id.widget_root, openHomePending)
                setOnClickPendingIntent(R.id.widget_cta_record, openRecordPending)
            }
            manager.updateAppWidget(id, views)
        }
    }

    private fun formatOne(value: Double): String {
        if (!value.isFinite()) return "0"
        val rounded = (value * 10).roundToInt() / 10.0
        return if (rounded % 1.0 == 0.0) rounded.toInt().toString()
        else String.format(java.util.Locale.US, "%.1f", rounded)
    }

    companion object {
        const val EXTRA_OPEN_TAB = "extra_open_tab"
        const val TAB_RECORD = "record"
        const val TAB_WEEKLY = "weekly"
        private const val ACTION_REFRESH = "com.example.nutrition.widget.ACTION_REFRESH"
        private const val REQ_OPEN_HOME = 4101
        private const val REQ_OPEN_RECORD = 4102

        fun requestRefresh(context: Context) {
            try {
                val appContext = context.applicationContext
                val manager = AppWidgetManager.getInstance(appContext)
                val component = ComponentName(appContext, DailySummaryWidgetProvider::class.java)
                val ids = manager.getAppWidgetIds(component)
                if (ids.isEmpty()) return
                val intent = Intent(appContext, DailySummaryWidgetProvider::class.java).apply {
                    action = ACTION_REFRESH
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                appContext.sendBroadcast(intent)
            } catch (_: Exception) {
                // 小组件刷新失败不影响主流程
            }
        }
    }
}
