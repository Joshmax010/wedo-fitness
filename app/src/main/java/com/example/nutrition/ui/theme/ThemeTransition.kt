package com.example.nutrition.ui.theme

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.hypot
import kotlin.math.roundToInt

/** 根据主题模式与系统深色状态解析实际是否深色。 */
fun resolveDarkTheme(mode: ThemeMode, systemDark: Boolean): Boolean = when (mode) {
    ThemeMode.SYSTEM -> systemDark
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

/** 计算从触发点扩展到覆盖屏幕四个角所需的最大半径。 */
fun computeRevealMaxRadius(origin: Offset, width: Float, height: Float): Float {
    val dx = maxOf(origin.x, width - origin.x)
    val dy = maxOf(origin.y, height - origin.y)
    return hypot(dx, dy)
}

class ThemeTransitionController(
    private val onSwitch: (ThemeMode, Offset?) -> Unit
) {
    fun select(mode: ThemeMode, origin: Offset? = null) {
        onSwitch(mode, origin)
    }
}

val LocalThemeTransition = staticCompositionLocalOf<ThemeTransitionController> {
    error("ThemeTransition requires NutritionTheme")
}

/**
 * 每次切换创建一个新实例（非 data class），确保即使连续在同一坐标点击也能触发独立动画与生命周期管理。
 */
internal class ThemeRevealState(
    val snapshot: ImageBitmap,
    val rawBitmap: Bitmap,
    val origin: Offset,
    val expandingToDark: Boolean
)

/**
 * 仿 Telegram 圆形波纹明暗主题切换遮罩层：
 * - 浅色 → 深色：以触发点为圆心向外扩散柔边圆形孔洞，揭示下方深色界面；
 * - 深色 → 浅色：旧深色画面以柔边圆形收缩回触发点，从四周揭示下方浅色界面。
 */
@Composable
internal fun ThemeRevealOverlay(
    state: ThemeRevealState?,
    onFinished: () -> Unit
) {
    if (state == null) return

    DisposableEffect(state) {
        onDispose {
            if (!state.rawBitmap.isRecycled) {
                state.rawBitmap.recycle()
            }
        }
    }

    val progress = remember(state) { Animatable(if (state.expandingToDark) 0f else 1f) }
    val layerPaint = remember { Paint() }
    LaunchedEffect(state) {
        progress.animateTo(
            targetValue = if (state.expandingToDark) 1f else 0f,
            animationSpec = tween(
                durationMillis = 460,
                easing = CubicBezierEasing(0.32f, 0.0f, 0.24f, 1.0f)
            )
        )
        onFinished()
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        if (state.rawBitmap.isRecycled || size.width <= 0f || size.height <= 0f) return@Canvas

        val featherPx = 28.dp.toPx()
        val maxR = computeRevealMaxRadius(state.origin, size.width, size.height) + featherPx
        val currentRadius = maxR * progress.value
        val dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt())

        if (state.expandingToDark) {
            if (currentRadius <= 0.5f) {
                drawImage(image = state.snapshot, dstSize = dstSize)
                return@Canvas
            }
            val effectiveFeather = minOf(featherPx, currentRadius * 0.65f)
            val outerR = (currentRadius + effectiveFeather).coerceAtLeast(1f)
            val innerStop = ((currentRadius - effectiveFeather * 0.35f) / outerR).coerceIn(0f, 0.99f)
            val maskBrush = Brush.radialGradient(
                colorStops = arrayOf(
                    0f to Color.Black,
                    innerStop to Color.Black,
                    1f to Color.Transparent
                ),
                center = state.origin,
                radius = outerR,
                tileMode = TileMode.Clamp
            )
            drawIntoCanvas { canvas ->
                canvas.saveLayer(Rect(Offset.Zero, size), layerPaint)
                drawImage(image = state.snapshot, dstSize = dstSize)
                drawRect(brush = maskBrush, blendMode = BlendMode.DstOut)
                canvas.restore()
            }
        } else {
            if (currentRadius <= 0.5f) return@Canvas
            val effectiveFeather = minOf(featherPx, currentRadius * 0.55f)
            val outerR = (currentRadius + effectiveFeather).coerceAtLeast(1f)
            val innerStop = (currentRadius / outerR).coerceIn(0f, 0.99f)
            val maskBrush = Brush.radialGradient(
                colorStops = arrayOf(
                    0f to Color.Black,
                    innerStop to Color.Black,
                    1f to Color.Transparent
                ),
                center = state.origin,
                radius = outerR,
                tileMode = TileMode.Clamp
            )
            drawIntoCanvas { canvas ->
                canvas.saveLayer(Rect(Offset.Zero, size), layerPaint)
                drawImage(image = state.snapshot, dstSize = dstSize)
                drawRect(brush = maskBrush, blendMode = BlendMode.DstIn)
                canvas.restore()
            }
        }
    }
}
