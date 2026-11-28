package io.github.bahuauddimitri.bercail.core.designsystem.component

import androidx.activity.ComponentActivity
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import io.github.bahuauddimitri.bercail.core.designsystem.PIXEL_9
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcTheme
import kotlin.math.roundToInt
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** What is touched to open an app says where it is on the screen, for the app to grow out of it. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PIXEL_9)
class BcOriginUiTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val touched = mutableListOf<BcBounds?>()

    /** Where the node is on the screen, in pixels, as the semantics see it. */
    private fun SemanticsNodeInteraction.onScreen(): BcBounds {
        val node = fetchSemanticsNode()
        val left = node.positionOnScreen.x.roundToInt()
        val top = node.positionOnScreen.y.roundToInt()
        return BcBounds(left, top, left + node.size.width, top + node.size.height)
    }

    @Test
    fun `toucher une icône du dock dit où elle est sur l'écran`() {
        val apps = listOf("Chrome", "Beeper").map { name -> BcDockApp(name, ImageBitmap(4, 4)) { touched += it } }
        compose.setContent { BcTheme { BcDock(apps) } }

        compose.onNodeWithContentDescription("Beeper").performClick()

        assertThat(touched).containsExactly(compose.onNodeWithContentDescription("Beeper").onScreen())
    }

    @Test
    fun `toucher un raccourci du menu dit où est sa ligne sur l'écran`() {
        val shortcuts = listOf("Nouvel onglet", "Navigation privée").map { label ->
            BcShortcut(label, glyph = null) { touched += it }
        }
        val chrome = BcDockApp("Chrome", ImageBitmap(4, 4), onLongClick = {}) {}
        compose.setContent { BcTheme { BcDock(listOf(chrome), menu = BcDockMenu("Chrome", shortcuts) {}) } }

        compose.onNodeWithContentDescription("Navigation privée").performClick()

        assertThat(touched).containsExactly(compose.onNodeWithContentDescription("Navigation privée").onScreen())
    }

    @Test
    fun `un bouton marqué dit, à son toucher, où il est sur l'écran`() {
        compose.setContent {
            BcTheme {
                val origin = rememberBcOrigin()
                BcButton("Ouvrir dans Spotify", onClick = { touched += origin.bounds() }, Modifier.opensFrom(origin))
            }
        }

        compose.onNodeWithText("Ouvrir dans Spotify").performClick()

        assertThat(touched.single()).isNotNull()
        assertThat(touched.single()).isEqualTo(compose.onNodeWithText("Ouvrir dans Spotify").onScreen())
    }

    @Test
    fun `une ligne marquée dit, à son toucher, où elle est sur l'écran`() {
        compose.setContent {
            BcTheme {
                val origin = rememberBcOrigin()
                BcListRow("Spotify", onClick = { touched += origin.bounds() }, Modifier.opensFrom(origin))
            }
        }

        compose.onNodeWithText("Spotify").performClick()

        assertThat(touched).containsExactly(compose.onNodeWithText("Spotify").onScreen())
    }

    @Test
    fun `ce qui n'est marqué nulle part ne dit rien de sa place`() {
        compose.setContent {
            BcTheme {
                val origin = rememberBcOrigin()
                BcButton("Ouvrir Beeper", onClick = { touched += origin.bounds() })
            }
        }

        compose.onNodeWithText("Ouvrir Beeper").performClick()

        assertThat(touched.single()).isNull()
    }
}
