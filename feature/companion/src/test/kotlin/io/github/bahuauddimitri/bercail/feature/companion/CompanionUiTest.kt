package io.github.bahuauddimitri.bercail.feature.companion

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import assertk.assertThat
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcTheme
import io.github.bahuauddimitri.bercail.core.testing.FakeCompanionLink
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The companion's screen saver, with a PC played by hand. The phone lies on its side unless a test stands it up. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "land")
class CompanionUiTest {
    @get:Rule
    val compose = createComposeRule()

    private val link = FakeCompanionLink()

    @Test
    fun `l'écran de veille reste noir sans message reçu, mais écoute`() {
        compose.setContent { BcTheme { CompanionRoute(link) } }

        compose.onNodeWithText("travaille").assertDoesNotExist()
        compose.onNodeWithText("t'attend").assertDoesNotExist()
        assertThat(link.listening).isTrue()
    }

    @Test
    fun `le message « wait » du PC affiche « t'attend » et le nom du dossier`() {
        compose.setContent { BcTheme { CompanionRoute(link) } }
        compose.waitForIdle()

        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"wait"}""")

        compose.onNodeWithText("t'attend").assertExists()
        compose.onNodeWithText("bercail").assertExists()
    }

    @Test
    fun `le message « work » du PC affiche « travaille »`() {
        compose.setContent { BcTheme { CompanionRoute(link) } }
        compose.waitForIdle()

        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"work"}""")

        compose.onNodeWithText("travaille").assertExists()
    }

    @Test
    @Config(qualifiers = "port")
    fun `debout, rien ne s'affiche et rien n'écoute`() {
        compose.setContent { BcTheme { CompanionRoute(link) } }
        compose.waitForIdle()

        assertThat(link.listening).isFalse()
    }

    @Test
    fun `la fin du rêve ferme l'écoute`() {
        var dreaming by mutableStateOf(true)
        compose.setContent { BcTheme { if (dreaming) CompanionRoute(link) } }
        compose.waitForIdle()
        assertThat(link.listening).isTrue()

        dreaming = false
        compose.waitForIdle()

        assertThat(link.listening).isFalse()
    }

    @Test
    fun `sans autorisation, l'écran dit « Bluetooth non autorisé »`() {
        compose.setContent { BcTheme { CompanionRoute(link) } }
        compose.waitForIdle()

        link.refuse()

        compose.onNodeWithText("Bluetooth non autorisé").assertExists()
    }
}
