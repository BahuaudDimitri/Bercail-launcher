@file:Suppress("MagicNumber") // Gleamy atmosphere, caustics, fireflies, micro details and gouache grain glue.

package io.github.bahuauddimitri.bercail.core.designsystem.brume

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcMoment
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

internal fun DrawScope.drawGlowCircle(color: Color, alpha: Float, center: Offset, radius: Float) {
    drawCircle(
        brush = Brush.radialGradient(listOf(color.copy(alpha = alpha), Color.Transparent), center, radius),
        radius = radius,
        center = center
    )
}

internal fun DrawScope.drawGroundLifeOverlays(t: Float, biome: PondBiomeSpec, weather: BcWeather) {
    val w = size.width
    val h = size.height
    when {
        biome.isWater && weather != BcWeather.Rain -> drawWaterCaustics(t, biome)

        biome.isNight -> drawSparkleDots(t, Color(0xFFDAF0FF), 14, 0.10f, 0.74f)

        biome.isSnow -> drawSparkleDots(t, Color(0xFFF8FCFF), 14, 0.18f, 0.68f)

        else -> repeat(5) { i ->
            val kx = (0.16f + ((i * 23) % 68) / 100f + sin(t * 0.32f + i * 1.4f) * 0.045f) * w
            val ky = (0.20f + ((i * 31) % 58) / 100f + cos(t * 0.26f + i * 1.1f) * 0.025f) * h
            val rad = w * (0.18f + (i % 2) * 0.07f)
            val alpha = (0.08f + (i % 3) * 0.015f) * 0.65f
            withTransform({
                translate(kx, ky)
                rotate(-14f + sin(t * 0.22f + i) * 4.5f, Offset.Zero)
                scale(1f, 0.56f, Offset.Zero)
            }) {
                drawGlowCircle(biome.shadow, alpha, Offset.Zero, rad)
            }
        }
    }
}

private fun DrawScope.drawWaterCaustics(t: Float, biome: PondBiomeSpec) {
    val tint = when {
        biome.isNight -> Color(0xFF9BE0FF)
        biome.season == BiomeSeason.Dawn -> Color(0xFFFFF2E0)
        biome.season == BiomeSeason.Sunset -> Color(0xFFFFE2AC)
        biome.season == BiomeSeason.Twilight -> Color(0xFFEED4FF)
        biome.season == BiomeSeason.Sakura -> Color(0xFFFFE4EC)
        biome.season == BiomeSeason.Autumn -> Color(0xFFF6D6B2)
        else -> Color(0xFFE0FFF4)
    }
    val baseA = if (biome.isNight) 0.038f else 0.06f
    val w = size.width
    val h = size.height
    repeat(6) { i ->
        val cx = (0.18f + ((i * 37) % 64) / 100f + sin(t * 0.34f + i * 1.3f) * 0.04f) * w
        val cy = (0.24f + ((i * 49) % 54) / 100f + cos(t * 0.28f + i * 1.7f) * 0.024f) * h
        val rx = w * (0.12f + (i % 3) * 0.05f + sin(t * 0.72f + i) * 0.015f)
        val ry = rx * (0.34f + 0.09f * cos(t * 0.58f + i))
        val alpha = baseA * (0.52f + 0.48f * sin(t * 0.92f + i * 1.9f))
        withTransform({
            translate(cx, cy)
            rotate(sin(t * 0.22f + i) * 20f, Offset.Zero)
            scale(1f, ry / rx, Offset.Zero)
        }) {
            drawGlowCircle(tint, alpha, Offset.Zero, rx)
        }
    }
    val path = Path()
    repeat(3) { r ->
        val yBase = h * (0.28f + r * 0.22f)
        val drift = sin(t * 0.55f + r * 1.5f) * 12f
        val rAlpha = if (biome.isNight) 0.036f else 0.055f + (r % 2) * 0.028f
        path.reset()
        path.moveTo(-10f, yBase + drift * 0.4f)
        path.cubicTo(w * 0.30f, yBase - 22f + drift, w * 0.70f, yBase + 24f - drift, w + 10f, yBase - 6f + drift * 0.5f)
        drawPath(
            path,
            Brush.horizontalGradient(listOf(Color.Transparent, tint.copy(alpha = rAlpha), Color.Transparent)),
            style = Stroke((1.9f + (r % 2) * 0.9f) * (w / 340f), cap = StrokeCap.Round)
        )
    }
}

private data class MicroPalette(val shadow: Color, val petal: Color, val speck: Color, val weather: BcWeather)

