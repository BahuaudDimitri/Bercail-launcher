package io.github.bahuauddimitri.bercail.core.domain.companion

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import io.github.bahuauddimitri.bercail.core.domain.settings.Settings
import io.github.bahuauddimitri.bercail.core.testing.FakeDeskPosture
import io.github.bahuauddimitri.bercail.core.testing.FakeScreenTimeout
import io.github.bahuauddimitri.bercail.core.testing.FakeSettingsSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * The quick nap: on the home screen, charging and on its side, the phone lets its screen go after 15 s, so that
 * Android starts the companion's screen saver. The user's own delay comes back as soon as one of these ends.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CompanionNapTest {
    private val settings = FakeSettingsSource(Settings(companionEnabled = true))
    private val posture = FakeDeskPosture(lying = false)
    private val timeout = FakeScreenTimeout(millis = 120_000)
    private val nap = CompanionNap(settings, posture, timeout)

    @Test
    fun `accueil affiché, en charge et sur le côté, l'écran s'éteint après 15 s`() =
        runTest(UnconfinedTestDispatcher()) {
            val home = launch { nap.whileHomeShown() }

            posture.lying.value = true

            assertThat(timeout.millis).isEqualTo(15_000)
            home.cancel()
        }

    @Test
    fun `remis debout ou débranché, le délai de l'utilisateur revient`() = runTest(UnconfinedTestDispatcher()) {
        val home = launch { nap.whileHomeShown() }
        posture.lying.value = true

        posture.lying.value = false

        assertThat(timeout.millis).isEqualTo(120_000)
        assertThat(timeout.saved).isNull()
        home.cancel()
    }

    @Test
    fun `l'accueil caché (l'écran de veille démarre), le délai de l'utilisateur revient`() =
        runTest(UnconfinedTestDispatcher()) {
            val home = launch { nap.whileHomeShown() }
            posture.lying.value = true

            home.cancel()

            assertThat(timeout.millis).isEqualTo(120_000)
            assertThat(posture.watched).isEqualTo(false)
        }

    @Test
    fun `compagnon éteint dans les réglages, rien ne change et la position n'est pas suivie`() =
        runTest(UnconfinedTestDispatcher()) {
            settings.change { it.copy(companionEnabled = false) }
            posture.lying.value = true
            val home = launch { nap.whileHomeShown() }

            assertThat(timeout.millis).isEqualTo(120_000)
            assertThat(posture.watched).isEqualTo(false)
            home.cancel()
        }

    @Test
    fun `un délai de 15 s laissé par un essai à la main n'est jamais gardé comme celui de l'utilisateur`() =
        runTest(UnconfinedTestDispatcher()) {
            timeout.millis = 15_000
            val home = launch { nap.whileHomeShown() }
            posture.lying.value = true

            posture.lying.value = false

            assertThat(timeout.millis).isEqualTo(30 * 60_000)
            home.cancel()
        }

    @Test
    fun `un délai trop court déjà gardé est remplacé par 30 min au prochain accueil`() =
        runTest(UnconfinedTestDispatcher()) {
            timeout.millis = 15_000
            timeout.saved = 15_000

            val home = launch { nap.whileHomeShown() }

            assertThat(timeout.millis).isEqualTo(30 * 60_000)
            assertThat(timeout.saved).isNull()
            home.cancel()
        }

    @Test
    fun `sans l'autorisation de modifier les paramètres système, rien ne change`() =
        runTest(UnconfinedTestDispatcher()) {
            timeout.writable = false
            val home = launch { nap.whileHomeShown() }

            posture.lying.value = true

            assertThat(timeout.millis).isEqualTo(120_000)
            home.cancel()
        }

    @Test
    fun `après un arrêt brutal, le délai gardé revient au prochain accueil`() = runTest(UnconfinedTestDispatcher()) {
        timeout.millis = 15_000
        timeout.saved = 120_000

        val home = launch { nap.whileHomeShown() }

        assertThat(timeout.millis).isEqualTo(120_000)
        assertThat(timeout.saved).isNull()
        home.cancel()
    }

    @Test
    fun `sans autorisation, la ligne invite à la donner d'un toucher`() {
        val line = napSourceLine(allowed = false)

        assertThat(line.title).isEqualTo("Veille rapide sur le côté")
        assertThat(line.detail)
            .isEqualTo("Toucher pour autoriser · Android range ce droit sous « Modifier les paramètres système »")
        assertThat(line.touchable).isEqualTo(true)
    }

    @Test
    fun `autorisée, la ligne dit quand l'écran de veille démarre`() {
        val line = napSourceLine(allowed = true)

        assertThat(line.detail)
            .isEqualTo("Sur l'accueil, en charge et sur le côté, l'écran de veille démarre après 15 s")
        assertThat(line.touchable).isEqualTo(false)
    }
}
