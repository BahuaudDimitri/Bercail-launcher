@file:Suppress("MagicNumber") // Gradient stops, safe-zone layouts, and Disney "on twos" frame timing constants.

package io.github.bahuauddimitri.bercail.core.designsystem.brume

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcMoment
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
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
    val frogSleep: ImageBitmap,
    val lilyPad: ImageBitmap,
    val lotusPad: ImageBitmap,
    val daisies: ImageBitmap,
    val snowStone: ImageBitmap
)

private data class SpotPose(val x: Float, val y: Float, val deg: Float)

private data class PondSpotLayout(val duck: SpotPose, val frog: SpotPose, val prop: SpotPose)

private data class SpriteMotion(val deg: Float, val scaleX: Float, val scaleY: Float, val liftPx: Float = 0f)

private data class ShadowStyle(val color: Color, val dxFactor: Float, val dyFactor: Float)

private data class CompanionPose(val bitmap: ImageBitmap, val motion: SpriteMotion, val splashProgress: Float = -1f)

private data class GroundPalette(
    val top: Color,
    val mid: Color,
    val bottom: Color,
    val shadow: Color,
    val isWater: Boolean,
    val isNight: Boolean,
    val isSleep: Boolean
)

private val SAFE_SPOTS = listOf(
    PondSpotLayout(SpotPose(0.44f, 0.47f, -10f), SpotPose(0.25f, 0.56f, 12f), SpotPose(0.61f, 0.36f, 18f)),
    PondSpotLayout(SpotPose(0.30f, 0.42f, 14f), SpotPose(0.53f, 0.52f, -14f), SpotPose(0.62f, 0.63f, -22f)),
    PondSpotLayout(SpotPose(0.50f, 0.60f, -18f), SpotPose(0.30f, 0.48f, 8f), SpotPose(0.23f, 0.66f, 26f)),
    PondSpotLayout(SpotPose(0.38f, 0.36f, 6f), SpotPose(0.58f, 0.43f, -12f), SpotPose(0.27f, 0.57f, -8f)),
    PondSpotLayout(SpotPose(0.27f, 0.58f, 20f), SpotPose(0.48f, 0.65f, -6f), SpotPose(0.57f, 0.39f, 15f)),
    PondSpotLayout(SpotPose(0.55f, 0.44f, -8f), SpotPose(0.36f, 0.38f, 16f), SpotPose(0.30f, 0.61f, -16f))
)

