package io.github.bahuauddimitri.bercail.core.domain.companion

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import io.github.bahuauddimitri.bercail.core.testing.FakeCompanionLink
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * What the screen saver shows. It starts dark; it only listens to the PC while the phone lies on its side, and the
 * end of the dream closes the listening.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CompanionScreenTest {
    private val link = FakeCompanionLink()
    private val sideways = MutableStateFlow(true)

    @Test
    fun `debout, l'écran reste noir et rien n'écoute`() = runTest(UnconfinedTestDispatcher()) {
        sideways.value = false
        val shown = mutableListOf<CompanionScreen>()
        val dream = launch { link.screen(sideways).collect(shown::add) }

        assertThat(shown).isEqualTo(listOf<CompanionScreen>(CompanionScreen.Dark))
        assertThat(link.listening).isFalse()
        dream.cancel()
    }

    @Test
    fun `sur le côté, l'écoute s'ouvre et l'écran reste noir jusqu'au premier message`() =
        runTest(UnconfinedTestDispatcher()) {
            val shown = mutableListOf<CompanionScreen>()
            val dream = launch { link.screen(sideways).collect(shown::add) }

            assertThat(link.listening).isTrue()
            assertThat(shown.last()).isEqualTo(CompanionScreen.Dark)
            dream.cancel()
        }

    @Test
    fun `un message « work » affiche « travaille » et le nom du dossier`() = runTest(UnconfinedTestDispatcher()) {
        val shown = mutableListOf<CompanionScreen>()
        val dream = launch { link.screen(sideways).collect(shown::add) }

        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"work"}""")

        assertThat(shown.last()).isEqualTo(CompanionScreen.Session(CompanionState.Work, "bercail"))
        dream.cancel()
    }

    @Test
    fun `un message « wait » remplace le précédent par « t'attend »`() = runTest(UnconfinedTestDispatcher()) {
        val shown = mutableListOf<CompanionScreen>()
        val dream = launch { link.screen(sideways).collect(shown::add) }

        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"work"}""")
        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"wait"}""")

        assertThat(shown.last()).isEqualTo(CompanionScreen.Session(CompanionState.Wait, "bercail"))
        dream.cancel()
    }

    @Test
    fun `une ligne illisible ne change rien`() = runTest(UnconfinedTestDispatcher()) {
        val shown = mutableListOf<CompanionScreen>()
        val dream = launch { link.screen(sideways).collect(shown::add) }

        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"wait"}""")
        link.send("bonjour")

        assertThat(shown.last()).isEqualTo(CompanionScreen.Session(CompanionState.Wait, "bercail"))
        dream.cancel()
    }

    @Test
    fun `« off » éteint l'écran`() = runTest(UnconfinedTestDispatcher()) {
        val shown = mutableListOf<CompanionScreen>()
        val dream = launch { link.screen(sideways).collect(shown::add) }

        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"work"}""")
        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"off"}""")

        assertThat(shown.last()).isEqualTo(CompanionScreen.Listening)
        dream.cancel()
    }

    @Test
    fun `remis debout, l'écoute se ferme et l'écran redevient noir`() = runTest(UnconfinedTestDispatcher()) {
        val shown = mutableListOf<CompanionScreen>()
        val dream = launch { link.screen(sideways).collect(shown::add) }
        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"work"}""")

        sideways.value = false

        assertThat(link.listening).isFalse()
        assertThat(shown.last()).isEqualTo(CompanionScreen.Dark)
        dream.cancel()
    }

    @Test
    fun `la fin du rêve ferme l'écoute`() = runTest(UnconfinedTestDispatcher()) {
        val dream = launch { link.screen(sideways).collect {} }
        assertThat(link.listening).isTrue()

        dream.cancel()

        assertThat(link.listening).isFalse()
    }

    @Test
    fun `sans autorisation, l'écran dit « Bluetooth non autorisé »`() = runTest(UnconfinedTestDispatcher()) {
        val shown = mutableListOf<CompanionScreen>()
        val dream = launch { link.screen(sideways).collect(shown::add) }

        link.refuse()

        assertThat(shown.last()).isEqualTo(
            CompanionScreen.Lit(
                "Bluetooth non autorisé",
                "Autorise « Appareils à proximité » pour Bercail dans les réglages d'Android"
            )
        )
        dream.cancel()
    }

    @Test
    fun `compagnon désactivé dans les réglages, l'écran reste noir et rien n'écoute, même sur le côté`() =
        runTest(UnconfinedTestDispatcher()) {
            val enabled = MutableStateFlow(false)
            val shown = mutableListOf<CompanionScreen>()
            val dream = launch { link.screen(sideways, enabled).collect(shown::add) }

            assertThat(shown).isEqualTo(listOf<CompanionScreen>(CompanionScreen.Dark))
            assertThat(link.listening).isFalse()
            dream.cancel()
        }

    @Test
    fun `activer le compagnon ouvre l'écoute, le désactiver la ferme et rend l'écran noir`() =
        runTest(UnconfinedTestDispatcher()) {
            val enabled = MutableStateFlow(false)
            val shown = mutableListOf<CompanionScreen>()
            val dream = launch { link.screen(sideways, enabled).collect(shown::add) }

            enabled.value = true
            assertThat(link.listening).isTrue()
            link.send("""{"id":"3f9a0c1e","name":"bercail","state":"work"}""")
            assertThat(shown.last()).isEqualTo(CompanionScreen.Session(CompanionState.Work, "bercail"))

            enabled.value = false
            assertThat(link.listening).isFalse()
            assertThat(shown.last()).isEqualTo(CompanionScreen.Dark)
            dream.cancel()
        }

    @Test
    fun `la prise ouverte, l'écran reste noir mais sait qu'il écoute`() = runTest(UnconfinedTestDispatcher()) {
        val shown = mutableListOf<CompanionScreen>()
        val dream = launch { link.screen(sideways).collect(shown::add) }

        link.open()

        assertThat(shown.last()).isEqualTo(CompanionScreen.Listening)
        dream.cancel()
    }

    @Test
    fun `chaque état garde son mot, « a fini » et « a échoué »`() {
        assertThat(CompanionScreen.Session(CompanionState.Done, "api").word).isEqualTo("a fini")
        assertThat(CompanionScreen.Session(CompanionState.Fail, "api").word).isEqualTo("a échoué")
    }
}
