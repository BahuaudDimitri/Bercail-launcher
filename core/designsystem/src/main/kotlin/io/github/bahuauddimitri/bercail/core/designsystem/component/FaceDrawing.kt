@file:Suppress("MagicNumber") // Shapes and moves measured on the prototype « Yeux et points », in face units.

package io.github.bahuauddimitri.bercail.core.designsystem.component

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * The companion's face, as the prototype « Yeux et points » draws it: two eyes lit on a matrix of dots, which turn
 * into a sign for a few seconds when there is something to tell (a question, a check, a cross). Everything here is
 * measured in face units: 1 is the height of the face, the origin is its middle, y goes down.
 */

/** Distance between two dots of the matrix. */
internal const val FACE_PITCH = 0.0143f

/** From the middle of the face to the middle of each eye. */
private const val EYE_OFFSET = 31 * FACE_PITCH

/** The face is 2.1 times as wide as it is high. */
internal const val FACE_RATIO = 2.1f

/** How the eyes stand: their size, the lid that falls, its slant, the cheek that rises (a smile), where they look. */
internal data class FacePose(
    val width: Float = 0.37f,
    val height: Float = 0.52f,
    val lid: Float = 0.06f,
    val slant: Float = 0f,
    val cheek: Float = 0f,
    val x: Float = 0f,
    val y: Float = 0f
) {
    fun towards(other: FacePose, amount: Float): FacePose {
        val a = amount.coerceIn(0f, 1f)
        fun mix(from: Float, to: Float) = from + (to - from) * a
        return FacePose(
            mix(width, other.width),
            mix(height, other.height),
            mix(lid, other.lid),
            mix(slant, other.slant),
            mix(cheek, other.cheek),
            mix(x, other.x),
            mix(y, other.y)
        )
    }
}

/** One lit dot: where, in face units, and its radius. */
internal data class FaceDot(val x: Float, val y: Float, val radius: Float)

/** The signs an eye can turn into: 11 × 11 drawings, each square drawn by 3 × 3 dots. */
internal enum class FaceSign(rows: List<String>) {
    Ask(
        listOf(
            "...#####...", "..#######..", "..##...##..", ".......##..",
            "......###..", ".....###...", ".....##....", ".....##....",
            "...........", ".....##....", ".....##...."
        )
    ),
    Check(
        listOf(
            "...........", ".........##", "........###", ".......###.",
            "##....###..", "###..###...", ".######....", "..####.....",
            "...##......", "...........", "..........."
        )
    ),
    Cross(
        listOf(
            "##.......##", "###.....###", ".###...###.", "..###.###..",
            "...#####...", "....###....", "...#####...", "..###.###..",
            ".###...###.", "###.....###", "##.......##"
        )
    )
    ;

    /** The dots of the sign, around the middle of the eye. */
    val dots: List<Pair<Float, Float>> = rows.let { lines ->
        val size = lines.size * SIGN_SCALE
        buildList {
            for (y in 0 until size) {
                for (x in 0 until size) {
                    if (lines[y / SIGN_SCALE][x / SIGN_SCALE] == '#') {
                        add((x - size / 2) * FACE_PITCH to (y - size / 2) * FACE_PITCH)
                    }
                }
            }
        }
    }
}

private const val SIGN_SCALE = 3

/** What the face is about: the pose of its eyes, how they move, and the sign each eye may turn into. */
internal enum class FaceLook(val pose: FacePose, val leftSign: FaceSign?, val rightSign: FaceSign?) {
    /** At work: focused, the lids half down, at the pace of typing. */
    Busy(FacePose(height = 0.44f, lid = 0.26f, slant = 0.08f, y = 0.03f), null, null),

    /** Waiting for an answer: eyes wide open, one turns into a question mark. */
    Waiting(FacePose(width = 0.38f, height = 0.46f, lid = 0f, y = -0.03f), FaceSign.Ask, null),

    /** Done: a smile, then a check. */
    Done(FacePose(cheek = 0.6f), FaceSign.Check, null),

    /** Broken: a short shake, then two crosses. */
    Failed(FacePose(height = 0.42f, lid = 0.2f), FaceSign.Cross, FaceSign.Cross)
}

/** How long a change of look takes, in seconds. */
private const val CHANGE_SECONDS = 0.4f

/** A look that has a sign shows it between these two moments of each cycle of [SIGN_CYCLE] seconds. */
private const val SIGN_FROM = 1.1f
private const val SIGN_UNTIL = 5.3f
private const val SIGN_CYCLE = 7f

/** How long an eye takes to turn into its sign, and back. */
private const val MORPH_IN = 0.75f
private const val MORPH_OUT = 0.6f

/**
 * Where the eyes are [since] seconds after the face took its [look], coming from [before]. The movements are those
 * of the prototype: typing for [FaceLook.Busy], a glance around for [FaceLook.Waiting], a jump of joy, a shake.
 */
