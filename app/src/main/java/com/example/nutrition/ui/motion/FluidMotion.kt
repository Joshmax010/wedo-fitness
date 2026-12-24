package com.example.nutrition.ui.motion

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import com.example.nutrition.ui.theme.AppShapes
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nutrition.ui.theme.BgCard
import com.example.nutrition.ui.theme.BgMain
import com.example.nutrition.ui.theme.BgTag
import com.example.nutrition.ui.theme.Primary
import com.example.nutrition.ui.theme.TextPrimary
import com.example.nutrition.ui.theme.TextSecondary

/**
 * 垂直滚动数字计数器 (Numeric Ticker)
 *
 * 数值递增时新数字从下方顶出、旧数字向上退场；递减时反向滚动。
 * 强制开启等宽数字 (`tnum`)，避免数字切换过程中产生横向抖动。
 */
@Composable
fun NumericTicker(
    text: String,
    numericValue: Double? = null,
    modifier: Modifier = Modifier,
    color: Color = TextPrimary,
    fontSize: TextUnit = 16.sp,
    fontWeight: FontWeight = FontWeight.Bold,
    style: TextStyle = TextStyle.Default
) {
    val reducedMotion = LocalReducedMotion.current
    var previousNumeric by remember { mutableStateOf(numericValue) }
    val direction = remember(text, numericValue) {
        val prev = previousNumeric
        val dir = if (prev != null && numericValue != null && numericValue != prev) {
            if (numericValue > prev) 1 else -1
        } else {
            1
        }
        previousNumeric = numericValue
        dir
    }

    AnimatedContent(
        targetState = text,
        transitionSpec = {
            if (reducedMotion) {
                fadeIn(MotionTokens.reducedTween()) togetherWith fadeOut(MotionTokens.reducedTween())
            } else {
                val enter = slideInVertically(MotionTokens.snappyIntOffset()) { h -> (h * 0.65f * direction).toInt() } +
                    fadeIn(MotionTokens.fade(150))
                val exit = slideOutVertically(MotionTokens.snappyIntOffset()) { h -> (-h * 0.65f * direction).toInt() } +
                    fadeOut(MotionTokens.fade(120))
                ContentTransform(enter, exit)
            }
        },
        modifier = modifier.clipToBounds(),
        label = "numericTicker"
    ) { targetText ->
        Text(
            text = targetText,
            color = color,
            fontSize = fontSize,
            fontWeight = fontWeight,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = style.merge(TextStyle(fontFeatureSettings = "tnum"))
        )
    }
}

/**
 * 方向性水平文字滑入切换（如日期/周范围切换）
 */
@Composable
fun DirectionalSlideText(
    targetKey: String,
    directionHint: Int,
    modifier: Modifier = Modifier,
    content: @Composable (String) -> Unit
) {
    val reducedMotion = LocalReducedMotion.current
    val dir = if (directionHint >= 0) 1 else -1
    AnimatedContent(
        targetState = targetKey,
        transitionSpec = {
            if (reducedMotion) {
                fadeIn(MotionTokens.reducedTween()) togetherWith fadeOut(MotionTokens.reducedTween())
            } else {
                val enter = slideInHorizontally(MotionTokens.snappyIntOffset()) { w -> (w * 0.35f * dir).toInt() } +
                    fadeIn(MotionTokens.fade(160))
                val exit = slideOutHorizontally(MotionTokens.snappyIntOffset()) { w -> (-w * 0.35f * dir).toInt() } +
                    fadeOut(MotionTokens.fade(120))
                enter togetherWith exit
            }
        },
        modifier = modifier.clipToBounds(),
        label = "directionalSlideText"
    ) { value ->
        content(value)
    }
}

/**
 * 共享元素滑块分段控制器 (Shared Pill Segmented Control)
 *
 * 高亮背景胶囊通过 MotionSnappy 物理弹簧平滑滑动形变，
 * 配合按压微缩与轻量触觉反馈。
 */
