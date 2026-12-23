package com.example.nutrition.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import com.example.nutrition.ui.motion.fluidPress
import com.example.nutrition.ui.theme.BgCard
import com.example.nutrition.ui.theme.Primary
import com.example.nutrition.ui.theme.TextPrimary

/**
 * 通用日期导航栏 —— 左右箭头 + 居中日期文字（右侧预留固定"今天"槽位）
 *
 * 在首页、录入页复用；日期文字与"今天"标签随状态同帧更新，
 * 对称占位保证切换日期时日期数字严格居中、不发生水平抖动或裁剪。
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
    val haptic = LocalHapticFeedback.current
    val badgeSlotWidth = 46.dp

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

        // 日期 + 固定宽度"今天"槽位（两侧对称留位，避免日期数字水平偏移或被裁剪）
        val dateInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp),
            contentAlignment = Alignment.Center
        ) {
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
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Spacer(modifier = Modifier.width(badgeSlotWidth))
                Text(
                    text = dateStr,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    maxLines = 1,
                    softWrap = false,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
                Box(
                    modifier = Modifier
                        .width(badgeSlotWidth)
                        .padding(start = 6.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (isToday) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(Primary.copy(alpha = 0.15f))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "今天",
                                fontSize = 10.sp,
                                color = Primary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        // 后一天（今天时禁用）
        val nextInteraction = remember { MutableInteractionSource() }
        val nextTextColor = if (isToday) TextPrimary.copy(alpha = 0.28f) else TextPrimary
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