internal fun facePose(look: FaceLook, since: Float, before: FacePose?): FacePose {
    val t = since
    val base = look.pose
    val moved = when (look) {
        FaceLook.Busy -> base.copy(
            x = base.x + sin(t * 2.2f) * 0.06f,
            y = base.y + abs(sin(t * 11f)) * 0.02f
        )

        FaceLook.Waiting -> base.copy(x = base.x + glance(t) * 0.07f, y = base.y + glance(t + 3.7f) * 0.025f)

        FaceLook.Done -> base.copy(y = base.y - abs(sin(t * 6f)) * 0.1f * max(0f, 1f - t / 1.2f))

        FaceLook.Failed -> base.copy(x = base.x + sin(t * 34f) * 0.06f * max(0f, 1f - t / 0.5f))
    }
    return before?.towards(moved, t / CHANGE_SECONDS) ?: moved
}

/** A gaze that rests, then jumps elsewhere: a step every 1.6 s, between -1 and 1. */
private fun glance(t: Float): Float {
    val step = (t / 1.6f).toInt()
    return sin(step * 2.39996f) * 0.9f
}

/** How far each eye has turned into its sign, from 0 (an eye) to 1 (the sign), [since] seconds into the look. */
internal fun faceMorph(look: FaceLook, since: Float, eye: Int): Float {
    val sign = if (eye == 0) look.leftSign else look.rightSign
    if (sign == null) return 0f
    val cycle = since % SIGN_CYCLE
    return when {
        cycle < SIGN_FROM -> if (since >= SIGN_CYCLE) out(cycle + SIGN_CYCLE - SIGN_UNTIL) else 0f
        cycle < SIGN_UNTIL -> min(1f, (cycle - SIGN_FROM) / MORPH_IN)
        else -> out(cycle - SIGN_UNTIL)
    }
}

private fun out(after: Float) = max(0f, 1f - after / MORPH_OUT)

/** How closed the eyes are in a blink, from 0 to 1: one blink every few seconds, never while smiling. */
internal fun faceBlink(look: FaceLook, seconds: Float): Float {
    if (look == FaceLook.Done) return 0f
    val period = BLINK_PERIOD + (seconds / BLINK_PERIOD).toInt() % 3 * 1.2f
    val phase = seconds % period
    return if (phase < BLINK_SECONDS) sin(phase / BLINK_SECONDS * PI.toFloat()) else 0f
}

private const val BLINK_PERIOD = 3.4f
private const val BLINK_SECONDS = 0.16f

/**
 * The lit dots of the face: each eye lights the dots of the matrix inside its shape (a rounded square, cut by the
 * lid, or by the cheek when it smiles), dimmer at its edge; an eye that turns into its sign gives its dots to it.
 */
internal fun faceDots(pose: FacePose, look: FaceLook, since: Float, blink: Float): List<FaceDot> = buildList {
    for (eye in 0..1) {
        val side = if (eye == 0) -1 else 1
        val morph = faceMorph(look, since, eye)
        if (morph < 1f) eyeDots(pose, side, blink, 1f - morph)
        val sign = if (eye == 0) look.leftSign else look.rightSign
        if (sign != null && morph > 0f) signDots(sign, side, morph)
    }
}

private fun MutableList<FaceDot>.eyeDots(pose: FacePose, side: Int, blink: Float, strength: Float) {
    val height = max(0.05f, pose.height * (1f - blink * 0.92f))
    val width = pose.width * (1f + (pose.height - height) * 0.16f)
    val centerX = side * EYE_OFFSET + pose.x
    val centerY = pose.y
    val corner = min(width, height) * 0.42f
    val reach = ceil((max(width, height) * 0.62f + 0.03f) / FACE_PITCH).toInt()
    val gridX = (centerX / FACE_PITCH).roundToInt()
    val gridY = (centerY / FACE_PITCH).roundToInt()
    for (j in gridY - reach..gridY + reach) {
        for (i in gridX - reach..gridX + reach) {
            val dotX = i * FACE_PITCH
            val dotY = j * FACE_PITCH
            val x = dotX - centerX
            val y = dotY - centerY
            val qx = abs(x) - width / 2 + corner
            val qy = abs(y) - height / 2 + corner
            var d = hypot(max(qx, 0f), max(qy, 0f)) + min(max(qx, qy), 0f) - corner
            if (pose.lid > 0.02f || abs(pose.slant) > 0.02f) {
                d = max(d, -height / 2 + height * pose.lid - pose.slant * height * 0.88f * side * x / width - y)
            }
            if (pose.cheek > 0.02f) {
                val cheekY = height / 2 + height * 0.62f - height * pose.cheek * 1.02f
                d = max(d, (1f - hypot(x / (width * 0.74f), (y - cheekY) / (height * 0.62f))) * height * 0.5f)
            }
            val fill = min(1f, 0.5f - d / 0.04f)
            if (fill > 0.04f) add(FaceDot(dotX, dotY, FACE_PITCH * (0.14f + 0.32f * fill) * strength))
        }
    }
}

private fun MutableList<FaceDot>.signDots(sign: FaceSign, side: Int, morph: Float) {
    val centerX = (side * EYE_OFFSET / FACE_PITCH).roundToInt() * FACE_PITCH
    sign.dots.forEach { (x, y) -> add(FaceDot(centerX + x, y, FACE_PITCH * 0.45f * morph)) }
}
