package com.example.nutrition.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.res.painterResource
import com.example.nutrition.BuildConfig
import com.example.nutrition.R
import com.example.nutrition.ui.components.ObserveUiEvents
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.example.nutrition.ui.components.CompactTextField
import com.example.nutrition.ui.components.NutritionField
import androidx.compose.foundation.layout.PaddingValues
import com.example.nutrition.ui.motion.FluidSwitch
import com.example.nutrition.ui.motion.LocalReducedMotion
import com.example.nutrition.ui.motion.MotionTokens
import com.example.nutrition.ui.motion.errorShake
import com.example.nutrition.ui.motion.fluidPress
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import com.example.nutrition.ui.theme.AppShapes
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import com.example.nutrition.ui.theme.nutritionFieldColors
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.nutrition.NutritionApp
import com.example.nutrition.domain.model.ActivityLevel
import com.example.nutrition.domain.model.Gender
import com.example.nutrition.domain.usecase.BackupManager
import com.example.nutrition.domain.usecase.UnitConverter
import com.example.nutrition.ui.components.NutrientPicker
import com.example.nutrition.ui.theme.BgCard
import com.example.nutrition.ui.theme.BgMain
import com.example.nutrition.ui.theme.BgTag
import com.example.nutrition.ui.theme.Error
import com.example.nutrition.ui.theme.Primary
import com.example.nutrition.ui.theme.TextPrimary
import com.example.nutrition.ui.theme.TextSecondary
import com.example.nutrition.ui.theme.TextPlaceholder
import com.example.nutrition.ui.theme.Warning
import com.example.nutrition.ui.theme.LocalAppearance
import com.example.nutrition.ui.theme.LocalThemeTransition
import com.example.nutrition.ui.theme.ThemeMode
import com.example.nutrition.viewmodel.SettingsViewModel

/**
 * 设置页 —— 对应小程序 pages/settings/settings.wxml
 *
 * 每日营养目标表单 + 数据管理 + 关于 + 导入弹窗
 */
enum class SettingsSection(val title: String) {
    MAIN("设置"),
    TARGETS("档案与目标"),
    DATA("数据管理"),
    ABOUT("关于")
}

