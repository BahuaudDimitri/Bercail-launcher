package io.github.bahuauddimitri.bercail.feature.companion

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcTheme
import io.github.bahuauddimitri.bercail.core.domain.companion.DeskSide
import io.github.bahuauddimitri.bercail.core.testing.FakeCompanionLink
import io.github.bahuauddimitri.bercail.core.testing.FakePhoneSide
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** A screen saver's lifecycle, moved by hand. */
private class DreamLifecycle : LifecycleOwner {
    val registry = LifecycleRegistry.createUnsafe(this)
    override val lifecycle: Lifecycle get() = registry
}

/** The companion's screen saver, with a PC played by hand. The phone lies on its side unless a test stands it up. */
@RunWith(AndroidJUnit4::class)
class CompanionUiTest {
    @get:Rule
    val compose = createComposeRule()

    private val link = FakeCompanionLink()
    private val enabled = MutableStateFlow(true)
    private val side = FakePhoneSide(DeskSide.LeftEdge)

    @Test
    fun `l'écran de veille reste noir sans message reçu, mais écoute`() {
        compose.setContent { BcTheme { CompanionRoute(link, enabled, side.side) } }

        compose.onNodeWithContentDescription("Le compagnon travaille").assertDoesNotExist()
        assertThat(link.listening).isTrue()
    }

