@file:Suppress("MagicNumber") // Rain streaks, shelf splashes, sweeping wind ribbons, and gust-borne leaves.

package io.github.bahuauddimitri.bercail.core.designsystem.brume

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

internal fun DrawScope.drawPondWeather(
    t: Float,
    biome: PondBiomeSpec,
    weather: BcWeather,
    snowShelf: Rect = Rect.Zero
) {
    val unit = min(size.width, size.height) / 360f
    when (weather) {
        BcWeather.Rain -> drawPondRain(t, unit, snowShelf)
        BcWeather.Snow -> drawPondSnow(t, unit, snowShelf)
        BcWeather.Wind -> drawPondWind(t, unit, biome)
        BcWeather.Clear -> Unit
    }
}

internal fun windGustAt(t: Float, phase: Float): Float = (0.5f + 0.5f * sin(t * 1.35f + phase * 0.55f)).pow(2)

private fun DrawScope.drawPondRain(t: Float, unit: Float, shelf: Rect) {
    val hasShelf = shelf.width > 12f && shelf.top in 4f..size.height
    val inset = shelf.height * 0.42f
    val x0 = shelf.left + inset
    val x1 = shelf.right - inset
    if (hasShelf && x1 > x0) {
        val sheenTop = shelf.top + 0.5f
        drawLine(Color(0x8FDCEFFF), Offset(x0, sheenTop), Offset(x1, sheenTop), 1.4f * unit, StrokeCap.Round)
    }
    val windX = size.width * 0.016f
    val dropLen = size.height * 0.036f
    repeat(48) { i ->
        val speed = 0.78f + hash01(i * 19 + 5) * 0.34f
        val p = wrap01(t * speed + hash01(i * 31 + 11))
        val x = hash01(i * 41 + 3) * size.width + p * windX
        val y = -dropLen + p * (size.height + dropLen * 2f)
        if (!hasShelf || x !in x0..x1 || y <= shelf.top - dropLen * 0.2f) {
            val alpha = 0.26f + hash01(i * 7) * 0.22f
            val width = (0.75f + hash01(i * 13) * 0.45f) * unit
            drawLine(Color(0xFFD8EEF8).copy(alpha = alpha), Offset(x, y), Offset(x + windX * 0.09f, y + dropLen), width)
        }
    }
    if (hasShelf && x1 > x0) {
        drawRainSplashes(t, unit, x0, x1 - x0, shelf.top)
    }
}

private fun DrawScope.drawRainSplashes(t: Float, unit: Float, x0: Float, span: Float, topY: Float) {
    repeat(8) { i ->
        val cycle = t * (0.95f + hash01(i * 13 + 7) * 0.45f) + hash01(i * 23 + 3)
        val idx = floor(cycle).toInt()
        val age = cycle - idx
        if (age > 0.38f) return@repeat
        val p = age / 0.38f
        val fade = 1f - p
        val ix = x0 + (0.04f + hash01(idx * 37 + i * 53) * 0.92f) * span
        val rx = (2f + p * 7.5f) * unit
        val ry = (0.8f + p * 1.4f) * unit
        drawOval(
            color = Color(0xFFE0F6FF).copy(alpha = 0.58f * fade),
            topLeft = Offset(ix - rx, topY - ry),
            size = Size(rx * 2f, ry * 2f),
            style = Stroke(0.9f * unit)
        )
        listOf(-1f, 1f, if (hash01(idx * 17 + i) < 0.5f) -0.45f else 0.45f).forEachIndexed { d, dir ->
            val hPeak = (6.5f + hash01(idx * 29 + i * 11 + d) * 7.5f) * unit
            val spread = (6f + hash01(idx * 43 + d * 7) * 8f) * unit * dir
            drawCircle(
                Color(0xFFE8F8FF).copy(alpha = 0.78f * fade),
                1.05f * unit,
                Offset(ix + spread * p, topY - 4f * p * (1f - p) * hPeak)
            )
        }
    }
}

private fun DrawScope.drawPondWind(t: Float, unit: Float, biome: PondBiomeSpec) {
    drawWindRibbons(t, unit, biome)
    drawWindLeavesAndMotes(t, unit, biome)
}

private fun DrawScope.drawWindRibbons(t: Float, unit: Float, biome: PondBiomeSpec) {
    val w = size.width
    val h = size.height
    val ribbonColor = biome.ground.shimmer
    WIND_BANDS.forEachIndexed { idx, band ->
        val p = wrap01(t * band.speed + band.phase)
        val alpha = sin(p * PI).toFloat().pow(0.85f) * band.maxAlpha
        if (alpha < 0.01f) return@forEachIndexed
        val headX = (-0.25f + p * 1.55f) * w
        val tailX = headX - band.lengthNorm * w
        val baseY = band.yNorm * h
        val path = Path()
        val steps = 16
        for (s in 0..steps) {
            val u = s / steps.toFloat()
            val x = tailX + (headX - tailX) * u
            val wave = sin(u * PI.toFloat() * 1.85f + band.phase * 5f + t * 1.2f) * band.amp * unit
            val y = baseY - (x / w - 0.5f) * 32f * unit + wave
            if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = ribbonColor.copy(alpha = alpha),
            style = Stroke(width = band.stroke * unit, cap = StrokeCap.Round)
        )
        if (band.withCurl) {
            val endWave = sin(PI.toFloat() * 1.85f + band.phase * 5f + t * 1.2f) * band.amp * unit
            val endY = baseY - (headX / w - 0.5f) * 32f * unit + endWave
            drawWindCurl(Offset(headX, endY), band.curlR * unit, band.stroke * unit, ribbonColor.copy(alpha = alpha))
        }
    }
}