private fun microColorsFor(season: BiomeSeason): Pair<Color, Color> {
    val petal = when (season) {
        BiomeSeason.Sakura -> Color(0xFFFFCCDC)
        BiomeSeason.Sunset -> Color(0xFFFFDEA8)
        BiomeSeason.Twilight -> Color(0xFFFFE2D6)
        BiomeSeason.Dawn -> Color(0xFFFFF4E8)
        BiomeSeason.Autumn -> Color(0xFFF4AE68)
        BiomeSeason.Night -> Color(0xFFC4E2FC)
        else -> Color(0xFFFFF8DA)
    }
    val speck = when (season) {
        BiomeSeason.Sakura -> Color(0xFFFAD2E0)
        BiomeSeason.Autumn -> Color(0xFFE2B868)
        else -> Color(0xFFE0F4A8)
    }
    return petal to speck
}

internal fun DrawScope.drawMicroDetails(
    t: Float,
    details: List<MicroDetail>,
    biome: PondBiomeSpec,
    weather: BcWeather
) {
    if (details.isEmpty()) return
    val unit = min(size.width, size.height) / 360f
    val (petal, speck) = microColorsFor(biome.season)
    val palette = MicroPalette(biome.shadow, petal, speck, weather)
    details.forEach { m ->
        val px = m.x * size.width + if (biome.isWater) sin(t * 0.65f + m.phase) * 1.8f * unit else 0f
        val py = m.y * size.height + if (biome.isWater) cos(t * 0.52f + m.phase) * 1.2f * unit else 0f
        val sway = if (biome.isWater) sin(t * 0.4f + m.phase) * 8f else 0f
        withTransform({
            translate(px, py)
            rotate(m.rotRad * (180f / PI.toFloat()) + sway, Offset.Zero)
        }) {
            drawOneMicroDetail(t, m, m.r * unit, palette)
        }
    }
}

private fun DrawScope.drawOneMicroDetail(t: Float, m: MicroDetail, r: Float, palette: MicroPalette) {
    when (m.kind) {
        MicroKind.Petal -> drawOval(
            palette.petal.copy(alpha = m.alpha),
            Offset(-r * 1.5f, -r * 0.85f),
            Size(r * 3f, r * 1.7f)
        )

        MicroKind.Bud -> drawCircle(Color(0xFFE2FCF6).copy(alpha = m.alpha * 0.85f), r * 0.85f, Offset.Zero)

        MicroKind.Pebble -> drawOval(
            palette.shadow.copy(alpha = m.alpha * 0.34f),
            Offset(-r * 1.3f, -r * 0.9f),
            Size(r * 2.6f, r * 1.8f)
        )

        MicroKind.Crystal -> {
            val tw = 0.55f + 0.45f * sin(t * 1.8f + m.phase)
            drawCircle(Color(0xFFF6FAFF).copy(alpha = m.alpha * tw), r * 0.9f, Offset.Zero)
        }

        MicroKind.Speck -> drawOval(
            palette.speck.copy(alpha = m.alpha * if (palette.weather == BcWeather.Rain) 0.6f else 0.85f),
            Offset(-r * 1.15f, -r * 0.75f),
            Size(r * 2.3f, r * 1.5f)
        )
    }
}

internal fun DrawScope.drawPondAtmosphereGlue(
    frame: PondFrame,
    biome: PondBiomeSpec,
    composition: PondComposition,
    grain: ImageBitmap
) {
    val unit = min(size.width, size.height) / 360f
    val t = frame.seconds
    if (biome.isNight) {
        drawGlowCircle(Color(0xFFACD4FF), 0.16f, Offset(size.width * 0.78f, size.height * 0.14f), size.width * 0.9f)
        drawSparkleDots(t, Color(0xFFF6F8FF), 38, 0.06f, 0.58f)
        if (!biome.isWater) {
            val midGlow = Offset(size.width * 0.50f, size.height * 0.40f)
            drawGlowCircle(Color(0xFFB0E0FF), 0.14f, midGlow, size.width * 0.62f)
            composition.mid.forEach { m ->
                if (m.key == PondPropKey.MidBlossomA || m.key == PondPropKey.MidBlossomB) {
                    val pt = Offset(m.cx * size.width, m.cy * size.height)
                    drawGlowCircle(Color(0xFFBEECFF), 0.20f, pt, size.width * 0.085f)
                }
            }
        }
        drawFireflies(t, if (!biome.isWater) 18 else 10, unit, 0.50f)
    } else {
        drawSeasonGlowGlue(t, biome, frame.moment, frame.weather, unit)
    }
    drawImage(
        image = grain,
        dstOffset = IntOffset.Zero,
        dstSize = IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1)),
        alpha = 0.055f,
        blendMode = BlendMode.Softlight
    )
}

