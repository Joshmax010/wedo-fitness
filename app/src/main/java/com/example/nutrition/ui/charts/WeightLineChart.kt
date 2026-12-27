package com.example.nutrition.ui.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nutrition.domain.model.BodyRecord
import com.example.nutrition.ui.theme.Primary
import com.example.nutrition.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.max

/**
 * 体重趋势折线图
 */
@Composable
fun WeightLineChart(
    records: List<BodyRecord>,
    modifier: Modifier = Modifier
) {
    val gridColor = com.example.nutrition.ui.theme.Divider
    val labelColor = TextSecondary
    val lineColor = Primary
    val pointColor = com.example.nutrition.ui.theme.BgCard
    val textPaint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    }
    val fillPath = remember { Path() }
    val linePath = remember { Path() }
    val density = LocalDensity.current
    val leftPadPx = with(density) { 40.dp.toPx() }
    val rightPadPx = with(density) { 16.dp.toPx() }
    val plotInsetPx = with(density) { 12.dp.toPx() }
    val reveal = rememberChartRevealProgress(records)
    var activeIndex by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(records) { activeIndex = null }
    val activeRecord = activeIndex?.let { records.getOrNull(it) }

    Column(modifier = modifier.fillMaxWidth()) {
        ChartHeaderRow(
            title = "体重趋势（kg）",
            activeReadout = activeRecord?.let {
                val dateLabel = if (it.dateStr.length >= 5) it.dateStr.substring(5) else it.dateStr
                String.format(Locale.US, "%s · %.1f kg", dateLabel, it.weightKg)
            },
            accentColor = lineColor
        )

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(156.dp)
                .chartScrubGestures(
                    count = records.size,
                    leftPadPx = leftPadPx + plotInsetPx,
                    rightPadPx = rightPadPx + plotInsetPx,
                    isGroupedBars = false,
                    currentIndex = activeIndex,
                    onIndexChanged = { activeIndex = it }
                )
        ) {
            if (records.size < 2) return@Canvas

            val leftPad = leftPadPx
            val rightPad = rightPadPx
            val plotLeft = leftPad + plotInsetPx
            val plotW = (size.width - leftPad - rightPad - plotInsetPx * 2f).coerceAtLeast(1f)
            val topPad = 12.dp.toPx()
            val bottomPad = 22.dp.toPx()

            val chartH = size.height - topPad - bottomPad
            val baselineY = topPad + chartH

            val weights = records.map { it.weightKg }
            val minWeight = weights.minOrNull() ?: 0.0
            val maxWeight = weights.maxOrNull() ?: 0.0
            val padding = max((maxWeight - minWeight) * 0.15, 2.0)
            val lower = max(0.0, minWeight - padding)
            val upper = max(lower + 1.0, maxWeight + padding)
            val range = upper - lower

            val ySteps = 4
            for (i in 0..ySteps) {
                val yVal = lower + range * i / ySteps
                val y = topPad + chartH - (chartH * i / ySteps).toFloat()
                drawLine(
                    color = if (i == 0) gridColor.copy(alpha = 0.75f) else gridColor.copy(alpha = 0.45f),
                    start = Offset(leftPad, y),
                    end = Offset(size.width - rightPad, y),
                    strokeWidth = if (i == 0) 1f else 0.8f
                )
                drawContext.canvas.nativeCanvas.drawText(
                    String.format(Locale.US, "%.1f", yVal),
                    leftPad - 4.dp.toPx(),
                    y + 4.dp.toPx(),
                    textPaint.apply {
                        color = labelColor.toArgb()
                        textSize = 9.sp.toPx()
                        textAlign = android.graphics.Paint.Align.RIGHT
                    }
                )
            }

            val xStep = plotW / (records.size - 1)
            val dataPoints = records.mapIndexed { index, record ->
                val x = plotLeft + xStep * index
                val ratio = (record.weightKg - lower) / range
                val rawY = topPad + chartH - (chartH * ratio).toFloat()
                val y = baselineY - (baselineY - rawY) * reveal
                Offset(x, y) to record
            }

            if (dataPoints.size >= 2) {
                val rawOffsets = dataPoints.map { it.first }
                val segments = computeMonotoneCubicSegments(rawOffsets)
                fillPath.buildSmoothAreaPath(rawOffsets, segments, baselineY)
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            lineColor.copy(alpha = 0.22f),
                            Color.Transparent
                        ),
                        startY = topPad,
                        endY = baselineY
                    )
                )

                linePath.buildSmoothLinePath(rawOffsets, segments)
                drawPath(
                    path = linePath,
                    color = lineColor,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = 2.2.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }

            val selected = activeIndex
            if (selected != null && selected in dataPoints.indices) {
                drawScrubGuideLine(dataPoints[selected].first.x, topPad, baselineY, lineColor)
            }

            dataPoints.forEachIndexed { index, (point, record) ->
                val isSelected = selected == index
                if (isSelected) {
                    drawCircle(color = lineColor.copy(alpha = 0.22f), radius = 8.dp.toPx(), center = point)
                }
                drawCircle(color = lineColor, radius = (if (isSelected) 4.5f else 3f).dp.toPx(), center = point)
                drawCircle(color = pointColor, radius = (if (isSelected) 2f else 1.5f).dp.toPx(), center = point)

                val dateLabel = if (record.dateStr.length >= 5) record.dateStr.substring(5) else record.dateStr
                drawContext.canvas.nativeCanvas.apply {
                    drawText(
                        String.format(Locale.US, "%.1f", record.weightKg),
                        point.x,
                        point.y - 6.dp.toPx(),
                        textPaint.apply {
                            color = lineColor.toArgb()
                            textSize = 8.sp.toPx()
                            textAlign = android.graphics.Paint.Align.CENTER
                        }
                    )
                    drawText(
                        dateLabel,
                        point.x,
                        topPad + chartH + 16.dp.toPx(),
                        textPaint.apply {
                            color = labelColor.toArgb()
                            textSize = 9.sp.toPx()
                            textAlign = android.graphics.Paint.Align.CENTER
                        }
                    )
                }
            }
        }
    }
}
