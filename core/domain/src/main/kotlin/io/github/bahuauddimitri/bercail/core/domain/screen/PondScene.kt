package io.github.bahuauddimitri.bercail.core.domain.screen

import io.github.bahuauddimitri.bercail.core.domain.time.DayPart
import io.github.bahuauddimitri.bercail.core.domain.weather.WeatherCondition
import java.time.LocalDate
import java.time.Month

/** Number of curated safe-zone spots where the duck and frog may appear across the day. */
const val POND_SPOT_COUNT = 6

/** Stride larger than any year's day count so each calendar date produces a distinct seed. */
private const val DAYS_PER_YEAR_STRIDE = 372
private const val DAWN_SEED_PERIOD = 3

/** Meteorological season driving which daytime pond biomes may appear. */
enum class PondSeason {
    Spring,
    Summer,
    Autumn,
    Winter
}

/** Twelve painterly biomes behind the duck and frog companions, driven by season, weather and moment. */
enum class PondGround {
    SpringPond,
    SpringGlade,
    SakuraPond,
    DawnPond,
    SummerPond,
    SummerGlade,
    AutumnSunset,
    AutumnGlade,
    TwilightPond,
    WinterSnow,
    NightPond,
    NightGlade
}

/** Where the companions rest right now: a safe-zone [index] and whether alternates appear. */
data class PondSpot(val index: Int, val alternateGround: Boolean = false)

/** Maps a calendar [month] to its seasonal biome family. */
fun pondSeasonFor(month: Month): PondSeason = when (month) {
    Month.MARCH, Month.APRIL, Month.MAY -> PondSeason.Spring
    Month.JUNE, Month.JULY, Month.AUGUST -> PondSeason.Summer
    Month.SEPTEMBER, Month.OCTOBER, Month.NOVEMBER -> PondSeason.Autumn
    Month.DECEMBER, Month.JANUARY, Month.FEBRUARY -> PondSeason.Winter
}

/** Deterministic daily seed derived from [date] so compositions evolve once per day. */
fun pondDaySeed(date: LocalDate): Int = date.year * DAYS_PER_YEAR_STRIDE + date.dayOfYear

/** Picks the biome for the current weather, moment, season and daily seed. */
fun pondGroundFor(
    weather: WeatherCondition,
    dayPart: DayPart,
    season: PondSeason,
    daySeed: Int,
    alternateGround: Boolean
): PondGround = when {
    weather == WeatherCondition.Snow -> PondGround.WinterSnow

    dayPart == DayPart.Night -> if (alternateGround) PondGround.NightGlade else PondGround.NightPond

    dayPart == DayPart.Evening -> eveningGround(season, alternateGround)

    dayPart == DayPart.Morning && !alternateGround && season != PondSeason.Winter && daySeed % DAWN_SEED_PERIOD == 0 ->
        PondGround.DawnPond

    else -> seasonalDayGround(season, daySeed, alternateGround)
}

private fun eveningGround(season: PondSeason, alternateGround: Boolean): PondGround =
    if (season == PondSeason.Autumn && !alternateGround) PondGround.AutumnSunset else PondGround.TwilightPond

private fun seasonalDayGround(season: PondSeason, daySeed: Int, alternateGround: Boolean): PondGround = when (season) {
    PondSeason.Winter -> PondGround.WinterSnow

    PondSeason.Spring -> when {
        alternateGround -> PondGround.SpringGlade
        daySeed % 2 == 0 -> PondGround.SakuraPond
        else -> PondGround.SpringPond
    }

    PondSeason.Summer -> if (alternateGround) PondGround.SummerGlade else PondGround.SummerPond

    PondSeason.Autumn -> if (alternateGround) PondGround.AutumnGlade else PondGround.AutumnSunset
}

/** Moves the companions to a different spot without repeating [current] index, optionally flipping the ground. */
fun nextPondSpot(current: PondSpot, roll: Int, flipGround: Boolean): PondSpot {
    val span = POND_SPOT_COUNT - 1
    val step = 1 + ((roll % span + span) % span)
    val base = ((current.index % POND_SPOT_COUNT) + POND_SPOT_COUNT) % POND_SPOT_COUNT
    val nextIndex = (base + step) % POND_SPOT_COUNT
    val nextGround = if (flipGround) !current.alternateGround else current.alternateGround
    return PondSpot(index = nextIndex, alternateGround = nextGround)
}
