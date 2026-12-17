package io.github.bahuauddimitri.bercail.core.domain.companion

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import io.github.bahuauddimitri.bercail.core.domain.settings.Settings
import org.junit.Test

/** What the settings say about the companion: off by default, then what it still needs to work. */
class CompanionSettingTest {
    @Test
    fun `le compagnon est désactivé tant que l'utilisateur ne l'a pas activé`() {
        assertThat(Settings().companionEnabled).isFalse()
    }

    @Test
    fun `sans Bluetooth autorisé, la ligne du compagnon invite à l'autoriser d'un toucher`() {
        val line = companionSourceLine(allowed = false, autoRotate = true)

        assertThat(line.title).isEqualTo("Ordinateur en Bluetooth")
        assertThat(line.detail)
            .isEqualTo("Toucher pour autoriser · Android range ce droit sous « Appareils à proximité »")
        assertThat(line.touchable).isTrue()
    }

    @Test
    fun `Bluetooth autorisé mais rotation automatique coupée, la ligne prévient que le compagnon restera noir`() {
        val line = companionSourceLine(allowed = true, autoRotate = false)

        assertThat(line.title).isEqualTo("Ordinateur en Bluetooth")
        assertThat(line.detail).isEqualTo(
            "Active la rotation automatique d'Android : " +
                "sans elle, Bercail ne sait pas que le téléphone est sur le côté"
        )
        assertThat(line.touchable).isFalse()
    }

    @Test
    fun `tout est prêt, la ligne dit quand le compagnon écoute et ne demande plus rien`() {
        val line = companionSourceLine(allowed = true, autoRotate = true)

        assertThat(line.title).isEqualTo("Ordinateur en Bluetooth")
        assertThat(line.detail)
            .isEqualTo("Bercail écoute ton ordinateur pendant l'écran de veille, en charge et sur le côté")
        assertThat(line.touchable).isFalse()
    }
}
