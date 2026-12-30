package com.rezkamodern.ui.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@Immutable
data class MotionPreferences(
    val gyroEffectsEnabled: Boolean = true,
    val reducedMotion: Boolean = false
)

val LocalMotionPreferences = compositionLocalOf { MotionPreferences() }

@Immutable
data class DeviceTilt(
    val pitchNorm: Float = 0f,
    val rollNorm: Float = 0f
) {
    companion object {
        val Zero = DeviceTilt()
    }
}

fun clampTiltNormalized(raw: Float, maxRange: Float): Float {
    if (!raw.isFinite() || !maxRange.isFinite() || maxRange <= 0f) return 0f
    return (raw / maxRange).coerceIn(-1f, 1f)
}

fun smoothTilt(previous: Float, target: Float, alpha: Float = 0.16f): Float {
    if (!previous.isFinite() || !target.isFinite()) return 0f
    val safeAlpha = if (alpha.isFinite()) alpha.coerceIn(0f, 1f) else 0.16f
    return previous + (target - previous) * safeAlpha
}

private fun angularDeltaRad(current: Float, baseline: Float): Float {
    val diff = (current - baseline).toDouble()
    return atan2(sin(diff), cos(diff)).toFloat()
}

private const val MAX_TILT_RAD = 0.42f
private const val TILT_SMOOTH_ALPHA = 0.16f
private const val TILT_CHANGE_EPSILON = 0.002f

