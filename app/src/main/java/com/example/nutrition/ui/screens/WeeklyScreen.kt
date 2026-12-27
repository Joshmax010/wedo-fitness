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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import com.example.nutrition.ui.theme.AppShapes
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import com.example.nutrition.ui.components.DataLoadError
import com.example.nutrition.ui.components.StatusDotPill
import com.example.nutrition.ui.components.softCardBorder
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
import com.example.nutrition.ui.motion.FluidSegmentedTabs
import com.example.nutrition.ui.motion.LocalReducedMotion
import com.example.nutrition.ui.motion.MotionTokens
import com.example.nutrition.ui.motion.NumericTicker
import com.example.nutrition.ui.motion.fluidPress
import com.example.nutrition.ui.theme.BgCard
import com.example.nutrition.ui.theme.BgMain
import com.example.nutrition.ui.theme.BgTag
import com.example.nutrition.ui.theme.Error
import com.example.nutrition.ui.theme.Primary
import com.example.nutrition.ui.theme.TextInverse
import com.example.nutrition.ui.theme.TextPrimary
import com.example.nutrition.ui.theme.TextSecondary
import com.example.nutrition.ui.theme.TextPlaceholder
import com.example.nutrition.ui.theme.Warning
import com.example.nutrition.viewmodel.WeeklyViewModel
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 周报页 —— 对应小程序 pages/weekly/weekly.wxml
 *
 * 周切换栏 + 折线图 + 柱状图 + 周报摘要 + 达标率 + 微量表格
 */
private enum class WeeklyMode(val label: String) {
    WEEK("周报"),
    MONTH("月历")
}

