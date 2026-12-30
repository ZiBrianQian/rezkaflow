package com.rezkamodern.player

import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerGestureMathTest {

    @Test
    fun accumulateDoubleTapSeconds_accumulatesSameSideWithinWindow() {
        val first = accumulateDoubleTapSeconds(
            currentIsForward = null,
            currentTotalSeconds = 0,
            lastTapAtMs = 0L,
            nowMs = 1_000L,
            newIsForward = true,
            stepSeconds = 10
        )
        assertEquals(10, first)

        val second = accumulateDoubleTapSeconds(
            currentIsForward = true,
            currentTotalSeconds = first,
            lastTapAtMs = 1_000L,
            nowMs = 1_500L,
            newIsForward = true,
            stepSeconds = 10
        )
        assertEquals(20, second)

        val thirdAtExactBoundary = accumulateDoubleTapSeconds(
            currentIsForward = true,
            currentTotalSeconds = second,
            lastTapAtMs = 1_500L,
            nowMs = 1_500L + DOUBLE_TAP_ACCUMULATE_WINDOW_MS,
            newIsForward = true,
            stepSeconds = 10
        )
        assertEquals(30, thirdAtExactBoundary)
    }

    @Test
    fun accumulateDoubleTapSeconds_resetsOnWindowExpiryOrOppositeSide() {
        val afterExpiry = accumulateDoubleTapSeconds(
            currentIsForward = true,
            currentTotalSeconds = 30,
            lastTapAtMs = 1_000L,
            nowMs = 1_000L + DOUBLE_TAP_ACCUMULATE_WINDOW_MS + 1L,
            newIsForward = true,
            stepSeconds = 10
        )
        assertEquals(10, afterExpiry)

        val oppositeSide = accumulateDoubleTapSeconds(
            currentIsForward = true,
            currentTotalSeconds = 20,
            lastTapAtMs = 1_000L,
            nowMs = 1_200L,
            newIsForward = false,
            stepSeconds = 15
        )
        assertEquals(15, oppositeSide)

        val clockJumpBackwards = accumulateDoubleTapSeconds(
            currentIsForward = false,
            currentTotalSeconds = 20,
            lastTapAtMs = 2_000L,
            nowMs = 1_900L,
            newIsForward = false,
            stepSeconds = 10
        )
        assertEquals(10, clockJumpBackwards)
    }

    @Test
    fun computeHorizontalSeekTargetMs_mapsFullWidthAndClampsBounds() {
        val durationMs = 300_000L // 5 min
        assertEquals(
            180_000L,
            computeHorizontalSeekTargetMs(
                startPositionMs = 60_000L,
                dragDeltaPx = 1_000f,
                containerWidthPx = 1_000f,
                durationMs = durationMs
            )
        )
        assertEquals(
            90_000L,
            computeHorizontalSeekTargetMs(
                startPositionMs = 60_000L,
                dragDeltaPx = 250f,
                containerWidthPx = 1_000f,
                durationMs = durationMs
            )
        )
        assertEquals(
            0L,
            computeHorizontalSeekTargetMs(
                startPositionMs = 20_000L,
                dragDeltaPx = -500f,
                containerWidthPx = 1_000f,
                durationMs = durationMs
            )
        )
        assertEquals(
            durationMs,
            computeHorizontalSeekTargetMs(
                startPositionMs = 250_000L,
                dragDeltaPx = 1_000f,
                containerWidthPx = 1_000f,
                durationMs = durationMs
            )
        )
        assertEquals(
            45_000L,
            computeHorizontalSeekTargetMs(
                startPositionMs = 45_000L,
                dragDeltaPx = 300f,
                containerWidthPx = 1_000f,
                durationMs = 0L
            )
        )
    }

    @Test
    fun formatSignedDeltaSec_formatsPositiveNegativeZeroAndHours() {
        assertEquals("+0:42", formatSignedDeltaSec(42_000L))
        assertEquals("-0:18", formatSignedDeltaSec(-18_000L))
        assertEquals("+0:00", formatSignedDeltaSec(0L))
        assertEquals("+0:00", formatSignedDeltaSec(-400L))
        assertEquals("+2:05", formatSignedDeltaSec(125_000L))
        assertEquals("-1:01:05", formatSignedDeltaSec(-3_665_000L))
    }

    @Test
    fun formatRemainingTimeMs_handlesRemainingEndAndUnknownDuration() {
        assertEquals("-38:15", formatRemainingTimeMs(positionMs = 60_000L, durationMs = 2_355_000L))
        assertEquals("-1:00:00", formatRemainingTimeMs(positionMs = 0L, durationMs = 3_600_000L))
        assertEquals("00:00", formatRemainingTimeMs(positionMs = 300_000L, durationMs = 300_000L))
        assertEquals("00:00", formatRemainingTimeMs(positionMs = 320_000L, durationMs = 300_000L))
        assertEquals("00:00", formatRemainingTimeMs(positionMs = 15_000L, durationMs = 0L))
        assertEquals("-01:30", formatRemainingTimeMs(positionMs = -5_000L, durationMs = 90_000L))
    }

    @Test
    fun computeHoldSlideSpeed_stepsInQuarterIncrementsAndClampsBounds() {
        assertEquals(2.0f, computeHoldSlideSpeed(anchorSpeed = 2.0f, dragDxPx = 0f, pxPerStep = 44f), 0.0001f)
        assertEquals(2.0f, computeHoldSlideSpeed(anchorSpeed = 2.0f, dragDxPx = 10f, pxPerStep = 44f), 0.0001f)
        assertEquals(2.0f, computeHoldSlideSpeed(anchorSpeed = 2.0f, dragDxPx = -10f, pxPerStep = 44f), 0.0001f)
        assertEquals(2.25f, computeHoldSlideSpeed(anchorSpeed = 2.0f, dragDxPx = 44f, pxPerStep = 44f), 0.0001f)
        assertEquals(2.5f, computeHoldSlideSpeed(anchorSpeed = 2.0f, dragDxPx = 88f, pxPerStep = 44f), 0.0001f)
        assertEquals(1.75f, computeHoldSlideSpeed(anchorSpeed = 2.0f, dragDxPx = -44f, pxPerStep = 44f), 0.0001f)
        assertEquals(1.25f, computeHoldSlideSpeed(anchorSpeed = 2.0f, dragDxPx = -132f, pxPerStep = 44f), 0.0001f)
        // Clamping beyond bounds
        assertEquals(3.0f, computeHoldSlideSpeed(anchorSpeed = 2.0f, dragDxPx = 500f, pxPerStep = 44f), 0.0001f)
        assertEquals(1.25f, computeHoldSlideSpeed(anchorSpeed = 2.0f, dragDxPx = -500f, pxPerStep = 44f), 0.0001f)
        // Half-step boundary rounds cleanly
        assertEquals(2.25f, computeHoldSlideSpeed(anchorSpeed = 2.0f, dragDxPx = 25f, pxPerStep = 44f), 0.0001f)
        assertEquals(1.75f, computeHoldSlideSpeed(anchorSpeed = 2.0f, dragDxPx = -25f, pxPerStep = 44f), 0.0001f)
        // Alternate anchor & invalid inputs
        assertEquals(2.0f, computeHoldSlideSpeed(anchorSpeed = 1.75f, dragDxPx = 44f, pxPerStep = 44f), 0.0001f)
        assertEquals(2.0f, computeHoldSlideSpeed(anchorSpeed = 2.0f, dragDxPx = 100f, pxPerStep = 0f), 0.0001f)
        assertEquals(2.0f, computeHoldSlideSpeed(anchorSpeed = Float.NaN, dragDxPx = 0f, pxPerStep = 44f), 0.0001f)
        assertEquals(1.5f, computeHoldSlideSpeed(anchorSpeed = 1.5f, dragDxPx = Float.NaN, pxPerStep = 44f), 0.0001f)
    }

    @Test
    fun snapRulerSpeed_snapsToNearestFiveHundredthsAndClampsRange() {
        assertEquals(0.5f, snapRulerSpeed(0.5f), 0.0001f)
        assertEquals(0.75f, snapRulerSpeed(0.75f), 0.0001f)
        assertEquals(1.0f, snapRulerSpeed(1.0f), 0.0001f)
        assertEquals(1.25f, snapRulerSpeed(1.25f), 0.0001f)
        assertEquals(1.5f, snapRulerSpeed(1.5f), 0.0001f)
        assertEquals(2.0f, snapRulerSpeed(2.0f), 0.0001f)
        assertEquals(2.5f, snapRulerSpeed(2.5f), 0.0001f)
        // Nearest 0.05 rounding
        assertEquals(1.2f, snapRulerSpeed(1.22f), 0.0001f)
        assertEquals(1.25f, snapRulerSpeed(1.23f), 0.0001f)
        assertEquals(0.5f, snapRulerSpeed(0.524f), 0.0001f)
        assertEquals(0.55f, snapRulerSpeed(0.526f), 0.0001f)
        assertEquals(2.0f, snapRulerSpeed(1.98f), 0.0001f)
        // Clamping & non-finite fallback
        assertEquals(0.5f, snapRulerSpeed(0.1f), 0.0001f)
        assertEquals(0.5f, snapRulerSpeed(-2.0f), 0.0001f)
        assertEquals(2.5f, snapRulerSpeed(3.4f), 0.0001f)
        assertEquals(1.0f, snapRulerSpeed(Float.NaN), 0.0001f)
        assertEquals(1.0f, snapRulerSpeed(Float.POSITIVE_INFINITY), 0.0001f)
        assertEquals(1.0f, snapRulerSpeed(Float.NEGATIVE_INFINITY), 0.0001f)
    }
}
