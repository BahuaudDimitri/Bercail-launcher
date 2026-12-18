package io.github.bahuauddimitri.bercail.feature.companion

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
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
import io.github.bahuauddimitri.bercail.core.testing.FakeCompanionLink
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
@Config(qualifiers = "land")
class CompanionUiTest {
    @get:Rule
    val compose = createComposeRule()

    private val link = FakeCompanionLink()
    private val enabled = MutableStateFlow(true)

    @Test
    fun `l'écran de veille reste noir sans message reçu, mais écoute`() {
        compose.setContent { BcTheme { CompanionRoute(link, enabled) } }

        compose.onNodeWithContentDescription("Le compagnon travaille").assertDoesNotExist()
        assertThat(link.listening).isTrue()
    }

    @Test
    fun `le visage parle seul, sans mot ni nom de dossier`() {
        compose.setContent { BcTheme { CompanionRoute(link, enabled) } }
        compose.waitForIdle()

        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"wait"}""")

        compose.onNodeWithContentDescription("Le compagnon attend une réponse").assertExists()
        compose.onNodeWithText("t'attend").assertDoesNotExist()
        compose.onNodeWithText("bercail").assertDoesNotExist()
    }

    @Test
    fun `la liste du PC montre celle qui attend, et combien attendent`() {
        compose.setContent { BcTheme { CompanionRoute(link, enabled) } }
        compose.waitForIdle()

        link.send(
            """{"sessions":[{"id":"0000000a","name":"api","state":"work"},""" +
                """{"id":"0000000b","name":"site","state":"wait"},{"id":"0000000c","name":"bercail","state":"wait"}]}"""
        )

        compose.onNodeWithContentDescription("2 sessions attendent une réponse").assertExists()
    }

    @Test
    @Config(qualifiers = "port")
    fun `debout, rien ne s'affiche et rien n'écoute`() {
        compose.setContent { BcTheme { CompanionRoute(link, enabled) } }
        compose.waitForIdle()

        assertThat(link.listening).isFalse()
    }

    @Test
    fun `la fin du rêve ferme l'écoute`() {
        var dreaming by mutableStateOf(true)
        compose.setContent { BcTheme { if (dreaming) CompanionRoute(link, enabled) } }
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
            CompositionLocalProvider(LocalLifecycleOwner provides dream) { BcTheme { CompanionRoute(link, enabled) } }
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
        compose.setContent { BcTheme { CompanionRoute(link, enabled) } }
        compose.waitForIdle()

        link.refuse()

        compose.onNodeWithText("Bluetooth non autorisé").assertExists()
    }

    @Test
    fun `compagnon désactivé dans les réglages, rien n'écoute et l'écran de veille se ferme`() {
        enabled.value = false
        var closed = 0
        compose.setContent { BcTheme { CompanionRoute(link, enabled, onDisabled = { closed++ }) } }
        compose.waitForIdle()

        assertThat(link.listening).isFalse()
        assertThat(closed).isEqualTo(1)
    }

    @Test
    fun `désactiver le compagnon pendant l'écran de veille ferme l'écoute et l'écran de veille`() {
        var closed = 0
        compose.setContent { BcTheme { CompanionRoute(link, enabled, onDisabled = { closed++ }) } }
        compose.waitForIdle()
        assertThat(link.listening).isTrue()

        enabled.value = false
        compose.waitForIdle()

        assertThat(link.listening).isFalse()
        assertThat(closed).isEqualTo(1)
    }

    @Test
    fun `en version de mise au point, un point discret dit que la prise Bluetooth est ouverte`() {
        compose.setContent { BcTheme { CompanionRoute(link, enabled, showListening = true) } }
        compose.waitForIdle()
        compose.onNodeWithTag(LISTENING_TAG).assertDoesNotExist()

        link.open()

        compose.onNodeWithTag(LISTENING_TAG).assertExists()
    }

    @Test
    fun `en version publiée, la prise ouverte ne montre rien, noir pur`() {
        compose.setContent { BcTheme { CompanionRoute(link, enabled) } }
        compose.waitForIdle()

        link.open()

        compose.onNodeWithTag(LISTENING_TAG).assertDoesNotExist()
    }

    @Test
    fun `chaque état du PC a son visage`() {
        compose.setContent { BcTheme { CompanionRoute(link, enabled) } }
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
        compose.setContent { BcTheme { CompanionRoute(link, enabled) } }
        compose.waitForIdle()

        link.refuse()

        compose.onNodeWithText("Bluetooth non autorisé").assertExists()
        compose.onNodeWithContentDescription("Le compagnon travaille").assertDoesNotExist()
    }
}
