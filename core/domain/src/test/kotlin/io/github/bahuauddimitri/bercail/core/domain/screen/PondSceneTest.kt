package io.github.bahuauddimitri.bercail.core.domain.screen

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isIn
import assertk.assertions.isNotEqualTo
import io.github.bahuauddimitri.bercail.core.domain.time.DayPart
import io.github.bahuauddimitri.bercail.core.domain.weather.WeatherCondition
import org.junit.Test

/** How weather, time of day and app returns choose the landscape and position of the duck and frog. */
class PondSceneTest {
    @Test
    fun `chaque météo choisit son paysage, en alternant eau et herbe par temps clair`() {
        assertThat(pondGroundFor(WeatherCondition.Clear, DayPart.Morning, false)).isEqualTo(PondGround.WaterDay)
        assertThat(pondGroundFor(WeatherCondition.Clear, DayPart.Afternoon, true)).isEqualTo(PondGround.GrassClear)
        assertThat(pondGroundFor(WeatherCondition.Rain, DayPart.Afternoon, true)).isEqualTo(PondGround.RainWater)
        assertThat(pondGroundFor(WeatherCondition.Wind, DayPart.Evening, false)).isEqualTo(PondGround.WindGrass)
        assertThat(pondGroundFor(WeatherCondition.Snow, DayPart.Night, true)).isEqualTo(PondGround.SnowDusk)
        assertThat(pondGroundFor(WeatherCondition.Clear, DayPart.Night, false)).isEqualTo(PondGround.NightPond)
        assertThat(pondGroundFor(WeatherCondition.Wind, DayPart.Night, true)).isEqualTo(PondGround.NightPond)
    }

    @Test
    fun `le changement de place ne répète jamais l'emplacement actuel`() {
        for (start in 0 until POND_SPOT_COUNT) {
            for (roll in -7..7) {
                val next = nextPondSpot(PondSpot(start, alternateGround = false), roll = roll, flipGround = false)
                assertThat(next.index).isNotEqualTo(start)
                assertThat(next.index).isIn(0, 1, 2, 3, 4, 5)
            }
        }
    }

    @Test
    fun `le basculement de paysage suit flipGround`() {
        val flipped = nextPondSpot(PondSpot(2, alternateGround = false), roll = 1, flipGround = true)
        val kept = nextPondSpot(flipped, roll = 0, flipGround = false)

        assertThat(flipped.alternateGround).isEqualTo(true)
        assertThat(kept.alternateGround).isEqualTo(true)
    }
}
