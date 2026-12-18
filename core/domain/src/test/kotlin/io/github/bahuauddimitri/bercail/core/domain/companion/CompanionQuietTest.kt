package io.github.bahuauddimitri.bercail.core.domain.companion

import assertk.assertThat
import assertk.assertions.isEqualTo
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
 * A PC that works sends news often; ten minutes of silence while it « works » means the companion no longer knows,
 * so its face dozes off instead of typing on.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CompanionQuietTest {
    private val link = FakeCompanionLink()
    private val sideways = MutableStateFlow(true)

    @Test
    fun `« travaille » sans nouvelles pendant 10 minutes devient somnolent`() = runTest(UnconfinedTestDispatcher()) {
        val shown = mutableListOf<CompanionScreen>()
        val dream = launch { link.screen(sideways).collect(shown::add) }

        link.send(WORK)
        advanceTimeBy(10.minutes + 1.seconds)

        assertThat(shown.last()).isEqualTo(one(CompanionState.Work).copy(quiet = true))
        dream.cancel()
    }

    @Test
    fun `un message avant les 10 minutes repousse la somnolence`() = runTest(UnconfinedTestDispatcher()) {
        val shown = mutableListOf<CompanionScreen>()
        val dream = launch { link.screen(sideways).collect(shown::add) }

        link.send(WORK)
        advanceTimeBy(9.minutes)
        link.send(WORK)
        advanceTimeBy(9.minutes)

        assertThat(shown.last()).isEqualTo(one(CompanionState.Work))
        dream.cancel()
    }

    @Test
    fun `« t'attend » reste affiché même après une heure de silence`() = runTest(UnconfinedTestDispatcher()) {
        val shown = mutableListOf<CompanionScreen>()
        val dream = launch { link.screen(sideways).collect(shown::add) }

        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"wait"}""")
        advanceTimeBy(60.minutes)

        assertThat(shown.last()).isEqualTo(one(CompanionState.Wait))
        dream.cancel()
    }

    @Test
    fun `après la somnolence, un nouveau message remet le visage`() = runTest(UnconfinedTestDispatcher()) {
        val shown = mutableListOf<CompanionScreen>()
        val dream = launch { link.screen(sideways).collect(shown::add) }

        link.send(WORK)
        advanceTimeBy(11.minutes)
        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"done"}""")

        assertThat(shown.last()).isEqualTo(one(CompanionState.Done))
        dream.cancel()
    }

    @Test
    fun `une session t'attend devant une autre qui travaille, pas de somnolence`() =
        runTest(UnconfinedTestDispatcher()) {
            val shown = mutableListOf<CompanionScreen>()
            val dream = launch { link.screen(sideways).collect(shown::add) }

            link.send(
                """{"sessions":[{"id":"3f9a0c1e","name":"bercail","state":"work"},""" +
                    """{"id":"0000000a","name":"api","state":"wait"}]}"""
            )
            advanceTimeBy(30.minutes)

            assertThat((shown.last() as CompanionScreen.Sessions).quiet).isEqualTo(false)
            dream.cancel()
        }

    private fun one(state: CompanionState) =
        CompanionScreen.Sessions(listOf(CompanionMessage("3f9a0c1e", "bercail", state)))

    private companion object {
        const val WORK = """{"id":"3f9a0c1e","name":"bercail","state":"work"}"""
    }
}
