package com.example.nutrition.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.nutrition.domain.constants.NutrientConstants
import com.example.nutrition.domain.model.DayRecords
import com.example.nutrition.domain.model.MealKey
import com.example.nutrition.domain.model.NutritionTargets
import com.example.nutrition.domain.repository.LocalStorageRepository
import com.example.nutrition.domain.usecase.Calculator
import com.example.nutrition.domain.usecase.DateUtils
import com.example.nutrition.domain.usecase.MetabolismCalculator
import com.example.nutrition.domain.usecase.UnitConverter
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * 首页 ViewModel —— 对应小程序 pages/index/index.js
 *
 * 管理数据聚合与日期切换。页面状态收敛为单一 HomeUiState，
 * 目标/当天记录数据由 Repository Flow 自动驱动重算
 */
class HomeViewModel(
    private val repository: LocalStorageRepository
) : ViewModel() {

    // ==================== 聚合数据类 ====================

    data class MacroData(
        val current: Double,
        val target: Double,
        val label: String,
        val unit: String
    )

    data class MicroData(
        val current: Double,
        val target: Double,
        val label: String,
        val unit: String
    )

    data class MealData(
        val key: MealKey,
        val calories: Int,
        val count: Int
    )

    // ==================== UI 状态 ====================

    data class UiState(
        val currentDate: String = DateUtils.today(),
        val isToday: Boolean = true,
        val hasData: Boolean = false,
        val ringPercent: Int = 0,
        val ringCenterText: String = "0",
        val ringGapLabel: String = "还差",
        val targetCalories: Double = 0.0,
        val macros: List<MacroData> = emptyList(),
        val micros: List<MicroData> = emptyList(),
        val meals: List<MealData> = emptyList(),
        val mealFoodSummaries: Map<MealKey, String> = emptyMap(),
        val streakDays: Int = 0,
        val showGuide: Boolean = false,
        // 二期：代谢计算相关展示
        val tdee: Double? = null,
        val isAutoCalculated: Boolean = false,
        val dataError: String? = null,
        val metadataError: String? = null
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private var dataJob: Job? = null
    private var streakJob: Job? = null

    init { loadData() }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun loadData() {
        if (streakJob?.isActive != true) {
            streakJob = viewModelScope.launchWithErrorFeedback("", {}) {
                _uiState.map { it.currentDate }.distinctUntilChanged()
                    .flatMapLatest { date ->
                        val today = DateUtils.today()
                        val end = if (date > today) date else today
                        val start = DateUtils.addDays(date, -90)
                        repository.getRecordsByDateRange(start, end)
                            .catch { emit(emptyMap()) }
                            .map { records -> date to records }
                    }.collect { (date, records) ->
                        val streak = Calculator.calcStreakDays(records, DateUtils.parseDate(date))
                        _uiState.update { state ->
                            if (state.currentDate == date) state.copy(streakDays = streak) else state
                        }
                    }
            }
        }
        if (dataJob?.isActive == true) return
        dataJob = viewModelScope.launchWithErrorFeedback("读取首页数据失败，请重试", {
            _uiState.update { state -> state.copy(dataError = it) }
        }) {
            _uiState.map { it.currentDate }.distinctUntilChanged()
                .flatMapLatest { date ->
                    combine(repository.getTargets(), repository.getDayRecords(date)) { targets, day ->
                        date to (targets to day)
                    }
                }.collect { (date, pair) -> applyHomeData(date, pair.first, pair.second) }
        }
    }

    private suspend fun applyHomeData(
        dateStr: String,
        targetsOrNull: NutritionTargets?,
        dayData: DayRecords
    ) {
        val targets = targetsOrNull ?: NutrientConstants.getDefaultTargets()
        val dayAgg = Calculator.aggregateDay(dayData)
        val gap = Calculator.calcGap(dayAgg.calories.toDouble(), targets.calories)

        _uiState.update { state ->
            state.copy(
                dataError = null,
                isToday = DateUtils.isToday(dateStr),
                hasData = !dayData.isEmpty(),
                // 二期：代谢计算展示
                isAutoCalculated = targets.isAutoCalculated,
                tdee = targets.bodyProfile?.let { MetabolismCalculator.calculateTdee(it) },
                // 热量环形进度
                targetCalories = targets.calories,
                ringPercent = if (targets.calories > 0) {
                    (dayAgg.calories / targets.calories * 100).toInt()
                } else {
                    0
                },
                ringCenterText = UnitConverter.formatForInput(kotlin.math.abs(gap)),
                ringGapLabel = when {
                    gap > 0 -> "超出"
                    gap < 0 -> "还差"
                    else -> "已达目标"
                },
                // 宏量营养素
                macros = listOf(
                    MacroData(dayAgg.protein, targets.protein, "蛋白质", "g"),
                    MacroData(dayAgg.fat, targets.fat, "脂肪", "g"),
                    MacroData(dayAgg.carbs, targets.carbs, "碳水", "g")
                ),
                // 微量营养素
                micros = targets.micronutrients.map { mn ->
                    MicroData(
                        current = dayAgg.micronutrients[mn.key] ?: 0.0,
                        target = mn.target,
                        label = mn.name,
                        unit = mn.unit
                    )
                },
                // 四餐分布
                meals = MealKey.entries.map { mealKey ->
                    val mealAgg = dayAgg.meals[mealKey]
                    MealData(
                        key = mealKey,
                        calories = mealAgg?.calories ?: 0,
                        count = dayData.getMeal(mealKey).size
                    )
                },
                mealFoodSummaries = MealKey.entries.associateWith { mealKey ->
                    dayData.getMeal(mealKey)
                        .map { it.name.trim() }
                        .filter { it.isNotEmpty() }
                        .distinct()
                        .take(2)
                        .joinToString("、")
                }
            )
        }
    }

    /**
     * 检测首次使用并显示引导
     */
    fun checkFirstUse() {
        _uiState.update { it.copy(showGuide = false, metadataError = null) }
    }

    fun onGuideFinish() {
        _uiState.update { it.copy(showGuide = false) }
    }

    // ==================== 日期切换 ====================

    fun pickDate(dateStr: String) {
        _uiState.update { it.copy(currentDate = dateStr) }
    }

    fun prevDay() {
        _uiState.update { it.copy(currentDate = DateUtils.prevDay(it.currentDate)) }
    }

    fun nextDay() {
        _uiState.update { state ->
            val next = DateUtils.nextDay(state.currentDate)
            // 不超过今天
            if (next <= DateUtils.today()) state.copy(currentDate = next) else state
        }
    }
}
