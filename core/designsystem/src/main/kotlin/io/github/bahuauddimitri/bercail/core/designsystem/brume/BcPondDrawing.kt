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
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

internal class PondSprites(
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
        Color(0xFF1B4D46), Color(0xFF29695B), Color(0xFF3A816B), Color(0xFF0D2925),
        isWater = true, isNight = false, isSleep = false
    ),
    BcPondGround.GrassClear to GroundPalette(
        Color(0xFF27492E), Color(0xFF37643C), Color(0xFF4B7B4A), Color(0xFF152B19),
        isWater = false, isNight = false, isSleep = false
    ),
    BcPondGround.RainWater to GroundPalette(
        Color(0xFF1A2B36), Color(0xFF253D4B), Color(0xFF31505F), Color(0xFF0D171F),
        isWater = true, isNight = false, isSleep = false
    ),
    BcPondGround.WindGrass to GroundPalette(
        Color(0xFF29402E), Color(0xFF3B593B), Color(0xFF4F6F49), Color(0xFF162418),
        isWater = false, isNight = false, isSleep = false
    ),
    BcPondGround.SnowDusk to GroundPalette(
        Color(0xFF1D2538), Color(0xFF2B374F), Color(0xFF41526C), Color(0xFF101624),
        isWater = false, isNight = false, isSleep = true
    ),
    BcPondGround.NightPond to GroundPalette(
        Color(0xFF0C1220), Color(0xFF111C2D), Color(0xFF172738), Color(0xFF060A12),
        isWater = true, isNight = true, isSleep = true
    )
)

internal fun DrawScope.drawPond(
    seconds: Float,
    ground: BcPondGround,
    spotIndex: Int,
    sprites: PondSprites,
    rightVeil: Boolean = true
) {
    val palette = PALETTES.getValue(ground)
    val spot = SAFE_SPOTS[((spotIndex % SAFE_SPOTS.size) + SAFE_SPOTS.size) % SAFE_SPOTS.size]
    drawRect(Brush.verticalGradient(listOf(palette.top, palette.mid, palette.bottom)))

    val duckX = size.width * spot.duck.x + if (palette.isWater) sin(seconds * 0.45f) * 8f else 0f
    val duckBob = if (palette.isSleep) 0f else sin(seconds * 1.15f) * if (palette.isWater) 9f else 3.5f
    val duckCenter = Offset(duckX, size.height * spot.duck.y + duckBob)
    val frogBob = if (palette.isSleep) 0f else cos(seconds * 1.25f + 1f) * if (palette.isWater) 7f else 2.5f
    val frogCenter = Offset(size.width * spot.frog.x, size.height * spot.frog.y + frogBob)

    drawGroundEffects(seconds, ground, palette, duckCenter, frogCenter)
    drawPondProps(seconds, ground, palette, spot, frogCenter, sprites)

    val duckDeg = spot.duck.deg + if (palette.isWater) sin(seconds * 0.8f) * 3.5f else 0f
    val frogDeg = spot.frog.deg + if (palette.isWater) cos(seconds * 0.7f) * 2.5f else 0f
    drawSpriteWithShadow(
        frogSpriteAt(seconds, palette.isSleep, sprites),
        frogCenter,
        size.width * 0.185f,
        frogDeg,
        palette.shadow
    )
    drawSpriteWithShadow(
        duckSpriteAt(seconds, palette.isSleep, sprites),
        duckCenter,
        size.width * 0.275f,
        duckDeg,
        palette.shadow
    )
    drawPondWeather(seconds, ground)
    drawTopVeil()
    if (rightVeil) drawRightVeil()
}

private fun DrawScope.drawPondWeather(seconds: Float, ground: BcPondGround) {
    when (ground) {
        BcPondGround.RainWater -> {
            drawRain(seconds)
            drawRainRipples(seconds)
        }
        BcPondGround.WindGrass -> drawGusts(seconds)
        BcPondGround.SnowDusk -> drawSnow(seconds)
        BcPondGround.NightPond -> {
            drawStars(seconds)
            drawNightFireflies(seconds)
        }
        BcPondGround.WaterDay, BcPondGround.GrassClear -> Unit
    }
}

private fun DrawScope.drawGroundEffects(
    t: Float,
    ground: BcPondGround,
    palette: GroundPalette,
    duckCenter: Offset,
    frogCenter: Offset
) {
    if (palette.isWater) {
        drawWaterCausticsAndRipples(t, palette.isNight, duckCenter, frogCenter)
    } else {
        drawDappledShadows(t, wind = ground == BcPondGround.WindGrass, palette.shadow)
    }
}

