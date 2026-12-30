package com.rezkamodern.ui.theme

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object PosterColorExtractor {

    private const val HUE_BUCKETS = 24 // 360 / 15 degrees
    private const val TARGET_SIZE = 40

    /**
     * Extracts a vibrant dominant accent color from [bitmap], falling back to [fallback]
     * if the image is unreadable or mostly grayscale/dark/white.
     */
    fun extractAccentColor(bitmap: Bitmap, fallback: Color): Color {
        val fallbackArgb = fallback.toArgb()
        var softwareCopy: Bitmap? = null
        var scaled: Bitmap? = null
        return try {
            val source = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                bitmap.config == Bitmap.Config.HARDWARE
            ) {
                bitmap.copy(Bitmap.Config.ARGB_8888, false)?.also { softwareCopy = it }
                    ?: return fallback
            } else {
                bitmap
            }

            if (source.width <= 0 || source.height <= 0) return fallback

            val ratio = min(
                TARGET_SIZE.toFloat() / source.width.toFloat(),
                TARGET_SIZE.toFloat() / source.height.toFloat()
            ).coerceAtMost(1f)
            val targetW = max(1, (source.width * ratio).roundToInt())
            val targetH = max(1, (source.height * ratio).roundToInt())

            val working = if (targetW == source.width && targetH == source.height) {
                source
            } else {
                Bitmap.createScaledBitmap(source, targetW, targetH, true).also {
                    if (it !== source) scaled = it
                }
            }

            val pixels = IntArray(working.width * working.height)
            working.getPixels(pixels, 0, working.width, 0, 0, working.width, working.height)
            Color(pickBestAccentArgb(pixels, fallbackArgb))
        } catch (_: Throwable) {
            fallback
        } finally {
            scaled?.takeIf { !it.isRecycled }?.recycle()
            softwareCopy?.takeIf { !it.isRecycled }?.recycle()
        }
    }

    /**
     * Pure-Kotlin hue bucketing selector (avoids android.graphics.Color.colorToHSV
     * so JVM unit tests run without Robolectric).
     */
    internal fun pickBestAccentArgb(pixels: IntArray, fallbackArgb: Int): Int {
        if (pixels.isEmpty()) return fallbackArgb

        val weightSums = FloatArray(HUE_BUCKETS)
        val rSums = FloatArray(HUE_BUCKETS)
        val gSums = FloatArray(HUE_BUCKETS)
        val bSums = FloatArray(HUE_BUCKETS)

        for (argb in pixels) {
            val alpha = (argb ushr 24) and 0xFF
            if (alpha < 128) continue

            val r = (argb ushr 16) and 0xFF
            val g = (argb ushr 8) and 0xFF
            val b = argb and 0xFF

            val rf = r / 255f
            val gf = g / 255f
            val bf = b / 255f

            val maxC = max(rf, max(gf, bf))
            val minC = min(rf, min(gf, bf))
            val delta = maxC - minC

            val value = maxC
            val saturation = if (maxC <= 0f) 0f else delta / maxC

            if (saturation < 0.25f || value < 0.22f || value > 0.96f || delta <= 0f) {
                continue
            }

            val hue = when (maxC) {
                rf -> 60f * (((gf - bf) / delta) % 6f)
                gf -> 60f * (((bf - rf) / delta) + 2f)
                else -> 60f * (((rf - gf) / delta) + 4f)
            }.let { if (it < 0f) it + 360f else it }

            val bucket = (hue / 15f).toInt().coerceIn(0, HUE_BUCKETS - 1)
            val midLumScore = (1f - abs(value - 0.62f)).coerceAtLeast(0.05f)
            val weight = saturation * midLumScore

            weightSums[bucket] += weight
            rSums[bucket] += r * weight
            gSums[bucket] += g * weight
            bSums[bucket] += b * weight
        }

        var bestBucket = -1
        var bestWeight = 0f
        for (i in 0 until HUE_BUCKETS) {
            if (weightSums[i] > bestWeight) {
                bestWeight = weightSums[i]
                bestBucket = i
            }
        }

        if (bestBucket < 0 || bestWeight <= 0f) return fallbackArgb

        val outR = (rSums[bestBucket] / bestWeight).roundToInt().coerceIn(0, 255)
        val outG = (gSums[bestBucket] / bestWeight).roundToInt().coerceIn(0, 255)
        val outB = (bSums[bestBucket] / bestWeight).roundToInt().coerceIn(0, 255)
        return (0xFF shl 24) or (outR shl 16) or (outG shl 8) or outB
    }
}
