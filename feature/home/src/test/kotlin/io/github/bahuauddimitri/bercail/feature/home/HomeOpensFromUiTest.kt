package io.github.bahuauddimitri.bercail.feature.home

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import assertk.assertThat
import assertk.assertions.containsExactly
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcTheme
import io.github.bahuauddimitri.bercail.core.domain.SourceBounds
import io.github.bahuauddimitri.bercail.core.domain.apps.AppShortcut
import io.github.bahuauddimitri.bercail.core.testing.FakeWorld
import io.github.bahuauddimitri.bercail.core.testing.Moment
import kotlin.math.roundToInt
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * An app opened from the home screen grows out of what was touched: the home tells where that is on the screen,
 * the dock icon, the shortcut, the line of the « Écouter » sheet, « Ouvrir dans … », the slid pill and line.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = PIXEL_9)
class HomeOpensFromUiTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val messagingAppFrom = mutableListOf<SourceBounds?>()
    private val links = object : HomeLinks {
        override fun onOpenMessagesApp(from: SourceBounds?) = messagingAppFrom.add(from).let {}
    }

    private fun show(world: FakeWorld = FakeWorld(Moment.Matin)): FakeWorld {
        val home = world.homeViewModel()
        compose.setContent { BcTheme { HomeRoute(home, links = links) } }
        return world
    }

    /** Where the node is on the screen, in pixels, as the semantics see it. */
    private fun SemanticsNodeInteraction.onScreen(): SourceBounds {
        val node = fetchSemanticsNode()
        val left = node.positionOnScreen.x.roundToInt()
        val top = node.positionOnScreen.y.roundToInt()
        return SourceBounds(left, top, left + node.size.width, top + node.size.height)
    }

    /** Slides the line that holds [text] to the right, far enough to count; where it rested before. */
    private fun slideRight(text: String): SourceBounds {
        val line = compose.onNodeWithText(text, substring = true)
        val resting = line.onScreen()
        line.performTouchInput { swipe(start = Offset(40f, centerY), end = Offset(40f + 150.dp.toPx(), centerY)) }
        return resting
    }

    @Test
    fun `une app du dock s'ouvre depuis son icône`() {
        val world = show()

        compose.onNodeWithContentDescription("Téléphone").performClick()

        assertThat(world.apps.openedFrom)
            .containsExactly(compose.onNodeWithContentDescription("Téléphone").onScreen())
    }

    @Test
    fun `un raccourci du dock s'ouvre depuis sa ligne du menu`() {
        val newTab = AppShortcut("chrome", "new_tab", "Nouvel onglet", AppShortcut.Kind.Manifest)
        val world = FakeWorld(Moment.Matin).apply { apps.offeredShortcuts["chrome"] = listOf(newTab) }
        show(world)
        compose.onNodeWithContentDescription("Chrome").performTouchInput { longClick() }
        val row = compose.onNodeWithContentDescription("Nouvel onglet").onScreen()

        compose.onNodeWithContentDescription("Nouvel onglet").performClick()

        assertThat(world.apps.openedShortcutsFrom).containsExactly(row)
    }

    @Test
    fun `une app de la feuille Écouter s'ouvre depuis sa ligne`() {
        val world = show(FakeWorld(Moment.Matin).apply { media.stop() })
        compose.onNodeWithText("Écouter…").performClick()
        val youtube = compose.onNode(hasText("YouTube") and hasAnyAncestor(hasTestTag(LISTEN_TAG)))

        youtube.performClick()

        assertThat(world.apps.openedFrom).containsExactly(youtube.onScreen())
    }

    @Test
    fun `« Ouvrir dans Spotify » ouvre l'app depuis le bouton`() {
        val world = show()
        compose.onNodeWithText("Looped · Kiasmos").performClick()
        val button = compose.onNodeWithText("Ouvrir dans Spotify")

        button.performClick()

        assertThat(world.media.appOpenedFrom).containsExactly(button.onScreen())
    }

    @Test
    fun `la pastille glissée vers la droite ouvre l'app qui joue depuis la pastille`() {
        val world = show(FakeWorld(Moment.Trajet))

        val pill = slideRight("Looped")

        assertThat(world.media.appOpenedFrom).containsExactly(pill)
    }

    @Test
    fun `la ligne des messages glissée vers la droite ouvre Beeper depuis la ligne`() {
        show()

        val line = slideRight("non lus")

        assertThat(messagingAppFrom).containsExactly(line)
    }
}
