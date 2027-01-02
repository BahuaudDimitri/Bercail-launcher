@file:Suppress("MagicNumber") // Flat-geometric pond wildlife and flora: fish, lily pads, lotus, and insects.

package io.github.bahuauddimitri.bercail.core.designsystem.brume

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

private const val RAD_TO_DEG = (180.0 / PI).toFloat()

internal fun DrawScope.drawFishSchool(t: Float, comp: PondComposition, biome: PondBiomeSpec) {
    if (!biome.isWater) return
    comp.minnows.forEach { drawSinuousFish(t, it, biome.life.minnow, spotColor = null) }
    comp.kois.forEach { drawSinuousFish(t, it, biome.life.koiBody, spotColor = biome.life.koiSpot) }
}

private fun DrawScope.drawSinuousFish(t: Float, fish: PondFishSpec, bodyColor: Color, spotColor: Color?) {
    val fx = wrap01(fish.baseX + t * fish.vx) * size.width
    val driftY = wrap01(fish.baseY + t * fish.vy + sin(t * 0.6f + fish.phase) * 0.02f)
    val fy = (0.20f + driftY * 0.66f) * size.height
    val fishSize = fish.sizeNorm * size.width
    val len = fishSize * 2.35f
    val deg = atan2((fish.vy * size.height).toDouble(), (fish.vx * size.width).toDouble()).toFloat() * RAD_TO_DEG
    val top = Array(5) { Offset.Zero }
    val bot = Array(5) { Offset.Zero }
    for (i in 0..4) {
        val u = i / 4f
        val sx = (0.35f - u) * len
        val sway = sin(t * 4.8f + fish.phase - u * 3.1f) * u * u * fishSize * 0.42f
        val hw = FISH_WIDTHS[i] * fishSize
        top[i] = Offset(sx, sway - hw)
        bot[i] = Offset(sx, sway + hw)
    }
    val body = Path().apply {
        moveTo(top[0].x + fishSize * 0.24f, 0f)
        top.forEach { lineTo(it.x, it.y) }
        for (i in 4 downTo 0) lineTo(bot[i].x, bot[i].y)
        close()
    }
    withTransform({
        translate(fx, fy)
        rotate(deg, Offset.Zero)
    }) {
        if (spotColor != null) drawKoiFins(t, fish.phase, len, fishSize, bodyColor)
        drawPath(body, bodyColor)
        if (spotColor != null) {
            clipPath(body) {
                drawOval(spotColor, Offset(0.06f * len, -fishSize * 0.26f), Size(fishSize * 0.68f, fishSize * 0.52f))
                drawOval(spotColor, Offset(-0.34f * len, -fishSize * 0.24f), Size(fishSize * 0.56f, fishSize * 0.46f))
            }
        }
    }
}

private fun DrawScope.drawKoiFins(t: Float, phase: Float, len: Float, fishSize: Float, color: Color) {
    val fin = sin(t * 3.8f + phase) * 14f
    val finColor = color.copy(alpha = 0.38f)
    listOf(-1f, 1f).forEach { side ->
        withTransform({
            translate(len * 0.12f, side * fishSize * 0.22f)
            rotate(side * (36f + fin), Offset.Zero)
        }) {
            drawOval(
                finColor,
                Offset(-fishSize * 0.34f, side * fishSize * 0.08f - fishSize * 0.15f),
                Size(fishSize * 0.68f, fishSize * 0.30f)
            )
        }
    }
}

internal fun DrawScope.drawPadsOrStones(t: Float, comp: PondComposition, biome: PondBiomeSpec) {
    val unit = size.width / 360f
    comp.pads.forEachIndexed { idx, pad ->
        val cx = pad.cx * size.width
        val cy = pad.cy * size.height
        val r = pad.radiusNorm * size.width
        if (!biome.isWater) {
            val stone = BoulderSpec(cx, cy, r * 0.90f, r * 0.76f, pad.notchDeg * 0.25f)
            drawFacetedBoulder(stone, biome, shadowOnly = true)
            drawFacetedBoulder(stone, biome, shadowOnly = false)
            if (pad.hasLotus) drawShoreBlossom(Offset(cx + r * 0.35f, cy - r * 0.32f), 8.2f * unit, biome)
        } else {
            drawFlatLilyPad(t, idx, Offset(cx, cy), r, pad, biome, unit)
        }
    }
}

