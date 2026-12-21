package com.example.nutrition.ui.charts

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nutrition.ui.motion.LocalReducedMotion
import com.example.nutrition.ui.motion.MotionTokens
import com.example.nutrition.ui.theme.Primary
import com.example.nutrition.ui.theme.TextPrimary
import kotlin.math.roundToInt

/**
 * 图表数据变化时的流体揭幕动画进度 (0f -> 1f)
 */
@Composable
internal fun rememberChartRevealProgress(dataKey: Any?): Float {
    val reducedMotion = LocalReducedMotion.current
    val anim = remember(dataKey) { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(dataKey, reducedMotion) {
        if (reducedMotion) {
            anim.snapTo(1f)
        } else {
            anim.snapTo(0f)
            anim.animateTo(1f, animationSpec = MotionTokens.morph())
        }
    }
    return anim.value
}

/**
 * 图表顶部标题 + 1:1 指针跟手读数胶囊
 */
@Composable
internal fun ChartHeaderRow(
    title: String,
    activeReadout: String?,
    accentColor: Color = Primary
) {
    val reducedMotion = LocalReducedMotion.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimary
        )
        AnimatedContent(
            targetState = activeReadout,
            transitionSpec = {
                if (reducedMotion) {
                    fadeIn(MotionTokens.reducedTween()) togetherWith fadeOut(MotionTokens.reducedTween())
                } else {
                    (fadeIn(MotionTokens.fade(140)) + scaleIn(initialScale = 0.92f, animationSpec = MotionTokens.snappy())) togetherWith
                        (fadeOut(MotionTokens.fade(100)) + scaleOut(targetScale = 0.94f, animationSpec = MotionTokens.snappy()))
                }
            },
            label = "chartScrubReadout"
        ) { readout ->
            if (readout != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(accentColor.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = readout,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accentColor,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }
            }
        }
    }
}

/**
 * 1:1 水平拖拽与点按查数手势（不抢占父容器垂直滚动），切换数据点时附带轻触震动
 */
internal fun Modifier.chartScrubGestures(
    count: Int,
    leftPadPx: Float,
    rightPadPx: Float,
    isGroupedBars: Boolean = false,
    currentIndex: Int?,
    onIndexChanged: (Int?) -> Unit
): Modifier = composed {
    if (count <= 0) return@composed this
    val haptic = LocalHapticFeedback.current
    var canvasWidthPx by remember { mutableIntStateOf(0) }
    val latestCurrent by rememberUpdatedState(currentIndex)
    val latestCallback by rememberUpdatedState(onIndexChanged)

    fun mapXToIndex(x: Float): Int {
        val chartW = (canvasWidthPx - leftPadPx - rightPadPx).coerceAtLeast(1f)
        val rel = (x - leftPadPx).coerceIn(0f, chartW)
        return if (isGroupedBars || count == 1) {
            ((rel / chartW) * count).toInt().coerceIn(0, count - 1)
        } else {
            ((rel / chartW) * (count - 1)).roundToInt().coerceIn(0, count - 1)
        }
    }

    fun dispatchIndex(next: Int?) {
        if (next != null && next != latestCurrent) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        latestCallback(next)
    }

    this
        .onSizeChanged { canvasWidthPx = it.width }
        .pointerInput(count, leftPadPx, rightPadPx, isGroupedBars) {
            detectTapGestures { offset ->
                val tapped = mapXToIndex(offset.x)
                dispatchIndex(if (latestCurrent == tapped) null else tapped)
            }
        }
        .pointerInput(count, leftPadPx, rightPadPx, isGroupedBars) {
            detectHorizontalDragGestures(
                onDragStart = { offset -> dispatchIndex(mapXToIndex(offset.x)) },
                onHorizontalDrag = { change, _ ->
                    change.consume()
                    dispatchIndex(mapXToIndex(change.position.x))
                },
                onDragEnd = { dispatchIndex(null) },
                onDragCancel = { dispatchIndex(null) }
            )
        }
}

internal val scrubGuideDash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)

internal fun DrawScope.drawScrubGuideLine(
    x: Float,
    topY: Float,
    bottomY: Float,
    color: Color
) {
    drawLine(
        color = color.copy(alpha = 0.45f),
        start = Offset(x, topY),
        end = Offset(x, bottomY),
        strokeWidth = 1.5.dp.toPx(),
        pathEffect = scrubGuideDash
    )
}
