@file:Suppress("MagicNumber") // Organic pond light glints, broken ripple arcs, meadow tufts and snow footprints.

package io.github.bahuauddimitri.bercail.core.designsystem.brume

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

internal data class RippleTarget(val center: Offset, val radius: Float, val baseDeg: Float, val phase: Float)

private data class LightGlint(val x: Float, val y: Float, val halfW: Float, val halfH: Float, val alpha: Float)

private data class BrokenRingStyle(val strokeWidth: Float, val color: Color, val ratioY: Float = 0.88f)

private val LIGHT_GLINTS = listOf(
    LightGlint(0.20f, 0.14f, 0.09f, 0.016f, 0.20f),
    LightGlint(0.56f, 0.12f, 0.11f, 0.018f, 0.22f),
    LightGlint(0.75f, 0.19f, 0.09f, 0.015f, 0.18f),
    LightGlint(0.45f, 0.24f, 0.13f, 0.021f, 0.24f),
    LightGlint(0.24f, 0.29f, 0.11f, 0.017f, 0.19f),
    LightGlint(0.67f, 0.31f, 0.10f, 0.016f, 0.17f),
    LightGlint(0.32f, 0.80f, 0.12f, 0.017f, 0.18f),
    LightGlint(0.64f, 0.83f, 0.10f, 0.015f, 0.16f),
    LightGlint(0.42f, 0.88f, 0.13f, 0.019f, 0.19f),
    LightGlint(0.22f, 0.92f, 0.09f, 0.014f, 0.14f)
)

private val GRASS_TUFTS = listOf(
    Offset(0.24f, 0.21f),
    Offset(0.68f, 0.14f),
    Offset(0.14f, 0.54f),
    Offset(0.29f, 0.48f),
    Offset(0.76f, 0.44f),
    Offset(0.63f, 0.67f),
    Offset(0.21f, 0.86f)
)

private val MEADOW_FLOWERS = listOf(
    Offset(0.14f, 0.36f),
    Offset(0.76f, 0.36f),
    Offset(0.13f, 0.81f),
    Offset(0.74f, 0.73f)
)

private val RAIN_SPOTS = listOf(
    Offset(0.21f, 0.11f),
    Offset(0.73f, 0.15f),
    Offset(0.39f, 0.24f),
    Offset(0.14f, 0.29f),
    Offset(0.81f, 0.34f),
    Offset(0.55f, 0.59f),
    Offset(0.22f, 0.83f)
)

internal fun DrawScope.drawSoftLightGlints(t: Float, ground: BcPondGround) {
    val (tint, mult) = when (ground) {
        BcPondGround.WaterDay -> Color(0xFFE7F6DA) to 1.0f
        BcPondGround.GrassClear, BcPondGround.WindGrass -> Color(0xFFF3F5D2) to 0.95f
        BcPondGround.NightPond -> Color(0xFFB4D9FF) to 0.45f
        BcPondGround.RainWater, BcPondGround.SnowDusk -> return
    }
    LIGHT_GLINTS.forEachIndexed { idx, glint ->
        val cx = (glint.x + sin(t * 0.18f + idx * 1.1f) * 0.018f) * size.width
        val cy = (glint.y + cos(t * 0.14f + idx * 1.5f) * 0.006f) * size.height
        val alpha = glint.alpha * mult * (0.88f + 0.12f * sin(t * 0.45f + idx))
        val brush = Brush.radialGradient(
            0f to tint.copy(alpha = alpha),
            0.48f to tint.copy(alpha = alpha * 0.48f),
            1f to Color.Transparent,
            center = Offset.Zero,
            radius = 1f
        )
        withTransform({
            translate(cx, cy)
            scale(glint.halfW * size.width, glint.halfH * size.height, Offset.Zero)
        }) {
            drawCircle(brush = brush, radius = 1f, center = Offset.Zero)
        }
    }
}

internal fun DrawScope.drawFloatingWaterRipples(
    t: Float,
    ground: BcPondGround,
    targets: List<RippleTarget>,
    splashProgress: Float
) {
    val (tint, intensity) = when (ground) {
        BcPondGround.WaterDay -> Color(0xFFAEE8DF) to 1.0f
        BcPondGround.RainWater -> Color(0xFFA7C6D6) to 0.78f
        BcPondGround.NightPond -> Color(0xFF8EB8D6) to 0.55f
        else -> return
    }
    targets.forEach { target -> drawCompanionRipples(t, target, tint, intensity) }
    if (splashProgress in 0f..1f && targets.isNotEmpty()) {
        drawSplashArcs(targets.first(), splashProgress, intensity)
    }
}

