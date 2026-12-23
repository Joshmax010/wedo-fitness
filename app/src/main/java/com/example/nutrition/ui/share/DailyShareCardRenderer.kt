package com.example.nutrition.ui.share

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import androidx.core.graphics.toColorInt
import com.example.nutrition.R
import com.example.nutrition.viewmodel.HomeViewModel
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class DailyShareMeal(
    val name: String,
    val calories: Int,
    val count: Int,
    val summary: String
)

data class DailyShareData(
    val dateStr: String,
    val totalCalories: Int,
    val targetCalories: Double,
    val percent: Int,
    val gapLabel: String,
    val gapAbsText: String,
    val streakDays: Int,
    val macros: List<HomeViewModel.MacroData>,
    val meals: List<DailyShareMeal>
)

/**
 * 首页「今日打卡」分享图离屏渲染器（1080 × 1920 高清 PNG，复用 3 套视觉样式，纯 WeDo 落款无二维码）
 */
object DailyShareCardRenderer {

    private const val LOGICAL_W = 360f
    private const val LOGICAL_H = 640f
    private const val SCALE = 3f
    private const val OUTPUT_WIDTH = (LOGICAL_W * SCALE).toInt()
    private const val OUTPUT_HEIGHT = (LOGICAL_H * SCALE).toInt()

