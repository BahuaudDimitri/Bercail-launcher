package io.github.bahuauddimitri.bercail

import android.content.Intent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import assertk.assertThat
import assertk.assertions.contains
import io.github.bahuauddimitri.bercail.feature.home.HOME_TAG
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Runs on an emulator in CI, or on a phone plugged in over USB: ./gradlew connectedCheck. */
@RunWith(AndroidJUnit4::class)
class LauncherDeviceTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun openHome() {
        val phone = InstrumentationRegistry.getInstrumentation().targetContext
        scenario = ActivityScenario.launch(Intent(phone, MainActivity::class.java))
    }

    @After
    fun closeHome() {
        scenario.close()
    }

    /** The settings are read from their file off the main thread: what depends on them arrives a moment later. */
    private fun awaitText(text: String) =
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    private fun awaitDescription(text: String) = compose.waitUntil(TIMEOUT) {
        compose.onAllNodesWithContentDescription(text).fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun `le téléphone propose Bercail comme écran d’accueil`() {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val packageManager = InstrumentationRegistry.getInstrumentation().targetContext.packageManager

        val activities = packageManager.queryIntentActivities(home, 0).map { it.activityInfo.name }

        assertThat(activities).contains(MainActivity::class.java.name)
    }

    @Test
    fun `l’accueil s’affiche au lancement`() {
        compose.onNodeWithTag(HOME_TAG).assertExists()
        awaitText("Salon 60 %, Volets ouverts")
    }

    @Test
    fun `toucher la ligne résumé ouvre la feuille et sa poignée la ferme`() {
        compose.awaitBand(TIMEOUT)
        compose.openSheet()
        compose.onNodeWithContentDescription("Salon").assertExists()

        compose.onNodeWithContentDescription("Fermer la feuille").performClick()
        compose.onNodeWithText("Salon 60 %, Volets ouverts").assertExists()
    }

    @Test
    fun `toucher la barre Chercher ouvre la liste des apps du téléphone`() {
        awaitDescription("Chercher")
        compose.onNodeWithContentDescription("Chercher").performClick()

        awaitText("Toutes les apps")
        compose.onNodeWithText("Réglages de Bercail").assertExists()
    }

    @Test
    fun `les Réglages de Bercail s’ouvrent depuis la recherche`() {
        awaitDescription("Chercher")
        compose.onNodeWithContentDescription("Chercher").performClick()
        awaitText("Réglages de Bercail")

        compose.onNodeWithText("Réglages de Bercail").performClick()

        awaitText("État de départ de la feuille")
    }

    @Test
    fun `la ligne du temps ouvre la feuille de la journée et sa poignée la referme`() {
        // Whatever the phone's calendar holds: the top of the home screen opens the calendar app on a day with
        // nothing left to come, while the line of the day always opens the day.
        awaitDescription(TIMELINE)
        compose.onNodeWithContentDescription(TIMELINE).performSemanticsAction(SemanticsActions.OnClick)
        awaitText("Aujourd'hui")

        compose.onNodeWithContentDescription("Fermer la feuille").performClick()

        awaitDescription("Chercher")
    }

    @Test
    fun `les Réglages de Bercail parlent de l’agenda du téléphone`() {
        awaitDescription("Chercher")
        compose.onNodeWithContentDescription("Chercher").performClick()
        awaitText("Réglages de Bercail")

        compose.onNodeWithText("Réglages de Bercail").performClick()

        awaitText("Agenda du téléphone")
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val TIMELINE = "Ligne du temps de la journée"
    }
}
