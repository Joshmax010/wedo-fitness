package com.example.nutrition.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import com.example.nutrition.ui.components.DataLoadError
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.nutrition.NutritionApp
import com.example.nutrition.domain.usecase.Calculator
import com.example.nutrition.ui.charts.CaloriesLineChart
import com.example.nutrition.ui.charts.NutrientBarChart
import com.example.nutrition.ui.share.WeeklyShareData
import com.example.nutrition.ui.motion.DirectionalSlideText
import com.example.nutrition.ui.motion.LocalReducedMotion
import com.example.nutrition.ui.motion.MotionTokens
import com.example.nutrition.ui.motion.NumericTicker
import com.example.nutrition.ui.motion.fluidPress
import com.example.nutrition.ui.theme.BgCard
import com.example.nutrition.ui.theme.BgMain
import com.example.nutrition.ui.theme.Error
import com.example.nutrition.ui.theme.Primary
import com.example.nutrition.ui.theme.TextPrimary
import com.example.nutrition.ui.theme.TextSecondary
import com.example.nutrition.ui.theme.TextPlaceholder
import com.example.nutrition.viewmodel.WeeklyViewModel
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 周报页 —— 对应小程序 pages/weekly/weekly.wxml
 *
 * 周切换栏 + 折线图 + 柱状图 + 周报摘要 + 达标率 + 微量表格
 */
@Composable
fun WeeklyScreen(
    viewModel: WeeklyViewModel = viewModel(
        factory = NutritionApp.appViewModelFactory { repo, _ -> WeeklyViewModel(repo) }
    )
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    com.example.nutrition.ui.navigation.TrackRootTitleScroll { scrollState.value.toFloat() }

    // 页面状态（单一 UiState）
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showShareSheet by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.loadData()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgMain)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(com.example.nutrition.ui.navigation.LocalPageContentPadding.current)
        ) {
            com.example.nutrition.ui.navigation.PageTitle("周报", modifier = Modifier.padding(horizontal = 12.dp))
            uiState.dataError?.let { DataLoadError(it, viewModel::loadData) }
            // ========== 周切换栏 ==========
            var weekDirection by remember { mutableIntStateOf(1) }
            WeekBar(
                weekRange = uiState.weekRange,
                directionHint = weekDirection,
                canGoNext = uiState.canGoNext,
                onPrev = { weekDirection = -1; viewModel.prevWeek() },
                onNext = { weekDirection = 1; viewModel.nextWeek() }
            )

            AnimatedContent(
                targetState = uiState.hasData,
                transitionSpec = { fadeIn(MotionTokens.fade(200)) togetherWith fadeOut(MotionTokens.fade(150)) },
                label = "weeklyDataTransition"
            ) { hasData ->
                if (!hasData) {
                    if (uiState.dataError == null) EmptyState()
                } else {
                    val appearance = com.example.nutrition.ui.theme.LocalAppearance.current
                    Column {
                        // ========== 周报摘要 ==========
                        uiState.summary?.let { summary ->
                            SummaryCard(
                                summary = summary,
                                nutrientRates = uiState.nutrientRates,
                                insights = uiState.insights,
                                onCopyReport = {
                                    val text = viewModel.getReportText(includeMicros = appearance.showMicronutrients)
                                    val copied = copyToClipboard(context, text)
                                    Toast.makeText(
                                        context,
                                        if (copied) "周报已复制" else "复制失败",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                onShareImage = { showShareSheet = true }
                            )
                        }

                        // ========== 热量折线图 ==========
                        ChartCard {
                            CaloriesLineChart(
                                points = uiState.caloriePoints,
                                targetCalories = uiState.targetCalories
                            )
                        }

                        // ========== 营养素柱状图 ==========
                        ChartCard {
                            NutrientBarChart(bars = uiState.nutrientBars)
                        }

                        // ========== 微量营养素周览 ==========
                        if (appearance.showMicronutrients && uiState.microTable.isNotEmpty()) {
                            MicroTableCard(rows = uiState.microTable)
                        }

                        // 底部留白
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            }
        }

        // 周报分享图预览与导出弹窗
        val shareSummary = uiState.summary
        if (showShareSheet && shareSummary != null) {
            val shareData = remember(uiState) {
                WeeklyShareData(
                    weekRange = uiState.weekRange,
                    weekOfYear = uiState.weekOfYear,
                    avgCalories = shareSummary.avgCalories,
                    targetCalories = uiState.targetCalories,
                    avgProtein = shareSummary.avgProtein,
                    achievementDays = shareSummary.achievementDays,
                    totalGap = shareSummary.totalGap,
                    caloriePoints = uiState.caloriePoints,
                    nutrientRates = uiState.nutrientRates,
                    insights = uiState.insights
                )
            }
            WeeklyShareSheet(
                data = shareData,
                onDismissRequest = { showShareSheet = false }
            )
        }
    }
}

// ==================== 周切换栏 ====================

@Composable
private fun WeekBar(
    weekRange: String,
    directionHint: Int,
    canGoNext: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val prevInteraction = remember { MutableInteractionSource() }
    val nextInteraction = remember { MutableInteractionSource() }
    val nextColor by animateColorAsState(
        targetValue = if (canGoNext) Primary else Primary.copy(alpha = 0.28f),
        animationSpec = MotionTokens.colorSpec(180),
        label = "nextWeekColor"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "‹",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = Primary,
            modifier = Modifier
                .fluidPress(pressedScale = 0.85f, interactionSource = prevInteraction)
                .clip(RoundedCornerShape(8.dp))
                .clickable(
                    interactionSource = prevInteraction,
                    indication = null,
                    role = Role.Button
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onPrev()
                }
                .semantics { contentDescription = "上一周" }
                .padding(horizontal = 12.dp, vertical = 4.dp)
        )
        DirectionalSlideText(
            targetKey = weekRange,
            directionHint = directionHint,
            modifier = Modifier.padding(horizontal = 12.dp)
        ) { value ->
            Text(
                text = value,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }
        Text(
            text = "›",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = nextColor,
            modifier = Modifier
                .fluidPress(enabled = canGoNext, pressedScale = 0.85f, interactionSource = nextInteraction)
                .clip(RoundedCornerShape(8.dp))
                .clickable(
                    enabled = canGoNext,
                    interactionSource = nextInteraction,
                    indication = null,
                    role = Role.Button
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onNext()
                }
                .semantics { contentDescription = "下一周" }
                .padding(horizontal = 12.dp, vertical = 4.dp)
        )
    }
}

// ==================== 空状态 ====================

@Composable
private fun EmptyState() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Outlined.BarChart,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = TextPlaceholder
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "本周暂无记录数据",
            fontSize = 14.sp,
            color = TextSecondary
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = "去录入页添加饮食记录后即可查看统计",
            fontSize = 12.sp,
            color = TextPlaceholder
        )
    }
}

