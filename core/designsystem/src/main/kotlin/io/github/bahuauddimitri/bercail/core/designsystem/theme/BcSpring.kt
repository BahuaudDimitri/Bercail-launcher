package io.github.bahuauddimitri.bercail.core.designsystem.theme

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Immutable
import kotlin.math.abs
import kotlin.math.exp

/**
 * The spring of what moves in space (sheets, the search, one screen giving way to the next), without a bounce: it is
 * critically damped, so it never goes past where it goes. Let go still, it covers 99 % of its way in [settleMillis];
 * let go moving, it starts at that speed, so a flick lands sooner than a calm release.
 *
 * For a mass of 1, its stiffness is (6.64 / seconds)², 6.64 being where a critically damped spring has 1 % of its way
 * left. [settleMillis] follows Android's animation speed (see [BcMotion.forAnimatorScale]): twice as slow, the spring
 * is four times less stiff (stiffness ∝ 1 / scale²). At 0 ("remove animations"), it does not move: it jumps.
 */
@Immutable
data class BcSpring(val settleMillis: Int) {
    private val omega: Float = if (settleMillis == 0) 0f else SETTLES_AT * MILLIS / settleMillis

    /** Its stiffness, for a mass of 1; infinite when it jumps. */
    val stiffness: Float get() = if (settleMillis == 0) Float.POSITIVE_INFINITY else omega * omega

    /** The same spring for a Compose animation; a jump when Android removes animations. */
    fun <T> spec(visibilityThreshold: T? = null): FiniteAnimationSpec<T> =
        if (settleMillis == 0) snap() else spring(NO_BOUNCE, stiffness, visibilityThreshold)

    /**
     * Where the spring is, [seconds] after it was let go at [from], moving at [velocity], towards [to]; positions are
     * shares of a whole way of 1, velocities shares of it per second. Once it has reached [to], or come within 1 % of
     * it and almost stopped, it rests there: it never goes past [to].
     */
    internal fun at(from: Float, to: Float, velocity: Float, seconds: Float): Point {
        if (settleMillis == 0) return Point(to, 0f, settled = true)
        // Critically damped: x(t) = (x0 + (v0 + ω x0) t) e^(-ω t), x being how far it still is from its target.
        val away = from - to
        val pull = velocity + omega * away
        val fade = exp(-omega * seconds)
        val left = (away + pull * seconds) * fade
        val speed = (velocity - omega * pull * seconds) * fade
        val crossed = away != 0f && left * away <= 0f
        val still = abs(left) <= SETTLED && abs(speed) <= omega * SETTLED
        return if (crossed || still) Point(to, 0f, settled = true) else Point(to + left, speed, settled = false)
    }

    /** Where a spring is, how fast it goes, and whether it has come to rest. */
    internal data class Point(val position: Float, val velocity: Float, val settled: Boolean)

    private companion object {
        const val NO_BOUNCE = 1f

        /** ω t at which a critically damped spring let go still has 1 % of its way left: (1 + u) e^(-u) = 0.01. */
        const val SETTLES_AT = 6.6384f
        const val SETTLED = 0.01f
        const val MILLIS = 1_000f
    }
}
