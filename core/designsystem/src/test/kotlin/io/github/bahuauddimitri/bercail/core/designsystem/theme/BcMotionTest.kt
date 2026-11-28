package io.github.bahuauddimitri.bercail.core.designsystem.theme

import androidx.compose.animation.core.CubicBezierEasing
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import org.junit.Test

class BcMotionTest {
    @Test
    fun `les tiroirs s'animent en 400 ms avec la courbe du prototype`() {
        val motion = BcMotion.forAnimatorScale(1f)

        assertThat(motion.drawerMillis).isEqualTo(400)
        assertThat(motion.easing).isEqualTo(CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f))
        assertThat(motion.reduced).isFalse()
    }

    @Test
    fun `un écran laisse sa place au suivant en 400 ms`() {
        assertThat(BcMotion.forAnimatorScale(1f).screenMillis).isEqualTo(400)
    }

    @Test
    fun `ce qui se déplace se pose sur un ressort, aussi long qu'avant quand on lâche sans élan`() {
        val motion = BcMotion.forAnimatorScale(1f)

        assertThat(motion.sheet).isEqualTo(BcSpring(settleMillis = 350))
        assertThat(motion.drawer).isEqualTo(BcSpring(settleMillis = 400))
        assertThat(motion.screen).isEqualTo(BcSpring(settleMillis = 400))
        assertThat(motion.nudge).isEqualTo(BcSpring(settleMillis = 250))
    }

    @Test
    fun `les fondus gardent leur durée`() {
        assertThat(BcMotion.forAnimatorScale(1f).fadeMillis).isEqualTo(250)
    }

    @Test
    fun `les animations s'arrêtent quand Android demande de les supprimer`() {
        val motion = BcMotion.forAnimatorScale(0f)

        assertThat(motion.reduced).isTrue()
        assertThat(motion.drawerMillis).isEqualTo(0)
        assertThat(motion.fadeMillis).isEqualTo(0)
        assertThat(motion.timelineMillis).isEqualTo(0)
        assertThat(motion.screenMillis).isEqualTo(0)
        assertThat(motion.sheet.settleMillis).isEqualTo(0)
        assertThat(motion.screen.settleMillis).isEqualTo(0)
    }

    @Test
    fun `les animations suivent la vitesse choisie dans Android`() {
        val motion = BcMotion.forAnimatorScale(0.5f)

        assertThat(motion.drawerMillis).isEqualTo(200)
        assertThat(motion.sheet).isEqualTo(BcSpring(settleMillis = 175))
        assertThat(motion.reduced).isFalse()
    }
}
