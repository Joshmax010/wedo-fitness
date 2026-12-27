package com.example.nutrition.ui.share

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import androidx.core.graphics.toColorInt
import com.example.nutrition.R
import com.example.nutrition.domain.usecase.Calculator
import com.example.nutrition.viewmodel.WeeklyViewModel
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 周报分享卡片样式
 */
enum class ShareCardStyle(val label: String) {
    APPLE_LIGHT("极简白卡"),
    FOREST_POSTER("森林海报"),
    DARK_MINIMAL("暗夜极简")
}

/**
 * 周报分享卡片渲染数据（全部来自 WeeklyViewModel.UiState）
 */
data class WeeklyShareData(
    val weekRange: String,
    val weekOfYear: Int,
    val avgCalories: Int,
    val targetCalories: Double,
    val avgProtein: Double,
    val achievementDays: Int,
    val totalGap: Double,
    val caloriePoints: List<WeeklyViewModel.CaloriePoint>,
    val nutrientRates: List<WeeklyViewModel.NutrientRateRow>,
    val insights: Calculator.WeeklyInsights
)

/**
 * 周报分享图片离屏渲染器（1080 × 1920 高清 PNG，无额外三方依赖）
 */
object WeeklyShareCardRenderer {

    private const val LOGICAL_W = 360f
    private const val LOGICAL_H = 640f
    private const val SCALE = 3f
    const val OUTPUT_WIDTH = (LOGICAL_W * SCALE).toInt()
    const val OUTPUT_HEIGHT = (LOGICAL_H * SCALE).toInt()

