package io.github.bahuauddimitri.bercail.feature.companion

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcFace
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcFaceMood
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcText
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcTextColor
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcTextStyle
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcColors
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcMoment
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcMomentScope
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcSpacing
import io.github.bahuauddimitri.bercail.core.domain.companion.CompanionLink
import io.github.bahuauddimitri.bercail.core.domain.companion.CompanionScreen
import io.github.bahuauddimitri.bercail.core.domain.companion.CompanionState
import io.github.bahuauddimitri.bercail.core.domain.companion.screen
import io.github.bahuauddimitri.bercail.core.domain.time.DayPart
import java.time.LocalDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter

/**
 * The companion's screen saver. The phone lies on its side when the screen is in landscape: it follows the phone
 * only with auto-rotate on, and costs no sensor. The PC is listened to only then, and only while the screen saver
 * is started: leaving the composition, or the screen saver stopping, closes the listening. With the companion
 * turned off in the settings ([enabled]), nothing listens and [onDisabled] asks the screen saver to close. Each of
 * the [minutes] shifts it a little, against burn-in, and gives it the accent of the moment.
 */
@Composable
fun CompanionRoute(
    link: CompanionLink,
    enabled: Flow<Boolean>,
    modifier: Modifier = Modifier,
    showListening: Boolean = false,
    minutes: Flow<LocalDateTime> = emptyFlow(),
    onDisabled: () -> Unit = {}
) {
    val sideways = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val lying = remember { MutableStateFlow(sideways) }
    LaunchedEffect(sideways) { lying.value = sideways }
    val close by rememberUpdatedState(onDisabled)
    LaunchedEffect(enabled) { enabled.distinctUntilChanged().filter { !it }.collect { close() } }
    val shown by remember(link, enabled) { link.screen(lying, enabled) }
        .collectAsStateWithLifecycle(CompanionScreen.Dark)
    val now by remember(minutes) { minutes }.collectAsStateWithLifecycle(null)
    val time = now
    val dayPart = time?.let { DayPart.at(it.toLocalTime()) } ?: DayPart.Afternoon
    val (stepX, stepY) = burnInStep(time?.let { it.hour * MINUTES_PER_HOUR + it.minute } ?: 0)
    BcMomentScope(dayPart.moment) {
        CompanionView(
            shown,
            modifier.offset(BURN_IN_STEP * stepX, BURN_IN_STEP * stepY),
            showListening
        )
    }
}

/**
 * Where the screen saver stands at [minute] (of the day), in steps from the middle: one step further each minute,
 * around the middle, back to it every nine minutes. So no dot of the OLED screen stays lit for hours.
 */
internal fun burnInStep(minute: Int): Pair<Int, Int> = BURN_IN_PATH[minute.mod(BURN_IN_PATH.size)]

private val BURN_IN_PATH = listOf(0 to 0, 1 to 0, 1 to 1, 0 to 1, -1 to 1, -1 to 0, -1 to -1, 0 to -1, 1 to -1)

/** One step of the shift: less than the gap between two dots of the face. */
private val BURN_IN_STEP = BcSpacing.xxs

private const val MINUTES_PER_HOUR = 60

/** The accent follows the moment of the day, as on the home screen: peach, blue-green, lavender. */
internal val DayPart.moment: BcMoment
    get() = when (this) {
        DayPart.Morning -> BcMoment.Morning
        DayPart.Afternoon -> BcMoment.Day
        DayPart.Evening, DayPart.Night -> BcMoment.Evening
    }

/** Tag of the dot that tells, in the debug version only, that the Bluetooth socket is open. */
const val LISTENING_TAG = "companion-listening"

/**
 * Pure black with nothing lit, or the face of the sessions alone, without a word: the one that waits for an answer,
 * or else the most recent, with one witness per session from two on. Only what asks for a gesture is written. With
 * [showListening] (the debug version), a faint dot in a corner tells that the PC may come, so that a black screen is
 * not mute.
 */
@Composable
fun CompanionView(screen: CompanionScreen, modifier: Modifier = Modifier, showListening: Boolean = false) {
    Box(modifier.fillMaxSize().background(BcColors.screenSaver)) {
        Column(
            Modifier.fillMaxSize().padding(BcSpacing.l),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            when (screen) {
                is CompanionScreen.Sessions -> BcFace(
                    mood = if (screen.quiet) BcFaceMood.Sleepy else screen.lead.state.mood,
                    modifier = Modifier.fillMaxWidth().weight(FACE_WEIGHT),
                    waiting = screen.waiting,
                    sessions = screen.all.map { it.state.mood }
                )

                is CompanionScreen.Lit -> Words(screen.title, screen.detail)

                CompanionScreen.Dark, CompanionScreen.Listening -> Unit
            }
        }
        if (showListening && screen != CompanionScreen.Dark) {
            Box(
                Modifier.align(Alignment.TopStart)
                    .padding(BcSpacing.l)
                    .size(BcSpacing.xs)
                    .background(BcColors.textFaint, CircleShape)
                    .testTag(LISTENING_TAG)
            )
        }
    }
}

/** The face takes the whole height. */
private const val FACE_WEIGHT = 1f

private val CompanionState.mood: BcFaceMood
    get() = when (this) {
        CompanionState.Wait -> BcFaceMood.Waiting
        CompanionState.Done -> BcFaceMood.Done
        CompanionState.Fail -> BcFaceMood.Failed
        CompanionState.Work, CompanionState.Off -> BcFaceMood.Busy
    }

@Composable
private fun Words(title: String, detail: String) {
    BcText(title, style = BcTextStyle.Display, textAlign = TextAlign.Center)
    BcText(detail, style = BcTextStyle.Body, color = BcTextColor.Muted, textAlign = TextAlign.Center)
}
