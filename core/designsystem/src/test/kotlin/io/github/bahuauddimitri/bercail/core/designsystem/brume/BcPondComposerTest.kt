package io.github.bahuauddimitri.bercail.core.designsystem.brume

import assertk.assertThat
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isGreaterThan
import assertk.assertions.isNotEmpty
import assertk.assertions.isTrue
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcMoment
import kotlin.math.hypot
import org.junit.Test

/** Pure composition invariants for the 12-biome 5-plane modular pond wallpaper. */
class BcPondComposerTest {
    @Test
    fun `composePondDay est déterministe pour la même graine, le même biome et la même place`() {
        BcPondGround.entries.forEach { ground ->
            val first = composePondDay(daySeed = 42, ground = ground, spotIndex = 2)
            val second = composePondDay(daySeed = 42, ground = ground, spotIndex = 2)

            assertThat(first).isEqualTo(second)
        }
    }

    @Test
    fun `la diagonale s'inverse d'un jour à l'autre`() {
        val orientations = (1..24).map { seed ->
            composePondDay(daySeed = seed, ground = BcPondGround.SummerPond, spotIndex = 0).heavyTopRight
        }.toSet()

        assertThat(orientations).isEqualTo(setOf(true, false))
    }

    @Test
    fun `les éléments du milieu et micro-détails respectent toujours les compagnons`() {
        val refW = 340f
        val refH = 720f
        BcPondGround.entries.forEach { ground ->
            (0 until 6).forEach { spotIndex ->
                val spot = spotLayoutAt(spotIndex)
                val comp = composePondDay(daySeed = 7, ground = ground, spotIndex = spotIndex)
                val checked = comp.mid + comp.smallProps

                checked.forEach { prop ->
                    val duckDist = hypot((prop.cx - spot.duck.x) * refW, (prop.cy - spot.duck.y) * refH)
                    val frogDist = hypot((prop.cx - spot.frog.x) * refW, (prop.cy - spot.frog.y) * refH)
                    assertThat(duckDist >= 0.20f * refW && frogDist >= 0.16f * refW).isTrue()
                }
                comp.microDetails.forEach { dot ->
                    val duckDist = hypot((dot.x - spot.duck.x) * refW, (dot.y - spot.duck.y) * refH)
                    val frogDist = hypot((dot.x - spot.frog.x) * refW, (dot.y - spot.frog.y) * refH)
                    assertThat(duckDist > 0.24f * refW).isTrue()
                    assertThat(frogDist > 0.19f * refW).isTrue()
                }
            }
        }
    }

    @Test
    fun `les pierres immergées n'apparaissent que sur les biomes d'eau`() {
        BcPondGround.entries.forEach { ground ->
            val biome = biomeSpecFor(ground)
            val comp = composePondDay(daySeed = 11, ground = ground, spotIndex = 1)

            if (biome.isWater) {
                assertThat(comp.submerged).isNotEmpty()
            } else {
                assertThat(comp.submerged).isEmpty()
            }
            assertThat(comp.shore.size).isGreaterThan(3)
            assertThat(comp.smallProps).isNotEmpty()
            assertThat(comp.microDetails).isNotEmpty()
            assertThat(comp.canopyMid.size).isEqualTo(4)
            assertThat(comp.canopyNear.size).isEqualTo(2)
        }
    }

    @Test
    fun `chaque biome définit son profil et son vecteur solaire selon le moment`() {
        BcPondGround.entries.forEach { ground ->
            val biome = biomeSpecFor(ground)
            val morning = sunVectorFor(biome, BcMoment.Morning)
            val day = sunVectorFor(biome, BcMoment.Day)
            val evening = sunVectorFor(biome, BcMoment.Evening)

            if (biome.isNight) {
                assertThat(morning).isEqualTo(day)
                assertThat(day).isEqualTo(evening)
            } else {
                assertThat(morning.dx > 0f).isTrue()
                assertThat(evening.dx < 0f).isTrue()
            }
        }
    }
}
