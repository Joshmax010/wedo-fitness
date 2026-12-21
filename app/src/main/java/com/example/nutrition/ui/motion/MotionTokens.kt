package com.example.nutrition.ui.motion

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

/**
 * 全局流体微交互物理引擎与缓动曲线标准 (Fluid Micro-Interaction Tokens)
 *
 * 将物理参数 (stiffness / damping / mass) 等效折算为 Compose 阻尼比 ζ = c / (2 * sqrt(k * m))：
 * - Snappy:  k=500, c=32, m=0.8 -> ζ=0.80  按钮点击、胶囊滑块、开关切换
 * - Fluid:   k=380, c=30, m=1.0 -> ζ=0.77  列表重排、手风琴展开/收起、高度自适应
 * - Morph:   k=320, c=28, m=1.0 -> ζ=0.78  容器形变、弹窗/浮层展开、图表揭幕
 * - Tactile: k=600, c=18, m=0.6 -> ζ=0.47  报错抖动、弹性徽标回弹、微幅过冲
 */
object MotionTokens {
    const val SNAPPY_STIFFNESS = 500f
    const val SNAPPY_DAMPING_RATIO = 0.80f

    const val FLUID_STIFFNESS = 380f
    const val FLUID_DAMPING_RATIO = 0.77f

    const val MORPH_STIFFNESS = 320f
    const val MORPH_DAMPING_RATIO = 0.78f

    const val TACTILE_STIFFNESS = 600f
    const val TACTILE_DAMPING_RATIO = 0.47f

    val SnappyEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val FluidEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    val MorphEasing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
    val FadeEasing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

    fun <T> snappy(reducedMotion: Boolean = false, visibilityThreshold: T? = null): FiniteAnimationSpec<T> =
        if (reducedMotion) reducedTween() else spring(SNAPPY_DAMPING_RATIO, SNAPPY_STIFFNESS, visibilityThreshold)

    fun <T> fluid(reducedMotion: Boolean = false, visibilityThreshold: T? = null): FiniteAnimationSpec<T> =
        if (reducedMotion) reducedTween() else spring(FLUID_DAMPING_RATIO, FLUID_STIFFNESS, visibilityThreshold)

    fun <T> morph(reducedMotion: Boolean = false, visibilityThreshold: T? = null): FiniteAnimationSpec<T> =
        if (reducedMotion) reducedTween() else spring(MORPH_DAMPING_RATIO, MORPH_STIFFNESS, visibilityThreshold)

    fun <T> tactile(reducedMotion: Boolean = false, visibilityThreshold: T? = null): SpringSpec<T> =
        if (reducedMotion) spring(dampingRatio = 1f, stiffness = 1000f, visibilityThreshold = visibilityThreshold)
        else spring(TACTILE_DAMPING_RATIO, TACTILE_STIFFNESS, visibilityThreshold)

    fun snappyDp(reducedMotion: Boolean = false): FiniteAnimationSpec<Dp> =
        snappy(reducedMotion, Dp.VisibilityThreshold)

    fun fluidDp(reducedMotion: Boolean = false): FiniteAnimationSpec<Dp> =
        fluid(reducedMotion, Dp.VisibilityThreshold)

    fun fluidIntSize(reducedMotion: Boolean = false): FiniteAnimationSpec<IntSize> =
        fluid(reducedMotion, IntSize.VisibilityThreshold)

    fun fluidIntOffset(reducedMotion: Boolean = false): FiniteAnimationSpec<IntOffset> =
        fluid(reducedMotion, IntOffset.VisibilityThreshold)

    fun morphIntOffset(reducedMotion: Boolean = false): FiniteAnimationSpec<IntOffset> =
        morph(reducedMotion, IntOffset.VisibilityThreshold)

    fun snappyIntOffset(reducedMotion: Boolean = false): FiniteAnimationSpec<IntOffset> =
        snappy(reducedMotion, IntOffset.VisibilityThreshold)

    fun colorSpec(durationMillis: Int = 200): AnimationSpec<Color> =
        tween(durationMillis = durationMillis, easing = FadeEasing)

    fun <T> fade(durationMillis: Int = 180): FiniteAnimationSpec<T> =
        tween(durationMillis = durationMillis, easing = FadeEasing)

    fun <T> reducedTween(): FiniteAnimationSpec<T> =
        tween(durationMillis = 150, easing = FadeEasing)
}

/** 对应系统「减弱动态效果 / 动画时长缩放为 0」无障碍偏好 */
val LocalReducedMotion = staticCompositionLocalOf { false }

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) { isReducedMotionEnabled(context) }
}

private fun isReducedMotionEnabled(context: Context): Boolean = try {
    Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f
    ) == 0f
} catch (_: Exception) {
    false
}
