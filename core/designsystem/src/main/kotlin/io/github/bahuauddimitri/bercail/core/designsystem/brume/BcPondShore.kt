@file:Suppress("MagicNumber") // Anchored mossy banks, faceted boulders, mossy logs, and swaying reeds.

package io.github.bahuauddimitri.bercail.core.designsystem.brume

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal data class BoulderSpec(val cx: Float, val cy: Float, val rx: Float, val ry: Float, val rotDeg: Float)

internal fun DrawScope.drawShoreFraming(t: Float, comp: PondComposition, biome: PondBiomeSpec, weather: BcWeather) {
    val unit = size.width / 360f
    val heavyLeft = comp.heavyTopRight
    val lx = if (heavyLeft) 0f else size.width
    val rx = if (heavyLeft) size.width else 0f
    val s = if (heavyLeft) 1f else -1f
    val reachX = when (comp.macroLayout) {
        PondMacroLayout.Cove -> 156f * unit
        PondMacroLayout.Strait -> 124f * unit
        PondMacroLayout.Archipelago -> 112f * unit
    }
    val reachY = when (comp.macroLayout) {
        PondMacroLayout.Cove -> 184f * unit
        PondMacroLayout.Strait -> 148f * unit
        PondMacroLayout.Archipelago -> 134f * unit
    }
    drawHeavyCornerBank(t, lx, s, reachX, reachY, comp.macroLayout, biome, weather, unit)
    if (comp.macroLayout != PondMacroLayout.Strait) {
        drawLightCornerBank(t, rx, -s, biome, weather, unit)
    }
    if (comp.macroLayout == PondMacroLayout.Strait) {
        drawSideOutcrop(t, lx, size.height * 0.49f, s, biome, weather, unit)
    }
}

private fun DrawScope.drawHeavyCornerBank(
    t: Float,
    lx: Float,
    s: Float,
    reachX: Float,
    reachY: Float,
    layout: PondMacroLayout,
    biome: PondBiomeSpec,
    weather: BcWeather,
    unit: Float
) {
    val h = size.height
    drawMossyCornerBank(lx, s, reachX, reachY, biome)
    if (biome.isWater) {
        val ringStyle = BrokenRingStyle(1.2f * unit, biome.mid.ripple.copy(alpha = 0.28f), 0.90f)
        drawBrokenRing(Offset(lx + s * 22f * unit, h - 54f * unit), 56f * unit, t * 4.5f, ringStyle)
    }
    val mainRock = BoulderSpec(lx + s * 16f * unit, h - 32f * unit, 46f * unit, 34f * unit, s * -13f)
    val lowRock = BoulderSpec(lx + s * 60f * unit, h - 10f * unit, 32f * unit, 22f * unit, s * 10f)
    val topRock = BoulderSpec(lx + s * 14f * unit, h - reachY * 0.60f, 19f * unit, 14f * unit, s * 20f)
    drawFacetedBoulder(mainRock, biome, shadowOnly = true)
    drawFacetedBoulder(lowRock, biome, shadowOnly = true)
    if (layout != PondMacroLayout.Archipelago) {
        drawMossyLog(Offset(lx + s * 102f * unit, h - 18f * unit), 86f * unit, 20f * unit, s * -18f, biome, unit)
    }
    drawReedFan(
        origin = Offset(lx + s * 12f * unit, h - reachY * 0.68f),
        dirX = s,
        scale = 0.86f * unit,
        t = t,
        biome = biome,
        weather = weather,
        phase = 0.4f,
        withCattail = true
    )
    drawFacetedBoulder(mainRock, biome, shadowOnly = false)
    drawFacetedBoulder(lowRock, biome, shadowOnly = false)
    drawFacetedBoulder(topRock, biome, shadowOnly = false)
    drawShoreBlossom(Offset(lx + s * 46f * unit, h - 74f * unit), 7.8f * unit, biome)
    drawShoreBlossom(Offset(lx + s * 72f * unit, h - 50f * unit), 6.0f * unit, biome)
}

private fun DrawScope.drawLightCornerBank(
    t: Float,
    rx: Float,
    dirX: Float,
    biome: PondBiomeSpec,
    weather: BcWeather,
    unit: Float
) {
    val h = size.height
    drawMossyCornerBank(rx, dirX, 72f * unit, 102f * unit, biome)
    drawReedFan(
        origin = Offset(rx + dirX * 10f * unit, h - 70f * unit),
        dirX = dirX,
        scale = 0.66f * unit,
        t = t,
        biome = biome,
        weather = weather,
        phase = 2.2f,
        withCattail = false
    )
    val rock = BoulderSpec(rx + dirX * 14f * unit, h - 28f * unit, 30f * unit, 24f * unit, -dirX * 14f)
    drawFacetedBoulder(rock, biome, shadowOnly = true)
    drawFacetedBoulder(rock, biome, shadowOnly = false)
}

