package io.github.bahuauddimitri.bercail.feature.search

import android.view.View
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.ComposeTestRule

/** Screen of the reference phone: 1080 × 2424 px at 420 dpi. */
const val PIXEL_9 = "w411dp-h923dp-420dpi"

/** One frame of a 60 Hz screen, in real time. */
private const val REAL_FRAME_MILLIS = 17L

/** The search fed by every fake source of this world. */
fun io.github.bahuauddimitri.bercail.core.testing.FakeWorld.searchViewModel() =
    SearchViewModel(apps, phone, clock, agenda, messages, home, settings, updates)

/**
 * Has every window draw what the test shows now, before its pixels are read, as in :core:designsystem: the renderer
 * drops a frame whose vsync is less than 2 ms after the last one drawn, and the capture would copy an older picture.
 * A frame asked for one real frame after an idle moment is always drawn.
 */
fun ComposeTestRule.redraw() {
    waitForIdle()
    Thread.sleep(REAL_FRAME_MILLIS)
    val windows = onAllNodes(isRoot()).fetchSemanticsNodes().map { (it.root as ViewRootForTest).view.rootView }
    runOnUiThread { windows.forEach(View::invalidate) }
    waitForIdle()
}
