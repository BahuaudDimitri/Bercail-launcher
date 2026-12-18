package io.github.bahuauddimitri.bercail.feature.companion

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNotEqualTo
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcMoment
import io.github.bahuauddimitri.bercail.core.domain.time.DayPart
import org.junit.Test

/** The screen saver shifts a little each minute, so that no pixel of the OLED screen stays lit for hours. */
class BurnInTest {
    @Test
    fun `chaque minute, le compagnon se décale d'un cran, et revient au centre toutes les neuf minutes`() {
        val steps = (0 until 9).map(::burnInStep)

        assertThat(steps.toSet().size).isEqualTo(9)
        assertThat(burnInStep(0)).isEqualTo(0 to 0)
        assertThat(burnInStep(9)).isEqualTo(0 to 0)
        assertThat(burnInStep(1)).isNotEqualTo(burnInStep(2))
    }

    @Test
    fun `le décalage ne dépasse jamais un cran dans chaque sens`() {
        (0 until 60).map(::burnInStep).forEach { (x, y) ->
            assertThat(x in -1..1 && y in -1..1).isEqualTo(true)
        }
    }

    @Test
    fun `les couleurs suivent le moment de la journée, comme l'accueil`() {
        assertThat(DayPart.Morning.moment).isEqualTo(BcMoment.Morning)
        assertThat(DayPart.Afternoon.moment).isEqualTo(BcMoment.Day)
        assertThat(DayPart.Night.moment).isEqualTo(BcMoment.Evening)
    }
}
