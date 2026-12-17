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
 * so it says so with a « ? » instead of a face that keeps typing.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CompanionQuietTest {
    private val link = FakeCompanionLink()
    private val sideways = MutableStateFlow(true)

    @Test
    fun `« travaille » sans nouvelles pendant 10 minutes devient « ? »`() = runTest(UnconfinedTestDispatcher()) {
        val shown = mutableListOf<CompanionScreen>()
        val dream = launch { link.screen(sideways).collect(shown::add) }

        link.send(WORK)
        advanceTimeBy(10.minutes + 1.seconds)

        assertThat(shown.last()).isEqualTo(CompanionScreen.Lit("?", "bercail · sans nouvelles depuis 10 min"))
        dream.cancel()
    }

    @Test
    fun `un message avant les 10 minutes repousse le « ? »`() = runTest(UnconfinedTestDispatcher()) {
        val shown = mutableListOf<CompanionScreen>()
        val dream = launch { link.screen(sideways).collect(shown::add) }

        link.send(WORK)
        advanceTimeBy(9.minutes)
        link.send(WORK)
        advanceTimeBy(9.minutes)

        assertThat(shown.last()).isEqualTo(CompanionScreen.Session(CompanionState.Work, "bercail"))
        dream.cancel()
    }

    @Test
    fun `« t'attend » reste affiché même après une heure de silence`() = runTest(UnconfinedTestDispatcher()) {
        val shown = mutableListOf<CompanionScreen>()
        val dream = launch { link.screen(sideways).collect(shown::add) }

        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"wait"}""")
        advanceTimeBy(60.minutes)

        assertThat(shown.last()).isEqualTo(CompanionScreen.Session(CompanionState.Wait, "bercail"))
        dream.cancel()
    }

    @Test
    fun `après le « ? », un nouveau message remet le visage`() = runTest(UnconfinedTestDispatcher()) {
        val shown = mutableListOf<CompanionScreen>()
        val dream = launch { link.screen(sideways).collect(shown::add) }

        link.send(WORK)
        advanceTimeBy(11.minutes)
        link.send("""{"id":"3f9a0c1e","name":"bercail","state":"done"}""")

        assertThat(shown.last()).isEqualTo(CompanionScreen.Session(CompanionState.Done, "bercail"))
        dream.cancel()
    }

    private companion object {
        const val WORK = """{"id":"3f9a0c1e","name":"bercail","state":"work"}"""
    }
}
