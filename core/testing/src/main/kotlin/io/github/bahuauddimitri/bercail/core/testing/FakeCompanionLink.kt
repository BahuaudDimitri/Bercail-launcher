package io.github.bahuauddimitri.bercail.core.testing

import io.github.bahuauddimitri.bercail.core.domain.companion.CompanionLink
import io.github.bahuauddimitri.bercail.core.domain.companion.LinkEvent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

/** A PC played by hand: the tests send its lines, and see whether the phone is listening. */
class FakeCompanionLink : CompanionLink {
    private val events = MutableSharedFlow<LinkEvent>(extraBufferCapacity = BUFFER)

    /** True while someone listens, as the real link keeps its Bluetooth socket open. */
    var listening = false
        private set

    override fun listen(): Flow<LinkEvent> = flow {
        listening = true
        try {
            emitAll(events)
        } finally {
            listening = false
        }
    }

    /** Never waits for the listener, so a test on the main thread can send while the screen collects there. */
    fun send(line: String) {
        events.tryEmit(LinkEvent.Line(line))
    }

    /** The Bluetooth socket is open: the PC may come. */
    fun open() {
        events.tryEmit(LinkEvent.Listening)
    }

    /** Android says Bercail may not use Bluetooth. */
    fun refuse() {
        events.tryEmit(LinkEvent.NotAllowed)
    }

    private companion object {
        const val BUFFER = 16
    }
}