private fun DrawScope.drawWaterCausticsAndRipples(
    t: Float,
    isNight: Boolean,
    duckCenter: Offset,
    frogCenter: Offset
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

private fun DrawScope.drawNightFireflies(t: Float) {
    repeat(11) { i ->
        val phase = i * 1.35f
        val glow = 0.25f + 0.75f * max(0f, sin(t * 1.3f + phase))
        val fx = (0.14f + ((i * 67) % 64) / 100f + sin(t * 0.35f + phase) * 0.025f) * size.width
        val fy = (0.26f + ((i * 43) % 48) / 100f + cos(t * 0.28f + phase) * 0.02f) * size.height
        val radius = 26f
        val center = Offset(fx, fy)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFFF7E894).copy(alpha = 0.85f * glow), Color.Transparent),
                center = center,
                radius = radius
            ),
            radius = radius,
            center = center
        )
    }
}

private fun DrawScope.drawRainRipples(t: Float) {
    val stroke = Stroke(width = 2.4f)
    repeat(10) { i ->
        val p = ((t * 0.8f + i * 0.37f) % 1f + 1f) % 1f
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

private fun DrawScope.drawPondProps(
    t: Float,
    ground: BcPondGround,
    palette: GroundPalette,
    spot: PondSpotLayout,
    frogCenter: Offset,
    sprites: PondSprites
) {
    val propBitmap = when {
        ground == BcPondGround.SnowDusk -> sprites.snowStone
        palette.isWater -> sprites.lotusPad
        else -> sprites.daisies
    }
    val sway = if (ground == BcPondGround.WindGrass) sin(t * 2.2f) * 3f else 0f
    drawSpriteWithShadow(
        propBitmap,
        Offset(size.width * spot.prop.x, size.height * spot.prop.y),
        size.width * 0.18f,
        spot.prop.deg + sway,
        palette.shadow
    )
    if (palette.isWater) {
        drawSpriteWithShadow(
            sprites.lilyPad,
            Offset(frogCenter.x, frogCenter.y + size.width * 0.015f),
            size.width * 0.21f,
            spot.frog.deg * 0.5f,
            palette.shadow
        )
    }
}

private fun DrawScope.drawSpriteWithShadow(
    bitmap: ImageBitmap,
    center: Offset,
    sizePx: Float,
    degrees: Float,
    shadowColor: Color
) {
    val box = sizePx.roundToInt().coerceAtLeast(1)
    val half = box / 2
    val shadowFilter = ColorFilter.tint(shadowColor.copy(alpha = 0.28f), BlendMode.SrcIn)
    val shadowCenter = Offset(center.x + sizePx * 0.06f, center.y + sizePx * 0.12f)
    withTransform({
        translate(shadowCenter.x, shadowCenter.y)
        rotate(degrees = degrees, pivot = Offset.Zero)
    }) {
        drawImage(
            image = bitmap,
            dstOffset = IntOffset(-half, -half),
            dstSize = IntSize(box, box),
            colorFilter = shadowFilter,
            filterQuality = FilterQuality.Medium
        )
    }
    withTransform({
        translate(center.x, center.y)
        rotate(degrees = degrees, pivot = Offset.Zero)
    }) {
        drawImage(
            image = bitmap,
            dstOffset = IntOffset(-half, -half),
            dstSize = IntSize(box, box),
            filterQuality = FilterQuality.High
        )
    }
}

private fun duckSpriteAt(t: Float, isSleep: Boolean, sprites: PondSprites): ImageBitmap {
    if (isSleep) return sprites.duckSleep
    val step = ((t * 6f).toInt() % 36 + 36) % 36
    return when (step) {
        8, 9, 10, 26, 27, 28 -> sprites.duckPaddle
        in 17..21 -> sprites.duckAwake
        else -> sprites.duckIdle
    }
}

private fun frogSpriteAt(t: Float, isSleep: Boolean, sprites: PondSprites): ImageBitmap {
    if (isSleep) return sprites.frogSleep
    val step = ((t * 6f).toInt() % 42 + 42) % 42
    return when (step) {
        12, 13, 33 -> sprites.frogBlink
        in 22..27 -> sprites.frogWave
        else -> sprites.frogIdle
    }
}
