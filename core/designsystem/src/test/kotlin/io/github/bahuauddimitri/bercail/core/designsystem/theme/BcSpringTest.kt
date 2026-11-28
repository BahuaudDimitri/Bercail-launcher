package io.github.bahuauddimitri.bercail.core.designsystem.theme

import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.SpringSpec
import assertk.all
import assertk.assertThat
import assertk.assertions.isBetween
import assertk.assertions.isCloseTo
import assertk.assertions.isEqualTo
import assertk.assertions.isGreaterThanOrEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isLessThan
import assertk.assertions.isLessThanOrEqualTo
import assertk.assertions.isTrue
import assertk.assertions.prop
import org.junit.Test

/**
 * The spring of everything that moves in space: without a bounce, as long as before when let go still, sooner when
 * flung, never past where it goes, and still when Android removes animations.
 */
class BcSpringTest {
    private val sheet = BcSpring(settleMillis = 350)

    /** The first millisecond at which the spring, let go at [velocity] from [from], has arrived on [to]. */
    private fun BcSpring.arrival(from: Float = 0f, to: Float = 1f, velocity: Float = 0f): Int =
        (0..MAX_MILLIS).first { at(from, to, velocity, it / MILLIS).settled }

    /** Where the spring is, each millisecond of its first second. */
    private fun BcSpring.path(from: Float, to: Float, velocity: Float): List<Float> =
        (0..MAX_MILLIS).map { at(from, to, velocity, it / MILLIS).position }

    @Test
    fun `lâché immobile, le ressort d'une feuille arrive en 350 ms environ`() {
        assertThat(sheet.arrival()).isBetween(330, 370)
    }

    @Test
    fun `à l'arrivée, il est à moins d'un centième du chemin de sa cible`() {
        val arrived = sheet.at(0f, 1f, 0f, sheet.arrival() / MILLIS)

        assertThat(arrived.position).isEqualTo(1f)
        val justBefore = sheet.at(0f, 1f, 0f, (sheet.arrival() - 1) / MILLIS)
        assertThat(1f - justBefore.position).isLessThanOrEqualTo(SETTLED * 1.1f)
    }

    @Test
    fun `lancé vers sa cible, il arrive plus tôt que lâché immobile`() {
        val calm = sheet.arrival(from = 0.4f)
        val flung = sheet.arrival(from = 0.4f, velocity = 4f)

        assertThat(flung).isLessThan(calm)
    }

    @Test
    fun `juste après le lâcher, il garde la vitesse du doigt`() {
        val start = sheet.at(0.4f, 1f, 4f, 0f)

        assertThat(start.position).isCloseTo(0.4f, 0.0001f)
        assertThat(start.velocity).isCloseTo(4f, 0.001f)
    }

    @Test
    fun `lâché immobile, il va droit vers sa cible, sans jamais revenir en arrière`() {
        val path = sheet.path(from = 0.6f, to = 0f, velocity = 0f)

        path.zipWithNext().forEach { (before, after) -> assertThat(after).isLessThanOrEqualTo(before) }
        path.forEach { assertThat(it).isGreaterThanOrEqualTo(0f) }
    }

    @Test
    fun `même lancé très fort, il ne dépasse jamais sa cible`() {
        val path = sheet.path(from = 0.9f, to = 1f, velocity = 30f)

        path.forEach { assertThat(it).isBetween(0.9f, 1f) }
        assertThat(sheet.arrival(from = 0.9f, velocity = 30f)).isLessThan(sheet.arrival(from = 0.9f))
    }

    @Test
    fun `lancé à l'opposé de sa cible, il garde un peu son élan, puis revient, sans la dépasser`() {
        val path = sheet.path(from = 0.2f, to = 0f, velocity = 0.8f)

        assertThat(path.max()).isBetween(0.2f, 0.3f)
        path.forEach { assertThat(it).isGreaterThanOrEqualTo(0f) }
        assertThat(path.last()).isEqualTo(0f)
    }

    @Test
    fun `il n'a aucun rebond, et sa raideur suit sa durée`() {
        val spec = sheet.spec<Float>()

        assertThat(spec).isInstanceOf<SpringSpec<Float>>().all {
            prop(SpringSpec<Float>::dampingRatio).isEqualTo(1f)
            prop(SpringSpec<Float>::stiffness).isCloseTo(sheet.stiffness, 0.01f)
        }
        // A spring twice as quick is four times as stiff.
        assertThat(BcSpring(175).stiffness / sheet.stiffness).isCloseTo(4f, 0.01f)
    }

    @Test
    fun `quand Android supprime les animations, il saute aussitôt à sa cible`() {
        val still = BcSpring(settleMillis = 0)

        assertThat(still.at(0f, 1f, 3f, 0f).position).isEqualTo(1f)
        assertThat(still.at(0f, 1f, 3f, 0f).settled).isTrue()
        assertThat(still.spec<Float>()).isInstanceOf<SnapSpec<Float>>()
    }

    private companion object {
        const val MAX_MILLIS = 1_000
        const val MILLIS = 1_000f
        const val SETTLED = 0.01f
    }
}
