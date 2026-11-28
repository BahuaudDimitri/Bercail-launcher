package io.github.bahuauddimitri.bercail.core.designsystem.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.runtime.Immutable
import kotlin.math.roundToInt

/**
 * How things move, scaled by Android's animation speed. What moves in space settles on a spring without a bounce
 * ([BcSpring]); what fades or changes colour takes [fadeMillis].
 * At scale 0 ("remove animations"), everything is instant and continuous animations (Brume) stand still.
 */
@Immutable
data class BcMotion(
    val drawerMillis: Int,
    val sheetMillis: Int,
    val fadeMillis: Int,
    val timelineMillis: Int,
    /** One screen giving way to the next, played alone (Accueil and Écoute). */
    val screenMillis: Int,
    val easing: Easing,
    val reduced: Boolean,
    /** A sheet rising, closing, or settling once the finger lets it go. */
    val sheet: BcSpring,
    /** The band growing or shrinking, the search rising over the screen. */
    val drawer: BcSpring,
    /** One screen giving way to the next (Accueil and Écoute), held by the finger or played alone. */
    val screen: BcSpring,
    /** Small movements: a switch's knob, a row sliding back, a wave flattening. */
    val nudge: BcSpring
) {
    companion object {
        private const val DRAWER = 400
        private const val SHEET = 350
        private const val FADE = 250
        private const val TIMELINE = 500
        private const val SCREEN = 400
        private const val NUDGE = 250

        /** The prototype's curve: fast start, long soft landing. */
        val Easing: Easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

        /**
         * Every duration is multiplied by [scale], the springs' included: their stiffness thus goes as 1 / scale².
         */
        fun forAnimatorScale(scale: Float): BcMotion {
            fun scaled(millis: Int) = (millis * scale).roundToInt()
            return BcMotion(
                drawerMillis = scaled(DRAWER),
                sheetMillis = scaled(SHEET),
                fadeMillis = scaled(FADE),
                timelineMillis = scaled(TIMELINE),
                screenMillis = scaled(SCREEN),
                easing = Easing,
                reduced = scale == 0f,
                sheet = BcSpring(scaled(SHEET)),
                drawer = BcSpring(scaled(DRAWER)),
                screen = BcSpring(scaled(SCREEN)),
                nudge = BcSpring(scaled(NUDGE))
            )
        }
    }
}
