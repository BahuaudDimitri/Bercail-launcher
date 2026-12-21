package io.github.bahuauddimitri.bercail.core.designsystem.brume

import android.content.Context
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import assertk.assertThat
import assertk.assertions.isEqualTo
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcMoment
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcMomentScope
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class BcPondUiTest {
    @get:Rule
    val compose = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val state = BcBrumeState()
    private var active by mutableStateOf(true)
    private var ground by mutableStateOf(BcPondGround.SummerPond)
    private var spotIndex by mutableIntStateOf(0)
    private var moment by mutableStateOf(BcMoment.Day)
    private var weather by mutableStateOf(BcWeather.Clear)
    private var daySeed by mutableIntStateOf(1)

    private fun showPond() = compose.setContent {
        BcTheme {
            BcMomentScope(moment) {
                BcPond(
                    ground = ground,
                    spotIndex = spotIndex,
                    active = active,
                    state = state,
                    weather = weather,
                    daySeed = daySeed,
                    modifier = Modifier.fillMaxSize().wakesBrume(state).testTag("pond")
                )
            }
        }
    }

    @Test
    fun `l'étang s'anime quand il est actif`() {
        showPond()

        assertThat(state.isAnimating).isEqualTo(true)
    }

    @Test
    fun `l'étang est immobile sous une feuille ou la recherche`() {
        active = false
        showPond()

        assertThat(state.isAnimating).isEqualTo(false)
    }

    @Test
    fun `l'étang se fige après 10 secondes sans toucher l'écran`() {
        showPond()

        compose.mainClock.advanceTimeBy(9_000)
        assertThat(state.isAnimating).isEqualTo(true)

        compose.mainClock.advanceTimeBy(1_500)
        assertThat(state.isAnimating).isEqualTo(false)
    }

    @Test
    fun `toucher l'écran relance l'animation de l'étang`() {
        showPond()
        compose.mainClock.advanceTimeBy(11_000)

        compose.onNodeWithTag("pond").performTouchInput { click() }
        compose.waitForIdle()

        assertThat(state.isAnimating).isEqualTo(true)
    }

    @Test
    fun `un changement de paysage ou de position relance l'étang`() {
        showPond()
        compose.mainClock.advanceTimeBy(11_000)

        ground = BcPondGround.SpringPond
        spotIndex = 3
        daySeed = 7
        compose.waitForIdle()

        assertThat(state.isAnimating).isEqualTo(true)
    }

    @Test
    fun `l'étang est immobile en économie d'énergie`() {
        shadowOf(context.getSystemService(PowerManager::class.java)).setIsPowerSaveMode(true)
        showPond()

        assertThat(state.isAnimating).isEqualTo(false)
    }

    @Test
    fun `l'étang est immobile quand Android supprime les animations`() {
        Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        showPond()

        assertThat(state.isAnimating).isEqualTo(false)
    }

    @Test
    fun `l'étang ne recompose pas à chaque image et dessine les douze biomes`() {
        showPond()
        val initialCompositions = state.compositions

        compose.mainClock.advanceTimeBy(300)
        compose.waitForIdle()

        assertThat(state.isAnimating).isEqualTo(true)
        assertThat(state.compositions).isEqualTo(initialCompositions)

        BcPondGround.entries.forEachIndexed { idx, nextGround ->
            ground = nextGround
            spotIndex = idx
            compose.waitForIdle()
            compose.mainClock.advanceTimeBy(250)
        }
    }

    @Test
    fun `la pluie, le vent et la neige se dessinent sans erreur sur le rebord de recherche`() {
        state.snowShelf = Rect(24f, 600f, 320f, 636f)
        showPond()

        BcWeather.entries.forEach { currentWeather ->
            weather = currentWeather
            ground = if (currentWeather == BcWeather.Snow) BcPondGround.WinterSnow else BcPondGround.SpringPond
            compose.waitForIdle()
            compose.mainClock.advanceTimeBy(250)
        }

        state.clearSnowShelf()
        assertThat(state.snowShelf).isEqualTo(Rect.Zero)
    }

    @Test
    fun `toucher le canard ou la grenouille est détecté et ne recompose pas`() {
        assertThat(pondHitAt(0.44f, 0.47f, 0)).isEqualTo(PondHit.Duck)
        assertThat(pondHitAt(0.25f, 0.56f, 0)).isEqualTo(PondHit.Frog)
        assertThat(pondHitAt(0.92f, 0.92f, 0)).isEqualTo(PondHit.None)
        assertThat(pondHitAt(-1f, -1f, 0)).isEqualTo(PondHit.None)

        showPond()
        compose.onNodeWithTag("pond").performTouchInput {
            click(Offset(width * 0.44f, height * 0.47f))
        }
        compose.waitForIdle()
        val afterTap = state.compositions

        compose.mainClock.advanceTimeBy(400)
        compose.waitForIdle()

        assertThat(state.isAnimating).isEqualTo(true)
        assertThat(state.compositions).isEqualTo(afterTap)

        compose.onNodeWithTag("pond").performTouchInput {
            click(Offset(width * 0.25f, height * 0.56f))
        }
        weather = BcWeather.Rain
        compose.waitForIdle()
        val afterFrogTap = state.compositions

        compose.mainClock.advanceTimeBy(400)
        compose.waitForIdle()

        assertThat(state.isAnimating).isEqualTo(true)
        assertThat(state.compositions).isEqualTo(afterFrogTap)
    }

    @Test
    fun `la lumière et les ombres changent sans erreur à chaque moment de la journée`() {
        showPond()
        BcMoment.entries.forEach { currentMoment ->
            moment = currentMoment
            compose.waitForIdle()
        }
        assertThat(state.isAnimating).isEqualTo(true)
    }
}
