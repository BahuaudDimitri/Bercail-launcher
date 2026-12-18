@file:Suppress("MagicNumber") // Gradient stops, safe-zone layouts, and Disney "on twos" frame timing constants.

package io.github.bahuauddimitri.bercail.core.designsystem.brume

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcColors
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcMoment
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

internal const val NO_TAP = -100f

internal enum class PondHit { None, Duck, Frog }

internal data class PondFrame(
    val seconds: Float,
    val ground: BcPondGround,
    val spotIndex: Int,
    val moment: BcMoment,
    val duckTapAt: Float = NO_TAP,
    val frogTapAt: Float = NO_TAP
)

internal data class PondSprites(
    val duckIdle: ImageBitmap,
    val duckPaddle: ImageBitmap,
    val duckAwake: ImageBitmap,
    val duckSleep: ImageBitmap,
    val frogIdle: ImageBitmap,
    val frogBlink: ImageBitmap,
    val frogWave: ImageBitmap,
    val frogSleep: ImageBitmap
)

private data class SpotPose(val x: Float, val y: Float, val deg: Float)

private data class PondSpotLayout(val duck: SpotPose, val frog: SpotPose)

private data class SpriteMotion(val deg: Float, val scaleX: Float, val scaleY: Float, val liftPx: Float = 0f)

private data class ShadowStyle(val color: Color, val dxFactor: Float, val dyFactor: Float, val submerged: Boolean)

private data class PondActors(
    val duckCenter: Offset,
    val frogCenter: Offset,
    val duck: CompanionPose,
    val frog: CompanionPose
)

private data class SpriteDraw(
    val bitmap: ImageBitmap,
    val center: Offset,
    val sizePx: Float,
    val motion: SpriteMotion,
    val shadow: ShadowStyle
)

private data class CompanionPose(val bitmap: ImageBitmap, val motion: SpriteMotion, val splashProgress: Float = -1f)

private data class GroundPalette(
    val top: Color,
    val mid: Color,
    val bottom: Color,
    val shadow: Color,
    val isWater: Boolean,
    val isSleep: Boolean
)

private val SAFE_SPOTS = listOf(
    PondSpotLayout(SpotPose(0.44f, 0.47f, -10f), SpotPose(0.25f, 0.56f, 12f)),
    PondSpotLayout(SpotPose(0.30f, 0.42f, 14f), SpotPose(0.53f, 0.52f, -14f)),
    PondSpotLayout(SpotPose(0.50f, 0.60f, -18f), SpotPose(0.30f, 0.48f, 8f)),
    PondSpotLayout(SpotPose(0.38f, 0.36f, 6f), SpotPose(0.58f, 0.43f, -12f)),
    PondSpotLayout(SpotPose(0.27f, 0.58f, 20f), SpotPose(0.48f, 0.65f, -6f)),
    PondSpotLayout(SpotPose(0.55f, 0.44f, -8f), SpotPose(0.36f, 0.38f, 16f))
)

private val PALETTES = mapOf(
    BcPondGround.WaterDay to GroundPalette(
        Color(0xFF285F54),
        Color(0xFF397967),
        Color(0xFF54927B),
        Color(0xFF10382F),
        isWater = true,
        isSleep = false
    ),
    BcPondGround.GrassClear to GroundPalette(
        Color(0xFF355C3D),
        Color(0xFF4B754C),
        Color(0xFF638D5C),
        Color(0xFF1B331F),
        isWater = false,
        isSleep = false
    ),
    BcPondGround.RainWater to GroundPalette(
        Color(0xFF2B3F4D),
        Color(0xFF395161),
        Color(0xFF334958),
        Color(0xFF162530),
        isWater = true,
        isSleep = false
    ),
    BcPondGround.WindGrass to GroundPalette(
        Color(0xFF32543B),
        Color(0xFF476C49),
        Color(0xFF5D8357),
        Color(0xFF182E1D),
        isWater = false,
        isSleep = false
    ),
    BcPondGround.SnowDusk to GroundPalette(
        Color(0xFF3B4D6A),
        Color(0xFF4F6484),
        Color(0xFF62789A),
        Color(0xFF23304A),
        isWater = false,
        isSleep = true
    ),
    BcPondGround.NightPond to GroundPalette(
        Color(0xFF0E1A2A),
        Color(0xFF15273B),
        Color(0xFF1F384E),
        Color(0xFF070F1A),
        isWater = true,
        isSleep = true
    )
)

