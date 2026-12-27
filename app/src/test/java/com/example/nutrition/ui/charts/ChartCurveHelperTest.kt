package com.example.nutrition.ui.charts

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChartCurveHelperTest {

    private fun evalCubicY(p0: Float, c1: Float, c2: Float, p1: Float, t: Float): Float {
        val u = 1f - t
        return u * u * u * p0 +
            3f * u * u * t * c1 +
            3f * u * t * t * c2 +
            t * t * t * p1
    }

    @Test
    fun computeMonotoneCubicSegments_handlesSmallPointLists() {
        assertTrue(computeMonotoneCubicSegments(emptyList()).isEmpty())
        assertTrue(computeMonotoneCubicSegments(listOf(Offset(0f, 10f))).isEmpty())

        val two = computeMonotoneCubicSegments(listOf(Offset(0f, 100f), Offset(60f, 40f)))
        assertEquals(1, two.size)
        assertEquals(Offset(60f, 40f), two[0].end)
    }

    @Test
    fun computeMonotoneCubicSegments_zeroOvershootOnSharpSpike() {
        // Screen Y coordinates: 200f = baseline (0 kcal), 20f = peak (2000 kcal)
        val pts = listOf(
            Offset(0f, 200f),
            Offset(50f, 200f),
            Offset(100f, 20f),
            Offset(150f, 200f),
            Offset(200f, 200f)
        )
        val segs = computeMonotoneCubicSegments(pts)
        assertEquals(pts.size - 1, segs.size)

        for (i in segs.indices) {
            val p0 = pts[i]
            val seg = segs[i]
            val minY = minOf(p0.y, seg.end.y) - 0.01f
            val maxY = maxOf(p0.y, seg.end.y) + 0.01f
            for (step in 0..20) {
                val t = step / 20f
                val y = evalCubicY(p0.y, seg.cp1.y, seg.cp2.y, seg.end.y, t)
                assertTrue("Overshoot at seg $i t=$t: y=$y not in [$minY, $maxY]", y in minY..maxY)
            }
        }
    }

    @Test
    fun computeMonotoneCubicSegments_staysMonotonicOnRisingData() {
        val pts = listOf(
            Offset(0f, 180f),
            Offset(50f, 150f),
            Offset(100f, 90f),
            Offset(150f, 80f),
            Offset(200f, 20f)
        )
        val segs = computeMonotoneCubicSegments(pts)
        for (i in segs.indices) {
            val p0 = pts[i]
            val seg = segs[i]
            var prevY = p0.y
            for (step in 1..20) {
                val t = step / 20f
                val y = evalCubicY(p0.y, seg.cp1.y, seg.cp2.y, seg.end.y, t)
                assertTrue("Non-monotonic at seg $i t=$t: y=$y > prevY=$prevY", y <= prevY + 0.01f)
                prevY = y
            }
        }
    }

    @Test
    fun computeMonotoneCubicSegments_flatPlateauRemainsFlat() {
        val pts = listOf(
            Offset(0f, 100f),
            Offset(50f, 100f),
            Offset(100f, 100f),
            Offset(150f, 100f)
        )
        val segs = computeMonotoneCubicSegments(pts)
        segs.forEach { seg ->
            assertEquals(100f, seg.cp1.y, 0.001f)
            assertEquals(100f, seg.cp2.y, 0.001f)
            assertEquals(100f, seg.end.y, 0.001f)
        }
    }
}
