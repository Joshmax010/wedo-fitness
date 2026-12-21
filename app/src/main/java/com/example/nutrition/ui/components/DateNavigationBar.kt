package com.example.nutrition.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nutrition.ui.motion.DirectionalSlideText
import com.example.nutrition.ui.motion.LocalReducedMotion
import com.example.nutrition.ui.motion.MotionTokens
import com.example.nutrition.ui.motion.fluidPress
import com.example.nutrition.ui.theme.BgCard
import com.example.nutrition.ui.theme.Primary
import com.example.nutrition.ui.theme.TextPrimary

/**
 * 通用日期导航栏 —— 左右箭头 + 中间日期文字（可选"今天"标签）
 *
 * 在首页、录入页复用；支持方向性日期滑入切换、物理按压缩放与“今天”徽标弹性出现。
 */
@Composable
fun DateNavigationBar(
    dateStr: String,
    isToday: Boolean = false,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onDateClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    val haptic = LocalHapticFeedback.current

    var prevDate by remember { mutableStateOf(dateStr) }
    val directionHint = remember(dateStr) {
        val dir = if (dateStr >= prevDate) 1 else -1
        prevDate = dateStr
        dir
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 前一天
        val prevInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .size(32.dp)
                .fluidPress(pressedScale = 0.88f, interactionSource = prevInteraction)
                .clip(CircleShape)
                .background(BgCard)
                .clickable(
                    interactionSource = prevInteraction,
                    indication = null,
                    role = Role.Button
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onPrev()
                }
                .semantics { contentDescription = "前一天" },
            contentAlignment = Alignment.Center
        ) {
            Text(text = "‹", fontSize = 19.sp, color = TextPrimary)
        }

        // 日期 + 今天标签
        val dateInteraction = remember { MutableInteractionSource() }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fluidPress(pressedScale = 0.96f, interactionSource = dateInteraction)
                .clip(RoundedCornerShape(8.dp))
                .clickable(
                    interactionSource = dateInteraction,
                    indication = null,
                    role = Role.Button,
                    onClick = onDateClick
                )
                .animateContentSize(MotionTokens.fluidIntSize(reducedMotion))
                .padding(horizontal = 8.dp, vertical = 2.dp)
        ) {
            DirectionalSlideText(
                targetKey = dateStr,
                directionHint = directionHint
            ) { value ->
                Text(
                    text = value,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }
            AnimatedVisibility(
                visible = isToday,
                enter = if (reducedMotion) fadeIn(MotionTokens.reducedTween())
                else scaleIn(MotionTokens.tactile()) + fadeIn(MotionTokens.fade(150)),
                exit = if (reducedMotion) fadeOut(MotionTokens.reducedTween())
                else scaleOut(MotionTokens.snappy()) + fadeOut(MotionTokens.fade(120))
            ) {
                Box(
                    modifier = Modifier
                        .padding(start = 6.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Primary.copy(alpha = 0.15f))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(text = "今天", fontSize = 10.sp, color = Primary)
                }
            }
        }

        // 后一天（今天时禁用）
        val nextInteraction = remember { MutableInteractionSource() }
        val nextTextColor by animateColorAsState(
            targetValue = if (isToday) TextPrimary.copy(alpha = 0.28f) else TextPrimary,
            animationSpec = MotionTokens.colorSpec(180),
            label = "nextDateArrowColor"
        )
        Box(
            modifier = Modifier
                .size(32.dp)
                .fluidPress(enabled = !isToday, pressedScale = 0.88f, interactionSource = nextInteraction)
                .clip(CircleShape)
                .background(BgCard)
                .clickable(
                    enabled = !isToday,
                    interactionSource = nextInteraction,
                    indication = null,
                    role = Role.Button
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onNext()
                }
                .semantics { contentDescription = "后一天" },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "›",
                fontSize = 19.sp,
                color = nextTextColor
            )
        }
    }
}
