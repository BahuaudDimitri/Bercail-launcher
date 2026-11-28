package io.github.bahuauddimitri.bercail.core.designsystem.component

import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import assertk.assertThat
import assertk.assertions.isBetween
import assertk.assertions.isCloseTo
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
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
import org.robolectric.annotation.GraphicsMode

/**
 * The full screens (the search, the settings) and the dock's menu during the system back gesture: the screens shrink
 * to 90 %, round their corners and slide 8 dp away from the edge; the menu fades and shrinks a little. Let go, they
 * close; taken back, they come back as they were.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PIXEL_9)
class BcScreenBackUiTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var closed = 0
    private var menu by mutableStateOf<BcDockMenu?>(null)

    private fun bounds(tag: String): DpRect = compose.onNodeWithTag(tag).getBoundsInRoot()

    private val DpRect.middle get() = (left + right) / 2

    private fun showSearch() {
        compose.setContent {
            BcTheme {
                Box(Modifier.fillMaxSize()) {
                    BcBand(
                        onOpen = {},
                        searching = true,
                        onCloseSearch = { closed++ },
                        modifier = Modifier.align(Alignment.BottomCenter).testTag(SCREEN)
                    ) {
                        BcText("Liste", modifier = Modifier.weight(1f))
                        BcSearchField(value = "", onValueChange = {})
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun showPanel() {
        compose.setContent {
            BcTheme {
                BcPanel(
                    "Réglages de Bercail",
                    onBack = { closed++ },
                    backDescription = "Retour à la recherche",
                    modifier = Modifier.testTag(SCREEN)
                ) {
                    BcSettingRow("Ligne du temps")
                }
            }
        }
        compose.waitForIdle()
    }

    private fun showMenu() {
        menu = BcDockMenu(
            app = "Chrome",
            shortcuts = listOf(BcShortcut("Nouvel onglet", glyph = ImageBitmap(4, 4)) {}),
            onDismiss = { menu = null }
        )
        compose.setContent {
            BcTheme {
                BcDock(listOf(BcDockApp("Chrome", glyph = ImageBitmap(4, 4)) {}), menu = menu)
            }
        }
        compose.waitForIdle()
    }

    private fun backTo(progress: Float, edge: Int = BackEventCompat.EDGE_LEFT) {
        compose.startBack(edge)
        compose.moveBack(progress, edge)
        compose.waitForIdle()
    }

    @Test
    fun `au bout du geste retour, la recherche a rétréci à 90 % et glissé de 8 dp à l'opposé du bord`() {
        showSearch()
        val before = bounds(SCREEN)

        backTo(1f, BackEventCompat.EDGE_LEFT)

        val during = bounds(SCREEN)
        assertThat(during.width / before.width).isCloseTo(0.9f, 0.002f)
        assertThat((during.middle - before.middle).value).isCloseTo(8f, 0.5f)
    }

    @Test
    fun `depuis le bord droit, la recherche glisse vers la gauche`() {
        showSearch()
        val before = bounds(SCREEN)

        backTo(1f, BackEventCompat.EDGE_RIGHT)

        assertThat((bounds(SCREEN).middle - before.middle).value).isCloseTo(-8f, 0.5f)
    }

    @Test
    fun `à mi-geste, la recherche a déjà rétréci, sans se fermer`() {
        showSearch()
        val before = bounds(SCREEN)

        backTo(0.5f)

        assertThat(bounds(SCREEN).width / before.width).isBetween(0.9f, 0.95f)
        assertThat(closed).isEqualTo(0)
    }

    @Test
    fun `revenir en arrière rend la recherche entière, lâcher la ferme`() {
        showSearch()
        val before = bounds(SCREEN)
        backTo(0.5f)

        compose.cancelBack()
        compose.waitForIdle()
        val after = bounds(SCREEN)
        backTo(0.5f)
        compose.finishBack()
        compose.waitForIdle()

        assertThat(after.width.value).isCloseTo(before.width.value, 0.5f)
        assertThat(after.middle.value).isCloseTo(before.middle.value, 0.5f)
        assertThat(closed).isEqualTo(1)
    }

    @Test
    fun `pendant le geste retour, les réglages rétrécissent comme la recherche, et se ferment une fois lâché`() {
        showPanel()
        val before = bounds(SCREEN)

        backTo(1f)
        val during = bounds(SCREEN)
        compose.finishBack()
        compose.waitForIdle()

        assertThat(during.width / before.width).isCloseTo(0.9f, 0.002f)
        assertThat(closed).isEqualTo(1)
    }

    @Test
    fun `revenir en arrière rend aux réglages toute leur taille`() {
        showPanel()
        val before = bounds(SCREEN)
        backTo(1f)

        compose.cancelBack()
        compose.waitForIdle()

        assertThat(bounds(SCREEN).width.value).isCloseTo(before.width.value, 0.5f)
        assertThat(closed).isEqualTo(0)
    }

    @Test
    fun `pendant le geste retour, le menu des raccourcis rétrécit un peu, et se ferme une fois lâché`() {
        showMenu()
        val row = compose.onNodeWithContentDescription("Nouvel onglet")
        val before = row.getBoundsInRoot()

        backTo(1f)
        val during = row.getBoundsInRoot()
        compose.finishBack()
        compose.waitForIdle()

        assertThat(during.width / before.width).isCloseTo(0.95f, 0.002f)
        assertThat(menu).isNull()
        compose.onAllNodesWithText("Nouvel onglet").assertCountEquals(0)
    }

    @Test
    fun `revenir en arrière garde le menu des raccourcis ouvert, à sa taille`() {
        showMenu()
        val row = compose.onNodeWithContentDescription("Nouvel onglet")
        val before = row.getBoundsInRoot()
        backTo(1f)

        compose.cancelBack()
        compose.waitForIdle()

        assertThat(row.getBoundsInRoot().width.value).isCloseTo(before.width.value, 0.5f)
    }

    private companion object {
        const val SCREEN = "screen"
    }
}
