package io.github.bahuauddimitri.bercail.core.designsystem.component

import assertk.assertThat
import assertk.assertions.isCloseTo
import assertk.assertions.isEqualTo
import assertk.assertions.isGreaterThan
import assertk.assertions.isLessThan
import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.Test

/** The companion's face, as dots on a matrix: what each look lights, and when an eye turns into its sign. */
class FaceDrawingTest {
    private fun dots(look: FaceLook, since: Float = 0f, blink: Float = 0f) =
        faceDots(facePose(look, since, before = null), look, since, blink)

    @Test
    fun `au travail, les deux yeux s'allument, autant de points à gauche qu'à droite`() {
        val lit = dots(FaceLook.Busy)

        val left = lit.count { it.x < 0 }
        assertThat(left).isGreaterThan(100)
        assertThat(lit.count { it.x > 0 }).isEqualTo(left)
    }

    @Test
    fun `chaque point tombe sur la matrice`() {
        dots(FaceLook.Waiting, since = 3f).forEach { dot ->
            assertThat(abs(dot.x / FACE_PITCH - (dot.x / FACE_PITCH).roundToInt())).isLessThan(0.001f)
            assertThat(abs(dot.y / FACE_PITCH - (dot.y / FACE_PITCH).roundToInt())).isLessThan(0.001f)
        }
    }

    @Test
    fun `un clin d'œil éteint presque tout l'œil`() {
        assertThat(dots(FaceLook.Busy, blink = 1f).size).isLessThan(dots(FaceLook.Busy).size / 3)
    }

    @Test
    fun `quand le PC attend, l'œil gauche devient un point d'interrogation de 1,1 s à 5,3 s, puis revient`() {
        assertThat(faceMorph(FaceLook.Waiting, since = 0.5f, eye = 0)).isEqualTo(0f)
        assertThat(faceMorph(FaceLook.Waiting, since = 3f, eye = 0)).isEqualTo(1f)
        assertThat(faceMorph(FaceLook.Waiting, since = 3f, eye = 1)).isEqualTo(0f)
        assertThat(faceMorph(FaceLook.Waiting, since = 6.5f, eye = 0)).isEqualTo(0f)
        assertThat(faceMorph(FaceLook.Waiting, since = 10f, eye = 0)).isEqualTo(1f)
    }

    @Test
    fun `au travail, aucun signe ne vient`() {
        assertThat(faceMorph(FaceLook.Busy, since = 3f, eye = 0)).isEqualTo(0f)
        assertThat(faceMorph(FaceLook.Busy, since = 3f, eye = 1)).isEqualTo(0f)
    }

    @Test
    fun `en échec, les deux yeux deviennent des croix`() {
        val lit = dots(FaceLook.Failed, since = 3f)

        assertThat(lit.size).isEqualTo(FaceSign.Cross.dots.size * 2)
    }

    @Test
    fun `fini, le sourire relève le bas des yeux`() {
        val smiling = faceDots(FaceLook.Done.pose, FaceLook.Done, 0f, 0f)
        val plain = faceDots(FacePose(), FaceLook.Done, 0f, 0f)

        assertThat(smiling.maxOf { it.y }).isLessThan(plain.maxOf { it.y })
    }

    @Test
    fun `un changement d'humeur glisse en 0,4 s du regard d'avant au nouveau`() {
        val before = FaceLook.Busy.pose

        assertThat(facePose(FaceLook.Failed, since = 0f, before = before)).isEqualTo(before)
        assertThat(facePose(FaceLook.Failed, since = 0.6f, before = before).height).isCloseTo(0.42f, 0.0001f)
    }

    @Test
    fun `fini, les yeux ne clignent pas, ils sourient`() {
        assertThat(faceBlink(FaceLook.Done, seconds = 0.08f)).isEqualTo(0f)
        assertThat(faceBlink(FaceLook.Busy, seconds = 0.08f)).isGreaterThan(0.9f)
    }
}