@Composable
fun SettingsScreen(
    onNavigateToTemplates: () -> Unit = {},
    onNavigateToBodyStats: () -> Unit = {},
    onNavigateToTargets: () -> Unit = {},
    onNavigateToData: () -> Unit = {},
    onNavigateToAbout: () -> Unit = {},
    section: SettingsSection = SettingsSection.MAIN,
    viewModel: SettingsViewModel = viewModel(
        factory = NutritionApp.appViewModelFactory { repo, backup ->
            SettingsViewModel(repo, backup)
        }
    )
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    com.example.nutrition.ui.navigation.TrackRootTitleScroll { scrollState.value.toFloat() }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var shakeTrigger by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        viewModel.initialize()
    }

    // 一次性事件（Toast + 校验报错震动）
    ObserveUiEvents(
        events = viewModel.events,
        blocked = uiState.showCalcDialog || uiState.showImportModal || uiState.showClearConfirm || uiState.showNutrientPicker,
        onToast = { msg -> if (!msg.startsWith("已")) shakeTrigger++ }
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
                .padding(horizontal = 12.dp)
        ) {
            com.example.nutrition.ui.navigation.PageTitle(section.title)
            uiState.targetsError?.let { DataLoadError(it, viewModel::initialize) }
            Spacer(modifier = Modifier.height(2.dp))

            when (section) {
                SettingsSection.MAIN -> {
                    SettingsMenuCard("个人与目标") {
                        DataRow("身体档案与营养目标", "档案、代谢估算与每日目标", onClick = onNavigateToTargets)
                    }
                    FeaturesCard(onTemplates = onNavigateToTemplates, onBodyStats = onNavigateToBodyStats)
                    val appearance = LocalAppearance.current
                    val updateManager = remember(context) { com.example.nutrition.updater.UpdateManager.getInstance(context) }
                    var dailyReminder by remember {
                        mutableStateOf(com.example.nutrition.reminder.ReminderScheduler.isDailyStreakEnabled(context))
                    }
                    var weeklyReminder by remember {
                        mutableStateOf(com.example.nutrition.reminder.ReminderScheduler.isWeeklyReportEnabled(context))
                    }
                    var pendingReminderTarget by remember { mutableStateOf<String?>(null) }
                    val notifPermissionLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.RequestPermission()
                    ) { granted ->
                        if (granted) {
                            when (pendingReminderTarget) {
                                "daily" -> {
                                    dailyReminder = true
                                    com.example.nutrition.reminder.ReminderScheduler.setDailyStreakEnabled(context, true)
                                    Toast.makeText(context, "已开启防断签提醒", Toast.LENGTH_SHORT).show()
                                }
                                "weekly" -> {
                                    weeklyReminder = true
                                    com.example.nutrition.reminder.ReminderScheduler.setWeeklyReportEnabled(context, true)
                                    Toast.makeText(context, "已开启周报提醒", Toast.LENGTH_SHORT).show()
                                }
                            }
                        } else {
                            Toast.makeText(context, "未授予通知权限，提醒未开启", Toast.LENGTH_SHORT).show()
                        }
                        pendingReminderTarget = null
                    }
                    fun toggleReminder(target: String, enabled: Boolean) {
                        if (!enabled) {
                            if (target == "daily") {
                                dailyReminder = false
                                com.example.nutrition.reminder.ReminderScheduler.setDailyStreakEnabled(context, false)
                            } else {
                                weeklyReminder = false
                                com.example.nutrition.reminder.ReminderScheduler.setWeeklyReportEnabled(context, false)
                            }
                            return
                        }
                        val needsPerm = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                            PackageManager.PERMISSION_GRANTED
                        if (needsPerm) {
                            pendingReminderTarget = target
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else if (target == "daily") {
                            dailyReminder = true
                            com.example.nutrition.reminder.ReminderScheduler.setDailyStreakEnabled(context, true)
                        } else {
                            weeklyReminder = true
                            com.example.nutrition.reminder.ReminderScheduler.setWeeklyReportEnabled(context, true)
                        }
                    }

                    SettingsMenuCard("偏好与显示") {
                        InlineAppearanceRow()
                        SwitchRow(
                            title = "显示微量营养素",
                            subtitle = "在首页、记录页及趋势周报中展开微量营养素明细",
                            checked = appearance.showMicronutrients,
                            onCheckedChange = { appearance.updateShowMicronutrients(it) }
                        )
                        SwitchRow(
                            title = "防断签提醒",
                            subtitle = "每晚 21:00，仅当日未记录任何饮食时温和提醒",
                            checked = dailyReminder,
                            onCheckedChange = { toggleReminder("daily", it) }
                        )
                        SwitchRow(
                            title = "周报生成提醒",
                            subtitle = "每周日晚 21:00 提醒查看本周趋势与分享图",
                            checked = weeklyReminder,
                            onCheckedChange = { toggleReminder("weekly", it) }
                        )
                    }
                    SettingsMenuCard("应用与数据") {
                        DataRow("数据管理", "备份、导入与清空饮食记录", onClick = onNavigateToData)
                        DataRow(
                            title = "关于",
                            desc = if (updateManager.updateAvailable) "发现新版本可用 · 点击查看" else "版本、品牌、更新与存储占用",
                            badgeDot = updateManager.updateAvailable,
                            onClick = onNavigateToAbout
                        )
                    }
                }
                SettingsSection.TARGETS -> {
                    BodyProfileCard(viewModel, uiState, modifier = Modifier.errorShake(shakeTrigger))
                    TargetsCard(viewModel, uiState, modifier = Modifier.errorShake(shakeTrigger))
                }
                SettingsSection.DATA -> DataManagementCard(viewModel)
                SettingsSection.ABOUT -> AboutCard(viewModel, uiState)
            }

            Spacer(modifier = Modifier.height(20.dp))
        }

        // ========== 推荐值预览弹窗 ==========
        if (uiState.showCalcDialog) {
            CalculationDialog(viewModel = viewModel, uiState = uiState)
        }

        // ========== 营养素选择器 ==========
        NutrientPicker(
            visible = uiState.showNutrientPicker,
            existingKeys = uiState.micronutrients.map { it.key },
            onPick = { item -> viewModel.addMicronutrient(item) },
            onDismiss = { viewModel.dismissNutrientPicker() }
        )

        // ========== 导入弹窗 ==========
        if (uiState.showImportModal) {
            ImportModal(viewModel = viewModel, uiState = uiState)
        }

        // ========== 清空确认弹窗 ==========
        if (uiState.showClearConfirm) {
            AlertDialog(
                onDismissRequest = { viewModel.dismissClear() },
                title = { Text("确认清空", fontWeight = FontWeight.Bold, color = TextPrimary) },
                text = { Text("将清空全部饮食记录（目标设置保留），此操作不可恢复。", color = TextSecondary) },
                confirmButton = {
                    TextButton(onClick = { viewModel.confirmClear() }) {
                        Text("清空", color = Error, fontWeight = FontWeight.SemiBold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.dismissClear() }) {
                        Text("取消", color = TextSecondary)
                    }
                }
            )
        }
    }
}

