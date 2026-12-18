package io.github.bahuauddimitri.bercail.core.domain.companion

import kotlinx.coroutines.flow.Flow

/** Which edge of the phone rests on the desk, as gravity tells it, the screen facing the user. */
enum class DeskSide {
    /** Standing, or flat, or held in the hand: not lying on a side. */
    Upright,

    /** On its left edge: the top of the phone points left. */
    LeftEdge,

    /** On its right edge: the top of the phone points right. */
    RightEdge;

    val lying: Boolean get() = this != Upright
}

/**
 * How the phone lies, read from its accelerometer rather than from the screen turning: the companion's screen saver
 * stays upright, so that Android never turns the screen when it starts or ends. Followed only while collected.
 */
interface PhoneSide {
    val side: Flow<DeskSide>
}
