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
    fun `une ligne de plus de 1024 caractères est refusée sans être lue`() {
        val line = """{"id":"00000000","name":"a","state":"work","pad":"${"x".repeat(MAX_LINE_LENGTH)}"}"""

        assertThat(companionMessageOf(line)).isNull()
    }

    @Test
    fun `une ligne de sessions donne la liste, dans l'ordre du PC`() {
        val line = """{"sessions":[{"id":"3f9a0c1e","name":"bercail","state":"wait"},""" +
            """ {"id":"0000000a","name":"api","state":"work"}]}"""

        assertThat(companionSessionsOf(line)).isEqualTo(
            listOf(
                CompanionMessage("3f9a0c1e", "bercail", CompanionState.Wait),
                CompanionMessage("0000000a", "api", CompanionState.Work)
            )
        )
    }

    @Test
    fun `une liste vide veut dire qu'aucune session n'est ouverte`() {
        assertThat(companionSessionsOf("""{"sessions":[]}""")).isEqualTo(emptyList())
    }

    @Test
    fun `une ligne d'une seule session, l'ancien contrat, donne une liste d'une session`() {
        assertThat(companionSessionsOf("""{"id":"3f9a0c1e","name":"bercail","state":"done"}"""))
            .isEqualTo(listOf(CompanionMessage("3f9a0c1e", "bercail", CompanionState.Done)))
        assertThat(companionSessionsOf("""{"id":"3f9a0c1e","name":"bercail","state":"off"}""")).isEqualTo(emptyList())
    }

    @Test
    fun `une session « off » est laissée de côté, et six sessions au plus sont gardées`() {
        val sessions = (1..8).joinToString(",") { """{"id":"0000000$it","name":"s$it","state":"work"}""" }
        val off = """{"id":"00000000","name":"fermée","state":"off"}"""

        val read = companionSessionsOf("""{"sessions":[$off,$sessions]}""")

        assertThat(read?.map { it.name }).isEqualTo(listOf("s1", "s2", "s3", "s4", "s5", "s6"))
    }

    @Test
    fun `une seule session illisible fait refuser toute la ligne`() {
        listOf(
            """{"sessions":[{"id":"3f9a0c1e","name":"b","state":"work"},{"id":"xx","name":"a","state":"work"}]}""",
            """{"sessions":[{"id":"3f9a0c1e","name":"bercail","state":"work"}],"autre":"x"}""",
            """{"sessions":"bercail"}""",
            """{"sessions":[{"id":"3f9a0c1e","name":"bercail","state":"work"}]""",
            """{"sessions":[1]}"""
        ).forEach { line ->
            assertThat(companionSessionsOf(line), line).isNull()
        }
    }

    @Test
    fun `les champs work et subs sont lus pour une session qui travaille`() {
        val line = """{"id":"3f9a0c1e","name":"bercail","state":"work","work":"read","subs":"2"}"""

        assertThat(companionMessageOf(line)).isEqualTo(
            CompanionMessage("3f9a0c1e", "bercail", CompanionState.Work, CompanionWork.Read, 2)
        )
        assertThat(companionMessageOf("""{"id":"3f9a0c1e","name":"bercail","state":"work","work":"think"}""")?.work)
            .isEqualTo(CompanionWork.Think)
        assertThat(companionMessageOf("""{"id":"3f9a0c1e","name":"bercail","state":"work","work":"code"}""")?.work)
            .isEqualTo(CompanionWork.Code)
    }

    @Test
    fun `work inconnu ou subs invalide sont ignorés, subs est borné à 9 et ignoré hors de work`() {
        assertThat(companionMessageOf("""{"id":"3f9a0c1e","name":"b","state":"work","work":"run","subs":"abc"}"""))
            .isEqualTo(CompanionMessage("3f9a0c1e", "b", CompanionState.Work, null, 0))
        assertThat(companionMessageOf("""{"id":"3f9a0c1e","name":"b","state":"work","subs":"25"}""")?.subagents)
            .isEqualTo(MAX_SUBAGENTS)
        assertThat(companionMessageOf("""{"id":"3f9a0c1e","name":"b","state":"done","work":"code","subs":"3"}"""))
            .isEqualTo(CompanionMessage("3f9a0c1e", "b", CompanionState.Done, null, 0))
    }
}
