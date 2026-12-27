package com.example.nutrition.ui.screens

import android.app.DatePickerDialog
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import com.example.nutrition.ui.theme.AppShapes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FoodBank
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import com.example.nutrition.ui.components.DataLoadError
import com.example.nutrition.ui.components.StatusDotPill
import com.example.nutrition.ui.components.softCardBorder
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.nutrition.NutritionApp
import com.example.nutrition.domain.model.MealKey
import com.example.nutrition.domain.usecase.DateUtils
import com.example.nutrition.ui.components.BarProgress
import com.example.nutrition.ui.components.DateNavigationBar
import com.example.nutrition.ui.components.MealCard
import com.example.nutrition.ui.components.RingProgress
import com.example.nutrition.ui.motion.LocalReducedMotion
import com.example.nutrition.ui.motion.MotionTokens
import com.example.nutrition.ui.motion.NumericTicker
import com.example.nutrition.ui.motion.fluidPress
import com.example.nutrition.ui.share.DailyShareData
import com.example.nutrition.ui.share.DailyShareMeal
import com.example.nutrition.ui.theme.BgCard
import com.example.nutrition.ui.theme.BgMain
import com.example.nutrition.ui.theme.CarbsColor
import com.example.nutrition.ui.theme.Divider
import com.example.nutrition.ui.theme.FatColor
import com.example.nutrition.ui.theme.ProteinColor
import com.example.nutrition.ui.theme.Primary
import com.example.nutrition.ui.theme.TextInverse
import com.example.nutrition.ui.theme.TextPlaceholder
import com.example.nutrition.ui.theme.TextPrimary
import com.example.nutrition.ui.theme.Warning
import com.example.nutrition.viewmodel.HomeViewModel
import java.time.LocalDate

