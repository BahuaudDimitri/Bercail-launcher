package io.github.bahuauddimitri.bercail.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.bahuauddimitri.bercail.core.designsystem.motion.rememberAnimationSeconds
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcColors
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcTheme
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
    Failed(FaceLook.Failed)
}

/** Seconds into a look where a still face is drawn: the sign is shown. */
private const val STILL_SECONDS = 2.6f

/**
 * The companion's face: two eyes lit on a matrix of dots, on pure black, which turn into a sign for a few seconds
 * when there is something to tell (a question when the PC waits, a check when it finished, two crosses when it
 * broke). In the accent of the moment, mint when done, coral when broken. Moves at 20 frames per second at most
 * while [animated], and stands still, sign shown, when Android removes animations.
 */
@Composable
fun BcFace(mood: BcFaceMood, modifier: Modifier = Modifier, animated: Boolean = true) {
    val look = mood.look
    val seconds by rememberAnimationSeconds(running = animated)
    val change = remember { FaceChange() }
    val moving = animated && !BcTheme.motion.reduced
    val color = when (mood) {
        BcFaceMood.Done -> BcColors.pastelMint
        BcFaceMood.Failed -> BcColors.pastelCoral
        else -> BcTheme.moment.accent
    }
    Canvas(modifier.semantics { contentDescription = mood.description }) {
        change.update(look, seconds)
        val since = if (moving) seconds - change.at else STILL_SECONDS
        val pose = facePose(look, since, change.before.takeIf { moving })
        val blink = if (moving) faceBlink(look, seconds) else 0f
        val unit = min(size.height, size.width / FACE_RATIO)
        val center = Offset(size.width / 2, size.height / 2)
        val dots = Path()
        faceDots(pose, look, since, blink).forEach { dot ->
            val x = center.x + dot.x * unit
            val y = center.y + dot.y * unit
            val r = dot.radius * unit
            if (r > 0f) dots.addOval(Rect(x - r, y - r, x + r, y + r))
        }
        drawPath(dots, color)
    }
}

/** Remembers when the look last changed, and the pose it came from, so that the eyes move to the new one. */
private class FaceChange {
    var look: FaceLook? = null
    var at = 0f
    var before: FacePose? = null

    fun update(next: FaceLook, seconds: Float) {
        if (next == look) return
        before = look?.let { facePose(it, seconds - at, before) }
        look = next
        at = seconds
    }
}

private val BcFaceMood.description: String
    get() = when (this) {
        BcFaceMood.Busy -> "Le compagnon travaille"
        BcFaceMood.Waiting -> "Le compagnon attend une réponse"
        BcFaceMood.Done -> "Le compagnon a fini"
        BcFaceMood.Failed -> "Le compagnon signale un échec"
    }
