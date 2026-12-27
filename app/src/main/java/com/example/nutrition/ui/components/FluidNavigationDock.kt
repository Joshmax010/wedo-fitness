package com.example.nutrition.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nutrition.ui.motion.LocalReducedMotion
import com.example.nutrition.ui.motion.MotionTokens
import com.example.nutrition.ui.navigation.NavigationItem
import com.example.nutrition.ui.theme.AppShapes
import com.example.nutrition.ui.theme.BgCard
import com.example.nutrition.ui.theme.BgMain
import com.example.nutrition.ui.theme.Divider
import com.example.nutrition.ui.theme.Primary
import com.example.nutrition.ui.theme.TabSelected
import com.example.nutrition.ui.theme.TabUnselected
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * 根据滑块中心 X 坐标解析落入的 Tab 索引。
 */
internal fun resolveDockSlotIndex(centerX: Float, slotWidth: Float, count: Int): Int {
    if (count <= 0 || slotWidth <= 0f) return 0
    return (centerX / slotWidth).toInt().coerceIn(0, count - 1)
}

/**
 * iOS / FlClash 风格橡皮筋边缘阻尼函数。
 *
 * 在 `[min, max]` 内 1:1 线性跟手；超出边界后按双曲线渐进压缩，永不超过 `maxOverdrag`。
 */
internal fun applyRubberBand(
    value: Float,
    min: Float,
    max: Float,
    maxOverdrag: Float
): Float {
    if (maxOverdrag <= 0f) return value.coerceIn(min, max)
    return when {
        value < min -> {
            val overshoot = min - value
            min - maxOverdrag * (1f - 1f / (1f + overshoot / (maxOverdrag * 2f)))
        }
        value > max -> {
            val overshoot = value - max
            max + maxOverdrag * (1f - 1f / (1f + overshoot / (maxOverdrag * 2f)))
        }
        else -> value
    }
}

/**
 * 计算拖拽滑块的物理形变缩放 `(scaleX, scaleY)`：
 * - 静止或开启减弱动效时保持 `(1f, 1f)`；
 * - 拖拽时轻微抬起放大（`1.04 / 1.09`，在 54dp 轨道内不裁剪）；
 * - 快速横向滑动时沿速度方向拉伸、垂直略收窄；
 * - 顶到边缘阻尼区时横向略微挤压、纵向略微回弹。
 */
internal fun computeDragPillScale(
    isDragging: Boolean,
    velocityPxPerSec: Float,
    overdragRatio: Float,
    reducedMotion: Boolean
): Pair<Float, Float> {
    if (reducedMotion || !isDragging) return 1f to 1f
    val vFactor = (abs(velocityPxPerSec) / 2200f).coerceIn(0f, 1f)
    val oFactor = abs(overdragRatio).coerceIn(0f, 1f)
    val scaleX = (1.04f + 0.08f * vFactor - 0.07f * oFactor).coerceIn(0.92f, 1.14f)
    val scaleY = (1.09f - 0.04f * vFactor + 0.03f * oFactor).coerceIn(0.98f, 1.12f)
    return scaleX to scaleY
}

/**
 * 借鉴 FlClash（prism_ui NavigationDock）交互模型的悬浮胶囊底部导航栏。
 *
 * 无需昂贵的液态玻璃折射 Shader，完整保留核心物理手感：
 * 1. 按住滑块或轨道任意位置横向拖动，滑块 1:1 零延迟跟手；
 * 2. 跨过每个 Tab 中线触发轻量触觉反馈（detent tick）与实时图标/文案高亮；
 * 3. 左右边界带橡皮筋阻尼回弹，整条 Dock 跟随产生微幅倾斜；
 * 4. 松手瞬间注入真实甩动初速度（velocity-preserving spring），仅在落位时切换页面避免中途频繁重绘；
 * 5. 同时完整保留轻点切换与 TalkBack 无障碍语义。
 */
