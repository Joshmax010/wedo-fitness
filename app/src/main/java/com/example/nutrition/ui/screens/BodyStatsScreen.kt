package com.example.nutrition.ui.screens

import android.app.DatePickerDialog
import com.example.nutrition.ui.components.ObserveUiEvents
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.nutrition.ui.components.NutritionField
import com.example.nutrition.ui.components.softCardBorder
import com.example.nutrition.ui.motion.LocalReducedMotion
import com.example.nutrition.ui.motion.MotionTokens
import com.example.nutrition.ui.motion.errorShake
import com.example.nutrition.ui.motion.fluidPress
import com.example.nutrition.ui.navigation.LocalPageChrome
import com.example.nutrition.ui.navigation.formRevealModifier
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import com.example.nutrition.ui.theme.AppShapes
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.example.nutrition.ui.components.DataLoadError
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.nutrition.NutritionApp
import com.example.nutrition.domain.model.BodyRecord
import com.example.nutrition.domain.usecase.DateUtils
import com.example.nutrition.ui.charts.WeightLineChart
import com.example.nutrition.ui.theme.BgCard
import com.example.nutrition.ui.theme.BgMain
import com.example.nutrition.ui.theme.Error
import com.example.nutrition.ui.theme.Primary
import com.example.nutrition.ui.theme.TextPlaceholder
import com.example.nutrition.ui.theme.TextPrimary
import com.example.nutrition.ui.theme.TextSecondary
import com.example.nutrition.viewmodel.BodyStatsViewModel
import java.time.LocalDate
import java.util.Locale

/**
 * 身体记录页
 *
 * 体重趋势图表 + 录入表单 + 历史记录
 */
@Composable
fun BodyStatsScreen(
    viewModel: BodyStatsViewModel = viewModel(
        factory = NutritionApp.appViewModelFactory { repo, _ -> BodyStatsViewModel(repo) }
    )
) {
    // 页面状态（单一 UiState）
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val chrome = LocalPageChrome.current
    var editRequest by remember { mutableIntStateOf(0) }
    var shakeTrigger by remember { mutableIntStateOf(0) }
    val reducedMotion = LocalReducedMotion.current
    SideEffect { chrome.editing = uiState.editing }
    DisposableEffect(chrome) { onDispose { chrome.editing = false } }

    LaunchedEffect(Unit) {
        viewModel.initialize()
    }

    // 一次性事件（Toast + 校验报错震动）
    ObserveUiEvents(
        events = viewModel.events,
        blocked = uiState.deleteDate != null,
        onToast = { msg -> if (!msg.startsWith("已")) shakeTrigger++ }
    )
    val scrollState = rememberScrollState()
    com.example.nutrition.ui.navigation.TrackRootTitleScroll { scrollState.value.toFloat() }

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
                .padding(12.dp)
        ) {
            com.example.nutrition.ui.navigation.PageTitle("身体记录")
            uiState.dataError?.let { DataLoadError(it, viewModel::initialize) }
            uiState.dateError?.let { message -> DataLoadError(message) { viewModel.selectDate(uiState.selectedDate) } }
            // 图表
            if (uiState.records.size >= 2) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    shape = AppShapes.Card,
                    colors = CardDefaults.cardColors(containerColor = BgCard),
                    border = softCardBorder(),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Box(modifier = Modifier.padding(10.dp)) {
                        WeightLineChart(records = uiState.records)
                    }
                }
            }

            // 表单
            BodyRecordFormCard(
                viewModel = viewModel,
                uiState = uiState,
                modifier = formRevealModifier(editRequest).errorShake(shakeTrigger)
            )

            // 历史记录
            if (uiState.records.isNotEmpty()) {
                Text(
                    text = "历史记录",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextSecondary,
                    modifier = Modifier.padding(start = 6.dp, top = 10.dp, bottom = 4.dp)
                )
                Column(
                    modifier = Modifier.animateContentSize(MotionTokens.fluidIntSize(reducedMotion)),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    uiState.records.reversed().forEach { record ->
                        BodyRecordItem(
                            record = record,
                            isEditing = uiState.editing && uiState.selectedDate == record.dateStr,
                            onEdit = { viewModel.editRecord(record); editRequest++ },
                            onDelete = { viewModel.requestDelete(record.dateStr) }
                        )
                    }
                }
            }

            Box(modifier = Modifier.height(12.dp))
        }

        uiState.deleteDate?.let {
            AlertDialog(
                onDismissRequest = { viewModel.dismissDelete() },
                title = { Text("确认删除", fontWeight = FontWeight.Bold, color = TextPrimary) },
                text = { Text("确定删除这条身体记录吗？", color = TextSecondary) },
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
    }
}

