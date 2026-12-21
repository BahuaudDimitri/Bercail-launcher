@file:Suppress("MagicNumber") // Organic pond broken ripple arcs and snow footprints.

package io.github.bahuauddimitri.bercail.core.designsystem.brume

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.sin

internal data class RippleTarget(val center: Offset, val radius: Float, val baseDeg: Float, val phase: Float)

internal data class BrokenRingStyle(val strokeWidth: Float, val color: Color, val ratioY: Float = 0.88f)

internal fun DrawScope.drawFloatingWaterRipples(
    t: Float,
    biome: PondBiomeSpec,
    weather: BcWeather,
    targets: List<RippleTarget>,
    splashProgress: Float
) {
    val (tint, intensity) = when {
        biome.isNight -> Color(0xFF8EB8D6) to 0.55f
        weather == BcWeather.Rain -> Color(0xFFB2CEDE) to 0.78f
        else -> Color(0xFFD4F8F0) to 0.95f
    }
    targets.forEach { target -> drawCompanionRipples(t, target, tint, intensity) }
    if (splashProgress in 0f..1f && targets.isNotEmpty()) {
        drawSplashArcs(targets.first(), splashProgress, intensity)
    }
}

private fun DrawScope.drawCompanionRipples(t: Float, target: RippleTarget, tint: Color, intensity: Float) {
    val strokeUnit = size.width * 0.0024f
    val breathe = sin(t * 1.15f + target.phase) * size.width * 0.0024f
    val meniscus = BrokenRingStyle(strokeUnit, tint.copy(alpha = 0.42f * intensity), ratioY = 0.88f)
    drawBrokenRing(target.center, target.radius * 0.94f + breathe, target.baseDeg, meniscus)

    repeat(2) { ring ->
        val p = wrap01(t * 0.24f + target.phase + ring * 0.5f)
        val fade = sin(p * PI).toFloat()
        val rad = target.radius * (1.08f + p * 0.65f)
        val width = (strokeUnit * (1.1f - p * 0.4f)).coerceAtLeast(1f)
        val style = BrokenRingStyle(width, tint.copy(alpha = fade * 0.36f * intensity), ratioY = 0.90f)
        drawBrokenRing(target.center, rad, target.baseDeg + ring * 38f + p * 12f, style)
    }
}

internal fun DrawScope.drawBrokenRing(center: Offset, radius: Float, angleOffset: Float, style: BrokenRingStyle) {
    val topLeft = Offset(center.x - radius, center.y - radius * style.ratioY)
    val arcSize = Size(radius * 2f, radius * 2f * style.ratioY)
    val stroke = Stroke(width = style.strokeWidth, cap = StrokeCap.Round)
    drawArc(style.color, angleOffset - 154f, 72f, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
    drawArc(style.color, angleOffset - 46f, 58f, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
    drawArc(style.color, angleOffset + 44f, 84f, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
}

private fun DrawScope.drawSplashArcs(duck: RippleTarget, progress: Float, intensity: Float) {
    val fade = sin(progress * PI).toFloat()
    val rad = duck.radius * (1.02f + progress * 0.76f)
    val style = BrokenRingStyle(
        (size.width * 0.0028f * (1f - progress * 0.35f)).coerceAtLeast(1.1f),
        Color(0xFFE8FFFA).copy(alpha = fade * 0.52f * intensity),
        0.88f
    )
    drawBrokenRing(duck.center, rad, duck.baseDeg, style)
}

internal fun DrawScope.drawSnowFootprints(duckCenter: Offset, duckDeg: Float, frogCenter: Offset, frogDeg: Float) {
    val w = size.width
    val printColor = Color(0xFF23324D).copy(alpha = 0.30f)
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
        }
    }
    val toeR = w * 0.0042f
    val frogSteps = listOf(
        Offset(-0.11f * w, 0.04f * w),
        Offset(-0.15f * w, -0.01f * w),
        Offset(-0.19f * w, 0.03f * w)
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
}
