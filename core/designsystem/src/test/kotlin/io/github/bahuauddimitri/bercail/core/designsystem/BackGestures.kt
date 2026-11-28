package io.github.bahuauddimitri.bercail.core.designsystem

import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.AndroidComposeTestRule

/*
 * The system back gesture, played on the activity's dispatcher as Android delivers it: it starts at an edge of the
 * screen, goes on with a progress from 0 to 1, then is either let go (back) or taken back (cancelled).
 */

/** The finger starts a back gesture from [edge]. */
fun AndroidComposeTestRule<*, out ComponentActivity>.startBack(edge: Int = BackEventCompat.EDGE_LEFT) = runOnUiThread {
    activity.onBackPressedDispatcher.dispatchOnBackStarted(BackEventCompat(0f, TOUCH_Y, 0f, edge))
}

/** The back gesture has gone [progress] of its way, from 0 to 1. */
fun AndroidComposeTestRule<*, out ComponentActivity>.moveBack(progress: Float, edge: Int = BackEventCompat.EDGE_LEFT) =
    runOnUiThread {
        activity.onBackPressedDispatcher.dispatchOnBackProgressed(BackEventCompat(0f, TOUCH_Y, progress, edge))
    }

/** The finger takes the back gesture back: nothing closes. */
fun AndroidComposeTestRule<*, out ComponentActivity>.cancelBack() =
    runOnUiThread { activity.onBackPressedDispatcher.dispatchOnBackCancelled() }

/** The finger lets the back gesture go: back. */
fun AndroidComposeTestRule<*, out ComponentActivity>.finishBack() =
    runOnUiThread { activity.onBackPressedDispatcher.onBackPressed() }

private const val TOUCH_Y = 500f