// ==================== 图表卡片容器 ====================

@Composable
private fun ChartCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = BgCard),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Box(modifier = Modifier.padding(12.dp)) {
            content()
        }
    }
}

// ==================== 周报摘要卡片 ====================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SummaryCard(
    summary: WeeklyViewModel.SummaryGrid,
    nutrientRates: List<WeeklyViewModel.NutrientRateRow>,
    insights: Calculator.WeeklyInsights,
    onCopyReport: () -> Unit,
    onShareImage: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = BgCard),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // 标题
            Text(
                text = "周报摘要",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                modifier = Modifier.padding(bottom = 6.dp)
            )

            // 粘性洞察标签（连续记录 / 周度短评 / 环比上周 / 体重变化）
            val streakLabel = when {
                insights.streakDays >= 2 -> "已连续记录 ${insights.streakDays} 天"
                insights.recordedDaysInWeek > 0 -> "本周记录 ${insights.recordedDaysInWeek} 天"
                else -> null
            }
            val weightLabel = insights.latestWeightKg?.let { w ->
                val wStr = if (w % 1.0 == 0.0) w.toInt().toString() else String.format(java.util.Locale.US, "%.1f", w)
                val delta = insights.weightDeltaKg
                when {
                    delta == null -> "本周体重 ${wStr}kg"
                    delta == 0.0 -> "本周体重 ${wStr}kg · 持平"
                    delta > 0 -> "本周体重 ${wStr}kg (+${String.format(java.util.Locale.US, "%.1f", delta)})"
                    else -> "本周体重 ${wStr}kg (−${String.format(java.util.Locale.US, "%.1f", kotlin.math.abs(delta))})"
                }
            }
            val neutralChips = listOfNotNull(insights.comparisonText, weightLabel)
            if (streakLabel != null || insights.badgeText.isNotBlank() || neutralChips.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    streakLabel?.let { InsightPill(text = it, accent = true) }
                    if (insights.badgeText.isNotBlank()) {
                        InsightPill(text = insights.badgeText, accent = true)
                    }
                    neutralChips.forEach { chip ->
                        InsightPill(text = chip, accent = false)
                    }
                }
            }

            val totalGapVal = if (summary.totalGap.isFinite()) summary.totalGap.roundToInt() else 0
            val metrics = listOf(
                Triple(summary.avgCalories.toString(), summary.avgCalories.toDouble(), "日均热量(kcal)"),
                Triple(summary.avgProtein.toString(), summary.avgProtein.toDouble(), "日均蛋白质(g)"),
                Triple("${summary.achievementDays}/7", summary.achievementDays.toDouble(), "达标天数"),
                Triple(totalGapVal.toString(), totalGapVal.toDouble(), "热量缺口(kcal)")
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                metrics.chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { (value, numeric, label) ->
                            SummaryItem(value, numeric, label, Modifier.weight(1f))
                        }
                    }
                }
            }

            // 营养素达标率
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 8.dp),
                thickness = 0.5.dp
            )
            Text(
                text = "各营养素日均达标率",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = TextSecondary,
                modifier = Modifier.padding(bottom = 4.dp)
            )

            nutrientRates.forEach { rate ->
                NutrientRateRow(rate = rate)
            }

            // 底部操作按钮：复制文本 + 生成分享图
            val haptic = LocalHapticFeedback.current
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val copyInteraction = remember { MutableInteractionSource() }
                OutlinedButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCopyReport()
                    },
                    interactionSource = copyInteraction,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .fluidPress(pressedScale = 0.96f, interactionSource = copyInteraction),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "复制文本",
                        color = TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                val shareInteraction = remember { MutableInteractionSource() }
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onShareImage()
                    },
                    interactionSource = shareInteraction,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Primary),
                    modifier = Modifier
                        .weight(1.25f)
                        .height(38.dp)
                        .fluidPress(pressedScale = 0.96f, interactionSource = shareInteraction),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "生成分享图",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun InsightPill(text: String, accent: Boolean) {
    val bgColor = if (accent) Primary.copy(alpha = 0.12f) else com.example.nutrition.ui.theme.BgTag
    val textColor = if (accent) Primary else TextSecondary
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bgColor)
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            color = textColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun SummaryItem(value: String, numericValue: Double, label: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        NumericTicker(
            text = value,
            numericValue = numericValue,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )
        Text(
            text = label,
            fontSize = 11.sp,
            color = TextPlaceholder
        )
    }
}

