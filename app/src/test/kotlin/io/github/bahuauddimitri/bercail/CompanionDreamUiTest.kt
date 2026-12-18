package io.github.bahuauddimitri.bercail

import android.Manifest
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.service.dreams.DreamService
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric

/** The companion's screen saver, as Android sees it: listed, reserved to the system, alive only while dreaming. */
@RunWith(AndroidJUnit4::class)
class CompanionDreamUiTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()

    @Test
    fun `Android propose l'écran de veille du compagnon, que seul le système peut lancer`() {
        val dreams = app.packageManager
            .queryIntentServices(Intent(DreamService.SERVICE_INTERFACE).setPackage(app.packageName), 0)
            .map { it.serviceInfo }

        assertThat(dreams.map { it.name }).containsExactly(CompanionDream::class.java.name)
        assertThat(dreams.single().permission).isEqualTo(Manifest.permission.BIND_DREAM_SERVICE)
        // The debug app says so, to be told apart from the published one in Android's list.
        assertThat(dreams.single().loadLabel(app.packageManager).toString()).isEqualTo("Compagnon de Bercail debug")
    }

    @Test
    fun `l'app demande l'autorisation « Appareils à proximité »`() {
        val requested = app.packageManager
            .getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS)
            .requestedPermissions.orEmpty()

        assertThat(requested.filter { it == Manifest.permission.BLUETOOTH_CONNECT })
            .containsExactly(Manifest.permission.BLUETOOTH_CONNECT)
    }

    @Test
    fun `l'écran de veille ne vit que pendant le rêve`() {
        val controller = Robolectric.buildService(CompanionDream::class.java).create()
        val dream = controller.get()
        assertThat(dream.lifecycle.currentState).isEqualTo(Lifecycle.State.CREATED)

        dream.onDreamingStarted()
        assertThat(dream.lifecycle.currentState).isEqualTo(Lifecycle.State.RESUMED)

        dream.onDreamingStopped()
        assertThat(dream.lifecycle.currentState).isEqualTo(Lifecycle.State.CREATED)

        controller.destroy()
        assertThat(dream.lifecycle.currentState).isEqualTo(Lifecycle.State.DESTROYED)
    }
}
