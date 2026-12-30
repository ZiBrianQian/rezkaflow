package com.rezkamodern.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.ui.unit.dp
import com.rezkamodern.data.prefs.UserSettings
import com.rezkamodern.ui.components.clampTiltNormalized
import com.rezkamodern.ui.components.computeRouletteTargetIndex
import com.rezkamodern.ui.components.safeNonNegativeDp
import com.rezkamodern.ui.components.smoothTilt
import com.rezkamodern.ui.screens.settings.SettingsUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenUiMotionMathTest {

    @Test
    fun clampTiltNormalizedScalesAndClampsWithinUnitBounds() {
        assertEquals(0f, clampTiltNormalized(0f, 0.4f), 0.0001f)
        assertEquals(0.5f, clampTiltNormalized(0.2f, 0.4f), 0.0001f)
        assertEquals(-0.5f, clampTiltNormalized(-0.2f, 0.4f), 0.0001f)
        assertEquals(1f, clampTiltNormalized(1.5f, 0.4f), 0.0001f)
        assertEquals(-1f, clampTiltNormalized(-1.5f, 0.4f), 0.0001f)
    }

    @Test
    fun clampTiltNormalizedHandlesInvalidInputsSafely() {
        assertEquals(0f, clampTiltNormalized(0.3f, 0f), 0.0001f)
        assertEquals(0f, clampTiltNormalized(0.3f, -0.5f), 0.0001f)
        assertEquals(0f, clampTiltNormalized(Float.NaN, 0.4f), 0.0001f)
        assertEquals(0f, clampTiltNormalized(Float.POSITIVE_INFINITY, 0.4f), 0.0001f)
        assertEquals(0f, clampTiltNormalized(0.2f, Float.NaN), 0.0001f)
    }

    @Test
    fun smoothTiltInterpolatesAndRespectsBounds() {
        assertEquals(0.16f, smoothTilt(0f, 1f), 0.0001f)
        assertEquals(0.5f, smoothTilt(0f, 1f, alpha = 0.5f), 0.0001f)
        assertEquals(0.25f, smoothTilt(0.25f, 1f, alpha = 0f), 0.0001f)
        assertEquals(-0.8f, smoothTilt(0.4f, -0.8f, alpha = 1f), 0.0001f)
        assertEquals(1f, smoothTilt(0f, 1f, alpha = 2.5f), 0.0001f)
        assertEquals(0f, smoothTilt(0f, 1f, alpha = -0.3f), 0.0001f)
        assertEquals(0f, smoothTilt(Float.NaN, 0.5f, alpha = 0.2f), 0.0001f)
        assertEquals(0f, smoothTilt(0.5f, Float.POSITIVE_INFINITY, alpha = 0.2f), 0.0001f)
        assertEquals(0.16f, smoothTilt(0f, 1f, alpha = Float.NaN), 0.0001f)
    }

    @Test
    fun computeRouletteTargetIndexHandlesDegenerateCounts() {
        assertEquals(0, computeRouletteTargetIndex(currentIndex = 0, itemCount = 0, velocityBoost = 5, randomStep = 3))
        assertEquals(0, computeRouletteTargetIndex(currentIndex = 2, itemCount = -4, velocityBoost = 5, randomStep = 3))
        assertEquals(0, computeRouletteTargetIndex(currentIndex = 0, itemCount = 1, velocityBoost = 10, randomStep = 7))
    }

    @Test
    fun computeRouletteTargetIndexWrapsAndAdvancesToDifferentFilm() {
        val count = 8
        for (current in 0 until count) {
            val target = computeRouletteTargetIndex(
                currentIndex = current,
                itemCount = count,
                velocityBoost = 6,
                randomStep = 2
            )
            assertTrue("Target $target out of range", target in 0 until count)
            assertNotEquals("Target must differ from current $current", current, target)
        }

        // Exact multiple of count should still advance by 1
        assertEquals(
            3,
            computeRouletteTargetIndex(currentIndex = 2, itemCount = 5, velocityBoost = 4, randomStep = 1)
        )
        // Negative current index and huge boost should not overflow or return out-of-range
        val safeTarget = computeRouletteTargetIndex(
            currentIndex = -3,
            itemCount = 7,
            velocityBoost = Int.MAX_VALUE,
            randomStep = Int.MAX_VALUE
        )
        assertTrue(safeTarget in 0 until 7)
        val normalizedCurrent = ((-3 % 7) + 7) % 7
        assertNotEquals(normalizedCurrent, safeTarget)
    }

    @Test
    fun criticallyDampedSpringAndSafeDpNeverGoNegative() {
        val spec = spring<Float>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ).vectorize(Float.VectorConverter)

        val start = Float.VectorConverter.convertToVector(3f)
        val target = Float.VectorConverter.convertToVector(0f)
        val initialVelocity = Float.VectorConverter.convertToVector(0f)

        for (ms in 0L..1500L) {
            val vec = spec.getValueFromNanos(
                playTimeNanos = ms * 1_000_000L,
                initialValue = start,
                targetValue = target,
                initialVelocity = initialVelocity
            )
            val value = Float.VectorConverter.convertFromVector(vec)
            assertTrue("Expected non-negative value at ${ms}ms, got $value", value >= 0f)
        }

        assertEquals(0.dp, safeNonNegativeDp((-0.06f).dp))
        assertEquals(0.dp, safeNonNegativeDp((-10f).dp))
        assertEquals(0.dp, safeNonNegativeDp(0.dp))
        assertEquals(3.dp, safeNonNegativeDp(3.dp))
    }

    @Test
    fun settingsUiStatePreservesSeededNonDefaultSettings() {
        val customSettings = UserSettings(
            mirrorUrl = "https://rezka.ag/",
            themeMode = "light",
            accentColorKey = "purple",
            gyroEffectsEnabled = false,
            reducedMotion = true
        )
        val state = SettingsUiState(settings = customSettings)

        assertEquals("https://rezka.ag/", state.settings.mirrorUrl)
        assertEquals("light", state.settings.themeMode)
        assertEquals("purple", state.settings.accentColorKey)
        assertFalse(state.settings.gyroEffectsEnabled)
        assertTrue(state.settings.reducedMotion)
    }
}
