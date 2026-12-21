@file:Suppress("MagicNumber") // Safe-zone layouts, hit detection, and Disney "on twos" companion poses.

package io.github.bahuauddimitri.bercail.core.designsystem.brume

import androidx.compose.ui.graphics.ImageBitmap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

internal const val NO_TAP = -100f

internal enum class PondHit { None, Duck, Frog }

internal data class SpotPose(val x: Float, val y: Float, val deg: Float)

internal data class PondSpotLayout(val duck: SpotPose, val frog: SpotPose)

internal data class SpriteMotion(val deg: Float, val scaleX: Float, val scaleY: Float, val liftPx: Float = 0f)

internal data class CompanionPose(val bitmap: ImageBitmap, val motion: SpriteMotion, val splashProgress: Float = -1f)

private val SAFE_SPOTS = listOf(
    PondSpotLayout(SpotPose(0.44f, 0.47f, -10f), SpotPose(0.25f, 0.56f, 12f)),
    PondSpotLayout(SpotPose(0.30f, 0.42f, 14f), SpotPose(0.53f, 0.52f, -14f)),
    PondSpotLayout(SpotPose(0.50f, 0.60f, -18f), SpotPose(0.30f, 0.48f, 8f)),
    PondSpotLayout(SpotPose(0.38f, 0.36f, 6f), SpotPose(0.58f, 0.43f, -12f)),
    PondSpotLayout(SpotPose(0.27f, 0.58f, 20f), SpotPose(0.48f, 0.65f, -6f)),
    PondSpotLayout(SpotPose(0.55f, 0.44f, -8f), SpotPose(0.36f, 0.38f, 16f))
)

internal fun spotLayoutAt(spotIndex: Int): PondSpotLayout =
    SAFE_SPOTS[((spotIndex % SAFE_SPOTS.size) + SAFE_SPOTS.size) % SAFE_SPOTS.size]

internal fun pondHitAt(normX: Float, normY: Float, spotIndex: Int): PondHit {
    if (normX < 0f || normY < 0f) return PondHit.None
    val spot = spotLayoutAt(spotIndex)
    val duckDist = hypot((normX - spot.duck.x).toDouble(), ((normY - spot.duck.y) * 2f).toDouble())
    val frogDist = hypot((normX - spot.frog.x).toDouble(), ((normY - spot.frog.y) * 2f).toDouble())
    return when {
        duckDist <= 0.14 -> PondHit.Duck
        frogDist <= 0.11 -> PondHit.Frog
        else -> PondHit.None
    }
}

internal fun duckPoseAt(frame: PondFrame, baseDeg: Float, isSleep: Boolean, sprites: PondSprites): CompanionPose {
    val t = frame.seconds
    val tapAge = t - frame.duckTapAt
    val cyclePos = ((t % 6.0f) + 6.0f) % 6.0f
    val paddle = when {
        tapAge in 0f..0.95f -> tapAge / 0.95f
        cyclePos in 1.35f..2.15f -> (cyclePos - 1.35f) / 0.80f
        cyclePos in 4.35f..5.15f -> (cyclePos - 4.35f) / 0.80f
        else -> -1f
    }
    val windLean = if (frame.weather == BcWeather.Wind) sin(t * 2.4f) * 2.6f else 0f
    val rot = baseDeg + sin(t * 0.8f) * 3.2f + windLean
    return when {
        isSleep -> {
            val b = sin(t * 1.55f)
            CompanionPose(sprites.duckSleep, SpriteMotion(baseDeg, 1f + b * 0.018f, 1f - b * 0.014f))
        }

        paddle >= 0f -> {
            val motion = when {
                paddle < 0.16f -> {
                    val s = sin(paddle / 0.16f * PI).toFloat()
                    SpriteMotion(rot - s * 3.5f, 1f - s * 0.025f, 1f + s * 0.025f)
                }

                paddle < 0.82f -> {
                    val p = (paddle - 0.16f) / 0.66f
                    val imp = sin(p * PI).toFloat()
                    SpriteMotion(rot + sin(p * 2.0 * PI).toFloat() * 5.8f, 1f + imp * 0.055f, 1f - imp * 0.044f)
                }

                else -> {
                    val s = sin((paddle - 0.82f) / 0.18f * PI).toFloat()
                    SpriteMotion(rot, 1f - s * 0.018f, 1f + s * 0.016f)
                }
            }
            CompanionPose(sprites.duckPaddle, motion, splashProgress = paddle)
        }

        else -> {
            val b = sin(t * 1.85f)
            val bmp = if (cyclePos in 2.8f..3.6f) sprites.duckAwake else sprites.duckIdle
            CompanionPose(bmp, SpriteMotion(rot, 1f + b * 0.015f, 1f - b * 0.012f))
        }
    }
}

internal fun frogPoseAt(
    frame: PondFrame,
    baseDeg: Float,
    isSleep: Boolean,
    sprites: PondSprites,
    widthPx: Float
): CompanionPose {
    val t = frame.seconds
    val tapAge = t - frame.frogTapAt
    val cyclePos = ((t % 7.0f) + 7.0f) % 7.0f
    val wave = when {
        tapAge in 0f..0.90f -> tapAge / 0.90f
        cyclePos in 3.60f..4.50f -> (cyclePos - 3.60f) / 0.90f
        else -> -1f
    }
    val windLean = if (frame.weather == BcWeather.Wind) sin(t * 2.4f + 0.5f) * 2.2f else 0f
    val rot = baseDeg + cos(t * 0.7f) * 2.4f + windLean
    return when {
        isSleep -> {
            val b = sin(t * 1.45f + 0.9f)
            CompanionPose(sprites.frogSleep, SpriteMotion(baseDeg, 1f + b * 0.018f, 1f - b * 0.014f))
        }

        wave >= 0f -> {
            val motion = when {
                wave < 0.18f -> {
                    val s = sin(wave / 0.18f * PI).toFloat()
                    SpriteMotion(rot - s * 3f, 1f + s * 0.065f, 1f - s * 0.075f, -s * widthPx * 0.004f)
                }

                wave < 0.78f -> {
                    val p = (wave - 0.18f) / 0.60f
                    val arc = 4f * p * (1f - p)
                    val sy = 1f + arc * 0.072f
                    SpriteMotion(rot + sin(p * PI).toFloat() * 6f, 1f - arc * 0.045f, sy, arc * widthPx * 0.028f)
                }

                else -> {
                    val s = sin((wave - 0.78f) / 0.22f * PI).toFloat()
                    SpriteMotion(rot, 1f + s * 0.055f, 1f - s * 0.055f)
                }
            }
            CompanionPose(sprites.frogWave, motion)
        }

        else -> {
            val b = sin(t * 2.1f + 0.6f)
            val blink = cyclePos in 2.00f..2.28f || cyclePos in 5.50f..5.72f
            val bmp = if (blink) sprites.frogBlink else sprites.frogIdle
            CompanionPose(bmp, SpriteMotion(rot, 1f + b * 0.014f, 1f - b * 0.012f))
        }
    }
}
