package io.github.bahuauddimitri.bercail.data.companion

import android.app.Application
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.BatteryManager
import android.os.Looper
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import io.github.bahuauddimitri.bercail.core.domain.companion.DeskSide
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.SensorEventBuilder
import org.robolectric.shadows.ShadowSensor

/** The phone on the desk, as Android tells it: plugged in or not, lying on its side or upright. */
@RunWith(AndroidJUnit4::class)
class DeviceDeskUiTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val sensors = app.getSystemService(SensorManager::class.java)
    private val accelerometer: Sensor =
        ShadowSensor.newInstance(Sensor.TYPE_ACCELEROMETER).also { shadowOf(sensors).addSensor(it) }
    private val posture = DeviceDeskPosture(app)

    private fun plug(plugged: Boolean) {
        val battery = Intent(Intent.ACTION_BATTERY_CHANGED)
            .putExtra(BatteryManager.EXTRA_PLUGGED, if (plugged) BatteryManager.BATTERY_PLUGGED_USB else 0)
        app.sendStickyBroadcast(battery)
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun lay(x: Float, y: Float) {
        val event = SensorEventBuilder.newBuilder()
            .setSensor(accelerometer)
            .setValues(floatArrayOf(x, y, 0f))
            .build()
        shadowOf(sensors).sendSensorEventToListeners(event)
    }

    @Test
    fun `en charge et couché sur le côté, le téléphone est vu couché, puis debout ne l'est plus`() {
        plug(true)
        val seen = mutableListOf<Boolean>()
        val home = CoroutineScope(Dispatchers.Unconfined)
        home.launch { posture.lyingCharging.collect(seen::add) }

        lay(x = 9.6f, y = 0.8f)
        lay(x = 0.5f, y = 9.7f)

        assertThat(seen).containsExactly(true, false)
        home.cancel()
    }

    @Test
    fun `sans charge, l'accéléromètre n'est pas lu`() {
        plug(false)
        val home = CoroutineScope(Dispatchers.Unconfined)
        home.launch { posture.lyingCharging.collect {} }

        assertThat(shadowOf(sensors).listeners.isEmpty()).isTrue()
        home.cancel()
    }

    @Test
    fun `l'accueil caché, plus rien n'est écouté`() {
        plug(true)
        val home = CoroutineScope(Dispatchers.Unconfined)
        home.launch { posture.lyingCharging.collect {} }
        assertThat(shadowOf(sensors).listeners.size).isEqualTo(1)

        home.cancel()

        assertThat(shadowOf(sensors).listeners.isEmpty()).isTrue()
    }

    @Test
    fun `l'écran de veille sait sur quel bord le téléphone est couché, puis qu'il est relevé`() {
        val seen = mutableListOf<DeskSide>()
        val dream = CoroutineScope(Dispatchers.Unconfined)
        dream.launch { posture.side.collect(seen::add) }

        lay(x = 9.6f, y = 0.8f)
        lay(x = -9.6f, y = 0.4f)
        lay(x = 0.5f, y = 9.7f)

        assertThat(seen).containsExactly(DeskSide.LeftEdge, DeskSide.RightEdge, DeskSide.Upright)
        dream.cancel()
    }

    @Test
    fun `la fin du rêve arrête l'accéléromètre`() {
        val dream = CoroutineScope(Dispatchers.Unconfined)
        dream.launch { posture.side.collect {} }
        assertThat(shadowOf(sensors).listeners.size).isEqualTo(1)

        dream.cancel()

        assertThat(shadowOf(sensors).listeners.isEmpty()).isTrue()
    }

    @Test
    fun `tenu de biais dans la main, le téléphone n'est pas couché`() {
        assertThat(isSideways(x = 5f, y = 8f)).isFalse()
        assertThat(isSideways(x = -9.5f, y = 1f)).isTrue()
        assertThat(sideOf(x = 5f, y = 8f)).isEqualTo(DeskSide.Upright)
    }

    @Test
    fun `le délai de mise en veille d'Android se lit et s'écrit, le délai gardé survit dans un fichier`() {
        val timeout = DeviceScreenTimeout(app)
        Settings.System.putInt(app.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, 120_000)
        assertThat(timeout.millis).isEqualTo(120_000)

        timeout.saved = 120_000
        timeout.millis = 15_000

        assertThat(Settings.System.getInt(app.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT)).isEqualTo(15_000)
        assertThat(DeviceScreenTimeout(app).saved).isEqualTo(120_000)
        timeout.saved = null
        assertThat(DeviceScreenTimeout(app).saved).isNull()
    }
}