    @Test
    fun `le visage parle seul, sans mot ni nom de dossier`() {
        compose.setContent { BcTheme { CompanionRoute(link, enabled, side.side) } }
        compose.waitForIdle()

        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"wait"}""")

        compose.onNodeWithContentDescription("Le compagnon attend une réponse").assertExists()
        compose.onNodeWithText("t'attend").assertDoesNotExist()
        compose.onNodeWithText("bercail").assertDoesNotExist()
    }

    @Test
    fun `la liste du PC montre celle qui attend, et combien attendent`() {
        compose.setContent { BcTheme { CompanionRoute(link, enabled, side.side) } }
        compose.waitForIdle()

        link.send(
            """{"sessions":[{"id":"0000000a","name":"api","state":"work"},""" +
                """{"id":"0000000b","name":"site","state":"wait"},{"id":"0000000c","name":"bercail","state":"wait"}]}"""
        )

        compose.onNodeWithContentDescription("2 sessions attendent une réponse").assertExists()
    }

    @Test
    fun `debout, rien ne s'affiche et rien n'écoute`() {
        side.current.value = DeskSide.Upright
        compose.setContent { BcTheme { CompanionRoute(link, enabled, side.side) } }
        compose.waitForIdle()

        assertThat(link.listening).isFalse()
    }

    @Test
    fun `la fin du rêve ferme l'écoute`() {
        var dreaming by mutableStateOf(true)
        compose.setContent { BcTheme { if (dreaming) CompanionRoute(link, enabled, side.side) } }
        compose.waitForIdle()
        assertThat(link.listening).isTrue()

        dreaming = false
        compose.waitForIdle()

        assertThat(link.listening).isFalse()
    }

    @Test
    fun `l'écran de veille arrêté ferme l'écoute, et elle rouvre s'il repart`() {
        val dream = DreamLifecycle()
        compose.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides dream) {
                BcTheme { CompanionRoute(link, enabled, side.side) }
            }
        }
        compose.runOnIdle { dream.registry.currentState = Lifecycle.State.RESUMED }
        compose.waitForIdle()
        assertThat(link.listening).isTrue()

        compose.runOnIdle { dream.registry.currentState = Lifecycle.State.CREATED }
        compose.waitForIdle()
        assertThat(link.listening).isFalse()

        compose.runOnIdle { dream.registry.currentState = Lifecycle.State.RESUMED }
        compose.waitForIdle()
        assertThat(link.listening).isTrue()
    }

    @Test
    fun `sans autorisation, l'écran dit « Bluetooth non autorisé »`() {
        compose.setContent { BcTheme { CompanionRoute(link, enabled, side.side) } }
        compose.waitForIdle()

        link.refuse()

        compose.onNodeWithText("Bluetooth non autorisé").assertExists()
    }

    @Test
    fun `compagnon désactivé dans les réglages, rien n'écoute et l'écran de veille se ferme`() {
        enabled.value = false
        var closed = 0
        compose.setContent { BcTheme { CompanionRoute(link, enabled, side.side, onDisabled = { closed++ }) } }
        compose.waitForIdle()

        assertThat(link.listening).isFalse()
        assertThat(closed).isEqualTo(1)
    }

    @Test
    fun `désactiver le compagnon pendant l'écran de veille ferme l'écoute et l'écran de veille`() {
        var closed = 0
        compose.setContent { BcTheme { CompanionRoute(link, enabled, side.side, onDisabled = { closed++ }) } }
        compose.waitForIdle()
        assertThat(link.listening).isTrue()

        enabled.value = false
        compose.waitForIdle()

        assertThat(link.listening).isFalse()
        assertThat(closed).isEqualTo(1)
    }

    @Test
    fun `en version de mise au point, un point discret dit que la prise Bluetooth est ouverte`() {
        compose.setContent { BcTheme { CompanionRoute(link, enabled, side.side, showListening = true) } }
        compose.waitForIdle()
        compose.onNodeWithTag(LISTENING_TAG).assertDoesNotExist()

        link.open()

        compose.onNodeWithTag(LISTENING_TAG).assertExists()
    }

    @Test
    fun `en version publiée, la prise ouverte ne montre pas le point d'écoute`() {
        compose.setContent { BcTheme { CompanionRoute(link, enabled, side.side) } }
        compose.waitForIdle()

        link.open()

        compose.onNodeWithTag(LISTENING_TAG).assertDoesNotExist()
    }

    @Test
    fun `chaque état du PC a son visage`() {
        compose.setContent { BcTheme { CompanionRoute(link, enabled, side.side) } }
        compose.waitForIdle()

        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"work"}""")
        compose.onNodeWithContentDescription("Le compagnon travaille").assertExists()

        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"wait"}""")
        compose.onNodeWithContentDescription("Le compagnon attend une réponse").assertExists()

        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"done"}""")
        compose.onNodeWithContentDescription("Le compagnon a fini").assertExists()

        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"fail"}""")
        compose.onNodeWithContentDescription("Le compagnon signale un échec").assertExists()
    }

    @Test
    fun `sans autorisation Bluetooth, des mots, pas de visage`() {
        compose.setContent { BcTheme { CompanionRoute(link, enabled, side.side) } }
        compose.waitForIdle()

        link.refuse()

        compose.onNodeWithText("Bluetooth non autorisé").assertExists()
        compose.onNodeWithContentDescription("Le compagnon travaille").assertDoesNotExist()
    }

    @Test
    fun `la prise ouverte, le visage dort jusqu'au premier hook`() {
        compose.setContent { BcTheme { CompanionRoute(link, enabled, side.side) } }
        compose.waitForIdle()

        link.open()

        compose.onNodeWithContentDescription("Le compagnon dort").assertExists()
    }

    @Test
    fun `avec la rotation automatique coupée, l'écran reste en portrait et le visage se montre quand même`() {
        compose.setContent { BcTheme { CompanionRoute(link, enabled, side.side) } }
        compose.waitForIdle()

        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"work"}""")

        compose.onNodeWithContentDescription("Le compagnon travaille").assertExists()
        assertThat(link.listening).isTrue()
    }

    @Test
    fun `couché sur un bord, le visage est tourné d'un quart vers ce bord`() {
        assertThat(DeskSide.LeftEdge.quarter).isEqualTo(90f)
        assertThat(DeskSide.RightEdge.quarter).isEqualTo(-90f)
        assertThat(DeskSide.Upright.quarter).isEqualTo(0f)
    }

    @Test
    fun `tourné, le visage prend la hauteur de l'écran comme largeur`() {
        compose.setContent {
            BcTheme {
                Box(Modifier.size(100.dp, 200.dp)) {
                    Box(Modifier.testTag("screen").lyingOn(DeskSide.LeftEdge)) {
                        Box(Modifier.fillMaxSize().testTag("face"))
                    }
                }
            }
        }

        compose.onNodeWithTag("screen").assertWidthIsEqualTo(100.dp).assertHeightIsEqualTo(200.dp)
        compose.onNodeWithTag("face", useUnmergedTree = true)
            .assertWidthIsEqualTo(200.dp)
            .assertHeightIsEqualTo(100.dp)
    }

    @Test
    fun `relevé, les points du visage s'envolent en 0,5 s puis l'écoute se ferme et l'écran est noir`() {
        compose.mainClock.autoAdvance = false
        compose.setContent { BcTheme { CompanionRoute(link, enabled, side.side) } }
        compose.mainClock.advanceTimeBy(FRAME)
        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"work"}""")
        compose.mainClock.advanceTimeBy(FADE)
        compose.onNodeWithContentDescription("Le compagnon travaille").assertExists()

        side.current.value = DeskSide.Upright
        compose.mainClock.advanceTimeBy(FRAME)
        compose.onNodeWithContentDescription("Le compagnon travaille").assertExists()

        compose.mainClock.advanceTimeBy(FADE)
        compose.onNodeWithContentDescription("Le compagnon travaille").assertDoesNotExist()
        assertThat(link.listening).isFalse()
    }

    @Test
    @Config(qualifiers = "land")
    fun `lancé sur l'écran de verrouillage encore en paysage, le visage ne tourne pas une fois de plus`() {
        compose.setContent { BcTheme { Box(Modifier.testTag("screen")) { CompanionRoute(link, enabled, side.side) } } }
        compose.waitForIdle()
        link.open()
        compose.waitForIdle()

        val screen = compose.onNodeWithTag("screen").fetchSemanticsNode().size
        val face = compose.onNodeWithContentDescription("Le compagnon dort").fetchSemanticsNode().size
        assertThat(face.width > face.height).isTrue()
        assertThat(screen.width > screen.height).isTrue()
    }

    @Test
    fun `la fin du rêve arrête la lecture de l'accéléromètre`() {
        var dreaming by mutableStateOf(true)
        compose.setContent { BcTheme { if (dreaming) CompanionRoute(link, enabled, side.side) } }
        compose.waitForIdle()
        assertThat(side.watched).isTrue()

        dreaming = false
        compose.waitForIdle()

        assertThat(side.watched).isFalse()
    }

    @Test
    fun `un message enrichi avec work et subs affiche toujours le visage qui travaille`() {
        compose.setContent { BcTheme { CompanionRoute(link, enabled, side.side) } }
        compose.waitForIdle()

        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"work","work":"read","subs":"2"}""")

        compose.onNodeWithContentDescription("Le compagnon travaille").assertExists()
    }

    @Test
    fun `un enchaînement échec puis travail puis fini affiche toujours le compagnon fini`() {
        compose.setContent { BcTheme { CompanionRoute(link, enabled, side.side) } }
        compose.waitForIdle()

        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"fail"}""")
        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"work"}""")
        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"done"}""")

        compose.onNodeWithContentDescription("Le compagnon a fini").assertExists()
    }

    @Test
    fun `un travail rapide puis fini affiche le compagnon fini`() {
        compose.setContent { BcTheme { CompanionRoute(link, enabled, side.side) } }
        compose.waitForIdle()

        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"work"}""")
        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"done"}""")

        compose.onNodeWithContentDescription("Le compagnon a fini").assertExists()
    }

    private companion object {
        const val FRAME = 50L
        const val FADE = 1_100L
    }
}