private fun DrawScope.drawMossyCornerBank(
    originX: Float,
    dirX: Float,
    reachX: Float,
    reachY: Float,
    biome: PondBiomeSpec
) {
    val h = size.height
    withTransform({
        translate(originX, h)
        if (dirX < 0f) scale(-1f, 1f, Offset.Zero)
    }) {
        if (biome.isWater) {
            drawPath(cornerCurvePath(reachX + 26f, reachY + 22f, 0.35f, 0.92f, 0.50f), biome.bank.shallow)
        }
        drawPath(cornerCurvePath(reachX + 8f, reachY + 4f, 0.32f, 0.85f, 0.40f), biome.shadow)
        drawPath(cornerCurvePath(reachX, reachY, 0.28f, 0.80f, 0.38f), biome.bank.earth)
        drawPath(cornerCurvePath(reachX - 12f, reachY - 10f, 0.24f, 0.72f, 0.32f), biome.bank.moss)
        withTransform({
            translate(reachX * 0.16f, -reachY * 0.58f)
            rotate(14f, Offset.Zero)
        }) {
            drawOval(
                biome.bank.mossLight,
                Offset(-reachX * 0.12f, -reachY * 0.16f),
                Size(reachX * 0.24f, reachY * 0.32f)
            )
        }
        withTransform({
            translate(reachX * 0.44f, -reachY * 0.22f)
            rotate(20f, Offset.Zero)
        }) {
            drawOval(
                biome.bank.mossLight,
                Offset(-reachX * 0.17f, -reachY * 0.10f),
                Size(reachX * 0.34f, reachY * 0.20f)
            )
        }
    }
}

private fun cornerCurvePath(rx: Float, ry: Float, c1x: Float, c2x: Float, c2y: Float): Path = Path().apply {
    moveTo(0f, 0f)
    lineTo(0f, -ry)
    cubicTo(rx * c1x, -ry + ry * 0.06f, rx * c2x, -ry * c2y, rx, 0f)
    close()
}

private fun DrawScope.drawSideOutcrop(
    t: Float,
    edgeX: Float,
    centerY: Float,
    dirX: Float,
    biome: PondBiomeSpec,
    weather: BcWeather,
    unit: Float
) {
    withTransform({
        translate(edgeX, centerY)
        if (dirX < 0f) scale(-1f, 1f, Offset.Zero)
    }) {
        if (biome.isWater) {
            val style = BrokenRingStyle(1.15f * unit, biome.mid.ripple.copy(alpha = 0.32f), 0.90f)
            drawBrokenRing(Offset(6f * unit, 0f), 38f * unit, t * 4.5f + 70f, style)
            drawOval(biome.bank.shallow, Offset(-36f * unit, -52f * unit), Size(68f * unit, 104f * unit))
        }
        drawOval(biome.shadow, Offset(-21f * unit, -34f * unit), Size(48f * unit, 76f * unit))
        drawOval(biome.bank.earth, Offset(-24f * unit, -36f * unit), Size(44f * unit, 72f * unit))
        drawOval(biome.bank.moss, Offset(-22f * unit, -32f * unit), Size(36f * unit, 60f * unit))
        drawOval(biome.bank.mossLight, Offset(-14f * unit, -24f * unit), Size(22f * unit, 28f * unit))
    }
    val lower = BoulderSpec(edgeX + dirX * 8f * unit, centerY + 14f * unit, 20f * unit, 15f * unit, dirX * 14f)
    val upper = BoulderSpec(edgeX + dirX * 4f * unit, centerY - 14f * unit, 16f * unit, 13f * unit, dirX * -18f)
    drawFacetedBoulder(lower, biome, shadowOnly = true)
    drawFacetedBoulder(upper, biome, shadowOnly = true)
    drawReedFan(
        origin = Offset(edgeX + dirX * 6f * unit, centerY - 2f * unit),
        dirX = dirX,
        scale = 0.74f * unit,
        t = t,
        biome = biome,
        weather = weather,
        phase = 1.3f,
        withCattail = true
    )
    drawFacetedBoulder(lower, biome, shadowOnly = false)
    drawFacetedBoulder(upper, biome, shadowOnly = false)
    drawShoreBlossom(Offset(edgeX + dirX * 14f * unit, centerY - 24f * unit), 5.8f * unit, biome)
}

