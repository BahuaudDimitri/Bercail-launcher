package io.github.bahuauddimitri.bercail.core.designsystem

import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithTag
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcColors
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcSpacing
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcTheme

/** Screen of the reference phone: 1080 × 2424 px at 420 dpi. */
const val PIXEL_9 = "w411dp-h923dp-420dpi"

private const val CAPTURE = "capture"

/** One frame of a 60 Hz screen, in real time. */
private const val REAL_FRAME_MILLIS = 17L

/** Renders [content] on the night background, inside BcTheme, and compares it with its committed reference. */
fun ComposeContentTestRule.captureComponent(
    name: String,
    /** What is done to the component once it is shown, before the capture: a finger put down, for instance. */
    before: ComposeContentTestRule.() -> Unit = {},
    content: @Composable () -> Unit
) {
    setContent {
        BcTheme {
            Box(Modifier.testTag(CAPTURE).background(BcColors.base).padding(BcSpacing.l)) { content() }
        }
    }
    before()
    mainClock.advanceTimeByFrame()
    redraw()
    onNodeWithTag(CAPTURE).captureRoboImage("src/test/screenshots/$name.png")
}

/**
 * Has every window draw what the test shows now, before its pixels are read: the capture copies the last frame the
 * window really drew.
 *
 * The renderer draws one frame per vsync and drops a frame whose vsync is less than 2 ms after the last one drawn;
 * nothing draws it later under Robolectric. That vsync is the real time minus how far Robolectric's clock moved during
 * the frame, so a frame asked for right after another one, or while the content is being set, can be dropped: the
 * window then keeps an older picture, often its bare background (a blank capture). A frame asked for one real frame
 * after an idle moment is always drawn.
 */
fun ComposeTestRule.redraw() {
    waitForIdle()
    Thread.sleep(REAL_FRAME_MILLIS)
    val windows = onAllNodes(isRoot()).fetchSemanticsNodes().map { (it.root as ViewRootForTest).view.rootView }
    runOnUiThread { windows.forEach(View::invalidate) }
    waitForIdle()
}
