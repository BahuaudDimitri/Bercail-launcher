@file:Suppress("MagicNumber") // Antigravity-inspired parallax bokeh snow, snow ledge cap and random bounces.

package io.github.bahuauddimitri.bercail.core.designsystem.brume

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

private val SNOW_SPEEDS = listOf(0.032f, 0.056f, 0.095f)
private val SNOW_RADII = listOf(0.85f, 1.45f, 2.55f)
private val SNOW_ALPHAS = listOf(0.28f, 0.50f, 0.36f)

private data class SnowPose(
    val pt: Offset,
    val alpha: Float,
    val crystal: Boolean,
    val puffPhase: Float = -1f,
    val landPt: Offset = Offset.Zero
)

internal fun DrawScope.drawPondSnow(t: Float, unit: Float, shelf: Rect) {
    val hasShelf = shelf.width > 12f && shelf.top in 4f..size.height
    val inset = shelf.height * 0.42f
    if (hasShelf && shelf.right - inset > shelf.left + inset) {
        drawSnowShelfCap(t, unit, shelf)
    }
    repeat(75) { idx ->
        drawSnowFlake(t, unit, idx, shelf, hasShelf)
    }
}

private fun DrawScope.drawSnowFlake(t: Float, unit: Float, idx: Int, shelf: Rect, hasShelf: Boolean) {
    val layer = idx % 3
    val speed = SNOW_SPEEDS[layer] + (idx % 4) * 0.008f
    val cycleTime = ((idx * 29 + 7) % 100) / 100f + t * speed
    val cycleIdx = floor(cycleTime).toInt()
    val u = wrap01(cycleTime)
    val seed = idx * 31 + cycleIdx * 17
    val swayAmp = (0.014f + layer * 0.011f) * size.width
    val phase = idx * 0.73f
    val tEval = if (hasShelf && u >= 0.80f) t - (u - 0.80f) / speed else t
    val uEval = if (hasShelf && u >= 0.80f) 0.80f else u
    val sway = sin(tEval * (0.45f + layer * 0.18f) + phase) * swayAmp +
        cos(tEval * 0.27f + phase * 1.3f) * swayAmp * 0.45f
    val eddy = sin(tEval * 0.38f + uEval * 3.2f) * 0.022f * size.width
    val x = (hash01(seed + 1) * size.width + sway + eddy + size.width) % size.width
    val inset = shelf.height * 0.42f
    val x0 = shelf.left + inset
    val x1 = shelf.right - inset
    val onShelf = hasShelf && x1 > x0 && x in x0..x1
    val baseAlpha = SNOW_ALPHAS[layer] * (0.78f + 0.22f * sin(t * 0.9f + idx))
    val pose = if (onShelf && u >= 0.80f) {
        val landY = shelf.top - snowCapHeightAt((x - x0) / (x1 - x0), unit)
        shelfLandingPose(u, seed, layer, Offset(x, landY), unit)
    } else {
        val landY = if (onShelf) shelf.top - snowCapHeightAt((x - x0) / (x1 - x0), unit) else size.height
        val yNorm = if (onShelf) u / 0.80f else u
        val bottomFade = if (onShelf) 1f else ((1f - yNorm) / 0.14f).coerceIn(0f, 1f)
        SnowPose(Offset(x, yNorm * landY), (yNorm / 0.08f).coerceIn(0f, 1f) * bottomFade, crystal = true)
    }
    val r = (SNOW_RADII[layer] + (idx % 3) * 0.22f) * unit
    val shown = pose.copy(alpha = baseAlpha * pose.alpha, crystal = pose.crystal && idx % 9 == 2)
    drawFlakeMark(shown, r, layer, t * 0.6f + idx, unit)
}

private fun shelfLandingPose(u: Float, seed: Int, layer: Int, landPt: Offset, unit: Float): SnowPose {
    val b = (u - 0.80f) / 0.20f
    if (hash01(seed + 5) <= 0.35f) {
        return SnowPose(Offset(landPt.x, landPt.y + b * 1.6f * unit), 1f - b, crystal = false)
    }
    val dir = if ((seed and 1) == 0) 1f else -1f
    val vx = dir * (6f + hash01(seed + 9) * 15f) * unit
    val bh = (4.2f + hash01(seed + 13) * 8.5f + layer * 1.5f) * unit
    val firstHop = b < 0.62f
    val hb = if (firstHop) b / 0.62f else (b - 0.62f) / 0.38f
    val damp = if (firstHop) 1f else 0.34f
    val arcY = 4f * hb * (1f - hb) * bh * damp
    val fade = if (firstHop) 1f - b * 0.25f else (1f - hb) * 0.75f
    val puff = if (b < 0.24f) b / 0.24f else -1f
    return SnowPose(Offset(landPt.x + vx * b, landPt.y - arcY), fade, crystal = firstHop, puff, landPt)
}