private fun DrawScope.drawWindCurl(anchor: Offset, radius: Float, strokeWidth: Float, color: Color) {
    val curl = Path()
    val steps = 14
    for (s in 0..steps) {
        val u = s / steps.toFloat()
        val ang = PI.toFloat() * 0.5f - u * PI.toFloat() * 1.65f
        val r = radius * (1f - u * 0.62f)
        val cx = anchor.x + cos(ang) * r
        val cy = anchor.y - radius + sin(ang) * r
        if (s == 0) curl.moveTo(anchor.x, anchor.y) else curl.lineTo(cx, cy)
    }
    drawPath(curl, color, style = Stroke(width = strokeWidth * 0.9f, cap = StrokeCap.Round))
}

private fun DrawScope.drawWindLeavesAndMotes(t: Float, unit: Float, biome: PondBiomeSpec) {
    val palette = listOf(
        biome.flora.canopyTip,
        biome.flora.canopyLight,
        biome.mid.blossom,
        biome.mid.petal
    )
    repeat(16) { i ->
        val speed = 0.16f + (i % 4) * 0.045f
        val px = wrap01(hash01(i * 43 + 17) + t * speed) * size.width
        val py = wrap01(hash01(i * 59 + 13) - t * speed * 0.18f + sin(t * 2.2f + i * 0.9f) * 0.025f) * size.height
        val pulse = 0.45f + 0.55f * sin(t * 2.4f + i * 1.3f)
        val r = (0.85f + (i % 3) * 0.35f) * unit
        drawLine(
            color = Color(0xFFFFFCE6).copy(alpha = 0.45f * pulse),
            start = Offset(px - 6f * unit, py + 1.5f * unit),
            end = Offset(px, py),
            strokeWidth = r,
            cap = StrokeCap.Round
        )
    }
    repeat(14) { i ->
        val speed = 0.20f + (i % 4) * 0.055f
        val u = wrap01(hash01(i * 53 + 29) + t * speed)
        val lx = (-0.08f + u * 1.16f) * size.width
        val arc = sin(u * PI.toFloat() * 2.2f + i) * 22f * unit
        val ly = wrap01(hash01(i * 37 + 19) - t * speed * 0.16f) * size.height + arc
        val flutter = (0.35f + 0.65f * kotlin.math.abs(cos(t * 4.2f + i * 1.7f)))
        val col = palette[i % palette.size].copy(alpha = 0.82f)
        withTransform({
            translate(lx, ly)
            rotate(t * (95f + i * 18f) + i * 47f, Offset.Zero)
            scale(1f, flutter, Offset.Zero)
        }) {
            if (i % 3 != 0 && !biome.isSnow) {
                val len = (7.2f + (i % 3) * 2.0f) * unit
                val wid = len * 0.42f
                val leaf = Path().apply {
                    moveTo(-len * 0.5f, 0f)
                    quadraticTo(0f, -wid, len * 0.5f, 0f)
                    quadraticTo(0f, wid, -len * 0.5f, 0f)
                    close()
                }
                drawPath(leaf, col)
            } else {
                val rx = (3.4f + (i % 2) * 1.1f) * unit
                val ry = (2.0f + (i % 2) * 0.5f) * unit
                drawOval(col, Offset(-rx, -ry), Size(rx * 2f, ry * 2f))
            }
        }
    }
}

private data class WindBand(
    val yNorm: Float,
    val lengthNorm: Float,
    val speed: Float,
    val phase: Float,
    val amp: Float,
    val stroke: Float,
    val maxAlpha: Float,
    val withCurl: Boolean,
    val curlR: Float
)

private val WIND_BANDS = listOf(
    WindBand(0.24f, 0.46f, 0.24f, 0.08f, 9f, 1.55f, 0.34f, withCurl = true, curlR = 11f),
    WindBand(0.39f, 0.38f, 0.29f, 0.42f, 7f, 1.25f, 0.26f, withCurl = false, curlR = 8f),
    WindBand(0.54f, 0.52f, 0.22f, 0.71f, 11f, 1.65f, 0.36f, withCurl = true, curlR = 13f),
    WindBand(0.68f, 0.36f, 0.31f, 0.26f, 7f, 1.20f, 0.24f, withCurl = false, curlR = 8f),
    WindBand(0.81f, 0.44f, 0.26f, 0.59f, 8f, 1.35f, 0.28f, withCurl = true, curlR = 10f)
)

internal fun wrap01(value: Float): Float = ((value % 1f) + 1f) % 1f
