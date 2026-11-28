package io.github.bahuauddimitri.bercail.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.positionOnScreen
import kotlin.math.roundToInt

/**
 * Where a thing is on the screen, in pixels of the screen (not of its window: the dock's menu has a window of its
 * own). An app opened from it grows out of it.
 */
@Immutable
data class BcBounds(val left: Int, val top: Int, val right: Int, val bottom: Int)

/**
 * Tells where the thing marked with [opensFrom] is on the screen, at the moment it is asked: when it is touched to
 * open an app. Nothing is measured before, nothing runs in between.
 */
@Stable
class BcOrigin internal constructor() {
    internal var coordinates: LayoutCoordinates? = null

    /** Where the marked thing is now on the screen; nothing when nothing is marked or it is gone. */
    fun bounds(): BcBounds? = coordinates?.takeIf { it.isAttached }?.onScreen()
}

/** An origin for a thing of the screen that opens an app: mark the thing with [opensFrom]. */
@Composable
fun rememberBcOrigin(): BcOrigin = remember { BcOrigin() }

/** Marks the thing whose place on the screen [origin] tells when it is touched. */
fun Modifier.opensFrom(origin: BcOrigin): Modifier = onPlaced { origin.coordinates = it }

/** The part of the thing its window shows, moved to where the window is on the screen. */
internal fun LayoutCoordinates.onScreen(): BcBounds {
    val shown = boundsInWindow().translate(positionOnScreen() - positionInWindow())
    return BcBounds(
        shown.left.roundToInt(),
        shown.top.roundToInt(),
        shown.right.roundToInt(),
        shown.bottom.roundToInt()
    )
}
