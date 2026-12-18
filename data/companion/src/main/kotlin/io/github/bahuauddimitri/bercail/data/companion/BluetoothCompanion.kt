package io.github.bahuauddimitri.bercail.data.companion

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import io.github.bahuauddimitri.bercail.core.domain.companion.CompanionLink
import io.github.bahuauddimitri.bercail.core.domain.companion.LinkEvent
import java.io.IOException
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * The service the PC looks for: it finds the phone's channel from this UUID, as Android picks the channel itself.
 * The program of the PC (`pc/compagnon/envoyer.cs`) holds the same one.
 */
val COMPANION_SERVICE: UUID = UUID.fromString("e433c386-d14e-45b0-a81a-21521aba92aa")

private const val SERVICE_NAME = "Bercail compagnon"

/** Opens the phone's listening socket for the PC, announced under [COMPANION_SERVICE]. Only paired PCs get in. */
@SuppressLint("MissingPermission") // BluetoothCompanion checks the permission before it opens anything.
fun defaultServer(adapter: BluetoothAdapter): BluetoothServerSocket =
    adapter.listenUsingRfcommWithServiceRecord(SERVICE_NAME, COMPANION_SERVICE)

/**
 * The link with the PC over Bluetooth (RFCOMM). The socket opens when [listen] is collected and closes when the
 * collection stops: nothing listens outside the screen saver. One PC at a time; after it leaves, the next may come.
 * Without the "Nearby devices" permission, it says so and opens nothing; with Bluetooth off, it stays silent.
 */
class BluetoothCompanion(
    private val context: Context,
    private val openServer: (BluetoothAdapter) -> BluetoothServerSocket = ::defaultServer
) : CompanionLink {
    override fun listen(): Flow<LinkEvent> = channelFlow {
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
        val server = when {
            !allowed() -> null.also { send(LinkEvent.NotAllowed) }
            adapter == null || !adapter.isEnabled -> null
            else -> open(adapter)
        }
        val client = AtomicReference<BluetoothSocket?>()
        // Not a child of the flow: a blocked accept() or read ignores cancellation, and only ends when awaitClose
        // closes its socket. The flow must not wait for it to finish.
        if (server != null) {
            send(LinkEvent.Listening)
            launch(Job()) { serve(server, client) }
        }
        awaitClose {
            closeQuietly { server?.close() }
            closeQuietly { client.get()?.close() }
        }
    }.flowOn(Dispatchers.IO)

    private fun allowed() =
        context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    private fun open(adapter: BluetoothAdapter): BluetoothServerSocket? = try {
        openServer(adapter)
    } catch (_: IOException) {
        // Bluetooth was turned off at that very moment: nothing to listen to.
        null
    }

    /** Takes one PC after the other until the socket is closed, and passes on each line it writes. */
    private suspend fun ProducerScope<LinkEvent>.serve(
        server: BluetoothServerSocket,
        client: AtomicReference<BluetoothSocket?>
    ) {
        while (isActive) {
            val socket = try {
                server.accept()
            } catch (_: IOException) {
                return // The listening was closed, or Bluetooth turned off.
            }
            client.set(socket)
            socket.use { readLines(it) }
        }
    }

    private suspend fun ProducerScope<LinkEvent>.readLines(socket: BluetoothSocket) {
        val reader = socket.inputStream.bufferedReader(Charsets.UTF_8)
        try {
            while (true) send(LinkEvent.Line(reader.readLine() ?: return))
        } catch (_: IOException) {
            // The PC left: the next one may connect.
        }
    }

    private inline fun closeQuietly(close: () -> Unit) {
        try {
            close()
        } catch (_: IOException) {
            // Already closed.
        }
    }
}
