@file:Suppress("MagicNumber") // Atmospheric night stars, fireflies, twilight glow, and micro details without grain.

package io.github.bahuauddimitri.bercail.core.designsystem.brume

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

internal fun DrawScope.drawGlowCircle(color: Color, alpha: Float, center: Offset, radius: Float) {
    drawCircle(
        brush = Brush.radialGradient(listOf(color.copy(alpha = alpha), Color.Transparent), center, radius),
        radius = radius,
        center = center
    )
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

internal fun DrawScope.drawPondAtmosphereGlue(frame: PondFrame, biome: PondBiomeSpec) {
    val unit = min(size.width, size.height) / 360f
    val t = frame.seconds
    if (biome.isNight) {
        drawGlowCircle(Color(0xFFACD4FF), 0.12f, Offset(size.width * 0.76f, size.height * 0.14f), size.width * 0.82f)
        drawSparkleDots(t, Color(0xFFF6F8FF), 26, 0.06f, 0.52f)
    } else if (biome.season == BiomeSeason.Twilight) {
        drawGlowCircle(Color(0xFFFFC6B2), 0.12f, Offset(size.width * 0.62f, size.height * 0.28f), size.width * 0.60f)
        drawSparkleDots(t, Color(0xFFF8F0FF), 14, 0.06f, 0.44f)
    }
    if (biome.fireflies && frame.weather != BcWeather.Rain) {
        drawFireflies(t, if (biome.isNight) 12 else 7, unit, 0.52f)
    }
}

private fun DrawScope.drawSparkleDots(t: Float, color: Color, count: Int, yStart: Float, ySpan: Float) {
    val unit = min(size.width, size.height) / 360f
    repeat(count) { i ->
        val sx = (0.08f + hash01(i * 43 + 7) * 0.84f) * size.width
        val sy = (yStart + hash01(i * 61 + 11) * ySpan) * size.height
        val tw = (0.5f + 0.5f * sin(t * 1.6f + i * 2.1f)).pow(3)
        drawCircle(color.copy(alpha = 0.12f + 0.48f * tw), (0.85f + (i % 2) * 0.50f) * unit, Offset(sx, sy))
    }
}

private fun DrawScope.drawFireflies(t: Float, count: Int, unit: Float, glowAlpha: Float) {
    repeat(count) { i ->
        val glow = 0.5f + 0.5f * sin(t * 1.85f + i * 1.7f)
        val pulse = glow * glow
        val fx = wrap01(((i * 67 + 23) % 100) / 100f + sin(t * 0.24f + i) * 0.03f) * size.width
        val fy = (0.24f + ((i * 53 + 19) % 56) / 100f) * size.height + cos(t * 0.3f + i * 1.2f) * 11f * unit
        val pt = Offset(fx, fy)
        drawGlowCircle(Color(0xFFFFDE76), glowAlpha * pulse, pt, 12f * unit)
        drawCircle(Color(0xFFFFF6C6).copy(alpha = 0.90f * pulse), 1.5f * unit, pt)
    }
}
