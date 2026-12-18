package io.github.bahuauddimitri.bercail.core.testing

import io.github.bahuauddimitri.bercail.core.domain.companion.ScreenRotation
import kotlinx.coroutines.flow.MutableStateFlow

/** Android's automatic rotation, turned on or off by hand. On by default. */
class FakeScreenRotation(automatic: Boolean = true) : ScreenRotation {
    override val automatic = MutableStateFlow(automatic)
}
