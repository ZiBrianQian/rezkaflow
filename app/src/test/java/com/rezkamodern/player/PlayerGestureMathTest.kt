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
}