    private val SHORT_DAYS = listOf("一", "二", "三", "四", "五", "六", "日")
    private val TYPE_BOLD = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    private val TYPE_MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    private val TYPE_REGULAR = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)

    fun render(context: Context, data: WeeklyShareData, style: ShareCardStyle): Bitmap {
        val bitmap = createBitmap(OUTPUT_WIDTH, OUTPUT_HEIGHT)
        val canvas = Canvas(bitmap)
        canvas.scale(SCALE, SCALE)

        val emblem = loadEmblem(context)
        try {
            when (style) {
                ShareCardStyle.APPLE_LIGHT -> drawCardPoster(canvas, data, emblem, dark = false)
                ShareCardStyle.DARK_MINIMAL -> drawCardPoster(canvas, data, emblem, dark = true)
                ShareCardStyle.FOREST_POSTER -> drawForestPoster(canvas, data, emblem)
            }
        } finally {
            emblem?.recycle()
        }
        return bitmap
    }

    // ==================== 方案 A & C：极简白卡 / 暗夜极简 ====================

    private fun drawCardPoster(
        canvas: Canvas,
        data: WeeklyShareData,
        emblem: Bitmap?,
        dark: Boolean
    ) {
        val bgOuter = if (dark) "#111113".toColorInt() else "#F4F5F7".toColorInt()
        val cardBorder = if (dark) "#2B2D34".toColorInt() else "#E9EBEF".toColorInt()
        val inkPrimary = if (dark) "#F2F3F5".toColorInt() else "#1A1C1E".toColorInt()
        val inkSecondary = if (dark) "#9DA0A8".toColorInt() else "#6E737B".toColorInt()
        val inkMuted = if (dark) "#808590".toColorInt() else "#8A8F98".toColorInt()
        val accent = if (dark) "#8FD69A".toColorInt() else "#3D7A45".toColorInt()
        val accentDeep = if (dark) "#A6E3B0".toColorInt() else "#2E6936".toColorInt()
        val pillBg = if (dark) "#25272E".toColorInt() else "#F4F5F7".toColorInt()
        val pillText = if (dark) "#B9BDC6".toColorInt() else "#5A5F66".toColorInt()
        val greenPillBg = if (dark) Color.argb(38, 143, 214, 154) else "#EAF4EC".toColorInt()
        val greenPillBorder = if (dark) Color.argb(72, 143, 214, 154) else Color.TRANSPARENT
        val chartBg = if (dark) "#131418".toColorInt() else "#FAFBFD".toColorInt()
        val chartBorder = if (dark) "#262830".toColorInt() else "#EEF0F3".toColorInt()
        val gridColor = if (dark) "#262830".toColorInt() else "#EBEEF2".toColorInt()
        val divider = if (dark) "#262830".toColorInt() else "#F0F2F5".toColorInt()
        val trackBg = if (dark) "#272930".toColorInt() else "#F1F3F5".toColorInt()
        val targetColor = if (dark) "#6F9A76".toColorInt() else "#7A9E7F".toColorInt()
        val dotBg = if (dark) "#18191D".toColorInt() else Color.WHITE
        val areaTopAlpha = if (dark) 62 else 46

        canvas.drawColor(bgOuter)

        // 外层卡片
        val cardRect = RectF(16f, 18f, LOGICAL_W - 16f, LOGICAL_H - 18f)
        if (!dark) {
            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                setShadowLayer(18f, 0f, 6f, Color.argb(18, 26, 28, 30))
            }
            canvas.drawRoundRect(cardRect, 26f, 26f, shadowPaint)
        }
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = if (dark) {
                LinearGradient(
                    0f, cardRect.top, 0f, cardRect.bottom,
                    intArrayOf("#1E231F".toColorInt(), "#1A1B1F".toColorInt(), "#18191D".toColorInt()),
                    floatArrayOf(0f, 0.28f, 1f),
                    Shader.TileMode.CLAMP
                )
            } else {
                null
            }
            color = Color.WHITE
        }
        canvas.drawRoundRect(cardRect, 26f, 26f, cardPaint)
        drawStrokeRect(canvas, cardRect, 26f, cardBorder, 1f)

        val left = cardRect.left + 20f
        val right = cardRect.right - 20f

        // 顶部品牌栏
        drawCircularEmblem(canvas, emblem, left + 12f, 52f, 12f, if (dark) "#39403A".toColorInt() else "#E5E7EB".toColorInt())
        val brandPaint = textPaint(15.5f, inkPrimary, TYPE_BOLD)
        canvas.drawText("WeDo", left + 31f, centerBaseline(52f, brandPaint), brandPaint)
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (dark) "#4E535C".toColorInt() else "#C4C8CE".toColorInt() }
        val wedoWidth = brandPaint.measureText("WeDo")
        canvas.drawCircle(left + 31f + wedoWidth + 7f, 52f, 1.5f, dotPaint)
        val subBrandPaint = textPaint(12f, inkSecondary, TYPE_MEDIUM)
        canvas.drawText("营养周报", left + 31f + wedoWidth + 14f, centerBaseline(52f, subBrandPaint), subBrandPaint)

        // 右上角周期胶囊
        val dateText = formatDisplayWeekRange(data.weekRange)
        drawPillRight(canvas, dateText, right, 52f, 10.5f, pillText, pillBg, if (dark) "#32353E".toColorInt() else Color.TRANSPARENT, 9f, 22f)

        // Hero 主指标
        val weekPrefix = if (data.weekOfYear > 0) "第 ${data.weekOfYear} 周 · " else ""
        val heroLabel = textPaint(11f, inkMuted, TYPE_MEDIUM)
        canvas.drawText("${weekPrefix}日均摄入热量", left, topBaseline(84f, heroLabel), heroLabel)

        val calStr = formatInt(data.avgCalories)
        val heroNum = textPaint(44f, if (dark) Color.WHITE else inkPrimary, TYPE_BOLD, tabular = true).apply {
            letterSpacing = -0.03f
        }
        val heroBase = topBaseline(100f, heroNum)
        canvas.drawText(calStr, left, heroBase, heroNum)
        val calW = heroNum.measureText(calStr)
        val unitPaint = textPaint(14f, inkMuted, TYPE_MEDIUM)
        canvas.drawText("kcal", left + calW + 5f, heroBase, unitPaint)

        // 目标对比副文案
        val targetInt = data.targetCalories.roundToInt()
        val deltaPaint = textPaint(10.8f, inkSecondary, TYPE_REGULAR, tabular = true)
        val targetLineY = topBaseline(156f, deltaPaint)
        if (targetInt > 0) {
            val prefix = "目标 ${formatInt(targetInt)} kcal · 较目标 "
            canvas.drawText(prefix, left, targetLineY, deltaPaint)
            val prefixW = deltaPaint.measureText(prefix)
            val dailyDiff = data.avgCalories - targetInt
            val diffColor = if (dailyDiff <= 0) accent else "#D4953A".toColorInt()
            val diffPaint = textPaint(10.8f, diffColor, TYPE_BOLD, tabular = true)
            canvas.drawText("${formatSignedInt(dailyDiff)} kcal/天", left + prefixW, targetLineY, diffPaint)
        } else {
            canvas.drawText("本周共记录 ${data.insights.recordedDaysInWeek} 天饮食", left, targetLineY, deltaPaint)
        }

        // 右侧成就/连续胶囊
        val heroPillText = if (data.insights.streakDays >= 2) {
            "连续 ${data.insights.streakDays} 天"
        } else {
            "${data.achievementDays}/7 达标"
        }
        drawPillRight(
            canvas = canvas,
            text = heroPillText,
            rightX = right,
            centerY = 128f,
            textSize = 10.5f,
            textColor = accentDeep,
            bgColor = greenPillBg,
            borderColor = greenPillBorder,
            padH = 9.5f,
            height = 24f,
            leadingDotColor = accent
        )

        // 7日热量趋势曲线容器
        val chartRect = RectF(left, 182f, right, 344f)
        val chartFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = chartBg }
        canvas.drawRoundRect(chartRect, 16f, 16f, chartFill)
        drawStrokeRect(canvas, chartRect, 16f, chartBorder, 1f)

        val chartTitlePaint = textPaint(11.5f, if (dark) "#E2E4E9".toColorInt() else "#3A3E45".toColorInt(), TYPE_BOLD)
        canvas.drawText("7 日热量趋势", chartRect.left + 12f, topBaseline(chartRect.top + 11f, chartTitlePaint), chartTitlePaint)
        val chartSubPaint = textPaint(10f, inkMuted, TYPE_REGULAR).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("周一至周日 · kcal", chartRect.right - 12f, topBaseline(chartRect.top + 12f, chartSubPaint), chartSubPaint)

        drawSplineChart(
            canvas = canvas,
            bounds = RectF(chartRect.left + 10f, chartRect.top + 32f, chartRect.right - 10f, chartRect.bottom - 8f),
            points = data.caloriePoints,
            targetCalories = data.targetCalories,
            strokeColor = accent,
            areaTopColor = Color.argb(areaTopAlpha, Color.red(accent), Color.green(accent), Color.blue(accent)),
            gridColor = gridColor,
            targetColor = targetColor,
            labelColor = inkMuted,
            dotBgColor = dotBg,
            calloutColor = inkPrimary,
            glow = dark
        )

        // 三列指标条
        val kpiTop = 360f
        val kpiBottom = 414f
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = divider
            strokeWidth = 1f
        }
        canvas.drawLine(left, kpiTop, right, kpiTop, linePaint)
        canvas.drawLine(left, kpiBottom, right, kpiBottom, linePaint)

        val colW = (right - left) / 3f
        val vLineColor = if (dark) "#2A2D35".toColorInt() else "#ECEEF2".toColorInt()
        val vLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = vLineColor; strokeWidth = 1f }
        canvas.drawLine(left + colW, kpiTop + 13f, left + colW, kpiBottom - 13f, vLinePaint)
        canvas.drawLine(left + colW * 2f, kpiTop + 13f, left + colW * 2f, kpiBottom - 13f, vLinePaint)

        val totalGapInt = if (data.totalGap.isFinite()) data.totalGap.roundToInt() else 0
        drawKpiColumn(
            canvas, left + colW * 0.5f, kpiTop + 12f,
            formatOneDecimal(data.avgProtein), "g", "日均蛋白质",
            inkPrimary, inkMuted
        )
        drawKpiColumn(
            canvas, left + colW * 1.5f, kpiTop + 12f,
            formatSignedInt(totalGapInt), "", "热量缺口 kcal",
            if (totalGapInt <= 0) accent else "#D4953A".toColorInt(), inkMuted
        )
        drawKpiColumn(
            canvas, left + colW * 2.5f, kpiTop + 12f,
            data.achievementDays.toString(), " / 7", "达标天数",
            inkPrimary, inkMuted
        )

        // 可选：环比上周 & 本周体重变化行
        val insightChips = buildList {
            data.insights.comparisonText?.let { add(it) }
            formatWeightChip(data.insights)?.let { add(it) }
        }
        val hasInsights = insightChips.isNotEmpty()
        if (hasInsights) {
            var x = left
            val cy = 434f
            for (chip in insightChips) {
                val w = drawPillLeft(
                    canvas = canvas,
                    text = chip,
                    leftX = x,
                    centerY = cy,
                    textSize = 9.8f,
                    textColor = inkSecondary,
                    bgColor = pillBg,
                    borderColor = if (dark) "#32353E".toColorInt() else Color.TRANSPARENT,
                    padH = 8f,
                    height = 20f
                )
                x += w + 6f
                if (x > right - 40f) break
            }
        }

        // 各营养素日均达标率
        val rateHeaderTop = if (hasInsights) 456f else 432f
        val rateTitlePaint = textPaint(11.5f, if (dark) "#E2E4E9".toColorInt() else "#3A3E45".toColorInt(), TYPE_BOLD)
        canvas.drawText("各营养素日均达标率", left, topBaseline(rateHeaderTop, rateTitlePaint), rateTitlePaint)
        if (data.insights.badgeText.isNotBlank()) {
            val badgePaint = textPaint(9.8f, accent, TYPE_MEDIUM).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText(data.insights.badgeText, right, topBaseline(rateHeaderTop + 1f, badgePaint), badgePaint)
        }

        val barStartY = if (hasInsights) 481f else 460f
        val barRowStep = if (hasInsights) 19.5f else 22.5f
        drawNutrientRateBars(
            canvas = canvas,
            left = left,
            right = right,
            startY = barStartY,
            rowStep = barRowStep,
            rates = data.nutrientRates.take(4),
            trackColor = trackBg,
            fillColor = accent,
            fillOverColor = accentDeep,
            nameColor = if (dark) "#B5B8C0".toColorInt() else "#5F6368".toColorInt(),
            valueColor = inkPrimary,
            valueOverColor = accentDeep
        )

        // 底部纯品牌落款（无二维码）
        val footerDividerY = 564f
        canvas.drawLine(left, footerDividerY, right, footerDividerY, linePaint)
        drawCircularEmblem(canvas, emblem, left + 12f, 588f, 12f, if (dark) "#39403A".toColorInt() else "#E5E7EB".toColorInt())
        val footerBrand = textPaint(12.5f, inkPrimary, TYPE_BOLD)
        canvas.drawText("WeDo", left + 31f, topBaseline(576f, footerBrand), footerBrand)
        val footerBrandW = footerBrand.measureText("WeDo")
        val footerDesc = textPaint(10f, inkSecondary, TYPE_REGULAR)
        canvas.drawText("饮食与营养记录", left + 31f + footerBrandW + 5f, topBaseline(578.5f, footerDesc), footerDesc)
        val footerSub = textPaint(9.5f, inkMuted, TYPE_REGULAR)
        canvas.drawText("本地优先 · 开源免费", left + 31f, topBaseline(593f, footerSub), footerSub)

        drawPillRight(
            canvas = canvas,
            text = "每一餐都算数",
            rightX = right,
            centerY = 588f,
            textSize = 9.8f,
            textColor = accentDeep,
            bgColor = greenPillBg,
            borderColor = greenPillBorder,
            padH = 9f,
            height = 22f
        )
    }

    // ==================== 方案 B：森林绿页眉海报 ====================

    private fun drawForestPoster(
        canvas: Canvas,
        data: WeeklyShareData,
        emblem: Bitmap?
    ) {
        val accent = "#3D7A45".toColorInt()
        val accentDeep = "#2E6936".toColorInt()
        val amber = "#D4953A".toColorInt()
        val inkPrimary = "#1A1C1E".toColorInt()
        val inkSecondary = "#5F6368".toColorInt()
        val inkMuted = "#8A8F98".toColorInt()

        canvas.drawColor(Color.WHITE)

        // 顶部森林绿渐变区域
        val headerH = 190f
        val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, LOGICAL_W, headerH,
                intArrayOf("#27582E".toColorInt(), "#3D7A45".toColorInt(), "#4F9257".toColorInt()),
                floatArrayOf(0f, 0.62f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, LOGICAL_W, headerH, heroPaint)

        // 柔和装饰圆
        val decoPaint1 = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(20, 255, 255, 255) }
        val decoPaint2 = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(13, 255, 255, 255) }
        canvas.drawCircle(LOGICAL_W - 24f, 26f, 76f, decoPaint1)
        canvas.drawCircle(18f, headerH - 6f, 64f, decoPaint2)

        val left = 20f
        val right = LOGICAL_W - 20f

        // 顶栏
        drawCircularEmblem(canvas, emblem, left + 12f, 32f, 12f, Color.argb(215, 255, 255, 255), strokeWidth = 1.4f)
        val topBrand = textPaint(14.5f, Color.WHITE, TYPE_BOLD)
        canvas.drawText("WeDo", left + 31f, centerBaseline(32f, topBrand), topBrand)
        val topSub = textPaint(11.5f, Color.argb(205, 255, 255, 255), TYPE_MEDIUM)
        canvas.drawText("每周营养总结", left + 31f + topBrand.measureText("WeDo") + 7f, centerBaseline(32f, topSub), topSub)
        drawPillRight(
            canvas, formatDisplayWeekRange(data.weekRange), right, 32f,
            10.2f, Color.WHITE, Color.argb(42, 255, 255, 255), Color.TRANSPARENT, 9f, 22f
        )

        // 大成绩文案
        val weekPrefix = if (data.weekOfYear > 0) "第 ${data.weekOfYear} 周打卡成绩" else "本周打卡成绩"
        val subTitle = textPaint(10.8f, Color.argb(210, 255, 255, 255), TYPE_MEDIUM)
        canvas.drawText(weekPrefix, left, topBaseline(64f, subTitle), subTitle)

        val bigText = "${data.achievementDays} / 7"
        val bigPaint = textPaint(44f, Color.WHITE, TYPE_BOLD, tabular = true).apply { letterSpacing = -0.025f }
        val bigBase = topBaseline(80f, bigPaint)
        canvas.drawText(bigText, left, bigBase, bigPaint)
        val unitPaint = textPaint(16f, Color.argb(235, 255, 255, 255), TYPE_BOLD)
        canvas.drawText("天达标", left + bigPaint.measureText(bigText) + 7f, bigBase - 2f, unitPaint)

        // 磨砂胶囊标签
        var pillX = left
        if (data.insights.badgeText.isNotBlank()) {
            val w = drawPillLeft(
                canvas, data.insights.badgeText, pillX, 146f,
                9.8f, Color.WHITE, Color.argb(46, 255, 255, 255), Color.argb(60, 255, 255, 255), 9f, 21f
            )
            pillX += w + 6f
        }
        if (data.insights.streakDays >= 2) {
            drawPillLeft(
                canvas, "连续 ${data.insights.streakDays} 天", pillX, 146f,
                9.8f, Color.WHITE, Color.argb(46, 255, 255, 255), Color.argb(60, 255, 255, 255), 8.5f, 21f
            )
        }

        // 重叠白色数据面板
        val sheetTop = 170f
        val sheetPath = Path().apply {
            addRoundRect(
                RectF(0f, sheetTop, LOGICAL_W, LOGICAL_H + 30f),
                floatArrayOf(22f, 22f, 22f, 22f, 0f, 0f, 0f, 0f),
                Path.Direction.CW
            )
        }
        canvas.drawPath(sheetPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })

        // 柱状图标题 + 图例
        val barHeaderTop = 188f
        val barTitle = textPaint(12f, inkPrimary, TYPE_BOLD)
        canvas.drawText("每日热量摄入", left, topBaseline(barHeaderTop, barTitle), barTitle)
        val legendPaint = textPaint(9.8f, inkMuted, TYPE_REGULAR)
        val overTextW = legendPaint.measureText("超目标")
        val overTextX = right - overTextW
        val legendCy = centerBaseline(barHeaderTop + 7f, legendPaint)
        canvas.drawText("超目标", overTextX, legendCy, legendPaint)
        canvas.drawRoundRect(
            RectF(overTextX - 9f, barHeaderTop + 4f, overTextX - 3f, barHeaderTop + 10f),
            2f, 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = amber }
        )
        val okTextW = legendPaint.measureText("达标")
        val okTextX = overTextX - 18f - okTextW
        canvas.drawText("达标", okTextX, legendCy, legendPaint)
        canvas.drawRoundRect(
            RectF(okTextX - 9f, barHeaderTop + 4f, okTextX - 3f, barHeaderTop + 10f),
            2f, 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        )
        if (data.targetCalories > 0.0) {
            val targetText = "目标 ${formatInt(data.targetCalories.roundToInt())}"
            val targetTextW = legendPaint.measureText(targetText)
            val targetTextX = okTextX - 18f - targetTextW
            canvas.drawText(targetText, targetTextX, legendCy, legendPaint)
            canvas.drawLine(
                targetTextX - 12f, barHeaderTop + 7f,
                targetTextX - 3f, barHeaderTop + 7f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = "#9AA59C".toColorInt()
                    strokeWidth = 1.2f
                    pathEffect = DashPathEffect(floatArrayOf(3f, 2f), 0f)
                }
            )
        }

        // 柱状图
        drawVerticalBarChart(
            canvas = canvas,
            bounds = RectF(left - 2f, 208f, right + 2f, 326f),
            points = data.caloriePoints,
            targetCalories = data.targetCalories,
            barColor = accent,
            overColor = amber,
            targetLineColor = "#9AA59C".toColorInt(),
            labelColor = inkMuted
        )

        // 2×2 汇总网格
        val gridRect = RectF(left, 340f, right, 438f)
        canvas.drawRoundRect(gridRect, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = "#FAFBFD".toColorInt() })
        drawStrokeRect(canvas, gridRect, 14f, "#EEF0F3".toColorInt(), 1f)
        val midX = gridRect.centerX()
        val midY = gridRect.centerY()
        val innerLine = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = "#EEF0F3".toColorInt(); strokeWidth = 1f }
        canvas.drawLine(midX, gridRect.top, midX, gridRect.bottom, innerLine)
        canvas.drawLine(gridRect.left, midY, gridRect.right, midY, innerLine)

        val totalGapInt = if (data.totalGap.isFinite()) data.totalGap.roundToInt() else 0
        drawGridCell(canvas, gridRect.left + 12f, gridRect.top + 10f, "日均热量", formatInt(data.avgCalories), "kcal", inkPrimary, inkMuted)
        drawGridCell(canvas, midX + 12f, gridRect.top + 10f, "周热量缺口", formatSignedInt(totalGapInt), "kcal", if (totalGapInt <= 0) accent else amber, inkMuted)
        drawGridCell(canvas, gridRect.left + 12f, midY + 10f, "日均蛋白质", formatOneDecimal(data.avgProtein), "g", inkPrimary, inkMuted)

        val weightKg = data.insights.latestWeightKg
        if (weightKg != null) {
            val delta = data.insights.weightDeltaKg
            val unitSuffix = when {
                delta == null -> "kg"
                delta == 0.0 -> "kg · 持平"
                delta > 0 -> "kg (+${formatOneDecimal(delta)})"
                else -> "kg (−${formatOneDecimal(abs(delta))})"
            }
            drawGridCell(canvas, midX + 12f, midY + 10f, "本周体重", formatOneDecimal(weightKg), unitSuffix, inkPrimary, inkMuted)
        } else {
            val targetStr = if (data.targetCalories > 0) formatInt(data.targetCalories.roundToInt()) else "—"
            drawGridCell(canvas, midX + 12f, midY + 10f, "每日目标", targetStr, if (data.targetCalories > 0) "kcal" else "", inkPrimary, inkMuted)
        }

        // 环比对比（有数据时轻提示）
        val compText = data.insights.comparisonText
        val rateHeaderTop = if (compText != null) {
            val compPaint = textPaint(10f, accentDeep, TYPE_MEDIUM)
            canvas.drawText(compText, left, topBaseline(448f, compPaint), compPaint)
            468f
        } else {
            454f
        }

        // 营养素达标率
        val rateTitle = textPaint(11.5f, "#3A3E45".toColorInt(), TYPE_BOLD)
        canvas.drawText("营养素日均达标率", left, topBaseline(rateHeaderTop, rateTitle), rateTitle)
        val barStartY = rateHeaderTop + 22f
        val barRowStep = if (compText != null) 18.5f else 20.5f
        drawNutrientRateBars(
            canvas = canvas,
            left = left,
            right = right,
            startY = barStartY,
            rowStep = barRowStep,
            rates = data.nutrientRates.take(4),
            trackColor = "#EFF2F5".toColorInt(),
            fillColor = accent,
            fillOverColor = accentDeep,
            nameColor = inkSecondary,
            valueColor = inkPrimary,
            valueOverColor = accentDeep
        )

        // 底部浅绿灰品牌落款条（无二维码）
        val footerTop = 582f
        canvas.drawRect(0f, footerTop, LOGICAL_W, LOGICAL_H, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = "#F5F8F5".toColorInt() })
        canvas.drawLine(0f, footerTop, LOGICAL_W, footerTop, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = "#E8EFE9".toColorInt(); strokeWidth = 1f })
        val footerCy = (footerTop + LOGICAL_H) / 2f
        drawCircularEmblem(canvas, emblem, left + 14f, footerCy, 14f, "#DDE5DE".toColorInt())
        val fBrand = textPaint(12.5f, inkPrimary, TYPE_BOLD)
        canvas.drawText("WeDo", left + 36f, topBaseline(footerCy - 14f, fBrand), fBrand)
        val fBrandDesc = textPaint(10.5f, inkSecondary, TYPE_REGULAR)
        canvas.drawText("· 极简饮食记录", left + 36f + fBrand.measureText("WeDo") + 4f, topBaseline(footerCy - 12.5f, fBrandDesc), fBrandDesc)
        val fSub = textPaint(9.5f, "#6E7A70".toColorInt(), TYPE_REGULAR)
        canvas.drawText("本地优先 · 开源免费", left + 36f, topBaseline(footerCy + 3f, fSub), fSub)

        val motto = textPaint(10.5f, accentDeep, TYPE_MEDIUM).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("每一餐都算数", right, centerBaseline(footerCy, motto), motto)
    }

    // ==================== 图表绘制 ====================

    private fun drawSplineChart(
        canvas: Canvas,
        bounds: RectF,
        points: List<WeeklyViewModel.CaloriePoint>,
        targetCalories: Double,
        strokeColor: Int,
        areaTopColor: Int,
        gridColor: Int,
        targetColor: Int,
        labelColor: Int,
        dotBgColor: Int,
        calloutColor: Int,
        glow: Boolean
    ) {
        val values = if (points.isEmpty()) List(7) { 0 } else points.map { it.calories }
        val count = values.size
        val padL = 10f
        val padR = 12f
        val padT = 18f
        val padB = 26f
        val plotLeft = bounds.left + padL
        val plotRight = bounds.right - padR
        val plotTop = bounds.top + padT
        val plotBottom = bounds.bottom - padB
        val plotW = (plotRight - plotLeft).coerceAtLeast(1f)
        val plotH = (plotBottom - plotTop).coerceAtLeast(1f)

        val rawMin = values.minOrNull() ?: 0
        val rawMax = maxOf(values.maxOrNull() ?: 0, targetCalories.roundToInt(), 500)
        val range = (rawMax - rawMin).coerceAtLeast(400)
        val yMin = (rawMin - range * 0.42f).coerceAtLeast(0f)
        val yMax = rawMax + range * 0.25f

        fun xAt(i: Int): Float = if (count <= 1) (plotLeft + plotRight) / 2f else plotLeft + plotW * i / (count - 1)
        fun yAt(v: Float): Float = plotTop + plotH * (1f - (v - yMin) / (yMax - yMin).coerceAtLeast(1f))

        // 水平参考线
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = gridColor; strokeWidth = 0.8f }
        val midVal = (yMin + yMax) / 2f
        canvas.drawLine(plotLeft, yAt(midVal), plotRight, yAt(midVal), gridPaint)
        canvas.drawLine(plotLeft, plotBottom, plotRight, plotBottom, gridPaint)

        // 目标虚线
        if (targetCalories > 0.0 && targetCalories.toFloat() in yMin..yMax) {
            val ty = yAt(targetCalories.toFloat())
            val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = targetColor
                strokeWidth = 1f
                style = Paint.Style.STROKE
                pathEffect = DashPathEffect(floatArrayOf(4f, 3f), 0f)
            }
            canvas.drawLine(plotLeft, ty, plotRight, ty, dashPaint)
            val targetLabelPaint = textPaint(8.5f, targetColor, TYPE_MEDIUM, tabular = true)
            canvas.drawText("目标 ${formatInt(targetCalories.roundToInt())}", plotLeft, ty - 4f, targetLabelPaint)
        }

        // 曲线点集
        val coords = values.mapIndexed { idx, v -> xAt(idx) to yAt(v.toFloat()) }
        val linePath = Path()
        linePath.moveTo(coords[0].first, coords[0].second)
        for (i in 0 until coords.size - 1) {
            val p0 = coords[max(i - 1, 0)]
            val p1 = coords[i]
            val p2 = coords[i + 1]
            val p3 = coords[min(i + 2, coords.size - 1)]
            val t = 0.20f
            val cp1x = p1.first + (p2.first - p0.first) * t
            val cp1y = (p1.second + (p2.second - p0.second) * t).coerceIn(plotTop - 6f, plotBottom + 2f)
            val cp2x = p2.first - (p3.first - p1.first) * t
            val cp2y = (p2.second - (p3.second - p1.second) * t).coerceIn(plotTop - 6f, plotBottom + 2f)
            linePath.cubicTo(cp1x, cp1y, cp2x, cp2y, p2.first, p2.second)
        }

        // 面积渐变填充
        val areaPath = Path(linePath).apply {
            lineTo(coords.last().first, plotBottom)
            lineTo(coords.first().first, plotBottom)
            close()
        }
        val areaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, plotTop, 0f, plotBottom,
                areaTopColor,
                Color.argb(0, Color.red(strokeColor), Color.green(strokeColor), Color.blue(strokeColor)),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(areaPath, areaPaint)

        // 暗色柔光
        if (glow) {
            val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(72, Color.red(strokeColor), Color.green(strokeColor), Color.blue(strokeColor))
                strokeWidth = 5.5f
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            canvas.drawPath(linePath, glowPaint)
        }

        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = strokeColor
            strokeWidth = 2.3f
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        canvas.drawPath(linePath, linePaint)

        // 峰值与谷值标注（错位避免压线）
        val nonZeroIndices = values.indices.filter { values[it] > 0 }
        val peakIdx = nonZeroIndices.maxByOrNull { values[it] } ?: -1
        val lowIdx = nonZeroIndices.minByOrNull { values[it] } ?: -1

        val dotFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = dotBgColor }
        val dotStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = strokeColor
            style = Paint.Style.STROKE
            strokeWidth = 2.1f
        }
        val xLabelPaint = textPaint(9.5f, labelColor, TYPE_REGULAR).apply { textAlign = Paint.Align.CENTER }

        for (i in coords.indices) {
            val (px, py) = coords[i]
            val isPeak = i == peakIdx
            val isLow = i == lowIdx && lowIdx != peakIdx
            val r = if (isPeak || isLow) 4.0f else 2.7f
            canvas.drawCircle(px, py, r, dotFill)
            canvas.drawCircle(px, py, r, dotStroke)

            if (isPeak) {
                val pPaint = textPaint(9.2f, calloutColor, TYPE_BOLD, tabular = true).apply {
                    textAlign = when (i) {
                        0 -> Paint.Align.LEFT
                        coords.lastIndex -> Paint.Align.RIGHT
                        else -> Paint.Align.CENTER
                    }
                }
                canvas.drawText(formatInt(values[i]), px, py - 9f, pPaint)
            }
            if (isLow) {
                val lPaint = textPaint(9.2f, strokeColor, TYPE_BOLD, tabular = true).apply {
                    textAlign = when (i) {
                        0 -> Paint.Align.LEFT
                        coords.lastIndex -> Paint.Align.RIGHT
                        else -> Paint.Align.CENTER
                    }
                }
                canvas.drawText(formatInt(values[i]), px, py + 15f, lPaint)
            }

            val dayLabel = SHORT_DAYS.getOrElse(i) { points.getOrNull(i)?.dayOfWeek?.takeLast(1) ?: "" }
            canvas.drawText(dayLabel, px, bounds.bottom - 3f, xLabelPaint)
        }
    }

    private fun drawVerticalBarChart(
        canvas: Canvas,
        bounds: RectF,
        points: List<WeeklyViewModel.CaloriePoint>,
        targetCalories: Double,
        barColor: Int,
        overColor: Int,
        targetLineColor: Int,
        labelColor: Int
    ) {
        val values = if (points.isEmpty()) List(7) { 0 } else points.map { it.calories }
        val count = values.size
        val padL = 6f
        val padR = 6f
        val padT = 20f
        val padB = 19f
        val plotLeft = bounds.left + padL
        val plotRight = bounds.right - padR
        val plotTop = bounds.top + padT
        val plotBottom = bounds.bottom - padB
        val plotW = (plotRight - plotLeft).coerceAtLeast(1f)
        val plotH = (plotBottom - plotTop).coerceAtLeast(1f)
        val yMax = maxOf(values.maxOrNull() ?: 0, targetCalories.roundToInt(), 500) * 1.16f

        fun yAt(v: Float): Float = plotTop + plotH * (1f - v / yMax)

        // 基线
        canvas.drawLine(
            plotLeft, plotBottom, plotRight, plotBottom,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = "#E7EAEF".toColorInt(); strokeWidth = 1f }
        )

        // 目标虚线（文案已移至图例行，避免与柱顶数值重叠）
        if (targetCalories > 0.0) {
            val ty = yAt(targetCalories.toFloat())
            val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = targetLineColor
                strokeWidth = 1f
                style = Paint.Style.STROKE
                pathEffect = DashPathEffect(floatArrayOf(4f, 3f), 0f)
            }
            canvas.drawLine(plotLeft, ty, plotRight, ty, dashPaint)
        }

        val slot = plotW / count.coerceAtLeast(1)
        val barW = min(22f, slot * 0.56f)
        val xLabelPaint = textPaint(9.5f, labelColor, TYPE_REGULAR).apply { textAlign = Paint.Align.CENTER }

        for (i in values.indices) {
            val v = values[i]
            val cx = plotLeft + slot * i + slot / 2f
            val over = targetCalories > 0.0 && v > targetCalories
            val fillColor = if (v == 0) "#ECEFF2".toColorInt() else if (over) overColor else barColor
            val barH = if (v <= 0) 4f else max(plotBottom - yAt(v.toFloat()), 6f)
            val by = plotBottom - barH
            val barRect = RectF(cx - barW / 2f, by, cx + barW / 2f, plotBottom)
            val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fillColor }
            val r = min(6f, barH / 2f)
            canvas.drawRoundRect(barRect, r, r, barPaint)
            if (barH > 6f) {
                canvas.drawRect(cx - barW / 2f, plotBottom - 4f, cx + barW / 2f, plotBottom, barPaint)
            }

            if (v > 0) {
                val valColor = if (over) "#B87A20".toColorInt() else "#374151".toColorInt()
                drawHaloText(
                    canvas, v.toString(),
                    cx, by - 4.5f,
                    8.5f, valColor, TYPE_BOLD, Paint.Align.CENTER, Color.WHITE
                )
            }

            val dayLabel = SHORT_DAYS.getOrElse(i) { points.getOrNull(i)?.dayOfWeek?.takeLast(1) ?: "" }
            canvas.drawText(dayLabel, cx, bounds.bottom - 3f, xLabelPaint)
        }
    }

    // ==================== 通用组件绘制 ====================

    private fun drawKpiColumn(
        canvas: Canvas,
        centerX: Float,
        topY: Float,
        value: String,
        unit: String,
        label: String,
        valueColor: Int,
        labelColor: Int
    ) {
        val vPaint = textPaint(16.5f, valueColor, TYPE_BOLD, tabular = true)
        val uPaint = textPaint(10.8f, labelColor, TYPE_MEDIUM, tabular = true)
        val vW = vPaint.measureText(value)
        val uW = if (unit.isNotEmpty()) uPaint.measureText(unit) + 1.5f else 0f
        val startX = centerX - (vW + uW) / 2f
        val base = topBaseline(topY, vPaint)
        canvas.drawText(value, startX, base, vPaint)
        if (unit.isNotEmpty()) {
            canvas.drawText(unit, startX + vW + 1.5f, base, uPaint)
        }
        val lPaint = textPaint(9.8f, labelColor, TYPE_REGULAR).apply { textAlign = Paint.Align.CENTER }
        canvas.drawText(label, centerX, topBaseline(topY + 21f, lPaint), lPaint)
    }

    private fun drawGridCell(
        canvas: Canvas,
        leftX: Float,
        topY: Float,
        label: String,
        value: String,
        unit: String,
        valueColor: Int,
        labelColor: Int
    ) {
        val lPaint = textPaint(9.8f, labelColor, TYPE_REGULAR)
        canvas.drawText(label, leftX, topBaseline(topY, lPaint), lPaint)
        val vPaint = textPaint(15.5f, valueColor, TYPE_BOLD, tabular = true)
        val base = topBaseline(topY + 13.5f, vPaint)
        canvas.drawText(value, leftX, base, vPaint)
        if (unit.isNotEmpty()) {
            val uPaint = textPaint(9.6f, labelColor, TYPE_MEDIUM, tabular = true)
            canvas.drawText(unit, leftX + vPaint.measureText(value) + 3.5f, base, uPaint)
        }
    }

    private fun drawNutrientRateBars(
        canvas: Canvas,
        left: Float,
        right: Float,
        startY: Float,
        rowStep: Float,
        rates: List<WeeklyViewModel.NutrientRateRow>,
        trackColor: Int,
        fillColor: Int,
        fillOverColor: Int,
        nameColor: Int,
        valueColor: Int,
        valueOverColor: Int
    ) {
        val namePaint = textPaint(11f, nameColor, TYPE_MEDIUM)
        val valPaint = textPaint(11f, valueColor, TYPE_BOLD, tabular = true).apply { textAlign = Paint.Align.RIGHT }
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = trackColor }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val barLeft = left + 46f
        val barRight = right - 40f
        val barW = (barRight - barLeft).coerceAtLeast(10f)
        val barH = 6f

        rates.forEachIndexed { idx, rate ->
            val cy = startY + idx * rowStep
            val safeRate = if (rate.rate.isFinite()) rate.rate.coerceAtLeast(0.0) else 0.0
            val pctInt = safeRate.roundToInt()
            val isOver = pctInt > 100
            val frac = (min(safeRate, 100.0) / 100.0).toFloat()

            canvas.drawText(rate.name, left, centerBaseline(cy, namePaint), namePaint)

            val trackRect = RectF(barLeft, cy - barH / 2f, barRight, cy + barH / 2f)
            canvas.drawRoundRect(trackRect, barH / 2f, barH / 2f, trackPaint)

            val fillW = barW * frac
            if (fillW > 0f) {
                fillPaint.color = if (isOver) fillOverColor else fillColor
                val fillRect = RectF(barLeft, cy - barH / 2f, barLeft + max(fillW, barH), cy + barH / 2f)
                fillRect.right = min(fillRect.right, barRight)
                canvas.drawRoundRect(fillRect, barH / 2f, barH / 2f, fillPaint)
            }

            valPaint.color = if (isOver) valueOverColor else valueColor
            canvas.drawText("$pctInt%", right, centerBaseline(cy, valPaint), valPaint)
        }
    }

    private fun drawPillLeft(
        canvas: Canvas,
        text: String,
        leftX: Float,
        centerY: Float,
        textSize: Float,
        textColor: Int,
        bgColor: Int,
        borderColor: Int,
        padH: Float,
        height: Float,
        leadingDotColor: Int? = null
    ): Float {
        val p = textPaint(textSize, textColor, TYPE_MEDIUM, tabular = true)
        val dotSpace = if (leadingDotColor != null) 9f else 0f
        val width = p.measureText(text) + padH * 2f + dotSpace
        val rect = RectF(leftX, centerY - height / 2f, leftX + width, centerY + height / 2f)
        canvas.drawRoundRect(rect, height / 2f, height / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor })
        if (borderColor != Color.TRANSPARENT) {
            drawStrokeRect(canvas, rect, height / 2f, borderColor, 0.8f)
        }
        if (leadingDotColor != null) {
            canvas.drawCircle(rect.left + padH + 2.5f, centerY, 2.6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = leadingDotColor })
        }
        canvas.drawText(text, rect.left + padH + dotSpace, centerBaseline(centerY, p), p)
        return width
    }

    private fun drawPillRight(
        canvas: Canvas,
        text: String,
        rightX: Float,
        centerY: Float,
        textSize: Float,
        textColor: Int,
        bgColor: Int,
        borderColor: Int,
        padH: Float,
        height: Float,
        leadingDotColor: Int? = null
    ): Float {
        val p = textPaint(textSize, textColor, TYPE_MEDIUM, tabular = true)
        val dotSpace = if (leadingDotColor != null) 9f else 0f
        val width = p.measureText(text) + padH * 2f + dotSpace
        return drawPillLeft(canvas, text, rightX - width, centerY, textSize, textColor, bgColor, borderColor, padH, height, leadingDotColor)
    }

    private fun drawCircularEmblem(
        canvas: Canvas,
        emblem: Bitmap?,
        cx: Float,
        cy: Float,
        radius: Float,
        borderColor: Int,
        strokeWidth: Float = 0.7f
    ) {
        if (emblem != null) {
            val size = (radius * 2f).toInt().coerceAtLeast(1)
            val scaled = emblem.scale(size, size)
            val shader = BitmapShader(scaled, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            val matrix = android.graphics.Matrix().apply {
                setTranslate(cx - radius, cy - radius)
            }
            shader.setLocalMatrix(matrix)
            val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader }
            canvas.drawCircle(cx, cy, radius, bmpPaint)
            scaled.recycle()
        } else {
            canvas.drawCircle(cx, cy, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = "#3D7A45".toColorInt() })
        }
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
        }
        canvas.drawCircle(cx, cy, radius, ring)
    }

    private fun drawStrokeRect(canvas: Canvas, rect: RectF, radius: Float, color: Int, width: Float) {
        canvas.drawRoundRect(
            rect, radius, radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                style = Paint.Style.STROKE
                strokeWidth = width
            }
        )
    }

    private fun drawHaloText(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        size: Float,
        textColor: Int,
        typeface: Typeface,
        align: Paint.Align,
        haloColor: Int
    ) {
        val halo = textPaint(size, haloColor, typeface, tabular = true).apply {
            textAlign = align
            style = Paint.Style.STROKE
            strokeWidth = 3.4f
            strokeJoin = Paint.Join.ROUND
        }
        canvas.drawText(text, x, y, halo)
        val fill = textPaint(size, textColor, typeface, tabular = true).apply { textAlign = align }
        canvas.drawText(text, x, y, fill)
    }

    // ==================== 工具函数 ====================

    private fun loadEmblem(context: Context): Bitmap? {
        return try {
            BitmapFactory.decodeResource(context.resources, R.drawable.ic_brand_emblem)
        } catch (_: Exception) {
            null
        }
    }

    private fun textPaint(
        size: Float,
        color: Int,
        typeface: Typeface,
        tabular: Boolean = false
    ): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.textSize = size
        this.color = color
        this.typeface = typeface
        if (tabular) fontFeatureSettings = "tnum"
    }

    private fun topBaseline(top: Float, paint: Paint): Float = top - paint.fontMetrics.ascent

    private fun centerBaseline(centerY: Float, paint: Paint): Float =
        centerY - (paint.fontMetrics.ascent + paint.fontMetrics.descent) / 2f

    private fun formatInt(value: Int): String =
        NumberFormat.getIntegerInstance(Locale.US).format(value)

    private fun formatSignedInt(value: Int): String = when {
        value > 0 -> "+${formatInt(value)}"
        value < 0 -> "−${formatInt(abs(value))}"
        else -> "0"
    }

    private fun formatOneDecimal(value: Double): String {
        if (!value.isFinite()) return "0"
        val rounded = (value * 10).roundToInt() / 10.0
        return if (rounded % 1.0 == 0.0) {
            rounded.toInt().toString()
        } else {
            String.format(Locale.US, "%.1f", rounded)
        }
    }

    private fun formatDisplayWeekRange(raw: String): String =
        raw.replace(" - ", " — ")

    private fun formatWeightChip(insights: Calculator.WeeklyInsights): String? {
        val w = insights.latestWeightKg ?: return null
        val d = insights.weightDeltaKg
        return when {
            d == null -> "本周体重 ${formatOneDecimal(w)}kg"
            d == 0.0 -> "本周体重 ${formatOneDecimal(w)}kg · 持平"
            d > 0 -> "本周体重 ${formatOneDecimal(w)}kg (+${formatOneDecimal(d)})"
            else -> "本周体重 ${formatOneDecimal(w)}kg (−${formatOneDecimal(abs(d))})"
        }
    }
}
