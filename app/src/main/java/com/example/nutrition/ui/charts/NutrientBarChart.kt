package com.example.nutrition.ui.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nutrition.domain.usecase.UnitConverter
import com.example.nutrition.ui.theme.CarbsColor
import com.example.nutrition.ui.theme.FatColor
import com.example.nutrition.ui.theme.Primary
import com.example.nutrition.ui.theme.ProteinColor
import com.example.nutrition.ui.theme.TextSecondary
import com.example.nutrition.viewmodel.WeeklyViewModel
import kotlin.math.max

/**
 * 宏量营养素分组柱状图 —— 对应小程序 chart.js getNutrientBarOption
 *
 * 7 天 × 3 组柱状（蛋白质/脂肪/碳水），底部图例
 */
@Composable
fun NutrientBarChart(
    bars: List<WeeklyViewModel.NutrientBar>,
    modifier: Modifier = Modifier
) {
    val gridColor = com.example.nutrition.ui.theme.Divider
    val labelColor = TextSecondary
    val highlightColor = Primary
    val textPaint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    }
    val density = LocalDensity.current
    val leftPadPx = with(density) { 36.dp.toPx() }
    val rightPadPx = with(density) { 12.dp.toPx() }
    val reveal = rememberChartRevealProgress(bars)
    var activeIndex by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(bars) { activeIndex = null }
    val activeBar = activeIndex?.let { bars.getOrNull(it) }

    Column(modifier = modifier.fillMaxWidth()) {
        ChartHeaderRow(
            title = "宏量营养素每日摄入",
            activeReadout = activeBar?.let {
                "${it.label} · 蛋${UnitConverter.formatNutrient(it.protein)} 脂${UnitConverter.formatNutrient(it.fat)} 碳${UnitConverter.formatNutrient(it.carbs)}g"
            },
            accentColor = Primary
        )

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(156.dp)
                .chartScrubGestures(
                    count = bars.size,
                    leftPadPx = leftPadPx,
                    rightPadPx = rightPadPx,
                    isGroupedBars = true,
                    currentIndex = activeIndex,
                    onIndexChanged = { activeIndex = it }
                )
        ) {
            if (bars.isEmpty()) return@Canvas

            val leftPad = leftPadPx
            val rightPad = rightPadPx
            val topPad = 8.dp.toPx()
            val bottomPad = 22.dp.toPx()

            val chartW = size.width - leftPad - rightPad
            val chartH = size.height - topPad - bottomPad

            // 计算 Y 轴最大值
            val maxVal = maxOf(
                bars.maxOf { max(max(it.protein, it.fat), it.carbs) },
                10.0
            )
            val yScale = chartH / (maxVal * 1.15).toFloat()

            // Y 轴刻度
            val ySteps = 4
            for (i in 0..ySteps) {
                val yVal = (maxVal * 1.15 / ySteps * i).toInt()
                val y = topPad + chartH - yVal * yScale
                drawLine(
                    color = gridColor,
                    start = Offset(leftPad, y),
                    end = Offset(size.width - rightPad, y),
                    strokeWidth = 1f
                )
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

            // 柱状图绘制
            val groupCount = bars.size
            val groupWidth = chartW / groupCount
            val barWidth = groupWidth * 0.22f
            val barGap = barWidth * 0.25f

            val colors = listOf(ProteinColor, FatColor, CarbsColor)

            val selected = activeIndex
            bars.forEachIndexed { groupIndex, bar ->
                val groupCenterX = leftPad + groupWidth * groupIndex + groupWidth / 2
                val isSelected = selected == groupIndex
                val dimAlpha = if (selected != null && !isSelected) 0.35f else 1f
                if (isSelected) {
                    drawRoundRect(
                        color = highlightColor.copy(alpha = 0.07f),
                        topLeft = Offset(leftPad + groupWidth * groupIndex + 2.dp.toPx(), topPad),
                        size = Size((groupWidth - 4.dp.toPx()).coerceAtLeast(1f), chartH),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                }

                val values = listOf(bar.protein, bar.fat, bar.carbs)
                val totalBarsWidth = 3 * barWidth + 2 * barGap
                val startX = groupCenterX - totalBarsWidth / 2

                values.forEachIndexed { barIndex, value ->
                    val barH = (value.toFloat() * yScale * reveal).coerceAtLeast(0f)
                    val x = startX + (barWidth + barGap) * barIndex
                    val y = topPad + chartH - barH

                    drawRoundRect(
                        color = colors[barIndex].copy(alpha = dimAlpha),
                        topLeft = Offset(x, y),
                        size = Size(barWidth, barH),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                }

                // X 轴标签
                drawContext.canvas.nativeCanvas.drawText(
                    bar.label,
                    groupCenterX,
                    topPad + chartH + 16.dp.toPx(),
                    textPaint.apply {
                        color = labelColor.toArgb()
                        textSize = 9.sp.toPx()
                        textAlign = android.graphics.Paint.Align.CENTER
                    }
                )
            }
        }

        // 图例
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendItem(color = ProteinColor, label = "蛋白质")
            LegendItem(color = FatColor, label = "脂肪", modifier = Modifier.padding(start = 16.dp))
            LegendItem(color = CarbsColor, label = "碳水", modifier = Modifier.padding(start = 16.dp))
        }
    }
}

@Composable
private fun LegendItem(
    color: Color,
    label: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(12.dp, 8.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color)
        )
        Text(
            text = label,
            fontSize = 11.sp,
            color = TextSecondary
        )
    }
}
