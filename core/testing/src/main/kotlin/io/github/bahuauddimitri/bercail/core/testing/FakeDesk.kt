package io.github.bahuauddimitri.bercail.core.testing

import io.github.bahuauddimitri.bercail.core.domain.companion.DeskPosture
import io.github.bahuauddimitri.bercail.core.domain.companion.DeskSide
import io.github.bahuauddimitri.bercail.core.domain.companion.PhoneSide
import io.github.bahuauddimitri.bercail.core.domain.companion.ScreenTimeout
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

/** The phone on the desk, laid down by hand. The tests see whether its position is followed. */
class FakeDeskPosture(lying: Boolean = false) : DeskPosture {
    val lying = MutableStateFlow(lying)

    var watched = false
        private set

    override val lyingCharging: Flow<Boolean> = flow {
        watched = true
        try {
            emitAll(this@FakeDeskPosture.lying)
        } finally {
            watched = false
        }
    }
}

/** The edge the phone lies on, set by hand. The tests see whether it is followed. */
class FakePhoneSide(side: DeskSide = DeskSide.LeftEdge) : PhoneSide {
    val current = MutableStateFlow(side)

    var watched = false
        private set

    override val side: Flow<DeskSide> = flow {
        watched = true
        try {
            emitAll(current)
        } finally {
            watched = false
        }
    }
}

/** Android's screen timeout, writable unless a test refuses it. */
class FakeScreenTimeout(override var millis: Int = 30_000) : ScreenTimeout {
    override var writable = true
    override var saved: Int? = null
}
