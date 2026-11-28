package io.github.bahuauddimitri.bercail.core.designsystem.component

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import io.github.bahuauddimitri.bercail.core.designsystem.PIXEL_9
import io.github.bahuauddimitri.bercail.core.designsystem.RecordingHaptics
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcPastel
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The phone vibrates at a few moments only, with Android's named effects (they follow the phone's own setting): a
 * long press that opens the dock's shortcuts, a home control or a switch turned on or off by the finger, moving the
 * position along Écoute's arc, and a message sent. Pulling a sheet is tested with the sheet (BcSheetPullUiTest).
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PIXEL_9)
class BcHapticsUiTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val haptics = RecordingHaptics()

    private fun show(content: @Composable () -> Unit) = compose.setContent { haptics.Provide { BcTheme(content) } }

    // ---------- the dock's long press ----------

    private var menu by mutableStateOf<BcDockMenu?>(null)

    private fun chromeMenu() = BcDockMenu(
        app = "Chrome",
        shortcuts = listOf(BcShortcut("Nouvel onglet", glyph = ImageBitmap(4, 4)) {}),
        onDismiss = { menu = null }
    )

    private fun dock(onLongClick: (() -> Unit)?) = show {
        BcDock(listOf(BcDockApp("Chrome", glyph = null, onLongClick = onLongClick) {}), menu = menu)
    }

    @Test
    fun `un toucher long qui ouvre les raccourcis du dock vibre une fois, comme un appui long`() {
        dock(onLongClick = { menu = chromeMenu() })

        compose.onNodeWithContentDescription("Chrome").performTouchInput { longClick() }
        compose.waitForIdle()

        compose.onNodeWithContentDescription("Nouvel onglet").assertExists()
        assertThat(haptics.felt).containsExactly(HapticFeedbackType.LongPress)
    }

    @Test
    fun `un toucher long sur le dock qui n'ouvre aucun menu ne vibre pas`() {
        dock(onLongClick = {})

        compose.onNodeWithContentDescription("Chrome").performTouchInput { longClick() }
        compose.waitForIdle()

        assertThat(haptics.felt).isEmpty()
    }

    @Test
    fun `un toucher long sur une app du dock sans raccourcis ne vibre pas`() {
        dock(onLongClick = null)

        compose.onNodeWithContentDescription("Chrome").performTouchInput { longClick() }
        compose.waitForIdle()

        assertThat(haptics.felt).isEmpty()
    }

    // ---------- the home controls and the switches ----------

    private var on by mutableStateOf(false)

    private fun lamp() = show {
        BcRing("Salon", "60 %", BcRingMark.Icon(BcIcons.Lamp), BcPastel.Apricot, on = on, onToggle = { on = !on })
    }

    @Test
    fun `la commande de la maison qui s'allume sous le doigt vibre « marche »`() {
        lamp()

        compose.onNodeWithContentDescription("Salon").performClick()

        assertThat(haptics.felt).containsExactly(HapticFeedbackType.ToggleOn)
    }

    @Test
    fun `la commande de la maison qui s'éteint sous le doigt vibre « arrêt »`() {
        on = true
        lamp()

        compose.onNodeWithContentDescription("Salon").performClick()

        assertThat(haptics.felt).containsExactly(HapticFeedbackType.ToggleOff)
    }

    @Test
    fun `une commande de la maison allumée d'ailleurs ne vibre pas`() {
        lamp()

        on = true
        compose.waitForIdle()

        assertThat(haptics.felt).isEmpty()
    }

    private fun switch() = show { BcSwitch(on, onCheckedChange = { on = it }, contentDescription = "Lecture") }

    @Test
    fun `l'interrupteur qui s'allume vibre « marche »`() {
        switch()

        compose.onNodeWithContentDescription("Lecture").performClick()

        assertThat(haptics.felt).containsExactly(HapticFeedbackType.ToggleOn)
    }

    @Test
    fun `l'interrupteur qui s'éteint vibre « arrêt »`() {
        on = true
        switch()

        compose.onNodeWithContentDescription("Lecture").performClick()

        assertThat(haptics.felt).containsExactly(HapticFeedbackType.ToggleOff)
    }

    @Test
    fun `un interrupteur changé d'ailleurs ne vibre pas`() {
        switch()

        on = true
        compose.waitForIdle()

        assertThat(haptics.felt).isEmpty()
    }

    private fun row(toggles: Boolean?) = show { BcListRow("Salon", onClick = {}, toggles = toggles) }

    @Test
    fun `une ligne dont le toucher allume ce qu'elle bascule vibre « marche »`() {
        row(toggles = false)

        compose.onNodeWithText("Salon").performClick()

        assertThat(haptics.felt).containsExactly(HapticFeedbackType.ToggleOn)
    }

    @Test
    fun `une ligne dont le toucher éteint ce qu'elle bascule vibre « arrêt »`() {
        row(toggles = true)

        compose.onNodeWithText("Salon").performClick()

        assertThat(haptics.felt).containsExactly(HapticFeedbackType.ToggleOff)
    }

    @Test
    fun `une ligne dont le toucher ouvre autre chose ne vibre pas`() {
        row(toggles = null)

        compose.onNodeWithText("Salon").performClick()

        assertThat(haptics.felt).isEmpty()
    }

    // ---------- moving along Écoute's arc ----------

    private fun arc(seekable: Boolean = true) = show {
        BcArcProgress(
            progress = 0f,
            elapsed = "0:00",
            duration = "18:00",
            onSeek = if (seekable) ({}) else null,
            modifier = Modifier.testTag(ARC)
        )
    }

    /** The point of the arc at [fraction], in the component. */
    private fun point(fraction: Float): Offset = with(compose.density) {
        val width = compose.onNodeWithTag(ARC).fetchSemanticsNode().size.width
        Offset(width / 2f, BcArcProgressCurveCentre.toPx()) + arcPoint(fraction, BcArcProgressRadius.toPx())
    }

    /** Puts a finger on the arc at [from], slides it along the arc by hundredths up to [to], and lifts it. */
    private fun slideAlongArc(from: Int, to: Int) {
        val points = (from..to).map { point(it / HUNDREDTHS) }
        compose.onNodeWithTag(ARC).performTouchInput {
            down(points.first())
            points.drop(1).forEach { moveTo(it) }
            up()
        }
    }

    @Test
    fun `toucher l'arc pour s'y rendre donne un seul tic`() {
        arc()

        compose.onNodeWithTag(ARC).performTouchInput { click(point(0.5f)) }

        assertThat(haptics.felt).containsExactly(HapticFeedbackType.SegmentTick)
    }

    @Test
    fun `glisser sur l'arc donne un tic fin à chaque vingtième de la piste franchi`() {
        arc()

        // From 12 % to 58 %: the twentieths at 15, 20, 25, 30, 35, 40, 45, 50 and 55 % are crossed.
        slideAlongArc(from = 12, to = 58)

        assertThat(haptics.felt).containsExactly(
            HapticFeedbackType.SegmentTick,
            *Array(9) { HapticFeedbackType.SegmentFrequentTick }
        )
    }

    @Test
    fun `parcourir tout l'arc donne vingt tics fins, pas un de plus`() {
        arc()

        slideAlongArc(from = 0, to = 100)

        assertThat(haptics.felt).containsExactly(
            HapticFeedbackType.SegmentTick,
            *Array(20) { HapticFeedbackType.SegmentFrequentTick }
        )
    }

    @Test
    fun `sans déplacement possible dans l'app, l'arc ne vibre pas`() {
        arc(seekable = false)

        slideAlongArc(from = 12, to = 58)

        assertThat(haptics.felt).isEmpty()
    }

    // ---------- sending a message ----------

    @Test
    fun `envoyer un message vibre « confirmé »`() {
        var sent = 0
        show { BcReplyField(value = "À tout de suite", onValueChange = {}, onSend = { sent++ }) }

        compose.onNodeWithContentDescription("Envoyer").performClick()

        assertThat(haptics.felt).containsExactly(HapticFeedbackType.Confirm)
        assertThat(sent).isEqualTo(1)
    }

    @Test
    fun `sans rien à envoyer, toucher Envoyer ne vibre pas`() {
        show { BcReplyField(value = "", onValueChange = {}, onSend = {}) }

        compose.onNodeWithContentDescription("Envoyer").performClick()

        assertThat(haptics.felt).isEmpty()
    }

    private companion object {
        const val ARC = "arc"
        const val HUNDREDTHS = 100f
    }
}
