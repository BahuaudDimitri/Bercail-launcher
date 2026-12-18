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
private val LEAF_TINTS = listOf(Color(0xFFA9D482), Color(0xFFCDE38E), Color(0xFFEBD382))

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
            glowCircle(Color(0xFFA9CFFF), 0.13f, Offset(size.width * 0.78f, size.height * 0.14f), size.width * 0.88f)
            repeat(4) { i ->
                val bandY = size.height * (0.28f + i * 0.065f)
                val bandX = size.width * 0.74f + sin(t * 0.9f + i * 1.1f) * size.width * 0.015f
                withTransform({
                    translate(bandX, bandY)
                    scale(size.width * (0.11f - i * 0.014f), size.height * 0.008f, Offset.Zero)
                }) {
                    drawCircle(Color(0xFFCCE4FF).copy(alpha = 0.085f - i * 0.014f), radius = 1f, center = Offset.Zero)
                }
            }
        }

        BcPondGround.SnowDusk ->
            glowCircle(Color(0xFFD6E4FF), 0.14f, Offset(size.width * 0.46f, size.height * 0.11f), size.width * 0.96f)

        BcPondGround.RainWater ->
            glowCircle(Color(0xFFBBD8E4), 0.09f, Offset(size.width * 0.48f, size.height * 0.18f), size.width * 0.94f)

        BcPondGround.WaterDay, BcPondGround.GrassClear, BcPondGround.WindGrass -> {
            val (tint, sourceX, alpha) = when (moment) {
                BcMoment.Morning -> Triple(Color(0xFFFFDE9E), 0.16f, 0.17f)
                BcMoment.Day -> Triple(Color(0xFFFFFCE0), 0.48f, 0.12f)
                BcMoment.Evening -> Triple(Color(0xFFE4B8FF), 0.82f, 0.16f)
            }
            glowCircle(tint, alpha, Offset(size.width * sourceX, size.height * 0.14f), size.width * 0.98f)
            repeat(3) { i ->
                val beamA = alpha * 0.58f * (0.78f + 0.22f * sin(t * 0.42f + i * 1.4f))
                val stops = listOf(tint.copy(alpha = beamA), tint.copy(alpha = beamA * 0.4f), Color.Transparent)
                val brush = Brush.radialGradient(stops, Offset.Zero, 1f)
                withTransform({
                    translate(size.width * (sourceX + (i - 1) * 0.22f), size.height * (0.28f + i * 0.08f))
                    rotate((0.5f - sourceX) * 34f + (i - 1) * 8f, Offset.Zero)
                    scale(size.width * 0.17f, size.height * 0.52f, Offset.Zero)
                }) { drawCircle(brush = brush, radius = 1f, center = Offset.Zero) }
            }
            repeat(12) { i ->
                val mx = wrap01(sourceX + ((i * 23 - 11) % 38) / 100f + sin(t * 0.28f + i) * 0.025f) * size.width
                val my = wrap01(0.10f + ((i * 37) % 62) / 100f + t * 0.012f) * size.height
                val mAlpha = (0.18f + 0.22f * sin(t * 1.1f + i * 1.7f)).coerceAtLeast(0f)
                drawCircle(Color(0xFFFFFBE2).copy(alpha = mAlpha), radius = 1.4f, center = Offset(mx, my))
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
        val far = i % 3 == 0
        val speed = (if (far) 0.56f else 0.78f) + (i % 5) * 0.13f
        val px = wrap01(((i * 37 + 11) % 100) / 100f - t * 0.09f) * size.width
        val py = wrap01(((i * 61 + 19) % 100) / 100f + t * speed) * size.height
        val len = ((if (far) 18f else 25f) + (i % 4) * 8f) * unit
        val start = Offset(px, py)
        val end = Offset(px - len * 0.14f, py + len)
        val alpha = (if (far) 0.10f else 0.18f) + (i % 3) * 0.05f
        val tipColor = Color(0xFFDDF3FF).copy(alpha = alpha)
        drawLine(
            brush = Brush.linearGradient(listOf(Color.Transparent, tipColor), start, end),
            start = start,
            end = end,
            strokeWidth = (if (far) 0.9f else 1.25f + (i % 2) * 0.4f) * unit,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawRainImpacts(t: Float, unit: Float) {
    val splashColor = Color(0xFFE0F4F6)
    RAIN_SPOTS.forEachIndexed { idx, spot ->
        val age = wrap01(t * 0.68f + idx * 0.19f)
        val center = Offset(spot.x * size.width, spot.y * size.height)
        drawBrokenRing(
            center = center,
            radius = (6f + age * 28f) * unit,
            angleOffset = idx * 47f,
            style = BrokenRingStyle(1.4f * unit, splashColor.copy(alpha = (1f - age) * 0.34f), 0.72f)
        )
        drawBrokenRing(
            center = center,
            radius = (3f + age * 17f) * unit,
            angleOffset = idx * 47f + 28f,
            style = BrokenRingStyle(1.0f * unit, splashColor.copy(alpha = (1f - age) * 0.22f), 0.72f)
        )
        if (age < 0.34f) {
            val p = age / 0.34f
            val lift = sin(p * PI).toFloat()
            val cAlpha = (1f - p) * 0.56f
            withTransform({
                translate(center.x, center.y - lift * 8.5f * unit)
                scale(1.1f * unit, (2.2f + lift * 1.4f) * unit, Offset.Zero)
            }) {
                drawCircle(splashColor.copy(alpha = cAlpha), radius = 1f, center = Offset.Zero)
            }
            for (d in listOf(-1, 1)) {
                val dx = d * (2.8f + p * 8.5f) * unit
                val dy = -(p * (1f - p) * 28f) * unit
                drawCircle(splashColor.copy(alpha = cAlpha * 0.9f), 1.15f * unit, center + Offset(dx, dy))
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
        val endX = startX + span
        val ey = baseY - amp * 0.35f
        val curlR = (7f + (idx % 3) * 2.5f) * unit
        path.reset()
        path.moveTo(startX, baseY)
        path.cubicTo(
            startX + span * 0.32f,
            baseY - amp * sin(t * 1.6f + idx),
            startX + span * 0.68f,
            baseY + amp * cos(t * 1.4f + idx),
            endX,
            ey
        )
        path.cubicTo(
            endX + curlR * 0.9f,
            ey - curlR * 0.1f,
            endX + curlR * 0.9f,
            ey - curlR * 1.4f,
            endX - curlR * 0.1f,
            ey - curlR * 1.3f
        )
        path.cubicTo(
            endX - curlR * 0.9f,
            ey - curlR * 1.2f,
            endX - curlR * 0.6f,
            ey - curlR * 0.3f,
            endX + curlR * 0.45f,
            ey - curlR * 0.35f
        )
        val alpha = 0.22f * sin(cycle * PI).toFloat()
        val brush = Brush.horizontalGradient(
            listOf(Color.Transparent, Color(0xFFF5FFE8).copy(alpha = alpha), Color.Transparent),
            startX = startX,
            endX = endX + curlR
        )
        drawPath(path, brush = brush, style = Stroke(width = (1.6f + (idx % 2) * 0.5f) * unit, cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawWindMotes(t: Float, unit: Float) {
    val moteGlow = Color(0xFFFFF9DA)
    repeat(12) { idx ->
        val x = wrap01(((idx * 43 + 17) % 100) / 100f + t * (0.08f + (idx % 4) * 0.025f)) * size.width
        val y = ((idx * 59 + 13) % 92) / 100f * size.height + sin(t * 1.1f + idx * 0.9f) * 14f * unit
        val pulse = 0.55f + 0.45f * sin(t * 1.8f + idx * 1.3f)
        val r = (1.3f + (idx % 3) * 0.55f) * unit
        drawCircle(moteGlow.copy(alpha = 0.22f * pulse), radius = r * 2.5f, center = Offset(x, y))
        drawCircle(Color.White.copy(alpha = 0.74f * pulse), radius = r, center = Offset(x, y))
    }
    val leafLen = 3.25f * unit
    val leafW = 1.6f * unit
    val leafPath = Path().apply {
        moveTo(-leafLen, 0f)
        quadraticTo(0f, -leafW, leafLen, 0f)
        quadraticTo(0f, leafW, -leafLen, 0f)
        close()
    }
    repeat(7) { idx ->
        val lx = wrap01(((idx * 53 + 29) % 100) / 100f + t * (0.14f + (idx % 3) * 0.03f)) * size.width
        val ly = wrap01(((idx * 37 + 19) % 100) / 100f + sin(t * 1.5f + idx) * 0.04f + t * 0.02f) * size.height
        withTransform({
            translate(lx, ly)
            rotate(t * (70f + idx * 14f) + idx * 50f, Offset.Zero)
        }) {
            drawPath(leafPath, color = LEAF_TINTS[idx % LEAF_TINTS.size].copy(alpha = 0.68f))
        }
    }
}

private fun DrawScope.drawPondSnow(t: Float, unit: Float) {
    val coolWhite = Color(0xFFEAF3FF)
    repeat(75) { idx ->
        val layer = idx % 3
        val pyNorm = wrap01(((idx * 29 + 7) % 100) / 100f + t * (SNOW_SPEEDS[layer] + (idx % 4) * 0.008f))
        val fadeEdge = (pyNorm / 0.08f).coerceIn(0f, 1f) * ((1f - pyNorm) / 0.14f).coerceIn(0f, 1f)
        val swayAmp = (0.014f + layer * 0.011f) * size.width
        val phase = idx * 0.73f
        val sway = sin(t * (0.45f + layer * 0.18f) + phase) * swayAmp +
            cos(t * 0.27f + phase * 1.3f) * swayAmp * 0.45f
        val eddy = sin(t * 0.38f + pyNorm * 3.2f) * 0.022f * size.width
        val baseX = ((idx * 53 + 13) % 100) / 100f * size.width
        val center = Offset((baseX + sway + eddy + size.width) % size.width, pyNorm * size.height)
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
        if (idx % 9 == 2) {
            val arm = r * 1.35f
            repeat(3) { ray ->
                val ang = t * 0.6f + idx + ray * PI.toFloat() / 3f
                val delta = Offset(cos(ang) * arm, sin(ang) * arm)
                drawLine(Color.White.copy(alpha = alpha * 0.85f), center - delta, center + delta, 0.7f * unit)
            }
        }
    }
}

private fun DrawScope.drawPondNight(t: Float, unit: Float) {
    val starColor = Color(0xFFF6F8FF)
    val starPath = Path()
    repeat(46) { idx ->
        val x = ((idx * 73 + 17) % 100) / 100f * size.width
        val y = ((idx * 41 + 11) % 62) / 100f * size.height
        val twinkle = 0.5f + 0.5f * sin(t * 1.6f + idx * 1.1f)
        val r = (0.7f + (idx % 3) * 0.45f) * unit
        drawCircle(starColor.copy(alpha = 0.16f + 0.62f * twinkle), radius = r, center = Offset(x, y))
        if (idx % 5 == 0 && twinkle > 0.45f) {
            val arm = r * (3.2f + twinkle * 2.2f)
            val waist = arm * 0.22f
            val sAlpha = (twinkle - 0.45f) * 1.4f
            glowCircle(starColor, sAlpha * 0.42f, Offset(x, y), arm * 0.85f)
            starPath.reset()
            starPath.moveTo(x, y - arm)
            starPath.lineTo(x + waist, y - waist)
            starPath.lineTo(x + arm, y)
            starPath.lineTo(x + waist, y + waist)
            starPath.lineTo(x, y + arm)
            starPath.lineTo(x - waist, y + waist)
            starPath.lineTo(x - arm, y)
            starPath.lineTo(x - waist, y - waist)
            starPath.close()
            drawPath(starPath, color = starColor.copy(alpha = sAlpha))
        }
    }
    repeat(11) { idx ->
        val glow = 0.5f + 0.5f * sin(t * 1.9f + idx * 1.7f)
        val pulse = glow * glow
        for (step in 2 downTo 0) {
            val dt = t - step * 0.16f
            val fx = wrap01(((idx * 67 + 23) % 100) / 100f + sin(dt * 0.24f + idx) * 0.03f) * size.width
            val fy = (0.28f + ((idx * 53 + 19) % 60) / 100f) * size.height + cos(dt * 0.31f + idx * 1.2f) * 12f * unit
            val pt = Offset(fx, fy)
            val fade = if (step == 0) 1f else if (step == 1) 0.45f else 0.2f
            val coreR = (if (step == 0) 1.6f else if (step == 1) 1.1f else 0.75f) * unit
            if (step == 0) glowCircle(Color(0xFFFFD86B), 0.48f * pulse, pt, 9.5f * unit)
            drawCircle(Color(0xFFFFF6C2).copy(alpha = 0.86f * pulse * fade), radius = coreR, center = pt)
        }
    }
}

private fun wrap01(value: Float): Float = ((value % 1f) + 1f) % 1f