internal fun DrawScope.drawFacetedBoulder(spec: BoulderSpec, biome: PondBiomeSpec, shadowOnly: Boolean) {
    val rx = spec.rx
    val ry = spec.ry
    withTransform({
        translate(spec.cx, spec.cy)
        rotate(spec.rotDeg, Offset.Zero)
    }) {
        if (shadowOnly) {
            drawPath(boulderPolygonPath(rx * 1.04f, ry * 1.04f, rx * 0.12f, ry * 0.20f), biome.shadow)
            return@withTransform
        }
        val outline = boulderPolygonPath(rx, ry, 0f, 0f)
        val bodyBrush = Brush.linearGradient(
            listOf(biome.bank.rockMid, biome.bank.rockDark),
            start = Offset(-rx, -ry),
            end = Offset(rx, ry)
        )
        drawPath(outline, bodyBrush)
        clipPath(outline) {
            val topFacet = Path().apply {
                moveTo(-rx, -ry)
                lineTo(rx * 0.45f, -ry)
                lineTo(rx * 0.15f, 0f)
                lineTo(-rx * 0.55f, ry * 0.35f)
                lineTo(-rx, ry * 0.10f)
                close()
            }
            drawPath(topFacet, biome.bank.rockLight)
            val speckColor = biome.bank.rockSpeck.copy(alpha = 0.40f)
            drawCircle(speckColor, rx * 0.055f, Offset(-0.40f * rx, -0.30f * ry))
            drawCircle(speckColor, rx * 0.038f, Offset(-0.15f * rx, -0.50f * ry))
            drawCircle(speckColor, rx * 0.045f, Offset(0.22f * rx, -0.10f * ry))
            drawCircle(speckColor, rx * 0.040f, Offset(-0.20f * rx, 0.25f * ry))
            val moss = biome.flora.logMoss.copy(alpha = 0.92f)
            drawCircle(moss, rx * 0.28f, Offset(0.42f * rx, -0.24f * ry))
            drawCircle(moss, rx * 0.22f, Offset(0.22f * rx, -0.40f * ry))
            drawCircle(moss, rx * 0.20f, Offset(0.58f * rx, -0.05f * ry))
        }
    }
}

private fun boulderPolygonPath(rx: Float, ry: Float, ox: Float, oy: Float): Path {
    val pts = BOULDER_POINTS
    return Path().apply {
        for (i in pts.indices) {
            val p0 = pts[i]
            val p1 = pts[(i + 1) % pts.size]
            val mx = ((p0.first + p1.first) * 0.5f) * rx + ox
            val my = ((p0.second + p1.second) * 0.5f) * ry + oy
            if (i == 0) moveTo(mx, my) else quadraticTo(p0.first * rx + ox, p0.second * ry + oy, mx, my)
        }
        val first = pts[0]
        val second = pts[1]
        quadraticTo(
            first.first * rx + ox,
            first.second * ry + oy,
            ((first.first + second.first) * 0.5f) * rx + ox,
            ((first.second + second.second) * 0.5f) * ry + oy
        )
        close()
    }
}

private fun DrawScope.drawMossyLog(
    center: Offset,
    len: Float,
    thick: Float,
    rotDeg: Float,
    biome: PondBiomeSpec,
    unit: Float
) {
    val corner = CornerRadius(thick * 0.5f, thick * 0.5f)
    withTransform({
        translate(center.x, center.y)
        rotate(rotDeg, Offset.Zero)
    }) {
        drawRoundRect(
            biome.shadow,
            Offset(-len * 0.5f + 5f * unit, -thick * 0.5f + 8f * unit),
            Size(len, thick),
            corner
        )
        val brush = Brush.verticalGradient(listOf(biome.flora.logMid, biome.flora.logDark), -thick * 0.5f, thick * 0.5f)
        drawRoundRect(brush, Offset(-len * 0.5f, -thick * 0.5f), Size(len, thick), corner)
        val grain = biome.flora.logGrain.copy(alpha = 0.55f)
        drawLine(
            grain,
            Offset(-len * 0.34f, -thick * 0.16f),
            Offset(len * 0.08f, -thick * 0.16f),
            1.4f * unit,
            StrokeCap.Round
        )
        drawLine(
            grain,
            Offset(-len * 0.10f, thick * 0.14f),
            Offset(len * 0.32f, thick * 0.14f),
            1.4f * unit,
            StrokeCap.Round
        )
        drawOval(
            biome.bank.rockLight.copy(alpha = 0.45f),
            Offset(len * 0.32f, -thick * 0.42f),
            Size(thick * 0.48f, thick * 0.84f)
        )
        drawOval(biome.flora.logMoss, Offset(-len * 0.36f, -thick * 0.52f), Size(len * 0.28f, thick * 0.64f))
        drawOval(biome.flora.logMoss, Offset(-len * 0.20f, -thick * 0.50f), Size(len * 0.20f, thick * 0.48f))
        drawOval(biome.flora.logMoss, Offset(len * 0.04f, -thick * 0.42f), Size(len * 0.24f, thick * 0.56f))
    }
}

