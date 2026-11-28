package io.github.bahuauddimitri.bercail.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcFigures
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcRowSwipe
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcSwipeBlock
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcText
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcTextColor
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcTextStyle
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcTimeline
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcTimelineEnd
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcTimelineMark
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcWeatherLine
import io.github.bahuauddimitri.bercail.core.domain.agenda.DayLine

/**
 * The top of the home screen: weather in one line, the next appointment, the one after. Touching it opens the day
 * ([onOpenDay] is given nothing: no appointment in particular), or, with nothing left to come today, the phone's
 * calendar app ([onOpenCalendar]). Sliding it to the right always opens the calendar app.
 */
@Composable
internal fun HomeHeader(
    state: HomeUiState,
    onOpenDay: (String?) -> Unit,
    onOpenCalendar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val calendar = state.glance.leadsToCalendar
    Column(
        modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = SIDE, top = TOP, end = TIMELINE_ROOM)
    ) {
        BcSwipeBlock(
            swipe = BcRowSwipe(OPEN_CALENDAR, onOpenCalendar),
            onClick = { if (calendar) onOpenCalendar() else onOpenDay(null) },
            onClickLabel = if (calendar) OPEN_CALENDAR else "Voir la journée",
            verticalArrangement = Arrangement.spacedBy(LINE_GAP)
        ) {
            state.weatherLine?.let {
                BcWeatherLine(
                    text = it,
                    weather = state.weather.look,
                    modifier = Modifier.padding(bottom = WEATHER_GAP),
                    night = state.dayPart.isDark
                )
            }
            BcText(
                state.glance.countdown,
                style = BcTextStyle.LabelStrong,
                color = BcTextColor.Muted,
                maxLines = 1,
                figures = BcFigures.Tabular
            )
            BcText(state.glance.title, style = BcTextStyle.AgendaTitle, maxLines = 1)
            state.glance.after?.let { BcText(it, style = BcTextStyle.Label, color = BcTextColor.Muted, maxLines = 1) }
        }
    }
}

/**
 * The day along the right edge, rising from the top edge of the screen (7 am under the status bar) to midnight
 * above the drawer, in the accent of the moment.
 * Towards the Listen screen, it retracts into the top edge. A touch opens the day; sliding a finger along it names
 * each appointment, and lifting it opens the one reached in the phone's calendar app.
 */
@Composable
internal fun VerticalTimeline(
    state: HomeUiState,
    onOpenDay: (String?) -> Unit,
    onOpenEvent: (String) -> Unit,
    onOpenAlarms: () -> Unit,
    modifier: Modifier = Modifier,
    titlesBelow: Dp = 0.dp
) {
    BcTimeline(
        now = state.dayLine.now,
        marks = state.dayLine.timelineMarks,
        // The line rises to the top edge; 7 am waits under the status bar, so that nothing of the day hides there.
        headroom = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + UNDER_STATUS_BAR,
        // Beside the top of the screen, where its own title stands, the line only writes the times.
        titlesBelow = titlesBelow,
        description = TIMELINE_DESCRIPTION,
        onOpenDay = { onOpenDay(it?.key) },
        onOpenMark = { mark -> mark.key?.let(onOpenEvent) },
        end = state.wakeUp.let { BcTimelineEnd(it.time, it.caption, it.spoken, it.set) },
        onOpenEnd = onOpenAlarms,
        modifier = modifier
            .fillMaxHeight()
            .padding(end = VERTICAL_EDGE, bottom = VERTICAL_BOTTOM)
            .width(VERTICAL_WIDTH)
            .testTag(TIMELINE_TAG)
    )
}

private val DayLine.timelineMarks
    get() = marks.map { BcTimelineMark(it.position, it.time, it.next, it.title, key = it.id, brief = it.brief) }

private const val TIMELINE_DESCRIPTION = "Ligne du temps de la journée"
private const val OPEN_CALENDAR = "Ouvrir l'agenda"
internal val SIDE = 22.dp
private val TOP = 18.dp

/** Room kept along the right edge for the line of the day and what it writes beside it. */
internal val TIMELINE_ROOM = 96.dp
private val LINE_GAP = 3.dp
private val WEATHER_GAP = 6.dp

/** Room between the status bar and 7 am: the ring of now, at 7 am, stays clear of the bar. */
private val UNDER_STATUS_BAR = 14.dp
private val VERTICAL_EDGE = 12.dp

/** The ring of the alarm, at the end of the line, stands at the height of the middle of the music pill. */
private val VERTICAL_BOTTOM = 36.dp
private val VERTICAL_WIDTH = 78.dp
