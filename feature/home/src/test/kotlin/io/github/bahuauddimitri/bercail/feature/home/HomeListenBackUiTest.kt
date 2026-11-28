package io.github.bahuauddimitri.bercail.feature.home

import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedDispatcher
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import assertk.assertThat
import assertk.assertions.isBetween
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcTheme
import io.github.bahuauddimitri.bercail.core.testing.FakeWorld
import io.github.bahuauddimitri.bercail.core.testing.Moment
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * The system back gesture on Écoute, on a simulated Pixel 9: while it runs, the arch starts rising towards Accueil,
 * part of the way; let go, Accueil comes back; taken back, Écoute settles again, its status bar hidden again.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = PIXEL_9)
class HomeListenBackUiTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val world = FakeWorld(Moment.Matin)

    private fun listen() {
        val home = world.homeViewModel()
        compose.setContent { BcTheme { HomeRoute(home) } }
        compose.onNodeWithText("Looped · Kiasmos").performClick()
        compose.waitForIdle()
    }

    private fun back(block: OnBackPressedDispatcher.() -> Unit) {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.block() }
        compose.waitForIdle()
    }

    /** The back gesture, from the left edge, gone [progress] of its way. */
    private fun backTo(progress: Float) = back {
        dispatchOnBackStarted(BackEventCompat(0f, TOUCH_Y, 0f, BackEventCompat.EDGE_LEFT))
        dispatchOnBackProgressed(BackEventCompat(0f, TOUCH_Y, progress, BackEventCompat.EDGE_LEFT))
    }

    /** How far the top of the arch is from the top edge of the screen (negative: above it); null without arch. */
    private fun archTop(): Float? = compose.onAllNodesWithContentDescription(COVER).fetchSemanticsNodes()
        .singleOrNull()?.let { compose.onNodeWithContentDescription(COVER).getUnclippedBoundsInRoot().top.value }

    private fun statusBarShown(): Boolean {
        val decor = compose.activity.window.decorView
        return ViewCompat.getRootWindowInsets(decor)!!.isVisible(WindowInsetsCompat.Type.statusBars())
    }

    @Test
    fun `pendant le geste retour sur Écoute, l'arche remonte d'une partie du chemin vers l'Accueil`() {
        listen()

        backTo(0.5f)

        val top = archTop()
        assertThat(top).isNotNull()
        assertThat(top!!).isBetween(-ARCH_HEIGHT * MOST_OF_THE_WAY_BACK, -ARCH_HEIGHT * 0.1f)
        assertThat(statusBarShown()).isTrue()
    }

    @Test
    fun `revenir en arrière pendant le geste repose Écoute et recache la barre d'état`() {
        listen()
        backTo(0.5f)

        back { dispatchOnBackCancelled() }

        assertThat(archTop()).isEqualTo(0f)
        assertThat(statusBarShown()).isFalse()
    }

    @Test
    fun `lâcher le geste retour ramène l'Accueil`() {
        listen()
        backTo(0.5f)

        back { onBackPressed() }

        assertThat(archTop()).isNull()
        compose.onNodeWithText("Looped · Kiasmos").assertExists()
        assertThat(statusBarShown()).isTrue()
    }

    private companion object {
        const val COVER = "Pochette de Looped"
        const val ARCH_HEIGHT = 484f

        /** The gesture shows 35 % of the way back at most; a pixel more for the rounding. */
        const val MOST_OF_THE_WAY_BACK = 0.351f
        const val TOUCH_Y = 500f
    }
}