private fun DrawScope.drawReedFan(
    origin: Offset,
    dirX: Float,
    scale: Float,
    t: Float,
    biome: PondBiomeSpec,
    weather: BcWeather,
    phase: Float,
    withCattail: Boolean
) {
    val wind = if (weather == BcWeather.Wind) 2.6f else 1.0f
    withTransform({
        translate(origin.x, origin.y)
        if (dirX < 0f) scale(-1f, 1f, Offset.Zero)
        scale(scale, scale, Offset.Zero)
    }) {
        REED_BLADES.forEachIndexed { i, (baseAng, len) ->
            val gust = if (weather == BcWeather.Wind) windGustAt(t, phase + i * 0.3f) else 0f
            val sway = sin(t * 1.35f * wind + phase + i * 0.7f) * 0.075f * wind + gust * 0.24f * dirX
            val ang = baseAng + sway
            val ex = cos(ang) * len
            val ey = sin(ang) * len
            val mx = cos(ang - 0.12f) * len * 0.52f
            val my = sin(ang - 0.12f) * len * 0.52f
            val shadow = Path().apply {
                moveTo(4f, 5f)
                quadraticTo(mx + 5f, my + 4f, ex + 5f, ey + 7f)
                quadraticTo(mx + 2f, my + 9f, 4f, 8f)
                close()
            }
            drawPath(shadow, biome.shadow)
            val blade = Path().apply {
                moveTo(0f, -3.2f)
                quadraticTo(mx, my - 3.6f, ex, ey)
                quadraticTo(mx, my + 2.6f, 0f, 3.2f)
                close()
            }
            val brush = Brush.linearGradient(
                listOf(biome.flora.reedDark, biome.flora.reedLight),
                Offset.Zero,
                Offset(ex, ey)
            )
            drawPath(blade, brush)
            if (withCattail && i == 1) {
                withTransform({
                    translate(cos(ang) * len * 0.78f, sin(ang) * len * 0.78f)
                    rotate(ang * (180f / PI.toFloat()), Offset.Zero)
                }) {
                    drawRoundRect(
                        biome.flora.cattail,
                        Offset(-7.5f, -3.6f),
                        Size(15f, 7.2f),
                        CornerRadius(3.6f, 3.6f)
                    )
                    drawRoundRect(
                        Color.White.copy(alpha = 0.16f),
                        Offset(-5.5f, -2.4f),
                        Size(11f, 2.0f),
                        CornerRadius(1f, 1f)
                    )
                }
            }
        }
    }
}

internal fun DrawScope.drawShoreBlossom(center: Offset, radius: Float, biome: PondBiomeSpec) {
    withTransform({ translate(center.x, center.y) }) {
        drawCircle(biome.shadow, radius * 0.85f, Offset(radius * 0.25f, radius * 0.35f))
        repeat(5) { i ->
            val deg = i * 72f
            withTransform({ rotate(deg, Offset.Zero) }) {
                drawOval(
                    biome.mid.blossom,
                    Offset(radius * 0.03f, -radius * 0.28f),
                    Size(radius * 0.90f, radius * 0.56f)
                )
            }
        }
        drawCircle(Color(0xFFFFE8A8), radius * 0.24f, Offset.Zero)
    }
}

private val REED_BLADES = listOf(
    -0.62f to 54f,
    -0.28f to 68f,
    0.04f to 60f,
    0.34f to 48f,
    0.62f to 38f
)

private val BOULDER_POINTS = listOf(
    -0.95f to -0.10f,
    -0.62f to -0.82f,
    0.18f to -0.96f,
    0.88f to -0.45f,
    0.98f to 0.24f,
    0.52f to 0.88f,
    -0.34f to 0.94f,
    -0.90f to 0.52f
)
