@file:Suppress("MagicNumber") // Flat-geometric living companions: top-down frog and duck with tufts.

package io.github.bahuauddimitri.bercail.core.designsystem.brume

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

internal fun DrawScope.drawFlatFrog(t: Float, frog: FrogPose, biome: PondBiomeSpec) {
    val unit = size.width / 360f
    val fx = frog.cx * size.width
    val fy = frog.cy * size.height
    val bob = if (!biome.isWater || frog.mode == FrogMode.Jump) 0f else sin(t * 1.15f) * 1.5f * unit
    if (frog.mode == FrogMode.Kick && biome.isWater) {
        drawKickingFrog(t, Offset(fx, fy + bob), frog.facingDeg, biome, unit)
        return
    }
    if (frog.mode == FrogMode.Tongue && frog.tongueProgress > 0.01f) {
        val tx = fx + (frog.tongueTipX * size.width - fx) * frog.tongueProgress
        val ty = fy + (frog.tongueTipY * size.height - fy) * frog.tongueProgress
        drawLine(biome.life.frogCheek, Offset(fx, fy + bob), Offset(tx, ty), 3.4f * unit, StrokeCap.Round)
        drawCircle(biome.life.frogCheek, 2.8f * unit, Offset(tx, ty))
    }
    val lift = frog.jumpArc * 28f * unit
    val shScale = 1f - frog.jumpArc * 0.28f
    val shadowTopLeft = Offset(
        fx + (3f + frog.jumpArc * 8f - 17f * shScale) * unit,
        fy + bob + (5f + frog.jumpArc * 14f - 14f * shScale) * unit
    )
    drawOval(biome.shadow, shadowTopLeft, Size(34f * shScale * unit, 28f * shScale * unit))
    drawPerchedFrogBody(t, Offset(fx, fy + bob - lift), frog, biome, unit)
}

private fun DrawScope.drawPerchedFrogBody(t: Float, center: Offset, frog: FrogPose, biome: PondBiomeSpec, unit: Float) {
    val breathe = sin(t * 2.1f)
    val sx = if (frog.mode == FrogMode.Jump) 1f - frog.jumpArc * 0.20f else 1f + breathe * 0.025f
    val sy = if (frog.mode == FrogMode.Jump) 1f + frog.jumpArc * 0.28f else 1f - breathe * 0.020f
    withTransform({
        translate(center.x, center.y)
        rotate(frog.facingDeg, Offset.Zero)
        scale(sx * unit, sy * unit, Offset.Zero)
    }) {
        listOf(-1f, 1f).forEach { side ->
            withTransform({
                if (frog.mode == FrogMode.Jump) {
                    translate(side * 9.5f, 11f + frog.jumpArc * 8f)
                    rotate(side * -9f, Offset.Zero)
                } else {
                    translate(side * 13.5f, 5f)
                    rotate(side * -26f, Offset.Zero)
                }
            }) {
                val h = if (frog.mode == FrogMode.Jump) 18f else 14.4f
                val w = if (frog.mode == FrogMode.Jump) 8.6f else 10.4f
                drawOval(biome.life.frog, Offset(-w * 0.5f, -h * 0.5f), Size(w, h))
            }
        }
        val bodyOval = Path().apply { addOval(Rect(-16.5f, -13.5f, 16.5f, 16.5f)) }
        drawPath(bodyOval, biome.life.frog)
        drawCircle(biome.life.frog, 5.4f, Offset(-7.6f, -11.5f))
        drawCircle(biome.life.frog, 5.4f, Offset(7.6f, -11.5f))
        clipPath(bodyOval) {
            drawCircle(biome.life.frogLight.copy(alpha = 0.50f), 12.5f, Offset(-5f, -4f))
        }
        val spotColor = biome.life.frogSpot.copy(alpha = 0.55f)
        drawOval(spotColor, Offset(-7.3f, 3.4f), Size(5.6f, 4.2f))
        drawOval(spotColor, Offset(2.6f, 5.4f), Size(4.4f, 3.6f))
        val cheek = biome.life.frogCheek.copy(alpha = 0.78f)
        drawOval(cheek, Offset(-13.5f, -7.5f), Size(6f, 4f))
        drawOval(cheek, Offset(7.5f, -7.5f), Size(6f, 4f))
        drawFrogFaceDetails(frog.mode == FrogMode.Sleep, breathe, biome)
    }
}