internal fun pondHitAt(normX: Float, normY: Float, spotIndex: Int): PondHit {
    if (normX < 0f || normY < 0f) return PondHit.None
    val spot = SAFE_SPOTS[((spotIndex % SAFE_SPOTS.size) + SAFE_SPOTS.size) % SAFE_SPOTS.size]
    val duckDist = hypot((normX - spot.duck.x).toDouble(), ((normY - spot.duck.y) * 2f).toDouble())
    val frogDist = hypot((normX - spot.frog.x).toDouble(), ((normY - spot.frog.y) * 2f).toDouble())
    return when {
        duckDist <= 0.14 -> PondHit.Duck
        frogDist <= 0.11 -> PondHit.Frog
        else -> PondHit.None
    }
}

internal fun DrawScope.drawPond(
    frame: PondFrame,
    sprites: PondSprites,
    rightVeil: Boolean = true,
    snowShelf: Rect = Rect.Zero
) {
    val palette = PALETTES.getValue(frame.ground)
    val spot = SAFE_SPOTS[((frame.spotIndex % SAFE_SPOTS.size) + SAFE_SPOTS.size) % SAFE_SPOTS.size]
    drawRect(Brush.verticalGradient(listOf(palette.top, palette.mid, palette.bottom)))
    val t = frame.seconds
    drawPondAmbientLight(t, frame.ground, frame.moment)
    drawSoftLightGlints(t, frame.ground)

    val waterScale = if (palette.isWater) 1f else 0f
    val bobAmp = when {
        palette.isSleep -> 0f
        palette.isWater -> 1f
        else -> 0.38f
    }
    val duckX = size.width * spot.duck.x + sin(t * 0.45f) * 8f * waterScale
    val duckCenter = Offset(duckX, size.height * spot.duck.y + sin(t * 1.15f) * 9f * bobAmp)
    val frogCenter = Offset(size.width * spot.frog.x, size.height * spot.frog.y + cos(t * 1.25f + 1f) * 7f * bobAmp)

    val duck = duckPoseAt(frame, spot.duck.deg, palette.isSleep, sprites)
    val frog = frogPoseAt(frame, spot.frog.deg, palette.isSleep, sprites)
    val actors = PondActors(duckCenter, frogCenter, duck, frog)
    val momentDx = when (frame.moment) {
        BcMoment.Morning -> 0.07f
        BcMoment.Day -> 0.02f
        BcMoment.Evening -> -0.07f
    }
    val shadow = ShadowStyle(
        color = palette.shadow,
        dxFactor = if (palette.isWater) momentDx else momentDx * 0.7f - 0.04f,
        dyFactor = if (palette.isWater) 0.44f else 0.07f,
        submerged = palette.isWater
    )

    drawPondAtmosphere(frame, palette, actors)
    drawSprite(SpriteDraw(frog.bitmap, frogCenter, size.width * 0.180f, frog.motion, shadow))
    drawSprite(SpriteDraw(duck.bitmap, duckCenter, size.width * 0.275f, duck.motion, shadow))
    drawPondWeather(t, frame.ground, snowShelf)
    drawPondVeils(rightVeil)
}

private fun DrawScope.drawPondAtmosphere(frame: PondFrame, palette: GroundPalette, actors: PondActors) {
    val w = size.width
    when {
        palette.isWater -> {
            val targets = listOf(
                RippleTarget(actors.duckCenter, w * 0.145f, actors.duck.motion.deg, 0f),
                RippleTarget(actors.frogCenter, w * 0.095f, actors.frog.motion.deg, 1.7f)
            )
            drawFloatingWaterRipples(frame.seconds, frame.ground, targets, actors.duck.splashProgress)
        }

        frame.ground == BcPondGround.SnowDusk -> {
            drawSnowFootprints(actors.duckCenter, actors.duck.motion.deg, actors.frogCenter, actors.frog.motion.deg)
        }

        else -> drawMeadowDetails(frame.seconds, wind = frame.ground == BcPondGround.WindGrass)
    }
}

