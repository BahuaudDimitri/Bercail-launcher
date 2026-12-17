package io.github.bahuauddimitri.bercail.core.domain.companion

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import org.junit.Test

/** The line the PC sends over Bluetooth: `{ "id": "…", "name": "…", "state": "work|wait|done|fail|off" }`. */
class CompanionMessageTest {
    @Test
    fun `un message « wait » donne « t'attend »`() {
        val message = companionMessageOf("""{"id":"3f9a0c1e","name":"bercail","state":"wait"}""")

        assertThat(message).isEqualTo(CompanionMessage("3f9a0c1e", "bercail", CompanionState.Wait))
        assertThat(message?.state?.word).isEqualTo("t'attend")
    }

    @Test
    fun `un message « work » donne « travaille »`() {
        val message = companionMessageOf("""{"id":"3f9a0c1e","name":"bercail","state":"work"}""")

        assertThat(message?.state).isEqualTo(CompanionState.Work)
        assertThat(message?.state?.word).isEqualTo("travaille")
    }

    @Test
    fun `chaque état du contrat a son mot, sauf « off » qui éteint`() {
        val words = CompanionState.entries.associate { it.wire to it.word }

        assertThat(words).isEqualTo(
            mapOf(
                "work" to "travaille",
                "wait" to "t'attend",
                "done" to "a fini",
                "fail" to "a échoué",
                "off" to null
            )
        )
    }

    @Test
    fun `les espaces, l'ordre des champs et les champs inconnus ne gênent pas`() {
        val line = """  { "state" : "done", "extra": "ignoré", "name" : "site", "id" : "ABCDEF12" }  """

        assertThat(companionMessageOf(line)).isEqualTo(CompanionMessage("ABCDEF12", "site", CompanionState.Done))
    }

    @Test
    fun `un nom avec des guillemets ou des accents échappés se lit en clair`() {
        val line = """{"id":"00000000","name":"l\"\u00e9t\u00e9\\","state":"work"}"""

        assertThat(companionMessageOf(line)?.name).isEqualTo("l\"été\\")
    }

    @Test
    fun `un nom trop long est coupé à 12 caractères`() {
        val line = """{"id":"00000000","name":"un-nom-de-dossier-interminable","state":"work"}"""

        assertThat(companionMessageOf(line)?.name).isEqualTo("un-nom-de-do")
    }

    @Test
    fun `une ligne illisible ne donne rien`() {
        listOf(
            "",
            "work",
            "{",
            """{"id":"00000000","name":"a","state":"work"""",
            """{"id":"00000000","name":"a","state":"work"} en trop""",
            """{"id":"00000000","name":"a","state":"work",}""",
            """{"id":"00000000","name":"a","state":"work","n":1}""",
            """{"id":"00000000","name":"a\x","state":"work"}""",
            """{"id":"00000000","name":"a\u00zz","state":"work"}""",
            """["id","00000000"]"""
        ).forEach { line ->
            assertThat(companionMessageOf(line), line).isNull()
        }
    }

    @Test
    fun `un id qui n'a pas 8 caractères hexadécimaux est refusé`() {
        listOf("3f9a0c1", "3f9a0c1e0", "3f9a0c1g", "").forEach { id ->
            assertThat(companionMessageOf("""{"id":"$id","name":"a","state":"work"}"""), id).isNull()
        }
    }

    @Test
    fun `un état inconnu ou un champ manquant est refusé`() {
        listOf(
            """{"id":"00000000","name":"a","state":"sleep"}""",
            """{"id":"00000000","state":"work"}""",
            """{"name":"a","state":"work"}""",
            """{"id":"00000000","name":"a"}"""
        ).forEach { line ->
            assertThat(companionMessageOf(line), line).isNull()
        }
    }

    @Test
    fun `une ligne de plus de 512 caractères est refusée sans être lue`() {
        val line = """{"id":"00000000","name":"a","state":"work","pad":"${"x".repeat(MAX_LINE_LENGTH)}"}"""

        assertThat(companionMessageOf(line)).isNull()
    }
}
