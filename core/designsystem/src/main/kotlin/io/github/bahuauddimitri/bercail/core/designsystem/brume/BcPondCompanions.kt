@file:Suppress("MagicNumber") // Flat-geometric living companions: mochi pear frog and duck with tufts.

package io.github.bahuauddimitri.bercail.core.designsystem.brume

import androidx.compose.ui.geometry.Offset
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
    val kicking = frog.mode == FrogMode.Kick && biome.isWater
    if (frog.mode == FrogMode.Tongue && frog.tongueProgress > 0.01f) {
        val tx = fx + (frog.tongueTipX * size.width - fx) * frog.tongueProgress
        val ty = fy + (frog.tongueTipY * size.height - fy) * frog.tongueProgress
        drawLine(biome.life.frogCheek, Offset(fx, fy + bob - 6f * unit), Offset(tx, ty), 3.4f * unit, StrokeCap.Round)
        drawCircle(biome.life.frogCheek, 2.8f * unit, Offset(tx, ty))
    }
    val lift = frog.jumpArc * 28f * unit
    if (!kicking) {
        val shScale = 1f - frog.jumpArc * 0.26f
        val shadowTopLeft = Offset(
            fx + (3f + frog.jumpArc * 8f - 16.5f * shScale) * unit,
            fy + bob + (7f + frog.jumpArc * 14f - 15.5f * shScale) * unit
        )
        drawOval(biome.shadow, shadowTopLeft, Size(33f * shScale * unit, 31f * shScale * unit))
    }
    val breathe = sin(t * 2.1f)
    val sx = if (frog.mode == FrogMode.Jump) 1f - frog.jumpArc * 0.18f else 1f + breathe * 0.025f
    val sy = if (frog.mode == FrogMode.Jump) 1f + frog.jumpArc * 0.26f else 1f - breathe * 0.020f
    withTransform({
        translate(fx, fy + bob - lift)
        rotate(if (kicking) -39f else frog.facingDeg, Offset.Zero)
        scale(sx * unit, sy * unit, Offset.Zero)
    }) {
        drawMochiFrogCore(t, frog, breathe, kicking, biome)
    }
}

private fun DrawScope.drawMochiFrogCore(
    t: Float,
    frog: FrogPose,
    breathe: Float,
    kicking: Boolean,
    biome: PondBiomeSpec
) {
    drawMochiFrogFeet(t, frog, kicking, biome)
    val pear = mochiPearPath()
    drawPath(pear, biome.life.frog)
    drawCircle(biome.life.frog, 4.7f, Offset(-7.8f, -10.8f))
    drawCircle(biome.life.frog, 4.7f, Offset(7.8f, -10.8f))
    clipPath(pear) {
        drawOval(biome.life.frogSpot.copy(alpha = 0.32f), Offset(-15f, 6.5f), Size(34f, 14f))
        val bellyScale = 1f + breathe * 0.035f
        val rx = 11.4f * bellyScale
        val ry = 9.4f * bellyScale
        drawOval(biome.life.frogLight.copy(alpha = 0.78f), Offset(-rx, 5.2f - ry), Size(rx * 2f, ry * 2f))
        withTransform({
            translate(-2.5f, 1.5f)
            rotate(-14f, Offset.Zero)
        }) {
            drawOval(Color.White.copy(alpha = 0.16f), Offset(-6.2f, -4.2f), Size(12.4f, 8.4f))
        }
    }
    drawMochiFrogArms(t, frog.mode, breathe, biome)
    drawFrogFaceDetails(frog.mode == FrogMode.Sleep, breathe, biome)
}

private fun DrawScope.drawMochiFrogFeet(t: Float, frog: FrogPose, kicking: Boolean, biome: PondBiomeSpec) {
    if (kicking) {
        val kick = sin(t * 11f)
        val foam = Color(0xC7E2FAFF)
        drawCircle(foam, 4.6f, Offset(-7f + kick * 1.8f, 22f))
        drawCircle(foam, 6.0f, Offset(kick * 1.8f, 25f))
        drawCircle(foam, 4.6f, Offset(7f + kick * 1.8f, 22f))
        drawCircle(foam, 3.4f, Offset(kick * 3f, 29f))
        listOf(-1f, 1f).forEach { side ->
            withTransform({
                translate(side * 6.8f, 13.5f)
                rotate(side * (13f + kick * 24f), Offset.Zero)
            }) {
                drawOval(biome.life.frog, Offset(-3.6f, -1.6f), Size(7.2f, 11.6f))
            }
        }
        return
    }
    listOf(-1f, 1f).forEach { side ->
        withTransform({
            if (frog.mode == FrogMode.Jump) {
                translate(side * 7.5f, 13.5f + frog.jumpArc * 5f)
                rotate(side * -10f, Offset.Zero)
            } else {
                translate(side * 7.4f, 15.2f)
                rotate(side * 19f, Offset.Zero)
            }
        }) {
            if (frog.mode == FrogMode.Jump) {
                drawOval(biome.life.frog, Offset(-3.4f, -3.2f), Size(6.8f, 13.6f))
            } else {
                drawOval(biome.life.frog, Offset(-3.7f, -2.1f), Size(7.4f, 5.4f))
                drawCircle(biome.life.frog, 1.5f, Offset(side * 2.0f, 2.2f))
                drawCircle(biome.life.frog, 1.4f, Offset(-side * 0.5f, 2.7f))
            }
        }
    }
}

