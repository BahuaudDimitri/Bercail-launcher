package io.github.bahuauddimitri.bercail.core.domain.companion

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isTrue
import io.github.bahuauddimitri.bercail.core.testing.FakeCompanionLink
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * The companion's sleep: nothing going on on the PC, the face sleeps until the next news; after half an hour of
 * sleep, the screen goes black to spare the OLED screen, and keeps listening.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CompanionDozeTest {
    private val link = FakeCompanionLink()
    private val sideways = MutableStateFlow(true)

    @Test
    fun `« a fini » joue une fois, puis le visage s'endort`() = runTest(UnconfinedTestDispatcher()) {
        val shown = mutableListOf<CompanionScreen>()
        val dream = launch { link.screen(sideways).collect(shown::add) }

        link.send(DONE)
        assertThat(shown.last()).isEqualTo(one(CompanionState.Done))

        advanceTimeBy(DONE_SECONDS.seconds + 1.seconds)
        assertThat(shown.last()).isEqualTo(CompanionScreen.Asleep)
        dream.cancel()
    }

    @Test
    fun `une session qui travaille encore empêche de s'endormir`() = runTest(UnconfinedTestDispatcher()) {
        val shown = mutableListOf<CompanionScreen>()
        val dream = launch { link.screen(sideways).collect(shown::add) }

        link.send(
            """{"sessions":[{"id":"0000000a","name":"api","state":"done"},""" +
                """{"id":"0000000b","name":"site","state":"work"}]}"""
        )
        advanceTimeBy(1.minutes)

        assertThat(shown.last() is CompanionScreen.Sessions).isTrue()
        dream.cancel()
    }

    @Test
    fun `« t'attend » et « a échoué » restent affichés, ils demandent un geste`() =
        runTest(UnconfinedTestDispatcher()) {
            val shown = mutableListOf<CompanionScreen>()
            val dream = launch { link.screen(sideways).collect(shown::add) }

            link.send("""{"id":"3f9a0c1e","name":"bercail","state":"fail"}""")
            advanceTimeBy(1.minutes)
            assertThat(shown.last()).isEqualTo(one(CompanionState.Fail))

            link.send("""{"id":"3f9a0c1e","name":"bercail","state":"wait"}""")
            advanceTimeBy(1.minutes)
            assertThat(shown.last()).isEqualTo(one(CompanionState.Wait))
            dream.cancel()
        }

    @Test
    fun `après 30 minutes de sommeil sans nouvelles, l'écran s'éteint et écoute toujours`() =
        runTest(UnconfinedTestDispatcher()) {
            val shown = mutableListOf<CompanionScreen>()
            val dream = launch { link.screen(sideways).collect(shown::add) }

            link.open()
            advanceTimeBy(29.minutes)
            assertThat(shown.last()).isEqualTo(CompanionScreen.Asleep)

            advanceTimeBy(1.minutes + 1.seconds)
            assertThat(shown.last()).isEqualTo(CompanionScreen.Listening)
            assertThat(link.listening).isTrue()
            dream.cancel()
        }

    @Test
    fun `un nouveau hook réveille le visage, même dans le noir`() = runTest(UnconfinedTestDispatcher()) {
        val shown = mutableListOf<CompanionScreen>()
        val dream = launch { link.screen(sideways).collect(shown::add) }
        link.open()
        advanceTimeBy(31.minutes)

        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"work"}""")

        assertThat(shown.last()).isEqualTo(one(CompanionState.Work))
        dream.cancel()
    }

    private fun one(state: CompanionState) =
        CompanionScreen.Sessions(listOf(CompanionMessage("3f9a0c1e", "bercail", state)))

    private companion object {
        const val DONE = """{"id":"3f9a0c1e","name":"bercail","state":"done"}"""
    }
}
