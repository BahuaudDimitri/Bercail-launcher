@file:Suppress("MagicNumber") // Atmospheric pond lighting, parallax snow, rain impacts, wind motes and night sparkles.

package io.github.bahuauddimitri.bercail.core.designsystem.brume

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcMoment
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private val RAIN_SPOTS = listOf(
    Offset(0.18f, 0.12f),
    Offset(0.74f, 0.16f),
    Offset(0.41f, 0.23f),
    Offset(0.13f, 0.31f),
    Offset(0.83f, 0.35f),
    Offset(0.57f, 0.56f),
    Offset(0.24f, 0.78f),
    Offset(0.69f, 0.84f),
    Offset(0.36f, 0.43f)
)

private val SNOW_SPEEDS = listOf(0.032f, 0.056f, 0.095f)
private val SNOW_RADII = listOf(1.25f, 2.15f, 3.85f)
private val SNOW_ALPHAS = listOf(0.34f, 0.58f, 0.44f)

private fun DrawScope.glowCircle(color: Color, alpha: Float, center: Offset, radius: Float) {
    drawCircle(
        brush = Brush.radialGradient(listOf(color.copy(alpha = alpha), Color.Transparent), center, radius),
        radius = radius,
        center = center
    )
}

internal fun DrawScope.drawPondAmbientLight(t: Float, ground: BcPondGround, moment: BcMoment) {
    when (ground) {
        BcPondGround.NightPond -> {
            glowCircle(Color(0xFFA9CFFF), 0.12f, Offset(size.width * 0.78f, size.height * 0.14f), size.width * 0.88f)
        }

        BcPondGround.SnowDusk -> {
            glowCircle(Color(0xFFD6E4FF), 0.14f, Offset(size.width * 0.46f, size.height * 0.11f), size.width * 0.96f)
        }

        BcPondGround.RainWater -> {
            glowCircle(Color(0xFFBBD8E4), 0.09f, Offset(size.width * 0.48f, size.height * 0.18f), size.width * 0.94f)
        }

        BcPondGround.WaterDay, BcPondGround.GrassClear, BcPondGround.WindGrass -> {
            val (tint, sourceX, alpha) = when (moment) {
                BcMoment.Morning -> Triple(Color(0xFFFFD3A5), 0.16f, 0.16f)
                BcMoment.Day -> Triple(Color(0xFFE7FFE8), 0.48f, 0.11f)
                BcMoment.Evening -> Triple(Color(0xFFDAB8FF), 0.82f, 0.15f)
            }
            glowCircle(tint, alpha, Offset(size.width * sourceX, size.height * 0.14f), size.width * 0.98f)
            repeat(3) { i ->
                val beamAlpha = alpha * 0.58f * (0.78f + 0.22f * sin(t * 0.42f + i * 1.4f))
                val beamX = size.width * (sourceX + (i - 1) * 0.22f)
                val beamY = size.height * (0.28f + i * 0.08f)
                val beamAngle = (0.5f - sourceX) * 34f + (i - 1) * 8f
                val brush = Brush.radialGradient(
                    0f to tint.copy(alpha = beamAlpha),
                    0.55f to tint.copy(alpha = beamAlpha * 0.4f),
                    1f to Color.Transparent,
                    center = Offset.Zero,
                    radius = 1f
                )
                withTransform({
                    translate(beamX, beamY)
                    rotate(beamAngle, Offset.Zero)
                    scale(size.width * 0.17f, size.height * 0.52f, Offset.Zero)
                }) {
                    drawCircle(brush = brush, radius = 1f, center = Offset.Zero)
                }
            }
        }
    }
}

internal fun DrawScope.drawPondWeather(t: Float, ground: BcPondGround) {
    val unit = min(size.width, size.height) / 360f
    when (ground) {
        BcPondGround.RainWater -> {
            drawPondRain(t, unit)
            drawRainImpacts(t, unit)
        }

        BcPondGround.WindGrass -> {
            drawPondWind(t, unit)
            drawWindMotes(t, unit)
        }

        BcPondGround.SnowDusk -> drawPondSnow(t, unit)

        BcPondGround.NightPond -> drawPondNight(t, unit)

        BcPondGround.WaterDay, BcPondGround.GrassClear -> Unit
    }
}