private fun DrawScope.drawPondVeils(rightVeil: Boolean) {
    val topH = 200.dp.toPx().coerceAtMost(size.height)
    drawRect(
        brush = Brush.verticalGradient(
            0f to BcColors.nightTop.copy(alpha = 0.62f),
            0.68f to BcColors.nightTop.copy(alpha = 0.26f),
            1f to BcColors.nightTop.copy(alpha = 0f),
            endY = topH
        ),
        size = size.copy(height = topH)
    )
    if (!rightVeil) return
    val rightW = 150.dp.toPx().coerceAtMost(size.width)
    val startX = size.width - rightW
    drawRect(
        brush = Brush.horizontalGradient(
            0f to BcColors.nightTop.copy(alpha = 0f),
            0.40f to BcColors.nightTop.copy(alpha = 0.14f),
            0.75f to BcColors.nightTop.copy(alpha = 0.30f),
            1f to BcColors.nightTop.copy(alpha = 0.42f),
            startX = startX,
            endX = size.width
        ),
        topLeft = Offset(startX, 0f),
        size = size.copy(width = rightW)
    )
}

private fun DrawScope.drawSprite(spec: SpriteDraw) {
    val box = spec.sizePx.roundToInt().coerceAtLeast(1)
    val half = box / 2
    drawSoftShadow(spec, box, half)
    withTransform({
        translate(spec.center.x, spec.center.y - spec.motion.liftPx)
        rotate(degrees = spec.motion.deg, pivot = Offset.Zero)
        scale(spec.motion.scaleX, spec.motion.scaleY, pivot = Offset.Zero)
    }) {
        drawImage(
            image = spec.bitmap,
            dstOffset = IntOffset(-half, -half),
            dstSize = IntSize(box, box),
            filterQuality = FilterQuality.High
        )
    }
}

private fun DrawScope.drawSoftShadow(spec: SpriteDraw, box: Int, half: Int) {
    val shadow = spec.shadow
    val liftNorm = (spec.motion.liftPx / spec.sizePx.coerceAtLeast(1f)).coerceIn(0f, 0.25f)
    val shadowCenter = Offset(
        spec.center.x + spec.sizePx * shadow.dxFactor + spec.motion.liftPx * 0.35f,
        spec.center.y + spec.sizePx * shadow.dyFactor + spec.motion.liftPx * 0.55f
    )
    if (shadow.submerged) {
        val coreR = spec.sizePx * 0.42f
        drawCircle(
            brush = Brush.radialGradient(
                0f to shadow.color.copy(alpha = 0.20f),
                0.65f to shadow.color.copy(alpha = 0.09f),
                1f to Color.Transparent,
                center = shadowCenter,
                radius = coreR
            ),
            radius = coreR,
            center = shadowCenter
        )
    }
    val passes = if (shadow.submerged) {
        listOf(0.94f to 0.14f, 1.03f to 0.10f, 1.11f to 0.06f)
    } else {
        listOf(1.00f to 0.18f, 1.06f to 0.09f)
    }
    val liftFade = (1f - liftNorm * 2.2f).coerceIn(0.45f, 1f)
    passes.forEach { (spread, baseAlpha) ->
        val filter = ColorFilter.tint(shadow.color.copy(alpha = baseAlpha * liftFade), BlendMode.SrcIn)
        val scaleAdj = spread * (1f - liftNorm * 0.4f)
        withTransform({
            translate(shadowCenter.x, shadowCenter.y)
            rotate(degrees = spec.motion.deg, pivot = Offset.Zero)
            scale(spec.motion.scaleX * scaleAdj, spec.motion.scaleY * scaleAdj, pivot = Offset.Zero)
        }) {
            drawImage(
                spec.bitmap,
                dstOffset = IntOffset(-half, -half),
                dstSize = IntSize(box, box),
                colorFilter = filter
            )
        }
    }
}

