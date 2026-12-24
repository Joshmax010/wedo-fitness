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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nutrition.ui.theme.Primary
import com.example.nutrition.ui.theme.TextSecondary
import com.example.nutrition.ui.theme.Warning
import com.example.nutrition.viewmodel.WeeklyViewModel

/**
 * 每日热量折线图 —— 对应小程序 chart.js getCaloriesLineOption
 *
 * 7 天热量折线 + 目标虚线 + 渐变填充 + 数据点标注
 */
@Composable
fun CaloriesLineChart(
    points: List<WeeklyViewModel.CaloriePoint>,
    targetCalories: Double,
    modifier: Modifier = Modifier
) {
    val gridColor = com.example.nutrition.ui.theme.Divider
    val labelColor = TextSecondary
    val lineColor = Primary
    val targetColor = Warning
    val pointColor = com.example.nutrition.ui.theme.BgCard
    val textPaint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    }
    val fillPath = remember { Path() }
    val linePath = remember { Path() }
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 4f), 0f) }
    val density = LocalDensity.current
    val leftPadPx = with(density) { 40.dp.toPx() }
    val rightPadPx = with(density) { 16.dp.toPx() }
    val plotInsetPx = with(density) { 12.dp.toPx() }
    val reveal = rememberChartRevealProgress(points)
    var activeIndex by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(points) { activeIndex = null }
    val activePoint = activeIndex?.let { points.getOrNull(it) }

    Column(modifier = modifier.fillMaxWidth()) {
        ChartHeaderRow(
            title = "每日热量摄入",
            activeReadout = activePoint?.let { "${it.label} · ${it.calories} kcal" },
            accentColor = lineColor
        )

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(156.dp)
                .chartScrubGestures(
                    count = points.size,
                    leftPadPx = leftPadPx + plotInsetPx,
                    rightPadPx = rightPadPx + plotInsetPx,
                    isGroupedBars = false,
                    currentIndex = activeIndex,
                    onIndexChanged = { activeIndex = it }
                )
        ) {
            if (points.isEmpty()) return@Canvas

            val leftPad = leftPadPx
            val rightPad = rightPadPx
            val plotLeft = leftPad + plotInsetPx
            val plotW = (size.width - leftPad - rightPad - plotInsetPx * 2f).coerceAtLeast(1f)
            val topPad = 12.dp.toPx()
            val bottomPad = 22.dp.toPx()

            val chartH = size.height - topPad - bottomPad
            val baselineY = topPad + chartH

            val maxCal = maxOf(
                points.maxOf { it.calories },
                targetCalories.toInt(),
                100
            ).toDouble()
            val yScale = chartH / (maxCal * 1.15)

            // 绘制 Y 轴刻度线
            val ySteps = 4
            for (i in 0..ySteps) {
                val yVal = (maxCal * 1.15 / ySteps * i).toInt()
                val y = topPad + chartH - yVal * yScale.toFloat()
                // 网格线
                drawLine(
                    color = gridColor,
                    start = Offset(leftPad, y),
                    end = Offset(size.width - rightPad, y),
                    strokeWidth = 1f
                )
                // Y 轴标签
                drawContext.canvas.nativeCanvas.drawText(
                    yVal.toString(),
                    leftPad - 4.dp.toPx(),
                    y + 4.dp.toPx(),
                    textPaint.apply {
                        color = labelColor.toArgb()
                        textSize = 9.sp.toPx()
                        textAlign = android.graphics.Paint.Align.RIGHT
                    }
                )
            }

            // 目标虚线
            if (targetCalories > 0) {
                val targetY = topPad + chartH - (targetCalories * yScale).toFloat()
                drawLine(
                    color = targetColor,
                    start = Offset(leftPad, targetY),
                    end = Offset(size.width - rightPad, targetY),
                    strokeWidth = 1.5f,
                    pathEffect = dashEffect
                )
                // 目标标签
                drawContext.canvas.nativeCanvas.drawText(
                    "目标 ${targetCalories.toInt()}",
                    size.width - rightPad - 2.dp.toPx(),
                    targetY - 4.dp.toPx(),
                    textPaint.apply {
                        color = targetColor.toArgb()
                        textSize = 9.sp.toPx()
                        textAlign = android.graphics.Paint.Align.RIGHT
                    }
                )
            }

            // X 轴数据点坐标（带弹簧揭幕插值，左右留白避免首尾数值与 Y 轴刻度重叠）
            val xStep = if (points.size > 1) plotW / (points.size - 1) else plotW
            val dataPoints = points.mapIndexed { index, point ->
                val x = plotLeft + xStep * index
                val rawY = topPad + chartH - (point.calories * yScale).toFloat()
                val y = baselineY - (baselineY - rawY) * reveal
                Offset(x, y)
            }

            // 渐变填充区域
            if (dataPoints.size >= 2) {
                fillPath.reset()
                fillPath.moveTo(dataPoints[0].x, topPad + chartH)
                dataPoints.forEach { fillPath.lineTo(it.x, it.y) }
                fillPath.lineTo(dataPoints.last().x, topPad + chartH)
                fillPath.close()
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            lineColor.copy(alpha = 0.25f),
                            lineColor.copy(alpha = 0.02f)
                        )
                    )
                )
            }

            // 折线
            if (dataPoints.size >= 2) {
                linePath.reset()
                linePath.moveTo(dataPoints[0].x, dataPoints[0].y)
                for (i in 1 until dataPoints.size) {
                    linePath.lineTo(dataPoints[i].x, dataPoints[i].y)
                }
                drawPath(
                    path = linePath,
                    color = lineColor,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = 2.dp.toPx()
                    )
                )
            }

            // 数据点圆点 + X 轴标签 + 手势跟手高亮
            val selected = activeIndex
            if (selected != null && selected in dataPoints.indices) {
                drawScrubGuideLine(dataPoints[selected].x, topPad, baselineY, lineColor)
            }

            dataPoints.forEachIndexed { index, point ->
                val isSelected = selected == index
                if (isSelected) {
                    drawCircle(
                        color = lineColor.copy(alpha = 0.22f),
                        radius = 8.dp.toPx(),
                        center = point
                    )
                }
                // 圆点
                drawCircle(
                    color = lineColor,
                    radius = (if (isSelected) 4.5f else 3f).dp.toPx(),
                    center = point
                )
                drawCircle(
                    color = pointColor,
                    radius = (if (isSelected) 2f else 1.5f).dp.toPx(),
                    center = point
                )

                // X 轴标签
                drawContext.canvas.nativeCanvas.drawText(
                    points[index].label,
                    point.x,
                    topPad + chartH + 16.dp.toPx(),
                    textPaint.apply {
                        color = labelColor.toArgb()
                        textSize = 9.sp.toPx()
                        textAlign = android.graphics.Paint.Align.CENTER
                    }
                )

                // 热量值标注（仅在有数据时显示）
                if (points[index].calories > 0) {
                    drawContext.canvas.nativeCanvas.drawText(
                        points[index].calories.toString(),
                        point.x,
                        point.y - 6.dp.toPx(),
                        textPaint.apply {
                            color = lineColor.toArgb()
                            textSize = 8.sp.toPx()
                            textAlign = android.graphics.Paint.Align.CENTER
                        }
                    )
                }
            }
        }
    }
}
