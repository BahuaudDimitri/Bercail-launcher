package io.github.bahuauddimitri.bercail

import android.Manifest
import android.app.AppOpsManager
import android.app.Application
import android.app.NotificationManager
import android.os.Process
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.contract.ActivityResultContract
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import io.github.bahuauddimitri.bercail.core.domain.access.Access
import io.github.bahuauddimitri.bercail.core.testing.FakePhone
import io.github.bahuauddimitri.bercail.data.media.MediaAccess
import java.time.Duration
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowSystemClock

/**
 * What the user lets Bercail read, and the question Bercail asks for it. Android's own screen is played by the
 * test, which answers yes or no when it wants.
 */
@RunWith(AndroidJUnit4::class)
class AccessQuestionsUiTest {
    private val app = ApplicationProvider.getApplicationContext<Application>().also(::refuseSystemSettings)
    private val android = AndroidAsked()
    private val access = DeviceAccess(app)
    private val phone = FakePhone()
    private val screen = Robolectric.buildActivity(ComponentActivity::class.java).create()
    private val questions = AccessQuestions(screen.get(), { access }, { phone }, android).also {
        screen.start().resume()
    }

    private fun userAllowsTheAgenda() = shadowOf(app).grantPermissions(Manifest.permission.READ_CALENDAR)

    @Test
    fun `tant que l'utilisateur n'a rien accordé, Bercail n'a le droit de rien lire`() {
        assertThat(access.granted.value).isEmpty()
    }

    @Test
    fun `ce qui a été accordé avant le lancement est connu dès le départ`() {
        userAllowsTheAgenda()

        assertThat(DeviceAccess(app).granted.value).isEqualTo(setOf(Access.Calendar))
    }

    @Test
    fun `un accord donné hors de Bercail n'est vu qu'au prochain coup d'œil`() {
        userAllowsTheAgenda()
        assertThat(access.granted.value).isEmpty()

        access.refresh()

        assertThat(access.granted.value).isEqualTo(setOf(Access.Calendar))
    }

    @Test
    fun `pour l'agenda, Bercail demande à Android le droit de le lire, et rien d'autre`() {
        questions.ask(Access.Calendar)

        assertThat(android.asked).containsExactly(Manifest.permission.READ_CALENDAR)
    }

    @Test
    fun `quand l'utilisateur accepte, Bercail le sait aussitôt`() {
        questions.ask(Access.Calendar)

        userAllowsTheAgenda()
        android.answers(agreed = true)

        assertThat(access.granted.value).isEqualTo(setOf(Access.Calendar))
        assertThat(phone.visits).isEmpty()
    }

    @Test
    fun `un refus donné sur l'écran d'Android n'ouvre rien d'autre`() {
        questions.ask(Access.Calendar)

        // The user reads Android's question, then says no.
        ShadowSystemClock.advanceBy(Duration.ofSeconds(3))
        android.answers(agreed = false)

        assertThat(access.granted.value).isEmpty()
        assertThat(phone.visits).isEmpty()
    }

    @Test
    fun `si Android répond non sans rien afficher, Bercail ouvre sa page dans les Paramètres du téléphone`() {
        questions.ask(Access.Calendar)

        android.answers(agreed = false)

        assertThat(phone.visits).containsExactly("app settings")
    }

    @Test
    fun `pour ce qui joue, Bercail ouvre la page de son accès dans les réglages d'Android, sans autre question`() {
        questions.ask(Access.Notifications)

        val opened = shadowOf(app).nextStartedActivity
        assertThat(opened.action).isEqualTo(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
        assertThat(opened.getStringExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME))
            .isEqualTo(MediaAccess.listener(app).flattenToString())
        assertThat(android.asked).isEmpty()
    }

    @Test
    fun `pour la veille rapide, Bercail ouvre la page « Modifier les paramètres système » à son nom`() {
        questions.ask(Access.SystemSettings)

        val opened = shadowOf(app).nextStartedActivity
        assertThat(opened.action).isEqualTo(Settings.ACTION_MANAGE_WRITE_SETTINGS)
        assertThat(opened.data?.schemeSpecificPart).isEqualTo(app.packageName)
        assertThat(android.asked).isEmpty()
    }

    @Test
    fun `le droit de modifier les paramètres système, donné dans Android, est vu au retour sur l'accueil`() {
        shadowOf(app.getSystemService(AppOpsManager::class.java))
            .setMode(AppOpsManager.OPSTR_WRITE_SETTINGS, Process.myUid(), app.packageName, AppOpsManager.MODE_ALLOWED)

        access.refresh()

        assertThat(access.granted.value).contains(Access.SystemSettings)
    }

    @Test
    fun `l'accès donné dans les réglages d'Android est vu au retour sur l'accueil`() {
        shadowOf(app.getSystemService(NotificationManager::class.java))
            .setNotificationListenerAccessGranted(MediaAccess.listener(app), true)
        assertThat(access.granted.value).isEmpty()

        access.refresh()

        assertThat(access.granted.value).isEqualTo(setOf(Access.Notifications))
    }

    @Test
    fun `pour les messages, Bercail demande à Android les deux droits que donne Beeper, lire et envoyer`() {
        questions.ask(Access.Messages)

        assertThat(android.asked).containsExactly(
            "com.beeper.android.permission.READ_PERMISSION",
            "com.beeper.android.permission.SEND_PERMISSION"
        )
    }

    @Test
    fun `Beeper n'est relié qu'une fois ses deux droits accordés`() {
        questions.ask(Access.Messages)

        shadowOf(app).grantPermissions("com.beeper.android.permission.READ_PERMISSION")
        android.answers(agreed = true)
        assertThat(access.granted.value).isEmpty()

        shadowOf(app).grantPermissions("com.beeper.android.permission.SEND_PERMISSION")
        access.refresh()
        assertThat(access.granted.value).isEqualTo(setOf(Access.Messages))
    }

    @Test
    fun `pour retirer ce qui joue, Bercail ouvre la page de son accès dans les réglages d'Android`() {
        questions.openPage(Access.Notifications)

        val opened = shadowOf(app).nextStartedActivity
        assertThat(opened.action).isEqualTo(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
        assertThat(android.asked).isEmpty()
        assertThat(phone.visits).isEmpty()
    }

    @Test
    fun `pour retirer l'agenda, la position ou Beeper, Bercail ouvre sa page dans les Paramètres, sans question`() {
        listOf(Access.Calendar, Access.Location, Access.Messages).forEach(questions::openPage)

        assertThat(phone.visits).containsExactly("app settings", "app settings", "app settings")
        assertThat(android.asked).isEmpty()
    }

    /** Android's permission screen: it remembers what it was asked, and answers when the test says so. */
    private class AndroidAsked : ActivityResultRegistry() {
        val asked = mutableListOf<String>()
        private var question = 0

        override fun <I, O> onLaunch(
            requestCode: Int,
            contract: ActivityResultContract<I, O>,
            input: I,
            options: ActivityOptionsCompat?
        ) {
            @Suppress("UNCHECKED_CAST")
            asked += (input as Array<String>)
            question = requestCode
        }

        fun answers(agreed: Boolean) {
            dispatchResult(question, asked.associateWith { agreed })
        }
    }
}

/** Robolectric lets every app modify system settings; a real phone does not, until the user says so. */
internal fun refuseSystemSettings(app: Application) {
    shadowOf(app.getSystemService(AppOpsManager::class.java))
        .setMode(AppOpsManager.OPSTR_WRITE_SETTINGS, Process.myUid(), app.packageName, AppOpsManager.MODE_ERRORED)
}
