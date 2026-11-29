package io.github.bahuauddimitri.bercail.core.designsystem.component

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Density
import assertk.assertThat
import assertk.assertions.isCloseTo
import assertk.assertions.isLessThan
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcColors
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcMoment
import org.junit.Test

/**
 * How the line of the day lights up where the finger bends it, like a neon filament: fully under the finger, less
 * and less along the line, as much as the wave has risen, and not at all at rest. Then the colours it takes, from its
 * own to the accent of the moment, then to the hot heart of the light. One pixel is one dp here.
 */
class TimelineGlowTest {
    private val screen = Density(1f)

    private fun touched(swell: Float = 1f): LineLight {
        val light = screen.lineLight(finger = FINGER, swell = swell)
        assertThat(light).isNotNull()
        return light!!
    }

    @Test
    fun `la ligne ne s'allume pas quand on ne la touche pas`() {
        assertThat(screen.lineLight(finger = FINGER, swell = 0f)).isNull()
    }

    @Test
    fun `sous le doigt, la ligne touchée est pleinement allumée`() {
        assertThat(touched().at(FINGER)).isCloseTo(1f, EPSILON)
    }

    @Test
    fun `la lumière s'éteint en s'éloignant du doigt, des deux côtés`() {
        val light = touched()

        // At 40 dp, six tenths of it are left; at 120 dp, almost nothing.
        assertThat(light.at(FINGER - 40f)).isCloseTo(0.61f, 0.01f)
        assertThat(light.at(FINGER + 40f)).isCloseTo(0.61f, 0.01f)
        assertThat(light.at(FINGER - 120f)).isLessThan(0.02f)
        assertThat(light.at(FINGER + 120f)).isLessThan(0.02f)
    }

    @Test
    fun `la lumière monte et retombe avec la vague`() {
        assertThat(touched(swell = 0.5f).at(FINGER)).isCloseTo(0.5f, EPSILON)
        assertThat(touched(swell = 0.2f).at(FINGER)).isCloseTo(0.2f, EPSILON)
    }

    @Test
    fun `éteint, un trait garde sa couleur`() {
        assertNear(BcMoment.Day.lit(BcColors.stroke, 0f), BcColors.stroke)
        assertNear(BcMoment.Day.lit(BcMoment.Day.accent, 0f), BcMoment.Day.accent)
    }

    @Test
    fun `à moitié allumé, un trait prend l'accent du moment`() {
        BcMoment.entries.forEach { moment -> assertNear(moment.lit(BcColors.stroke, 0.5f), moment.accent) }
    }

    @Test
    fun `pleinement allumé, un trait prend le cœur de la lueur`() {
        BcMoment.entries.forEach { moment -> assertNear(moment.lit(BcColors.stroke, 1f), moment.filament) }
    }

    @Test
    fun `entre les deux, le gris passe à l'accent, puis l'accent au cœur de la lueur`() {
        val moment = BcMoment.Evening

        assertNear(moment.lit(BcColors.stroke, 0.25f), lerp(BcColors.stroke, moment.accent, 0.5f))
        assertNear(moment.lit(BcColors.stroke, 0.75f), lerp(moment.accent, moment.filament, 0.5f))
    }

    private fun assertNear(actual: Color, expected: Color) {
        assertThat(actual.red).isCloseTo(expected.red, COLOR_TOLERANCE)
        assertThat(actual.green).isCloseTo(expected.green, COLOR_TOLERANCE)
        assertThat(actual.blue).isCloseTo(expected.blue, COLOR_TOLERANCE)
        assertThat(actual.alpha).isCloseTo(expected.alpha, COLOR_TOLERANCE)
    }

    private companion object {
        const val FINGER = 200f
        const val EPSILON = 0.001f

        /** Two steps out of 255: colours are mixed in Oklab and rounded back. */
        const val COLOR_TOLERANCE = 0.008f
    }
}
