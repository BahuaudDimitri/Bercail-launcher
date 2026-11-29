package io.github.bahuauddimitri.bercail.core.designsystem.component

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import assertk.assertThat
import assertk.assertions.isGreaterThan
import assertk.assertions.isLessThan
import io.github.bahuauddimitri.bercail.core.designsystem.redraw
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcColors
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcMoment
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcMomentScope
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcTheme
import kotlin.math.abs
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/** The line of the day lights up where the finger bends it, in the accent of the moment, and goes out with the wave. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BcTimelineGlowUiTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun show(moment: BcMoment) = compose.setContent {
        BcTheme {
            BcMomentScope(moment) {
                Box(Modifier.background(BcColors.base)) {
                    BcTimeline(
                        now = 0.1f,
                        marks = listOf(BcTimelineMark(0.47f, "15:00", title = "Point design")),
                        // Wide enough for the bend to stay inside, where its pixels are read.
                        modifier = Modifier.height(LENGTH).width(WIDTH).testTag(LINE),
                        onOpenDay = {}
                    )
                }
            }
        }
    }

    private fun touch() = compose.onNodeWithTag(LINE).performTouchInput { down(Offset(width - 20f, height * 0.5f)) }

    @Test
    fun `touchée, la ligne s'allume sous le doigt dans l'accent du moment mêlé de blanc`() {
        show(BcMoment.Evening)

        touch()

        assertThat(closest(BcMoment.Evening.filament, away = WAVE)).isLessThan(TOLERANCE)
    }

    @Test
    fun `au repos, la ligne ne s'allume pas`() {
        show(BcMoment.Evening)

        assertThat(closest(BcMoment.Evening.filament, away = 0.dp)).isGreaterThan(FAR)
    }

    @Test
    fun `lâchée, la ligne s'éteint avec sa vague`() {
        show(BcMoment.Day)
        touch()

        compose.onNodeWithTag(LINE).performTouchInput { up() }

        assertThat(closest(BcMoment.Day.filament, away = 0.dp)).isGreaterThan(FAR)
        assertThat(closest(BcMoment.Day.filament, away = WAVE)).isGreaterThan(FAR)
    }

    /**
     * How close [color] comes to the line halfway down, standing [away] from its place at rest, within a 2 dp square.
     */
    private fun closest(color: Color, away: Dp): Float {
        compose.redraw()
        val pixels = compose.onNodeWithTag(LINE).captureToImage().toPixelMap()
        val (cx, cy) = with(compose.density) { (WIDTH - INSET - away).roundToPx() to (LENGTH / 2).roundToPx() }
        val reach = with(compose.density) { 1.dp.roundToPx() }
        var best = 1f
        for (dx in -reach..reach) {
            for (dy in -reach..reach) best = minOf(best, pixels[cx + dx, cy + dy].distanceTo(color))
        }
        return best
    }

    private fun Color.distanceTo(other: Color) =
        maxOf(abs(red - other.red), abs(green - other.green), abs(blue - other.blue))

    private companion object {
        const val LINE = "line"
        val LENGTH = 400.dp
        val WIDTH = 200.dp

        /** The line runs 12 dp from the right edge; under the finger, the wave takes it 72 dp further left. */
        val INSET = 12.dp
        val WAVE = 72.dp
        const val TOLERANCE = 0.08f
        const val FAR = 0.25f
    }
}
