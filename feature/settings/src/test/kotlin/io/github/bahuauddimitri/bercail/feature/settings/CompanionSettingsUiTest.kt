package io.github.bahuauddimitri.bercail.feature.settings

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isTrue
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcTheme
import io.github.bahuauddimitri.bercail.core.domain.access.Access
import io.github.bahuauddimitri.bercail.core.domain.settings.Settings
import io.github.bahuauddimitri.bercail.core.testing.FakeWorld
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The companion of the desk in the settings: off at first, then what it still needs, Bluetooth or the quick nap. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = PIXEL_9)
class CompanionSettingsUiTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val world = FakeWorld()
    private val asked = mutableListOf<Access>()

    private val stored: Settings get() = world.settings.settings.value

    private fun show() {
        val settings = SettingsViewModel(
            world.settings,
            world.apps,
            world.phone,
            world.updates,
            world.access,
            world.cities,
            world.mediaApps,
            world.messages,
            world.companionKit
        )
        compose.setContent {
            BcTheme { SettingsRoute(settings, onBack = {}, onAskAccess = { asked += it }, onOpenAccessPage = {}) }
        }
    }

    @Test
    fun `le compagnon de bureau est désactivé au départ, son interrupteur l'active et le garde`() {
        show()
        compose.onNodeWithText("Compagnon de bureau").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Compagnon de bureau").assertIsOff()

        compose.onNodeWithContentDescription("Compagnon de bureau").performScrollTo().performClick()

        assertThat(stored.companionEnabled).isTrue()
        compose.onNodeWithContentDescription("Compagnon de bureau").assertIsOn()
    }

    @Test
    fun `compagnon désactivé, la ligne du Bluetooth n'est pas proposée`() {
        world.access.refuse(Access.Bluetooth)
        show()

        compose.onNodeWithText("Ordinateur en Bluetooth").assertDoesNotExist()
    }

    @Test
    fun `compagnon activé sans Bluetooth, sa ligne offre « Autoriser », qui le demande à Android`() {
        world.settings.change { it.copy(companionEnabled = true) }
        world.access.refuse(Access.Bluetooth)
        show()
        compose.onNodeWithText("Toucher pour autoriser · Android range ce droit sous « Appareils à proximité »")
            .performScrollTo()
            .assertIsDisplayed()

        compose.onNodeWithText("Autoriser").performScrollTo().performClick()

        assertThat(asked).containsExactly(Access.Bluetooth)
    }

    @Test
    fun `compagnon activé, la veille rapide offre « Autoriser », qui ouvre la page d'Android`() {
        world.settings.change { it.copy(companionEnabled = true) }
        world.access.refuse(Access.SystemSettings)
        show()
        compose.onNodeWithText("Veille rapide sur le côté").performScrollTo().assertIsDisplayed()

        compose.onNodeWithText("Autoriser").performScrollTo().performClick()

        assertThat(asked).containsExactly(Access.SystemSettings)
    }

    @Test
    fun `compagnon désactivé, la veille rapide n'est pas proposée`() {
        show()

        compose.onNodeWithText("Veille rapide sur le côté").assertDoesNotExist()
    }

    @Test
    fun `compagnon désactivé, le partage du programme PC n'est pas proposé`() {
        show()

        compose.onNodeWithText("Programme du PC").assertDoesNotExist()
    }

    @Test
    fun `compagnon activé, le bouton « Envoyer » partage le programme du PC`() {
        world.settings.change { it.copy(companionEnabled = true) }
        show()
        compose.onNodeWithText("Programme du PC").performScrollTo().assertIsDisplayed()

        compose.onNodeWithText("Envoyer").performScrollTo().performClick()

        assertThat(world.companionKit.shared).isEqualTo(1)
    }

    @Test
    fun `compagnon désactivé, l'aperçu et le lien d'écran de veille ne sont pas proposés`() {
        show()

        compose.onNodeWithText("Écran de veille d'Android").assertDoesNotExist()
        compose.onNodeWithText("Aperçu du visage").assertDoesNotExist()
    }

    @Test
    fun `compagnon activé, « Écran de veille d'Android » ouvre la page d'Android`() {
        world.settings.change { it.copy(companionEnabled = true) }
        show()

        compose.onNodeWithText("Écran de veille d'Android").performScrollTo().performClick()

        assertThat(world.phone.visits).containsExactly("screen saver settings")
    }

    @Test
    fun `compagnon activé, « Aperçu du visage » ouvre l'aperçu, change d'expression et revient aux réglages`() {
        world.settings.change { it.copy(companionEnabled = true) }
        show()

        compose.onNodeWithText("Aperçu du visage").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Le compagnon travaille").assertExists()

        compose.onNodeWithText("T'attend").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Le compagnon attend une réponse").assertExists()

        compose.onNodeWithContentDescription("Retour aux réglages").performClick()
        compose.onNodeWithText("Réglages de Bercail").assertIsDisplayed()
    }

    @Test
    fun `l'aperçu du visage permet de changer de variante et de lancer une micro-scène`() {
        world.settings.change { it.copy(companionEnabled = true) }
        show()

        compose.onNodeWithText("Aperçu du visage").performScrollTo().performClick()
        compose.onNodeWithText("Eurêka").performScrollTo().performClick()
        compose.onNodeWithText("Groove").performScrollTo().performClick()
        compose.onNodeWithText("A fini").performScrollTo().performClick()
        compose.onNodeWithText("Ouf").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Le compagnon a fini").assertExists()

        compose.onNodeWithText("Bâillement").performScrollTo().performClick()
        compose.onNodeWithText("Luciole curieuse").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Le compagnon a fini").assertExists()
    }
}
