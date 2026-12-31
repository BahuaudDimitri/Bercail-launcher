@file:Suppress("MagicNumber") // Tuned Loona × Disney dot glyphs, blush, stars and aurora wave from the face bench.

package io.github.bahuauddimitri.bercail.core.designsystem.component

import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

private val NOTE_GLYPH = listOf("..###", "..#..", "..#..", ".##..", "###..")
private val STAR_5 = listOf(0 to -1, 0 to 1, -1 to 0, 1 to 0, 0 to 0)

/** Snapshot of face state passed to extra-dot drawing helpers. */
internal data class ExtrasContext(
    val look: FaceLook,
    val variant: FaceVariant,
    val since: Float,
    val orb: Float,
    val x: Float,
    val y: Float,
    val lift: Float,
    val tilt: Float,
    val blush: Float,
    val color: Color,
    val colors: FaceColors,
    val firefly: FireflyPos?
)

/** Draws all Loona × Disney variant extras: stars, musical note, firefly and pastel blush. */
internal fun MutableList<FaceDot>.addLoonaExtras(ctx: ExtrasContext) {
    when (ctx.look) {
        FaceLook.Busy, FaceLook.Done -> addBusyOrDoneExtras(ctx)
        FaceLook.Failed -> if (ctx.variant == FaceVariant.Second) addDizzyStars(ctx)
        else -> Unit
    }
    ctx.firefly?.let { discAt(it.x, it.y, 2, ctx.colors.waiting.copy(alpha = it.alpha * 0.95f)) }
    if (ctx.blush > 0.05f && ctx.orb < 0.25f) addBlush(ctx)
}

/** Busy eureka star, groove musical note, and sprint celebration apex starbursts. */
private fun MutableList<FaceDot>.addBusyOrDoneExtras(ctx: ExtrasContext) {
    when {
        ctx.look == FaceLook.Busy && ctx.variant == FaceVariant.Second -> {
            val cy = ctx.since % 5.2f
            if (cy > 0.2f && cy < 1.55f) {
                val a = sin((cy - 0.2f) / 1.35f * PI.toFloat())
                starAt(-EYE_OFFSET - 0.14f, -0.34f, ctx.colors.gold.copy(alpha = a))
            }
        }

        ctx.look == FaceLook.Busy && ctx.variant == FaceVariant.Third -> {
            val np = (ctx.since * 0.45f) % 1f
            val gx = ((0.68f + sin(np * PI.toFloat() * 2f) * 0.06f) / FACE_PITCH).roundToInt()
            val gy = ((0.02f - np * 0.44f) / FACE_PITCH).roundToInt()
            glyphAt(NOTE_GLYPH, gx, gy, ctx.color.copy(alpha = sin(np * PI.toFloat()) * 0.9f))
        }

        ctx.look == FaceLook.Done && ctx.variant == FaceVariant.Second && ctx.since in 0.26f..1.45f -> {
            val p = (ctx.since - 0.26f) / 1.19f
            val a = sin(p * PI.toFloat())
            starAt(-0.78f, -0.26f - p * 0.08f, ctx.colors.gold.copy(alpha = a * 0.95f))
            starAt(0.78f, -0.22f - p * 0.1f, ctx.colors.waiting.copy(alpha = a * 0.9f))
        }

        else -> Unit
    }
}

/** Three golden stars orbiting above the eyes while dizzy. */
private fun MutableList<FaceDot>.addDizzyStars(ctx: ExtrasContext) {
    val cy = ctx.since % SIGN_CYCLE
    if (cy >= 2.2f) return
    val fade = sin((cy / 2.2f).coerceIn(0f, 1f) * PI.toFloat())
    for (i in 0..2) {
        val ang = ctx.since * 4.2f + i * PI.toFloat() * 2f / 3f
        val sx = cos(ang) * 0.48f
        val sy = -0.34f + sin(ang) * 0.07f
        val alpha = fade * (0.55f + 0.45f * ((sin(ang) + 1f) / 2f))
        starAt(sx, sy, ctx.colors.gold.copy(alpha = alpha))
    }
}

/** Pastel 3-dot rose blush under each eye, rotated with the face tilt. */
private fun MutableList<FaceDot>.addBlush(ctx: ExtrasContext) {
    val alpha = ctx.blush * 0.72f * (1f - ctx.orb * 4f)
    val cosT = cos(ctx.tilt)
    val sinT = sin(ctx.tilt)
    val tint = ctx.colors.blush.copy(alpha = alpha)
    for (side in listOf(-1, 1)) {
        val bx = side * (EYE_OFFSET + 0.14f) + ctx.x
        val by = ctx.lift + ctx.y + 0.21f
        for (dx in listOf(-2.4f, 0f, 2.4f)) {
            val lx = bx + dx * FACE_PITCH
            discAt(lx * cosT - by * sinT, lx * sinT + by * cosT, 1, tint)
        }
    }
}