private val PALETTES = mapOf(
    BcPondGround.WaterDay to GroundPalette(
        Color(0xFF1B4D46),
        Color(0xFF29695B),
        Color(0xFF3A816B),
        Color(0xFF0D2925),
        isWater = true,
        isNight = false,
        isSleep = false
    ),
    BcPondGround.GrassClear to GroundPalette(
        Color(0xFF27492E),
        Color(0xFF37643C),
        Color(0xFF4B7B4A),
        Color(0xFF152B19),
        isWater = false,
        isNight = false,
        isSleep = false
    ),
    BcPondGround.RainWater to GroundPalette(
        Color(0xFF1A2B36),
        Color(0xFF253D4B),
        Color(0xFF31505F),
        Color(0xFF0D171F),
        isWater = true,
        isNight = false,
        isSleep = false
    ),
    BcPondGround.WindGrass to GroundPalette(
        Color(0xFF29402E),
        Color(0xFF3B593B),
        Color(0xFF4F6F49),
        Color(0xFF162418),
        isWater = false,
        isNight = false,
        isSleep = false
    ),
    BcPondGround.SnowDusk to GroundPalette(
        Color(0xFF1D2538),
        Color(0xFF2B374F),
        Color(0xFF41526C),
        Color(0xFF101624),
        isWater = false,
        isNight = false,
        isSleep = true
    ),
    BcPondGround.NightPond to GroundPalette(
        Color(0xFF0C1220),
        Color(0xFF111C2D),
        Color(0xFF172738),
        Color(0xFF060A12),
        isWater = true,
        isNight = true,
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

internal fun DrawScope.drawPond(frame: PondFrame, sprites: PondSprites, rightVeil: Boolean = true) {
    val palette = PALETTES.getValue(frame.ground)
    val spot = SAFE_SPOTS[((frame.spotIndex % SAFE_SPOTS.size) + SAFE_SPOTS.size) % SAFE_SPOTS.size]
    drawRect(Brush.verticalGradient(listOf(palette.top, palette.mid, palette.bottom)))
    drawMomentWash(frame.ground, frame.moment)

    val t = frame.seconds
    val duckX = size.width * spot.duck.x + if (palette.isWater) sin(t * 0.45f) * 8f else 0f
    val duckBob = if (palette.isSleep) 0f else sin(t * 1.15f) * if (palette.isWater) 9f else 3.5f
    val duckCenter = Offset(duckX, size.height * spot.duck.y + duckBob)
    val frogBob = if (palette.isSleep) 0f else cos(t * 1.25f + 1f) * if (palette.isWater) 7f else 2.5f
    val frogCenter = Offset(size.width * spot.frog.x, size.height * spot.frog.y + frogBob)

    val duck = duckPoseAt(frame, spot.duck.deg, palette.isSleep, sprites)
    val frog = frogPoseAt(frame, spot.frog.deg, palette.isSleep, sprites)
    val shadow = when (frame.moment) {
        BcMoment.Morning -> ShadowStyle(palette.shadow, dxFactor = 0.09f, dyFactor = 0.13f)
        BcMoment.Day -> ShadowStyle(palette.shadow, dxFactor = 0.03f, dyFactor = 0.10f)
        BcMoment.Evening -> ShadowStyle(palette.shadow, dxFactor = -0.08f, dyFactor = 0.14f)
    }

    if (palette.isWater) {
        drawWaterEffects(t, palette.isNight, duckCenter, frogCenter, duck.splashProgress)
    } else {
        drawDappledShadows(t, wind = frame.ground == BcPondGround.WindGrass, palette.shadow)
    }
    drawPondProps(t, frame.ground, spot, frogCenter, shadow, sprites)
    drawSpriteWithShadow(frog.bitmap, frogCenter, size.width * 0.185f, frog.motion, shadow)
    drawSpriteWithShadow(duck.bitmap, duckCenter, size.width * 0.275f, duck.motion, shadow)
    drawPondWeather(t, frame.ground)
    drawTopVeil()
    if (rightVeil) drawRightVeil()
}

private fun DrawScope.drawMomentWash(ground: BcPondGround, moment: BcMoment) {
    if (ground == BcPondGround.NightPond) return
    val muted = ground == BcPondGround.RainWater || ground == BcPondGround.SnowDusk
    val (tint, alpha, cx) = when (moment) {
        BcMoment.Morning -> Triple(Color(0xFFFFC99B), if (muted) 0.04f else 0.12f, 0.18f)
        BcMoment.Day -> Triple(Color(0xFFD8F7EA), if (muted) 0.03f else 0.08f, 0.50f)
        BcMoment.Evening -> Triple(Color(0xFFD3B4FF), if (muted) 0.05f else 0.12f, 0.78f)
    }
    val center = Offset(size.width * cx, size.height * 0.16f)
    val radius = size.width * 0.95f
    drawCircle(
        brush = Brush.radialGradient(listOf(tint.copy(alpha = alpha), Color.Transparent), center, radius),
        radius = radius,
        center = center
    )
}

private fun DrawScope.drawWaterEffects(
    t: Float,
    isNight: Boolean,
    duckCenter: Offset,
    frogCenter: Offset,
    splashProgress: Float
) {
    val causticColor = if (isNight) Color(0xFF91C8FF).copy(alpha = 0.04f) else Color(0xFFD7F8E1).copy(alpha = 0.10f)
    repeat(6) { i ->
        val cx = ((0.18f + i * 0.17f + sin(t * 0.16f + i) * 0.04f) % 1f) * size.width
        val cy = (0.16f + ((i * 0.14f) % 0.72f) + cos(t * 0.12f + i * 1.7f) * 0.025f) * size.height
        val w = size.width * (0.18f + (i % 3) * 0.05f)
        val h = size.height * 0.022f
        drawOval(causticColor, topLeft = Offset(cx - w / 2f, cy - h / 2f), size = Size(w, h))
    }
    val rippleStroke = Stroke(width = 3f)
    listOf(duckCenter to size.width * 0.13f, frogCenter to size.width * 0.09f).forEachIndexed { idx, (pt, baseR) ->
        repeat(2) { ring ->
            val p = ((t * 0.32f + idx * 1.8f + ring * 0.5f) % 1f + 1f) % 1f
            val rad = baseR * (0.85f + p * 0.55f)
            val alpha = (1f - p) * if (isNight) 0.16f else 0.28f
            drawOval(
                color = Color(0xFFD7F5F0).copy(alpha = alpha),
                topLeft = Offset(pt.x - rad, pt.y + 8f - rad * 0.86f),
                size = Size(rad * 2f, rad * 1.72f),
                style = rippleStroke
            )
        }
    }
    if (splashProgress in 0f..1f) {
        val rad = size.width * (0.12f + splashProgress * 0.14f)
        val alpha = (1f - splashProgress) * if (isNight) 0.28f else 0.45f
        drawOval(
            color = Color(0xFFE4FFF9).copy(alpha = alpha),
            topLeft = Offset(duckCenter.x - rad, duckCenter.y + 10f - rad * 0.85f),
            size = Size(rad * 2f, rad * 1.70f),
            style = Stroke(width = 3.6f)
        )
    }
}

private fun DrawScope.drawDappledShadows(t: Float, wind: Boolean, shadowColor: Color) {
    val speed = if (wind) 0.42f else 0.11f
    val reach = if (wind) 0.08f else 0.025f
    val w = size.width * 0.56f
    val h = size.height * 0.19f
    repeat(5) { i ->
        val cx = (((0.12f + i * 0.22f + sin(t * speed + i * 1.4f) * reach) % 1.2f) - 0.1f) * size.width
        val cy = (0.14f + i * 0.16f + cos(t * speed * 0.7f + i) * 0.02f) * size.height
        withTransform({ rotate(degrees = 16f, pivot = Offset(cx, cy)) }) {
            drawOval(shadowColor.copy(alpha = 0.16f), Offset(cx - w / 2f, cy - h / 2f), Size(w, h))
        }
    }
}

private fun DrawScope.drawPondWeather(seconds: Float, ground: BcPondGround) {
    when (ground) {
        BcPondGround.RainWater -> {
            drawRain(seconds)
            val stroke = Stroke(width = 2.4f)
            repeat(10) { i ->
                val p = ((seconds * 0.8f + i * 0.37f) % 1f + 1f) % 1f
                val rx = (((i * 19 + 11) % 86 + 7) / 100f) * size.width
                val ry = (((i * 23 + 27) % 62 + 22) / 100f) * size.height
                val rad = 10f + p * 38f
                drawOval(
                    color = Color(0xFFD7EBFF).copy(alpha = (1f - p) * 0.30f),
                    topLeft = Offset(rx - rad, ry - rad * 0.72f),
                    size = Size(rad * 2f, rad * 1.44f),
                    style = stroke
                )
            }
        }

        BcPondGround.WindGrass -> drawGusts(seconds)

        BcPondGround.SnowDusk -> drawSnow(seconds)

        BcPondGround.NightPond -> {
            drawStars(seconds)
            repeat(11) { i ->
                val phase = i * 1.35f
                val glow = 0.25f + 0.75f * max(0f, sin(seconds * 1.3f + phase))
                val fx = (0.14f + ((i * 67) % 64) / 100f + sin(seconds * 0.35f + phase) * 0.025f) * size.width
                val fy = (0.26f + ((i * 43) % 48) / 100f + cos(seconds * 0.28f + phase) * 0.02f) * size.height
                val center = Offset(fx, fy)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0xFFF7E894).copy(alpha = 0.85f * glow), Color.Transparent),
                        center = center,
                        radius = 26f
                    ),
                    radius = 26f,
                    center = center
                )
            }
        }

        BcPondGround.WaterDay, BcPondGround.GrassClear -> Unit
    }
}