// ==================== 营养目标卡片 ====================

@Composable
private fun SettingsMenuCard(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        shape = AppShapes.Card,
        colors = CardDefaults.cardColors(containerColor = BgCard),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) { SectionTitle(title); content() }
    }
}

@Composable
private fun InlineAppearanceRow() {
    val appearance = LocalAppearance.current
    val themeTransition = LocalThemeTransition.current
    val reducedMotion = LocalReducedMotion.current
    val haptic = LocalHapticFeedback.current
    val origins = remember { mutableStateMapOf<ThemeMode, Offset>() }

    val segmentWidths = remember {
        mapOf(
            ThemeMode.SYSTEM to 72.dp,
            ThemeMode.LIGHT to 48.dp,
            ThemeMode.DARK to 48.dp
        )
    }
    val segmentOffsets = remember {
        mapOf(
            ThemeMode.SYSTEM to 0.dp,
            ThemeMode.LIGHT to 72.dp,
            ThemeMode.DARK to 120.dp
        )
    }

    val targetOffset = segmentOffsets[appearance.mode] ?: 0.dp
    val targetWidth = segmentWidths[appearance.mode] ?: 48.dp
    val thumbOffset by animateDpAsState(
        targetValue = targetOffset,
        animationSpec = MotionTokens.snappyDp(reducedMotion),
        label = "appearanceThumbOffset"
    )
    val thumbWidth by animateDpAsState(
        targetValue = targetWidth,
        animationSpec = MotionTokens.snappyDp(reducedMotion),
        label = "appearanceThumbWidth"
    )

    val isDark = BgMain.luminance() < 0.5f
    val trackColor = if (isDark) Color(0xFF16171B) else BgTag
    val thumbColor = if (isDark) Color(0xFF34363E) else BgCard

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "外观",
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = TextPrimary
        )

        Box(
            modifier = Modifier
                .clip(AppShapes.Pill)
                .background(trackColor)
                .padding(3.dp)
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .width(thumbWidth)
                    .height(28.dp)
                    .shadow(elevation = 1.dp, shape = AppShapes.Pill, clip = false)
                    .clip(AppShapes.Pill)
                    .background(thumbColor)
            )

            Row(
                modifier = Modifier.height(28.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ThemeMode.entries.forEach { mode ->
                    val isSelected = appearance.mode == mode
                    val textColor by animateColorAsState(
                        targetValue = if (isSelected) TextPrimary else TextSecondary,
                        animationSpec = MotionTokens.colorSpec(160),
                        label = "appearanceTextColor"
                    )
                    val interaction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .width(segmentWidths[mode] ?: 48.dp)
                            .fillMaxHeight()
                            .onGloballyPositioned { coords ->
                                val pos = coords.positionInRoot()
                                origins[mode] = Offset(
                                    pos.x + coords.size.width / 2f,
                                    pos.y + coords.size.height / 2f
                                )
                            }
                            .fluidPress(pressedScale = 0.94f, interactionSource = interaction)
                            .clip(AppShapes.Pill)
                            .clickable(
                                interactionSource = interaction,
                                indication = null,
                                role = Role.Tab
                            ) {
                                if (!isSelected) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    themeTransition.select(mode, origins[mode])
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = mode.label,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = textColor,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TargetsCard(
    viewModel: SettingsViewModel,
    uiState: SettingsViewModel.UiState,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        shape = AppShapes.Card,
        colors = CardDefaults.cardColors(containerColor = BgCard),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(12.dp)
                .animateContentSize(MotionTokens.fluidIntSize(reducedMotion))
        ) {
            SectionTitle("每日营养目标")

            // 热量
            NutritionField(label = "热量", unit = "kcal", value = uiState.calories, placeholder = "如 2000", onValueChange = viewModel::onCaloriesInput)

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), thickness = 0.5.dp)

            // 宏量（同行三列）
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NutritionField(label = "蛋白质", unit = "g", value = uiState.protein, placeholder = "120", onValueChange = viewModel::onProteinInput, modifier = Modifier.weight(1f))
                NutritionField(label = "脂肪", unit = "g", value = uiState.fat, placeholder = "65", onValueChange = viewModel::onFatInput, modifier = Modifier.weight(1f))
                NutritionField(label = "碳水", unit = "g", value = uiState.carbs, placeholder = "250", onValueChange = viewModel::onCarbsInput, modifier = Modifier.weight(1f))
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), thickness = 0.5.dp)

            // 微量营养素标题
            Text(
                text = "微量营养素目标",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = TextSecondary,
                modifier = Modifier.padding(bottom = 4.dp)
            )

            // 微量营养素行
            uiState.micronutrients.forEachIndexed { index, micro ->
                MicroTargetRow(
                    micro = micro,
                    onValueChange = { viewModel.onMicroTargetInput(index, it) },
                    onDelete = { viewModel.deleteMicronutrient(index) }
                )
            }

            // 添加营养素
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(AppShapes.Control)
                    .clickable { viewModel.openNutrientPicker() }
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("+ 添加营养素", fontSize = 13.sp, color = Primary, fontWeight = FontWeight.Medium)
            }

            // 保存按钮
            val saveInteraction = remember { MutableInteractionSource() }
            Button(
                onClick = { viewModel.saveTargets() },
                interactionSource = saveInteraction,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .height(38.dp)
                    .fluidPress(pressedScale = 0.96f, interactionSource = saveInteraction),
                shape = AppShapes.Control,
                colors = ButtonDefaults.buttonColors(containerColor = Primary)
            ) {
                Text("保存档案与目标", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

// ==================== 功能卡片 ====================

@Composable
private fun FeaturesCard(
    onTemplates: () -> Unit,
    onBodyStats: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        shape = AppShapes.Card,
        colors = CardDefaults.cardColors(containerColor = BgCard),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            SectionTitle("记录工具")

            DataRow(
                title = "食物模板",
                desc = "管理常用食物营养参数，录入时自动补全",
                onClick = onTemplates
            )
            DataRow(
                title = "身体记录",
                desc = "记录体重、体脂等趋势",
                onClick = onBodyStats
            )
        }
    }
}