@Composable
fun WeeklyScreen(
    onNavigateToRecord: (String) -> Unit = {},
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
    var mode by remember { mutableStateOf(WeeklyMode.WEEK) }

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
            com.example.nutrition.ui.navigation.PageTitle("趋势", modifier = Modifier.padding(horizontal = 12.dp))
            FluidSegmentedTabs(
                items = WeeklyMode.entries,
                selected = mode,
                onSelect = { mode = it },
                label = { it.label },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
            )
            uiState.dataError?.let { DataLoadError(it, viewModel::loadData) }

            if (mode == WeeklyMode.MONTH) {
                MonthCalendarSection(
                    year = uiState.monthYear,
                    month = uiState.monthNumber,
                    canGoNextMonth = uiState.canGoNextMonth,
                    calendar = uiState.monthCalendar,
                    selectedDate = uiState.selectedCalendarDate,
                    onPrevMonth = viewModel::prevMonth,
                    onNextMonth = viewModel::nextMonth,
                    onSelectDate = viewModel::selectCalendarDate,
                    onOpenRecord = onNavigateToRecord
                )
            } else {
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
                .clip(AppShapes.Control)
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
                .clip(AppShapes.Control)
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
        shape = AppShapes.Card,
        colors = CardDefaults.cardColors(containerColor = BgCard),
        border = softCardBorder(),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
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
        shape = AppShapes.Card,
        colors = CardDefaults.cardColors(containerColor = BgCard),
        border = softCardBorder(),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // 标题 + 右侧状态圆点胶囊
            val headerStatusText = when {
                insights.streakDays >= 2 -> "连续记录 ${insights.streakDays} 天"
                summary.achievementDays > 0 -> "达标 ${summary.achievementDays}/7 天"
                else -> "记录 ${insights.recordedDaysInWeek} 天"
            }
            val headerDotColor = if (insights.streakDays >= 2 || summary.achievementDays > 0) Primary else TextSecondary
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "周报摘要",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                StatusDotPill(text = headerStatusText, dotColor = headerDotColor)
            }

            // 粘性洞察标签（避免与顶部状态胶囊重复）
            val streakLabel = if (insights.streakDays < 2 && summary.achievementDays > 0 && insights.recordedDaysInWeek > 0) {
                "本周记录 ${insights.recordedDaysInWeek} 天"
            } else {
                null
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
                    border = BorderStroke(0.75.dp, com.example.nutrition.ui.theme.Divider),
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .fluidPress(pressedScale = 0.96f, interactionSource = copyInteraction),
                    shape = AppShapes.Control
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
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
                    shape = AppShapes.Control
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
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
            .clip(AppShapes.Pill)
            .background(bgColor)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            color = textColor,
            maxLines = 1,
            softWrap = false,
            style = TextStyle(fontFeatureSettings = "tnum")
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
                .clip(AppShapes.Pill)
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
        shape = AppShapes.Card,
        colors = CardDefaults.cardColors(containerColor = BgCard),
        border = softCardBorder(),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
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

// ==================== 月度达标绿点日历 ====================

@Composable
private fun MonthCalendarSection(
    year: Int,
    month: Int,
    canGoNextMonth: Boolean,
    calendar: Calculator.MonthCalendarSummary?,
    selectedDate: String?,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDate: (String) -> Unit,
    onOpenRecord: (String) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val weekHeaders = listOf("一", "二", "三", "四", "五", "六", "日")

    // 月份切换栏
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val prevInteraction = remember { MutableInteractionSource() }
        Text(
            text = "‹",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = Primary,
            modifier = Modifier
                .fluidPress(pressedScale = 0.85f, interactionSource = prevInteraction)
                .clip(AppShapes.Control)
                .clickable(interactionSource = prevInteraction, indication = null, role = Role.Button) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onPrevMonth()
                }
                .semantics { contentDescription = "上个月" }
                .padding(horizontal = 14.dp, vertical = 4.dp)
        )
        Text(
            text = "$year 年 $month 月",
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimary,
            style = TextStyle(fontFeatureSettings = "tnum"),
            modifier = Modifier.padding(horizontal = 12.dp)
        )
        val nextInteraction = remember { MutableInteractionSource() }
        Text(
            text = "›",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = if (canGoNextMonth) Primary else Primary.copy(alpha = 0.28f),
            modifier = Modifier
                .fluidPress(enabled = canGoNextMonth, pressedScale = 0.85f, interactionSource = nextInteraction)
                .clip(AppShapes.Control)
                .clickable(
                    enabled = canGoNextMonth,
                    interactionSource = nextInteraction,
                    indication = null,
                    role = Role.Button
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onNextMonth()
                }
                .semantics { contentDescription = "下个月" }
                .padding(horizontal = 14.dp, vertical = 4.dp)
        )
    }

    if (calendar == null) {
        Box(
            modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("正在加载月度日历…", fontSize = 13.sp, color = TextPlaceholder)
        }
        return
    }

    // 月度概览三列卡
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        shape = AppShapes.Card,
        colors = CardDefaults.cardColors(containerColor = BgCard),
        border = softCardBorder(),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MonthMetricCell("${calendar.recordedDays} 天", "已记录", Modifier.weight(1f))
            MonthMetricCell("${calendar.achievedDays} 天", "热量达标", Modifier.weight(1f), accent = true)
            MonthMetricCell(
                if (calendar.avgRecordedCalories > 0) "${calendar.avgRecordedCalories}" else "—",
                "记录日均 kcal",
                Modifier.weight(1f)
            )
        }
    }

    // 日历网格卡片
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        shape = AppShapes.Card,
        colors = CardDefaults.cardColors(containerColor = BgCard),
        border = softCardBorder(),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                weekHeaders.forEach { label ->
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Text(label, fontSize = 11.sp, color = TextPlaceholder, fontWeight = FontWeight.Medium)
                    }
                }
            }

            val weeks = remember(calendar) {
                buildList<Calculator.MonthCalendarDay?> {
                    repeat(calendar.leadingEmptyCells) { add(null) }
                    addAll(calendar.days)
                    val remainder = size % 7
                    if (remainder != 0) repeat(7 - remainder) { add(null) }
                }.chunked(7)
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                weeks.forEach { week ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        week.forEach { day ->
                            if (day == null) {
                                Spacer(modifier = Modifier.weight(1f).height(38.dp))
                            } else {
                                val isSelected = day.dateStr == selectedDate
                                val cellBg = when (day.status) {
                                    Calculator.DayAttainment.ACHIEVED -> Primary
                                    Calculator.DayAttainment.LOGGED_LOW -> Primary.copy(alpha = 0.22f)
                                    Calculator.DayAttainment.OVER -> Warning.copy(alpha = 0.26f)
                                    Calculator.DayAttainment.EMPTY -> BgTag
                                    Calculator.DayAttainment.FUTURE -> BgMain.copy(alpha = 0.5f)
                                }
                                val cellText = when (day.status) {
                                    Calculator.DayAttainment.ACHIEVED -> TextInverse
                                    Calculator.DayAttainment.FUTURE -> TextPlaceholder.copy(alpha = 0.45f)
                                    else -> TextPrimary
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .clip(AppShapes.Control)
                                        .background(cellBg)
                                        .then(
                                            if (isSelected) Modifier.border(1.5.dp, TextPrimary, AppShapes.Control)
                                            else Modifier
                                        )
                                        .clickable(enabled = day.status != Calculator.DayAttainment.FUTURE) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSelectDate(day.dateStr)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = day.dayOfMonth.toString(),
                                            fontSize = 12.sp,
                                            fontWeight = if (day.isToday || isSelected || day.status == Calculator.DayAttainment.ACHIEVED) FontWeight.Bold else FontWeight.Medium,
                                            color = cellText,
                                            style = TextStyle(fontFeatureSettings = "tnum")
                                        )
                                        if (day.isToday) {
                                            Box(
                                                modifier = Modifier
                                                    .size(3.5.dp)
                                                    .clip(CircleShape)
                                                    .background(if (day.status == Calculator.DayAttainment.ACHIEVED) TextInverse else Primary)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 图例
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CalendarLegend(Primary, "达标")
                CalendarLegend(Primary.copy(alpha = 0.22f), "已记录")
                CalendarLegend(Warning.copy(alpha = 0.26f), "超目标")
                CalendarLegend(BgTag, "未记录")
            }
        }
    }

    // 选中日期详情卡片
    val activeDay = calendar.days.find { it.dateStr == selectedDate }
    if (activeDay != null) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            shape = AppShapes.Card,
            colors = CardDefaults.cardColors(containerColor = BgCard),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = if (activeDay.isToday) "${activeDay.dateStr} · 今天" else activeDay.dateStr,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    if (activeDay.calories > 0) {
                        val pStr = if (activeDay.protein % 1.0 == 0.0) activeDay.protein.toInt().toString() else String.format(java.util.Locale.US, "%.1f", activeDay.protein)
                        val fStr = if (activeDay.fat % 1.0 == 0.0) activeDay.fat.toInt().toString() else String.format(java.util.Locale.US, "%.1f", activeDay.fat)
                        val cStr = if (activeDay.carbs % 1.0 == 0.0) activeDay.carbs.toInt().toString() else String.format(java.util.Locale.US, "%.1f", activeDay.carbs)
                        Text(
                            text = "${activeDay.calories} kcal · 蛋白 ${pStr}g · 脂 ${fStr}g · 碳 ${cStr}g",
                            fontSize = 11.5.sp,
                            color = TextSecondary,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    } else {
                        Text(
                            text = "当日暂无饮食记录",
                            fontSize = 11.5.sp,
                            color = TextPlaceholder
                        )
                    }
                }
                val actionInteraction = remember { MutableInteractionSource() }
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenRecord(activeDay.dateStr)
                    },
                    interactionSource = actionInteraction,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Primary),
                    shape = AppShapes.Control,
                    modifier = Modifier
                        .height(34.dp)
                        .fluidPress(pressedScale = 0.96f, interactionSource = actionInteraction)
                ) {
                    Text(
                        text = if (activeDay.calories > 0) "查看 / 补录" else "去补录",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
    Spacer(modifier = Modifier.height(12.dp))
}

@Composable
private fun MonthMetricCell(value: String, label: String, modifier: Modifier = Modifier, accent: Boolean = false) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = if (accent) Primary else TextPrimary,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
        Text(text = label, fontSize = 10.5.sp, color = TextPlaceholder)
    }
}

@Composable
private fun CalendarLegend(color: androidx.compose.ui.graphics.Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(9.dp).clip(AppShapes.Micro).background(color))
        Text(text = label, fontSize = 10.sp, color = TextSecondary)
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
