package io.github.bahuauddimitri.bercail.core.designsystem.component

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.bahuauddimitri.bercail.core.designsystem.PIXEL_9
import io.github.bahuauddimitri.bercail.core.designsystem.captureComponent
import io.github.bahuauddimitri.bercail.core.designsystem.moveBack
import io.github.bahuauddimitri.bercail.core.designsystem.startBack
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcColors
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A sheet and the search half way through the system back gesture, over two pastel blocks that show the glass. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PIXEL_9)
class BcBackScreenshotTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    /** The back gesture from the left edge, half way, held there. */
    private fun halfWayBack() {
        compose.startBack()
        compose.moveBack(HALF_WAY)
        compose.waitForIdle()
    }

    @Test
    fun `une feuille à mi-geste retour correspond à sa capture`() =
        compose.captureComponent("sheet_back_half_way", before = { halfWayBack() }) {
            Box(Modifier.size(380.dp, 560.dp).clipToBounds()) {
                Blocks()
                BcSheet(visible = true, onDismiss = {}, modifier = Modifier.height(320.dp)) {
                    BcSheetHeader("Écouter")
                    BcListRow("Spotify", onClick = {
                    }, subtitle = "Reprendre « Nekketsu »", leading = BcLeading.Initials("S"))
                    BcListRow("YouTube Music", onClick = {}, leading = BcLeading.Initials("Y"))
                    BcListRow("Deezer", onClick = {}, leading = BcLeading.Initials("D"))
                }
            }
        }

    @Test
    fun `la recherche à mi-geste retour correspond à sa capture`() =
        compose.captureComponent("band_search_back_half_way", before = { halfWayBack() }) {
            Box(Modifier.size(380.dp, 560.dp)) {
                Blocks()
                BcBand(onOpen = {}, searching = true, onCloseSearch = {}) {
                    Column(Modifier.weight(1f)) {
                        BcPanelHeader("Toutes les apps", onBack = {}, backDescription = "Fermer la recherche")
                        BcSectionLabel("Dock")
                        BcListRow("Chrome", onClick = {}, leading = BcLeading.Icon(BcIcons.Web))
                        BcListRow("Beeper", onClick = {}, leading = BcLeading.Initials("B"))
                    }
                    BcSearchField(value = "", onValueChange = {})
                }
            }
        }

    private companion object {
        const val HALF_WAY = 0.5f
    }
}

/** Two pastel blocks, one above the other, behind the glass. */
@Composable
private fun Blocks() {
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().weight(1f).background(BcColors.pastelCoral))
        Box(Modifier.fillMaxWidth().weight(1f).background(BcColors.pastelBlue))
    }
}
