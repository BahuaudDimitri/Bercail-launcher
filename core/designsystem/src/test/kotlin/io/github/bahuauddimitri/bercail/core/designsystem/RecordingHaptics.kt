package io.github.bahuauddimitri.bercail.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

/** A phone that writes down, in order, each vibration it is asked for instead of vibrating: for the tests. */
class RecordingHaptics : HapticFeedback {
    /** The vibrations asked for so far, the first one first. */
    val felt = mutableListOf<HapticFeedbackType>()

    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
        felt += hapticFeedbackType
    }

    /** Shows [content] on this phone: its vibrations are written down in [felt]. */
    @Composable
    fun Provide(content: @Composable () -> Unit) =
        CompositionLocalProvider(LocalHapticFeedback provides this, content = content)
}