private fun DrawScope.drawFlakeMark(pose: SnowPose, r: Float, layer: Int, spin: Float, unit: Float) {
    if (layer == 2) {
        val stops = listOf(
            Color.White.copy(alpha = pose.alpha),
            Color(0xFFEAF3FF).copy(alpha = pose.alpha * 0.35f),
            Color.Transparent
        )
        drawCircle(brush = Brush.radialGradient(stops, pose.pt, r * 2.1f), radius = r * 2.1f, center = pose.pt)
    }
    drawCircle(Color.White.copy(alpha = pose.alpha), radius = r * 0.65f, center = pose.pt)
    if (pose.crystal) {
        val arm = r * 1.25f
        repeat(3) { ray ->
            val ang = spin + ray * PI.toFloat() / 3f
            val delta = Offset(cos(ang) * arm, sin(ang) * arm)
            drawLine(Color.White.copy(alpha = pose.alpha * 0.85f), pose.pt - delta, pose.pt + delta, 0.5f * unit)
        }
    }
    if (pose.puffPhase >= 0f) {
        val puffAlpha = (1f - pose.puffPhase) * 0.45f
        val puffY = pose.landPt.y - sin(pose.puffPhase * PI).toFloat() * 3.5f * unit
        val puffDx = (2.2f + pose.puffPhase * 6f) * unit
        drawCircle(Color.White.copy(alpha = puffAlpha), 0.62f * unit, Offset(pose.landPt.x - puffDx, puffY))
        drawCircle(Color.White.copy(alpha = puffAlpha), 0.62f * unit, Offset(pose.landPt.x + puffDx, puffY))
    }
}

private fun DrawScope.drawSnowShelfCap(t: Float, unit: Float, shelf: Rect) {
    val inset = shelf.height * 0.42f
    val x0 = shelf.left + inset
    val x1 = shelf.right - inset
    val span = x1 - x0
    val steps = 24
    val capPath = Path()
    val crestPath = Path()
    for (i in 0..steps) {
        val nx = i.toFloat() / steps
        val px = x0 + nx * span
        val py = shelf.top - snowCapHeightAt(nx, unit)
        if (i == 0) {
            capPath.moveTo(px, shelf.top + 0.8f * unit)
            capPath.lineTo(px, py)
            crestPath.moveTo(px, py)
        } else {
            capPath.lineTo(px, py)
            crestPath.lineTo(px, py)
        }
    }
    capPath.lineTo(x1, shelf.top + 0.8f * unit)
    capPath.close()
    val capBrush = Brush.verticalGradient(
        listOf(Color.White.copy(alpha = 0.90f), Color(0xFFD6E6FA).copy(alpha = 0.72f)),
        startY = shelf.top - 4f * unit,
        endY = shelf.top + 1f * unit
    )
    drawPath(capPath, brush = capBrush)
    drawPath(crestPath, color = Color.White.copy(alpha = 0.82f), style = Stroke(0.75f * unit, cap = StrokeCap.Round))
    repeat(5) { i ->
        val nx = 0.14f + i * 0.18f
        val sx = x0 + nx * span
        val sy = shelf.top - snowCapHeightAt(nx, unit)
        val glint = (0.35f + 0.65f * sin(t * 1.7f + i * 2.3f)).coerceAtLeast(0f)
        drawCircle(Color.White.copy(alpha = 0.75f * glint), radius = 0.85f * unit, center = Offset(sx, sy))
    }
}

private fun snowCapHeightAt(normX: Float, unit: Float): Float {
    val taper = sin(normX * PI).toFloat().coerceIn(0f, 1f)
    return (1.8f + 0.85f * sin(normX * 15f) + 0.45f * cos(normX * 26f + 1.1f)) * unit * taper
}

internal fun hash01(seed: Int): Float = (((seed * 1103515245 + 12345) ushr 16) and 0x7fff) / 32768f