/** Three rising dream sparkles for the REM asleep variant. */
internal fun MutableList<FaceDot>.addDreamStars(since: Float, orb: Float, color: Color, gold: Color) {
    for (i in 0..2) {
        val p = ((since * 0.30f + i / 3f) % 1f + 1f) % 1f
        val sx = 0.45f + sin(p * PI.toFloat() * 2f + i) * 0.18f + p * 0.15f
        val sy = 0.02f - p * 0.40f
        val base = if (i % 2 == 0) gold else color
        starAt(sx, sy, base.copy(alpha = sin(p * PI.toFloat()) * (1f - orb) * 0.85f))
    }
}

/** Luminous mint-tinted wave sweeping across the Fibonacci sphere during the aurora sleep variant. */
internal fun auroraDot(
    x1: Float,
    clock: Float,
    baseLit: Float,
    baseColor: Color,
    mintColor: Color
): Pair<Float, Color> {
    val waveX = sin(clock * 1.35f) * 1.15f
    val dist = abs(x1 - waveX)
    val band = exp(-(dist * dist) / 0.14f)
    val lit = (baseLit + band * 0.65f).coerceAtMost(1f)
    val color = if (band > 0.35f) {
        val mix = ((band - 0.35f) / 0.65f).coerceIn(0f, 1f)
        Color(
            red = baseColor.red + (mintColor.red - baseColor.red) * mix,
            green = baseColor.green + (mintColor.green - baseColor.green) * mix,
            blue = baseColor.blue + (mintColor.blue - baseColor.blue) * mix,
            alpha = baseColor.alpha
        )
    } else {
        baseColor
    }
    return lit to color
}

/** Draws a 5-dot twinkling star on the matrix. */
internal fun MutableList<FaceDot>.starAt(sx: Float, sy: Float, color: Color) {
    STAR_5.forEach { (dx, dy) ->
        discAt(sx + dx * FACE_PITCH * 1.5f, sy + dy * FACE_PITCH * 1.5f, 1, color)
    }
}

/** Draws a dot-matrix bitmap glyph at grid coordinate ([gx], [gy]). */
internal fun MutableList<FaceDot>.glyphAt(glyph: List<String>, gx: Int, gy: Int, color: Color) {
    glyph.forEachIndexed { j, row ->
        row.forEachIndexed { k, lit ->
            if (lit == '#') discAt((gx + k) * FACE_PITCH, (gy + j) * FACE_PITCH, 1, color)
        }
    }
}

/** Dynamic per-eye offsets for dizzy counter-orbits and REM lid twitches. */
internal fun updateDynamicEyeOffsets(
    ctx: ExtrasContext,
    offX: FloatArray,
    offY: FloatArray
) {
    offX[0] = 0f
    offX[1] = 0f
    offY[0] = 0f
    offY[1] = 0f
    if (ctx.look == FaceLook.Failed && ctx.variant == FaceVariant.Second) {
        val cy = ctx.since % SIGN_CYCLE
        if (cy < 2.2f) {
            val amp = 0.048f * sin((cy / 2.2f).coerceIn(0f, 1f) * PI.toFloat())
            offX[0] = cos(ctx.since * 7.2f) * amp
            offY[0] = sin(ctx.since * 7.2f) * amp
            offX[1] = -offX[0]
            offY[1] = -offY[0]
        }
    } else if (ctx.look == FaceLook.Asleep && ctx.variant == FaceVariant.Second && ctx.orb < 0.4f) {
        val twitch = if (sin(ctx.since * 1.9f) > 0.35f) sin(ctx.since * 14f) * 0.022f else 0f
        offX[0] = twitch
        offX[1] = twitch
    }
}

/** A round patch of matrix dots of [size] dots around ([x], [y]). */
internal fun MutableList<FaceDot>.discAt(x: Float, y: Float, size: Int, color: Color) {
    val cx = (x / FACE_PITCH).roundToInt()
    val cy = (y / FACE_PITCH).roundToInt()
    for (j in 1 - size until size) {
        for (i in 1 - size until size) {
            if (i * i + j * j < size * size - size + 0.5f) {
                add(FaceDot((cx + i) * FACE_PITCH, (cy + j) * FACE_PITCH, FACE_PITCH * 0.45f, color))
            }
        }
    }
}
