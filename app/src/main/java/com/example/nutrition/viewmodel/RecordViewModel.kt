package com.example.nutrition.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.nutrition.data.local.MealComboRepository
import com.example.nutrition.domain.constants.NutrientConstants
import com.example.nutrition.domain.model.DayRecords
import com.example.nutrition.domain.model.FoodTemplate
import com.example.nutrition.domain.model.MealCombo
import com.example.nutrition.domain.model.MealKey
import com.example.nutrition.domain.model.MealMicro
import com.example.nutrition.domain.model.MealRecord
import com.example.nutrition.domain.model.Resource
import com.example.nutrition.domain.repository.LocalStorageRepository
import com.example.nutrition.domain.usecase.Calculator
import com.example.nutrition.domain.usecase.DailyGoal
import com.example.nutrition.domain.usecase.DateUtils
import com.example.nutrition.domain.usecase.FoodTemplateMapper
import com.example.nutrition.domain.usecase.MealFormValidator
import com.example.nutrition.domain.usecase.UnitConverter
import com.example.nutrition.ui.components.NutrientConstantItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.util.UUID

/**
 * 录入页 ViewModel —— 对应小程序 pages/record/record.js
 *
 * 管理录入表单、记录列表、编辑/删除操作。
 * 页面状态收敛为单一 RecordUiState（StateFlow 驱动，数据层 Flow 自动刷新），
 * 一次性事件（Toast）经 Channel 发送，写操作结果经 Resource 反馈
 */
