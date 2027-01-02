@file:Suppress("MagicNumber") // 5-plane flat-geometric renderer, ground strata, petals, and readability veils.

package io.github.bahuauddimitri.bercail.core.designsystem.brume

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcColors
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcMoment
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

internal data class PondFrame(
    val seconds: Float,
    val ground: BcPondGround,
    val weather: BcWeather,
    val spotIndex: Int,
    val moment: BcMoment,
    val duckTapAt: Float = NO_TAP,
    val frogTapAt: Float = NO_TAP,
    val waterTapAt: Float = NO_TAP,
    val waterTapX: Float = 0.5f,
    val waterTapY: Float = 0.5f
)

internal fun DrawScope.drawPond(
    frame: PondFrame,
    comp: PondComposition,
    rightVeil: Boolean = true,
    snowShelf: Rect = Rect.Zero
) {
    val biome = biomeSpecFor(frame.ground)
    val sun = sunVectorFor(biome, frame.moment)
    val t = frame.seconds
    val frog = frogPoseAt(frame, comp, biome)
    val duck = duckPoseAt(frame, comp, biome, frog.cx, frog.cy)

    drawFlatGround(t, comp, biome, frame.weather)
    drawFishSchool(t, comp, biome)
    drawMicroDetails(t, comp.microDetails, biome, frame.weather)
    drawShoreFraming(t, comp, biome, frame.weather)
    drawPadsOrStones(t, comp, biome)
    drawCanopyFraming(t, comp, biome, frame.weather, sun, shadowsOnly = true)
    if (biome.isSnow || (!biome.isWater && frame.weather == BcWeather.Snow)) {
        val duckPt = Offset(duck.cx * size.width, duck.cy * size.height)
        val frogPt = Offset(frog.cx * size.width, frog.cy * size.height)
        drawSnowFootprints(duckPt, duck.headingDeg, frogPt, frog.facingDeg)
    }
    drawFlatDuck(t, duck, biome)
    drawFlatFrog(t, frog, biome)
    drawPondInsect(t, comp, biome, frame.weather)
    drawCanopyFraming(t, comp, biome, frame.weather, sun, shadowsOnly = false)
    drawDriftingPetals(t, comp, biome, frame.weather)
    drawTapWaterRipple(frame, biome)
    drawPondAtmosphereGlue(frame, biome)
    drawPondWeather(t, biome, frame.weather, snowShelf)
    drawPondVeils(rightVeil)
}

private fun DrawScope.drawFlatGround(t: Float, comp: PondComposition, biome: PondBiomeSpec, weather: BcWeather) {
    val w = size.width
    val h = size.height
    val unit = w / 360f
    val grad = Brush.verticalGradient(
        0f to biome.ground.top,
        0.42f to biome.ground.mid,
        0.72f to biome.ground.deep,
        1f to biome.ground.bottom
    )
    drawRect(grad)
    CONTOUR_RINGS.forEach { ring ->
        val pulse = if (biome.isWater) sin(t * 0.45f + ring.rx * 8f) * 3f * unit else 0f
        val rx = ring.rx * w + pulse
        val ry = ring.ry * h + pulse
        withTransform({
            translate(ring.cx * w, ring.cy * h)
            rotate(ring.deg, Offset.Zero)
        }) {
            drawOval(biome.ground.contour, Offset(-rx, -ry), Size(rx * 2f, ry * 2f))
        }
    }
    when {
        biome.isWater -> drawWaterFloorDetails(t, comp, biome, weather, unit)
        biome.isSnow -> drawSnowFloorDetails(t, comp, unit)
        else -> drawGladeFloorDetails(t, comp, biome, weather, unit)
    }
}