private fun DrawScope.drawPondRain(t: Float, unit: Float) {
    repeat(52) { i ->
        val speed = 0.72f + (i % 5) * 0.14f
        val px = wrap01(((i * 37 + 11) % 100) / 100f - t * 0.09f) * size.width
        val py = wrap01(((i * 61 + 19) % 100) / 100f + t * speed) * size.height
        val len = (24f + (i % 4) * 9f) * unit
        val start = Offset(px, py)
        val end = Offset(px - len * 0.14f, py + len)
        val alpha = 0.14f + (i % 3) * 0.06f
        val tipColor = Color(0xFFDDF3FF).copy(alpha = alpha)
        drawLine(
            brush = Brush.linearGradient(listOf(Color.Transparent, tipColor), start, end),
            start = start,
            end = end,
            strokeWidth = (1.1f + (i % 2) * 0.45f) * unit,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawRainImpacts(t: Float, unit: Float) {
    val splashColor = Color(0xFFE0F4F6)
    RAIN_SPOTS.forEachIndexed { idx, spot ->
        val age = wrap01(t * 0.68f + idx * 0.19f)
        val center = Offset(spot.x * size.width, spot.y * size.height)
        val ringAlpha = (1f - age) * 0.34f
        drawBrokenRing(
            center = center,
            radius = (6f + age * 28f) * unit,
            angleOffset = idx * 47f,
            style = BrokenRingStyle(1.4f * unit, splashColor.copy(alpha = ringAlpha), 0.72f)
        )
        if (age < 0.28f) {
            val crownT = age / 0.28f
            val lift = sin(crownT * PI).toFloat() * 7.5f * unit
            val cAlpha = (1f - crownT) * 0.48f
            for (d in -1..1) {
                val dx = d * (2.5f + crownT * 6.5f) * unit
                val dy = -lift + if (d == 0) -1.5f * unit else 0f
                drawCircle(splashColor.copy(alpha = cAlpha), radius = 1.15f * unit, center = center + Offset(dx, dy))
            }
        }
    }
}

private fun DrawScope.drawPondWind(t: Float, unit: Float) {
    val path = Path()
    repeat(5) { idx ->
        val cycle = wrap01(t * 0.19f + idx * 0.22f)
        val startX = (-0.32f + cycle * 1.38f) * size.width
        val span = (0.28f + (idx % 2) * 0.09f) * size.width
        val baseY = (0.14f + idx * 0.17f) * size.height
        val amp = (5f + (idx % 3) * 2.5f) * unit
        path.reset()
        path.moveTo(startX, baseY)
        path.cubicTo(
            startX + span * 0.32f,
            baseY - amp * sin(t * 1.6f + idx),
            startX + span * 0.68f,
            baseY + amp * cos(t * 1.4f + idx),
            startX + span,
            baseY - amp * 0.35f
        )
        val alpha = 0.2f * sin(cycle * PI).toFloat()
        val brush = Brush.horizontalGradient(
            listOf(Color.Transparent, Color(0xFFF5FFE8).copy(alpha = alpha), Color.Transparent),
            startX = startX,
            endX = startX + span
        )
        drawPath(path, brush = brush, style = Stroke(width = (1.6f + (idx % 2) * 0.5f) * unit, cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawWindMotes(t: Float, unit: Float) {
    val moteGlow = Color(0xFFFFF9DA)
    repeat(18) { idx ->
        val speed = 0.08f + (idx % 4) * 0.025f
        val x = wrap01(((idx * 43 + 17) % 100) / 100f + t * speed) * size.width
        val baseY = ((idx * 59 + 13) % 92) / 100f * size.height
        val y = baseY + sin(t * 1.1f + idx * 0.9f) * 14f * unit
        val pulse = 0.55f + 0.45f * sin(t * 1.8f + idx * 1.3f)
        val r = (1.3f + (idx % 3) * 0.55f) * unit
        drawCircle(moteGlow.copy(alpha = 0.2f * pulse), radius = r * 2.5f, center = Offset(x, y))
        drawCircle(Color.White.copy(alpha = 0.72f * pulse), radius = r, center = Offset(x, y))
    }
}

private fun DrawScope.drawPondSnow(t: Float, unit: Float) {
    val coolWhite = Color(0xFFEAF3FF)
    repeat(75) { idx ->
        val layer = idx % 3
        val speed = SNOW_SPEEDS[layer] + (idx % 4) * 0.008f
        val pyNorm = wrap01(((idx * 29 + 7) % 100) / 100f + t * speed)
        val fadeEdge = (pyNorm / 0.08f).coerceIn(0f, 1f) * ((1f - pyNorm) / 0.14f).coerceIn(0f, 1f)
        val swayAmp = (0.014f + layer * 0.011f) * size.width
        val phase = idx * 0.73f
        val sway = sin(t * (0.45f + layer * 0.18f) + phase) * swayAmp +
            cos(t * 0.27f + phase * 1.3f) * swayAmp * 0.45f
        val baseX = ((idx * 53 + 13) % 100) / 100f * size.width
        val center = Offset((baseX + sway + size.width) % size.width, pyNorm * size.height)
        val r = (SNOW_RADII[layer] + (idx % 3) * 0.35f) * unit
        val alpha = SNOW_ALPHAS[layer] * fadeEdge * (0.78f + 0.22f * sin(t * 0.9f + idx))
        if (layer == 2) {
            val halo = Brush.radialGradient(
                listOf(Color.White.copy(alpha = alpha), coolWhite.copy(alpha = alpha * 0.35f), Color.Transparent),
                center,
                r * 2.4f
            )
            drawCircle(brush = halo, radius = r * 2.4f, center = center)
        }
        drawCircle(Color.White.copy(alpha = alpha), radius = r * 0.72f, center = center)
    }
}

private fun DrawScope.drawPondNight(t: Float, unit: Float) {
    val starColor = Color(0xFFF6F8FF)
    repeat(46) { idx ->
        val x = ((idx * 73 + 17) % 100) / 100f * size.width
        val y = ((idx * 41 + 11) % 62) / 100f * size.height
        val twinkle = 0.5f + 0.5f * sin(t * 1.6f + idx * 1.1f)
        val alpha = 0.16f + 0.62f * twinkle
        val r = (0.7f + (idx % 3) * 0.45f) * unit
        drawCircle(starColor.copy(alpha = alpha), radius = r, center = Offset(x, y))
        if (idx % 5 == 0 && twinkle > 0.55f) {
            val arm = r * (2.8f + twinkle * 1.8f)
            val sparkleAlpha = (twinkle - 0.55f) * 1.3f
            drawLine(starColor.copy(alpha = sparkleAlpha), Offset(x - arm, y), Offset(x + arm, y), 0.75f * unit)
            drawLine(starColor.copy(alpha = sparkleAlpha), Offset(x, y - arm), Offset(x, y + arm), 0.75f * unit)
        }
    }
    repeat(11) { idx ->
        val fx = wrap01(((idx * 67 + 23) % 100) / 100f + sin(t * 0.24f + idx) * 0.03f) * size.width
        val fy = (0.28f + ((idx * 53 + 19) % 60) / 100f) * size.height + cos(t * 0.31f + idx * 1.2f) * 12f * unit
        val glow = 0.5f + 0.5f * sin(t * 1.9f + idx * 1.7f)
        val pulse = glow * glow
        val center = Offset(fx, fy)
        val halo = Brush.radialGradient(
            listOf(Color(0xFFFFD86B).copy(alpha = 0.46f * pulse), Color.Transparent),
            center,
            9f * unit
        )
        drawCircle(brush = halo, radius = 9f * unit, center = center)
        drawCircle(Color(0xFFFFF6C2).copy(alpha = 0.86f * pulse), radius = 1.6f * unit, center = center)
    }
}

private fun wrap01(value: Float): Float = ((value % 1f) + 1f) % 1f