class RecordViewModel(
    private val repository: LocalStorageRepository,
    private val comboStore: MealComboRepository? = null
) : ViewModel() {

    // ==================== 表单微量营养素行 ====================

    data class FormMicro(
        val key: String,
        val name: String,
        val unit: String,
        val value: String = ""   // 用户输入文本
    )

    // ==================== UI 状态 ====================

    data class UiState(
        val currentMeal: MealKey = MealKey.fromCurrentTime(),
        val currentDate: String = DateUtils.today(),
        // 表单字段
        val foodName: String = "",
        val calories: String = "",
        val kiloJoules: String = "",
        val protein: String = "",
        val fat: String = "",
        val carbs: String = "",
        val formMicronutrients: List<FormMicro> = emptyList(),
        // 重量与每100g基础营养素
        val weight: String = "100",
        val baseCalories: String = "",
        val baseProtein: String = "",
        val baseFat: String = "",
        val baseCarbs: String = "",
        val baseFormMicronutrients: List<FormMicro> = emptyList(),
        // 营养素选择器
        val showNutrientPicker: Boolean = false,
        // 记录列表
        val recordList: List<MealRecord> = emptyList(),
        val isLoadingRecords: Boolean = true,
        // 编辑状态
        val editingId: String? = null,
        // 删除确认弹窗
        val deleteConfirm: DeleteTarget? = null,
        // 食物模板
        val templates: List<FoodTemplate> = emptyList(),
        val templateSuggestions: List<FoodTemplate> = emptyList(),
        val frequentFoods: List<Calculator.FrequentFood> = emptyList(),
        val combos: List<MealCombo> = emptyList(),
        val yesterdaySameMeal: List<MealRecord> = emptyList(),
        val yesterdayMealCalories: Int = 0,
        val suppressSuggestions: Boolean = false,
        val dataError: String? = null,
        val templateError: String? = null
    )

    // 删除确认弹窗（存储快照防止日期/餐次切换导致误删）
    data class DeleteTarget(val id: String, val dateStr: String, val mealKey: MealKey)

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    // 一次性事件（Toast 等）
    private val _events = Channel<UIEvent>(Channel.BUFFERED)
    val events: Flow<UIEvent> = _events.receiveAsFlow()

    private fun sendEvent(event: UIEvent) {
        viewModelScope.launch { _events.send(event) }
    }

    // 编辑中的记录创建时间（不参与渲染，不进 UiState）
    private var editingCreatedAt: String? = null
    private var initialized = false
    private var initialMealArgument: MealKey? = null
    private var initialDateArgument: String? = null
    private var explicitMealSelection = false
    private var formRevision = 0L

    private var recordsJob: Job? = null
    private var templatesJob: Job? = null
    private var recentFoodsJob: Job? = null
    private var yesterdayJob: Job? = null
    private var combosJob: Job? = null

    init {
        loadData()
        // Reuse the already-observed template list for autocomplete.
        viewModelScope.launchWithErrorFeedback("读取食物模板失败，请重试", { sendEvent(UIEvent.ShowToast(it)) }) {
            combine(
                _uiState.map { it.foodName to it.suppressSuggestions }.distinctUntilChanged(),
                _uiState.map { it.templates }.distinctUntilChanged()
            ) { (query, suppress), templates ->
                val trimmed = query.trim()
                if (suppress || trimmed.isEmpty()) emptyList()
                else templates.filter { it.name.contains(trimmed, ignoreCase = true) }.take(5)
            }.collect { suggestions -> _uiState.update { it.copy(templateSuggestions = suggestions) } }
        }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun loadData() {
        if (templatesJob?.isActive != true) {
            templatesJob = viewModelScope.launchWithErrorFeedback("读取食物模板失败，请重试", { message ->
                _uiState.update { it.copy(templateError = message) }
            }) {
                repository.getAllFoodTemplates().collect { templates ->
                    _uiState.update { it.copy(templates = templates, templateError = null) }
                }
            }
        }
        if (recordsJob?.isActive != true) {
            recordsJob = viewModelScope.launchWithErrorFeedback("读取饮食记录失败，请重试", { message ->
                _uiState.update { it.copy(dataError = message, isLoadingRecords = false) }
            }) {
                _uiState.map { it.currentDate to it.currentMeal }.distinctUntilChanged()
                    .flatMapLatest { (date, meal) ->
                        _uiState.update { it.copy(isLoadingRecords = true, dataError = null) }
                        repository.getDayRecords(date).map { Triple(date, meal, it.getMeal(meal)) }
                    }.collect { (date, meal, records) ->
                        _uiState.update { state ->
                            if (state.currentDate == date && state.currentMeal == meal) {
                                state.copy(recordList = records, dataError = null, isLoadingRecords = false)
                            } else state
                        }
                    }
            }
        }
        if (recentFoodsJob?.isActive != true) {
            recentFoodsJob = viewModelScope.launchWithErrorFeedback("", {}) {
                val today = DateUtils.today()
                val start = DateUtils.addDays(today, -14)
                repository.getRecordsByDateRange(start, today)
                    .catch { emit(emptyMap()) }
                    .collect { records ->
                        val top = Calculator.calcFrequentFoods(records, limit = 5)
                        _uiState.update { it.copy(frequentFoods = top) }
                    }
            }
        }
        if (yesterdayJob?.isActive != true) {
            yesterdayJob = viewModelScope.launchWithErrorFeedback("", {}) {
                _uiState.map { it.currentDate to it.currentMeal }.distinctUntilChanged()
                    .flatMapLatest { (date, meal) ->
                        val prevDate = DateUtils.prevDay(date)
                        repository.getDayRecords(prevDate)
                            .catch { emit(DayRecords(prevDate)) }
                            .map { Triple(date, meal, it.getMeal(meal)) }
                    }.collect { (date, meal, records) ->
                        val cal = Calculator.aggregateMeal(records).calories
                        _uiState.update { state ->
                            if (state.currentDate == date && state.currentMeal == meal) {
                                state.copy(yesterdaySameMeal = records, yesterdayMealCalories = cal)
                            } else state
                        }
                    }
            }
        }
        if (comboStore != null && combosJob?.isActive != true) {
            combosJob = viewModelScope.launch {
                comboStore.combos.collect { list ->
                    _uiState.update { it.copy(combos = list) }
                }
            }
        }
    }

    // ==================== 初始化 ====================

    /**
     * 接收从首页传来的选中餐次（可选），保留恢复页面时的未保存表单
     */
    fun initWithMeal(mealKey: MealKey?, date: String? = null) {
        if (initialized && initialMealArgument == mealKey && initialDateArgument == date) return
        initialMealArgument = mealKey
        initialDateArgument = date
        // 仅当底部 Tab 无参切回时保留未保存草稿；从首页卡片携带日期/餐次显式跳转应允许切换目标上下文
        if (initialized && mealKey == null && date == null && hasPendingForm()) return
        val targetDate = date ?: _uiState.value.currentDate
        val targetMeal = mealKey ?: MealKey.fromCurrentTime()
        if (initialized && _uiState.value.editingId != null &&
            (targetDate != _uiState.value.currentDate || targetMeal != _uiState.value.currentMeal)
        ) {
            resetForm()
        }
        initialized = true
        explicitMealSelection = mealKey != null
        _uiState.update { it.withSelection(date = targetDate, meal = targetMeal) }
        loadData()
    }

    private fun UiState.withSelection(date: String = currentDate, meal: MealKey = currentMeal): UiState {
        if (date == currentDate && meal == currentMeal) return this
        return copy(currentDate = date, currentMeal = meal, recordList = emptyList(), isLoadingRecords = true, dataError = null)
    }

    private fun hasPendingForm(): Boolean = _uiState.value.run {
        editingId != null || foodName.isNotBlank() || calories.isNotBlank() ||
            protein.isNotBlank() || fat.isNotBlank() || carbs.isNotBlank() ||
            formMicronutrients.isNotEmpty() || weight != "100"
    }

    // ==================== 日期跳转 ====================

    /**
     * 跳转到指定日期
     */
    fun pickDate(dateStr: String) {
        if (_uiState.value.currentDate == dateStr) return
        if (_uiState.value.editingId != null) {
            formRevision++
            editingCreatedAt = null
            _uiState.update { it.copyEmptyForm().withSelection(date = dateStr) }
        } else {
            _uiState.update { it.withSelection(date = dateStr) }
        }
        loadData()
    }

    // ==================== 时间刷新 ====================

    /**
     * 仅根据当前时间刷新默认餐次（不重置表单），用于页面 resume 时
     */
    fun refreshMealByTime() {
        if (explicitMealSelection || hasPendingForm()) return
        _uiState.update { it.withSelection(meal = MealKey.fromCurrentTime()) }
        loadData()
    }

    // ==================== 餐次切换 ====================

    fun switchMeal(meal: MealKey) {
        explicitMealSelection = true
        if (_uiState.value.currentMeal == meal) return
        formRevision++
        editingCreatedAt = null
        _uiState.update { it.copyEmptyForm().withSelection(meal = meal) }
        loadData()
    }

    // ==================== 日期切换 ====================

    fun prevDay() {
        val prev = DateUtils.prevDay(_uiState.value.currentDate)
        if (_uiState.value.editingId != null) {
            formRevision++
            editingCreatedAt = null
            _uiState.update { it.copyEmptyForm().withSelection(date = prev) }
        } else {
            _uiState.update { it.withSelection(date = prev) }
        }
        loadData()
    }

    fun nextDay() {
        val next = DateUtils.nextDay(_uiState.value.currentDate)
        if (next > DateUtils.today()) return
        if (_uiState.value.editingId != null) {
            formRevision++
            editingCreatedAt = null
            _uiState.update { it.copyEmptyForm().withSelection(date = next) }
        } else {
            _uiState.update { it.withSelection(date = next) }
        }
        loadData()
    }

    // ==================== 表单输入 ====================

    fun onNameInput(value: String) {
        formRevision++
        _uiState.update { it.copy(foodName = value, suppressSuggestions = false) }
    }

    fun onCaloriesInput(value: String) {
        formRevision++
        _uiState.update { state ->
            state.copy(
                calories = value,
                kiloJoules = UnitConverter.caloriesToKiloJoules(value)
            ).withBaseFromActuals()
        }
    }

    fun onKiloJoulesInput(value: String) {
        formRevision++
        _uiState.update { state ->
            state.copy(
                kiloJoules = value,
                calories = UnitConverter.kiloJoulesToCalories(value)
            ).withBaseFromActuals()
        }
    }

    fun onProteinInput(value: String) {
        formRevision++
        _uiState.update { it.copy(protein = value).withBaseFromActuals() }
    }

    fun onFatInput(value: String) {
        formRevision++
        _uiState.update { it.copy(fat = value).withBaseFromActuals() }
    }

    fun onCarbsInput(value: String) {
        formRevision++
        _uiState.update { it.copy(carbs = value).withBaseFromActuals() }
    }

    fun onWeightInput(value: String) {
        formRevision++
        _uiState.update { it.copy(weight = value).withActualsFromBase() }
    }

    /** 按当前重量，将实际摄入值换算为每100g基准值 */
    private fun UiState.withBaseFromActuals(): UiState {
        val w = weight.toDoubleOrNull() ?: 100.0
        if (!w.isFinite() || w <= 0) return this
        return copy(
            baseCalories = calories.toDoubleOrNull()
                ?.takeIf { it.isFinite() }
                ?.let { UnitConverter.formatForInput(it * 100 / w) } ?: "",
            baseProtein = protein.toDoubleOrNull()
                ?.takeIf { it.isFinite() }
                ?.let { UnitConverter.formatForInput(it * 100 / w) } ?: "",
            baseFat = fat.toDoubleOrNull()
                ?.takeIf { it.isFinite() }
                ?.let { UnitConverter.formatForInput(it * 100 / w) } ?: "",
            baseCarbs = carbs.toDoubleOrNull()
                ?.takeIf { it.isFinite() }
                ?.let { UnitConverter.formatForInput(it * 100 / w) } ?: "",
            baseFormMicronutrients = formMicronutrients.map { actual ->
                val base = if (actual.value.isEmpty()) "" else {
                    actual.value.toDoubleOrNull()
                        ?.takeIf { it.isFinite() }
                        ?.let { UnitConverter.formatForInput(it * 100 / w) } ?: ""
                }
                actual.copy(value = base)
            }
        )
    }

    /** 按当前重量，将每100g基准值换算为实际摄入值 */
    private fun UiState.withActualsFromBase(): UiState {
        val w = weight.toDoubleOrNull() ?: 100.0
        if (!w.isFinite() || w <= 0) return this
        val newCalories = baseCalories.toDoubleOrNull()
            ?.let { UnitConverter.formatForInput(it * w / 100) } ?: calories
        return copy(
            calories = newCalories,
            kiloJoules = UnitConverter.caloriesToKiloJoules(newCalories),
            protein = baseProtein.toDoubleOrNull()
                ?.let { UnitConverter.formatForInput(it * w / 100) } ?: protein,
            fat = baseFat.toDoubleOrNull()
                ?.let { UnitConverter.formatForInput(it * w / 100) } ?: fat,
            carbs = baseCarbs.toDoubleOrNull()
                ?.let { UnitConverter.formatForInput(it * w / 100) } ?: carbs,
            formMicronutrients = baseFormMicronutrients.map { base ->
                val actual = if (base.value.isEmpty()) "" else {
                    base.value.toDoubleOrNull()
                        ?.let { UnitConverter.formatForInput(it * w / 100) } ?: ""
                }
                base.copy(value = actual)
            }
        )
    }

    // ==================== 营养素选择器 ====================

    fun toggleNutrientPicker() {
        _uiState.update { it.copy(showNutrientPicker = !it.showNutrientPicker) }
    }

    fun dismissNutrientPicker() {
        _uiState.update { it.copy(showNutrientPicker = false) }
    }

    fun addMicronutrient(item: NutrientConstantItem) {
        formRevision++
        _uiState.update { state ->
            // 防止重复添加
            if (state.formMicronutrients.any { it.key == item.key }) return@update state
            val micro = FormMicro(key = item.key, name = item.name, unit = item.unit)
            state.copy(
                formMicronutrients = state.formMicronutrients + micro,
                baseFormMicronutrients = state.baseFormMicronutrients + micro,
                showNutrientPicker = false
            )
        }
    }

    fun onMicroValueInput(index: Int, value: String) {
        formRevision++
        _uiState.update { state ->
            if (index !in state.formMicronutrients.indices) return@update state
            val micros = state.formMicronutrients.toMutableList()
            micros[index] = micros[index].copy(value = value)
            state.copy(formMicronutrients = micros).withBaseFromActuals()
        }
    }

    fun deleteMicronutrient(index: Int) {
        formRevision++
        _uiState.update { state ->
            if (index !in state.formMicronutrients.indices) return@update state
            val key = state.formMicronutrients[index].key
            state.copy(
                formMicronutrients = state.formMicronutrients.filterIndexed { i, _ -> i != index },
                baseFormMicronutrients = state.baseFormMicronutrients.filter { it.key != key }
            )
        }
    }

    // ==================== 保存记录 ====================

    fun saveRecord() {
        val revision = formRevision
        val state = _uiState.value
        val error = MealFormValidator.validate(
            calories = state.calories,
            protein = state.protein,
            fat = state.fat,
            carbs = state.carbs,
            micros = state.formMicronutrients.map {
                MealFormValidator.MicroInput(name = it.name, value = it.value)
            },
            weight = state.weight.trim()
        )
        if (error != null) {
            sendEvent(UIEvent.ShowToast(error))
            return
        }

        val cal = state.calories.toDouble()
        val pro = state.protein.toDoubleOrNull() ?: 0.0
        val f = state.fat.toDoubleOrNull() ?: 0.0
        val c = state.carbs.toDoubleOrNull() ?: 0.0

        // 构造微量营养素列表（只保留有值的）
        val micros = state.formMicronutrients
            .filter { it.value.isNotBlank() }
            .map { MealMicro(key = it.key, value = it.value.toDouble()) }

        val now = Instant.now().toString()
        val record = MealRecord(
            id = state.editingId ?: UUID.randomUUID().toString(),
            name = state.foodName.trim(),
            calories = cal,
            protein = pro,
            fat = f,
            carbs = c,
            micronutrients = micros,
            weightGrams = state.weight.trim().takeIf { it.isNotEmpty() }?.toDouble() ?: 100.0,
            createdAt = editingCreatedAt ?: now
        )

        val isEdit = state.editingId != null
        val editingId = state.editingId
        val currentDate = state.currentDate
        val currentMeal = state.currentMeal

        viewModelScope.launchWithErrorFeedback("操作失败，请重试", { sendEvent(UIEvent.ShowToast(it)) }) {
            val result = if (isEdit) {
                repository.updateRecord(currentDate, currentMeal, editingId!!, record)
            } else {
                repository.addRecord(currentDate, currentMeal, record)
            }

            if (result is Resource.Error) {
                sendEvent(UIEvent.ShowToast(result.message))
                return@launchWithErrorFeedback
            }

            val feedback = savedFeedback(currentDate)
            if (revision != formRevision) {
                sendEvent(feedback)
                return@launchWithErrorFeedback
            }

            resetForm()
            sendEvent(feedback)
        }
    }

    /** A feedback read failure cannot change a completed write into a save error. */
    private suspend fun savedFeedback(date: String): UIEvent.SaveSuccess {
        if (!DateUtils.isToday(date)) return UIEvent.SaveSuccess()
        return try {
            val targets = repository.getTargets().first() ?: NutrientConstants.getDefaultTargets()
            val goal = DailyGoal.evaluate(repository.getDayRecords(date).first(), targets)
            UIEvent.SaveSuccess(date, goal.macrosComplete, goal.dayComplete)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            UIEvent.SaveSuccess()
        }
    }

    // ==================== 编辑记录 ====================

    fun editRecord(recordId: String) {
        formRevision++
        val record = _uiState.value.recordList.find { it.id == recordId } ?: return
        val safeWeight = record.weightGrams.takeIf { it.isFinite() && it > 0.0 } ?: 100.0

        editingCreatedAt = record.createdAt
        val caloriesText = UnitConverter.formatForInput(record.calories)
        _uiState.update {
            it.copy(
                foodName = record.name,
                weight = UnitConverter.formatForInput(safeWeight),
                calories = caloriesText,
                kiloJoules = UnitConverter.caloriesToKiloJoules(caloriesText),
                protein = if (record.protein > 0) UnitConverter.formatForInput(record.protein) else "",
                fat = if (record.fat > 0) UnitConverter.formatForInput(record.fat) else "",
                carbs = if (record.carbs > 0) UnitConverter.formatForInput(record.carbs) else "",
                baseCalories = UnitConverter.formatForInput(record.calories / safeWeight * 100),
                baseProtein = UnitConverter.formatForInput(record.protein / safeWeight * 100),
                baseFat = UnitConverter.formatForInput(record.fat / safeWeight * 100),
                baseCarbs = UnitConverter.formatForInput(record.carbs / safeWeight * 100),
                formMicronutrients = record.micronutrients.map { mn ->
                    val config = NutrientConstants.MICROS.find { config -> config.key == mn.key }
                    FormMicro(
                        key = mn.key,
                        name = config?.name ?: mn.key,
                        unit = config?.unit ?: "",
                        value = UnitConverter.formatForInput(mn.value)
                    )
                },
                baseFormMicronutrients = record.micronutrients.map { mn ->
                    val config = NutrientConstants.MICROS.find { config -> config.key == mn.key }
                    FormMicro(
                        key = mn.key,
                        name = config?.name ?: mn.key,
                        unit = config?.unit ?: "",
                        value = UnitConverter.formatForInput(mn.value / safeWeight * 100)
                    )
                },
                editingId = record.id,
                suppressSuggestions = true,
                templateSuggestions = emptyList()
            )
        }
    }

    fun cancelEdit() {
        resetForm()
    }

    // ==================== 删除记录 ====================

    fun requestDelete(recordId: String) {
        _uiState.update { state ->
            state.copy(
                deleteConfirm = DeleteTarget(
                    id = recordId,
                    dateStr = state.currentDate,
                    mealKey = state.currentMeal
                )
            )
        }
    }

    fun confirmDelete() {
        val target = _uiState.value.deleteConfirm ?: return
        _uiState.update { it.copy(deleteConfirm = null) }

        viewModelScope.launchWithErrorFeedback("操作失败，请重试", { sendEvent(UIEvent.ShowToast(it)) }) {
            val result = repository.deleteRecord(target.dateStr, target.mealKey, target.id)
            when (result) {
                is Resource.Error -> sendEvent(UIEvent.ShowToast(result.message))
                is Resource.Success -> {
                    if (_uiState.value.editingId == target.id) {
                        resetForm()
                    }
                    sendEvent(UIEvent.ShowToast("已删除"))
                }
            }
        }
    }

    fun dismissDelete() {
        _uiState.update { it.copy(deleteConfirm = null) }
    }

    // ==================== 模板自动补全 ====================

    fun applyTemplate(template: FoodTemplate) {
        formRevision++
        _uiState.update { state ->
            val validWeight = state.weight.toDoubleOrNull()?.let { it.isFinite() && it > 0.0 } == true
            state.copy(
                foodName = template.name,
                baseCalories = UnitConverter.formatForInput(template.calories),
                baseProtein = UnitConverter.formatForInput(template.protein),
                baseFat = UnitConverter.formatForInput(template.fat),
                baseCarbs = UnitConverter.formatForInput(template.carbs),
                baseFormMicronutrients = template.micronutrients.map { micro ->
                    val config = NutrientConstants.MICROS.find { it.key == micro.key }
                    FormMicro(
                        key = micro.key,
                        name = config?.name ?: micro.key,
                        unit = config?.unit ?: "",
                        value = UnitConverter.formatForInput(micro.value)
                    )
                },
                weight = if (validWeight) state.weight else "100",
                suppressSuggestions = true,
                templateSuggestions = emptyList()
            ).withActualsFromBase()
        }
    }

    fun clearTemplateSuggestions() {
        _uiState.update { it.copy(suppressSuggestions = true, templateSuggestions = emptyList()) }
    }

    // ==================== 极速记餐：最近常吃 & 复用昨日同餐 ====================

    fun applyRecentFood(record: MealRecord) {
        formRevision++
        editingCreatedAt = null
        val safeWeight = record.weightGrams.takeIf { it.isFinite() && it > 0.0 } ?: 100.0
        val caloriesText = UnitConverter.formatForInput(record.calories)
        _uiState.update {
            it.copy(
                foodName = record.name,
                weight = UnitConverter.formatForInput(safeWeight),
                calories = caloriesText,
                kiloJoules = UnitConverter.caloriesToKiloJoules(caloriesText),
                protein = if (record.protein > 0) UnitConverter.formatForInput(record.protein) else "",
                fat = if (record.fat > 0) UnitConverter.formatForInput(record.fat) else "",
                carbs = if (record.carbs > 0) UnitConverter.formatForInput(record.carbs) else "",
                baseCalories = UnitConverter.formatForInput(record.calories / safeWeight * 100),
                baseProtein = UnitConverter.formatForInput(record.protein / safeWeight * 100),
                baseFat = UnitConverter.formatForInput(record.fat / safeWeight * 100),
                baseCarbs = UnitConverter.formatForInput(record.carbs / safeWeight * 100),
                formMicronutrients = record.micronutrients.map { mn ->
                    val config = NutrientConstants.MICROS.find { cfg -> cfg.key == mn.key }
                    FormMicro(
                        key = mn.key,
                        name = config?.name ?: mn.key,
                        unit = config?.unit ?: "",
                        value = UnitConverter.formatForInput(mn.value)
                    )
                },
                baseFormMicronutrients = record.micronutrients.map { mn ->
                    val config = NutrientConstants.MICROS.find { cfg -> cfg.key == mn.key }
                    FormMicro(
                        key = mn.key,
                        name = config?.name ?: mn.key,
                        unit = config?.unit ?: "",
                        value = UnitConverter.formatForInput(mn.value / safeWeight * 100)
                    )
                },
                editingId = null,
                suppressSuggestions = true,
                templateSuggestions = emptyList()
            )
        }
    }

    fun copyYesterdayMeal() {
        val state = _uiState.value
        val items = state.yesterdaySameMeal
        if (items.isEmpty()) return
        val targetDate = state.currentDate
        val targetMeal = state.currentMeal

        viewModelScope.launchWithErrorFeedback("复用失败，请重试", { sendEvent(UIEvent.ShowToast(it)) }) {
            var copied = 0
            for (item in items) {
                val cloned = item.copy(
                    id = UUID.randomUUID().toString(),
                    createdAt = Instant.now().toString()
                )
                val result = repository.addRecord(targetDate, targetMeal, cloned)
                if (result is Resource.Error) {
                    sendEvent(UIEvent.ShowToast(result.message))
                    return@launchWithErrorFeedback
                }
                copied++
            }
            sendEvent(UIEvent.ShowToast("已复用昨日${targetMeal.displayName}（${copied} 项）"))
        }
    }

    // ==================== 组合餐 / 套餐 ====================

    fun saveCurrentMealAsCombo(rawName: String) {
        val store = comboStore ?: return
        val name = rawName.trim()
        if (name.isEmpty()) {
            sendEvent(UIEvent.ShowToast("请输入套餐名称"))
            return
        }
        val items = _uiState.value.recordList
        if (items.isEmpty()) {
            sendEvent(UIEvent.ShowToast("当前餐次暂无记录可保存"))
            return
        }
        val snapshot = items.map { it.copy(id = UUID.randomUUID().toString()) }
        store.saveCombo(name, snapshot)
        sendEvent(UIEvent.ShowToast("已保存套餐「$name」"))
    }

    fun applyCombo(combo: MealCombo) {
        val state = _uiState.value
        val items = combo.items
        if (items.isEmpty()) return
        val targetDate = state.currentDate
        val targetMeal = state.currentMeal

        viewModelScope.launchWithErrorFeedback("录入套餐失败，请重试", { sendEvent(UIEvent.ShowToast(it)) }) {
            var copied = 0
            for (item in items) {
                val cloned = item.copy(
                    id = UUID.randomUUID().toString(),
                    createdAt = Instant.now().toString()
                )
                val result = repository.addRecord(targetDate, targetMeal, cloned)
                if (result is Resource.Error) {
                    sendEvent(UIEvent.ShowToast(result.message))
                    return@launchWithErrorFeedback
                }
                copied++
            }
            sendEvent(UIEvent.ShowToast("已录入套餐「${combo.name}」（${copied} 项）"))
        }
    }

    fun deleteCombo(comboId: String) {
        comboStore?.deleteCombo(comboId)
        sendEvent(UIEvent.ShowToast("已删除套餐"))
    }

    // ==================== 重置表单 ====================

    private fun resetForm() {
        formRevision++
        editingCreatedAt = null
        _uiState.update { it.copyEmptyForm() }
    }

    private fun UiState.copyEmptyForm(): UiState = copy(
        foodName = "",
        calories = "",
        kiloJoules = "",
        protein = "",
        fat = "",
        carbs = "",
        formMicronutrients = emptyList(),
        weight = "100",
        baseCalories = "",
        baseProtein = "",
        baseFat = "",
        baseCarbs = "",
        baseFormMicronutrients = emptyList(),
        editingId = null,
        suppressSuggestions = true,
        templateSuggestions = emptyList()
    )
}
