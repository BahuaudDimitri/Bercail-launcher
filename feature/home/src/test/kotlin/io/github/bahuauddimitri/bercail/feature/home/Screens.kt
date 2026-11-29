package io.github.bahuauddimitri.bercail.feature.home

import android.view.View
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.ComposeTestRule
import io.github.bahuauddimitri.bercail.core.domain.Unconnected
import io.github.bahuauddimitri.bercail.core.domain.media.MediaSource
import io.github.bahuauddimitri.bercail.core.testing.FakeAccess
import io.github.bahuauddimitri.bercail.core.testing.FakeAgendaSource
import io.github.bahuauddimitri.bercail.core.testing.FakeAlarmSource
import io.github.bahuauddimitri.bercail.core.testing.FakeAppsSource
import io.github.bahuauddimitri.bercail.core.testing.FakeClock
import io.github.bahuauddimitri.bercail.core.testing.FakeMediaAppsSource
import io.github.bahuauddimitri.bercail.core.testing.FakeSettingsSource
import io.github.bahuauddimitri.bercail.core.testing.FakeWeatherSource
import io.github.bahuauddimitri.bercail.core.testing.FakeWorld
import io.github.bahuauddimitri.bercail.core.testing.Samples

/** Screen of the reference phone: 1080 × 2424 px at 420 dpi. */
const val PIXEL_9 = "w411dp-h923dp-420dpi"

/** One frame of a 60 Hz screen, in real time. */
private const val REAL_FRAME_MILLIS = 17L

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

/** The home screen fed by every fake source of this world. */
fun FakeWorld.homeViewModel(media: MediaSource = this.media) = HomeViewModel(
    clock, alarm, agenda, weather, messages, home,
    ListenSources(
        media,
        mediaApps,
        apps
    ),
    settings, access
)

/**
 * The home screen as the released app shows it right after it is installed: only the time is known. Nothing has
 * been allowed yet, and the sources whose wave has not come say nothing.
 */
fun unconnectedHomeViewModel(hour: Int = 9) = HomeViewModel(
    clock = FakeClock(Samples.day.atTime(hour, 0)),
    alarm = FakeAlarmSource(),
    agenda = FakeAgendaSource(),
    weather = FakeWeatherSource(),
    messages = Unconnected.messages,
    home = Unconnected.home,
    listen = ListenSources(Unconnected.media, FakeMediaAppsSource(), FakeAppsSource()),
    settings = FakeSettingsSource(),
    access = FakeAccess(granted = emptySet())
)

/**
 * The title of an appointment at the top of the home screen. The line of the day may write the same title beside
 * it: that one is not the top of the screen.
 */
fun SemanticsNodeInteractionsProvider.onHeaderTitle(title: String) =
    onNode(hasText(title) and !hasAnyAncestor(hasTestTag(TIMELINE_TAG)))