private fun DrawScope.duckPoseAt(
    frame: PondFrame,
    baseDeg: Float,
    isSleep: Boolean,
    sprites: PondSprites
): CompanionPose {
    val t = frame.seconds
    val tapAge = t - frame.duckTapAt
    val cyclePos = ((t % 6.0f) + 6.0f) % 6.0f
    val paddleProgress = when {
        tapAge in 0f..0.95f -> tapAge / 0.95f
        cyclePos in 1.35f..2.15f -> (cyclePos - 1.35f) / 0.80f
        cyclePos in 4.35f..5.15f -> (cyclePos - 4.35f) / 0.80f
        else -> -1f
    }
    val windLean = if (frame.ground == BcPondGround.WindGrass) sin(t * 2.4f) * 2.6f else 0f
    val baseRot = baseDeg + sin(t * 0.8f) * 3.5f + windLean
    return when {
        isSleep -> {
            val breath = sin(t * 1.55f)
            CompanionPose(
                sprites.duckSleep,
                SpriteMotion(baseDeg, scaleX = 1f + breath * 0.018f, scaleY = 1f - breath * 0.014f)
            )
        }

        paddleProgress >= 0f -> {
            val motion = when {
                paddleProgress < 0.16f -> {
                    val s = sin(paddleProgress / 0.16f * PI).toFloat()
                    SpriteMotion(baseRot - s * 3.5f, 1f - s * 0.025f, 1f + s * 0.025f)
                }

                paddleProgress < 0.82f -> {
                    val p = (paddleProgress - 0.16f) / 0.66f
                    val imp = sin(p * PI).toFloat()
                    val wig = sin(p * 2.0 * PI).toFloat() * 5.8f
                    SpriteMotion(baseRot + wig, 1f + imp * 0.055f, 1f - imp * 0.044f)
                }

                else -> {
                    val s = sin((paddleProgress - 0.82f) / 0.18f * PI).toFloat()
                    SpriteMotion(baseRot, 1f - s * 0.018f, 1f + s * 0.016f)
                }
            }
            CompanionPose(sprites.duckPaddle, motion, splashProgress = paddleProgress)
        }

        else -> {
            val breath = sin(t * 1.85f)
            val bitmap = if (cyclePos in 2.8f..3.6f) sprites.duckAwake else sprites.duckIdle
            CompanionPose(bitmap, SpriteMotion(baseRot, 1f + breath * 0.015f, 1f - breath * 0.012f))
        }
    }
}

private fun DrawScope.frogPoseAt(
    frame: PondFrame,
    baseDeg: Float,
    isSleep: Boolean,
    sprites: PondSprites
): CompanionPose {
    val t = frame.seconds
    val tapAge = t - frame.frogTapAt
    val cyclePos = ((t % 7.0f) + 7.0f) % 7.0f
    val waveProgress = when {
        tapAge in 0f..0.90f -> tapAge / 0.90f
        cyclePos in 3.60f..4.50f -> (cyclePos - 3.60f) / 0.90f
        else -> -1f
    }
    val windLean = if (frame.ground == BcPondGround.WindGrass) sin(t * 2.4f + 0.5f) * 2.2f else 0f
    val baseRot = baseDeg + cos(t * 0.7f) * 2.5f + windLean
    return when {
        isSleep -> {
            val breath = sin(t * 1.45f + 0.9f)
            CompanionPose(
                sprites.frogSleep,
                SpriteMotion(baseDeg, scaleX = 1f + breath * 0.018f, scaleY = 1f - breath * 0.014f)
            )
        }

        waveProgress >= 0f -> {
            val motion = when {
                waveProgress < 0.18f -> {
                    val s = sin(waveProgress / 0.18f * PI).toFloat()
                    SpriteMotion(baseRot - s * 3f, 1f + s * 0.065f, 1f - s * 0.075f, -s * size.width * 0.004f)
                }

                waveProgress < 0.78f -> {
                    val p = (waveProgress - 0.18f) / 0.60f
                    val arc = 4f * p * (1f - p)
                    val tilt = sin(p * PI).toFloat() * 6f
                    SpriteMotion(baseRot + tilt, 1f - arc * 0.045f, 1f + arc * 0.072f, arc * size.width * 0.028f)
                }

                else -> {
                    val s = sin((waveProgress - 0.78f) / 0.22f * PI).toFloat()
                    SpriteMotion(baseRot, 1f + s * 0.055f, 1f - s * 0.055f)
                }
            }
            CompanionPose(sprites.frogWave, motion)
        }

        else -> {
            val breath = sin(t * 2.1f + 0.6f)
            val blinking = cyclePos in 2.00f..2.28f || cyclePos in 5.50f..5.72f
            val bitmap = if (blinking) sprites.frogBlink else sprites.frogIdle
            CompanionPose(bitmap, SpriteMotion(baseRot, 1f + breath * 0.014f, 1f - breath * 0.012f))
        }
    }
}
