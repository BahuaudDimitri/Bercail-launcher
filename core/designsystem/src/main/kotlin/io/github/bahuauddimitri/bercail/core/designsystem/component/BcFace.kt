package io.github.bahuauddimitri.bercail.core.designsystem.component

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas as BitmapCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import io.github.bahuauddimitri.bercail.core.designsystem.motion.rememberAnimationSeconds
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcColors
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcTheme
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/** What the companion's face shows. */
enum class BcFaceMood(internal val look: FaceLook) {
    /** Something works on the PC. */
    Busy(FaceLook.Busy),

    /** The PC waits for an answer. */
    Waiting(FaceLook.Waiting),

    /** The PC finished. */
    Done(FaceLook.Done),

    /** Something broke on the PC. */
    Failed(FaceLook.Failed),

    /** The PC « works » but has said nothing for a long while. */
    Sleepy(FaceLook.Sleepy),

    /** Nothing to do on the PC: it dozes a few seconds, then curls into a slowly turning sphere until the next news. */
    Asleep(FaceLook.Asleep)
}

/** What a busy companion face shows when the PC names the current activity. */
enum class BcFaceWork(internal val work: FaceWork) {
    /** Reading files, resources or searching. */
    Read(FaceWork.Read),

    /** Planning, delegating or thinking between turns. */
    Think(FaceWork.Think),

    /** Editing files or running commands. */
    Code(FaceWork.Code)
}

/** Emotional tone of a finished session: quick nod, full celebration, or relief after a failure. */
enum class BcFaceDoneFeel(internal val feel: FaceDoneFeel) {
    Quick(FaceDoneFeel.Quick),
    Sprint(FaceDoneFeel.Sprint),
    Relief(FaceDoneFeel.Relief)
}

/** Explicit animation variant (A, B, or C) for a mood, mainly for the settings preview. */
enum class BcFaceVariant(internal val variant: FaceVariant) {
    First(FaceVariant.First),
    Second(FaceVariant.Second),
    Third(FaceVariant.Third)
}

/** Spontaneous micro-scene layered onto the companion face. */
enum class BcFaceScene(internal val scene: FaceScene) {
    Yawn(FaceScene.Yawn),
    WakeUp(FaceScene.WakeUp),
    Impatient(FaceScene.Impatient),
    Firefly(FaceScene.Firefly),
    Wink(FaceScene.Wink)
}

/** Key used to replay a still face whenever any displayed input changes. */
private data class StillKey(
    val mood: BcFaceMood,
    val waiting: Int,
    val looks: List<FaceLook>,
    val work: BcFaceWork?,
    val subagents: Int,
    val lead: Int,
    val dimmed: Boolean,
    val doneFeel: BcFaceDoneFeel,
    val variant: BcFaceVariant?,
    val scene: BcFaceScene?
)

/** Seconds into a look where a still face is drawn: the sign is shown. */
private const val STILL_SECONDS = 2.6f

/** The matrix under the face: its dots, faint, everywhere; brighter where the eyes light it. */
private const val MATRIX_ALPHA = 0.1f

/**
 * The companion's face: two eyes lit on a matrix of dots, on pure black. They live: springs that overshoot a little,
 * glances, blinks that close fast and open slowly, a slow breath, and the gestures of each [mood] (reading, thinking
 * and typing in turn; a jump of joy with confetti; a shake then heavy lids; half-closed when sleepy). When there is
 * something to tell, an eye turns into a sign for a few seconds, its dots flying one by one to it: a question when
 * the PC waits (and, with [waiting] sessions from 2, their number in the other eye), a check when it finished, two
 * crosses when it broke. With [sessions] of two or more, one witness each in a row under the eyes. In the accent of
 * the moment, mint when done, coral when broken. Moves at 20 frames per second at most while [animated], and stands
 * still, sign shown, when Android removes animations. While it comes or goes, [arrival] runs from 0 to 1 or back:
 * its dots fly in one by one from the matrix, or away into it.
 */
@Suppress("LongParameterList")
@Composable
fun BcFace(
    mood: BcFaceMood,
    modifier: Modifier = Modifier,
    animated: Boolean = true,
    waiting: Int = 0,
    sessions: List<BcFaceMood> = emptyList(),
    arrival: () -> Float = { 1f },
    work: BcFaceWork? = null,
    subagents: Int = 0,
    lead: Int = -1,
    dimmed: Boolean = false,
    doneFeel: BcFaceDoneFeel = BcFaceDoneFeel.Sprint,
    variant: BcFaceVariant? = null,
    scene: BcFaceScene? = null,
    sceneNonce: Int = 0
) {
    val moving = animated && !BcTheme.motion.reduced
    val expressive = moving || variant != null || scene != null
    val seconds by rememberAnimationSeconds(running = moving)
    val colors = FaceColors(BcTheme.moment.accent, BcColors.pastelMint, BcColors.pastelCoral)
    val looks = sessions.map { it.look }
    val stillKey = if (moving) {
        null
    } else {
        StillKey(mood, waiting, looks, work, subagents, lead, dimmed, doneFeel, variant, scene)
    }
    // A still face is played afresh for each mood, up to the moment its sign shows; a moving one goes on living.
    val motion = remember(moving, colors, stillKey) {
        Clocked(FaceMotion(mood.look, colors, blinks = moving, expressive = expressive))
    }
    motion.sync(
        mood.look,
        work?.work,
        subagents,
        lead,
        dimmed,
        doneFeel.feel,
        waiting,
        looks,
        variant?.variant,
        scene?.scene,
        sceneNonce
    )
    if (!moving) motion.still()
    Spacer(
        modifier
            .semantics { contentDescription = description(mood, waiting) }
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithCache {
                val unit = min(size.height, size.width / FACE_RATIO)
                val grid = matrix(IntSize(size.width.toInt(), size.height.toInt()), unit)
                onDrawBehind {
                    if (moving) motion.tick(seconds)
                    val center = Offset(size.width / 2, size.height / 2)
                    val arrived = arrival().coerceIn(0f, 1f)
                    glows(motion.face, center, unit, grid, arrived, dimmed)
                    dots(arriving(motion.face.dots(), arrived), center, unit)
                }
            }
    )
}