private fun DrawScope.drawWaterFloorDetails(
    t: Float,
    comp: PondComposition,
    biome: PondBiomeSpec,
    weather: BcWeather,
    unit: Float
) {
    val w = size.width
    val h = size.height
    comp.submerged.forEach { st ->
        val rx = st.rxNorm * w
        val ry = st.ryNorm * w
        withTransform({
            translate(st.cx * w, st.cy * h)
            rotate(st.rotDeg, Offset.Zero)
        }) {
            drawOval(biome.shadow.copy(alpha = 0.36f), Offset(-rx, -ry), Size(rx * 2f, ry * 2f))
        }
    }
    val kelpColor = biome.flora.canopyDeep.copy(alpha = 0.48f)
    comp.kelps.forEach { k ->
        val x = k.cx * w
        val y = k.cy * h
        val kh = k.heightNorm * h
        val sw = sin(t * 1.15f + k.phase) * 12f * unit
        val path = Path().apply {
            moveTo(x, y)
            quadraticTo(x + sw, y - kh * 0.5f, x + sw * 1.3f, y - kh)
        }
        drawPath(path, kelpColor, style = Stroke(4.5f * unit, cap = StrokeCap.Round))
    }
    val windy = weather == BcWeather.Wind
    comp.shimmers.forEach { sh ->
        val pulse = 0.5f + 0.5f * sin(t * (if (windy) 2.4f else 1.1f) + sh.phase)
        val drift = if (windy) {
            wrap01(sh.cx + t * 0.18f) * w - sh.cx * w
        } else {
            sin(t * 0.5f + sh.phase) * 6f * unit
        }
        val x = sh.cx * w + drift
        val y = sh.cy * h
        val len = sh.lenNorm * w * if (windy) 1.75f else 1f
        val tiltY = if (windy) -3.5f * unit else 0f
        drawLine(
            biome.ground.shimmer.copy(alpha = (if (windy) 0.28f else 0.14f) * pulse),
            Offset(x, y),
            Offset(x + len, y + tiltY),
            (if (windy) 1.55f else 1.3f) * unit,
            StrokeCap.Round
        )
    }
    if (weather == BcWeather.Rain) {
        drawRainSurfaceRings(t, biome.mid.ripple, unit)
    }
}

private fun DrawScope.drawRainSurfaceRings(t: Float, rippleColor: Color, unit: Float) {
    repeat(10) { i ->
        val p = wrap01(t * (0.78f + (i % 3) * 0.14f) + i * 0.19f)
        val rx = (0.08f + hash01(i * 41 + 9) * 0.84f) * size.width
        val ry = (0.14f + hash01(i * 59 + 3) * 0.72f) * size.height
        val rad = (3f + p * 20f) * unit
        val alpha = sin(p * PI).toFloat() * 0.44f
        drawCircle(rippleColor.copy(alpha = alpha), rad, Offset(rx, ry), style = Stroke(1.1f * unit))
    }
}

private fun DrawScope.drawSnowFloorDetails(t: Float, comp: PondComposition, unit: Float) {
    val w = size.width
    val h = size.height
    val driftColor = Color(0x0DDAECFF)
    SNOW_DRIFTS.forEach { d ->
        withTransform({
            translate(d.cx * w, d.cy * h)
            rotate(d.deg, Offset.Zero)
        }) {
            drawOval(driftColor, Offset(-d.rx * w, -d.ry * h), Size(d.rx * 2f * w, d.ry * 2f * h))
        }
    }
    comp.shimmers.forEach { sh ->
        val tw = (0.5f + 0.5f * sin(t * 1.8f + sh.phase)).pow(3)
        drawCircle(Color(0xFFF0F8FF).copy(alpha = 0.14f + 0.48f * tw), 1.3f * unit, Offset(sh.cx * w, sh.cy * h))
    }
}

private fun DrawScope.drawGladeFloorDetails(
    t: Float,
    comp: PondComposition,
    biome: PondBiomeSpec,
    weather: BcWeather,
    unit: Float
) {
    val w = size.width
    val h = size.height
    val wind = if (weather == BcWeather.Wind) 2.4f else 1.0f
    val bladeColor = biome.flora.canopyMid.copy(alpha = 0.55f)
    comp.tufts.forEach { tf ->
        val tx = tf.cx * w
        val ty = tf.cy * h
        val gust = if (weather == BcWeather.Wind) windGustAt(t, tf.phase) * 7.5f * unit else 0f
        val sw = sin(t * 1.3f * wind + tf.phase) * 2.5f * wind * unit + gust
        listOf(-3.5f, 0f, 3.5f).forEach { dx ->
            val path = Path().apply {
                moveTo(tx + dx * unit, ty)
                quadraticTo(
                    tx + dx * unit + sw * 0.5f,
                    ty - 6f * tf.scale * unit,
                    tx + dx * 1.5f * unit + sw,
                    ty - 10f * tf.scale * unit
                )
            }
            drawPath(path, bladeColor, style = Stroke(1.6f * unit, cap = StrokeCap.Round))
        }
        if (tf.hasFlower) {
            drawCircle(
                biome.mid.blossom.copy(alpha = 0.72f),
                2.2f * unit,
                Offset(tx + 6f * unit + sw * 0.5f, ty - 7f * tf.scale * unit)
            )
        }
    }
}

