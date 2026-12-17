package io.github.bahuauddimitri.bercail.core.testing

import io.github.bahuauddimitri.bercail.core.domain.companion.CompanionLink
import io.github.bahuauddimitri.bercail.core.domain.companion.LinkEvent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

/** A PC played by hand: the tests send its lines, and see whether the phone is listening. */
class FakeCompanionLink : CompanionLink {
    private val events = MutableSharedFlow<LinkEvent>()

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

    suspend fun send(line: String) = events.emit(LinkEvent.Line(line))

    /** Android says Bercail may not use Bluetooth. */
    suspend fun refuse() = events.emit(LinkEvent.NotAllowed)
}
