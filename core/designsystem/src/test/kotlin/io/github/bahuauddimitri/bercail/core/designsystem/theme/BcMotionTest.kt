package io.github.bahuauddimitri.bercail.core.designsystem.theme

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import org.junit.Test

class BcMotionTest {
    @Test
    fun `ce qui se déplace se pose sur un ressort, aussi long qu'avant quand on lâche sans élan`() {
        val motion = BcMotion.forAnimatorScale(1f)

        assertThat(motion.sheet).isEqualTo(BcSpring(settleMillis = 350))
        assertThat(motion.drawer).isEqualTo(BcSpring(settleMillis = 400))
        assertThat(motion.nudge).isEqualTo(BcSpring(settleMillis = 250))
        assertThat(motion.reduced).isFalse()
    }

    @Test
    fun `un écran laisse sa place au suivant en 400 ms`() {
        assertThat(BcMotion.forAnimatorScale(1f).screen).isEqualTo(BcSpring(settleMillis = 400))
    }

    @Test
    fun `les fondus gardent leur durée`() {
        assertThat(BcMotion.forAnimatorScale(1f).fadeMillis).isEqualTo(250)
    }

    @Test
    fun `les animations s'arrêtent quand Android demande de les supprimer`() {
        val motion = BcMotion.forAnimatorScale(0f)

        assertThat(motion.reduced).isTrue()
        assertThat(motion.fadeMillis).isEqualTo(0)
        assertThat(motion.sheet.settleMillis).isEqualTo(0)
        assertThat(motion.drawer.settleMillis).isEqualTo(0)
        assertThat(motion.screen.settleMillis).isEqualTo(0)
        assertThat(motion.nudge.settleMillis).isEqualTo(0)
    }

    @Test
    fun `les animations suivent la vitesse choisie dans Android`() {
        val motion = BcMotion.forAnimatorScale(0.5f)

        assertThat(motion.fadeMillis).isEqualTo(125)
        assertThat(motion.drawer).isEqualTo(BcSpring(settleMillis = 200))
        assertThat(motion.sheet).isEqualTo(BcSpring(settleMillis = 175))
        assertThat(motion.reduced).isFalse()
    }
}