private fun DrawScope.drawFrogFaceDetails(sleeping: Boolean, breathe: Float, biome: PondBiomeSpec) {
    listOf(-1f, 1f).forEach { side ->
        val ex = side * 7.6f
        if (sleeping) {
            drawArc(
                biome.life.frogEye,
                16f,
                148f,
                useCenter = false,
                topLeft = Offset(ex - 2.6f, -14.0f),
                size = Size(5.2f, 5.2f),
                style = Stroke(1.6f, cap = StrokeCap.Round)
            )
        } else {
            drawCircle(biome.life.frogEye, 2.2f, Offset(ex, -12.0f))
            drawCircle(Color.White, 0.8f, Offset(ex - 0.7f, -12.7f))
        }
    }
    if (sleeping) {
        val br = 4.4f + (breathe * 0.5f + 0.5f) * 2.7f
        val by = -19.5f - br * 0.2f
        drawCircle(Color(0x57DCF8FF), br, Offset(4.5f, by))
        drawCircle(Color(0xD1FFFFFF), br * 0.28f, Offset(4.5f - br * 0.3f, by - br * 0.3f))
    }
}

private fun DrawScope.drawKickingFrog(t: Float, center: Offset, facingDeg: Float, biome: PondBiomeSpec, unit: Float) {
    val kick = sin(t * 11f)
    withTransform({
        translate(center.x, center.y)
        rotate(facingDeg, Offset.Zero)
        scale(unit, unit, Offset.Zero)
    }) {
        val foam = Color(0xC7E2FAFF)
        drawCircle(foam, 5.0f, Offset(-7f + kick * 1.8f, 22f))
        drawCircle(foam, 6.5f, Offset(kick * 1.8f, 25f))
        drawCircle(foam, 5.0f, Offset(7f + kick * 1.8f, 22f))
        drawCircle(foam, 3.8f, Offset(kick * 3f, 29f))
        listOf(-1f, 1f).forEach { side ->
            withTransform({
                translate(side * 7.5f, 12f)
                rotate(side * (14f + kick * 26f), Offset.Zero)
            }) {
                drawOval(biome.life.frog, Offset(-4.2f, -2f), Size(8.4f, 15f))
            }
        }
        drawOval(biome.life.frog, Offset(-15.5f, -14f), Size(31f, 28f))
        val spot = biome.life.frogSpot.copy(alpha = 0.62f)
        drawOval(spot, Offset(-7.3f, 0.8f), Size(5.6f, 4.4f))
        drawOval(spot, Offset(2.2f, 2.6f), Size(4.6f, 3.8f))
        listOf(-1f, 1f).forEach { side ->
            drawOval(biome.life.beak, Offset(side * 8.5f - 4.5f, -16.2f), Size(9f, 6.4f))
        }
    }
}

internal fun DrawScope.drawFlatDuck(t: Float, duck: DuckPose, biome: PondBiomeSpec) {
    val unit = size.width / 360f
    val dx = duck.cx * size.width
    val dy = duck.cy * size.height
    val center = Offset(dx, dy)
    if (biome.isWater) {
        val rp = wrap01(t * 0.34f)
        val alpha = sin(rp * PI).toFloat() * 0.46f
        val style = BrokenRingStyle(1.2f * unit, biome.mid.ripple.copy(alpha = alpha), 0.90f)
        drawBrokenRing(center, (18f + rp * 24f) * unit, duck.headingDeg, style)
        if (duck.splashProgress in 0f..1f) drawDuckSplashDroplets(center, duck.splashProgress, unit)
    }
    withTransform({
        translate(dx, dy)
        rotate(duck.headingDeg + duck.waddleRollDeg, Offset.Zero)
        scale(unit, unit, Offset.Zero)
    }) {
        drawDuckBodyAndHead(duck, biome)
    }
}

