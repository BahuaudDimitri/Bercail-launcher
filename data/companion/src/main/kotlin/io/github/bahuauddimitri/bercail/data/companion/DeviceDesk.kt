package io.github.bahuauddimitri.bercail.data.companion

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.os.BatteryManager
import android.provider.Settings
import io.github.bahuauddimitri.bercail.core.domain.companion.DeskPosture
import io.github.bahuauddimitri.bercail.core.domain.companion.DeskSide
import io.github.bahuauddimitri.bercail.core.domain.companion.PhoneSide
import io.github.bahuauddimitri.bercail.core.domain.companion.ScreenTimeout
import kotlin.math.abs
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/**
 * The phone on the desk. For the home screen, Android says when it is plugged in; only then is the accelerometer
 * read, at its slowest pace, to know whether the phone lies on its side. For the companion's screen saver, which
 * Android starts only while charging, the accelerometer alone tells on which edge it lies. Both screens stay upright,
 * so the turning of the screen cannot tell it.
 */
class DeviceDeskPosture(context: Context) :
    DeskPosture,
    PhoneSide {
    private val context = context.applicationContext

    @OptIn(ExperimentalCoroutinesApi::class)
    override val lyingCharging: Flow<Boolean> = charging()
        .flatMapLatest { plugged -> if (plugged) sides().map { it.lying } else flowOf(false) }
        .distinctUntilChanged()

    override val side: Flow<DeskSide> = sides()

    private fun charging(): Flow<Boolean> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                trySend(intent.plugged())
            }
        }
        // The battery's broadcast is sticky: the current state comes back at once.
        val now = context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        trySend(now?.plugged() ?: false)
        awaitClose { context.unregisterReceiver(receiver) }
    }.distinctUntilChanged()

    private fun sides(): Flow<DeskSide> = callbackFlow {
        val sensors = context.getSystemService(SensorManager::class.java)
        val accelerometer = sensors?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sensors == null || accelerometer == null) {
            trySend(DeskSide.Upright)
            awaitClose {}
            return@callbackFlow
        }
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                trySend(sideOf(event.values[0], event.values[1]))
            }

            override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
        }
        sensors.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_NORMAL)
        awaitClose { sensors.unregisterListener(listener) }
    }.distinctUntilChanged()

    private fun Intent.plugged() = getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
}

/**
 * Lying on its side: gravity pulls along the width of the phone ([x]) rather than its height ([y]), clearly
 * enough that a phone held at an angle in the hand does not count.
 */
internal fun isSideways(x: Float, y: Float): Boolean = abs(x) > SIDEWAYS_GRAVITY && abs(x) > abs(y)

/**
 * The edge the phone lies on. Gravity pulls towards the edge that rests on the desk, and the accelerometer reads the
 * opposite: [x] positive when the left edge is down, negative when the right one is.
 */
internal fun sideOf(x: Float, y: Float): DeskSide = when {
    !isSideways(x, y) -> DeskSide.Upright
    x > 0 -> DeskSide.LeftEdge
    else -> DeskSide.RightEdge
}

/** In m/s², out of 9.8: about 45 degrees. */
private const val SIDEWAYS_GRAVITY = 7f

/** The right to change the screen timeout, given on a page of Android's settings. */
object NapAccess {
    fun granted(context: Context): Boolean = Settings.System.canWrite(context)

    /** The page where the user lets Bercail « modify system settings », or takes it back. */
    fun question(context: Context): Intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS)
        .setData(Uri.fromParts("package", context.packageName, null))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}

/**
 * Android's screen timeout, which Bercail may only write once the user let it « modify system settings ». The
 * user's own delay is kept in a small file while Bercail shortens it, so that a crash cannot lose it.
 */
class DeviceScreenTimeout(context: Context) : ScreenTimeout {
    private val context = context.applicationContext
    private val resolver = this.context.contentResolver
    private val memory = this.context.getSharedPreferences(MEMORY, Context.MODE_PRIVATE)

    override val writable: Boolean get() = NapAccess.granted(context)

    override var millis: Int
        get() = Settings.System.getInt(resolver, Settings.System.SCREEN_OFF_TIMEOUT, DEFAULT_TIMEOUT)
        set(value) {
            Settings.System.putInt(resolver, Settings.System.SCREEN_OFF_TIMEOUT, value)
        }

    override var saved: Int?
        get() = memory.getInt(SAVED, NONE).takeIf { it != NONE }

        // Written at once: the user's delay must be on disk before the screen timeout is shortened.
        @SuppressLint("ApplySharedPref")
        set(value) {
            memory.edit().apply { if (value == null) remove(SAVED) else putInt(SAVED, value) }.commit()
        }

    private companion object {
        const val MEMORY = "companion_nap"
        const val SAVED = "user_screen_timeout"
        const val NONE = -1
        const val DEFAULT_TIMEOUT = 30_000
    }
}