@Composable
private fun NutrientRateRow(rate: WeeklyViewModel.NutrientRateRow) {
    val reducedMotion = LocalReducedMotion.current
    val safeRate = if (rate.rate.isFinite()) rate.rate else 0.0
    val targetFraction = (min(safeRate, 100.0).toFloat() / 100f).coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = MotionTokens.fluid(reducedMotion),
        label = "weeklyRateFraction"
    )
    val animatedFillColor by animateColorAsState(
        targetValue = if (safeRate > 100) Error else Primary,
        animationSpec = MotionTokens.colorSpec(200),
        label = "weeklyRateColor"
    )
    val trackColor = com.example.nutrition.ui.theme.BgTag

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = rate.name,
            fontSize = 12.sp,
            color = TextPrimary,
            modifier = Modifier.width(52.dp)
        )

        // 流体动画进度条
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
        ) {
            drawRect(color = trackColor, size = size)
            val fillWidth = (size.width * animatedFraction).coerceIn(0f, size.width)
            if (fillWidth > 0f) {
                drawRoundRect(
                    color = animatedFillColor,
                    size = Size(fillWidth, size.height),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                )
            }
        }

        Text(
            text = "${safeRate.toInt()}%",
            fontSize = 12.sp,
            color = if (safeRate > 100) Error else TextSecondary,
            style = TextStyle(fontFeatureSettings = "tnum"),
            modifier = Modifier
                .width(48.dp)
                .padding(start = 8.dp)
        )
    }
}

// ==================== 微量营养素表格卡片 ====================

@Composable
private fun MicroTableCard(rows: List<WeeklyViewModel.MicroRow>) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = BgCard),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = "微量营养素周览",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            // 表头
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(com.example.nutrition.ui.theme.BgTag)
                    .padding(vertical = 4.dp, horizontal = 4.dp)
            ) {
                TableCell("营养素", Modifier.weight(0.3f), true)
                TableCell("日均", Modifier.weight(0.25f), true)
                TableCell("目标", Modifier.weight(0.25f), true)
                TableCell("达标率", Modifier.weight(0.2f), true)
            }

            // 数据行
            rows.forEach { row ->
                HorizontalDivider(thickness = 0.3.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TableCell(row.name, Modifier.weight(0.3f))
                    TableCell("${row.dailyAvg}${row.unit}", Modifier.weight(0.25f))
                    TableCell("${row.target}${row.unit}", Modifier.weight(0.25f))

                    // 达标率（超量标红）
                    val rateColor = if (row.rate > 100) Error else TextSecondary
                    Box(modifier = Modifier.weight(0.2f)) {
                        Text(
                            text = "${row.rate.toInt()}%",
                            fontSize = 12.sp,
                            color = rateColor,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TableCell(text: String, modifier: Modifier, isHeader: Boolean = false) {
    Box(modifier = modifier) {
        Text(
            text = text,
            fontSize = if (isHeader) 11.sp else 12.sp,
            fontWeight = if (isHeader) FontWeight.SemiBold else FontWeight.Normal,
            color = if (isHeader) TextSecondary else TextPrimary
        )
    }
}

// ==================== 辅助函数 ====================

private fun copyToClipboard(context: Context, text: String): Boolean {
    return try {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return false
        val clip = ClipData.newPlainText("营养周报", text)
        clipboard.setPrimaryClip(clip)
        true
    } catch (_: Exception) {
        false
    }
}
