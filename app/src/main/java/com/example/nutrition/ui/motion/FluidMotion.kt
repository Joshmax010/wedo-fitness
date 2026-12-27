package com.example.nutrition.ui.motion

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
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
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlin.math.abs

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
 * 可变宽度分段滑块：根据滑块中心 X 坐标解析命中的分段索引。
 */
internal fun resolveVariableSegmentIndex(
    centerX: Float,
    starts: FloatArray,
    widths: FloatArray
): Int {
    val count = minOf(starts.size, widths.size)
    if (count <= 0) return 0
    for (i in 0 until count) {
        if (centerX < starts[i] + widths[i]) return i
    }
    return count - 1
}

/**
 * 可变宽度分段滑块：根据滑块左缘 X 坐标线性插值对应的滑块宽度，拖动跨格时平滑形变。
 */
internal fun interpolateVariableSegmentWidth(
    leftPx: Float,
    starts: FloatArray,
    widths: FloatArray
): Float {
    val count = minOf(starts.size, widths.size)
    if (count <= 0) return 0f
    if (count == 1 || leftPx <= starts[0]) return widths[0]
    val last = count - 1
    if (leftPx >= starts[last]) return widths[last]
    for (i in 0 until last) {
        val s0 = starts[i]
        val s1 = starts[i + 1]
        if (leftPx in s0..s1) {
            val span = s1 - s0
            val t = if (span > 0f) ((leftPx - s0) / span).coerceIn(0f, 1f) else 0f
            return widths[i] + (widths[i + 1] - widths[i]) * t
        }
    }
    return widths[last]
}