/** The face and the last second it was moved to. */
private class Clocked(val face: FaceMotion) {
    private var last = Float.NaN
    private var settled = false
    private var lastVariant: FaceVariant? = null
    private var lastSceneNonce = 0

    @Suppress("LongParameterList")
    fun sync(
        look: FaceLook,
        work: FaceWork?,
        subagents: Int,
        lead: Int,
        dimmed: Boolean,
        doneFeel: FaceDoneFeel,
        waiting: Int,
        sessions: List<FaceLook>,
        variant: FaceVariant?,
        scene: FaceScene?,
        sceneNonce: Int
    ) {
        face.forcedWork = work
        face.subagents = subagents
        face.lead = lead
        face.nightDim = dimmed
        face.doneFeel = doneFeel
        face.waiting = waiting
        face.sessions = sessions
        val variantChanged = variant != lastVariant
        lastVariant = variant
        face.forcedVariant = variant
        face.show(look, forceReplay = variantChanged)
        if (scene != null && sceneNonce != lastSceneNonce) {
            lastSceneNonce = sceneNonce
            face.triggerScene(scene)
        }
    }

    fun tick(seconds: Float) {
        if (!last.isNaN()) face.advance(seconds - last)
        last = seconds
    }

    /** Plays a still face once, up to the moment its sign shows. */
    fun still() {
        if (settled) return
        settled = true
        var played = 0f
        while (played < STILL_SECONDS) {
            face.advance(STILL_STEP)
            played += STILL_STEP
        }
    }
}

private const val STILL_STEP = 0.1f

/** The dots of the matrix, in white, drawn once for a size: the glows show through them. */
private fun matrix(size: IntSize, unit: Float): ImageBitmap {
    val bitmap = ImageBitmap(max(1, size.width), max(1, size.height))
    val canvas = BitmapCanvas(bitmap)
    val paint = Paint().apply { color = Color.White }
    val step = FACE_PITCH * unit
    val radius = max(0.5f, step * 0.2f)
    val across = ceil(size.width / step / 2).toInt()
    val down = ceil(size.height / step / 2).toInt()
    for (j in -down..down) {
        for (i in -across..across) {
            canvas.drawCircle(Offset(size.width / 2f + i * step, size.height / 2f + j * step), radius, paint)
        }
    }
    return bitmap
}

/** The light behind the eyes, seen only through the dots of the matrix, then the matrix itself, faint. */
private fun DrawScope.glows(
    face: FaceMotion,
    center: Offset,
    unit: Float,
    grid: ImageBitmap,
    arrived: Float,
    dimmed: Boolean
) {
    val night = if (dimmed) NIGHT_DIM else 1f
    face.glows().forEach { glow ->
        val at = Offset(center.x + glow.x * unit, center.y + glow.y * unit)
        val outer = glow.radius * unit
        val inner = (glow.inner / glow.radius).coerceIn(0f, 1f)
        val color = face.color()
        val stops = if (inner > 0f) {
            arrayOf(
                0f to Color.Transparent,
                inner to Color.Transparent,
                (1f + inner) / 2 to color.copy(alpha = glow.alpha * arrived * night),
                1f to Color.Transparent
            )
        } else {
            arrayOf(0f to color.copy(alpha = glow.alpha * arrived * night), 1f to Color.Transparent)
        }
        drawCircle(Brush.radialGradient(*stops, center = at, radius = outer), outer, at)
    }
    drawImage(grid, blendMode = BlendMode.DstIn)
    drawImage(grid, alpha = MATRIX_ALPHA * arrived * night * if (face.look == FaceLook.Asleep) ASLEEP_GLOW else 1f)
}

/** The lit dots, one path per colour. */
private fun DrawScope.dots(dots: List<FaceDot>, center: Offset, unit: Float) {
    dots.groupBy { it.color }.forEach { (color, same) ->
        val path = Path()
        same.forEach { dot ->
            val x = center.x + dot.x * unit
            val y = center.y + dot.y * unit
            val r = dot.radius * unit
            if (r > 0f) path.addOval(Rect(x - r, y - r, x + r, y + r))
        }
        drawPath(path, color)
    }
}

private fun description(mood: BcFaceMood, waiting: Int): String = when (mood) {
    BcFaceMood.Busy -> "Le compagnon travaille"

    BcFaceMood.Waiting -> if (waiting >
        1
    ) {
        "$waiting sessions attendent une réponse"
    } else {
        "Le compagnon attend une réponse"
    }

    BcFaceMood.Done -> "Le compagnon a fini"

    BcFaceMood.Failed -> "Le compagnon signale un échec"

    BcFaceMood.Sleepy -> "Le compagnon somnole, sans nouvelles du PC"

    BcFaceMood.Asleep -> "Le compagnon dort"
}