private fun DrawScope.drawSeasonGlowGlue(
    t: Float,
    biome: PondBiomeSpec,
    moment: BcMoment,
    weather: BcWeather,
    unit: Float
) {
    val w = size.width
    val h = size.height
    val (tint, cx, alpha) = when (moment) {
        BcMoment.Morning -> Triple(Color(0xFFFFDE9E), 0.18f, 0.17f)
        BcMoment.Day -> Triple(Color(0xFFFFFCE0), 0.52f, 0.11f)
        BcMoment.Evening -> Triple(Color(0xFFDEB2FF), 0.80f, 0.16f)
    }
    if (weather != BcWeather.Rain && weather != BcWeather.Snow) {
        drawGlowCircle(tint, alpha, Offset(w * cx, h * 0.10f), w * 0.96f)
    }
    when (biome.season) {
        BiomeSeason.Dawn -> {
            val rx = w * 0.52f
            val ryRatio = (h * 0.07f) / rx
            repeat(3) { i ->
                val mx = w * (0.5f + sin(t * 0.16f + i * 1.8f) * 0.16f)
                val my = h * (0.26f + i * 0.24f)
                withTransform({
                    translate(mx, my)
                    scale(1f, ryRatio, Offset.Zero)
                }) {
                    drawGlowCircle(Color(0xFFFFF6EC), 0.14f, Offset.Zero, rx)
                }
            }
            drawSparkleDots(t, Color(0xFFFFF6E0), 12, 0.14f, 0.68f)
        }

        BiomeSeason.Sunset -> {
            drawGlowCircle(Color(0xFFFFD698), 0.22f, Offset(w * 0.54f, h * 0.34f), w * 0.72f)
            drawSparkleDots(t, Color(0xFFFFF2CC), 14, 0.18f, 0.72f)
        }

        BiomeSeason.Twilight -> {
            drawGlowCircle(Color(0xFFFFC6B2), 0.18f, Offset(w * 0.62f, h * 0.28f), w * 0.64f)
            drawSparkleDots(t, Color(0xFFF8F0FF), 18, 0.06f, 0.48f)
            drawFireflies(t, 6, unit, 0.42f)
        }

        else -> Unit
    }
    val sun = sunVectorFor(biome, moment)
    val start = Offset(if (sun.dx >= 0f) 0f else w, 0f)
    val end = Offset(if (sun.dx >= 0f) w else 0f, h)
    val stops = arrayOf(
        0f to tint.copy(alpha = 0.15f),
        0.55f to Color.Transparent,
        1f to biome.shadow.copy(alpha = 0.16f)
    )
    drawRect(Brush.linearGradient(*stops, start = start, end = end), blendMode = BlendMode.Softlight)
}

private fun DrawScope.drawSparkleDots(t: Float, color: Color, count: Int, yStart: Float, ySpan: Float) {
    val unit = min(size.width, size.height) / 360f
    repeat(count) { i ->
        val sx = (0.08f + hash01(i * 43 + 7) * 0.84f) * size.width
        val sy = (yStart + hash01(i * 61 + 11) * ySpan) * size.height
        val tw = (0.5f + 0.5f * sin(t * 1.6f + i * 2.1f)).pow(3)
        drawCircle(color.copy(alpha = 0.14f + 0.52f * tw), (0.85f + (i % 2) * 0.55f) * unit, Offset(sx, sy))
    }
}

private fun DrawScope.drawFireflies(t: Float, count: Int, unit: Float, glowAlpha: Float) {
    repeat(count) { i ->
        val glow = 0.5f + 0.5f * sin(t * 1.85f + i * 1.7f)
        val pulse = glow * glow
        val fx = wrap01(((i * 67 + 23) % 100) / 100f + sin(t * 0.24f + i) * 0.03f) * size.width
        val fy = (0.28f + ((i * 53 + 19) % 58) / 100f) * size.height + cos(t * 0.3f + i * 1.2f) * 11f * unit
        val pt = Offset(fx, fy)
        drawGlowCircle(Color(0xFFFFDE76), glowAlpha * pulse, pt, 10f * unit)
        drawCircle(Color(0xFFFFF6C6).copy(alpha = 0.86f * pulse), 1.45f * unit, pt)
    }
}