/**
 * 共享元素滑块分段控制器 (Shared Pill Segmented Control)
 *
 * 借鉴 FlClash 交互模型：同时支持轻点切换与 1:1 跟手横向拖拽，
 * 带边缘橡皮筋阻尼、过格轻触觉震动与松手速度保持弹簧落位。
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
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val selectedIndex = items.indexOf(selected).coerceAtLeast(0)
    val currentSelectedIndex by rememberUpdatedState(selectedIndex)
    val currentOnSelect by rememberUpdatedState(onSelect)

    val trackPadding = 3.dp
    val maxOverdragPx = with(density) { 6.dp.toPx() }
    val flickThresholdPx = 650f

    val pillOffsetPx = remember { Animatable(0f) }
    var initialized by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    var hoverIndex by remember { mutableIntStateOf(selectedIndex) }
    var dragVelocityX by remember { mutableFloatStateOf(0f) }

    val vFactor = (abs(dragVelocityX) / 2200f).coerceIn(0f, 1f)
    val targetScaleX = if (!reducedMotion && isDragging) 1.02f + 0.04f * vFactor else 1f
    val targetScaleY = if (!reducedMotion && isDragging) 1.04f else 1f
    val scaleSpec = if (isDragging) MotionTokens.snappy<Float>(reducedMotion) else MotionTokens.tactile<Float>(reducedMotion)
    val pillScaleX by animateFloatAsState(
        targetValue = targetScaleX,
        animationSpec = scaleSpec,
        label = "sharedPillScaleX"
    )
    val pillScaleY by animateFloatAsState(
        targetValue = targetScaleY,
        animationSpec = scaleSpec,
        label = "sharedPillScaleY"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(AppShapes.Pill)
            .background(containerColor)
            .padding(trackPadding)
    ) {
        val segmentWidth = maxWidth / items.size
        val segmentWidthPx = with(density) { segmentWidth.toPx() }

        LaunchedEffect(selectedIndex, segmentWidthPx, isDragging, reducedMotion) {
            if (segmentWidthPx <= 0f || isDragging) return@LaunchedEffect
            val target = selectedIndex * segmentWidthPx
            hoverIndex = selectedIndex
            if (!initialized) {
                pillOffsetPx.snapTo(target)
                initialized = true
            } else if (abs(pillOffsetPx.value - target) > 0.5f) {
                val spec = if (reducedMotion) {
                    MotionTokens.reducedTween<Float>()
                } else {
                    spring(dampingRatio = 0.78f, stiffness = 500f)
                }
                pillOffsetPx.animateTo(target, animationSpec = spec)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp)
                .pointerInput(items, segmentWidthPx, reducedMotion) {
                    if (segmentWidthPx <= 0f) return@pointerInput
                    val touchSlop = viewConfiguration.touchSlop
                    val maxLeft = (items.size - 1) * segmentWidthPx

                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startX = down.position.x
                        val startY = down.position.y
                        val downSlot = (startX / segmentWidthPx).toInt().coerceIn(0, items.lastIndex)
                        val currentLeft = pillOffsetPx.value
                        val grabbedActive = startX >= currentLeft && startX <= currentLeft + segmentWidthPx
                        val grabOffset = if (grabbedActive) startX - currentLeft else segmentWidthPx / 2f

                        val velocityTracker = VelocityTracker()
                        velocityTracker.addPointerInputChange(down)

                        var dragging = false
                        var verticalScroll = false
                        var smoothedVx = 0f
                        var released = false

                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                    ?: event.changes.firstOrNull()
                                    ?: break
                                velocityTracker.addPointerInputChange(change)

                                if (!change.pressed) {
                                    released = true
                                    break
                                }

                                val dx = change.position.x - startX
                                val dy = change.position.y - startY
                                if (!dragging && !verticalScroll) {
                                    if (abs(dy) > touchSlop && abs(dy) > abs(dx)) {
                                        verticalScroll = true
                                        break
                                    } else if (abs(dx) > touchSlop) {
                                        dragging = true
                                        isDragging = true
                                        hoverIndex = ((change.position.x - grabOffset).coerceIn(0f, maxLeft) + segmentWidthPx / 2f)
                                            .div(segmentWidthPx).toInt().coerceIn(0, items.lastIndex)
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }

                                if (dragging) {
                                    if (change.positionChange() != androidx.compose.ui.geometry.Offset.Zero) {
                                        change.consume()
                                    }
                                    val rawLeft = change.position.x - grabOffset
                                    val dampedLeft = when {
                                        rawLeft < 0f -> -maxOverdragPx * (1f - 1f / (1f + (-rawLeft) / (maxOverdragPx * 2f)))
                                        rawLeft > maxLeft -> maxLeft + maxOverdragPx * (1f - 1f / (1f + (rawLeft - maxLeft) / (maxOverdragPx * 2f)))
                                        else -> rawLeft
                                    }
                                    val rawVx = velocityTracker.calculateVelocity().x
                                    smoothedVx = smoothedVx * 0.6f + rawVx * 0.4f
                                    dragVelocityX = smoothedVx

                                    scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                        pillOffsetPx.snapTo(dampedLeft)
                                    }

                                    val candidate = ((dampedLeft + segmentWidthPx / 2f) / segmentWidthPx)
                                        .toInt().coerceIn(0, items.lastIndex)
                                    if (candidate != hoverIndex) {
                                        hoverIndex = candidate
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                            }

                            if (released && !verticalScroll) {
                                if (!dragging) {
                                    if (downSlot != currentSelectedIndex) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        currentOnSelect(items[downSlot])
                                    }
                                } else {
                                    val vx = velocityTracker.calculateVelocity().x
                                    var targetIndex = hoverIndex
                                    if (targetIndex == currentSelectedIndex && abs(vx) > flickThresholdPx) {
                                        val step = if (vx > 0f) 1 else -1
                                        targetIndex = (currentSelectedIndex + step).coerceIn(0, items.lastIndex)
                                    }
                                    val targetOffset = targetIndex * segmentWidthPx
                                    scope.launch {
                                        if (reducedMotion) {
                                            pillOffsetPx.animateTo(targetOffset, MotionTokens.reducedTween())
                                        } else {
                                            pillOffsetPx.animateTo(
                                                targetValue = targetOffset,
                                                animationSpec = spring(dampingRatio = 0.75f, stiffness = 460f),
                                                initialVelocity = vx.coerceIn(-2400f, 2400f)
                                            )
                                        }
                                    }
                                    if (targetIndex != currentSelectedIndex) {
                                        currentOnSelect(items[targetIndex])
                                    }
                                }
                            }
                        } finally {
                            isDragging = false
                            dragVelocityX = 0f
                        }
                    }
                }
        ) {
            // 共享滑动胶囊
            Box(
                modifier = Modifier
                    .width(segmentWidth)
                    .height(30.dp)
                    .graphicsLayer {
                        translationX = pillOffsetPx.value
                        scaleY = pillScaleY
                        scaleX = pillScaleX
                    }
                    .shadow(elevation = 1.dp, shape = AppShapes.Pill, clip = false)
                    .clip(AppShapes.Pill)
                    .background(pillColor)
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { index, item ->
                    val isSelected = item == selected
                    val visualSelected = (if (isDragging) hoverIndex else selectedIndex) == index
                    val textColor by animateColorAsState(
                        targetValue = if (visualSelected) selectedTextColor else unselectedTextColor,
                        animationSpec = MotionTokens.colorSpec(140),
                        label = "segmentTextColor"
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(AppShapes.Pill)
                            .semantics(mergeDescendants = true) {
                                role = Role.Tab
                                this.selected = isSelected
                                onClick(label = label(item)) {
                                    if (index != currentSelectedIndex) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        currentOnSelect(item)
                                    }
                                    true
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label(item),
                            fontSize = 13.sp,
                            fontWeight = if (visualSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = textColor,
                            maxLines = 1
                        )
                    }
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

    val checkedProgress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = MotionTokens.snappy(reducedMotion),
        label = "fluidSwitchProgress"
    )
    val offTop = if (isDark) Color(0xFF0B0C0F) else Color(0xFFBEC4CE)
    val offBottom = if (isDark) Color(0xFF16181D) else Color(0xFFDCE0E8)
    val onTop = if (isDark) Color(0xFF2D7238) else Color(0xFF2C5E33)
    val onBottom = if (isDark) Color(0xFF47A255) else Color(0xFF42844B)
    val topColor = lerp(offTop, onTop, checkedProgress)
    val bottomColor = lerp(offBottom, onBottom, checkedProgress)
    val trackAlpha = if (enabled) 1f else 0.5f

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
            .drawBehind {
                drawRect(
                    brush = Brush.verticalGradient(listOf(topColor, bottomColor)),
                    alpha = trackAlpha
                )
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = if (isDark) 0.48f else 0.16f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = size.height * 0.48f
                    ),
                    alpha = trackAlpha
                )
                val strokePx = 0.85.dp.toPx()
                val half = strokePx / 2f
                val radius = (size.height - strokePx) / 2f
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = if (isDark) 0.72f else 0.18f),
                            Color.White.copy(alpha = if (isDark) 0.18f else 0.90f)
                        )
                    ),
                    topLeft = Offset(half, half),
                    size = Size(size.width - strokePx, size.height - strokePx),
                    cornerRadius = CornerRadius(radius, radius),
                    style = Stroke(width = strokePx),
                    alpha = trackAlpha
                )
            }
            .then(toggleModifier)
            .padding(2.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .width(thumbWidth)
                .height(22.dp)
                .shadow(elevation = 3.dp, shape = AppShapes.Pill, clip = false)
                .clip(AppShapes.Pill)
                .background(if (isDark) Color(0xFFF2F4F8) else Color.White)
                .border(
                    width = 0.5.dp,
                    color = if (isDark) Color.White.copy(alpha = 0.25f) else Color.Black.copy(alpha = 0.08f),
                    shape = AppShapes.Pill
                )
        )
    }
}
