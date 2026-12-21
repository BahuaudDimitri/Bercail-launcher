package io.github.bahuauddimitri.bercail.core.domain.screen

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isIn
import assertk.assertions.isNotEqualTo
import io.github.bahuauddimitri.bercail.core.domain.time.DayPart
import io.github.bahuauddimitri.bercail.core.domain.weather.WeatherCondition
import java.time.LocalDate
import java.time.Month
import org.junit.Test

/** How season, weather, time of day, seed and app returns choose the biome and spot of the duck and frog. */
class PondSceneTest {
    @Test
    fun `chaque mois correspond à sa saison`() {
        assertThat(pondSeasonFor(Month.MARCH)).isEqualTo(PondSeason.Spring)
        assertThat(pondSeasonFor(Month.APRIL)).isEqualTo(PondSeason.Spring)
        assertThat(pondSeasonFor(Month.MAY)).isEqualTo(PondSeason.Spring)
        assertThat(pondSeasonFor(Month.JUNE)).isEqualTo(PondSeason.Summer)
        assertThat(pondSeasonFor(Month.JULY)).isEqualTo(PondSeason.Summer)
        assertThat(pondSeasonFor(Month.AUGUST)).isEqualTo(PondSeason.Summer)
        assertThat(pondSeasonFor(Month.SEPTEMBER)).isEqualTo(PondSeason.Autumn)
        assertThat(pondSeasonFor(Month.OCTOBER)).isEqualTo(PondSeason.Autumn)
        assertThat(pondSeasonFor(Month.NOVEMBER)).isEqualTo(PondSeason.Autumn)
        assertThat(pondSeasonFor(Month.DECEMBER)).isEqualTo(PondSeason.Winter)
        assertThat(pondSeasonFor(Month.JANUARY)).isEqualTo(PondSeason.Winter)
        assertThat(pondSeasonFor(Month.FEBRUARY)).isEqualTo(PondSeason.Winter)
    }

    @Test
    fun `la graine du jour est déterministe et distincte d'un jour à l'autre`() {
        val day1 = LocalDate.of(2026, Month.MAY, 10)
        val day2 = LocalDate.of(2026, Month.MAY, 11)
        val nextYear = LocalDate.of(2027, Month.MAY, 10)

        assertThat(pondDaySeed(day1)).isEqualTo(pondDaySeed(day1))
        assertThat(pondDaySeed(day2)).isNotEqualTo(pondDaySeed(day1))
        assertThat(pondDaySeed(nextYear)).isNotEqualTo(pondDaySeed(day1))
    }

    @Test
    fun `la météo neige et la nuit choisissent leurs biomes dédiés`() {
        val clear = WeatherCondition.Clear
        assertThat(pondGroundFor(WeatherCondition.Snow, DayPart.Afternoon, PondSeason.Summer, 1, false))
            .isEqualTo(PondGround.WinterSnow)
        assertThat(pondGroundFor(clear, DayPart.Night, PondSeason.Spring, 1, false))
            .isEqualTo(PondGround.NightPond)
        assertThat(pondGroundFor(clear, DayPart.Night, PondSeason.Summer, 1, true))
            .isEqualTo(PondGround.NightGlade)
        assertThat(pondGroundFor(WeatherCondition.Wind, DayPart.Night, PondSeason.Autumn, 2, true))
            .isEqualTo(PondGround.NightGlade)
    }

    @Test
    fun `le matin et le soir font apparaître l'aube opale, le coucher de soleil et le crépuscule`() {
        val clear = WeatherCondition.Clear
        assertThat(pondGroundFor(clear, DayPart.Morning, PondSeason.Spring, 3, false))
            .isEqualTo(PondGround.DawnPond)
        assertThat(pondGroundFor(clear, DayPart.Morning, PondSeason.Winter, 3, false))
            .isEqualTo(PondGround.WinterSnow)
        assertThat(pondGroundFor(clear, DayPart.Evening, PondSeason.Autumn, 1, false))
            .isEqualTo(PondGround.AutumnSunset)
        assertThat(pondGroundFor(clear, DayPart.Evening, PondSeason.Autumn, 1, true))
            .isEqualTo(PondGround.TwilightPond)
        assertThat(pondGroundFor(clear, DayPart.Evening, PondSeason.Summer, 1, false))
            .isEqualTo(PondGround.TwilightPond)
    }

    @Test
    fun `chaque saison de journée alterne ses biomes selon le jour et alternateGround`() {
        val clear = WeatherCondition.Clear
        assertThat(pondGroundFor(clear, DayPart.Afternoon, PondSeason.Spring, 1, false))
            .isEqualTo(PondGround.SpringPond)
        assertThat(pondGroundFor(clear, DayPart.Afternoon, PondSeason.Spring, 2, false))
            .isEqualTo(PondGround.SakuraPond)
        assertThat(pondGroundFor(clear, DayPart.Afternoon, PondSeason.Spring, 2, true))
            .isEqualTo(PondGround.SpringGlade)
        assertThat(pondGroundFor(clear, DayPart.Afternoon, PondSeason.Summer, 1, false))
            .isEqualTo(PondGround.SummerPond)
        assertThat(pondGroundFor(clear, DayPart.Afternoon, PondSeason.Summer, 1, true))
            .isEqualTo(PondGround.SummerGlade)
        assertThat(pondGroundFor(clear, DayPart.Afternoon, PondSeason.Autumn, 1, false))
            .isEqualTo(PondGround.AutumnSunset)
        assertThat(pondGroundFor(clear, DayPart.Afternoon, PondSeason.Autumn, 1, true))
            .isEqualTo(PondGround.AutumnGlade)
        assertThat(pondGroundFor(clear, DayPart.Afternoon, PondSeason.Winter, 1, true))
            .isEqualTo(PondGround.WinterSnow)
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
