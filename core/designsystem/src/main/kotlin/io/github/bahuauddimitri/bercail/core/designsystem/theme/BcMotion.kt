package io.github.bahuauddimitri.bercail.core.designsystem.theme

import androidx.compose.runtime.Immutable
import kotlin.math.roundToInt

/**
 * How things move, scaled by Android's animation speed. What moves in space settles on a spring without a bounce
 * ([BcSpring]); what fades or changes colour takes [fadeMillis].
 * At scale 0 ("remove animations"), everything is instant and continuous animations (Brume) stand still.
 */
@Immutable
data class BcMotion(
    /** A fade or a change of colour. */
    val fadeMillis: Int,
    /** A sheet rising, closing, or settling once the finger lets it go. */
    val sheet: BcSpring,
    /** The band growing or shrinking, the search rising over the screen. */
    val drawer: BcSpring,
    /** One screen giving way to the next (Accueil and Écoute), held by the finger or played alone. */
    val screen: BcSpring,
    /** Small movements: a switch's knob, a row sliding back, a wave flattening. */
    val nudge: BcSpring,
    val reduced: Boolean
) {
    companion object {
        private const val FADE = 250
        private const val SHEET = 350
        private const val DRAWER = 400
        private const val SCREEN = 400
        private const val NUDGE = 250

        /**
         * Every duration is multiplied by [scale], the springs' included: their stiffness thus goes as 1 / scale².
         */
        fun forAnimatorScale(scale: Float): BcMotion {
            fun scaled(millis: Int) = (millis * scale).roundToInt()
            return BcMotion(
                fadeMillis = scaled(FADE),
                sheet = BcSpring(scaled(SHEET)),
                drawer = BcSpring(scaled(DRAWER)),
                screen = BcSpring(scaled(SCREEN)),
                nudge = BcSpring(scaled(NUDGE)),
                reduced = scale == 0f
            )
        }
    }
}