// ==================== 数据管理卡片 ====================

@Composable
private fun DataManagementCard(viewModel: SettingsViewModel) {
    val context = LocalContext.current
    val today = remember { com.example.nutrition.domain.usecase.DateUtils.today() }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportJsonToUri(context, uri)
    }
    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importJsonFromUri(context, uri)
    }
    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) viewModel.exportCsvToUri(context, uri)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        shape = AppShapes.Card,
        colors = CardDefaults.cardColors(containerColor = BgCard),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            SectionTitle("文件备份与表格导出")

            DataRow(
                title = "导出 JSON 文件",
                desc = "保存完整备份到手机本地或网盘目录",
                onClick = { exportJsonLauncher.launch("wedo-backup-$today.json") }
            )
            DataRow(
                title = "从 JSON 文件导入",
                desc = "选择备份文件并预览恢复记录",
                onClick = { importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }
            )
            DataRow(
                title = "导出 CSV 表格",
                desc = "含 UTF-8 BOM，Excel 打开中文不乱码",
                onClick = { exportCsvLauncher.launch("wedo-records-$today.csv") }
            )

            HorizontalDivider(
                thickness = 0.5.dp,
                color = com.example.nutrition.ui.theme.Border,
                modifier = Modifier.padding(vertical = 6.dp)
            )
            SectionTitle("快捷操作")

            DataRow(
                title = "复制到剪贴板",
                desc = "复制全部 JSON 备份数据",
                onClick = { viewModel.exportData(context) }
            )
            DataRow(
                title = "从剪贴板粘贴导入",
                desc = "粘贴备份文本恢复记录",
                onClick = { viewModel.showImport() }
            )
            DataRow(
                title = "清空记录",
                desc = "清空全部饮食记录（保留目标）",
                isDanger = true,
                onClick = { viewModel.requestClear() }
            )
        }
    }
}