@Composable
fun <T> FluidSegmentedTabs(
    items: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: (T) -> String,
    modifier: Modifier = Modifier,
    containerColor: Color = if (BgMain.luminance() < 0.5f) Color(0xFF1E1F24) else BgTag,
    pillColor: Color = if (BgMain.luminance() < 0.5f) Color(0xFF34363E) else BgCard,
    selectedTextColor: Color = TextPrimary,
    unselectedTextColor: Color = TextSecondary
) {
    if (items.isEmpty()) return
    val reducedMotion = LocalReducedMotion.current
    val haptic = LocalHapticFeedback.current
    val selectedIndex = items.indexOf(selected).coerceAtLeast(0)
    val trackPadding = 3.dp

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(AppShapes.Pill)
            .background(containerColor)
            .padding(trackPadding)
    ) {
        val segmentWidth = maxWidth / items.size
        val targetOffset = segmentWidth * selectedIndex
        val pillOffset by animateDpAsState(
            targetValue = targetOffset,
            animationSpec = MotionTokens.snappyDp(reducedMotion),
            label = "sharedPillOffset"
        )

        val pressedStates = remember { mutableStateMapOf<Int, Boolean>() }
        val isSelectedPressed = pressedStates[selectedIndex] == true
        val pillScaleY by animateFloatAsState(
            targetValue = if (!reducedMotion && isSelectedPressed) 0.93f else 1f,
            animationSpec = MotionTokens.snappy(reducedMotion),
            label = "sharedPillPressScale"
        )
        val pillScaleX by animateFloatAsState(
            targetValue = if (!reducedMotion && isSelectedPressed) 0.97f else 1f,
            animationSpec = MotionTokens.snappy(reducedMotion),
            label = "sharedPillPressScaleX"
        )

        // 共享滑动白色胶囊
        Box(
            modifier = Modifier
                .offset(x = pillOffset)
                .width(segmentWidth)
                .height(30.dp)
                .graphicsLayer {
                    scaleY = pillScaleY
                    scaleX = pillScaleX
                }
                .shadow(elevation = 1.dp, shape = AppShapes.Pill, clip = false)
                .clip(AppShapes.Pill)
                .background(pillColor)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { index, item ->
                val isSelected = item == selected
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) selectedTextColor else unselectedTextColor,
                    animationSpec = MotionTokens.colorSpec(160),
                    label = "segmentTextColor"
                )
                val itemInteraction = remember { MutableInteractionSource() }
                val itemPressed by itemInteraction.collectIsPressedAsState()
                LaunchedEffect(itemPressed) {
                    pressedStates[index] = itemPressed
                }
                val textScale by animateFloatAsState(
                    targetValue = if (!reducedMotion && itemPressed) 0.94f else 1f,
                    animationSpec = MotionTokens.snappy(reducedMotion),
                    label = "segmentTextScale"
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(AppShapes.Pill)
                        .clickable(
                            interactionSource = itemInteraction,
                            indication = null,
                            role = Role.Tab
                        ) {
                            if (item != selected) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(item)
                            }
                        }
                        .graphicsLayer {
                            scaleX = textScale
                            scaleY = textScale
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label(item),
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = textColor,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * 物理按压缩放修饰符 (GPU Transform only, 无布局重排)
 */
fun Modifier.fluidPress(
    enabled: Boolean = true,
    pressedScale: Float = 0.96f,
    interactionSource: MutableInteractionSource? = null
): Modifier = composed {
    val reducedMotion = LocalReducedMotion.current
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && !reducedMotion && pressed) pressedScale else 1f,
        animationSpec = if (pressed) {
            MotionTokens.snappy(reducedMotion)
        } else {
            MotionTokens.tactile(reducedMotion)
        },
        label = "fluidPressScale"
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * 表单/验证码阻尼抖动反馈 (Error Shake)
 *
 * 每次 `trigger` 自增时触发水平高频阻尼振荡 (`[0, -6, 6, -4, 4, 0] dp`) 并附带触觉震动。
 */
fun Modifier.errorShake(
    trigger: Int,
    amplitude: Dp = 6.dp
): Modifier = composed {
    val reducedMotion = LocalReducedMotion.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val offsetX = remember { Animatable(0f) }
    var lastHandled by remember { mutableIntStateOf(0) }

    LaunchedEffect(trigger) {
        if (trigger > lastHandled) {
            lastHandled = trigger
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            if (!reducedMotion) {
                val maxPx = with(density) { amplitude.toPx() }
                offsetX.snapTo(0f)
                offsetX.animateTo(
                    targetValue = 0f,
                    animationSpec = keyframes {
                        durationMillis = 320
                        0f at 0
                        -maxPx at 45
                        maxPx at 95
                        -maxPx * 0.65f at 150
                        maxPx * 0.65f at 205
                        -maxPx * 0.25f at 255
                        0f at 320
                    }
                )
            }
        }
    }

    graphicsLayer { translationX = offsetX.value }
}

/**
 * 仿 iOS 极简无边框流体开关 (FluidSwitch)
 *
 * - 去掉 M3 Switch 的厚重灰边与关闭态缩小圆点，改用平滑胶囊轨道 + 统一纯白带柔光圆钮；
 * - 原生 1:1 尺寸渲染（46×26dp），避免 scale 缩放带来的边缘发虚；
 * - 按压时圆钮向内轻微弹性拉长（22dp → 26dp），配合物理弹簧滑动与触觉反馈。
 */
@Composable
fun FluidSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource? = null
) {
    val reducedMotion = LocalReducedMotion.current
    val haptic = LocalHapticFeedback.current
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val isDark = BgMain.luminance() < 0.5f

    val checkedTrack = if (isDark) Color(0xFF439A50) else Primary
    val uncheckedTrack = if (isDark) Color(0xFF3A3C42) else Color(0xFFDCDFE5)
    val trackColor by animateColorAsState(
        targetValue = if (checked) checkedTrack else uncheckedTrack,
        animationSpec = MotionTokens.colorSpec(180),
        label = "fluidSwitchTrack"
    )

    val targetThumbWidth = if (enabled && !reducedMotion && pressed) 26.dp else 22.dp
    val thumbWidth by animateDpAsState(
        targetValue = targetThumbWidth,
        animationSpec = MotionTokens.snappyDp(reducedMotion),
        label = "fluidSwitchThumbWidth"
    )
    val targetThumbOffset = if (checked) 42.dp - thumbWidth else 0.dp
    val thumbOffset by animateDpAsState(
        targetValue = targetThumbOffset,
        animationSpec = MotionTokens.snappyDp(reducedMotion),
        label = "fluidSwitchThumbOffset"
    )

    val toggleModifier = if (onCheckedChange != null) {
        Modifier.toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Switch,
            interactionSource = source,
            indication = null
        ) { next ->
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onCheckedChange(next)
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .width(46.dp)
            .height(26.dp)
            .clip(AppShapes.Pill)
            .background(trackColor.copy(alpha = if (enabled) 1f else 0.5f))
            .then(toggleModifier)
            .padding(2.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .width(thumbWidth)
                .height(22.dp)
                .shadow(elevation = 2.dp, shape = AppShapes.Pill, clip = false)
                .clip(AppShapes.Pill)
                .background(Color.White)
        )
    }
}
