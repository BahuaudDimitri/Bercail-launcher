package io.github.bahuauddimitri.bercail.core.designsystem.motion

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcMotion
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcSpring
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * A transition between two screens that the finger holds: [progress] goes from 0, the first screen, to 1, the
 * second. It follows the finger ([drag]); once the finger lets go ([release]) it settles on the nearer side, or on
 * the side it was flung to, on a spring without a bounce ([BcSpring]) that starts at the finger's speed: a flick lands
 * sooner than a calm release. It can also play the whole way alone ([playTo]), on the same spring from a standstill,
 * in [BcMotion.screen]'s time (400 ms).
 * Battery rule: [progress] changes at most 20 times per second, under the finger as when it settles (the spring is
 * worked out at each frame let through, from the time elapsed), and once it rests on a side nothing runs any more.
 */
@Stable
class BcHeldTransition internal constructor(
    resting: Float,
    private val scope: CoroutineScope,
    /** Let go past this share of the way, it goes on to the second screen. */
    private val tipsOver: Float = HALF_WAY
) {
    internal var spring: BcSpring = BcMotion.forAnimatorScale(1f).screen
    private val shown = mutableFloatStateOf(resting)
    private var unsettled by mutableStateOf(false)

    /** Where the finger holds it, while it does. */
    private var finger: Float? = null
    private var settle: Settle? = null
    private var frames: Job? = null
    private val throttle = FrameThrottle(MAX_ANIMATION_FPS)

    /** From 0, the first screen, to 1, the second, as last drawn. */
    val progress: Float get() = shown.floatValue

    /** True from the moment the finger takes it until it rests on a side again. */
    val isMoving: Boolean get() = unsettled

    /** The finger moved it by [delta], a share of the whole way: positive towards the second screen. */
    fun drag(delta: Float) = holdAt((finger ?: shown.floatValue) + delta)

    /** Held at [position], a share of the whole way, as a finger would: the back gesture's preview. */
    internal fun holdAt(position: Float) {
        settle = null
        finger = position.coerceIn(0f, 1f)
        unsettled = true
        drawFrames()
    }

    /**
     * The finger lets go, moving at [velocity] (shares of the whole way per second): it settles on the side it was
     * flung to, or else on the nearer one, starting at that speed. Returns that side, 0 or 1.
     */
    fun release(velocity: Float = 0f): Float {
        val from = finger ?: return settle?.to ?: shown.floatValue
        val side = when {
            velocity >= FLING -> 1f
            velocity <= -FLING -> 0f
            from >= tipsOver -> 1f
            else -> 0f
        }
        settleTo(from, side, velocity)
        return side
    }

    /**
     * Plays the rest of the way to [side], 0 or 1, alone: a touch, the back gesture, a screen reader's action. On its
     * way elsewhere, it turns back without stopping first.
     */
    fun playTo(side: Float) {
        val going = settle?.to ?: shown.floatValue.takeIf { finger == null }
        if (going != side) settleTo(finger ?: shown.floatValue, side, settle?.speed ?: 0f)
    }

    private fun settleTo(from: Float, side: Float, velocity: Float) {
        finger = null
        settle = Settle(from, side, velocity)
        unsettled = true
        drawFrames()
    }

    private fun drawFrames() {
        if (frames?.isActive == true) return
        frames = scope.launch {
            // Frames are only asked for while there is something to draw: a finger held still asks for none.
            do withFrameNanos(::frame) while (settle != null || (finger ?: shown.floatValue) != shown.floatValue)
            if (finger == null) unsettled = false
        }
    }

    /** Draws this frame if the battery rule lets it. */
    private fun frame(nanos: Long) {
        val going = settle
        val wanted = going?.at(nanos, spring) ?: finger ?: shown.floatValue
        if (wanted != shown.floatValue && throttle.shouldDraw(nanos)) shown.floatValue = wanted
        if (going != null && going.isOver && shown.floatValue == going.to) settle = null
    }

    /** On its way from [from] to [to] on a spring, let go at [velocity] at its first frame. */
    private class Settle(val from: Float, val to: Float, private val velocity: Float) {
        private var start = -1L
        var isOver = false
            private set

        /** How fast it went at its last frame, in shares of the whole way per second. */
        var speed = velocity
            private set

        fun at(nanos: Long, spring: BcSpring): Float {
            if (start < 0) start = nanos
            val point = spring.at(from, to, velocity, (nanos - start) / NANOS_PER_SECOND)
            isOver = point.settled
            speed = point.velocity
            // Flung away from its side, it may carry on a little before turning back, never past either end.
            return point.position.coerceIn(0f, 1f)
        }
    }

    internal companion object {
        /** A flick this fast (the whole way in a second) carries it over, even before half way. */
        private const val FLING = 1f
        const val HALF_WAY = 0.5f
        private const val NANOS_PER_SECOND = 1e9f
    }
}

/** A transition held by the finger, resting at first on [resting]: 0 for the first screen, 1 for the second. */
@Composable
fun rememberBcHeldTransition(resting: Float = 0f): BcHeldTransition = rememberHeldTransition(resting)

/**
 * The same, going on to the second screen once let go past [tipsOver] of the way (a sheet: a third), settling on
 * the [spring] of what it moves ([BcMotion.screen] for a screen, [BcMotion.sheet] for a sheet).
 */
@Composable
internal fun rememberHeldTransition(
    resting: Float,
    tipsOver: Float = BcHeldTransition.HALF_WAY,
    spring: (BcMotion) -> BcSpring = BcMotion::screen
): BcHeldTransition {
    val scope = rememberCoroutineScope()
    val transition = remember { BcHeldTransition(resting, scope, tipsOver) }
    val chosen = spring(BcTheme.motion)
    SideEffect { transition.spring = chosen }
    return transition
}