// ==================== 关于卡片 ====================

@Composable
private fun AboutCard(viewModel: SettingsViewModel, uiState: SettingsViewModel.UiState) {
    val context = LocalContext.current
    val updateManager = remember { com.example.nutrition.updater.UpdateManager.getInstance(context) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        shape = AppShapes.Card,
        colors = CardDefaults.cardColors(containerColor = BgCard),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(4.dp))

            // 完整 Brand Logo
            Image(
                painter = painterResource(R.drawable.ic_brand_logo_full),
                contentDescription = "WeDo Full Logo",
                modifier = Modifier
                    .size(72.dp)
                    .clip(AppShapes.AppIcon)
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "WeDo健康",
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = "本地优先 · 极简纯净 · 营养与身体管理",
                fontSize = 12.sp,
                color = TextSecondary
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = "版本 v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                fontSize = 11.sp,
                color = com.example.nutrition.ui.theme.TextPlaceholder
            )

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(thickness = 0.5.dp, color = com.example.nutrition.ui.theme.Border)
            Spacer(modifier = Modifier.height(8.dp))

            // 版本更新与下载状态区（与顶栏品牌弹窗复用同一组件）
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(AppShapes.Control)
                    .background(Primary.copy(alpha = 0.08f))
                    .padding(12.dp)
            ) {
                com.example.nutrition.ui.components.UpdateActionPanel(updateManager = updateManager)
            }
            Spacer(modifier = Modifier.height(10.dp))

            // 自动检测版本更新开关
            SwitchRow(
                title = "自动检测版本更新 (联网)",
                subtitle = "启动时静默检查 GitHub 发行版更新，离线时自动跳过",
                checked = updateManager.autoCheckEnabled,
                onCheckedChange = { updateManager.setAutoCheck(it) }
            )

            HorizontalDivider(thickness = 0.5.dp, color = com.example.nutrition.ui.theme.Border, modifier = Modifier.padding(vertical = 6.dp))

            // 存储占用
            AboutRow(
                label = "本地存储占用",
                value = "${uiState.storageInfo?.currentKB ?: "0"} KB (本地 SQLite 数据库)"
            )

            // 隐私保证
            AboutRow(
                label = "数据存储与隐私",
                value = "100% 本地保存，无第三方 SDK"
            )

            // 开源社区
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(AppShapes.Control)
                    .clickable {
                        try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, "https://github.com/Joshmax010/wedo-fitness".toUri()))
                        } catch (_: Exception) {
                            Toast.makeText(context, "未找到可用浏览器", Toast.LENGTH_SHORT).show()
                        }
                    }
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("开源主页 (PolyForm Noncommercial)", fontSize = 14.sp, color = TextSecondary)
                Text("GitHub ›", fontSize = 14.sp, color = Primary, fontWeight = FontWeight.SemiBold)
            }

            // 免责声明
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
            ) {
                Text(
                    text = "免责声明",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )
                Text(
                    text = "本工具仅提供数据记录与汇总功能，用于对比目标进度，不构成任何专业医疗或健身指导建议。",
                    fontSize = 12.sp,
                    color = TextSecondary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            // 备份提示
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .clip(AppShapes.Control)
                    .background(com.example.nutrition.ui.theme.Warning.copy(alpha = 0.08f))
                    .padding(12.dp)
            ) {
                Text(
                    text = "建议定期使用「数据管理」功能导出备份数据，卸载应用或清除应用数据可能导致本地记录丢失。",
                    fontSize = 12.sp,
                    color = com.example.nutrition.ui.theme.Warning
                )
            }
        }
    }
}

