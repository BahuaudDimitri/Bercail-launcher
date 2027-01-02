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

internal data class BrokenRingStyle(val strokeWidth: Float, val color: Color, val ratioY: Float = 0.88f)

internal fun DrawScope.drawBrokenRing(center: Offset, radius: Float, angleOffset: Float, style: BrokenRingStyle) {
    val topLeft = Offset(center.x - radius, center.y - radius * style.ratioY)
    val arcSize = Size(radius * 2f, radius * 2f * style.ratioY)
    val stroke = Stroke(width = style.strokeWidth, cap = StrokeCap.Round)
    drawArc(style.color, angleOffset - 154f, 72f, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
    drawArc(style.color, angleOffset - 46f, 58f, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
    drawArc(style.color, angleOffset + 44f, 84f, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
}

internal fun DrawScope.drawSnowFootprints(duckCenter: Offset, duckDeg: Float, frogCenter: Offset, frogDeg: Float) {
    val w = size.width
    val printColor = Color(0xFF0A1222).copy(alpha = 0.24f)
    val footSize = w * 0.025f
    val duckSteps = listOf(
        Offset(-0.022f * w, 0.085f * w),
        Offset(0.020f * w, 0.135f * w),
        Offset(-0.018f * w, 0.185f * w)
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
    val toeR = w * 0.0036f
    val frogSteps = listOf(
        Offset(-0.024f * w, 0.145f * w),
        Offset(0.022f * w, 0.180f * w)
    )
    withTransform({
        translate(frogCenter.x, frogCenter.y)
        rotate(degrees = frogDeg, pivot = Offset.Zero)
    }) {
        frogSteps.forEach { pos ->
            drawCircle(printColor, radius = toeR * 1.20f, center = pos)
            drawCircle(printColor, radius = toeR * 0.80f, center = Offset(pos.x - toeR * 1.6f, pos.y - toeR * 1.5f))
            drawCircle(printColor, radius = toeR * 0.80f, center = Offset(pos.x + toeR * 0.4f, pos.y - toeR * 1.8f))
        }
    }
}