private fun DrawScope.drawCompanionRipples(t: Float, target: RippleTarget, tint: Color, intensity: Float) {
    val strokeUnit = size.width * 0.0022f
    val breathe = sin(t * 1.15f + target.phase) * size.width * 0.0024f
    val meniscus = BrokenRingStyle(strokeUnit * 1.05f, tint.copy(alpha = 0.44f * intensity), ratioY = 0.88f)
    drawBrokenRing(target.center, target.radius * 0.94f + breathe, target.baseDeg, meniscus)

    repeat(2) { ring ->
        val p = ((t * 0.24f + target.phase + ring * 0.5f) % 1f + 1f) % 1f
        val fade = sin(p * PI).toFloat()
        val rad = target.radius * (1.08f + p * 0.68f)
        val alpha = fade * 0.40f * intensity
        val width = (strokeUnit * (1.15f - p * 0.45f)).coerceAtLeast(1f)
        val style = BrokenRingStyle(width, tint.copy(alpha = alpha), ratioY = 0.90f)
        drawBrokenRing(target.center, rad, target.baseDeg + ring * 38f + p * 12f, style)
    }
}

private fun DrawScope.drawBrokenRing(center: Offset, radius: Float, angleOffset: Float, style: BrokenRingStyle) {
    val topLeft = Offset(center.x - radius, center.y - radius * style.ratioY)
    val arcSize = Size(radius * 2f, radius * 2f * style.ratioY)
    val stroke = Stroke(width = style.strokeWidth, cap = StrokeCap.Round)
    drawArc(style.color, angleOffset - 154f, 72f, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
    drawArc(style.color, angleOffset - 46f, 58f, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
    drawArc(style.color, angleOffset + 44f, 84f, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
}

private fun DrawScope.drawSplashArcs(duck: RippleTarget, progress: Float, intensity: Float) {
    val fade = sin(progress * PI).toFloat()
    val rad = duck.radius * (1.02f + progress * 0.78f)
    val topLeft = Offset(duck.center.x - rad, duck.center.y - rad * 0.88f)
    val arcSize = Size(rad * 2f, rad * 1.76f)
    val color = Color(0xFFE6FFF9).copy(alpha = fade * 0.55f * intensity)
    val strokeWidth = (size.width * 0.0026f * (1f - progress * 0.35f)).coerceAtLeast(1.2f)
    val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round)
    val base = duck.baseDeg
    drawArc(color, base - 148f, 42f, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
    drawArc(color, base - 42f, 38f, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
    drawArc(color, base + 22f, 46f, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
    drawArc(color, base + 118f, 40f, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
}

internal fun DrawScope.drawMeadowDetails(t: Float, wind: Boolean) {
    val unit = size.width * 0.0024f
    val bladeStroke = Stroke(width = unit * 0.85f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val bladeColor = Color(0xFF1E3721).copy(alpha = 0.52f)
    val path = Path()
    GRASS_TUFTS.forEachIndexed { idx, norm ->
        val cx = norm.x * size.width
        val cy = norm.y * size.height
        val lean = (if (wind) sin(t * 2.2f + idx) * 2.6f else sin(t * 0.6f + idx) * 0.5f) * unit
        path.reset()
        listOf(-4.5f to 8.5f, 0.2f to 11.5f, 4.8f to 8.0f).forEach { (dx, h) ->
            path.moveTo(cx + dx * unit * 0.35f, cy)
            path.quadraticTo(
                cx + dx * unit * 0.7f + lean * 0.45f,
                cy - h * unit * 0.55f,
                cx + dx * unit + lean,
                cy - h * unit
            )
        }
        drawPath(path, color = bladeColor, style = bladeStroke)
        drawCircle(bladeColor, radius = unit * 0.55f, center = Offset(cx + 8.5f * unit, cy - 2f * unit))
    }
    MEADOW_FLOWERS.forEach { norm ->
        val cx = norm.x * size.width
        val cy = norm.y * size.height
        repeat(5) { petal ->
            val a = petal * (2f * PI.toFloat() / 5f)
            val px = cx + cos(a) * 2.1f * unit
            val py = cy + sin(a) * 2.1f * unit
            drawCircle(Color(0xFFF6F2D6).copy(alpha = 0.92f), radius = 1.45f * unit, center = Offset(px, py))
        }
        drawCircle(Color(0xFFE5BC5E), radius = 1.15f * unit, center = Offset(cx, cy))
    }
}

internal fun DrawScope.drawSnowFootprints(
    duckCenter: Offset,
    duckDeg: Float,
    frogCenter: Offset,
    frogDeg: Float
) {
    val w = size.width
    val printColor = Color(0xFF23324D).copy(alpha = 0.34f)
    val rimColor = Color(0xFFC8D7EE).copy(alpha = 0.18f)
    val footSize = w * 0.044f
    val duckSteps = listOf(
        Offset(-0.18f * w, -0.05f * w),
        Offset(-0.12f * w, -0.09f * w),
        Offset(-0.23f * w, -0.09f * w)
    )
    withTransform({
        translate(duckCenter.x, duckCenter.y)
        rotate(degrees = duckDeg, pivot = Offset.Zero)
    }) {
        val web = Path()
        duckSteps.forEach { pos ->
            web.reset()
            web.moveTo(pos.x, pos.y + footSize * 0.45f)
            web.lineTo(pos.x - footSize * 0.45f, pos.y - footSize * 0.35f)
            web.quadraticTo(pos.x, pos.y - footSize * 0.55f, pos.x + footSize * 0.45f, pos.y - footSize * 0.35f)
            web.close()
            drawPath(web, color = printColor)
            drawCircle(rimColor, radius = footSize * 0.12f, center = Offset(pos.x, pos.y - footSize * 0.32f))
        }
    }
    drawFrogSnowSteps(frogCenter, frogDeg, printColor)
}

private fun DrawScope.drawFrogSnowSteps(frogCenter: Offset, frogDeg: Float, printColor: Color) {
    val w = size.width
    val toeR = w * 0.0042f
    val frogSteps = listOf(
        Offset(-0.11f * w, 0.04f * w),
        Offset(-0.15f * w, -0.01f * w),
        Offset(-0.19f * w, 0.03f * w),
        Offset(-0.23f * w, -0.03f * w)
    )
    withTransform({
        translate(frogCenter.x, frogCenter.y)
        rotate(degrees = frogDeg, pivot = Offset.Zero)
    }) {
        frogSteps.forEach { pos ->
            drawCircle(printColor, radius = toeR * 1.25f, center = pos)
            drawCircle(printColor, radius = toeR * 0.85f, center = Offset(pos.x - toeR * 1.6f, pos.y - toeR * 1.5f))
            drawCircle(printColor, radius = toeR * 0.85f, center = Offset(pos.x + toeR * 0.3f, pos.y - toeR * 1.9f))
        }
    }
    val spoke = Stroke(width = w * 0.0018f, cap = StrokeCap.Round)
    val arm = w * 0.012f
    listOf(Offset(0.56f * w, 0.78f * size.height), Offset(0.77f * w, 0.41f * size.height)).forEach { pt ->
        repeat(3) { i ->
            val ang = i * PI.toFloat() / 3f
            val dx = cos(ang) * arm
            val dy = sin(ang) * arm
            drawLine(
                Color(0xFFE8F0FF).copy(alpha = 0.28f),
                Offset(pt.x - dx, pt.y - dy),
                Offset(pt.x + dx, pt.y + dy),
                spoke.width
            )
        }
    }
}

private fun DrawScope.drawRainRipples(seconds: Float) {
    val strokeUnit = size.width * 0.0020f
    RAIN_SPOTS.forEachIndexed { idx, norm ->
        val p = ((seconds * 0.42f + idx * 0.37f) % 1f + 1f) % 1f
        val fade = sin(p * PI).toFloat()
        val pt = Offset(norm.x * size.width, norm.y * size.height)
        val radOuter = size.width * (0.025f + p * 0.075f)
        val outerColor = Color(0xFFD0E3EE).copy(alpha = fade * 0.34f)
        val innerColor = Color(0xFFD0E3EE).copy(alpha = fade * 0.24f)
        drawBrokenRing(pt, radOuter, idx * 43f, BrokenRingStyle(strokeUnit, outerColor, ratioY = 0.82f))
        val innerStyle = BrokenRingStyle(strokeUnit * 0.8f, innerColor, ratioY = 0.82f)
        drawBrokenRing(pt, radOuter * 0.60f, idx * 43f + 26f, innerStyle)
    }
}

internal fun DrawScope.drawPondWeather(seconds: Float, ground: BcPondGround) {
    when (ground) {
        BcPondGround.RainWater -> {
            drawRain(seconds)
            drawRainRipples(seconds)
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
