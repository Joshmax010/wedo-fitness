package com.example.nutrition.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.WbTwilight
import com.example.nutrition.ui.theme.AppShapes
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nutrition.domain.model.MealKey
import com.example.nutrition.ui.motion.LocalReducedMotion
import com.example.nutrition.ui.motion.MotionTokens
import com.example.nutrition.ui.motion.NumericTicker
import com.example.nutrition.ui.theme.BgCard
import com.example.nutrition.ui.theme.BgMain
import com.example.nutrition.ui.theme.Info
import com.example.nutrition.ui.theme.Primary
import com.example.nutrition.ui.theme.TextPlaceholder
import com.example.nutrition.ui.theme.TextPrimary
import com.example.nutrition.ui.theme.Warning

/**
 * 餐次行组件 —— 展示统一圆角矢量图标徽章、餐次名称、记录数、热量与占日百分比。
 * 点击时 HapticFeedback 轻触反馈 + 缩放动画
 *
 * @param mealKey 餐次枚举
 * @param calories 该餐次已摄入热量
 * @param count 该餐次记录数
 * @param dailyTarget 每日总目标热量（用于计算占比）
 * @param onClick 点击回调
 */
@Composable
fun MealCard(
    mealKey: MealKey,
    calories: Int = 0,
    count: Int = 0,
    dailyTarget: Double = 0.0,
    modifier: Modifier = Modifier,
    onClick: (MealKey) -> Unit = {}
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val reducedMotion = LocalReducedMotion.current
    val haptic = LocalHapticFeedback.current

    // 可打断物理按压缩放（GPU Transform）
    val scale by animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) 0.97f else 1f,
        animationSpec = if (isPressed) MotionTokens.snappy(reducedMotion) else MotionTokens.tactile(reducedMotion),
        label = "mealCardScale"
    )

    // 图标缩放动画
    val iconScale by animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) 0.90f else 1f,
        animationSpec = if (isPressed) MotionTokens.snappy(reducedMotion) else MotionTokens.tactile(reducedMotion),
        label = "iconScale"
    )

    // 热量占比
    val percent = if (dailyTarget > 0 && calories > 0) {
        (calories / dailyTarget * 100).toInt()
    } else {
        0
    }

    // 餐次矢量图标与色调（与设置页 TintedIconBadge 保持同一图标语法）
    val isDark = BgMain.luminance() < 0.5f
    val (mealIcon, mealTint) = when (mealKey) {
        MealKey.BREAKFAST -> Icons.Rounded.WbTwilight to Warning
        MealKey.LUNCH     -> Icons.Rounded.Restaurant to Primary
        MealKey.DINNER    -> Icons.Rounded.NightsStay to Info
        MealKey.SNACK     -> Icons.Rounded.LocalCafe to (if (isDark) Color(0xFFC5A8F0) else Color(0xFF8E6CC7))
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(AppShapes.Control)
            .background(BgCard)
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick(mealKey)
            }
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 左侧：图标 + 信息
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TintedIconBadge(
                icon = mealIcon,
                tint = mealTint,
                size = 30.dp,
                iconSize = 17.dp,
                modifier = Modifier.graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                }
            )

            // 餐次信息
            Column {
                Text(
                    text = mealKey.displayName,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextPrimary
                )
                Text(
                    text = if (count > 0) "$count 条记录" else "未记录",
                    fontSize = 11.sp,
                    color = TextPlaceholder
                )
            }
        }

        // 右侧：热量 + 占比
        AnimatedContent(
            targetState = calories > 0,
            transitionSpec = { fadeIn(MotionTokens.fade(150)) togetherWith fadeOut(MotionTokens.fade(120)) },
            label = "mealCaloriesState"
        ) { hasCalories ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                if (hasCalories) {
                    NumericTicker(
                        text = "$calories",
                        numericValue = calories.toDouble(),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Primary
                    )
                    Text(
                        text = "kcal",
                        fontSize = 10.sp,
                        color = TextPlaceholder,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                    if (percent > 0) {
                        Text(
                            text = "${percent}%",
                            fontSize = 10.sp,
                            color = TextPlaceholder,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            modifier = Modifier.padding(start = 4.dp, bottom = 2.dp)
                        )
                    }
                } else {
                    Text(
                        text = "-",
                        fontSize = 14.sp,
                        color = TextPlaceholder
                    )
                }
            }
        }
    }
}
