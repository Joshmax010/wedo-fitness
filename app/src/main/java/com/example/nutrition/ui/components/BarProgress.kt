package com.example.nutrition.ui.components

import com.example.nutrition.domain.usecase.UnitConverter

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nutrition.ui.motion.LocalReducedMotion
import com.example.nutrition.ui.motion.MotionTokens
import com.example.nutrition.ui.theme.Error
import com.example.nutrition.ui.theme.Primary
import com.example.nutrition.ui.theme.TextPlaceholder
import com.example.nutrition.ui.theme.TextPrimary
import com.example.nutrition.ui.theme.Warning
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 条形进度组件 —— 对应小程序 bar-progress 组件
 *
 * 支持当前/目标/标签/单位显示
 * 数值滚动动画 easeOutQuad 500ms
 * 超量时红色 + 条纹滚动动画
 * mini 模式用于微量营养素网格
 *
 * @param current 当前值
 * @param target 目标值
 * @param label 标签名称
 * @param unit 单位
 * @param mini 是否迷你模式
 */
@Composable
fun BarProgress(
    current: Double,
    target: Double,
    label: String = "",
    unit: String = "",
    modifier: Modifier = Modifier,
    mini: Boolean = false,
    color: Color = Primary,
    warningColor: Color = Warning,
    overflowColor: Color = Error,
    warningThreshold: Float = 80f
) {
    val trackColor = com.example.nutrition.ui.theme.BgTag
    val safeCurrent = if (current.isFinite() && current >= 0.0) current else 0.0
    val safeTarget = if (target.isFinite() && target >= 0.0) target else 0.0
    val rawPercent = if (safeTarget > 0) (safeCurrent / safeTarget * 100).roundToInt() else 0
    val isOverflow = rawPercent > 100
    val isWarning = !isOverflow && rawPercent >= warningThreshold
    val displayPercent = min(rawPercent, 100).coerceAtLeast(0)

    val barColor = when {
        isOverflow -> overflowColor
        isWarning -> warningColor
        else -> color
    }

    val reducedMotion = LocalReducedMotion.current
    val targetFraction = (displayPercent / 100f).coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = MotionTokens.fluid(reducedMotion),
        label = "barFraction"
    )
    val animatedBarColor by animateColorAsState(
        targetValue = barColor,
        animationSpec = MotionTokens.colorSpec(220),
        label = "barColor"
    )

    // 数值弹簧插值滚动（等宽数字不抖动）
    val animatedCurrent by animateIntAsState(
        targetValue = (safeCurrent * 10).roundToInt(),
        animationSpec = MotionTokens.fluid(reducedMotion),
        label = "barCurrent"
    )
    val displayCurrent = animatedCurrent / 10.0

    // 剩余量文本
    val remaining = ((safeTarget - safeCurrent) * 10).roundToInt() / 10.0
    val remainingText = when {
        remaining > 0 -> "剩 ${UnitConverter.formatNutrient(remaining)}$unit"
        remaining < 0 -> "超 ${UnitConverter.formatNutrient(abs(remaining))}$unit"
        else -> "已达标"
    }

    // 条纹动画偏移（超量且未关闭动效时启用）
    val stripeOffset = if (isOverflow && !reducedMotion) {
        val transition = rememberInfiniteTransition(label = "stripe")
        val offset by transition.animateFloat(
            initialValue = 0f,
            targetValue = 28f,
            animationSpec = infiniteRepeatable(tween(1000, easing = LinearEasing), RepeatMode.Restart),
            label = "stripeOffset"
        )
        offset
    } else 0f

    // 尺寸参数（紧凑高密度）
    val trackHeight: Dp = if (mini) 4.dp else 6.dp
    val cornerRadius: Dp = if (mini) 2.dp else 3.dp
    val labelFontSize = if (mini) 11.sp else 13.sp
    val valueFontSize = if (mini) 11.sp else 13.sp
    val targetFontSize = if (mini) 10.sp else 11.sp

    Column(modifier = modifier.fillMaxWidth()) {
        // 标签行
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = label,
                fontSize = labelFontSize,
                fontWeight = if (mini) FontWeight.Normal else FontWeight.Medium,
                color = TextPrimary
            )
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = UnitConverter.formatNutrient(displayCurrent),
                    fontSize = valueFontSize,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
                Text(
                    text = "/",
                    fontSize = targetFontSize,
                    color = TextPlaceholder
                )
                Text(
                    text = "${UnitConverter.formatNutrient(target)}$unit",
                    fontSize = targetFontSize,
                    color = TextPlaceholder
                )
            }
        }

        // 单 Canvas 高性能绘制轨道与填充条（避免每帧布局重排）
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(trackHeight)
                .clip(RoundedCornerShape(cornerRadius))
        ) {
            drawRect(color = trackColor, size = size)
            val fillWidth = (size.width * animatedFraction).coerceIn(0f, size.width)
            if (fillWidth > 0f) {
                val radiusPx = cornerRadius.toPx()
                clipRect(right = fillWidth) {
                    drawRoundRect(
                        color = animatedBarColor,
                        size = Size(fillWidth, size.height),
                        cornerRadius = CornerRadius(radiusPx, radiusPx)
                    )
                    if (isOverflow && !reducedMotion) {
                        val stripeWidth = 10.dp.toPx()
                        val stripeGap = 10.dp.toPx()
                        val totalStripe = stripeWidth + stripeGap
                        val h = size.height
                        var x = -stripeOffset - fillWidth
                        while (x < fillWidth + stripeWidth) {
                            drawLine(
                                color = Color.White.copy(alpha = 0.25f),
                                start = Offset(x, 0f),
                                end = Offset(x + h, h),
                                strokeWidth = stripeWidth
                            )
                            x += totalStripe
                        }
                    }
                }
            }
        }

        // 剩余量（非 mini 模式）
        if (!mini) {
            AnimatedContent(
                targetState = remainingText,
                transitionSpec = { fadeIn(MotionTokens.fade(150)) togetherWith fadeOut(MotionTokens.fade(120)) },
                label = "barRemainingText"
            ) { text ->
                Text(
                    text = text,
                    fontSize = 10.sp,
                    color = if (isOverflow) Error else TextPlaceholder,
                    modifier = Modifier.padding(top = 2.dp),
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }
        }
    }
}

