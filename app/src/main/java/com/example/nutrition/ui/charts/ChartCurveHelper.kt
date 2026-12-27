package com.example.nutrition.ui.charts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import kotlin.math.hypot

/**
 * 三次贝塞尔曲线段控制点（起始点为上一段终点 / 首点）
 */
internal data class CubicSegment(
    val cp1: Offset,
    val cp2: Offset,
    val end: Offset
)

/**
 * Fritsch-Carlson 单调三次埃尔米特插值（Monotone Cubic Bezier）
 *
 * 与普通样条不同，单调插值严格保证：
 * 1. 绝不在极值点或平台处产生虚假过冲（如 0kcal 下穿到负值）；
 * 2. 局部极大/极小值与平缓区间切线自动保持水平；
 * 3. 节点单调递增/递减时，曲线在区间内同样严格单调。
 */
internal fun computeMonotoneCubicSegments(points: List<Offset>): List<CubicSegment> {
    val n = points.size
    if (n < 2) return emptyList()
    if (n == 2) {
        val p0 = points[0]
        val p1 = points[1]
        val dx = p1.x - p0.x
        return listOf(
            CubicSegment(
                cp1 = Offset(p0.x + dx / 3f, p0.y),
                cp2 = Offset(p1.x - dx / 3f, p1.y),
                end = p1
            )
        )
    }

    val dxs = FloatArray(n - 1)
    val dys = FloatArray(n - 1)
    val slopes = FloatArray(n - 1)
    for (i in 0 until n - 1) {
        val dx = points[i + 1].x - points[i].x
        val dy = points[i + 1].y - points[i].y
        dxs[i] = dx
        dys[i] = dy
        slopes[i] = if (dx != 0f) dy / dx else 0f
    }

    val tangents = FloatArray(n)
    tangents[0] = slopes[0]
    tangents[n - 1] = slopes[n - 2]
    for (i in 1 until n - 1) {
        val prev = slopes[i - 1]
        val next = slopes[i]
        // 局部极值或遇到零斜率时将切线置零，杜绝过冲
        tangents[i] = if (prev * next <= 0f) {
            0f
        } else {
            val dxSum = dxs[i - 1] + dxs[i]
            if (dxSum == 0f) 0f
            else {
                val w1 = 2f * dxs[i] + dxs[i - 1]
                val w2 = dxs[i] + 2f * dxs[i - 1]
                (w1 + w2) / (w1 / prev + w2 / next)
            }
        }
    }

    // Fritsch-Carlson 半径约束：确保 α² + β² ≤ 9
    for (i in 0 until n - 1) {
        val m = slopes[i]
        if (m == 0f) {
            tangents[i] = 0f
            tangents[i + 1] = 0f
        } else {
            val alpha = tangents[i] / m
            val beta = tangents[i + 1] / m
            val radius = hypot(alpha, beta)
            if (radius > 3f) {
                val scale = 3f / radius
                tangents[i] = scale * alpha * m
                tangents[i + 1] = scale * beta * m
            }
        }
    }

    return List(n - 1) { i ->
        val p0 = points[i]
        val p1 = points[i + 1]
        val thirdDx = dxs[i] / 3f
        CubicSegment(
            cp1 = Offset(p0.x + thirdDx, p0.y + tangents[i] * thirdDx),
            cp2 = Offset(p1.x - thirdDx, p1.y - tangents[i + 1] * thirdDx),
            end = p1
        )
    }
}

internal fun Path.buildSmoothLinePath(points: List<Offset>, segments: List<CubicSegment>) {
    reset()
    if (points.isEmpty()) return
    moveTo(points[0].x, points[0].y)
    segments.forEach { seg ->
        cubicTo(
            seg.cp1.x, seg.cp1.y,
            seg.cp2.x, seg.cp2.y,
            seg.end.x, seg.end.y
        )
    }
}

internal fun Path.buildSmoothAreaPath(
    points: List<Offset>,
    segments: List<CubicSegment>,
    baselineY: Float
) {
    reset()
    if (points.isEmpty()) return
    moveTo(points[0].x, baselineY)
    lineTo(points[0].x, points[0].y)
    segments.forEach { seg ->
        cubicTo(
            seg.cp1.x, seg.cp1.y,
            seg.cp2.x, seg.cp2.y,
            seg.end.x, seg.end.y
        )
    }
    lineTo(points.last().x, baselineY)
    close()
}
