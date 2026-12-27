package com.example.nutrition.ui.screens

import com.example.nutrition.ui.components.CompactTextField
import com.example.nutrition.ui.components.NutritionField
import com.example.nutrition.ui.components.ObserveUiEvents
import com.example.nutrition.ui.components.softCardBorder
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.example.nutrition.ui.theme.AppShapes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.nutrition.NutritionApp
import com.example.nutrition.domain.usecase.UnitConverter
import com.example.nutrition.domain.model.FoodTemplate
import com.example.nutrition.ui.theme.BgCard
import com.example.nutrition.ui.theme.BgMain
import com.example.nutrition.ui.theme.Error
import com.example.nutrition.ui.theme.Primary
import com.example.nutrition.ui.theme.TextPlaceholder
import com.example.nutrition.ui.theme.TextPrimary
import com.example.nutrition.ui.theme.TextSecondary
import com.example.nutrition.viewmodel.FoodTemplateViewModel
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.example.nutrition.ui.motion.LocalReducedMotion
import com.example.nutrition.ui.motion.MotionTokens
import com.example.nutrition.ui.motion.fluidPress
import kotlinx.coroutines.launch

/**
 * 食物模板管理页
 *
 * 展示预设和自定义模板，支持新增/删除/搜索
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FoodTemplateScreen(
    viewModel: FoodTemplateViewModel = viewModel(
        factory = NutritionApp.appViewModelFactory { repo, _ -> FoodTemplateViewModel(repo) }
    )
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.initialize()
    }

    ObserveUiEvents(viewModel.events, blocked = uiState.showAddDialog || uiState.showFilterDialog || uiState.deleteId != null)

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val reducedMotion = LocalReducedMotion.current
    val itemPlacementSpec = MotionTokens.fluidIntOffset(reducedMotion)
    val itemFadeInSpec = MotionTokens.fade<Float>(180)
    val itemFadeOutSpec = MotionTokens.fade<Float>(140)
    com.example.nutrition.ui.navigation.TrackRootTitleScroll {
        if (listState.firstVisibleItemIndex == 0) listState.firstVisibleItemScrollOffset.toFloat()
        else Float.POSITIVE_INFINITY
    }

    val showScrollToTop by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 2 }
    }
    val filtered = remember(uiState.templates, uiState.searchQuery, uiState.selectedFilterTags) {
        viewModel.filteredTemplates()
    }
    val availableTags = remember(uiState.templates, uiState.templateTags) {
        viewModel.availableTags()
    }

    Box(Modifier.fillMaxSize().background(BgMain)) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = com.example.nutrition.ui.navigation.LocalPageContentPadding.current
        ) {
            item {
                Column {
                    com.example.nutrition.ui.navigation.PageTitle("食物模板", modifier = Modifier.padding(horizontal = 12.dp))
                    uiState.dataError?.let { DataLoadError(it, viewModel::initialize) }
                    SearchBar(
                        query = uiState.searchQuery,
                        onQueryChange = viewModel::onSearchQueryChange,
                        onAddClick = viewModel::openAddDialog
                    )
                    QuickTagFilterBar(
                        availableTags = availableTags, selectedTags = uiState.selectedFilterTags,
                        onTagToggle = viewModel::toggleFilterTag, onOpenAll = viewModel::openFilterDialog
                    )
                    SelectedTagRow(
                        selectedTags = uiState.selectedFilterTags,
                        onTagRemove = viewModel::toggleFilterTag, onClear = viewModel::clearFilterTags
                    )
                }
            }
            if (filtered.isEmpty() && uiState.dataError == null) {
                item {
                    Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                        Text("暂无匹配模板", color = TextPlaceholder)
                    }
                }
            }
            items(filtered, key = { it.id }) { template ->
                Box(
                    Modifier
                        .animateItem(itemFadeInSpec, itemPlacementSpec, itemFadeOutSpec)
                        .padding(horizontal = 12.dp)
                ) {
                    TemplateItem(template = template,
                        onEdit = { viewModel.openEditDialog(template) },
                        onDelete = viewModel::requestDelete)
                }
            }
        }

        // 回到顶部按钮
        val fabInteraction = remember { MutableInteractionSource() }
        AnimatedVisibility(
            visible = showScrollToTop,
            enter = if (reducedMotion) fadeIn(MotionTokens.reducedTween())
            else fadeIn(MotionTokens.fade(180)) + scaleIn(initialScale = 0.75f, animationSpec = MotionTokens.tactile()),
            exit = if (reducedMotion) fadeOut(MotionTokens.reducedTween())
            else fadeOut(MotionTokens.fade(130)) + scaleOut(targetScale = 0.8f, animationSpec = MotionTokens.snappy()),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 24.dp)
        ) {
            FloatingActionButton(
                onClick = { coroutineScope.launch { listState.animateScrollToItem(0) } },
                interactionSource = fabInteraction,
                modifier = Modifier.fluidPress(pressedScale = 0.90f, interactionSource = fabInteraction),
                containerColor = Primary,
                contentColor = com.example.nutrition.ui.theme.TextInverse,
                elevation = FloatingActionButtonDefaults.elevation(4.dp)
            ) {
                Icon(Icons.Default.KeyboardArrowUp, contentDescription = "回到顶部")
            }
        }
    }

    if (uiState.showAddDialog) {
        AddTemplateDialog(viewModel = viewModel, uiState = uiState)
    }

    if (uiState.showFilterDialog) {
        FilterDialog(viewModel = viewModel, uiState = uiState)
    }

    uiState.deleteId?.let {
        AlertDialog(
            onDismissRequest = { viewModel.dismissDelete() },
            title = { Text("确认删除", fontWeight = FontWeight.Bold, color = TextPrimary) },
            text = { Text("删除后不可恢复，确定删除吗？", color = TextSecondary) },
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickTagFilterBar(
    availableTags: List<String>,
    selectedTags: Set<String>,
    onTagToggle: (String) -> Unit,
    onOpenAll: () -> Unit
) {
    val quickTags = rememberQuickTags(availableTags)
    if (quickTags.isEmpty()) return

    val scrollState = rememberScrollState()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(scrollState),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val haptic = LocalHapticFeedback.current
            quickTags.forEach { tag ->
                val isSelected = tag in selectedTags
                val pillBg by animateColorAsState(
                    targetValue = if (isSelected) Primary else BgCard,
                    animationSpec = MotionTokens.colorSpec(160),
                    label = "quickTagBg"
                )
                val pillText by animateColorAsState(
                    targetValue = if (isSelected) com.example.nutrition.ui.theme.TextInverse else TextPrimary,
                    animationSpec = MotionTokens.colorSpec(160),
                    label = "quickTagText"
                )
                val tagInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .fluidPress(pressedScale = 0.93f, interactionSource = tagInteraction)
                        .clip(AppShapes.Pill)
                        .background(pillBg)
                        .then(
                            if (!isSelected) Modifier.border(0.5.dp, com.example.nutrition.ui.theme.Divider.copy(alpha = 0.5f), AppShapes.Pill)
                            else Modifier
                        )
                        .clickable(interactionSource = tagInteraction, indication = null) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onTagToggle(tag)
                        }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = tag,
                        fontSize = 12.sp,
                        color = pillText,
                        fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal
                    )
                }
            }
        }

        val allInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .fluidPress(pressedScale = 0.93f, interactionSource = allInteraction)
                .clip(AppShapes.Pill)
                .background(BgCard)
                .border(softCardBorder(), AppShapes.Pill)
                .clickable(interactionSource = allInteraction, indication = null) { onOpenAll() }
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                text = "全部 ▾",
                fontSize = 12.sp,
                color = TextSecondary
            )
        }
    }
}

@Composable
private fun rememberQuickTags(availableTags: List<String>): List<String> {
    val curated = listOf("主食", "蛋奶", "肉类", "海鲜", "豆制品", "蔬菜", "菌菇藻类", "水果", "坚果", "零食", "饮品", "调味品")
    return curated.filter { it in availableTags }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SelectedTagRow(
    selectedTags: Set<String>,
    onTagRemove: (String) -> Unit,
    onClear: () -> Unit
) {
    val reducedMotion = LocalReducedMotion.current
    AnimatedVisibility(
        visible = selectedTags.isNotEmpty(),
        enter = if (reducedMotion) fadeIn(MotionTokens.reducedTween())
        else expandVertically(MotionTokens.fluidIntSize()) + fadeIn(MotionTokens.fade(150)),
        exit = if (reducedMotion) fadeOut(MotionTokens.reducedTween())
        else shrinkVertically(MotionTokens.snappy()) + fadeOut(MotionTokens.fade(120))
    ) {
        Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FlowRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            selectedTags.forEach { tag ->
                Row(
                    modifier = Modifier
                        .clip(AppShapes.Pill)
                        .background(Primary)
                        .clickable(role = Role.Button) { onTagRemove(tag) }
                        .semantics { contentDescription = "取消筛选标签 $tag" }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = tag,
                        fontSize = 12.sp,
                        color = com.example.nutrition.ui.theme.TextInverse
                    )
                    Text(
                        text = "×",
                        fontSize = 14.sp,
                        color = com.example.nutrition.ui.theme.TextInverse
                    )
                }
            }
        }
            Text(
                text = "清除",
                fontSize = 12.sp,
                color = TextSecondary,
                modifier = Modifier.clickable { onClear() }
            )
        }
    }
}

@Composable
private fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onAddClick: () -> Unit
) {
    val addInteraction = remember { MutableInteractionSource() }
    val isDark = BgMain.luminance() < 0.5f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompactTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.weight(1f),
            placeholder = "搜索模板，如 米饭、鸡胸肉",
            keyboardType = KeyboardType.Text,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = TextPlaceholder,
                    modifier = Modifier.size(18.dp)
                )
            }
        )
        Row(
            modifier = Modifier
                .height(38.dp)
                .fluidPress(pressedScale = 0.93f, interactionSource = addInteraction)
                .clip(AppShapes.Pill)
                .background(Primary.copy(alpha = if (isDark) 0.18f else 0.12f))
                .border(0.5.dp, Primary.copy(alpha = if (isDark) 0.30f else 0.22f), AppShapes.Pill)
                .clickable(
                    interactionSource = addInteraction,
                    indication = null,
                    role = Role.Button,
                    onClick = onAddClick
                )
                .semantics { contentDescription = "新增食物模板" }
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = Primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = "新建",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = Primary,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TemplateItem(
    template: FoodTemplate,
    onEdit: (String) -> Unit,
    onDelete: (String) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = AppShapes.Card,
        colors = CardDefaults.cardColors(containerColor = BgCard),
        border = softCardBorder(),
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = template.name,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (template.isPreset) {
                        Text(
                            text = "  预设",
                            fontSize = 11.sp,
                            color = Primary,
                            modifier = Modifier.padding(start = 6.dp)
                        )
                    }
                }
                Text(
                    text = "${template.calories.toInt()} kcal · 蛋 ${UnitConverter.formatNutrient(template.protein)}g · 脂 ${UnitConverter.formatNutrient(template.fat)}g · 碳 ${UnitConverter.formatNutrient(template.carbs)}g",
                    fontSize = 11.sp,
                    color = TextSecondary,
                    modifier = Modifier.padding(top = 2.dp)
                )
                if (template.tags.isNotEmpty()) {
                    FlowRow(
                        modifier = Modifier.padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        template.tags.forEach { tag ->
                            Box(
                                modifier = Modifier
                                    .clip(AppShapes.Tag)
                                    .background(BgMain)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = tag,
                                    fontSize = 11.sp,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
                if (template.source.isNotEmpty()) {
                    Text(
                        text = template.source,
                        fontSize = 11.sp,
                        color = TextPlaceholder,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(AppShapes.Tag)
                        .clickable { onEdit(template.id) }
                        .padding(6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "编辑",
                        fontSize = 12.sp,
                        color = Primary,
                        fontWeight = FontWeight.Medium
                    )
                }
                if (!template.isPreset) {
                    Box(
                        modifier = Modifier
                            .clip(AppShapes.Tag)
                            .clickable { onDelete(template.id) }
                            .padding(6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "删除",
                            fontSize = 12.sp,
                            color = Error,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterDialog(viewModel: FoodTemplateViewModel, uiState: FoodTemplateViewModel.UiState) {
    AlertDialog(
        onDismissRequest = { viewModel.closeFilterDialog() },
        title = {
            Text("按标签筛选", fontWeight = FontWeight.Bold, color = TextPrimary)
        },
        text = {
            val available = remember(uiState.templates, uiState.templateTags) { viewModel.availableTags() }
            Column {
                if (available.isEmpty()) {
                    Text("暂无标签", color = TextSecondary)
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        available.forEach { tag ->
                            val isSelected = tag in uiState.selectedFilterTags
                            Box(
                                modifier = Modifier
                                    .clip(AppShapes.Pill)
                                    .background(if (isSelected) Primary else BgMain)
                                    .clickable { viewModel.toggleFilterTag(tag) }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = tag,
                                    fontSize = 13.sp,
                                    color = if (isSelected) com.example.nutrition.ui.theme.TextInverse else TextPrimary,
                                    fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { viewModel.closeFilterDialog() }) {
                Text("确定", color = Primary, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = { viewModel.clearFilterTags(); viewModel.closeFilterDialog() }) {
                Text("清除", color = TextSecondary)
            }
        }
    )
}

@Composable
private fun AddTemplateDialog(viewModel: FoodTemplateViewModel, uiState: FoodTemplateViewModel.UiState) {
    AlertDialog(
        onDismissRequest = { viewModel.closeAddDialog() },
        title = {
            Text(
                text = if (uiState.editingId != null) "编辑模板" else "新增自定义模板",
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                NutritionField(label = "名称", value = uiState.templateName, onValueChange = viewModel::onNameInput, required = true, keyboardType = KeyboardType.Text, placeholder = "如 水煮蛋")
                NutritionField(label = "热量", unit = "kcal/100g", value = uiState.templateCalories, onValueChange = viewModel::onCaloriesInput, required = true, keyboardType = KeyboardType.Decimal, placeholder = "必填")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    NutritionField(label = "蛋白质", unit = "g", value = uiState.templateProtein, onValueChange = viewModel::onProteinInput, keyboardType = KeyboardType.Decimal, placeholder = "选填", modifier = Modifier.weight(1f))
                    NutritionField(label = "脂肪", unit = "g", value = uiState.templateFat, onValueChange = viewModel::onFatInput, keyboardType = KeyboardType.Decimal, placeholder = "选填", modifier = Modifier.weight(1f))
                    NutritionField(label = "碳水", unit = "g", value = uiState.templateCarbs, onValueChange = viewModel::onCarbsInput, keyboardType = KeyboardType.Decimal, placeholder = "选填", modifier = Modifier.weight(1f))
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))

                TemplateTagEditor(viewModel = viewModel, uiState = uiState)
            }
        },
        confirmButton = {
            Button(
                onClick = { viewModel.saveTemplate() },
                shape = AppShapes.Control,
                colors = ButtonDefaults.buttonColors(containerColor = Primary)
            ) {
                Text(
                    text = if (uiState.editingId != null) "更新" else "保存",
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = { viewModel.closeAddDialog() },
                shape = AppShapes.Control
            ) {
                Text("取消", color = TextSecondary)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TemplateTagEditor(viewModel: FoodTemplateViewModel, uiState: FoodTemplateViewModel.UiState) {
    Column {
        Text(
            text = "标签",
            fontSize = 14.sp,
            color = TextPrimary,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(bottom = 4.dp)
        )

        // 已选标签
        if (uiState.templateTags.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 8.dp)
            ) {
                uiState.templateTags.forEach { tag ->
                    Row(
                        modifier = Modifier
                            .clip(AppShapes.Pill)
                            .background(Primary)
                            .clickable(role = Role.Button) { viewModel.removeTemplateTag(tag) }
                            .semantics { contentDescription = "移除标签 $tag" }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = tag,
                            fontSize = 12.sp,
                            color = com.example.nutrition.ui.theme.TextInverse
                        )
                        Text(
                            text = "×",
                            fontSize = 14.sp,
                            color = com.example.nutrition.ui.theme.TextInverse
                        )
                    }
                }
            }
        }

        // 添加新标签
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(bottom = 8.dp)
        ) {
            CompactTextField(
                value = uiState.newTagInput,
                onValueChange = viewModel::onNewTagInput,
                modifier = Modifier.weight(1f),
                placeholder = "输入新标签，如 高蛋白",
                keyboardType = KeyboardType.Text,
                shape = AppShapes.Control
            )
            OutlinedButton(
                onClick = { viewModel.addNewTag() },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier.height(38.dp),
                shape = AppShapes.Control
            ) {
                Text("添加", color = Primary, fontSize = 13.sp)
            }
        }

        // 已有标签候选
        val available = remember(uiState.templates, uiState.templateTags) {
            viewModel.availableTags().filter { it !in uiState.templateTags }
        }
        if (available.isNotEmpty()) {
            Text(
                text = "点击添加已有标签：",
                fontSize = 12.sp,
                color = TextPlaceholder,
                modifier = Modifier.padding(bottom = 4.dp)
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                available.forEach { tag ->
                    Box(
                        modifier = Modifier
                            .clip(AppShapes.Pill)
                            .background(BgMain)
                            .clickable { viewModel.toggleTemplateTag(tag) }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = tag,
                            fontSize = 12.sp,
                            color = TextPrimary
                        )
                    }
                }
            }
        }
    }
}


