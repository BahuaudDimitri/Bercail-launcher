package io.github.bahuauddimitri.bercail.core.designsystem.motion

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import assertk.assertThat
import assertk.assertions.isBetween
import assertk.assertions.isCloseTo
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isLessThanOrEqualTo
import assertk.assertions.isTrue
import io.github.bahuauddimitri.bercail.core.designsystem.cancelBack
import io.github.bahuauddimitri.bercail.core.designsystem.finishBack
import io.github.bahuauddimitri.bercail.core.designsystem.moveBack
import io.github.bahuauddimitri.bercail.core.designsystem.startBack
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcMotion
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcTheme
import io.github.bahuauddimitri.bercail.core.designsystem.theme.LocalBcMotion
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The system back gesture on a second screen (Écoute) shows the way back to the first along the held transition:
 * part of the way, 35 % at most, at 20 images per second at most; let go, the transition finishes the way; taken
 * back, it settles back on the second screen.
 */
@RunWith(AndroidJUnit4::class)
class BackGestureAlongUiTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var transition: BcHeldTransition
    private var left = 0

    private fun show(animatorScale: Float = 1f) {
        // Frames are advanced by hand, to count them.
        compose.mainClock.autoAdvance = false
        compose.setContent {
            BcTheme {
                CompositionLocalProvider(LocalBcMotion provides BcMotion.forAnimatorScale(animatorScale)) {
                    transition = rememberBcHeldTransition(resting = 1f)
                    BackGestureAlong(transition) { left++ }
                }
            }
        }
        compose.mainClock.advanceTimeByFrame()
    }

    private fun frames(millis: Long) = repeat((millis / FRAME_MILLIS).toInt()) {
        compose.mainClock.advanceTimeByFrame()
    }

    private fun backTo(progress: Float) {
        compose.startBack()
        compose.moveBack(progress)
        frames(millis = 200)
    }

    @Test
    fun `à mi-geste retour, la transition a fait une partie du chemin vers le premier écran, pas plus de 35 %`() {
        show()

        backTo(0.5f)

        assertThat(transition.progress).isBetween(0.65f, 0.95f)
        assertThat(transition.isMoving).isTrue()
        assertThat(left).isEqualTo(0)
    }

    @Test
    fun `au bout du geste retour, la transition s'arrête à 35 % du chemin`() {
        show()

        backTo(1f)

        assertThat(transition.progress).isCloseTo(0.65f, 0.001f)
    }

    @Test
    fun `revenir en arrière ramène la transition sur le second écran, où elle se pose`() {
        show()
        backTo(1f)

        compose.cancelBack()
        frames(millis = 1_000)

        assertThat(transition.progress).isEqualTo(1f)
        assertThat(transition.isMoving).isFalse()
        assertThat(left).isEqualTo(0)
    }

    @Test
    fun `lâcher le geste retour fait finir à la transition son chemin vers le premier écran`() {
        show()
        backTo(0.5f)

        compose.finishBack()
        frames(millis = 1_000)

        assertThat(transition.progress).isEqualTo(0f)
        assertThat(transition.isMoving).isFalse()
        assertThat(left).isEqualTo(1)
    }

    @Test
    fun `pendant le geste retour, la transition change 20 fois par seconde au plus`() {
        show()
        compose.startBack()
        val seen = mutableListOf(transition.progress)

        // Android sends the gesture at every frame of the screen, for half a second.
        (1..HALF_SECOND_OF_FRAMES).forEach { frame ->
            compose.moveBack(frame / HALF_SECOND_OF_FRAMES.toFloat() / 2)
            compose.mainClock.advanceTimeByFrame()
            seen += transition.progress
        }

        val changes = seen.zipWithNext().count { (before, after) -> before != after }
        assertThat(changes).isLessThanOrEqualTo(11)
    }

    @Test
    fun `sans animations, le geste retour ne bouge rien avant d'être lâché, puis ramène au premier écran`() {
        show(animatorScale = 0f)

        backTo(0.5f)
        val during = transition.progress
        compose.finishBack()
        frames(millis = 100)

        assertThat(during).isEqualTo(1f)
        assertThat(transition.progress).isEqualTo(0f)
        assertThat(left).isEqualTo(1)
    }

    private companion object {
        const val FRAME_MILLIS = 16L
        const val HALF_SECOND_OF_FRAMES = 31
    }
}
