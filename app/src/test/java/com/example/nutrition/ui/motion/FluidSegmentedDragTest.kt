package com.example.nutrition.ui.motion

import org.junit.Assert.assertEquals
import org.junit.Test

class FluidSegmentedDragTest {

    // Mirrors InlineAppearanceRow: 跟随系统 (72), 浅色 (48), 深色 (48)
    private val starts = floatArrayOf(0f, 72f, 120f)
    private val widths = floatArrayOf(72f, 48f, 48f)

    @Test
    fun resolveVariableSegmentIndex_handlesEdgesAndBoundaries() {
        assertEquals(0, resolveVariableSegmentIndex(-20f, starts, widths))
        assertEquals(0, resolveVariableSegmentIndex(0f, starts, widths))
        assertEquals(0, resolveVariableSegmentIndex(71.9f, starts, widths))
        assertEquals(1, resolveVariableSegmentIndex(72f, starts, widths))
        assertEquals(1, resolveVariableSegmentIndex(119.9f, starts, widths))
        assertEquals(2, resolveVariableSegmentIndex(120f, starts, widths))
        assertEquals(2, resolveVariableSegmentIndex(220f, starts, widths))
    }

    @Test
    fun interpolateVariableSegmentWidth_morphsSmoothlyBetweenWidths() {
        assertEquals(72f, interpolateVariableSegmentWidth(-10f, starts, widths), 0.001f)
        assertEquals(72f, interpolateVariableSegmentWidth(0f, starts, widths), 0.001f)
        assertEquals(60f, interpolateVariableSegmentWidth(36f, starts, widths), 0.001f)
        assertEquals(48f, interpolateVariableSegmentWidth(72f, starts, widths), 0.001f)
        assertEquals(48f, interpolateVariableSegmentWidth(96f, starts, widths), 0.001f)
        assertEquals(48f, interpolateVariableSegmentWidth(120f, starts, widths), 0.001f)
        assertEquals(48f, interpolateVariableSegmentWidth(180f, starts, widths), 0.001f)
    }
}