// ==================== 导入弹窗 ====================

@Composable
private fun ImportModal(viewModel: SettingsViewModel, uiState: SettingsViewModel.UiState) {
    AlertDialog(
        onDismissRequest = { viewModel.hideImport() },
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("导入数据", fontWeight = FontWeight.Bold, color = TextPrimary)
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button) { viewModel.hideImport() }
                        .semantics { contentDescription = "关闭导入弹窗" },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "×",
                        fontSize = 22.sp,
                        color = TextSecondary
                    )
                }
            }
        },
        text = {
            Column {
                if (!uiState.showPreview) {
                    // 文本输入
                    OutlinedTextField(
                        value = uiState.importText,
                        onValueChange = { viewModel.onImportTextInput(it) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp),
                        placeholder = {
                            Text("在此粘贴导出的 JSON 数据", color = TextPlaceholder)
                        },
                        textStyle = TextStyle(fontSize = 13.sp),
                        colors = nutritionFieldColors(),
                        shape = AppShapes.Control
                    )

                    // 错误提示
                    if (uiState.importError.isNotEmpty()) {
                        Row(
                            modifier = Modifier.padding(top = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("⚠", fontSize = 14.sp, color = Error)
                            Text(
                                uiState.importError,
                                fontSize = 13.sp,
                                color = Error
                            )
                        }
                    }
                } else {
                    // 预览
                    uiState.importPreview?.let { preview ->
                        ImportPreviewContent(preview = preview)
                    }
                }
            }
        },
        confirmButton = {
            if (!uiState.showPreview) {
                Button(
                    onClick = { viewModel.doPreview() },
                    shape = AppShapes.Control,
                    colors = ButtonDefaults.buttonColors(containerColor = Primary)
                ) {
                    Text("预览", fontWeight = FontWeight.SemiBold)
                }
            } else {
                Button(
                    onClick = { viewModel.confirmImport() },
                    shape = AppShapes.Control,
                    colors = ButtonDefaults.buttonColors(containerColor = Primary)
                ) {
                    Text("确认导入", fontWeight = FontWeight.SemiBold)
                }
            }
        },
        dismissButton = {
            if (!uiState.showPreview) {
                OutlinedButton(
                    onClick = { viewModel.hideImport() },
                    shape = AppShapes.Control
                ) {
                    Text("取消", color = TextSecondary)
                }
            } else {
                OutlinedButton(
                    onClick = { viewModel.backToEdit() },
                    shape = AppShapes.Control
                ) {
                    Text("返回", color = TextSecondary)
                }
            }
        }
    )
}

// ==================== 导入预览内容 ====================

@Composable
private fun ImportPreviewContent(preview: BackupManager.BackupPreview) {
    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        Text(
            text = "数据概览",
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimary,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        // 天数 + 记录数
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            PreviewStat(preview.dayCount.toString(), "天数")
            PreviewStat(preview.recordCount.toString(), "记录数")
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (preview.earliestDate.isNotEmpty()) {
            PreviewDetail("日期范围", "${preview.earliestDate} ~ ${preview.latestDate}")
        }
        if (preview.hasTargets) {
            preview.targetCalories?.let { PreviewDetail("热量目标", "${UnitConverter.formatNutrient(it)} kcal") }
            preview.targetProtein?.let { PreviewDetail("蛋白质目标", "${UnitConverter.formatNutrient(it)} g") }
        }
        if (preview.templateCount > 0) {
            PreviewDetail("自定义模板", "${preview.templateCount} 个")
        }
        if (preview.bodyRecordCount > 0) {
            PreviewDetail("身体记录", "${preview.bodyRecordCount} 条")
        }
        PreviewDetail("数据版本", "v${preview.schemaVersion}")
        if (preview.exportedAt.isNotEmpty()) {
            PreviewDetail("导出时间", preview.exportedAt)
        }

        // 警告
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
                .clip(AppShapes.Control)
                .background(Error.copy(alpha = 0.08f))
                .padding(10.dp)
        ) {
            Text(
                text = "确认导入将覆盖当前数据，此操作不可撤销",
                fontSize = 12.sp,
                color = Error
            )
        }
    }
}

