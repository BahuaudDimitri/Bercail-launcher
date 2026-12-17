package io.github.bahuauddimitri.bercail.data.companion

import android.app.Application
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/** Android's automatic rotation, read in the phone's settings and followed only while someone listens. */
@RunWith(AndroidJUnit4::class)
class DeviceRotationUiTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val rotation = DeviceRotation(app)
    private val uri = Settings.System.getUriFor(Settings.System.ACCELEROMETER_ROTATION)

    private fun turn(on: Boolean) {
        Settings.System.putInt(app.contentResolver, Settings.System.ACCELEROMETER_ROTATION, if (on) 1 else 0)
        app.contentResolver.notifyChange(uri, null)
    }

    @Test
    fun `la rotation automatique est lue, puis suivie quand l'utilisateur la coupe ou la remet`() {
        turn(on = true)
        val seen = mutableListOf<Boolean>()
        val listener = CoroutineScope(Dispatchers.Unconfined)
        listener.launch { rotation.automatic.collect(seen::add) }

        turn(on = false)
        turn(on = true)

        assertThat(seen).containsExactly(true, false, true)
        listener.cancel()
    }

    @Test
    fun `quand plus personne n'écoute, Android n'a plus à prévenir Bercail`() {
        val listener = CoroutineScope(Dispatchers.Unconfined)
        listener.launch { rotation.automatic.collect {} }
        assertThat(shadowOf(app.contentResolver).getContentObservers(uri)).hasSize(1)

        listener.cancel()

        assertThat(shadowOf(app.contentResolver).getContentObservers(uri)).isEmpty()
    }
}
