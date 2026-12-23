package com.example.nutrition.ui.screens

import com.example.nutrition.ui.components.ObserveUiEvents
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.example.nutrition.ui.components.CompactTextField
import com.example.nutrition.ui.components.NutritionField
import androidx.compose.foundation.layout.PaddingValues
import com.example.nutrition.ui.motion.FluidSegmentedTabs
import com.example.nutrition.ui.motion.LocalReducedMotion
import com.example.nutrition.ui.motion.MotionTokens
import com.example.nutrition.ui.motion.errorShake
import com.example.nutrition.ui.motion.fluidPress
import com.example.nutrition.ui.navigation.LocalPageChrome
import com.example.nutrition.ui.navigation.formRevealModifier
import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.example.nutrition.ui.theme.nutritionFieldColors
import com.example.nutrition.ui.components.DataLoadError
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.nutrition.NutritionApp
import com.example.nutrition.domain.model.FoodTemplate
import com.example.nutrition.domain.model.MealCombo
import com.example.nutrition.domain.model.MealKey
import com.example.nutrition.domain.model.MealRecord
import com.example.nutrition.domain.usecase.Calculator
import com.example.nutrition.domain.usecase.DateUtils
import com.example.nutrition.ui.components.NutrientPicker
import com.example.nutrition.ui.components.DateNavigationBar
import com.example.nutrition.ui.components.RecordItem
import com.example.nutrition.ui.theme.BgCard
import com.example.nutrition.ui.theme.BgMain
import com.example.nutrition.ui.theme.Error
import com.example.nutrition.ui.theme.Primary
import com.example.nutrition.ui.theme.TextPrimary
import com.example.nutrition.ui.theme.TextSecondary
import com.example.nutrition.ui.theme.TextPlaceholder
import com.example.nutrition.viewmodel.RecordViewModel
import java.time.LocalDate

/**
 * 录入页 —— 对应小程序 pages/record/record.wxml
 *
 * 餐次Tab + 日期选择 + 表单 + 记录列表 + 编辑/删除
 */