private fun DrawScope.drawMochiFrogArms(t: Float, mode: FrogMode, breathe: Float, biome: PondBiomeSpec) {
    val awake = mode == FrogMode.Awake || mode == FrogMode.Tongue
    val waveDeg = if (awake) sin(t * 7.5f) * 20f else 0f
    listOf(-1f, 1f).forEach { side ->
        val waving = awake && side > 0f
        withTransform({
            if (waving) {
                translate(13.6f, -0.6f)
                rotate(-45f + waveDeg, Offset.Zero)
            } else {
                translate(side * 11.4f, 2.2f + breathe * 0.45f)
                rotate(side * -26f, Offset.Zero)
            }
        }) {
            val ox = if (waving) -1.2f else (-side * 1.8f - 4.4f)
            val oy = if (waving) -2.7f else -1.3f
            drawOval(biome.life.frog, Offset(ox, oy), Size(8.8f, 5.4f))
        }
    }
}

private fun DrawScope.drawFrogFaceDetails(sleeping: Boolean, breathe: Float, biome: PondBiomeSpec) {
    val cheek = biome.life.frogCheek.copy(alpha = 0.72f)
    drawOval(cheek, Offset(-12.4f, -7.3f), Size(5.2f, 3.4f))
    drawOval(cheek, Offset(7.2f, -7.3f), Size(5.2f, 3.4f))
    val mouthColor = biome.life.frogEye.copy(alpha = 0.68f)
    if (sleeping) {
        val smile = Path().apply {
            moveTo(-1.8f, -8.0f)
            quadraticTo(0f, -7.1f, 1.8f, -8.0f)
        }
        drawPath(smile, mouthColor, style = Stroke(1.15f, cap = StrokeCap.Round))
    } else {
        drawArc(
            mouthColor,
            14f,
            152f,
            useCenter = false,
            topLeft = Offset(-2.2f, -11.0f),
            size = Size(4.4f, 4.4f),
            style = Stroke(1.15f, cap = StrokeCap.Round)
        )
    }
    listOf(-1f, 1f).forEach { side ->
        val ex = side * 7.8f
        val ey = -11.0f
        if (sleeping) {
            drawArc(
                biome.life.frogEye,
                16f,
                148f,
                useCenter = false,
                topLeft = Offset(ex - 2.4f, ey - 1.9f),
                size = Size(4.8f, 4.8f),
                style = Stroke(1.5f, cap = StrokeCap.Round)
            )
        } else {
            drawCircle(Color(0xD9F6F3DE), 3.0f, Offset(ex, ey))
            drawCircle(biome.life.frogEye, 2.25f, Offset(ex, ey))
            drawCircle(Color.White, 0.85f, Offset(ex - 0.75f, ey - 0.75f))
        }
    }
    if (sleeping) {
        val br = 3.8f + (breathe * 0.5f + 0.5f) * 2.5f
        val by = -16.8f - br * 0.2f
        drawCircle(Color(0x5CDCF8FF), br, Offset(4.2f, by))
        drawCircle(Color(0xD9FFFFFF), br * 0.28f, Offset(4.2f - br * 0.3f, by - br * 0.3f))
    }
}

private fun mochiPearPath(): Path = Path().apply {
    moveTo(0f, -13.2f)
    cubicTo(6.2f, -13.2f, 10.6f, -9.2f, 13.4f, -2.5f)
    cubicTo(16.6f, 4.8f, 16.4f, 13.2f, 9.6f, 15.6f)
    cubicTo(4.2f, 17.2f, -4.2f, 17.2f, -9.6f, 15.6f)
    cubicTo(-16.4f, 13.2f, -16.6f, 4.8f, -13.4f, -2.5f)
    cubicTo(-10.6f, -9.2f, -6.2f, -13.2f, 0f, -13.2f)
    close()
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
