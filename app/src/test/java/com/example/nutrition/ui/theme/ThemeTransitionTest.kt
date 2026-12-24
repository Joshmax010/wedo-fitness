package com.example.nutrition.ui.theme

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class ThemeTransitionTest {

    @Test
    fun resolveDarkTheme_coversAllModeAndSystemCombinations() {
        assertFalse(resolveDarkTheme(ThemeMode.SYSTEM, systemDark = false))
        assertTrue(resolveDarkTheme(ThemeMode.SYSTEM, systemDark = true))
        assertFalse(resolveDarkTheme(ThemeMode.LIGHT, systemDark = false))
        assertFalse(resolveDarkTheme(ThemeMode.LIGHT, systemDark = true))
        assertTrue(resolveDarkTheme(ThemeMode.DARK, systemDark = false))
        assertTrue(resolveDarkTheme(ThemeMode.DARK, systemDark = true))
    }

    @Test
    fun computeRevealMaxRadius_fromCornerEqualsDiagonal() {
        val radius = computeRevealMaxRadius(Offset(0f, 0f), 1080f, 1920f)
        assertEquals(hypot(1080f, 1920f), radius, 0.01f)
    }

    @Test
    fun computeRevealMaxRadius_fromCenterEqualsHalfDiagonal() {
        val radius = computeRevealMaxRadius(Offset(540f, 960f), 1080f, 1920f)
        assertEquals(hypot(540f, 960f), radius, 0.01f)
    }

    @Test
    fun computeRevealMaxRadius_fromRightMidButtonCoversFarLeftCorners() {
        val origin = Offset(900f, 700f)
        val radius = computeRevealMaxRadius(origin, 1080f, 1920f)
        assertEquals(hypot(900f, 1220f), radius, 0.01f)
    }
}
