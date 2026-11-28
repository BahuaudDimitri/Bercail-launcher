package io.github.bahuauddimitri.bercail.feature.settings

import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

/** A phone that writes down, in order, each vibration it is asked for instead of vibrating: for the tests. */
class RecordingHaptics : HapticFeedback {
    /** The vibrations asked for so far, the first one first. */
    val felt = mutableListOf<HapticFeedbackType>()

    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
        felt += hapticFeedbackType
    }
}
