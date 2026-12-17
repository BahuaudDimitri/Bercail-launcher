package io.github.bahuauddimitri.bercail.core.domain.companion

import kotlinx.coroutines.flow.Flow

/**
 * Whether Android turns the screen with the phone. The companion knows the phone lies on its side only by the
 * screen turning: with the automatic rotation off, it stays dark.
 */
interface ScreenRotation {
    /** Followed only while collected; it changes when the user turns the rotation on or off. */
    val automatic: Flow<Boolean>
}
