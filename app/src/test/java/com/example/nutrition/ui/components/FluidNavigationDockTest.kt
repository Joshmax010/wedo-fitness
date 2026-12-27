package com.example.nutrition.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FluidNavigationDockTest {

    @Test
    fun resolveDockSlotIndex_handlesBoundariesMidpointsAndClamping() {
        assertEquals(0, resolveDockSlotIndex(-50f, 100f, 4))
        assertEquals(0, resolveDockSlotIndex(0f, 100f, 4))
        assertEquals(0, resolveDockSlotIndex(99.9f, 100f, 4))
        assertEquals(1, resolveDockSlotIndex(100f, 100f, 4))
        assertEquals(2, resolveDockSlotIndex(250f, 100f, 4))
        assertEquals(3, resolveDockSlotIndex(399f, 100f, 4))
        assertEquals(3, resolveDockSlotIndex(900f, 100f, 4))
        assertEquals(0, resolveDockSlotIndex(120f, 0f, 4))
        assertEquals(0, resolveDockSlotIndex(120f, 100f, 0))
    }

    @Test
    fun applyRubberBand_passesThroughInsideRangeAndCompressesOutside() {
        assertEquals(0f, applyRubberBand(0f, 0f, 300f, 20f), 0.001f)
        assertEquals(150f, applyRubberBand(150f, 0f, 300f, 20f), 0.001f)
        assertEquals(300f, applyRubberBand(300f, 0f, 300f, 20f), 0.001f)

        val leftSmall = applyRubberBand(-10f, 0f, 300f, 20f)
        val leftLarge = applyRubberBand(-120f, 0f, 300f, 20f)
        assertTrue(leftSmall < 0f && leftSmall > -20f)
        assertTrue(leftLarge < leftSmall && leftLarge > -20f)

        val rightSmall = applyRubberBand(310f, 0f, 300f, 20f)
        val rightLarge = applyRubberBand(420f, 0f, 300f, 20f)
        assertTrue(rightSmall > 300f && rightSmall < 320f)
        assertTrue(rightLarge > rightSmall && rightLarge < 320f)
        // Symmetry check
        assertEquals(-leftSmall, rightSmall - 300f, 0.001f)
        assertEquals(-leftLarge, rightLarge - 300f, 0.001f)
    }

    @Test
    fun computeDragPillScale_respectsIdleReducedMotionVelocityAndOverdrag() {
        assertEquals(1f to 1f, computeDragPillScale(false, 1500f, 0.8f, false))
        assertEquals(1f to 1f, computeDragPillScale(true, 1500f, 0.8f, true))

        val (restX, restY) = computeDragPillScale(true, 0f, 0f, false)
        assertTrue(restX > 1f && restY > 1f)

        val (fastX, fastY) = computeDragPillScale(true, 2200f, 0f, false)
        assertTrue(fastX > restX)
        assertTrue(fastY < restY)
        assertTrue(fastX in 0.92f..1.14f)
        assertTrue(fastY in 0.98f..1.12f)

        val (edgeX, edgeY) = computeDragPillScale(true, 0f, 1f, false)
        assertTrue(edgeX < restX)
        assertTrue(edgeY > restY)
        assertTrue(edgeX in 0.92f..1.14f)
        assertTrue(edgeY in 0.98f..1.12f)
    }
}