@Composable
fun rememberDeviceTiltState(enabled: Boolean = true): State<DeviceTilt> {
    val motionPrefs = LocalMotionPreferences.current
    val active = enabled && motionPrefs.gyroEffectsEnabled && !motionPrefs.reducedMotion
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val tiltState = remember { mutableStateOf(DeviceTilt.Zero) }

    DisposableEffect(context, lifecycleOwner, active) {
        if (!active) {
            tiltState.value = DeviceTilt.Zero
            return@DisposableEffect onDispose {}
        }

        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sensorManager?.let { manager ->
            manager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
                ?: manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
                ?: manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        }

        if (sensorManager == null || sensor == null) {
            tiltState.value = DeviceTilt.Zero
            return@DisposableEffect onDispose {}
        }

        val isRotationVector = sensor.type == Sensor.TYPE_GAME_ROTATION_VECTOR ||
            sensor.type == Sensor.TYPE_ROTATION_VECTOR
        val rotationMatrix = FloatArray(9)
        val orientationAngles = FloatArray(3)
        var hasBaseline = false
        var basePitch = 0f
        var baseRoll = 0f
        var smoothPitch = 0f
        var smoothRoll = 0f
        var isRegistered = false

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val rawPitch: Float
                val rawRoll: Float
                if (isRotationVector) {
                    if (event.values.size < 3) return
                    SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                    SensorManager.getOrientation(rotationMatrix, orientationAngles)
                    rawPitch = orientationAngles[1]
                    rawRoll = orientationAngles[2]
                } else {
                    if (event.values.size < 3) return
                    val ax = event.values[0].toDouble()
                    val ay = event.values[1].toDouble()
                    val az = event.values[2].toDouble()
                    rawPitch = atan2(-ay, az).toFloat()
                    rawRoll = atan2(-ax, hypot(ay, az)).toFloat()
                }
                if (!rawPitch.isFinite() || !rawRoll.isFinite()) return

                if (!hasBaseline) {
                    basePitch = rawPitch
                    baseRoll = rawRoll
                    hasBaseline = true
                    return
                }

                val targetPitch = clampTiltNormalized(
                    angularDeltaRad(rawPitch, basePitch),
                    MAX_TILT_RAD
                )
                val targetRoll = clampTiltNormalized(
                    angularDeltaRad(rawRoll, baseRoll),
                    MAX_TILT_RAD
                )

                val nextPitch = smoothTilt(smoothPitch, targetPitch, TILT_SMOOTH_ALPHA)
                val nextRoll = smoothTilt(smoothRoll, targetRoll, TILT_SMOOTH_ALPHA)
                smoothPitch = nextPitch
                smoothRoll = nextRoll

                val current = tiltState.value
                if (abs(nextPitch - current.pitchNorm) > TILT_CHANGE_EPSILON ||
                    abs(nextRoll - current.rollNorm) > TILT_CHANGE_EPSILON
                ) {
                    tiltState.value = DeviceTilt(pitchNorm = nextPitch, rollNorm = nextRoll)
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        fun registerSensor() {
            if (!isRegistered) {
                hasBaseline = false
                isRegistered = sensorManager.registerListener(
                    listener,
                    sensor,
                    SensorManager.SENSOR_DELAY_GAME
                )
            }
        }

        fun unregisterSensor() {
            if (isRegistered) {
                sensorManager.unregisterListener(listener)
                isRegistered = false
            }
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> registerSensor()
                Lifecycle.Event.ON_PAUSE -> unregisterSensor()
                else -> Unit
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            registerSensor()
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            unregisterSensor()
            tiltState.value = DeviceTilt.Zero
        }
    }

    return tiltState
}

@Composable
fun Modifier.gyroPosterTilt(
    tilt: DeviceTilt,
    maxDegrees: Float = 8f,
    enabled: Boolean = true
): Modifier {
    val motionPrefs = LocalMotionPreferences.current
    if (!enabled || !motionPrefs.gyroEffectsEnabled || motionPrefs.reducedMotion) {
        return this
    }
    val safeMax = maxDegrees.coerceAtLeast(0f)
    return graphicsLayer {
        cameraDistance = 14f * density
        rotationX = (-tilt.pitchNorm * safeMax).coerceIn(-safeMax, safeMax)
        rotationY = (tilt.rollNorm * safeMax).coerceIn(-safeMax, safeMax)
    }
}

@Composable
fun GyroGlossGlareOverlay(
    tilt: DeviceTilt,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp,
    enabled: Boolean = true
) {
    val motionPrefs = LocalMotionPreferences.current
    if (!enabled || !motionPrefs.gyroEffectsEnabled || motionPrefs.reducedMotion) {
        return
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(cornerRadius))
    ) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        val magnitude = hypot(tilt.rollNorm.toDouble(), tilt.pitchNorm.toDouble())
            .toFloat()
            .coerceIn(0f, 1.4f)
        val peakAlpha = (0.07f + 0.16f * magnitude).coerceIn(0.06f, 0.24f)
        val shiftX = size.width * (0.5f + tilt.rollNorm * 0.55f)
        val shiftY = size.height * (0.42f + tilt.pitchNorm * 0.45f)
        val bandHalfW = size.width * 0.44f
        val bandHalfH = size.height * 0.36f

        drawRect(
            brush = Brush.linearGradient(
                0.0f to Color.Transparent,
                0.35f to Color.White.copy(alpha = peakAlpha * 0.18f),
                0.5f to Color.White.copy(alpha = peakAlpha),
                0.65f to Color.White.copy(alpha = peakAlpha * 0.16f),
                1.0f to Color.Transparent,
                start = Offset(shiftX - bandHalfW, shiftY - bandHalfH),
                end = Offset(shiftX + bandHalfW, shiftY + bandHalfH)
            )
        )
    }
}

@Composable
fun Modifier.gyroBackdropParallax(
    tilt: DeviceTilt,
    maxShiftDp: Dp = 14.dp,
    enabled: Boolean = true
): Modifier {
    val motionPrefs = LocalMotionPreferences.current
    if (!enabled || !motionPrefs.gyroEffectsEnabled || motionPrefs.reducedMotion) {
        return this
    }
    return graphicsLayer {
        val maxShiftPx = maxShiftDp.toPx()
        translationX = -tilt.rollNorm * maxShiftPx
        translationY = -tilt.pitchNorm * maxShiftPx
        if (size.width > 0f && size.height > 0f) {
            val scaleNeededX = 1f + (maxShiftPx * 2f) / size.width
            val scaleNeededY = 1f + (maxShiftPx * 2f) / size.height
            val safeScale = maxOf(scaleNeededX, scaleNeededY, 1.04f)
            scaleX = safeScale
            scaleY = safeScale
        } else {
            scaleX = 1.08f
            scaleY = 1.08f
        }
    }
}
