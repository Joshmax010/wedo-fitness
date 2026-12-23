package com.example.nutrition.ui.components

import com.example.nutrition.domain.usecase.UnitConverter

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nutrition.domain.constants.NutrientConstants
import com.example.nutrition.domain.model.MealRecord
import com.example.nutrition.ui.motion.LocalReducedMotion
import com.example.nutrition.ui.motion.MotionTokens
import com.example.nutrition.ui.motion.fluidPress
import com.example.nutrition.ui.theme.BgCard
import com.example.nutrition.ui.theme.BgMain
import com.example.nutrition.ui.theme.Error
import com.example.nutrition.ui.theme.Info
import com.example.nutrition.ui.theme.Primary
import com.example.nutrition.ui.theme.TextInverse
import com.example.nutrition.ui.theme.TextPrimary
import com.example.nutrition.ui.theme.TextSecondary

/**
 * 记录条目组件 —— 对应小程序 record-item 组件
 *
 * 显示食物名称/热量/宏量标签/微量标签
 * 左滑删除（Material3 SwipeToDismissBox）
 * 微量营养素 key → 中文名解析（NutrientConstants）
 *
 * @param record 记录数据
 * @param onEdit 点击编辑回调
 * @param onDelete 删除回调
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordItem(
    record: MealRecord,
    modifier: Modifier = Modifier,
    isDismissed: Boolean = false,
    isEditing: Boolean = false,
    onEdit: (String) -> Unit = {},
    onDelete: (String) -> Unit = {}
) {
    val cardShape = RoundedCornerShape(12.dp)
    val reducedMotion = LocalReducedMotion.current
    val haptic = LocalHapticFeedback.current
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onDelete(record.id)
                false // 不自动移除，等外部确认后再通过列表更新移除，或者取消后重置
            } else {
                false
            }
        },
        positionalThreshold = { totalDistance -> totalDistance * 0.35f }
    )

    val willDelete = dismissState.targetValue == SwipeToDismissBoxValue.EndToStart
    LaunchedEffect(willDelete) {
        if (willDelete) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    val deleteBgColor by animateColorAsState(
        targetValue = if (willDelete) Error else Error.copy(alpha = 0.72f),
        animationSpec = MotionTokens.colorSpec(140),
        label = "swipeDeleteBg"
    )
    val iconPopScale by animateFloatAsState(
        targetValue = if (willDelete && !reducedMotion) 1.22f else 0.92f,
        animationSpec = MotionTokens.tactile(reducedMotion),
        label = "swipeTrashScale"
    )

    // 当外部状态显示未被删除（比如取消了确认）时，如果当前处于 dismissed 状态，则重置
    LaunchedEffect(isDismissed) {
        if (!isDismissed && dismissState.currentValue != SwipeToDismissBoxValue.Settled) {
            dismissState.reset()
        }
    }

    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {
            // 红色删除背景 + 阈值触达弹出反馈
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(cardShape)
                    .background(if (dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart) deleteBgColor else BgCard),
                contentAlignment = Alignment.CenterEnd
            ) {
                if (dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart) Row(
                    modifier = Modifier.padding(end = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "删除",
                        tint = TextInverse,
                        modifier = Modifier.graphicsLayer {
                            scaleX = iconPopScale
                            scaleY = iconPopScale
                        }
                    )
                    Text(
                        text = "删除",
                        color = TextInverse,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        },
        enableDismissFromStartToEnd = false,
        modifier = modifier.clip(cardShape)
    ) {
        // 卡片内容
        val cardInteraction = remember { MutableInteractionSource() }
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .fluidPress(pressedScale = 0.985f, interactionSource = cardInteraction)
                .clickable(interactionSource = cardInteraction, indication = null) { onEdit(record.id) },
            shape = cardShape,
            colors = CardDefaults.cardColors(containerColor = BgCard),
            border = if (isEditing) BorderStroke(1.2.dp, Primary.copy(alpha = 0.65f)) else null,
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Box(modifier = Modifier.padding(10.dp)) {
                RecordItemContent(record = record, isEditing = isEditing)
            }
        }
    }
}

/**
 * 记录卡片内部内容
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecordItemContent(record: MealRecord, isEditing: Boolean) {
    androidx.compose.foundation.layout.Column {
        // 头部：名称（+ 编辑中标识） + 克重 + 热量
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = record.name.ifEmpty { "未命名" },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isEditing) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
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
            val weightText = if (record.weightGrams == 100.0) "" else "${UnitConverter.formatNutrient(record.weightGrams)}g · "
            Text(
                text = "${weightText}${record.calories.toInt()} kcal",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = Primary
            )
        }

        // 宏量营养素标签
        val macroTags = buildList {
            if (record.protein > 0) add("蛋白质 ${UnitConverter.formatNutrient(record.protein)}g")
            if (record.fat > 0) add("脂肪 ${UnitConverter.formatNutrient(record.fat)}g")
            if (record.carbs > 0) add("碳水 ${UnitConverter.formatNutrient(record.carbs)}g")
        }

        if (macroTags.isNotEmpty()) {
            FlowRow(
                modifier = Modifier.padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                macroTags.forEach { tag ->
                    NutrientTag(text = tag, isMicro = false)
                }
            }
        }

        // 微量营养素标签（解析中文名称，受全局显示开关控制）
        val showMicronutrients = com.example.nutrition.ui.theme.LocalAppearance.current.showMicronutrients
        if (showMicronutrients) {
            val displayMicros = record.micronutrients.map { micro ->
                val name = NutrientConstants.getMicroName(micro.key)
                val unit = NutrientConstants.getMicroUnit(micro.key)
                Triple(micro.key, name, "${UnitConverter.formatNutrient(micro.value)}$unit")
            }

            if (displayMicros.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    displayMicros.forEach { (_, name, valueStr) ->
                        NutrientTag(text = "$name $valueStr", isMicro = true)
                    }
                }
            }
        }
    }
}

/**
 * 营养素标签（宏量灰色底 / 微量蓝色底）
 */
@Composable
private fun NutrientTag(text: String, isMicro: Boolean) {
    val bgColor = if (isMicro) Info.copy(alpha = 0.08f) else BgMain
    val textColor = if (isMicro) Info else TextSecondary

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(bgColor)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            color = textColor
        )
    }
}

