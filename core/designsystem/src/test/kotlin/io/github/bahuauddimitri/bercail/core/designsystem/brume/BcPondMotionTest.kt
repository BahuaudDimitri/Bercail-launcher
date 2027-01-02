package io.github.bahuauddimitri.bercail.core.designsystem.brume

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isGreaterThan
import assertk.assertions.isLessThan
import assertk.assertions.isTrue
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcMoment
import kotlin.math.hypot
import org.junit.Test

/** Pure choreography tests for the flat-geometric frog, duck, and insect animations. */
class BcPondMotionTest {
    @Test
    fun `toucher la grenouille déclenche un saut en arc vers un autre nénuphar`() {
        val comp = composePondDay(daySeed = 1, ground = BcPondGround.SummerPond, spotIndex = 0)
        val biome = biomeSpecFor(BcPondGround.SummerPond)
        val tapAt = 12f
        val midJump = frogPoseAt(
            frame = PondFrame(
                seconds = tapAt + 0.35f,
                ground = BcPondGround.SummerPond,
                weather = BcWeather.Clear,
                spotIndex = 0,
                moment = BcMoment.Day,
                frogTapAt = tapAt
            ),
            comp = comp,
            biome = biome
        )

        assertThat(midJump.mode).isEqualTo(FrogMode.Jump)
        assertThat(midJump.jumpArc).isGreaterThan(0.5f)
    }

    @Test
    fun `la nuit ou sous la neige la grenouille dort et le canard reste blotti près d'elle`() {
        val comp = composePondDay(daySeed = 1, ground = BcPondGround.NightPond, spotIndex = 0)
        val biome = biomeSpecFor(BcPondGround.NightPond)
        val frame = PondFrame(12f, BcPondGround.NightPond, BcWeather.Clear, 0, BcMoment.Evening)
        val frog = frogPoseAt(frame, comp, biome)
        val duck = duckPoseAt(frame, comp, biome, frog.cx, frog.cy)

        assertThat(frog.mode).isEqualTo(FrogMode.Sleep)
        assertThat(duck.sleeping).isEqualTo(true)
        assertThat(hypot(duck.cx - frog.cx, duck.cy - frog.cy)).isLessThan(0.32f)
    }

    @Test
    fun `toucher le canard déclenche un battement d'ailes et une éclaboussure`() {
        val comp = composePondDay(daySeed = 1, ground = BcPondGround.SummerPond, spotIndex = 0)
        val biome = biomeSpecFor(BcPondGround.SummerPond)
        val tapAt = 12f
        val frame = PondFrame(
            seconds = tapAt + 0.25f,
            ground = BcPondGround.SummerPond,
            weather = BcWeather.Clear,
            spotIndex = 0,
            moment = BcMoment.Day,
            duckTapAt = tapAt
        )
        val frog = frogPoseAt(frame, comp, biome)
        val duck = duckPoseAt(frame, comp, biome, frog.cx, frog.cy)

        assertThat(duck.flapProgress).isGreaterThan(0f)
        assertThat(duck.splashProgress in 0f..1f).isTrue()
    }

    @Test
    fun `la grenouille alterne sieste, saut, coup de langue et trempette au fil du temps sur un étang`() {
        val comp = composePondDay(daySeed = 1, ground = BcPondGround.SummerPond, spotIndex = 0)
        val biome = biomeSpecFor(BcPondGround.SummerPond)
        val observed = (0..180).map { step ->
            val t = step * 0.25f
            val frame = PondFrame(t, BcPondGround.SummerPond, BcWeather.Clear, 0, BcMoment.Day)
            frogPoseAt(frame, comp, biome).mode
        }.toSet()

        assertThat(FrogMode.Sleep in observed).isTrue()
        assertThat(FrogMode.Jump in observed).isTrue()
        assertThat(FrogMode.Tongue in observed).isTrue()
        assertThat(FrogMode.Kick in observed).isTrue()
    }

    @Test
    fun `sur une clairière la grenouille ne fait jamais de trempette dans l'eau`() {
        val comp = composePondDay(daySeed = 1, ground = BcPondGround.SpringGlade, spotIndex = 0)
        val biome = biomeSpecFor(BcPondGround.SpringGlade)
        val observed = (0..180).map { step ->
            val t = step * 0.25f
            val frame = PondFrame(t, BcPondGround.SpringGlade, BcWeather.Clear, 0, BcMoment.Day)
            frogPoseAt(frame, comp, biome).mode
        }.toSet()

        assertThat(FrogMode.Kick in observed).isEqualTo(false)
    }

    @Test
    fun `le canard reste toujours dans la zone sûre à gauche du fil`() {
        BcPondGround.entries.forEach { ground ->
            val comp = composePondDay(daySeed = 3, ground = ground, spotIndex = 0)
            val biome = biomeSpecFor(ground)
            (0..60).forEach { step ->
                val frame = PondFrame(step * 0.5f, ground, BcWeather.Clear, 0, BcMoment.Day)
                val frog = frogPoseAt(frame, comp, biome)
                val duck = duckPoseAt(frame, comp, biome, frog.cx, frog.cy)
                assertThat(duck.cx in 0.12f..0.72f).isTrue()
                assertThat(duck.cy in 0.24f..0.76f).isTrue()
            }
        }
    }
}
