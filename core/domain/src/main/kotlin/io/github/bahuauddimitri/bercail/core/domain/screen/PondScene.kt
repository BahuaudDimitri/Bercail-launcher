package io.github.bahuauddimitri.bercail.core.domain.screen

import io.github.bahuauddimitri.bercail.core.domain.time.DayPart
import io.github.bahuauddimitri.bercail.core.domain.weather.WeatherCondition

/** Number of curated safe-zone spots where the duck and frog may appear across the day. */
const val POND_SPOT_COUNT = 6

/** Landscape and mood behind the duck and frog companions, driven by the weather and the time of day. */
enum class PondGround {
    WaterDay,
    GrassClear,
    RainWater,
    WindGrass,
    SnowDusk,
    NightPond
}

/** Where the companions rest right now: a safe-zone [index] and whether clear skies show grass instead of water. */
data class PondSpot(val index: Int, val alternateGround: Boolean = false)

/** Picks the landscape for the weather and moment; clear skies alternate water and grass across app returns. */
fun pondGroundFor(weather: WeatherCondition, dayPart: DayPart, alternateGround: Boolean): PondGround = when {
    weather == WeatherCondition.Snow -> PondGround.SnowDusk
    weather == WeatherCondition.Rain -> PondGround.RainWater
    dayPart == DayPart.Night -> PondGround.NightPond
    weather == WeatherCondition.Wind -> PondGround.WindGrass
    alternateGround -> PondGround.GrassClear
    else -> PondGround.WaterDay
}

/** Moves the companions to a different spot without repeating [current] index, optionally flipping water and grass. */
fun nextPondSpot(current: PondSpot, roll: Int, flipGround: Boolean): PondSpot {
    val span = POND_SPOT_COUNT - 1
    val step = 1 + ((roll % span + span) % span)
    val base = ((current.index % POND_SPOT_COUNT) + POND_SPOT_COUNT) % POND_SPOT_COUNT
    val nextIndex = (base + step) % POND_SPOT_COUNT
    val nextGround = if (flipGround) !current.alternateGround else current.alternateGround
    return PondSpot(index = nextIndex, alternateGround = nextGround)
}