// ==================== 通用组件 ====================

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        color = TextPrimary,
        modifier = Modifier.padding(bottom = 4.dp)
    )
}


@Composable
private fun MicroTargetRow(
    micro: SettingsViewModel.MicroTargetRow,
    onValueChange: (String) -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(modifier = Modifier.weight(0.35f), verticalAlignment = Alignment.CenterVertically) {
            Text(micro.name, fontSize = 13.sp, color = TextPrimary, fontWeight = FontWeight.Medium)
            Text(" ${micro.unit}", fontSize = 11.sp, color = TextPlaceholder)
        }
        Row(
            modifier = Modifier.weight(0.65f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            CompactTextField(
                value = micro.target,
                onValueChange = onValueChange,
                placeholder = "目标值",
                keyboardType = KeyboardType.Decimal,
                shape = AppShapes.Control,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(AppShapes.Tag)
                    .clickable(role = Role.Button, onClick = onDelete)
                    .semantics { contentDescription = "删除${micro.name}目标" },
                contentAlignment = Alignment.Center
            ) {
                Text("×", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Error)
            }
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val rowInteraction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .fluidPress(pressedScale = 0.985f, interactionSource = rowInteraction)
            .clip(AppShapes.Control)
            .toggleable(
                value = checked,
                role = Role.Switch,
                interactionSource = rowInteraction,
                indication = null
            ) { next ->
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(next)
            }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                text = title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = TextPrimary
            )
            subtitle?.let {
                Text(text = it, fontSize = 11.sp, color = TextPlaceholder, modifier = Modifier.padding(top = 1.dp))
            }
        }
        FluidSwitch(
            checked = checked,
            onCheckedChange = null,
            interactionSource = rowInteraction
        )
    }
}

@Composable
private fun DataRow(
    title: String,
    desc: String,
    isDanger: Boolean = false,
    badgeDot: Boolean = false,
    onClick: () -> Unit
) {
    val rowInteraction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .fluidPress(pressedScale = 0.985f, interactionSource = rowInteraction)
            .clip(AppShapes.Control)
            .clickable(interactionSource = rowInteraction, indication = null, onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (isDanger) Error else TextPrimary
                )
                if (badgeDot) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF4CAF50))
                    )
                }
            }
            Text(text = desc, fontSize = 11.sp, color = TextPlaceholder)
        }
        Text(
            text = "›",
            fontSize = 18.sp,
            color = TextPlaceholder
        )
    }
}

@Composable
private fun AboutRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(label, fontSize = 13.sp, color = TextSecondary)
        Text(
            text = value,
            fontSize = 13.sp,
            color = TextPrimary,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun PreviewStat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Primary)
        Text(label, fontSize = 12.sp, color = TextPlaceholder)
    }
}

@Composable
private fun PreviewDetail(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 12.sp, color = TextSecondary)
        Text(value, fontSize = 12.sp, color = TextPrimary)
    }
}

// ==================== 身体档案卡片 ====================

