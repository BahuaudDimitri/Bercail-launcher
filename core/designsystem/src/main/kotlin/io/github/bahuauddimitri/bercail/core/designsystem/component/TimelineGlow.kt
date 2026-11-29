package io.github.bahuauddimitri.bercail.core.designsystem.component

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.bahuauddimitri.bercail.core.designsystem.motion.bell
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcMoment

// How the line of the day (BcTimeline) lights up where the finger bends it, like a neon filament: the stroke turns to
// the light, thicker and hotter at the apex, over a soft halo. It follows the finger and the wave: nothing runs by
// itself, and nothing more is drawn while the line rests.

/**
 * The light on the line of the day while the finger bends it: brightest under the [finger] (pixels down the line),
 * fading along it, as strong as the wave has risen ([swell], from 0 to 1).
 */
internal class LineLight(val finger: Float, val swell: Float, private val spread: Float) {
    /** How lit the line is [y] pixels down: 1 under the finger of a fully bent line. */
    fun at(y: Float): Float = swell * bell(y - finger, spread)

    /** Where the apex stands, pixels down the line: the stretch made thicker and hotter around the finger. */
    val apex: ClosedFloatingPointRange<Float> get() = (finger - spread * APEX_REACH)..(finger + spread * APEX_REACH)

    /** A stroke in [base] that turns to the light around the finger, then back to [base] further along. */
    fun stroke(base: Color, moment: BcMoment): Brush = alongLine(STROKE_REACH) { y -> moment.lit(base, at(y)) }

    /** The apex: opaque and hot under the finger, gone a little further, so that the line seems to swell there. */
    fun apexStroke(moment: BcMoment): Brush = alongLine(APEX_REACH) { y ->
        val lit = at(y)
        lerp(moment.accent, moment.filament, lit).copy(alpha = lit * lit)
    }

    /** A gradient down the line, [reach] spreads on either side of the finger, in the colour [colorAt] each height. */
    private fun alongLine(reach: Float, colorAt: (Float) -> Color): Brush {
        val from = finger - spread * reach
        val to = finger + spread * reach
        val stops = Array(GRADIENT_STOPS) { i ->
            val share = i / (GRADIENT_STOPS - 1f)
            share to colorAt(from + (to - from) * share)
        }
        return Brush.verticalGradient(*stops, startY = from, endY = to)
    }
}

/** The light of the finger on the line, or nothing while the line rests ([swell] 0): nothing lights up then. */
internal fun Density.lineLight(finger: Float, swell: Float): LineLight? =
    if (swell > 0f) LineLight(finger, swell, LIGHT_SPREAD.toPx()) else null

/**
 * The colour of something drawn in [base] on the line, lit at [light]: it turns to the accent of the moment up to
 * half of the light, then to the [BcMoment.filament], its hot heart.
 */
internal fun BcMoment.lit(base: Color, light: Float): Color {
    val t = light.coerceIn(0f, 1f)
    return if (t < HALF_LIGHT) {
        lerp(base, accent, t / HALF_LIGHT)
    } else {
        lerp(accent, filament, (t - HALF_LIGHT) / (1f - HALF_LIGHT))
    }
}

/**
 * The soft halo of the [light] in the accent, around the bent line, within [along] (pixels down the line), the line
 * standing [lineAt] pixels across at each height. It is made of soft round stamps laid close together along the bend:
 * they add up into a smooth tube of light, with no blur to compute. Then the hot heart of the light, under the finger.
 */
internal fun DrawScope.drawLightHalo(
    light: LineLight,
    moment: BcMoment,
    along: ClosedFloatingPointRange<Float>,
    lineAt: (Float) -> Float
) {
    val spread = HALO_SPREAD.toPx()
    val radius = HALO_RADIUS.toPx()
    val step = HALO_STEP.toPx()
    val stamp = softDisc(moment.accent, radius)
    val bottom = (light.finger + spread * HALO_REACH).coerceAtMost(along.endInclusive)
    var y = (light.finger - spread * HALO_REACH).coerceAtLeast(along.start)
    while (y <= bottom) {
        val alpha = HALO_ALPHA * light.swell * bell(y - light.finger, spread)
        translate(lineAt(y), y) { drawCircle(stamp, radius, Offset.Zero, alpha = alpha) }
        y += step
    }
    if (light.finger in along) {
        val heart = HEART_RADIUS.toPx()
        val alpha = (HEART_ALPHA * light.swell).coerceIn(0f, 1f)
        translate(lineAt(light.finger), light.finger) {
            drawCircle(softDisc(moment.filament, heart), heart, Offset.Zero, alpha = alpha)
        }
    }
}

/** The thicker, hotter stroke at the apex of the [light], over [path]: the line around the finger. */
internal fun DrawScope.drawLightApex(path: Path, light: LineLight, moment: BcMoment) =
    drawPath(path, light.apexStroke(moment), style = Stroke(APEX_WIDTH.toPx(), cap = StrokeCap.Round))

/** A soft disc of [color], close to a Gaussian, of [radius] around the origin: full in the middle, gone at the edge. */
private fun softDisc(color: Color, radius: Float) = Brush.radialGradient(
    *SOFT_DISC.map { (at, alpha) -> at to color.copy(alpha = alpha) }.toTypedArray(),
    center = Offset.Zero,
    radius = radius
)

private const val HALF_LIGHT = 0.5f

/** How far the light reaches along the line: a little tighter than the wave. */
private val LIGHT_SPREAD = 40.dp

/** The stroke turns to the light over 3 spreads on either side of the finger, in 17 steps. */
private const val STROKE_REACH = 3f
private const val GRADIENT_STOPS = 17

/** The apex: 2.6 dp thick, over 1.8 spreads on either side of the finger. */
private const val APEX_REACH = 1.8f
private val APEX_WIDTH = 2.6.dp

/** The halo: stamps of 26 dp every 5 dp, over 2.6 of its own spreads of 44 dp on either side of the finger. */
private val HALO_SPREAD = 44.dp
private const val HALO_REACH = 2.6f
private val HALO_RADIUS = 26.dp
private val HALO_STEP = 5.dp
private const val HALO_ALPHA = 0.2f

/** The hot heart under the finger. */
private val HEART_RADIUS = 16.dp
private const val HEART_ALPHA = 0.45f

/** The profile of a soft disc, from its middle to its edge: how much of its colour is left. */
private val SOFT_DISC = listOf(0f to 1f, 0.2f to 0.82f, 0.4f to 0.48f, 0.6f to 0.2f, 0.8f to 0.05f, 1f to 0f)
