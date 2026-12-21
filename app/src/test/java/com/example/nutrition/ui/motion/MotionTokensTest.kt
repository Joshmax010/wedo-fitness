package com.example.nutrition.ui.motion

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionTokensTest {

    @Test
    fun `spring specs match Fluid Micro-Interaction physics tokens`() {
        val snappy = MotionTokens.snappy<Float>(reducedMotion = false) as SpringSpec
        assertEquals(500f, snappy.stiffness, 0.01f)
        assertEquals(0.80f, snappy.dampingRatio, 0.01f)

        val fluid = MotionTokens.fluid<Float>(reducedMotion = false) as SpringSpec
        assertEquals(380f, fluid.stiffness, 0.01f)
        assertEquals(0.77f, fluid.dampingRatio, 0.01f)

        val morph = MotionTokens.morph<Float>(reducedMotion = false) as SpringSpec
        assertEquals(320f, morph.stiffness, 0.01f)
        assertEquals(0.78f, morph.dampingRatio, 0.01f)

        val tactile = MotionTokens.tactile<Float>(reducedMotion = false)
        assertEquals(600f, tactile.stiffness, 0.01f)
        assertEquals(0.47f, tactile.dampingRatio, 0.01f)
    }

    @Test
    fun `reducedMotion replaces springs with fast fade tween or critically damped snap`() {
        assertTrue(MotionTokens.snappy<Float>(reducedMotion = true) is TweenSpec)
        assertTrue(MotionTokens.fluid<Float>(reducedMotion = true) is TweenSpec)
        assertTrue(MotionTokens.morph<Float>(reducedMotion = true) is TweenSpec)
        val reducedTactile = MotionTokens.tactile<Float>(reducedMotion = true)
        assertEquals(1f, reducedTactile.dampingRatio, 0.001f)
    }
}