private fun DrawScope.drawFlatLilyPad(
    t: Float,
    index: Int,
    center: Offset,
    r: Float,
    pad: PondPad,
    biome: PondBiomeSpec,
    unit: Float
) {
    val bob = sin(t * 1.15f + pad.phase) * 1.5f * unit
    val pt = Offset(center.x, center.y + bob)
    if (index < 2) {
        val rp = wrap01(t * 0.20f + index * 0.45f)
        val alpha = sin(rp * PI).toFloat() * 0.42f
        val style = BrokenRingStyle(1.3f * unit, biome.mid.ripple.copy(alpha = alpha), 0.92f)
        drawBrokenRing(pt, r + 4f * unit + rp * 26f * unit, t * 6f + index * 50f, style)
    }
    val padPath = lilyPadPath(r, pad.notchDeg)
    withTransform({ translate(pt.x + 4f * unit, pt.y + 7f * unit) }) {
        drawPath(padPath, biome.shadow)
    }
    withTransform({ translate(pt.x, pt.y) }) {
        drawPath(padPath, biome.mid.pad)
        clipPath(padPath) {
            drawCircle(biome.mid.padLight.copy(alpha = 0.42f), r * 0.92f, Offset(-r * 0.22f, -r * 0.22f))
        }
        val veinColor = biome.mid.padDark.copy(alpha = 0.30f)
        repeat(4) { v ->
            val deg = pad.notchDeg + 54f + v * 86f
            val rad = deg * (PI.toFloat() / 180f)
            drawLine(
                veinColor,
                Offset(cos(rad) * r * 0.12f, sin(rad) * r * 0.12f),
                Offset(cos(rad) * r * 0.68f, sin(rad) * r * 0.68f),
                1.2f * unit,
                StrokeCap.Round
            )
        }
        if (pad.hasLotus) {
            drawGeometricLotus(Offset(r * 0.12f, -r * 0.08f), r * 0.42f, biome)
        }
    }
}

private fun lilyPadPath(r: Float, notchDeg: Float): Path = Path().apply {
    moveTo(0f, 0f)
    arcTo(Rect(-r, -r, r, r), startAngleDegrees = notchDeg + 11f, sweepAngleDegrees = 338f, forceMoveTo = false)
    close()
}

private fun DrawScope.drawGeometricLotus(center: Offset, r: Float, biome: PondBiomeSpec) {
    val open = biome.mid.lotusOpen
    withTransform({ translate(center.x, center.y) }) {
        repeat(6) { i ->
            withTransform({ rotate(i * 60f + 12f, Offset.Zero) }) {
                val ox = r * (0.38f + open * 0.22f)
                val rx = r * (0.48f + open * 0.14f)
                val ry = r * 0.28f
                drawOval(biome.mid.lotus, Offset(ox - rx, -ry), Size(rx * 2f, ry * 2f))
            }
        }
        repeat(6) { i ->
            withTransform({ rotate(i * 60f + 42f, Offset.Zero) }) {
                val ox = r * (0.24f + open * 0.14f)
                val rx = r * 0.34f
                val ry = r * 0.20f
                drawOval(biome.mid.lotusInner, Offset(ox - rx, -ry), Size(rx * 2f, ry * 2f))
            }
        }
        drawCircle(Color(0xFFF8D482), r * 0.22f, Offset.Zero)
    }
}

internal fun DrawScope.drawPondInsect(t: Float, comp: PondComposition, biome: PondBiomeSpec, weather: BcWeather) {
    if (biome.sleep || weather == BcWeather.Rain || weather == BcWeather.Snow) return
    val unit = size.width / 360f
    val ins = insectPoseAt(t, comp)
    val ix = ins.cx * size.width
    val iy = ins.cy * size.height + sin(t * 4.5f) * 2.4f * unit
    drawOval(biome.shadow.copy(alpha = 0.26f), Offset(ix + 2.5f * unit, iy + 15f * unit), Size(11f * unit, 6f * unit))
    withTransform({
        translate(ix, iy)
        rotate(ins.headingDeg, Offset.Zero)
        scale(unit, unit, Offset.Zero)
    }) {
        if (biome.isWater) {
            drawDragonfly(t, biome.life.insect)
        } else {
            drawButterfly(t, biome.life.butterfly, biome.life.frogEye)
        }
    }
}

private fun DrawScope.drawDragonfly(t: Float, bodyColor: Color) {
    val buzz = sin(t * 42f) * 16f
    val wing = Color.White.copy(alpha = 0.45f)
    listOf(-1f, 1f).forEach { side ->
        withTransform({ rotate(side * (7f + buzz), Offset.Zero) }) {
            drawOval(wing, Offset(if (side < 0f) -16.4f else 0f, -4.2f), Size(16.4f, 4.4f))
            drawOval(wing, Offset(if (side < 0f) -13.6f else 0f, 0.7f), Size(13.6f, 3.6f))
        }
    }
    drawRoundRect(bodyColor, Offset(-1.3f, -7f), Size(2.6f, 15.5f), CornerRadius(1.3f, 1.3f))
    drawCircle(bodyColor, 2.3f, Offset(0f, -7f))
}

private fun DrawScope.drawButterfly(t: Float, wingColor: Color, bodyColor: Color) {
    val flap = 0.32f + 0.68f * abs(sin(t * 9.5f))
    listOf(-1f, 1f).forEach { side ->
        withTransform({ scale(side * flap, 1f, Offset.Zero) }) {
            drawOval(wingColor, Offset(0f, -7.3f), Size(13.6f, 9.6f))
            drawOval(wingColor.copy(alpha = 0.85f), Offset(0.2f, 0.4f), Size(9.6f, 6.8f))
        }
    }
    drawRoundRect(bodyColor, Offset(-1.1f, -5.5f), Size(2.2f, 11f), CornerRadius(1.1f, 1.1f))
}

private val FISH_WIDTHS = floatArrayOf(0.24f, 0.30f, 0.19f, 0.06f, 0.22f)