@Composable
fun RecordScreen(
    initialMeal: MealKey? = null,
    initialDate: String? = null,
    viewModel: RecordViewModel = viewModel(
        factory = NutritionApp.appViewModelFactory { repo, _ ->
            RecordViewModel(repo, NutritionApp.instance.mealComboStore)
        }
    )
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()
    com.example.nutrition.ui.navigation.TrackRootTitleScroll { scrollState.value.toFloat() }
    val chrome = LocalPageChrome.current
    var editRequest by remember { mutableIntStateOf(0) }
    var shakeTrigger by remember { mutableIntStateOf(0) }
    var showSaveComboDialog by remember { mutableStateOf(false) }
    var showManageCombosDialog by remember { mutableStateOf(false) }
    var comboNameInput by remember { mutableStateOf("") }
    val reducedMotion = LocalReducedMotion.current
    SideEffect {
        chrome.editing = uiState.editingId != null
    }
    DisposableEffect(chrome) { onDispose { chrome.editing = false } }

    // 页面 resume 时按当前时间刷新默认餐次（首次 resume 由 initialMeal 接管，跳过避免覆盖）
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        var isFirstResume = true
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (isFirstResume) {
                    isFirstResume = false
                } else {
                    viewModel.refreshMealByTime()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 首次加载：应用从首页传入的餐次（为 null 时按当前时间推断）
    LaunchedEffect(viewModel, initialMeal, initialDate) {
        viewModel.initWithMeal(initialMeal, initialDate)
    }

    // 一次性事件（Toast + 校验报错震动）
    ObserveUiEvents(
        events = viewModel.events,
        blocked = uiState.deleteConfirm != null || uiState.showNutrientPicker || showSaveComboDialog || showManageCombosDialog,
        onToast = { msg ->
            if (!msg.startsWith("已")) shakeTrigger++
        }
    )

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
            com.example.nutrition.ui.navigation.PageTitle("录入", modifier = Modifier.padding(horizontal = 12.dp))
            uiState.dataError?.let { DataLoadError(it, viewModel::loadData) }
            uiState.templateError?.let { DataLoadError(it, viewModel::loadData) }
            Column {
                    // ========== 餐次 Tab ==========
                    MealTabs(
                        currentMeal = uiState.currentMeal,
                        onMealSelected = { viewModel.switchMeal(it) }
                    )

                    // ========== 日期选择 ==========
                    DateNavigationBar(
                        dateStr = uiState.currentDate,
                        isToday = DateUtils.isToday(uiState.currentDate),
                        onPrev = { viewModel.prevDay() },
                        onNext = { viewModel.nextDay() },
                        onDateClick = {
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
                        },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )

            }
            Column {
                // ========== 录入表单 ==========
                FormCard(
                    foodName = uiState.foodName,
                    weight = uiState.weight,
                    calories = uiState.calories,
                    kiloJoules = uiState.kiloJoules,
                    protein = uiState.protein,
                    fat = uiState.fat,
                    carbs = uiState.carbs,
                    formMicronutrients = uiState.formMicronutrients,
                    editingId = uiState.editingId,
                    templateSuggestions = uiState.templateSuggestions,
                    frequentFoods = uiState.frequentFoods,
                    combos = uiState.combos,
                    onNameInput = viewModel::onNameInput,
                    onWeightInput = viewModel::onWeightInput,
                    onCaloriesInput = viewModel::onCaloriesInput,
                    onKiloJoulesInput = viewModel::onKiloJoulesInput,
                    onProteinInput = viewModel::onProteinInput,
                    onFatInput = viewModel::onFatInput,
                    onCarbsInput = viewModel::onCarbsInput,
                    onMicroValueInput = viewModel::onMicroValueInput,
                    onDeleteMicro = viewModel::deleteMicronutrient,
                    onTogglePicker = { viewModel.toggleNutrientPicker() },
                    onSave = { viewModel.saveRecord() },
                    onCancelEdit = { viewModel.cancelEdit() },
                    onTemplateSelected = { viewModel.applyTemplate(it) },
                    onQuickFill = { viewModel.applyRecentFood(it) },
                    onApplyCombo = { viewModel.applyCombo(it) },
                    onManageCombos = { showManageCombosDialog = true },
                    modifier = formRevealModifier(editRequest).errorShake(shakeTrigger)
                )

                // ========== 记录列表标题 ==========
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${uiState.currentDate} ${uiState.currentMeal.displayName}记录",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextSecondary
                    )
                    if (uiState.recordList.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Primary.copy(alpha = 0.12f))
                                .clickable {
                                    comboNameInput = ""
                                    showSaveComboDialog = true
                                }
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "存为套餐",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = Primary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                // ========== 记录列表 ==========
                if (uiState.recordList.isEmpty() && uiState.dataError == null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (uiState.isLoadingRecords) "正在读取记录…" else "暂无记录，开始录入第一餐吧",
                            fontSize = 13.sp,
                            color = TextPlaceholder
                        )
                        if (!uiState.isLoadingRecords && uiState.yesterdaySameMeal.isNotEmpty()) {
                            val haptic = LocalHapticFeedback.current
                            val copyInteraction = remember { MutableInteractionSource() }
                            OutlinedButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.copyYesterdayMeal()
                                },
                                interactionSource = copyInteraction,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .height(36.dp)
                                    .fluidPress(pressedScale = 0.96f, interactionSource = copyInteraction)
                            ) {
                                Text(
                                    text = "一键复用昨日${uiState.currentMeal.displayName}（${uiState.yesterdaySameMeal.size}项 · ${uiState.yesterdayMealCalories} kcal）",
                                    fontSize = 12.sp,
                                    color = Primary,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .animateContentSize(MotionTokens.fluidIntSize(reducedMotion)),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        uiState.recordList.forEach { record ->
                            key(record.id) {
                                RecordItem(
                                    record = record,
                                    isDismissed = uiState.deleteConfirm?.id == record.id,
                                    isEditing = uiState.editingId == record.id,
                                    onEdit = { id -> viewModel.editRecord(id); editRequest++ },
                                    onDelete = { id -> viewModel.requestDelete(id) }
                                )
                            }
                        }
                        // 底部留白
                        Box(modifier = Modifier.height(12.dp))
                    }
                }
            }
        }

        // ========== 营养素选择器 ==========
        NutrientPicker(
            visible = uiState.showNutrientPicker,
            existingKeys = uiState.formMicronutrients.map { it.key },
            onPick = { item -> viewModel.addMicronutrient(item) },
            onDismiss = { viewModel.dismissNutrientPicker() }
        )

        // ========== 删除确认弹窗 ==========
        uiState.deleteConfirm?.let {
            AlertDialog(
                onDismissRequest = { viewModel.dismissDelete() },
                title = {
                    Text("确认删除", fontWeight = FontWeight.Bold, color = TextPrimary)
                },
                text = {
                    Text("删除后不可恢复，确定删除这条记录吗？", color = TextSecondary)
                },
                confirmButton = {
                    TextButton(onClick = { viewModel.confirmDelete() }) {
                        Text("删除", color = Error, fontWeight = FontWeight.SemiBold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.dismissDelete() }) {
                        Text("取消", color = TextSecondary)
                    }
                }
            )
        }

        // ========== 保存为套餐弹窗 ==========
        if (showSaveComboDialog) {
            AlertDialog(
                onDismissRequest = { showSaveComboDialog = false },
                title = { Text("存为套餐", fontWeight = FontWeight.Bold, color = TextPrimary) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "将当前 ${uiState.currentMeal.displayName} 的 ${uiState.recordList.size} 项记录保存为一键套餐。",
                            fontSize = 12.5.sp,
                            color = TextSecondary
                        )
                        OutlinedTextField(
                            value = comboNameInput,
                            onValueChange = { comboNameInput = it },
                            singleLine = true,
                            placeholder = { Text("如 增肌早餐", color = TextPlaceholder) },
                            colors = nutritionFieldColors(),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        viewModel.saveCurrentMealAsCombo(comboNameInput)
                        showSaveComboDialog = false
                    }) {
                        Text("保存", color = Primary, fontWeight = FontWeight.SemiBold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showSaveComboDialog = false }) {
                        Text("取消", color = TextSecondary)
                    }
                }
            )
        }

        // ========== 管理套餐弹窗 ==========
        if (showManageCombosDialog) {
            AlertDialog(
                onDismissRequest = { showManageCombosDialog = false },
                title = { Text("我的套餐", fontWeight = FontWeight.Bold, color = TextPrimary) },
                text = {
                    if (uiState.combos.isEmpty()) {
                        Text("暂无已保存套餐", fontSize = 13.sp, color = TextPlaceholder)
                    } else {
                        Column(
                            modifier = Modifier.verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            uiState.combos.forEach { combo ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(BgMain)
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(combo.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                                        Text(
                                            text = "${combo.items.size} 项 · ${combo.totalCalories} kcal",
                                            fontSize = 11.sp,
                                            color = TextSecondary
                                        )
                                    }
                                    Text(
                                        text = "删除",
                                        fontSize = 12.sp,
                                        color = Error,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { viewModel.deleteCombo(combo.id) }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showManageCombosDialog = false }) {
                        Text("完成", color = Primary)
                    }
                }
            )
        }
    }
}