    private val TYPE_BOLD = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    private val TYPE_MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    private val TYPE_REGULAR = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)

    fun render(context: Context, data: DailyShareData, style: ShareCardStyle): Bitmap {
        val bitmap = createBitmap(OUTPUT_WIDTH, OUTPUT_HEIGHT)
        val canvas = Canvas(bitmap)
        canvas.scale(SCALE, SCALE)

        val emblem = try {
            BitmapFactory.decodeResource(context.resources, R.drawable.ic_brand_emblem)
        } catch (_: Exception) {
            null
        }
        try {
            when (style) {
                ShareCardStyle.APPLE_LIGHT -> drawCardStyle(canvas, data, emblem, dark = false)
                ShareCardStyle.DARK_MINIMAL -> drawCardStyle(canvas, data, emblem, dark = true)
                ShareCardStyle.FOREST_POSTER -> drawForestStyle(canvas, data, emblem)
            }
        } finally {
            emblem?.recycle()
        }
        return bitmap
    }

    private fun drawCardStyle(
        canvas: Canvas,
        data: DailyShareData,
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
        val panelBg = if (dark) "#131418".toColorInt() else "#FAFBFD".toColorInt()
        val panelBorder = if (dark) "#262830".toColorInt() else "#EEF0F3".toColorInt()
        val divider = if (dark) "#262830".toColorInt() else "#F0F2F5".toColorInt()
        val trackBg = if (dark) "#272930".toColorInt() else "#F1F3F5".toColorInt()

        canvas.drawColor(bgOuter)

        val cardRect = RectF(16f, 18f, LOGICAL_W - 16f, LOGICAL_H - 18f)
        if (!dark) {
            val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                setShadowLayer(18f, 0f, 6f, Color.argb(18, 26, 28, 30))
            }
            canvas.drawRoundRect(cardRect, 26f, 26f, shadow)
        }
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = if (dark) {
                LinearGradient(
                    0f, cardRect.top, 0f, cardRect.bottom,
                    intArrayOf("#1E231F".toColorInt(), "#1A1B1F".toColorInt(), "#18191D".toColorInt()),
                    floatArrayOf(0f, 0.28f, 1f),
                    Shader.TileMode.CLAMP
                )
            } else null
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
        val dotX = left + 31f + brandPaint.measureText("WeDo") + 7f
        canvas.drawCircle(dotX, 52f, 1.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (dark) "#4E535C".toColorInt() else "#C4C8CE".toColorInt() })
        val subBrand = textPaint(12f, inkSecondary, TYPE_MEDIUM)
        canvas.drawText("今日打卡", dotX + 7f, centerBaseline(52f, subBrand), subBrand)

        drawPillRight(
            canvas, data.dateStr.replace('-', '.'), right, 52f,
            10.5f, pillText, pillBg, if (dark) "#32353E".toColorInt() else Color.TRANSPARENT, 9f, 22f
        )

        // Hero + 环形进度
        val labelPaint = textPaint(11f, inkMuted, TYPE_MEDIUM)
        canvas.drawText("今日摄入热量", left, topBaseline(88f, labelPaint), labelPaint)

        val calText = formatInt(data.totalCalories)
        val heroNum = textPaint(42f, if (dark) Color.WHITE else inkPrimary, TYPE_BOLD, tabular = true).apply {
            letterSpacing = -0.03f
        }
        val heroBase = topBaseline(104f, heroNum)
        canvas.drawText(calText, left, heroBase, heroNum)
        val unitPaint = textPaint(14f, inkMuted, TYPE_MEDIUM)
        canvas.drawText("kcal", left + heroNum.measureText(calText) + 5f, heroBase, unitPaint)

        val targetInt = data.targetCalories.roundToInt()
        val gapPaint = textPaint(10.8f, inkSecondary, TYPE_REGULAR, tabular = true)
        val targetLine = if (targetInt > 0) "目标 ${formatInt(targetInt)} kcal · ${data.gapLabel} ${data.gapAbsText}" else "已记录 ${data.meals.sumOf { it.count }} 项饮食"
        canvas.drawText(targetLine, left, topBaseline(160f, gapPaint), gapPaint)

        // 连续打卡或状态胶囊
        val statusPill = if (data.streakDays >= 2) "已连续打卡 ${data.streakDays} 天" else if (data.percent in 90..110) "今日热量达标" else "坚持记录每一餐"
        drawPillLeft(canvas, statusPill, left, 190f, 10f, accentDeep, greenPillBg, greenPillBorder, 9f, 22f, leadingDotColor = accent)

        // 右侧极简圆环
        drawMiniRing(
            canvas = canvas,
            cx = right - 38f,
            cy = 136f,
            radius = 34f,
            strokeW = 6.5f,
            percent = data.percent,
            trackColor = trackBg,
            fillColor = if (data.percent > 110) "#D4953A".toColorInt() else accent,
            textColor = if (dark) Color.WHITE else inkPrimary,
            subColor = inkMuted
        )

        // 三大宏量营养素卡片
        val macroRect = RectF(left, 220f, right, 326f)
        canvas.drawRoundRect(macroRect, 16f, 16f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = panelBg })
        drawStrokeRect(canvas, macroRect, 16f, panelBorder, 1f)
        val sectionPaint = textPaint(11.5f, if (dark) "#E2E4E9".toColorInt() else "#3A3E45".toColorInt(), TYPE_BOLD)
        canvas.drawText("三大营养素", macroRect.left + 14f, topBaseline(macroRect.top + 12f, sectionPaint), sectionPaint)
        drawMacroBars(
            canvas = canvas,
            left = macroRect.left + 14f,
            right = macroRect.right - 14f,
            startY = macroRect.top + 42f,
            rowStep = 24f,
            macros = data.macros.take(3),
            trackColor = trackBg,
            accent = accent,
            nameColor = if (dark) "#B5B8C0".toColorInt() else "#5F6368".toColorInt(),
            valueColor = inkPrimary
        )

        // 四餐明细卡片
        val mealRect = RectF(left, 342f, right, 540f)
        canvas.drawRoundRect(mealRect, 16f, 16f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = panelBg })
        drawStrokeRect(canvas, mealRect, 16f, panelBorder, 1f)
        canvas.drawText("四餐分布", mealRect.left + 14f, topBaseline(mealRect.top + 12f, sectionPaint), sectionPaint)
        drawMealRows(
            canvas = canvas,
            left = mealRect.left + 14f,
            right = mealRect.right - 14f,
            startY = mealRect.top + 44f,
            rowStep = 38f,
            meals = data.meals.take(4),
            inkPrimary = inkPrimary,
            inkMuted = inkMuted,
            accent = accent,
            dividerColor = divider
        )

        // 底部纯 WeDo 品牌落款
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = divider; strokeWidth = 1f }
        canvas.drawLine(left, 564f, right, 564f, linePaint)
        drawCircularEmblem(canvas, emblem, left + 12f, 588f, 12f, if (dark) "#39403A".toColorInt() else "#E5E7EB".toColorInt())
        val footerBrand = textPaint(12.5f, inkPrimary, TYPE_BOLD)
        canvas.drawText("WeDo", left + 31f, topBaseline(576f, footerBrand), footerBrand)
        val footerDesc = textPaint(10f, inkSecondary, TYPE_REGULAR)
        canvas.drawText("饮食与营养记录", left + 31f + footerBrand.measureText("WeDo") + 5f, topBaseline(578.5f, footerDesc), footerDesc)
        val footerSub = textPaint(9.5f, inkMuted, TYPE_REGULAR)
        canvas.drawText("本地优先 · 开源免费", left + 31f, topBaseline(593f, footerSub), footerSub)
        drawPillRight(canvas, "每一餐都算数", right, 588f, 9.8f, accentDeep, greenPillBg, greenPillBorder, 9f, 22f)
    }

    private fun drawForestStyle(
        canvas: Canvas,
        data: DailyShareData,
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
        val headerH = 200f
        val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, LOGICAL_W, headerH,
                intArrayOf("#27582E".toColorInt(), "#3D7A45".toColorInt(), "#4F9257".toColorInt()),
                floatArrayOf(0f, 0.62f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, LOGICAL_W, headerH, heroPaint)
        canvas.drawCircle(LOGICAL_W - 22f, 26f, 76f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(20, 255, 255, 255) })
        canvas.drawCircle(16f, headerH - 4f, 62f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(13, 255, 255, 255) })

        val left = 20f
        val right = LOGICAL_W - 20f

        drawCircularEmblem(canvas, emblem, left + 12f, 32f, 12f, Color.argb(215, 255, 255, 255), strokeWidth = 1.4f)
        val topBrand = textPaint(14.5f, Color.WHITE, TYPE_BOLD)
        canvas.drawText("WeDo", left + 31f, centerBaseline(32f, topBrand), topBrand)
        val topSub = textPaint(11.5f, Color.argb(205, 255, 255, 255), TYPE_MEDIUM)
        canvas.drawText("今日饮食打卡", left + 31f + topBrand.measureText("WeDo") + 7f, centerBaseline(32f, topSub), topSub)
        drawPillRight(canvas, data.dateStr.replace('-', '.'), right, 32f, 10.2f, Color.WHITE, Color.argb(42, 255, 255, 255), Color.TRANSPARENT, 9f, 22f)

        val subTitle = textPaint(10.8f, Color.argb(210, 255, 255, 255), TYPE_MEDIUM)
        canvas.drawText("今日摄入热量", left, topBaseline(68f, subTitle), subTitle)

        val calStr = formatInt(data.totalCalories)
        val bigPaint = textPaint(44f, Color.WHITE, TYPE_BOLD, tabular = true).apply { letterSpacing = -0.025f }
        val bigBase = topBaseline(84f, bigPaint)
        canvas.drawText(calStr, left, bigBase, bigPaint)
        val unitPaint = textPaint(15f, Color.argb(235, 255, 255, 255), TYPE_MEDIUM)
        canvas.drawText("kcal", left + bigPaint.measureText(calStr) + 6f, bigBase - 1f, unitPaint)

        // 右侧透明圆环
        drawMiniRing(
            canvas = canvas,
            cx = right - 38f,
            cy = 114f,
            radius = 34f,
            strokeW = 6f,
            percent = data.percent,
            trackColor = Color.argb(58, 255, 255, 255),
            fillColor = Color.WHITE,
            textColor = Color.WHITE,
            subColor = Color.argb(210, 255, 255, 255)
        )

        var pillX = left
        val gapChip = if (data.targetCalories > 0) "${data.gapLabel} ${data.gapAbsText}" else "已记录 ${data.meals.sumOf { it.count }} 项"
        pillX += drawPillLeft(canvas, gapChip, pillX, 152f, 9.8f, Color.WHITE, Color.argb(46, 255, 255, 255), Color.argb(60, 255, 255, 255), 9f, 21f) + 6f
        if (data.streakDays >= 2) {
            drawPillLeft(canvas, "连续 ${data.streakDays} 天", pillX, 152f, 9.8f, Color.WHITE, Color.argb(46, 255, 255, 255), Color.argb(60, 255, 255, 255), 8.5f, 21f)
        }

        // 重叠白卡面板
        val sheetPath = Path().apply {
            addRoundRect(
                RectF(0f, 178f, LOGICAL_W, LOGICAL_H + 30f),
                floatArrayOf(22f, 22f, 22f, 22f, 0f, 0f, 0f, 0f),
                Path.Direction.CW
            )
        }
        canvas.drawPath(sheetPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })

        val sectionPaint = textPaint(12f, inkPrimary, TYPE_BOLD)
        canvas.drawText("三大营养素进度", left, topBaseline(202f, sectionPaint), sectionPaint)
        drawMacroBars(
            canvas = canvas,
            left = left,
            right = right,
            startY = 232f,
            rowStep = 25f,
            macros = data.macros.take(3),
            trackColor = "#EFF2F5".toColorInt(),
            accent = accent,
            nameColor = inkSecondary,
            valueColor = inkPrimary
        )

        val mealsRect = RectF(left, 326f, right, 540f)
        canvas.drawRoundRect(mealsRect, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = "#FAFBFD".toColorInt() })
        drawStrokeRect(canvas, mealsRect, 14f, "#EEF0F3".toColorInt(), 1f)
        canvas.drawText("今日四餐", mealsRect.left + 14f, topBaseline(mealsRect.top + 13f, sectionPaint), sectionPaint)
        drawMealRows(
            canvas = canvas,
            left = mealsRect.left + 14f,
            right = mealsRect.right - 14f,
            startY = mealsRect.top + 48f,
            rowStep = 40f,
            meals = data.meals.take(4),
            inkPrimary = inkPrimary,
            inkMuted = inkMuted,
            accent = if (data.percent > 110) amber else accent,
            dividerColor = "#EEF0F3".toColorInt()
        )

        // 底部品牌条（无二维码）
        val footerTop = 582f
        canvas.drawRect(0f, footerTop, LOGICAL_W, LOGICAL_H, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = "#F5F8F5".toColorInt() })
        canvas.drawLine(0f, footerTop, LOGICAL_W, footerTop, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = "#E8EFE9".toColorInt(); strokeWidth = 1f })
        val footerCy = (footerTop + LOGICAL_H) / 2f
        drawCircularEmblem(canvas, emblem, left + 14f, footerCy, 14f, "#DDE5DE".toColorInt())
        val fBrand = textPaint(12.5f, inkPrimary, TYPE_BOLD)
        canvas.drawText("WeDo", left + 36f, topBaseline(footerCy - 14f, fBrand), fBrand)
        val fDesc = textPaint(10.5f, inkSecondary, TYPE_REGULAR)
        canvas.drawText("· 极简饮食记录", left + 36f + fBrand.measureText("WeDo") + 4f, topBaseline(footerCy - 12.5f, fDesc), fDesc)
        val fSub = textPaint(9.5f, "#6E7A70".toColorInt(), TYPE_REGULAR)
        canvas.drawText("本地优先 · 开源免费", left + 36f, topBaseline(footerCy + 3f, fSub), fSub)
        val motto = textPaint(10.5f, accentDeep, TYPE_MEDIUM).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("每一餐都算数", right, centerBaseline(footerCy, motto), motto)
    }

    private fun drawMiniRing(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        strokeW: Float,
        percent: Int,
        trackColor: Int,
        fillColor: Int,
        textColor: Int,
        subColor: Int
    ) {
        val rect = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
        canvas.drawArc(rect, 0f, 360f, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = trackColor
            style = Paint.Style.STROKE
            strokeWidth = strokeW
        })
        val sweep = (percent.coerceIn(0, 100) / 100f) * 360f
        if (sweep > 0f) {
            canvas.drawArc(rect, -90f, sweep, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fillColor
                style = Paint.Style.STROKE
                strokeWidth = strokeW
                strokeCap = Paint.Cap.ROUND
            })
        }
        val pctPaint = textPaint(15f, textColor, TYPE_BOLD, tabular = true).apply { textAlign = Paint.Align.CENTER }
        canvas.drawText("$percent%", cx, centerBaseline(cy - 4f, pctPaint), pctPaint)
        val subPaint = textPaint(8.5f, subColor, TYPE_REGULAR).apply { textAlign = Paint.Align.CENTER }
        canvas.drawText("达成率", cx, centerBaseline(cy + 12f, subPaint), subPaint)
    }

    private fun drawMacroBars(
        canvas: Canvas,
        left: Float,
        right: Float,
        startY: Float,
        rowStep: Float,
        macros: List<HomeViewModel.MacroData>,
        trackColor: Int,
        accent: Int,
        nameColor: Int,
        valueColor: Int
    ) {
        val namePaint = textPaint(11f, nameColor, TYPE_MEDIUM)
        val valPaint = textPaint(10.5f, valueColor, TYPE_BOLD, tabular = true).apply { textAlign = Paint.Align.RIGHT }
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = trackColor }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        val barLeft = left + 46f
        val barRight = right - 74f
        val barW = (barRight - barLeft).coerceAtLeast(10f)
        val barH = 6.5f

        macros.forEachIndexed { idx, macro ->
            val cy = startY + idx * rowStep
            val cur = if (macro.current.isFinite()) macro.current.coerceAtLeast(0.0) else 0.0
            val tgt = if (macro.target.isFinite() && macro.target > 0.0) macro.target else 0.0
            val frac = if (tgt > 0.0) min(cur / tgt, 1.0).toFloat() else 0f

            canvas.drawText(macro.label, left, centerBaseline(cy, namePaint), namePaint)
            canvas.drawRoundRect(RectF(barLeft, cy - barH / 2f, barRight, cy + barH / 2f), barH / 2f, barH / 2f, trackPaint)
            if (frac > 0f) {
                val fillEnd = min(barLeft + max(barW * frac, barH), barRight)
                canvas.drawRoundRect(RectF(barLeft, cy - barH / 2f, fillEnd, cy + barH / 2f), barH / 2f, barH / 2f, fillPaint)
            }
            val valText = "${formatOneDecimal(cur)}/${formatOneDecimal(tgt)}${macro.unit}"
            canvas.drawText(valText, right, centerBaseline(cy, valPaint), valPaint)
        }
    }

    private fun drawMealRows(
        canvas: Canvas,
        left: Float,
        right: Float,
        startY: Float,
        rowStep: Float,
        meals: List<DailyShareMeal>,
        inkPrimary: Int,
        inkMuted: Int,
        accent: Int,
        dividerColor: Int
    ) {
        val mealPaint = textPaint(12f, inkPrimary, TYPE_BOLD)
        val calPaint = textPaint(12f, accent, TYPE_BOLD, tabular = true).apply { textAlign = Paint.Align.RIGHT }
        val summaryPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 10f
            color = inkMuted
            typeface = TYPE_REGULAR
        }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = dividerColor; strokeWidth = 0.8f }
        val maxSummaryW = (right - left - 120f).coerceAtLeast(40f)

        meals.forEachIndexed { idx, meal ->
            val top = startY + idx * rowStep
            val cy = top + 12f
            canvas.drawText(meal.name, left, centerBaseline(cy - 6f, mealPaint), mealPaint)
            val rawSummary = when {
                meal.count <= 0 -> "未记录"
                meal.summary.isNotBlank() -> meal.summary
                else -> "共 ${meal.count} 项"
            }
            val clipped = TextUtils.ellipsize(rawSummary, summaryPaint, maxSummaryW, TextUtils.TruncateAt.END).toString()
            canvas.drawText(clipped, left, centerBaseline(cy + 10f, summaryPaint), summaryPaint)

            calPaint.color = if (meal.calories > 0) accent else inkMuted
            val calText = if (meal.calories > 0) "${formatInt(meal.calories)} kcal" else "—"
            canvas.drawText(calText, right, centerBaseline(cy, calPaint), calPaint)

            if (idx < meals.lastIndex) {
                val dy = top + rowStep - 6f
                canvas.drawLine(left, dy, right, dy, linePaint)
            }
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
            canvas.drawCircle(rect.left + padH + 2.5f, centerY, 2.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = leadingDotColor })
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
        height: Float
    ): Float {
        val p = textPaint(textSize, textColor, TYPE_MEDIUM, tabular = true)
        val width = p.measureText(text) + padH * 2f
        return drawPillLeft(canvas, text, rightX - width, centerY, textSize, textColor, bgColor, borderColor, padH, height)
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
            val matrix = Matrix().apply { setTranslate(cx - radius, cy - radius) }
            shader.setLocalMatrix(matrix)
            canvas.drawCircle(cx, cy, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader })
            scaled.recycle()
        } else {
            canvas.drawCircle(cx, cy, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = "#3D7A45".toColorInt() })
        }
        canvas.drawCircle(cx, cy, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
        })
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

    private fun textPaint(size: Float, color: Int, typeface: Typeface, tabular: Boolean = false): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            this.typeface = typeface
            if (tabular) fontFeatureSettings = "tnum"
        }

    private fun topBaseline(top: Float, paint: Paint): Float = top - paint.fontMetrics.ascent
    private fun centerBaseline(centerY: Float, paint: Paint): Float =
        centerY - (paint.fontMetrics.ascent + paint.fontMetrics.descent) / 2f

    private fun formatInt(value: Int): String = NumberFormat.getIntegerInstance(Locale.US).format(value)
    private fun formatOneDecimal(value: Double): String {
        if (!value.isFinite()) return "0"
        val rounded = (value * 10).roundToInt() / 10.0
        return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else String.format(Locale.US, "%.1f", rounded)
    }
}