@Composable
private fun BodyProfileCard(
    viewModel: SettingsViewModel,
    uiState: SettingsViewModel.UiState,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        shape = AppShapes.Card,
        colors = CardDefaults.cardColors(containerColor = BgCard),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            SectionTitle("身体档案")

            // 性别（单行内联）
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("性别", fontSize = 13.sp, color = TextPrimary, fontWeight = FontWeight.Medium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Gender.entries.forEach { g ->
                        Row(
                            modifier = Modifier
                                .clip(AppShapes.Tag)
                                .clickable { viewModel.onGenderInput(g) }
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = uiState.gender == g,
                                onClick = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = g.displayName,
                                fontSize = 13.sp,
                                color = TextPrimary,
                                modifier = Modifier.padding(start = 6.dp)
                            )
                        }
                    }
                }
            }

            // 年龄 / 身高 / 体重（同行三列）
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NutritionField(
                    label = "年龄",
                    unit = "岁",
                    value = uiState.age,
                    placeholder = "25",
                    keyboardType = KeyboardType.Number,
                    onValueChange = viewModel::onAgeInput,
                    modifier = Modifier.weight(1f)
                )
                NutritionField(
                    label = "身高",
                    unit = "cm",
                    value = uiState.height,
                    placeholder = "170",
                    onValueChange = viewModel::onHeightInput,
                    modifier = Modifier.weight(1f)
                )
                NutritionField(
                    label = "体重",
                    unit = "kg",
                    value = uiState.weight,
                    placeholder = "65",
                    onValueChange = viewModel::onWeightInput,
                    modifier = Modifier.weight(1f)
                )
            }

            // 活动系数
            Text(
                text = "活动量",
                fontSize = 13.sp,
                color = TextPrimary,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
            )
            ActivityLevel.entries.forEach { level ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(AppShapes.Tag)
                        .clickable { viewModel.onActivityLevelInput(level) }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = uiState.activityLevel == level,
                        onClick = null,
                        modifier = Modifier.padding(4.dp).size(18.dp)
                    )
                    Column(modifier = Modifier.padding(start = 6.dp)) {
                        Text(
                            text = level.displayName,
                            fontSize = 13.sp,
                            color = TextPrimary
                        )
                        Text(
                            text = level.description,
                            fontSize = 11.sp,
                            color = TextPlaceholder
                        )
                    }
                }
            }

            // 计算按钮
            val calcInteraction = remember { MutableInteractionSource() }
            Button(
                onClick = { viewModel.calculateRecommendations() },
                interactionSource = calcInteraction,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .height(38.dp)
                    .fluidPress(pressedScale = 0.96f, interactionSource = calcInteraction),
                shape = AppShapes.Control,
                colors = ButtonDefaults.buttonColors(containerColor = Primary)
            ) {
                Text("自动计算推荐值", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

// ==================== 推荐值预览弹窗 ====================

@Composable
private fun CalculationDialog(viewModel: SettingsViewModel, uiState: SettingsViewModel.UiState) {
    val result = uiState.calcResult ?: return
    val bmr = result.bmr
    val tdee = result.tdee
    val targets = result.targets

    AlertDialog(
        onDismissRequest = { viewModel.dismissCalcDialog() },
        title = { Text("推荐目标", fontWeight = FontWeight.Bold, color = TextPrimary) },
        text = {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    CalcStatItem("BMR", "${bmr.toInt()} kcal")
                    CalcStatItem("TDEE", "${tdee.toInt()} kcal")
                }
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(thickness = 0.5.dp)
                Spacer(modifier = Modifier.height(12.dp))
                PreviewDetail("热量", "${targets.calories.toInt()} kcal")
                PreviewDetail("蛋白质", "${UnitConverter.formatNutrient(targets.protein)} g")
                PreviewDetail("脂肪", "${UnitConverter.formatNutrient(targets.fat)} g")
                PreviewDetail("碳水", "${UnitConverter.formatNutrient(targets.carbs)} g")
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "注：推荐值基于 Mifflin-St Jeor 公式估算，仅供参考。",
                    fontSize = 12.sp,
                    color = TextPlaceholder
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { viewModel.applyCalculatedTargets() },
                shape = AppShapes.Control,
                colors = ButtonDefaults.buttonColors(containerColor = Primary)
            ) {
                Text("应用到表单", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = { viewModel.dismissCalcDialog() },
                shape = AppShapes.Control
            ) {
                Text("取消", color = TextSecondary)
            }
        }
    )
}

@Composable
private fun CalcStatItem(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Primary)
        Text(label, fontSize = 12.sp, color = TextPlaceholder)
    }
}