private fun DrawScope.drawDuckSplashDroplets(center: Offset, progress: Float, unit: Float) {
    val alpha = (1f - progress).coerceIn(0f, 1f)
    val col = Color(0xFFE8FCFF).copy(alpha = alpha)
    repeat(6) { i ->
        val ang = (i / 6f) * 2f * PI.toFloat() + 0.3f
        val dist = (10f + progress * 34f) * unit
        val r = 2.6f * (1f - progress * 0.4f) * unit
        drawCircle(col, r, Offset(center.x + cos(ang) * dist, center.y + sin(ang) * dist))
    }
}

private fun DrawScope.drawDuckBodyAndHead(duck: DuckPose, biome: PondBiomeSpec) {
    val kick = sin(duck.stepPhase)
    val flap = sin(duck.flapProgress * PI * 3.0).toFloat() * duck.flapProgress
    if (biome.isWater && !duck.sleeping) {
        val wake = biome.mid.ripple.copy(alpha = 0.42f)
        drawLine(wake, Offset(-10f, 18f), Offset(-21f, 40f), 1.35f, StrokeCap.Round)
        drawLine(wake, Offset(10f, 18f), Offset(21f, 40f), 1.35f, StrokeCap.Round)
    }
    drawOval(biome.shadow, Offset(-12.5f, -13.5f), Size(31f, 39f))
    val footYBase = when {
        duck.sleeping -> 9.5f
        biome.isWater -> 16f
        else -> 12f
    }
    listOf(-1f, 1f).forEach { side ->
        val k = if (side < 0f) kick else -kick
        withTransform({
            translate(side * 6.2f, footYBase + k * 3.8f)
            rotate(side * 12f + k * 10f, Offset.Zero)
        }) {
            drawOval(biome.life.beak, Offset(-3.6f, -2.7f), Size(7.2f, 10.4f))
        }
    }
    val wingDeg = 10f + abs(flap) * 38f
    listOf(-1f, 1f).forEach { side ->
        withTransform({
            translate(side * 12f, 2f)
            rotate(side * -wingDeg, Offset.Zero)
        }) {
            drawOval(
                biome.life.duckWing,
                Offset(side * abs(flap) * 3.5f - 4.6f, -9f),
                Size(9.2f, 18f)
            )
        }
    }
    drawOval(biome.life.duck, Offset(-14f, -14f), Size(28f, 34f))
    val tail = Path().apply {
        moveTo(-5.5f, 16.5f)
        lineTo(5.5f, 16.5f)
        lineTo(0f, 23.5f)
        close()
    }
    drawPath(tail, biome.life.duck)
    drawDuckHead(duck, biome)
}

private fun DrawScope.drawDuckHead(duck: DuckPose, biome: PondBiomeSpec) {
    withTransform({
        translate(0f, -8.5f)
        rotate(duck.headTurnDeg, Offset.Zero)
    }) {
        drawOval(biome.life.beak, Offset(-5.8f, -14.2f), Size(11.6f, 8.2f))
        drawOval(Color.White.copy(alpha = 0.24f), Offset(-3.2f, -12.6f), Size(5.0f, 2.2f))
        drawCircle(biome.life.duck, 10.4f, Offset(0f, -1f))
        drawCircle(Color.White.copy(alpha = 0.34f), 4.0f, Offset(-3f, -3f))
        listOf(-2.0f to 3.6f, 0.2f to 4.6f, 2.4f to 3.2f).forEach { (tx, len) ->
            val tuft = Path().apply {
                moveTo(tx, 3.2f)
                quadraticTo(tx + 1.0f, 3.2f + len * 0.6f, tx + 1.8f, 3.2f + len)
            }
            drawPath(tuft, biome.life.frogEye.copy(alpha = 0.65f), style = Stroke(1.2f, cap = StrokeCap.Round))
        }
        listOf(-1f, 1f).forEach { side ->
            val ex = side * 4.4f
            if (duck.sleeping) {
                drawArc(
                    biome.life.frogEye,
                    16f,
                    148f,
                    useCenter = false,
                    topLeft = Offset(ex - 2.0f, -6.6f),
                    size = Size(4.0f, 4.0f),
                    style = Stroke(1.4f, cap = StrokeCap.Round)
                )
            } else {
                drawCircle(biome.life.frogEye, 1.4f, Offset(ex, -5.0f))
            }
        }
    }
}
