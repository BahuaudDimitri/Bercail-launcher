package io.github.bahuauddimitri.bercail.data.companion

import android.content.Context
import android.database.ContentObserver
import android.provider.Settings
import io.github.bahuauddimitri.bercail.core.domain.companion.ScreenRotation
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Android's automatic rotation, read in the phone's settings. Android is asked to tell its changes only while
 * someone listens: the settings screen, while it shows.
 */
class DeviceRotation(context: Context) : ScreenRotation {
    private val resolver = context.applicationContext.contentResolver

    override val automatic: Flow<Boolean> = callbackFlow {
        val observer = object : ContentObserver(null) {
            override fun onChange(selfChange: Boolean) {
                trySend(read())
            }
        }
        resolver.registerContentObserver(URI, false, observer)
        trySend(read())
        awaitClose { resolver.unregisterContentObserver(observer) }
    }.distinctUntilChanged()

    private fun read(): Boolean = Settings.System.getInt(resolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1

    private companion object {
        val URI = Settings.System.getUriFor(Settings.System.ACCELEROMETER_ROTATION)
    }
}