private fun DrawScope.drawPondProps(
    t: Float,
    ground: BcPondGround,
    spot: PondSpotLayout,
    frogCenter: Offset,
    shadow: ShadowStyle,
    sprites: PondSprites
) {
    val palette = PALETTES.getValue(ground)
    val propBitmap = when {
        ground == BcPondGround.SnowDusk -> sprites.snowStone
        palette.isWater -> sprites.lotusPad
        else -> sprites.daisies
    }
    val sway = if (ground == BcPondGround.WindGrass) sin(t * 2.2f) * 3f else 0f
    val propMotion = SpriteMotion(deg = spot.prop.deg + sway, scaleX = 1f, scaleY = 1f)
    drawSpriteWithShadow(
        propBitmap,
        Offset(size.width * spot.prop.x, size.height * spot.prop.y),
        size.width * 0.18f,
        propMotion,
        shadow
    )
    if (palette.isWater) {
        val padMotion = SpriteMotion(deg = spot.frog.deg * 0.5f, scaleX = 1f, scaleY = 1f)
        drawSpriteWithShadow(
            sprites.lilyPad,
            Offset(frogCenter.x, frogCenter.y + size.width * 0.015f),
            size.width * 0.21f,
            padMotion,
            shadow
        )
    }
}

private fun DrawScope.drawSpriteWithShadow(
    bitmap: ImageBitmap,
    center: Offset,
    sizePx: Float,
    motion: SpriteMotion,
    shadow: ShadowStyle
) {
    val box = sizePx.roundToInt().coerceAtLeast(1)
    val half = box / 2
    val liftNorm = (motion.liftPx / sizePx.coerceAtLeast(1f)).coerceIn(0f, 0.25f)
    val shadowAlpha = (0.28f - liftNorm * 1.1f).coerceAtLeast(0.14f)
    val shadowFilter = ColorFilter.tint(shadow.color.copy(alpha = shadowAlpha), BlendMode.SrcIn)
    val shadowCenter = Offset(
        center.x + sizePx * shadow.dxFactor + motion.liftPx * 0.35f,
        center.y + sizePx * shadow.dyFactor + motion.liftPx * 0.55f
    )
    withTransform({
        translate(shadowCenter.x, shadowCenter.y)
        rotate(degrees = motion.deg, pivot = Offset.Zero)
        scale(motion.scaleX * (1f - liftNorm * 0.4f), motion.scaleY * (1f - liftNorm * 0.4f), pivot = Offset.Zero)
    }) {
        drawImage(bitmap, dstOffset = IntOffset(-half, -half), dstSize = IntSize(box, box), colorFilter = shadowFilter)
    }
    withTransform({
        translate(center.x, center.y - motion.liftPx)
        rotate(degrees = motion.deg, pivot = Offset.Zero)
        scale(motion.scaleX, motion.scaleY, pivot = Offset.Zero)
    }) {
        drawImage(
            image = bitmap,
            dstOffset = IntOffset(-half, -half),
            dstSize = IntSize(box, box),
            filterQuality = FilterQuality.High
        )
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
    val baseRot = baseDeg + sin(t * 0.8f) * 3.5f
    return when {
        isSleep -> {
            val breath = sin(t * 1.55f)
            CompanionPose(
                sprites.duckSleep,
                SpriteMotion(baseDeg, scaleX = 1f + breath * 0.018f, scaleY = 1f - breath * 0.014f)
            )
        }

        paddleProgress >= 0f -> {
            val impulse = sin(paddleProgress * PI).toFloat()
            val wiggle = sin(paddleProgress * 2.0 * PI).toFloat() * 4.5f
            CompanionPose(
                sprites.duckPaddle,
                SpriteMotion(baseRot + wiggle, 1f + impulse * 0.048f, 1f - impulse * 0.038f),
                splashProgress = paddleProgress
            )
        }

        else -> {
            val bitmap = if (cyclePos in 2.8f..3.6f) sprites.duckAwake else sprites.duckIdle
            CompanionPose(bitmap, SpriteMotion(baseRot, 1f, 1f))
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
    val baseRot = baseDeg + cos(t * 0.7f) * 2.5f
    return when {
        isSleep -> {
            val breath = sin(t * 1.45f + 0.9f)
            CompanionPose(
                sprites.frogSleep,
                SpriteMotion(baseDeg, scaleX = 1f + breath * 0.018f, scaleY = 1f - breath * 0.014f)
            )
        }

        waveProgress >= 0f -> {
            val hop = sin(waveProgress * PI).toFloat()
            val lift = hop * size.width * 0.022f
            CompanionPose(
                sprites.frogWave,
                SpriteMotion(baseRot, 1f - hop * 0.032f, 1f + hop * 0.046f, liftPx = lift)
            )
        }

        else -> {
            val blinking = cyclePos in 2.00f..2.28f || cyclePos in 5.50f..5.72f
            CompanionPose(if (blinking) sprites.frogBlink else sprites.frogIdle, SpriteMotion(baseRot, 1f, 1f))
        }
    }
}
