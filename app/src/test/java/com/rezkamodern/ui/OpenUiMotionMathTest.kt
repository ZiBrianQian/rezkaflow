package com.rezkamodern.ui

import com.rezkamodern.ui.components.clampTiltNormalized
import com.rezkamodern.ui.components.computeRouletteTargetIndex
import com.rezkamodern.ui.components.smoothTilt
import org.junit.Assert.assertEquals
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
}
