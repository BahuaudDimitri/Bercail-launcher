@file:Suppress("MagicNumber") // Rain streaks, shelf splashes without static beads, and seasonal wind petals.

package io.github.bahuauddimitri.bercail.core.designsystem.brume

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.floor
import kotlin.math.min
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
        BcWeather.Wind -> drawPondWind(t, unit, biome.season)
        BcWeather.Clear -> Unit
    }
}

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

private fun DrawScope.drawPondWind(t: Float, unit: Float, season: BiomeSeason) {
    val palette = when (season) {
        BiomeSeason.Sakura -> listOf(Color(0xFFFFCCDC), Color(0xFFFFE0EA), Color(0xFFF4B2C6))
        BiomeSeason.Sunset -> listOf(Color(0xFFF6A85E), Color(0xFFFFD498), Color(0xFFDA7656))
        BiomeSeason.Dawn -> listOf(Color(0xFFFFF4E8), Color(0xFFE8F0F8), Color(0xFFF8E4D6))
        BiomeSeason.Twilight -> listOf(Color(0xFFECCCFC), Color(0xFFFFE0CE), Color(0xFFC4B8F4))
        BiomeSeason.Spring -> listOf(Color(0xFFFCF6D6), Color(0xFFC0EA84), Color(0xFFEEF4BA))
        BiomeSeason.Autumn -> listOf(Color(0xFFE27E38), Color(0xFFF0A44A), Color(0xFFC25630))
        BiomeSeason.Winter -> listOf(Color(0xFFECF4FF), Color(0xFFD6E4FC), Color(0xFFF8FCFF))
        else -> listOf(Color(0xFF92D260), Color(0xFFB8E46D), Color(0xFF6EBA7C))
    }
    repeat(10) { i ->
        val px = wrap01(((i * 43 + 17) % 100) / 100f + t * (0.07f + (i % 4) * 0.02f)) * size.width
        val py = ((i * 59 + 13) % 88 + 6) / 100f * size.height + sin(t + i * 0.9f) * 10f * unit
        val pulse = 0.55f + 0.45f * sin(t * 1.7f + i * 1.3f)
        drawCircle(Color(0xFFFFFCE6).copy(alpha = 0.56f * pulse), (0.75f + (i % 3) * 0.3f) * unit, Offset(px, py))
    }
    val petalRx = if (season == BiomeSeason.Winter) 1.8f * unit else 3.0f * unit
    val petalRy = if (season == BiomeSeason.Winter) 1.8f * unit else 1.7f * unit
    repeat(7) { i ->
        val lx = wrap01(((i * 53 + 29) % 100) / 100f + t * (0.12f + (i % 3) * 0.025f)) * size.width
        val ly = wrap01(((i * 37 + 19) % 100) / 100f + sin(t * 1.3f + i) * 0.04f + t * 0.015f) * size.height
        withTransform({
            translate(lx, ly)
            rotate(t * (65f + i * 14f) + i * 50f, Offset.Zero)
        }) {
            val col = palette[i % palette.size].copy(alpha = 0.72f)
            drawOval(col, Offset(-petalRx, -petalRy), Size(petalRx * 2f, petalRy * 2f))
        }
    }
}

internal fun hash01(seed: Int): Float = (((seed * 1103515245 + 12345) ushr 16) and 0x7fff) / 32768f

internal fun wrap01(value: Float): Float = ((value % 1f) + 1f) % 1f
