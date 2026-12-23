package com.example.nutrition.viewmodel

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.nutrition.domain.constants.NutrientConstants
import com.example.nutrition.domain.model.ActivityLevel
import com.example.nutrition.domain.model.BodyProfile
import com.example.nutrition.domain.model.Gender
import com.example.nutrition.domain.model.MicronutrientTarget
import com.example.nutrition.domain.model.NutritionTargets
import com.example.nutrition.domain.model.Resource
import com.example.nutrition.domain.repository.LocalStorageRepository
import com.example.nutrition.domain.usecase.BackupManager
import com.example.nutrition.domain.usecase.MetabolismCalculator
import com.example.nutrition.domain.usecase.UnitConverter
import com.example.nutrition.ui.components.NutrientConstantItem
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import kotlin.math.roundToInt

/**
 * 设置页 ViewModel —— 对应小程序 pages/settings/settings.js
 *
 * 管理目标设置表单、数据导出/导入、清空数据、存储状态。
 * 页面状态收敛为单一 UiState，写操作结果经 Resource 反馈，
 * 一次性提示经 Channel 发送
 */
class SettingsViewModel(
    private val repository: LocalStorageRepository,
    private val backupManager: BackupManager
) : ViewModel() {

    // ==================== 微量营养素目标行 ====================

    data class MicroTargetRow(
        val key: String,
        val name: String,
        val unit: String,
        val target: String   // 用户输入文本
    )

    // ==================== 存储状态 ====================

    data class StorageInfo(
        val currentKB: String,
        val limitKB: String,
        val ratio: Int
    )

    // ==================== UI 状态 ====================

    data class UiState(
        // 宏量目标表单
        val calories: String = "",
        val protein: String = "",
        val fat: String = "",
        val carbs: String = "",
        // 身体档案表单
        val gender: Gender? = null,
        val age: String = "",
        val height: String = "",
        val weight: String = "",
        val activityLevel: ActivityLevel? = null,
        // 计算结果预览
        val showCalcDialog: Boolean = false,
        val calcResult: MetabolismCalculator.Result? = null,
        // 微量目标列表
        val micronutrients: List<MicroTargetRow> = emptyList(),
        // 营养素选择器
        val showNutrientPicker: Boolean = false,
        // 导入弹窗
        val showImportModal: Boolean = false,
        val importText: String = "",
        val importPreview: BackupManager.BackupPreview? = null,
        val showPreview: Boolean = false,
        val importError: String = "",
        // 存储状态
        val storageInfo: StorageInfo? = null,
        // 清空确认
        val showClearConfirm: Boolean = false,
        val targetsError: String? = null
    )

    /** 版本信息（静态） */
    val version: String = NutrientConstants.APP_VERSION

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    // 一次性事件（Toast 等）
    private val _events = Channel<UIEvent>(Channel.BUFFERED)
    val events: Flow<UIEvent> = _events.receiveAsFlow()

    private fun sendEvent(event: UIEvent) {
        viewModelScope.launch { _events.send(event) }
    }

    // 当前是否由自动计算产生（用于保存时标记）
    private var isAutoCalculatedFlag: Boolean = false
    private var targetsLoaded = false
    private var targetsJob: Job? = null
    private var formRevision = 0L
    private val fieldRevisions = mutableMapOf<String, Long>()

    private fun markFieldEdited(field: String) {
        formRevision++
        fieldRevisions[field] = formRevision
    }

    // ==================== 初始化 ====================

    fun initialize() {
        if (!targetsLoaded && targetsJob?.isActive != true) loadTargets()
        loadStorageStatus()
    }

    // ==================== 目标值加载 ====================

    fun loadTargets() {
        targetsJob?.cancel()
        val revision = if (!targetsLoaded && _uiState.value.targetsError != null) -1L else formRevision
        targetsJob = viewModelScope.launchWithErrorFeedback("读取目标配置失败，请重试", { message ->
            _uiState.update { it.copy(targetsError = message) }
        }) {
            val targets = repository.getTargets().first() ?: NutrientConstants.getDefaultTargets()
            targetsLoaded = true
            _uiState.update { it.copy(targetsError = null) }
            val profile = targets.bodyProfile
            fun edited(field: String) = (fieldRevisions[field] ?: Long.MIN_VALUE) > revision
            _uiState.update { state ->
                state.copy(
                    calories = if (edited("calories")) state.calories else UnitConverter.formatForInput(targets.calories),
                    protein = if (edited("protein")) state.protein else UnitConverter.formatForInput(targets.protein),
                    fat = if (edited("fat")) state.fat else UnitConverter.formatForInput(targets.fat),
                    carbs = if (edited("carbs")) state.carbs else UnitConverter.formatForInput(targets.carbs),
                    micronutrients = if (edited("micronutrients")) state.micronutrients else targets.micronutrients.map { mn ->
                        MicroTargetRow(mn.key, mn.name, mn.unit, UnitConverter.formatForInput(mn.target))
                    },
                    gender = if (edited("gender")) state.gender else profile?.gender,
                    age = if (edited("age")) state.age else profile?.age?.toString() ?: "",
                    height = if (edited("height")) state.height else profile?.heightCm?.toString() ?: "",
                    weight = if (edited("weight")) state.weight else profile?.weightKg?.let(UnitConverter::formatForInput) ?: "",
                    activityLevel = if (edited("activityLevel")) state.activityLevel else profile?.activityLevel
                )
            }
            if (listOf("calories", "protein", "fat", "carbs").none { edited(it) }) {
                isAutoCalculatedFlag = targets.isAutoCalculated
            }
        }
    }

    private fun loadStorageStatus() {
        viewModelScope.launchWithErrorFeedback("操作失败，请重试", { sendEvent(UIEvent.ShowToast(it)) }) {
            val status = repository.getStorageStatus()
            val sizeKb = (status.currentSize + 1023) / 1024
            _uiState.update {
                it.copy(
                    storageInfo = StorageInfo(
                        currentKB = sizeKb.toString(),
                        limitKB = "",
                        ratio = 0
                    )
                )
            }
        }
    }

    // ==================== 表单输入 ====================

    fun onCaloriesInput(value: String) {
        markFieldEdited("calories")
        _uiState.update { it.copy(calories = value) }
    }
    fun onProteinInput(value: String) {
        markFieldEdited("protein")
        _uiState.update { it.copy(protein = value) }
    }
    fun onFatInput(value: String) {
        markFieldEdited("fat")
        _uiState.update { it.copy(fat = value) }
    }
    fun onCarbsInput(value: String) {
        markFieldEdited("carbs")
        _uiState.update { it.copy(carbs = value) }
    }

    fun onGenderInput(value: Gender) {
        markFieldEdited("gender")
        _uiState.update { it.copy(gender = value) }
    }
    fun onAgeInput(value: String) {
        markFieldEdited("age")
        _uiState.update { it.copy(age = value) }
    }
    fun onHeightInput(value: String) {
        markFieldEdited("height")
        _uiState.update { it.copy(height = value) }
    }
    fun onWeightInput(value: String) {
        markFieldEdited("weight")
        _uiState.update { it.copy(weight = value) }
    }
    fun onActivityLevelInput(value: ActivityLevel) {
        markFieldEdited("activityLevel")
        _uiState.update { it.copy(activityLevel = value) }
    }

    // ==================== 身体档案计算 ====================

    /**
     * 根据当前身体档案表单计算推荐目标
     */
    fun calculateRecommendations() {
        val state = _uiState.value
        val hasAny = state.gender != null || state.age.isNotBlank() ||
            state.height.isNotBlank() || state.weight.isNotBlank() || state.activityLevel != null
        if (!hasAny) {
            sendEvent(UIEvent.ShowToast("请完整填写身体档案信息"))
            return
        }
        val profileError = validatePartialBodyProfile(state)
        if (profileError != null) {
            sendEvent(UIEvent.ShowToast(profileError))
            return
        }
        val profile = buildBodyProfileOrNull(state)
        if (profile == null) {
            sendEvent(UIEvent.ShowToast("请完整填写身体档案信息"))
            return
        }
        val micros = state.micronutrients.map { mn ->
            MicronutrientTarget(
                key = mn.key,
                name = mn.name,
                unit = mn.unit,
                target = mn.target.toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0
            )
        }
        _uiState.update {
            it.copy(
                calcResult = MetabolismCalculator.calculate(profile, micros),
                showCalcDialog = true
            )
        }
    }

    /**
     * 将计算出的推荐目标填充到表单
     */
    fun applyCalculatedTargets() {
        val result = _uiState.value.calcResult ?: return
        listOf("calories", "protein", "fat", "carbs").forEach(::markFieldEdited)
        val targets = result.targets
        isAutoCalculatedFlag = true

        _uiState.update {
            it.copy(
                calories = UnitConverter.formatForInput(targets.calories),
                protein = UnitConverter.formatForInput(targets.protein),
                fat = UnitConverter.formatForInput(targets.fat),
                carbs = UnitConverter.formatForInput(targets.carbs),
                calcResult = null,
                showCalcDialog = false
            )
        }
        sendEvent(UIEvent.ShowToast("已填充推荐值，请保存"))
    }

    fun dismissCalcDialog() {
        _uiState.update { it.copy(showCalcDialog = false, calcResult = null) }
    }

    private fun validatePartialBodyProfile(state: UiState): String? {
        val hasAny = state.gender != null || state.age.isNotBlank() ||
            state.height.isNotBlank() || state.weight.isNotBlank() || state.activityLevel != null
        if (!hasAny) return null
        if (state.gender == null) return "请选择性别"
        val ageValue = state.age.trim().toIntOrNull()
        if (ageValue == null || ageValue !in 1..120) return "请输入有效年龄（1-120岁）"
        val heightValue = state.height.trim().toDoubleOrNull()?.takeIf { it.isFinite() }?.roundToInt()
        if (heightValue == null || heightValue !in 50..300) return "请输入有效身高（50-300cm）"
        val weightValue = state.weight.trim().toDoubleOrNull()
        if (weightValue == null || !weightValue.isFinite() || weightValue <= 0.0 || weightValue > 500.0) {
            return "请输入有效体重（0-500kg）"
        }
        if (state.activityLevel == null) return "请选择活动量"
        return null
    }

    private fun buildBodyProfileOrNull(state: UiState): BodyProfile? {
        val selectedGender = state.gender ?: return null
        val ageValue = state.age.trim().toIntOrNull() ?: return null
        val heightValue = state.height.trim().toDoubleOrNull()?.takeIf { it.isFinite() }?.roundToInt() ?: return null
        val weightValue = state.weight.trim().toDoubleOrNull() ?: return null
        val activity = state.activityLevel ?: return null

        if (ageValue !in 1..120 ||
            heightValue !in 50..300 ||
            !weightValue.isFinite() || weightValue <= 0.0 || weightValue > 500.0
        ) {
            return null
        }

        return BodyProfile(
            gender = selectedGender,
            age = ageValue,
            heightCm = heightValue,
            weightKg = weightValue,
            activityLevel = activity
        )
    }

    // ==================== 微量营养素增删 ====================

    fun openNutrientPicker() {
        _uiState.update { it.copy(showNutrientPicker = true) }
    }

    fun dismissNutrientPicker() {
        _uiState.update { it.copy(showNutrientPicker = false) }
    }

    fun addMicronutrient(item: NutrientConstantItem) {
        markFieldEdited("micronutrients")
        _uiState.update { state ->
            if (state.micronutrients.any { it.key == item.key }) return@update state
            state.copy(
                micronutrients = state.micronutrients + MicroTargetRow(
                    key = item.key,
                    name = item.name,
                    unit = item.unit,
                    target = UnitConverter.formatForInput(item.target)
                ),
                showNutrientPicker = false
            )
        }
    }

    fun onMicroTargetInput(index: Int, value: String) {
        markFieldEdited("micronutrients")
        _uiState.update { state ->
            if (index !in state.micronutrients.indices) return@update state
            val list = state.micronutrients.toMutableList()
            list[index] = list[index].copy(target = value)
            state.copy(micronutrients = list)
        }
    }

    fun deleteMicronutrient(index: Int) {
        markFieldEdited("micronutrients")
        _uiState.update { state ->
            if (index !in state.micronutrients.indices) return@update state
            state.copy(micronutrients = state.micronutrients.filterIndexed { i, _ -> i != index })
        }
    }

    // ==================== 保存目标 ====================

    fun saveTargets() {
        if (!targetsLoaded || targetsJob?.isActive == true || _uiState.value.targetsError != null) {
            sendEvent(UIEvent.ShowToast("请先完成目标配置的读取，失败时点击重试"))
            return
        }
        val state = _uiState.value

        // 校验宏量
        val cal = state.calories.trim().toDoubleOrNull()
        if (cal == null || !cal.isFinite() || cal <= 0) {
            sendEvent(UIEvent.ShowToast("热量目标需为正数")); return
        }
        if (cal > 10000) {
            sendEvent(UIEvent.ShowToast("热量目标不应超过 10000")); return
        }

        val pro = state.protein.trim().toDoubleOrNull()
        if (pro == null || !pro.isFinite() || pro <= 0) {
            sendEvent(UIEvent.ShowToast("蛋白质目标需为正数")); return
        }

        val f = state.fat.trim().toDoubleOrNull()
        if (f == null || !f.isFinite() || f <= 0) {
            sendEvent(UIEvent.ShowToast("脂肪目标需为正数")); return
        }

        val c = state.carbs.trim().toDoubleOrNull()
        if (c == null || !c.isFinite() || c <= 0) {
            sendEvent(UIEvent.ShowToast("碳水目标需为正数")); return
        }

        if (pro > 500 || f > 500 || c > 500) {
            sendEvent(UIEvent.ShowToast("营养素目标不应超过 500g")); return
        }

        // 若填写了部分身体档案但存在未填完/超界项，阻止静默丢失已有档案
        val profileError = validatePartialBodyProfile(state)
        if (profileError != null) {
            sendEvent(UIEvent.ShowToast(profileError)); return
        }

        // 校验微量
        val micros = mutableListOf<MicronutrientTarget>()
        for (mn in state.micronutrients) {
            val target = mn.target.trim().toDoubleOrNull()
            if (target == null || !target.isFinite() || target <= 0) {
                sendEvent(UIEvent.ShowToast("${mn.name}目标需为正数")); return
            }
            if (target > 100000) {
                sendEvent(UIEvent.ShowToast("${mn.name}目标数值过大")); return
            }
            micros.add(
                MicronutrientTarget(
                    key = mn.key, name = mn.name, unit = mn.unit, target = target
                )
            )
        }

        val bodyProfile = buildBodyProfileOrNull(state)
        val targets = NutritionTargets(
            calories = cal,
            protein = pro,
            fat = f,
            carbs = c,
            micronutrients = micros,
            updatedAt = Instant.now().toString(),
            bodyProfile = bodyProfile,
            isAutoCalculated = isAutoCalculatedFlag && bodyProfile != null
        )

        viewModelScope.launchWithErrorFeedback("操作失败，请重试", { sendEvent(UIEvent.ShowToast(it)) }) {
            when (val result = repository.setTargets(targets)) {
                is Resource.Error -> sendEvent(UIEvent.ShowToast(result.message))
                is Resource.Success -> sendEvent(UIEvent.ShowToast("已保存"))
            }
        }
    }

    // ==================== 数据导出 ====================

    fun exportData(context: Context) {
        viewModelScope.launchWithErrorFeedback("操作失败，请重试", { sendEvent(UIEvent.ShowToast(it)) }) {
            if (repository.getTargets().first() == null) {
                repository.setTargets(NutrientConstants.getDefaultTargets())
            }
            if (repository.getMeta().first() == null) {
                repository.setMeta(NutrientConstants.getDefaultMeta())
            }
            val result = backupManager.exportData()
            if (!result.success) {
                sendEvent(UIEvent.ShowToast(result.error.ifEmpty { "导出失败" }))
                return@launchWithErrorFeedback
            }
            loadStorageStatus()
            try {
                val clipboard =
                    context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("备份数据", result.json))
                sendEvent(UIEvent.ShowToast("已复制到剪贴板"))
            } catch (e: Exception) {
                sendEvent(UIEvent.ShowToast("复制失败"))
            }
        }
    }

    /**
     * 通过 SAF 系统文件选择器导出 JSON 备份文件
     */
    fun exportJsonToUri(context: Context, uri: Uri) {
        viewModelScope.launchWithErrorFeedback("导出文件失败，请重试", { sendEvent(UIEvent.ShowToast(it)) }) {
            if (repository.getTargets().first() == null) {
                repository.setTargets(NutrientConstants.getDefaultTargets())
            }
            if (repository.getMeta().first() == null) {
                repository.setMeta(NutrientConstants.getDefaultMeta())
            }
            val result = backupManager.exportData()
            if (!result.success) {
                sendEvent(UIEvent.ShowToast(result.error.ifEmpty { "导出失败" }))
                return@launchWithErrorFeedback
            }
            val out = context.contentResolver.openOutputStream(uri)
            if (out == null) {
                sendEvent(UIEvent.ShowToast("无法写入所选文件"))
                return@launchWithErrorFeedback
            }
            out.use { it.write(result.json.toByteArray(Charsets.UTF_8)) }
            loadStorageStatus()
            sendEvent(UIEvent.ShowToast("已导出 JSON 备份文件"))
        }
    }

    /**
     * 通过 SAF 系统文件选择器读取 JSON 备份并打开预览
     */
    fun importJsonFromUri(context: Context, uri: Uri) {
        viewModelScope.launchWithErrorFeedback("读取文件失败，请重试", { sendEvent(UIEvent.ShowToast(it)) }) {
            val input = context.contentResolver.openInputStream(uri)
            if (input == null) {
                sendEvent(UIEvent.ShowToast("无法打开所选文件"))
                return@launchWithErrorFeedback
            }
            val text = input.use { stream ->
                val bytes = stream.readBytes()
                if (bytes.size > 10 * 1024 * 1024) {
                    sendEvent(UIEvent.ShowToast("备份文件过大（超过 10MB）"))
                    return@launchWithErrorFeedback
                }
                bytes.toString(Charsets.UTF_8)
            }
            val result = backupManager.previewData(text)
            if (!result.valid) {
                _uiState.update {
                    it.copy(
                        showImportModal = true,
                        importText = text,
                        showPreview = false,
                        importPreview = null,
                        importError = result.error
                    )
                }
                return@launchWithErrorFeedback
            }
            _uiState.update {
                it.copy(
                    showImportModal = true,
                    importText = text,
                    showPreview = true,
                    importPreview = result.preview,
                    importError = ""
                )
            }
        }
    }

    /**
     * 通过 SAF 系统文件选择器导出 CSV 表格
     */
    fun exportCsvToUri(context: Context, uri: Uri) {
        viewModelScope.launchWithErrorFeedback("导出 CSV 失败，请重试", { sendEvent(UIEvent.ShowToast(it)) }) {
            val result = backupManager.exportCsv()
            if (!result.success) {
                sendEvent(UIEvent.ShowToast(result.error.ifEmpty { "导出失败" }))
                return@launchWithErrorFeedback
            }
            val out = context.contentResolver.openOutputStream(uri)
            if (out == null) {
                sendEvent(UIEvent.ShowToast("无法写入所选文件"))
                return@launchWithErrorFeedback
            }
            out.use { it.write(result.csv.toByteArray(Charsets.UTF_8)) }
            sendEvent(UIEvent.ShowToast("已导出 CSV（${result.recordCount} 条记录）"))
        }
    }

    // ==================== 数据导入 ====================

    fun showImport() {
        _uiState.update {
            it.copy(
                showImportModal = true,
                importText = "",
                importPreview = null,
                showPreview = false,
                importError = ""
            )
        }
    }

    fun hideImport() {
        _uiState.update {
            it.copy(
                showImportModal = false,
                importPreview = null,
                showPreview = false,
                importError = ""
            )
        }
    }

    fun onImportTextInput(value: String) {
        _uiState.update { state ->
            state.copy(
                importText = value,
                showPreview = if (state.showPreview || state.importError.isNotEmpty()) false else state.showPreview,
                importPreview = if (state.showPreview || state.importError.isNotEmpty()) null else state.importPreview,
                importError = if (state.showPreview || state.importError.isNotEmpty()) "" else state.importError
            )
        }
    }

    fun doPreview() {
        val state = _uiState.value
        if (state.importText.isBlank()) {
            sendEvent(UIEvent.ShowToast("请粘贴备份数据"))
            return
        }
        val result = backupManager.previewData(state.importText)
        if (!result.valid) {
            _uiState.update {
                it.copy(showPreview = false, importPreview = null, importError = result.error)
            }
            return
        }
        _uiState.update {
            it.copy(showPreview = true, importPreview = result.preview, importError = "")
        }
    }

    fun backToEdit() {
        _uiState.update { it.copy(showPreview = false, importPreview = null) }
    }

    fun confirmImport() {
        val importText = _uiState.value.importText
        if (importText.isBlank()) return
        viewModelScope.launchWithErrorFeedback("导入失败，请重试", { message -> _uiState.update { it.copy(importError = message) } }) {
            val result = backupManager.importData(importText)
            if (result.success) {
                sendEvent(UIEvent.ShowToast(result.summary))
                hideImport()
                fieldRevisions.clear()
                targetsLoaded = false
                loadTargets()
                loadStorageStatus()
            } else {
                _uiState.update { it.copy(importError = result.error) }
            }
        }
    }

    // ==================== 清空数据 ====================

    fun requestClear() {
        _uiState.update { it.copy(showClearConfirm = true) }
    }

    fun confirmClear() {
        _uiState.update { it.copy(showClearConfirm = false) }
        viewModelScope.launchWithErrorFeedback("操作失败，请重试", { sendEvent(UIEvent.ShowToast(it)) }) {
            val result = repository.clearRecords()
            sendEvent(
                UIEvent.ShowToast(
                    if (result is Resource.Success) "已清空"
                    else (result as? Resource.Error)?.message ?: "清空失败"
                )
            )
            loadStorageStatus()
        }
    }

    fun dismissClear() {
        _uiState.update { it.copy(showClearConfirm = false) }
    }
}
