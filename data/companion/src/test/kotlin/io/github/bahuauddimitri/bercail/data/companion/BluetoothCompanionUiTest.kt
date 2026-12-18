package io.github.bahuauddimitri.bercail.data.companion

import android.Manifest
import android.app.Application
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothServerSocket
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isNull
import io.github.bahuauddimitri.bercail.core.domain.companion.LinkEvent
import java.io.IOException
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/** The phone's side of the link, on Robolectric's Bluetooth: a PC played by hand connects and writes lines. */
@RunWith(AndroidJUnit4::class)
class BluetoothCompanionUiTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val adapter: BluetoothAdapter = app.getSystemService(BluetoothManager::class.java).adapter
    private var server: BluetoothServerSocket? = null
    private val link = BluetoothCompanion(app) { opened -> defaultServer(opened).also { server = it } }

    @Test
    fun `sans l'autorisation Bluetooth, l'écoute répond « non autorisé » sans rien ouvrir`() = runBlocking<Unit> {
        assertThat(withTimeout(TIMEOUT_MS) { link.listen().first() }).isEqualTo(LinkEvent.NotAllowed)
        assertThat(server).isNull()
    }

    @Test
    fun `une ligne envoyée par le PC arrive telle quelle`() = runBlocking<Unit> {
        allow()
        val line = """{"id":"3f9a0c1e","name":"été","state":"wait"}"""

        val heard = withTimeout(TIMEOUT_MS) {
            link.listen().also { connectPcThenSend(line) }.filterIsInstance<LinkEvent.Line>().first()
        }

        assertThat(heard).isEqualTo(LinkEvent.Line(line))
    }

    @Test
    fun `une fois la prise ouverte, l'écoute le dit avant toute ligne`() = runBlocking<Unit> {
        allow()

        assertThat(withTimeout(TIMEOUT_MS) { link.listen().first() }).isEqualTo(LinkEvent.Listening)
    }

    @Test
    fun `la fin de l'écoute ferme la prise Bluetooth`() = runBlocking<Unit> {
        allow()

        withTimeoutOrNull(SHORT_MS) { link.listen().toList() }

        assertFailure { checkNotNull(server).accept(1) }.isInstanceOf(IOException::class)
    }

    @Test
    fun `Bluetooth éteint, l'écoute attend en silence sans rien ouvrir`() = runBlocking<Unit> {
        allow()
        shadowOf(adapter).setEnabled(false)

        val heard = withTimeoutOrNull(SHORT_MS) { link.listen().toList() }

        assertThat(heard).isNull()
        assertThat(server == null).isEqualTo(true)
        assertThat(adapter.isEnabled).isFalse()
    }

    private fun allow() {
        shadowOf(app).grantPermissions(Manifest.permission.BLUETOOTH_CONNECT)
        shadowOf(adapter).setEnabled(true)
    }

    /** Once the phone listens, a PC connects and writes [line]: done on another thread, as a real PC would. */
    private fun connectPcThenSend(line: String) {
        Thread {
            while (server == null) Thread.sleep(POLL_MS)
            val socket = shadowOf(server).deviceConnected(adapter.getRemoteDevice(PC_ADDRESS))
            shadowOf(socket).inputStreamFeeder.write("$line\n".toByteArray())
        }.start()
    }

    private companion object {
        const val TIMEOUT_MS = 5_000L
        const val SHORT_MS = 300L
        const val POLL_MS = 10L
        const val PC_ADDRESS = "00:11:22:33:44:55"
    }
}
