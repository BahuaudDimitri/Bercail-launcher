package io.github.bahuauddimitri.bercail.core.domain.companion

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import io.github.bahuauddimitri.bercail.core.testing.FakeCompanionLink
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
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

        assertThat(shown.last()).isEqualTo(one(CompanionState.Work))
        dream.cancel()
    }

    @Test
    fun `un message « wait » remplace le précédent par « t'attend »`() = runTest(UnconfinedTestDispatcher()) {
        val shown = mutableListOf<CompanionScreen>()
        val dream = launch { link.screen(sideways).collect(shown::add) }

        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"work"}""")
        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"wait"}""")

        assertThat(shown.last()).isEqualTo(one(CompanionState.Wait))
        dream.cancel()
    }

    @Test
    fun `une ligne illisible ne change rien`() = runTest(UnconfinedTestDispatcher()) {
        val shown = mutableListOf<CompanionScreen>()
        val dream = launch { link.screen(sideways).collect(shown::add) }

        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"wait"}""")
        link.send("bonjour")

        assertThat(shown.last()).isEqualTo(one(CompanionState.Wait))
        dream.cancel()
    }

    @Test
    fun `« off » endort le visage`() = runTest(UnconfinedTestDispatcher()) {
        val shown = mutableListOf<CompanionScreen>()
        val dream = launch { link.screen(sideways).collect(shown::add) }

        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"work"}""")
        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"off"}""")

        assertThat(shown.last()).isEqualTo(CompanionScreen.Asleep)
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
            assertThat(shown.last()).isEqualTo(one(CompanionState.Work))

            enabled.value = false
            assertThat(link.listening).isFalse()
            assertThat(shown.last()).isEqualTo(CompanionScreen.Dark)
            dream.cancel()
        }

    @Test
    fun `la prise ouverte, le visage dort jusqu'au premier message`() = runTest(UnconfinedTestDispatcher()) {
        val shown = mutableListOf<CompanionScreen>()
        val dream = launch { link.screen(sideways).collect(shown::add) }

        link.open()

        assertThat(shown.last()).isEqualTo(CompanionScreen.Asleep)
        dream.cancel()
    }

    @Test
    fun `la liste du PC s'affiche telle quelle, la plus récente d'abord`() = runTest(UnconfinedTestDispatcher()) {
        val shown = mutableListOf<CompanionScreen>()
        val dream = launch { link.screen(sideways).collect(shown::add) }

        link.send(
            """{"sessions":[{"id":"3f9a0c1e","name":"bercail","state":"work"},""" +
                """{"id":"0000000a","name":"api","state":"done"}]}"""
        )

        assertThat(shown.last()).isEqualTo(
            CompanionScreen.Sessions(
                listOf(
                    CompanionMessage("3f9a0c1e", "bercail", CompanionState.Work),
                    CompanionMessage("0000000a", "api", CompanionState.Done)
                )
            )
        )
        dream.cancel()
    }

    @Test
    fun `une liste vide du PC endort le visage, qui continue d'écouter`() = runTest(UnconfinedTestDispatcher()) {
        val shown = mutableListOf<CompanionScreen>()
        val dream = launch { link.screen(sideways).collect(shown::add) }

        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"work"}""")
        link.send("""{"sessions":[]}""")

        assertThat(shown.last()).isEqualTo(CompanionScreen.Asleep)
        assertThat(link.listening).isTrue()
        dream.cancel()
    }

    @Test
    fun `celle qui t'attend passe devant, et on sait combien attendent`() {
        val sessions = CompanionScreen.Sessions(
            listOf(
                CompanionMessage("0000000a", "api", CompanionState.Work),
                CompanionMessage("0000000b", "site", CompanionState.Wait),
                CompanionMessage("0000000c", "bercail", CompanionState.Wait)
            )
        )

        assertThat(sessions.lead.name).isEqualTo("site")
        assertThat(sessions.waiting).isEqualTo(2)
    }

    @Test
    fun `personne n'attend, la plus récente passe devant`() {
        val sessions = CompanionScreen.Sessions(
            listOf(
                CompanionMessage("0000000a", "api", CompanionState.Fail),
                CompanionMessage("0000000b", "site", CompanionState.Work)
            )
        )

        assertThat(sessions.lead.name).isEqualTo("api")
        assertThat(sessions.waiting).isEqualTo(0)
        assertThat(sessions.leadIndex).isEqualTo(0)
    }

    @Test
    fun `après une session terminée, settledDone rend la main à celle qui travaille sinon à celle en échec`() {
        val withWork = CompanionScreen.Sessions(
            listOf(
                CompanionMessage("0000000a", "api", CompanionState.Done),
                CompanionMessage("0000000b", "site", CompanionState.Work)
            ),
            settledDone = true
        )
        assertThat(withWork.leadIndex).isEqualTo(1)
        assertThat(withWork.lead.name).isEqualTo("site")

        val withFail = CompanionScreen.Sessions(
            listOf(
                CompanionMessage("0000000a", "api", CompanionState.Done),
                CompanionMessage("0000000b", "site", CompanionState.Fail)
            ),
            settledDone = true
        )
        assertThat(withFail.leadIndex).isEqualTo(1)
        assertThat(withFail.lead.name).isEqualTo("site")

        val allDone = CompanionScreen.Sessions(
            listOf(CompanionMessage("0000000a", "api", CompanionState.Done)),
            settledDone = true
        )
        assertThat(allDone.leadIndex).isEqualTo(0)
    }

    @Test
    fun `un travail court sans sous-agents finit en Quick`() = runTest(UnconfinedTestDispatcher()) {
        val shown = mutableListOf<CompanionScreen>()
        val dream = launch { link.screen(sideways).collect(shown::add) }

        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"work"}""")
        advanceTimeBy(5.seconds)
        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"done"}""")

        assertThat((shown.last() as CompanionScreen.Sessions).doneFeel).isEqualTo(CompanionDoneFeel.Quick)
        dream.cancel()
    }

    @Test
    fun `un travail long ou en plusieurs étapes finit en Sprint`() = runTest(UnconfinedTestDispatcher()) {
        val shown = mutableListOf<CompanionScreen>()
        val dream = launch { link.screen(sideways).collect(shown::add) }

        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"work","work":"read"}""")
        advanceTimeBy(8.seconds)
        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"work","work":"think"}""")
        advanceTimeBy(8.seconds)
        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"work","work":"code"}""")
        advanceTimeBy(4.seconds)
        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"done"}""")

        assertThat((shown.last() as CompanionScreen.Sessions).doneFeel).isEqualTo(CompanionDoneFeel.Sprint)
        dream.cancel()
    }

    @Test
    fun `un travail avec des sous-agents finit en Sprint même rapidement`() = runTest(UnconfinedTestDispatcher()) {
        val shown = mutableListOf<CompanionScreen>()
        val dream = launch { link.screen(sideways).collect(shown::add) }

        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"work","subs":"2"}""")
        advanceTimeBy(3.seconds)
        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"done"}""")

        assertThat((shown.last() as CompanionScreen.Sessions).doneFeel).isEqualTo(CompanionDoneFeel.Sprint)
        dream.cancel()
    }

    @Test
    fun `après un échec, réussir finit en Relief puis repart à zéro`() = runTest(UnconfinedTestDispatcher()) {
        val shown = mutableListOf<CompanionScreen>()
        val dream = launch { link.screen(sideways).collect(shown::add) }

        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"fail"}""")
        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"work"}""")
        advanceTimeBy(5.seconds)
        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"done"}""")
        assertThat((shown.last() as CompanionScreen.Sessions).doneFeel).isEqualTo(CompanionDoneFeel.Relief)

        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"work"}""")
        advanceTimeBy(5.seconds)
        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"done"}""")
        assertThat((shown.last() as CompanionScreen.Sessions).doneFeel).isEqualTo(CompanionDoneFeel.Quick)
        dream.cancel()
    }

    @Test
    fun `un second paquet done identique conserve la mémoire émotionnelle`() = runTest(UnconfinedTestDispatcher()) {
        val shown = mutableListOf<CompanionScreen>()
        val dream = launch { link.screen(sideways).collect(shown::add) }

        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"work"}""")
        advanceTimeBy(4.seconds)
        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"done"}""")
        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"done"}""")

        assertThat((shown.last() as CompanionScreen.Sessions).doneFeel).isEqualTo(CompanionDoneFeel.Quick)
        dream.cancel()
    }

    @Test
    fun `l'attente met le chrono en pause et une autre session ne contamine pas le ressenti`() =
        runTest(UnconfinedTestDispatcher()) {
            val shown = mutableListOf<CompanionScreen>()
            val dream = launch { link.screen(sideways).collect(shown::add) }

            link.send(
                """{"sessions":[{"id":"0000000a","name":"api","state":"fail"},""" +
                    """{"id":"0000000b","name":"site","state":"work"}]}"""
            )
            advanceTimeBy(5.seconds)
            link.send(
                """{"sessions":[{"id":"0000000a","name":"api","state":"fail"},""" +
                    """{"id":"0000000b","name":"site","state":"wait"}]}"""
            )
            advanceTimeBy(20.seconds)
            link.send(
                """{"sessions":[{"id":"0000000b","name":"site","state":"done"},""" +
                    """{"id":"0000000a","name":"api","state":"fail"}]}"""
            )
            assertThat((shown.last() as CompanionScreen.Sessions).doneFeel).isEqualTo(CompanionDoneFeel.Quick)

            link.send("""{"sessions":[{"id":"0000000a","name":"api","state":"done"}]}""")
            assertThat((shown.last() as CompanionScreen.Sessions).doneFeel).isEqualTo(CompanionDoneFeel.Relief)
            dream.cancel()
        }

    @Test
    fun `une liste vide oublie l'historique des sessions`() = runTest(UnconfinedTestDispatcher()) {
        val shown = mutableListOf<CompanionScreen>()
        val dream = launch { link.screen(sideways).collect(shown::add) }

        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"fail"}""")
        link.send("""{"sessions":[]}""")
        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"work"}""")
        advanceTimeBy(4.seconds)
        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"done"}""")

        assertThat((shown.last() as CompanionScreen.Sessions).doneFeel).isEqualTo(CompanionDoneFeel.Quick)
        dream.cancel()
    }

    @Test
    fun `un refus Bluetooth oublie aussi l'historique des sessions`() = runTest(UnconfinedTestDispatcher()) {
        val shown = mutableListOf<CompanionScreen>()
        val dream = launch { link.screen(sideways).collect(shown::add) }

        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"fail"}""")
        link.refuse()
        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"work"}""")
        advanceTimeBy(4.seconds)
        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"done"}""")

        assertThat((shown.last() as CompanionScreen.Sessions).doneFeel).isEqualTo(CompanionDoneFeel.Quick)
        dream.cancel()
    }

    private fun one(state: CompanionState) =
        CompanionScreen.Sessions(listOf(CompanionMessage("3f9a0c1e", "bercail", state)))
}
