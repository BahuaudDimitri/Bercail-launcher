package io.github.bahuauddimitri.bercail.core.designsystem.component

import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import assertk.assertThat
import assertk.assertions.isBetween
import assertk.assertions.isCloseTo
import assertk.assertions.isFalse
import assertk.assertions.isGreaterThan
import assertk.assertions.isTrue
import io.github.bahuauddimitri.bercail.core.designsystem.PIXEL_9
import io.github.bahuauddimitri.bercail.core.designsystem.cancelBack
import io.github.bahuauddimitri.bercail.core.designsystem.finishBack
import io.github.bahuauddimitri.bercail.core.designsystem.moveBack
import io.github.bahuauddimitri.bercail.core.designsystem.startBack
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * The sheets during the system back gesture: they shrink a little from their bottom edge, as Material 3's sheets do,
 * close once it is let go, and come back to their size if it is taken back.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = PIXEL_9)
class BcSheetBackUiTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var open by mutableStateOf(true)

    private fun bounds(): DpRect = compose.onNodeWithTag(SHEET).getBoundsInRoot()

    private fun showSheet() {
        compose.setContent {
            BcTheme {
                BcSheet(visible = open, onDismiss = { open = false }, modifier = Modifier.testTag(SHEET)) {
                    Box(Modifier.fillMaxWidth().height(BODY).testTag(CONTENT))
                }
            }
        }
        compose.waitForIdle()
    }

    private fun showBandSheet() {
        compose.setContent {
            BcTheme {
                Box(Modifier.fillMaxSize()) {
                    BcBandSheet(
                        visible = open,
                        onClose = { open = false },
                        modifier = Modifier.align(Alignment.BottomCenter).testTag(SHEET)
                    ) {
                        Box(Modifier.fillMaxWidth().height(BODY).testTag(CONTENT))
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun backTo(progress: Float) {
        compose.startBack()
        compose.moveBack(progress)
        compose.waitForIdle()
    }

    @Test
    fun `pendant le geste retour, une feuille rétrécit depuis son bas`() {
        showSheet()
        val before = bounds()

        backTo(0.5f)

        val during = bounds()
        assertThat((before.width - during.width).value).isBetween(30f, 48f)
        assertThat((during.top - before.top).value).isBetween(15f, 24f)
        assertThat(during.bottom.value).isCloseTo(before.bottom.value, 1f)
        assertThat(open).isTrue()
    }

    @Test
    fun `au bout du geste retour, une feuille a 48 dp de moins en largeur et son haut 24 dp plus bas`() {
        showSheet()
        val before = bounds()

        backTo(1f)

        val during = bounds()
        assertThat((before.width - during.width).value).isCloseTo(48f, 0.5f)
        assertThat((during.top - before.top).value).isCloseTo(24f, 0.5f)
        assertThat(during.left.value - before.left.value).isCloseTo(24f, 0.5f)
    }

    @Test
    fun `le contenu de la feuille garde ses proportions pendant le geste retour`() {
        showSheet()
        val before = compose.onNodeWithTag(CONTENT).getBoundsInRoot()

        backTo(1f)

        val during = compose.onNodeWithTag(CONTENT).getBoundsInRoot()
        val shape = (during.height / during.width) / (before.height / before.width)
        assertThat(shape).isCloseTo(1f, 0.005f)
        assertThat((before.width - during.width).value).isGreaterThan(30f)
    }

    @Test
    fun `revenir en arrière pendant le geste rend sa taille à la feuille, sans la fermer`() {
        showSheet()
        val before = bounds()
        backTo(0.5f)

        compose.cancelBack()
        compose.waitForIdle()

        val after = bounds()
        assertThat(after.width.value).isCloseTo(before.width.value, 0.5f)
        assertThat(after.top.value).isCloseTo(before.top.value, 0.5f)
        assertThat(open).isTrue()
    }

    @Test
    fun `lâcher le geste retour ferme la feuille`() {
        showSheet()
        backTo(0.5f)

        compose.finishBack()
        compose.waitForIdle()

        assertThat(open).isFalse()
    }

    @Test
    fun `la feuille du bandeau rétrécit aussi pendant le geste retour, et se ferme une fois lâché`() {
        showBandSheet()
        val before = compose.onNodeWithTag(CONTENT).getBoundsInRoot()

        backTo(1f)
        val during = compose.onNodeWithTag(CONTENT).getBoundsInRoot()
        compose.finishBack()
        compose.waitForIdle()

        // The content, inside the sheet's margins, shrinks in proportion: a little less than the sheet's 48 dp.
        assertThat((before.width - during.width).value).isBetween(40f, 48f)
        assertThat(during.top.value).isGreaterThan(before.top.value + 15f)
        assertThat(open).isFalse()
    }

    @Test
    fun `sans animations, le geste retour ne montre rien et ferme la feuille une fois lâché`() {
        val resolver = ApplicationProvider.getApplicationContext<android.content.Context>().contentResolver
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        showSheet()
        val before = bounds()

        backTo(0.5f)
        val during = bounds()
        compose.finishBack()
        compose.waitForIdle()

        assertThat(during.width.value).isCloseTo(before.width.value, 0.5f)
        assertThat(during.top.value).isCloseTo(before.top.value, 0.5f)
        assertThat(open).isFalse()
    }

    private companion object {
        const val SHEET = "sheet"
        const val CONTENT = "content"
        val BODY = 300.dp
    }
}
