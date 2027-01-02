package io.github.bahuauddimitri.bercail.core.designsystem.brume

import assertk.assertThat
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isGreaterThan
import assertk.assertions.isGreaterThanOrEqualTo
import assertk.assertions.isNotEmpty
import assertk.assertions.isTrue
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcMoment
import kotlin.math.hypot
import org.junit.Test

/** Pure composition invariants for the 12-biome flat-geometric 5-plane pond wallpaper. */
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
    fun `la diagonale s'inverse et les trois macro-compositions tournent d'un jour à l'autre`() {
        val compositions = (1..24).map { seed ->
            composePondDay(daySeed = seed, ground = BcPondGround.SummerPond, spotIndex = 0)
        }
        val orientations = compositions.map { it.heavyTopRight }.toSet()
        val layouts = compositions.map { it.macroLayout }.toSet()

        assertThat(orientations).isEqualTo(setOf(true, false))
        assertThat(layouts).isEqualTo(PondMacroLayout.entries.toSet())
    }

    @Test
    fun `les micro-détails et l'archipel restent bien équilibrés autour des compagnons`() {
        val refW = 360f
        val refH = 780f
        BcPondGround.entries.forEach { ground ->
            (0 until 6).forEach { spotIndex ->
                val spot = spotLayoutAt(spotIndex)
                val comp = composePondDay(daySeed = 7, ground = ground, spotIndex = spotIndex)

                assertThat(comp.pads.size).isGreaterThanOrEqualTo(5)
                comp.pads.forEach { pad ->
                    assertThat(pad.cx in 0.14f..0.72f).isTrue()
                    assertThat(pad.cy in 0.24f..0.76f).isTrue()
                }
                comp.microDetails.forEach { dot ->
                    val duckDist = hypot((dot.x - spot.duck.x) * refW, (dot.y - spot.duck.y) * refH)
                    val frogDist = hypot((dot.x - spot.frog.x) * refW, (dot.y - spot.frog.y) * refH)
                    assertThat(duckDist > 0.18f * refW).isTrue()
                    assertThat(frogDist > 0.15f * refW).isTrue()
                }
            }
        }
    }

    @Test
    fun `les poissons, algues et pierres immergées n'apparaissent que sur les biomes d'eau`() {
        BcPondGround.entries.forEach { ground ->
            val biome = biomeSpecFor(ground)
            val comp = composePondDay(daySeed = 11, ground = ground, spotIndex = 1)

            if (biome.isWater) {
                assertThat(comp.submerged).isNotEmpty()
                assertThat(comp.kelps).isNotEmpty()
                assertThat(comp.minnows).isNotEmpty()
                assertThat(comp.kois).isNotEmpty()
                assertThat(comp.tufts).isEmpty()
            } else {
                assertThat(comp.submerged).isEmpty()
                assertThat(comp.kelps).isEmpty()
                assertThat(comp.minnows).isEmpty()
                assertThat(comp.kois).isEmpty()
            }
            if (!biome.isWater && !biome.isSnow) {
                assertThat(comp.tufts).isNotEmpty()
            }
            assertThat(comp.canopySprays.size).isGreaterThan(3)
            assertThat(comp.petals).isNotEmpty()
        }
    }

    @Test
    fun `la composition Archipel ajoute des nénuphars supplémentaires par rapport à Anse`() {
        val coveSeed = (1..12).first {
            composePondDay(it, BcPondGround.SummerPond, 0).macroLayout == PondMacroLayout.Cove
        }
        val archipelagoSeed = (1..12).first {
            composePondDay(it, BcPondGround.SummerPond, 0).macroLayout == PondMacroLayout.Archipelago
        }
        val cove = composePondDay(coveSeed, BcPondGround.SummerPond, 0)
        val archipelago = composePondDay(archipelagoSeed, BcPondGround.SummerPond, 0)

        assertThat(archipelago.pads.size).isGreaterThan(cove.pads.size)
    }

    @Test
    fun `chaque biome définit sa palette flat géométrique et son vecteur solaire selon le moment`() {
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
