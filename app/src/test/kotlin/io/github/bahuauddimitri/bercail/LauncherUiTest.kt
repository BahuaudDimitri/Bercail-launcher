package io.github.bahuauddimitri.bercail

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.provider.Settings
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import io.github.bahuauddimitri.bercail.feature.home.HOME_TAG
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The whole app on a simulated phone: the home, its search in the drawer, the settings, the Home button. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h923dp-420dpi")
class LauncherUiTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    /** The settings are read from their file off the main thread: what depends on them arrives a moment later. */
    private fun awaitText(text: String) =
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    private fun awaitDescription(text: String) = compose.waitUntil(TIMEOUT) {
        compose.onAllNodesWithContentDescription(text).fetchSemanticsNodes().isNotEmpty()
    }

    private fun pressBack() = compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }

    private fun pressHome() = compose.activityRule.scenario.onActivity { activity ->
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(activity, home)
    }

    private fun openSearch() {
        awaitDescription("Chercher")
        compose.onNodeWithContentDescription("Chercher").performClick()
        awaitText("Toutes les apps")
    }

    private fun openSettings() {
        openSearch()
        compose.onNodeWithText("Réglages de Bercail").performClick()
        awaitText("Fond d'écran")
    }

    @Test
    fun `Bercail répond quand Android cherche un écran d'accueil`() {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val packageManager = ApplicationProvider.getApplicationContext<Context>().packageManager

        val activities = packageManager.queryIntentActivities(home, 0).map { it.activityInfo.name }

        assertThat(activities).contains(MainActivity::class.java.name)
    }

    @Test
    fun `l'accueil reste en portrait, même quand la rotation automatique d'Android est activée`() {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val packageManager = ApplicationProvider.getApplicationContext<Context>().packageManager

        val bercail = packageManager.queryIntentActivities(home, 0)
            .map { it.activityInfo }
            .single { it.name == MainActivity::class.java.name }

        assertThat(bercail.screenOrientation).isEqualTo(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT)
    }

    @Test
    fun `l'accueil s'affiche au lancement, avec son bandeau et sa barre Chercher`() {
        compose.onNodeWithTag(HOME_TAG).assertExists()
        compose.awaitBand(TIMEOUT)
        compose.onNodeWithContentDescription("Chercher").assertExists()
    }

    @Test
    fun `la version de mise au point montre les données du prototype pour ce qui n'est pas encore branché`() {
        awaitText("Salon 60 %, Volets ouverts")
    }

    @Test
    fun `la feuille s'ouvre sur les messages, à relier d'abord, et la maison`() {
        compose.awaitBand(TIMEOUT)
        compose.onNodeWithText("Beeper n'est pas relié").assertExists()
        compose.openSheet()

        compose.onNodeWithText("Relier Beeper").assertExists()
        compose.onNodeWithContentDescription("Salon").assertExists()
    }

    @Test
    fun `toucher la barre Chercher ouvre la liste des apps, les Réglages de Bercail en tête`() {
        openSearch()

        compose.onNodeWithText("Réglages de Bercail").assertExists()
        compose.onNodeWithText("Salon 60 %, Volets ouverts").assertDoesNotExist()
    }

    @Test
    fun `le geste retour ferme la recherche et rend l'accueil`() {
        openSearch()

        pressBack()

        awaitText("Salon 60 %, Volets ouverts")
        compose.onNodeWithText("Toutes les apps").assertDoesNotExist()
    }

    @Test
    fun `les Réglages de Bercail s'ouvrent depuis la recherche, le retour ramène à la recherche`() {
        openSettings()
        compose.onNodeWithText("État de départ de la feuille").assertExists()
        // What the settings cover is no longer read out.
        compose.onNodeWithText("Toutes les apps").assertDoesNotExist()

        pressBack()

        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithText("Fond d'écran").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithText("Toutes les apps").assertExists()
    }

    @Test
    fun `un réglage est enregistré et change l'accueil tout de suite`() {
        openSettings()

        compose.onNodeWithText("Ouverte").performScrollTo().performClick()
        pressHome()

        awaitDescription("Fermer la feuille")
        compose.onNodeWithContentDescription("Salon").assertExists()
    }

    @Test
    fun `la version de mise au point annonce qu'elle ne se met pas à jour toute seule`() {
        openSettings()

        compose.onNodeWithText("Bercail, version de mise au point").performScrollTo().assertExists()
        compose.onNodeWithText("Elle ne se met pas à jour toute seule").assertExists()
    }

    @Test
    fun `le bouton Accueil referme les réglages et la recherche`() {
        openSettings()

        pressHome()

        awaitText("Salon 60 %, Volets ouverts")
        compose.onNodeWithText("Toutes les apps").assertDoesNotExist()
        compose.onNodeWithText("Fond d'écran").assertDoesNotExist()
    }

    @Test
    fun `le geste retour ne quitte pas l'accueil`() {
        compose.activityRule.scenario.onActivity { activity ->
            activity.onBackPressedDispatcher.onBackPressed()

            assertThat(activity.isFinishing).isFalse()
        }
    }

    @Test
    fun `sans animations, les Réglages s'ouvrent et se referment d'un coup`() {
        val resolver = ApplicationProvider.getApplicationContext<Context>().contentResolver
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        compose.activityRule.scenario.recreate()

        openSettings()
        compose.onNodeWithText("État de départ de la feuille").assertExists()

        pressBack()

        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithText("Fond d'écran").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithText("Toutes les apps").assertExists()
    }

    @Test
    fun `le thème de l'accueil laisse voir le fond d'écran du téléphone`() {
        compose.activityRule.scenario.onActivity { activity ->
            val attributes = activity.theme.obtainStyledAttributes(intArrayOf(android.R.attr.windowShowWallpaper))

            assertThat(attributes.getBoolean(0, false)).isTrue()
            attributes.recycle()
        }
    }

    private companion object {
        const val TIMEOUT = 5_000L
    }
}