/**
 * 首页总览 —— 对应小程序 pages/index/index.wxml
 *
 * 日期栏 + 存储告警 + 空状态/仪表盘 + 环形图 + 宏量/微量营养素 + 四餐卡片 + FAB
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel = viewModel(
        factory = NutritionApp.appViewModelFactory { repo, _ -> HomeViewModel(repo) }
    ),
    onNavigateToRecord: (MealKey?, String) -> Unit = { _, _ -> }
) {
    // 页面状态（单一 UiState）
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showDailyShare by remember { mutableStateOf(false) }

    // 首次加载
    LaunchedEffect(Unit) {
        viewModel.loadData()
        viewModel.checkFirstUse()
    }

    val context = LocalContext.current
    val showMicronutrients = com.example.nutrition.ui.theme.LocalAppearance.current.showMicronutrients
    val reducedMotion = LocalReducedMotion.current
    val itemPlacementSpec = MotionTokens.fluidIntOffset(reducedMotion)
    val itemFadeInSpec = MotionTokens.fade<Float>(200)
    val itemFadeOutSpec = MotionTokens.fade<Float>(150)

    val listState = rememberLazyListState()
    com.example.nutrition.ui.navigation.TrackRootTitleScroll {
        if (listState.firstVisibleItemIndex == 0) listState.firstVisibleItemScrollOffset.toFloat()
        else Float.POSITIVE_INFINITY
    }

    // 日期选择辅助
    fun showHomeDatePicker() {
        val parsed = DateUtils.parseDate(uiState.currentDate)
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                val selected = LocalDate.of(year, month + 1, dayOfMonth)
                viewModel.pickDate(DateUtils.formatDate(selected))
            },
            parsed.year,
            parsed.monthValue - 1,
            parsed.dayOfMonth
        ).apply {
            datePicker.maxDate = System.currentTimeMillis()
        }.show()
    }

    Box(modifier = Modifier.fillMaxSize().background(BgMain)) {
        LazyColumn(
            state = listState,
            contentPadding = com.example.nutrition.ui.navigation.LocalPageContentPadding.current,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { com.example.nutrition.ui.navigation.PageTitle("总览") }
            uiState.dataError?.let { message ->
                item { DataLoadError(message, viewModel::loadData) }
            }
            uiState.metadataError?.let { message ->
                item { DataLoadError(message, viewModel::checkFirstUse) }
            }

            // 日期栏
            item {
                DateNavigationBar(
                    dateStr = uiState.currentDate,
                    isToday = uiState.isToday,
                    onPrev = { viewModel.prevDay() },
                    onNext = { viewModel.nextDay() },
                    onDateClick = { showHomeDatePicker() }
                )
            }

            if (!uiState.hasData && uiState.dataError == null) {
                // 空状态
                item(key = "empty") {
                    Box(Modifier.animateItem(itemFadeInSpec, itemPlacementSpec, itemFadeOutSpec)) {
                        Column {
                            Spacer(modifier = Modifier.height(36.dp))
                            EmptyState(onRecord = { onNavigateToRecord(null, uiState.currentDate) })
                        }
                    }
                }
            } else if (uiState.hasData) {
                // 热量环形进度卡片
                item(key = "ring") {
                    RingCard(
                        percent = uiState.ringPercent.toFloat(),
                        centerText = uiState.ringCenterText,
                        gapLabel = uiState.ringGapLabel,
                        targetCalories = uiState.targetCalories,
                        currentCalories = uiState.meals.sumOf { it.calories },
                        streakDays = uiState.streakDays,
                        onShareClick = { showDailyShare = true },
                        modifier = Modifier.animateItem(itemFadeInSpec, itemPlacementSpec, itemFadeOutSpec)
                    )
                }

                // TDEE 参考（二期新增）
                if (uiState.tdee != null) {
                    item(key = "tdee") {
                        AutoCalculatedInfo(
                            tdee = uiState.tdee!!,
                            modifier = Modifier.animateItem(itemFadeInSpec, itemPlacementSpec, itemFadeOutSpec)
                        )
                    }
                }

                // 宏量营养素卡片
                item(key = "macros") {
                    DashboardCard(
                        title = "宏量营养素",
                        modifier = Modifier.animateItem(itemFadeInSpec, itemPlacementSpec, itemFadeOutSpec)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            uiState.macros.forEach { macro ->
                                val macroColor = when (macro.label) {
                                    "蛋白质" -> ProteinColor
                                    "脂肪" -> FatColor
                                    "碳水" -> CarbsColor
                                    else -> Primary
                                }
                                BarProgress(
                                    current = macro.current,
                                    target = macro.target,
                                    label = macro.label,
                                    unit = macro.unit,
                                    color = macroColor
                                )
                            }
                        }
                    }
                }

                // 四餐分布卡片
                item(key = "meals") {
                    DashboardCard(
                        title = "四餐分布",
                        modifier = Modifier.animateItem(itemFadeInSpec, itemPlacementSpec, itemFadeOutSpec)
                    ) {
                        Column {
                            uiState.meals.forEachIndexed { index, meal ->
                                MealCard(
                                    mealKey = meal.key,
                                    calories = meal.calories,
                                    count = meal.count,
                                    dailyTarget = uiState.targetCalories,
                                    onClick = { key ->
                                        onNavigateToRecord(key, uiState.currentDate)
                                    }
                                )
                                if (index < uiState.meals.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 44.dp),
                                        thickness = 0.5.dp,
                                        color = Divider.copy(alpha = 0.55f)
                                    )
                                }
                            }
                        }
                    }
                }

                // 微量营养素网格
                if (showMicronutrients && uiState.micros.isNotEmpty()) {
                    item(key = "micros") {
                        DashboardCard(
                            title = "微量营养素",
                            modifier = Modifier.animateItem(itemFadeInSpec, itemPlacementSpec, itemFadeOutSpec)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                uiState.micros.chunked(2).forEach { row ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        row.forEach { micro ->
                                            Box(modifier = Modifier.weight(1f)) {
                                                BarProgress(
                                                    current = micro.current,
                                                    target = micro.target,
                                                    label = micro.label,
                                                    unit = micro.unit,
                                                    color = Color(0xFFAB47BC),
                                                    mini = true
                                                )
                                            }
                                        }
                                        // 填充空位保证对齐
                                        repeat(2 - row.size) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 底部间距
                item {
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }

        if (showDailyShare && uiState.hasData) {
            val dailyShareData = remember(uiState) {
                DailyShareData(
                    dateStr = uiState.currentDate,
                    totalCalories = uiState.meals.sumOf { it.calories },
                    targetCalories = uiState.targetCalories,
                    percent = uiState.ringPercent,
                    gapLabel = uiState.ringGapLabel,
                    gapAbsText = "${uiState.ringCenterText} kcal",
                    streakDays = uiState.streakDays,
                    macros = uiState.macros,
                    meals = uiState.meals.map { meal ->
                        DailyShareMeal(
                            name = meal.key.displayName,
                            calories = meal.calories,
                            count = meal.count,
                            summary = uiState.mealFoodSummaries[meal.key].orEmpty()
                        )
                    }
                )
            }
            DailyShareSheet(
                data = dailyShareData,
                onDismissRequest = { showDailyShare = false }
            )
        }
    }
}

// ==================== 子组件 ====================

@Composable
private fun EmptyState(onRecord: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Outlined.FoodBank,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = TextPlaceholder
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "这一天还没有饮食记录",
            fontSize = 14.sp,
            color = TextPlaceholder
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = "点击下方按钮开始录入第一餐",
            fontSize = 11.sp,
            color = TextPlaceholder
        )
        Spacer(modifier = Modifier.height(16.dp))
        val ctaInteraction = remember { MutableInteractionSource() }
        val haptic = LocalHapticFeedback.current
        Box(
            modifier = Modifier
                .fluidPress(pressedScale = 0.95f, interactionSource = ctaInteraction)
                .clip(AppShapes.Pill)
                .background(Primary)
                .clickable(interactionSource = ctaInteraction, indication = null) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onRecord()
                }
                .padding(horizontal = 28.dp, vertical = 9.dp)
        ) {
            Text(
                text = "+ 录入",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextInverse
            )
        }
    }
}

@Composable
private fun RingCard(
    percent: Float,
    centerText: String,
    gapLabel: String,
    targetCalories: Double,
    currentCalories: Int,
    streakDays: Int,
    onShareClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val shareInteraction = remember { MutableInteractionSource() }
    val isDark = BgMain.luminance() < 0.5f
    val (dotColor, statusText) = when {
        gapLabel == "超出" -> Warning to "略超目标"
        gapLabel == "已达目标" || percent in 90f..110f ->
            Primary to (if (streakDays >= 2) "已达标 · 连续${streakDays}天" else "今日已达标")
        else ->
            Primary to (if (streakDays >= 2) "连续记录 ${streakDays} 天" else "今日记录中")
    }
    DashboardCard(modifier = modifier) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusDotPill(text = statusText, dotColor = dotColor)
                Row(
                    modifier = Modifier
                        .fluidPress(pressedScale = 0.94f, interactionSource = shareInteraction)
                        .clip(AppShapes.Pill)
                        .background(Primary.copy(alpha = if (isDark) 0.16f else 0.10f))
                        .border(0.5.dp, Primary.copy(alpha = if (isDark) 0.28f else 0.20f), AppShapes.Pill)
                        .clickable(interactionSource = shareInteraction, indication = null) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onShareClick()
                        }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        tint = Primary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "分享打卡",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = Primary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            RingProgress(
                percent = percent,
                centerText = centerText,
                subText = "kcal · $gapLabel",
                size = 156.dp,
                strokeWidth = 10.dp
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                RingLabel(value = "${currentCalories} kcal", numericValue = currentCalories.toDouble(), label = "已摄入 · ${percent.toInt()}%")
                RingLabel(value = "${targetCalories.toInt()} kcal", numericValue = targetCalories, label = "每日目标")
            }
        }
    }
}

@Composable
private fun RingLabel(value: String, numericValue: Double, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        NumericTicker(
            text = value,
            numericValue = numericValue,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )
        Text(
            text = label,
            fontSize = 11.sp,
            color = TextPlaceholder,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
    }
}

@Composable
private fun DashboardCard(
    title: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = AppShapes.Card,
        colors = CardDefaults.cardColors(containerColor = BgCard),
        border = softCardBorder(),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            if (title != null) {
                Text(
                    text = title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
            content()
        }
    }
}

// ==================== 二期：TDEE 参考 ====================

@Composable
private fun AutoCalculatedInfo(tdee: Double, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(AppShapes.Control)
            .background(Primary.copy(alpha = 0.08f))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(
            text = "参考 TDEE：${tdee.toInt()} kcal · 基于身体档案估算",
            fontSize = 11.sp,
            color = Primary
        )
    }
}