@Composable
fun FluidNavigationDock(
    items: List<NavigationItem>,
    selectedItem: NavigationItem,
    visibility: Float,
    onSelect: (NavigationItem) -> Unit,
    onReselect: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return

    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val reducedMotion = LocalReducedMotion.current
    val scope = rememberCoroutineScope()

    val selectedIndex = items.indexOf(selectedItem).coerceAtLeast(0)
    val currentSelectedIndex by rememberUpdatedState(selectedIndex)
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentOnReselect by rememberUpdatedState(onReselect)

    val pillOffsetPx = remember { Animatable(0f) }
    val dockNudgePx = remember { Animatable(0f) }
    var initialized by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    var hoverIndex by remember { mutableIntStateOf(selectedIndex) }
    var dragVelocityX by remember { mutableFloatStateOf(0f) }
    var overdragRatio by remember { mutableFloatStateOf(0f) }

    val (targetScaleX, targetScaleY) = computeDragPillScale(
        isDragging = isDragging,
        velocityPxPerSec = dragVelocityX,
        overdragRatio = overdragRatio,
        reducedMotion = reducedMotion
    )
    val scaleSpec = if (isDragging) MotionTokens.snappy<Float>(reducedMotion) else MotionTokens.tactile<Float>(reducedMotion)
    val pillScaleX by animateFloatAsState(
        targetValue = targetScaleX,
        animationSpec = scaleSpec,
        label = "dockPillScaleX"
    )
    val pillScaleY by animateFloatAsState(
        targetValue = targetScaleY,
        animationSpec = scaleSpec,
        label = "dockPillScaleY"
    )
    val pillFillAlpha by animateFloatAsState(
        targetValue = if (isDragging) 0.21f else 0.13f,
        animationSpec = MotionTokens.snappy(reducedMotion),
        label = "dockPillFillAlpha"
    )
    val pillBorderAlpha by animateFloatAsState(
        targetValue = if (isDragging) 0.30f else 0f,
        animationSpec = MotionTokens.snappy(reducedMotion),
        label = "dockPillBorderAlpha"
    )

    val flickThresholdPx = 650f
    val maxOverdragPx = with(density) { 10.dp.toPx() }

    Box(modifier = modifier.fillMaxWidth()) {
        // 底部渐隐遮罩：柔和溶解滚动经过底部的卡片，与系统导航栏自然衔接
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(82.dp)
                .graphicsLayer { alpha = visibility }
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.55f to BgMain.copy(alpha = 0.90f),
                        1f to BgMain
                    )
                )
        )

        Surface(
            shape = AppShapes.Pill,
            color = BgCard,
            border = BorderStroke(0.6.dp, Divider.copy(alpha = 0.85f)),
            shadowElevation = 8.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 18.dp, end = 18.dp, bottom = 10.dp)
                .graphicsLayer {
                    val hideOffset = size.height + with(density) { 20.dp.toPx() }
                    translationY = (1f - visibility) * hideOffset
                    translationX = dockNudgePx.value
                    alpha = visibility
                }
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .padding(horizontal = 4.dp)
            ) {
                val slotWidth = maxWidth / items.size
                val slotWidthPx = with(density) { slotWidth.toPx() }

                LaunchedEffect(selectedIndex, slotWidthPx, isDragging, reducedMotion) {
                    if (slotWidthPx <= 0f || isDragging) return@LaunchedEffect
                    val target = selectedIndex * slotWidthPx
                    hoverIndex = selectedIndex
                    if (!initialized) {
                        pillOffsetPx.snapTo(target)
                        initialized = true
                    } else if (abs(pillOffsetPx.value - target) > 0.5f) {
                        val spec = if (reducedMotion) {
                            MotionTokens.reducedTween<Float>()
                        } else {
                            spring(dampingRatio = 0.76f, stiffness = 480f)
                        }
                        pillOffsetPx.animateTo(target, animationSpec = spec)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(items, slotWidthPx, reducedMotion) {
                            if (slotWidthPx <= 0f) return@pointerInput
                            val touchSlop = viewConfiguration.touchSlop
                            val maxLeft = (items.size - 1) * slotWidthPx

                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val startX = down.position.x
                                val downSlot = resolveDockSlotIndex(startX, slotWidthPx, items.size)
                                val currentLeft = pillOffsetPx.value
                                val grabbedActivePill = startX >= currentLeft && startX <= currentLeft + slotWidthPx
                                val grabOffset = if (grabbedActivePill) {
                                    startX - currentLeft
                                } else {
                                    slotWidthPx / 2f
                                }

                                val velocityTracker = VelocityTracker()
                                velocityTracker.addPointerInputChange(down)

                                var dragging = false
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

                                        val deltaFromStart = change.position.x - startX
                                        if (!dragging && abs(deltaFromStart) > touchSlop) {
                                            dragging = true
                                            isDragging = true
                                            hoverIndex = resolveDockSlotIndex(
                                                (change.position.x - grabOffset).coerceIn(0f, maxLeft) + slotWidthPx / 2f,
                                                slotWidthPx,
                                                items.size
                                            )
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }

                                        if (dragging) {
                                            if (change.positionChange() != androidx.compose.ui.geometry.Offset.Zero) {
                                                change.consume()
                                            }
                                            val rawLeft = change.position.x - grabOffset
                                            val dampedLeft = applyRubberBand(rawLeft, 0f, maxLeft, maxOverdragPx)
                                            val overdrag = dampedLeft - rawLeft.coerceIn(0f, maxLeft)
                                            overdragRatio = (overdrag / maxOverdragPx).coerceIn(-1f, 1f)

                                            val rawVx = velocityTracker.calculateVelocity().x
                                            smoothedVx = smoothedVx * 0.6f + rawVx * 0.4f
                                            dragVelocityX = smoothedVx

                                            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                                pillOffsetPx.snapTo(dampedLeft)
                                                dockNudgePx.snapTo(overdrag * 0.35f)
                                            }

                                            val candidate = resolveDockSlotIndex(
                                                dampedLeft + slotWidthPx / 2f,
                                                slotWidthPx,
                                                items.size
                                            )
                                            if (candidate != hoverIndex) {
                                                hoverIndex = candidate
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                        }
                                    }

                                    if (released) {
                                        if (!dragging) {
                                            val tappedItem = items[downSlot]
                                            if (downSlot != currentSelectedIndex) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                currentOnSelect(tappedItem)
                                            } else {
                                                currentOnReselect()
                                            }
                                        } else {
                                            val vx = velocityTracker.calculateVelocity().x
                                            var targetIndex = hoverIndex
                                            if (targetIndex == currentSelectedIndex && abs(vx) > flickThresholdPx) {
                                                val step = if (vx > 0f) 1 else -1
                                                targetIndex = (currentSelectedIndex + step).coerceIn(0, items.lastIndex)
                                            }
                                            val targetOffset = targetIndex * slotWidthPx
                                            scope.launch {
                                                if (reducedMotion) {
                                                    pillOffsetPx.animateTo(targetOffset, MotionTokens.reducedTween())
                                                } else {
                                                    pillOffsetPx.animateTo(
                                                        targetValue = targetOffset,
                                                        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
                                                        initialVelocity = vx.coerceIn(-2400f, 2400f)
                                                    )
                                                }
                                            }
                                            scope.launch {
                                                dockNudgePx.animateTo(
                                                    targetValue = 0f,
                                                    animationSpec = if (reducedMotion) {
                                                        MotionTokens.reducedTween()
                                                    } else {
                                                        spring(dampingRatio = 0.65f, stiffness = 500f)
                                                    }
                                                )
                                            }
                                            val targetItem = items[targetIndex]
                                            if (targetIndex != currentSelectedIndex) {
                                                currentOnSelect(targetItem)
                                            } else {
                                                currentOnReselect()
                                            }
                                        }
                                    }
                                } finally {
                                    isDragging = false
                                    dragVelocityX = 0f
                                    overdragRatio = 0f
                                    if (dockNudgePx.value != 0f) {
                                        scope.launch {
                                            dockNudgePx.animateTo(
                                                0f,
                                                animationSpec = spring(dampingRatio = 0.65f, stiffness = 500f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                ) {
                    // 可跟手拖动与弹性缩放的选中胶囊指示器
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .width(slotWidth)
                            .height(46.dp)
                            .graphicsLayer {
                                translationX = pillOffsetPx.value
                                scaleX = pillScaleX
                                scaleY = pillScaleY
                            }
                            .clip(AppShapes.Pill)
                            .background(Primary.copy(alpha = pillFillAlpha))
                            .border(
                                width = 0.8.dp,
                                color = Primary.copy(alpha = pillBorderAlpha),
                                shape = AppShapes.Pill
                            )
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .selectableGroup(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items.forEachIndexed { index, item ->
                            val isSelected = selectedIndex == index
                            val visualSelected = (if (isDragging) hoverIndex else selectedIndex) == index
                            val iconScale by animateFloatAsState(
                                targetValue = if (visualSelected && !reducedMotion) {
                                    if (isDragging) 1.14f else 1.08f
                                } else {
                                    1f
                                },
                                animationSpec = MotionTokens.tactile(reducedMotion),
                                label = "navIconScale"
                            )
                            val itemColor by animateColorAsState(
                                targetValue = if (visualSelected) TabSelected else TabUnselected,
                                animationSpec = MotionTokens.colorSpec(140),
                                label = "navItemColor"
                            )

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(AppShapes.Pill)
                                    .semantics(mergeDescendants = true) {
                                        role = Role.Tab
                                        selected = isSelected
                                        onClick(label = item.displayName) {
                                            if (index != currentSelectedIndex) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                currentOnSelect(item)
                                            } else {
                                                currentOnReselect()
                                            }
                                            true
                                        }
                                    },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = if (visualSelected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = item.displayName,
                                    tint = itemColor,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .graphicsLayer {
                                            scaleX = iconScale
                                            scaleY = iconScale
                                        }
                                )
                                Text(
                                    text = item.displayName,
                                    fontSize = 10.5.sp,
                                    lineHeight = 12.sp,
                                    color = itemColor,
                                    fontWeight = if (visualSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