// ==================== 餐次 Tab ====================

@Composable
private fun MealTabs(
    currentMeal: MealKey,
    onMealSelected: (MealKey) -> Unit
) {
    FluidSegmentedTabs(
        items = MealKey.entries,
        selected = currentMeal,
        onSelect = onMealSelected,
        label = { it.displayName },
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
    )
}

// ==================== 表单卡片 ====================

@Composable
private fun FormCard(
    foodName: String,
    weight: String,
    calories: String,
    kiloJoules: String,
    protein: String,
    fat: String,
    carbs: String,
    formMicronutrients: List<RecordViewModel.FormMicro>,
    editingId: String?,
    templateSuggestions: List<FoodTemplate>,
    frequentFoods: List<Calculator.FrequentFood>,
    combos: List<MealCombo>,
    onNameInput: (String) -> Unit,
    onWeightInput: (String) -> Unit,
    onCaloriesInput: (String) -> Unit,
    onKiloJoulesInput: (String) -> Unit,
    onProteinInput: (String) -> Unit,
    onFatInput: (String) -> Unit,
    onCarbsInput: (String) -> Unit,
    onMicroValueInput: (Int, String) -> Unit,
    onDeleteMicro: (Int) -> Unit,
    onTogglePicker: () -> Unit,
    onSave: () -> Unit,
    onCancelEdit: () -> Unit,
    onTemplateSelected: (FoodTemplate) -> Unit,
    onQuickFill: (MealRecord) -> Unit,
    onApplyCombo: (MealCombo) -> Unit,
    onManageCombos: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    val haptic = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val isEditing = editingId != null

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = BgCard),
        border = if (isEditing) BorderStroke(1.2.dp, Primary.copy(alpha = 0.55f)) else null,
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(12.dp)
                .animateContentSize(MotionTokens.fluidIntSize(reducedMotion))
        ) {
            // 标题（随 editingId 同步瞬时切换，避免交叉淡入重影）
            Text(
                text = if (isEditing) "编辑记录" else "新增记录",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = if (isEditing) Primary else TextPrimary,
                modifier = Modifier.padding(bottom = 6.dp)
            )

            // 最近常吃快捷填入胶囊（仅新增态且有历史记录时显示）
            if (!isEditing && frequentFoods.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "常吃",
                        fontSize = 10.5.sp,
                        color = TextPlaceholder,
                        maxLines = 1,
                        softWrap = false
                    )
                    frequentFoods.forEach { food ->
                        val chipInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .fluidPress(pressedScale = 0.94f, interactionSource = chipInteraction)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Primary.copy(alpha = 0.10f))
                                .clickable(
                                    interactionSource = chipInteraction,
                                    indication = null,
                                    role = Role.Button
                                ) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onQuickFill(food.sample)
                                }
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = food.name,
                                fontSize = 11.sp,
                                color = Primary,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            // 一键组合餐 / 套餐快捷胶囊（仅新增态且已有套餐时显示）
            if (!isEditing && combos.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "套餐",
                        fontSize = 10.5.sp,
                        color = TextPlaceholder,
                        maxLines = 1,
                        softWrap = false
                    )
                    combos.forEach { combo ->
                        val comboInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .fluidPress(pressedScale = 0.94f, interactionSource = comboInteraction)
                                .clip(RoundedCornerShape(6.dp))
                                .background(BgMain)
                                .clickable(
                                    interactionSource = comboInteraction,
                                    indication = null,
                                    role = Role.Button
                                ) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onApplyCombo(combo)
                                }
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "${combo.name} · ${combo.totalCalories}",
                                fontSize = 11.sp,
                                color = TextPrimary,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    Text(
                        text = "管理",
                        fontSize = 10.5.sp,
                        color = Primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onManageCombos)
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
            }

            // 第一行：食物名称 + 克重（带模板自动补全）
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NutritionField(
                        label = "食物名称",
                        value = foodName,
                        placeholder = "如 燕麦牛奶",
                        keyboardType = KeyboardType.Text,
                        onValueChange = onNameInput,
                        modifier = Modifier.weight(1.85f)
                    )
                    NutritionField(
                        label = "克重",
                        unit = "g",
                        value = weight,
                        placeholder = "100",
                        keyboardType = KeyboardType.Decimal,
                        onValueChange = onWeightInput,
                        modifier = Modifier.weight(1f)
                    )
                }
                AnimatedVisibility(
                    visible = templateSuggestions.isNotEmpty(),
                    enter = if (reducedMotion) fadeIn(MotionTokens.reducedTween())
                    else expandVertically(MotionTokens.fluidIntSize()) + fadeIn(MotionTokens.fade(160)),
                    exit = if (reducedMotion) fadeOut(MotionTokens.reducedTween())
                    else shrinkVertically(MotionTokens.snappy()) + fadeOut(MotionTokens.fade(120))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp, bottom = 2.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(BgMain)
                    ) {
                        templateSuggestions.forEach { template ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onTemplateSelected(template)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = template.name,
                                    fontSize = 13.sp,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${template.calories.toInt()} kcal/100g",
                                    fontSize = 11.sp,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            }

            // 第二行：热量 kcal 与 kJ 并列输入
            DualUnitRow(
                label = "热量",
                valueA = calories,
                unitA = "kcal",
                valueB = kiloJoules,
                unitB = "kJ",
                required = true,
                placeholderA = "必填",
                placeholderB = "自动换算",
                onValueAChange = onCaloriesInput,
                onValueBChange = onKiloJoulesInput
            )

            // 第三行：三大宏量营养素同行并列
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NutritionField(
                    label = "蛋白质",
                    unit = "g",
                    value = protein,
                    placeholder = "选填",
                    keyboardType = KeyboardType.Decimal,
                    onValueChange = onProteinInput,
                    modifier = Modifier.weight(1f)
                )
                NutritionField(
                    label = "脂肪",
                    unit = "g",
                    value = fat,
                    placeholder = "选填",
                    keyboardType = KeyboardType.Decimal,
                    onValueChange = onFatInput,
                    modifier = Modifier.weight(1f)
                )
                NutritionField(
                    label = "碳水",
                    unit = "g",
                    value = carbs,
                    placeholder = "选填",
                    keyboardType = KeyboardType.Decimal,
                    onValueChange = onCarbsInput,
                    modifier = Modifier.weight(1f)
                )
            }

            if (com.example.nutrition.ui.theme.LocalAppearance.current.showMicronutrients) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    thickness = 0.5.dp
                )

                // 微量营养素标题
                Text(
                    text = "微量营养素（选填）",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextSecondary,
                    modifier = Modifier.padding(bottom = 4.dp)
                )

                // 微量营养素输入行
                formMicronutrients.forEachIndexed { index, micro ->
                    MicroFormRow(
                        micro = micro,
                        onValueChange = { onMicroValueInput(index, it) },
                        onDelete = { onDeleteMicro(index) }
                    )
                }

                // 添加营养素按钮
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onTogglePicker)
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "+ 添加营养素",
                        fontSize = 13.sp,
                        color = Primary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // 按钮区域（互斥视图块切换，杜绝宽度挤压与文案叠影）
            if (isEditing) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val cancelInteraction = remember { MutableInteractionSource() }
                    OutlinedButton(
                        onClick = { focusManager.clearFocus(); onCancelEdit() },
                        interactionSource = cancelInteraction,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .fluidPress(pressedScale = 0.96f, interactionSource = cancelInteraction),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "取消编辑",
                            color = TextSecondary,
                            fontSize = 13.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    val updateInteraction = remember { MutableInteractionSource() }
                    Button(
                        onClick = { focusManager.clearFocus(); onSave() },
                        interactionSource = updateInteraction,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .fluidPress(pressedScale = 0.96f, interactionSource = updateInteraction),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Primary)
                    ) {
                        Text(
                            text = "更新",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            } else {
                val saveInteraction = remember { MutableInteractionSource() }
                Button(
                    onClick = { focusManager.clearFocus(); onSave() },
                    interactionSource = saveInteraction,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .height(38.dp)
                        .fluidPress(pressedScale = 0.96f, interactionSource = saveInteraction),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Primary)
                ) {
                    Text(
                        text = "保存",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

// ==================== 双单位并列输入行 ====================

@Composable
private fun DualUnitRow(
    label: String,
    valueA: String,
    unitA: String,
    valueB: String,
    unitB: String,
    required: Boolean = false,
    placeholderA: String = "",
    placeholderB: String = "",
    onValueAChange: (String) -> Unit,
    onValueBChange: (String) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NutritionField(label, unitA, valueA, onValueAChange, required, placeholderA, modifier = Modifier.weight(1f))
        NutritionField(label, unitB, valueB, onValueBChange, required, placeholderB, modifier = Modifier.weight(1f))
    }
}


// ==================== 微量营养素输入行 ====================

@Composable
private fun MicroFormRow(
    micro: RecordViewModel.FormMicro,
    onValueChange: (String) -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 名称 + 单位
        Row(
            modifier = Modifier.weight(0.35f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = micro.name,
                fontSize = 13.sp,
                color = TextPrimary,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = " ${micro.unit}",
                fontSize = 11.sp,
                color = TextPlaceholder
            )
        }

        // 输入框 + 删除按钮
        Row(
            modifier = Modifier.weight(0.65f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            CompactTextField(
                value = micro.value,
                onValueChange = onValueChange,
                placeholder = "数值",
                keyboardType = KeyboardType.Decimal,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.weight(1f)
            )

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button, onClick = onDelete)
                    .semantics { contentDescription = "删除${micro.name}" },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "×",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = Error
                )
            }
        }
    }
}
