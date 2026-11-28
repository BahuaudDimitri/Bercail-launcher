package io.github.bahuauddimitri.bercail.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import assertk.assertThat
import assertk.assertions.isBetween
import assertk.assertions.isGreaterThan
import io.github.bahuauddimitri.bercail.core.designsystem.PIXEL_9
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcMotion
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcSpring
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * What moves in space moves on a spring without a bounce (and no longer on a fixed duration and curve): a sheet
 * opened or closed by a touch, the band's sheet, the band growing, a slid line coming back.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = PIXEL_9)
class BcSpringsUiTest {
    @get:Rule
    val compose = createComposeRule()

    private val motion = BcMotion.forAnimatorScale(1f)
    private var visible by mutableStateOf(false)
    private var tall by mutableStateOf(false)

    /** How far along its way [spring] is, let go still, after [frames] frames. */
    private fun BcSpring.after(frames: Int) = at(0f, 1f, 0f, frames * FRAME_MILLIS / MILLIS).position

    /**
     * Records [share] (how far along its way the movement is, from 0 to 1) at each frame, from the change that starts
     * it, and checks that it follows [spring]: from the frame where it starts to move, at each frame, it is where the
     * spring is after as many frames, give or take one (it may have started at any time during the frame before).
     */
    private fun assertFollows(spring: BcSpring, change: () -> Unit, share: () -> Float) {
        compose.mainClock.autoAdvance = false
        change()
        val seen = (1..FRAMES).map {
            compose.mainClock.advanceTimeByFrame()
            share()
        }
        val start = seen.indexOfFirst { it > 0f }
        seen.drop(start).forEachIndexed { frames, value ->
            assertThat(value, "after $frames frames").isBetween(
                spring.after(frames) - TOLERANCE,
                spring.after(frames + 1) + TOLERANCE
            )
        }
        assertThat(seen.last()).isGreaterThan(1f - TOLERANCE)
    }

    private fun top(tag: String) = compose.onNodeWithTag(tag).getUnclippedBoundsInRoot().top.value
    private fun shown(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun height(tag: String) =
        compose.onNodeWithTag(tag).getUnclippedBoundsInRoot().let { it.bottom - it.top }.value

    private fun showSheet() = compose.setContent {
        BcTheme {
            BcSheet(visible = visible, onDismiss = { visible = false }, modifier = Modifier.testTag(SHEET)) {
                Box(Modifier.fillMaxWidth().height(SHEET_BODY.dp))
            }
        }
    }

    @Test
    fun `ouverte d'un toucher, la feuille monte sur le ressort des feuilles`() {
        visible = true
        showSheet()
        compose.waitForIdle()
        val resting = top(SHEET)
        val way = height(SHEET)
        visible = false
        compose.waitForIdle()

        assertFollows(motion.sheet, change = { visible = true }) {
            if (!shown(SHEET)) 0f else 1f - (top(SHEET) - resting) / way
        }
    }

    @Test
    fun `fermée d'un toucher, la feuille descend sur le même ressort`() {
        visible = true
        showSheet()
        compose.waitForIdle()
        val resting = top(SHEET)
        val way = height(SHEET)

        assertFollows(motion.sheet, change = { visible = false }) {
            val gone = !shown(SHEET)
            if (gone) 1f else (top(SHEET) - resting) / way
        }
    }

    @Test
    fun `la feuille du bandeau grandit sur le ressort des feuilles`() {
        compose.setContent {
            BcTheme {
                BcBandSheet(visible = visible, onClose = { visible = false }, modifier = Modifier.testTag(SHEET)) {
                    Box(Modifier.fillMaxWidth().height(SHEET_BODY.dp))
                }
            }
        }
        visible = true
        compose.waitForIdle()
        val full = height(SHEET)
        visible = false
        compose.waitForIdle()

        assertFollows(motion.sheet, change = { visible = true }) { height(SHEET) / full }
    }

    @Test
    fun `le bandeau grandit avec ce qu'il montre sur le ressort du tiroir`() {
        compose.setContent {
            BcTheme {
                BcBand(onOpen = {}, modifier = Modifier.testTag(BAND)) {
                    Box(Modifier.fillMaxWidth().height(if (tall) TALL.dp else SHORT.dp))
                }
            }
        }
        compose.waitForIdle()
        val short = height(BAND)

        assertFollows(motion.drawer, change = { tall = true }) {
            (height(BAND) - short) / (TALL - SHORT)
        }
    }

    @Test
    fun `un bloc glissé revient à sa place sur un petit ressort`() {
        compose.setContent {
            BcTheme {
                Box(Modifier.width(BLOCK_WIDTH.dp)) {
                    BcSwipeBlock(swipe = BcRowSwipe("Ouvrir l'agenda") {}, onClick = {}) {
                        BcText("Stand-up")
                    }
                }
            }
        }
        val resting = compose.onNodeWithText("Stand-up").getUnclippedBoundsInRoot().left.value
        compose.onNodeWithText("Stand-up").performTouchInput {
            down(Offset(10f, centerY))
            moveBy(Offset(SLID.dp.toPx(), 0f))
        }
        compose.waitForIdle()
        val slid = compose.onNodeWithText("Stand-up").getUnclippedBoundsInRoot().left.value - resting

        assertFollows(motion.nudge, change = { compose.onNodeWithText("Stand-up").performTouchInput { up() } }) {
            1f - (compose.onNodeWithText("Stand-up").getUnclippedBoundsInRoot().left.value - resting) / slid
        }
    }

    private companion object {
        const val SHEET = "sheet"
        const val BAND = "band"
        const val SHEET_BODY = 300
        const val SHORT = 100f
        const val TALL = 300f
        const val BLOCK_WIDTH = 360
        const val SLID = 60
        const val FRAMES = 40
        const val FRAME_MILLIS = 16f
        const val MILLIS = 1_000f
        const val TOLERANCE = 0.03f
    }
}