private fun DrawScope.drawDriftingPetals(t: Float, comp: PondComposition, biome: PondBiomeSpec, weather: BcWeather) {
    val windMult = if (weather == BcWeather.Wind) 3.2f else 1.0f
    val w = size.width
    val h = size.height
    comp.petals.forEach { p ->
        val px = wrap01(p.baseX + t * p.speed * windMult) * w
        val py = wrap01(p.baseY + t * p.speed * 0.45f + sin(t + p.phase) * 0.008f) * h
        val r = p.rNorm * w
        withTransform({
            translate(px, py)
            rotate(p.rotDeg + t * (if (weather == BcWeather.Wind) 75f else 18f), Offset.Zero)
        }) {
            drawOval(biome.mid.petal.copy(alpha = 0.72f), Offset(-r * 1.45f, -r * 0.82f), Size(r * 2.9f, r * 1.64f))
        }
    }
}

private fun DrawScope.drawTapWaterRipple(frame: PondFrame, biome: PondBiomeSpec) {
    if (!biome.isWater) return
    val age = frame.seconds - frame.waterTapAt
    if (age !in 0f..1.05f) return
    val p = age / 1.05f
    val unit = size.width / 360f
    val pt = Offset(frame.waterTapX * size.width, frame.waterTapY * size.height)
    val alpha = sin(p * PI).toFloat() * 0.68f
    val style = BrokenRingStyle(1.5f * unit, biome.mid.ripple.copy(alpha = alpha), 0.90f)
    drawBrokenRing(pt, (8f + p * 40f) * unit, p * 68f, style)
}

private fun DrawScope.drawPondVeils(rightVeil: Boolean) {
    val topH = 185.dp.toPx().coerceAtMost(size.height)
    drawRect(
        brush = Brush.verticalGradient(
            0f to BcColors.nightTop.copy(alpha = 0.44f),
            0.65f to BcColors.nightTop.copy(alpha = 0.14f),
            1f to Color.Transparent,
            endY = topH
        ),
        size = size.copy(height = topH)
    )
    val footH = 145.dp.toPx().coerceAtMost(size.height)
    drawRect(
        brush = Brush.verticalGradient(
            0f to Color.Transparent,
            1f to BcColors.nightTop.copy(alpha = 0.42f),
            startY = size.height - footH,
            endY = size.height
        ),
        topLeft = Offset(0f, size.height - footH),
        size = size.copy(height = footH)
    )
    if (!rightVeil) return
    val rightW = 130.dp.toPx().coerceAtMost(size.width)
    val startX = size.width - rightW
    drawRect(
        brush = Brush.horizontalGradient(
            0f to Color.Transparent,
            0.45f to BcColors.nightTop.copy(alpha = 0.12f),
            1f to BcColors.nightTop.copy(alpha = 0.30f),
            startX = startX,
            endX = size.width
        ),
        topLeft = Offset(startX, 0f),
        size = size.copy(width = rightW)
    )
}

private data class ContourOval(val cx: Float, val cy: Float, val rx: Float, val ry: Float, val deg: Float)

private val CONTOUR_RINGS = listOf(
    ContourOval(0.43f, 0.54f, 0.62f, 0.33f, -10f),
    ContourOval(0.42f, 0.53f, 0.42f, 0.23f, -8f),
    ContourOval(0.39f, 0.52f, 0.27f, 0.15f, -5f)
)

private val SNOW_DRIFTS = listOf(
    ContourOval(0.26f, 0.37f, 0.39f, 0.06f, -14f),
    ContourOval(0.67f, 0.65f, 0.42f, 0.07f, -12f),
    ContourOval(0.31f, 0.79f, 0.33f, 0.05f, -10f)
)