@Composable
private fun BodyRecordFormCard(
    viewModel: BodyStatsViewModel,
    uiState: BodyStatsViewModel.UiState,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    val focusManager = LocalFocusManager.current
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = AppShapes.Card,
        colors = CardDefaults.cardColors(containerColor = BgCard),
        border = if (uiState.editing) BorderStroke(1.2.dp, Primary.copy(alpha = 0.55f)) else softCardBorder(),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(12.dp)
                .animateContentSize(MotionTokens.fluidIntSize(reducedMotion))
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (uiState.editing) "编辑身体记录" else "记录身体数据",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (uiState.editing) Primary else TextPrimary
                )
                if (uiState.editing) {
                    Text(
                        text = "取消编辑",
                        fontSize = 12.sp,
                        color = Primary,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(AppShapes.Tag)
                            .clickable(role = Role.Button) {
                                focusManager.clearFocus()
                                viewModel.cancelEdit()
                            }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            // 日期选择
            val contextForPicker = LocalContext.current
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(AppShapes.Control)
                    .clickable {
                        val parsed = DateUtils.parseDate(uiState.selectedDate)
                        DatePickerDialog(
                            contextForPicker,
                            { _, year, month, dayOfMonth ->
                                val selected = LocalDate.of(year, month + 1, dayOfMonth)
                                viewModel.selectDate(DateUtils.formatDate(selected))
                            },
                            parsed.year,
                            parsed.monthValue - 1,
                            parsed.dayOfMonth
                        ).apply {
                            datePicker.maxDate = System.currentTimeMillis()
                        }.show()
                    }
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("日期", fontSize = 13.sp, color = TextPrimary, fontWeight = FontWeight.Medium)
                Text(
                    text = uiState.selectedDate,
                    fontSize = 13.sp,
                    color = Primary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), thickness = 0.5.dp)

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NutritionField("体重", "kg", uiState.weight, viewModel::onWeightInput, true, modifier = Modifier.weight(1f))
                NutritionField("体脂率", "%", uiState.bodyFat, viewModel::onBodyFatInput, modifier = Modifier.weight(1f))
                NutritionField("肌肉量", "kg", uiState.muscle, viewModel::onMuscleInput, modifier = Modifier.weight(1f))
            }
            NutritionField("备注", "", uiState.note, viewModel::onNoteInput, keyboardType = KeyboardType.Text)

            val saveInteraction = remember { MutableInteractionSource() }
            Button(
                onClick = { focusManager.clearFocus(); viewModel.saveRecord() },
                interactionSource = saveInteraction,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .height(38.dp)
                    .fluidPress(pressedScale = 0.96f, interactionSource = saveInteraction),
                shape = AppShapes.Control,
                colors = ButtonDefaults.buttonColors(containerColor = Primary)
            ) {
                Text(if (uiState.editing) "更新记录" else "保存记录", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}


@Composable
private fun BodyRecordItem(
    record: BodyRecord,
    isEditing: Boolean = false,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val itemInteraction = remember { MutableInteractionSource() }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .fluidPress(pressedScale = 0.985f, interactionSource = itemInteraction)
            .clickable(interactionSource = itemInteraction, indication = null, onClick = onEdit),
        shape = AppShapes.Card,
        colors = CardDefaults.cardColors(containerColor = BgCard),
        border = if (isEditing) BorderStroke(1.2.dp, Primary.copy(alpha = 0.65f)) else softCardBorder(),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = record.dateStr,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary
                    )
                    if (isEditing) {
                        Box(
                            modifier = Modifier
                                .clip(AppShapes.Tag)
                                .background(Primary.copy(alpha = 0.14f))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "编辑中",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                color = Primary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                Text(
                    text = "体重 ${String.format(Locale.US, "%.1f", record.weightKg)} kg" +
                        (record.bodyFatPercent?.let { " · 体脂 ${String.format(Locale.US, "%.1f", it)}%" } ?: "") +
                        (record.muscleKg?.let { " · 肌肉 ${String.format(Locale.US, "%.1f", it)} kg" } ?: ""),
                    fontSize = 12.sp,
                    color = TextSecondary,
                    modifier = Modifier.padding(top = 4.dp)
                )
                if (!record.note.isNullOrEmpty()) {
                    Text(
                        text = record.note,
                        fontSize = 12.sp,
                        color = TextPlaceholder,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .clip(AppShapes.Tag)
                    .clickable(role = Role.Button, onClick = onDelete)
                    .semantics { contentDescription = "删除 ${record.dateStr} 身体记录" }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "删除",
                    fontSize = 13.sp,
                    color = Error,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}
