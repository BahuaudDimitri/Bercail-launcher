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
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcFace
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcFaceDoneFeel
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcFaceMood
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcFaceWork
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcText
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcTextColor
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcTextStyle
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcColors
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcMoment
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcMomentScope
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcSpacing
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcTheme
import io.github.bahuauddimitri.bercail.core.domain.companion.CompanionDoneFeel
import io.github.bahuauddimitri.bercail.core.domain.companion.CompanionLink
import io.github.bahuauddimitri.bercail.core.domain.companion.CompanionScreen
import io.github.bahuauddimitri.bercail.core.domain.companion.CompanionState
import io.github.bahuauddimitri.bercail.core.domain.companion.CompanionWork
import io.github.bahuauddimitri.bercail.core.domain.companion.DeskSide
import io.github.bahuauddimitri.bercail.core.domain.companion.screen
import io.github.bahuauddimitri.bercail.core.domain.time.DayPart
import java.time.LocalDateTime
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter

/**
 * The companion's screen saver. It stays upright whatever Android's automatic rotation, so that Android never turns
 * the screen when it starts or ends (two seconds of frozen screen on the Pixel): the accelerometer ([side]) tells on
 * which edge the phone lies, and the face is drawn turned a quarter towards it. The PC is listened to only while it
 * lies on a side, and only while the screen saver is started: leaving the composition, or the screen saver
 * stopping, closes the listening. The dots of the face fly in when it comes (1 s) and away when the phone is stood
 * up (0.5 s), at 20 frames per second. With the companion turned off in the settings ([enabled]), nothing listens and [onDisabled]
 * asks the screen saver to close. Each of the [minutes] shifts it a little, against burn-in, and gives it the accent
 * of the moment.
 */
@Composable
fun CompanionRoute(
    link: CompanionLink,
    enabled: Flow<Boolean>,
    side: Flow<DeskSide>,
    modifier: Modifier = Modifier,
    showListening: Boolean = false,
    minutes: Flow<LocalDateTime> = emptyFlow(),
    onDisabled: () -> Unit = {}
) {
    val facing by remember(side) { side }.collectAsStateWithLifecycle(DeskSide.Upright)
    // Started over the lock screen lying down, Android may keep the screen in landscape for a few seconds before it
    // gives the screen saver its portrait: the screen already turned, the face must not turn once more.
    val turnedByAndroid = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val lying = remember { MutableStateFlow(false) }
    LaunchedEffect(facing) { lying.value = facing.lying }
    // Stood up, the face fades out still turned the way it lay.
    var turn by remember { mutableStateOf(DeskSide.LeftEdge) }
    if (facing.lying && facing != turn) turn = facing
    val close by rememberUpdatedState(onDisabled)
    LaunchedEffect(enabled) { enabled.distinctUntilChanged().filter { !it }.collect { close() } }
    val wanted by remember(link, enabled) { link.screen(lying, enabled) }
        .collectAsStateWithLifecycle(CompanionScreen.Dark)
    val (shown, arrival) = arriving(wanted, instant = BcTheme.motion.reduced)
    val now by remember(minutes) { minutes }.collectAsStateWithLifecycle(null)
    val time = now
    val dayPart = time?.let { DayPart.at(it.toLocalTime()) } ?: DayPart.Afternoon
    val (stepX, stepY) = burnInStep(time?.let { it.hour * MINUTES_PER_HOUR + it.minute } ?: 0)
    BcMomentScope(dayPart.moment) {
        CompanionView(
            shown,
            modifier.lyingOn(if (turnedByAndroid) DeskSide.Upright else turn).offset(
                BURN_IN_STEP * stepX,
                BURN_IN_STEP * stepY
            ),
            showListening,
            arrival,
            dimmed = dayPart == DayPart.Night
        )
    }
}

/** Nothing is drawn on these: black, with at most the debug dot. */
private val CompanionScreen.blank: Boolean
    get() = this == CompanionScreen.Dark || this == CompanionScreen.Listening

/**
 * The screen to draw for the [wanted] one, and how far it has arrived. Something coming out of black arrives: its
 * dots fly in one by one, in [ARRIVE_FRAMES] frames. Going back to black, the last face leaves first, its dots flying
 * away, in [LEAVE_FRAMES] frames. From one face to another, nothing flies. [instant] when Android removes animations.
 */
@Composable
private fun arriving(wanted: CompanionScreen, instant: Boolean): Pair<CompanionScreen, () -> Float> {
    var shown by remember { mutableStateOf(wanted) }
    val arrival = remember { mutableFloatStateOf(if (wanted.blank) 0f else 1f) }
    LaunchedEffect(wanted, instant) {
        if (wanted.blank) {
            if (!shown.blank) arrival.stepTo(0f, LEAVE_FRAMES, instant)
            shown = wanted
        } else {
            shown = wanted
            arrival.stepTo(1f, ARRIVE_FRAMES, instant)
        }
    }
    return shown to { arrival.floatValue }
}

/** Steps to [target] at 20 frames per second, in [frames] frames from one end to the other. */
private suspend fun MutableFloatState.stepTo(target: Float, frames: Int, instant: Boolean) {
    if (instant) {
        floatValue = target
        return
    }
    val step = 1f / frames
    while (floatValue != target) {
        delay(FRAME_MILLIS)
        floatValue = if (floatValue < target) min(target, floatValue + step) else max(target, floatValue - step)
    }
}

/** 20 frames of 50 ms: the dots arrive in 1 s. */
private const val ARRIVE_FRAMES = 20

/** 10 frames: they leave in 0.5 s. */
private const val LEAVE_FRAMES = 10
private const val FRAME_MILLIS = 50L

/**
 * Draws the content turned a quarter so that it reads upright for someone facing the phone lying on [side]: the
 * content gets the screen's height as its width, and the other way round. Upright, nothing turns.
 */
internal fun Modifier.lyingOn(side: DeskSide): Modifier = layout { measurable, constraints ->
    if (side == DeskSide.Upright || !constraints.hasBoundedWidth || !constraints.hasBoundedHeight) {
        val placeable = measurable.measure(constraints)
        return@layout layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
    val turned = Constraints(
        minWidth = constraints.minHeight,
        maxWidth = constraints.maxHeight,
        minHeight = constraints.minWidth,
        maxHeight = constraints.maxWidth
    )
    val placeable = measurable.measure(turned)
    layout(constraints.maxWidth, constraints.maxHeight) {
        placeable.placeWithLayer(
            (constraints.maxWidth - placeable.width) / 2,
            (constraints.maxHeight - placeable.height) / 2
        ) { rotationZ = side.quarter }
    }
}

/** Left edge down, the top of the phone points left: the content turns a quarter clockwise to read upright. */
internal val DeskSide.quarter: Float
    get() = when (this) {
        DeskSide.LeftEdge -> QUARTER
        DeskSide.RightEdge -> -QUARTER
        DeskSide.Upright -> 0f
    }

private const val QUARTER = 90f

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
 * Pure black with nothing lit, the sleeping face, dimmed, while nothing goes on, or the face of the sessions alone,
 * without a word, as far as it has [arrival]: the one that waits for an answer, or else the most recent, with one
 * witness per session from two on. Only what asks for a gesture is written. With [showListening] (the debug
 * version), a faint dot in a corner tells that the PC may come, so that a black screen is not mute.
 */
@Composable
fun CompanionView(
    screen: CompanionScreen,
    modifier: Modifier = Modifier,
    showListening: Boolean = false,
    arrival: () -> Float = { 1f },
    dimmed: Boolean = false
) {
    Box(modifier.fillMaxSize().background(BcColors.screenSaver)) {
        Column(
            Modifier.fillMaxSize().padding(BcSpacing.l),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // One face for the sessions and for sleep, so that it goes on living from one to the other: it falls
            // asleep, curls into its sphere, and wakes from it.
            when (screen) {
                is CompanionScreen.Sessions, CompanionScreen.Asleep -> {
                    val sessions = screen as? CompanionScreen.Sessions
                    BcFace(
                        mood = when {
                            sessions == null -> BcFaceMood.Asleep
                            sessions.quiet -> BcFaceMood.Sleepy
                            else -> sessions.lead.state.mood
                        },
                        modifier = Modifier.fillMaxWidth().weight(FACE_WEIGHT),
                        waiting = sessions?.waiting ?: 0,
                        sessions = sessions?.all?.map { it.state.mood }.orEmpty(),
                        arrival = arrival,
                        work = sessions?.lead?.work?.faceWork,
                        subagents = sessions?.lead?.subagents ?: 0,
                        lead = sessions?.leadIndex ?: -1,
                        dimmed = dimmed,
                        doneFeel = sessions?.doneFeel?.faceDoneFeel ?: BcFaceDoneFeel.Sprint
                    )
                }

                is CompanionScreen.Lit -> Column(
                    Modifier.graphicsLayer { alpha = arrival() },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) { Words(screen.title, screen.detail) }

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

private val CompanionWork.faceWork: BcFaceWork
    get() = when (this) {
        CompanionWork.Read -> BcFaceWork.Read
        CompanionWork.Think -> BcFaceWork.Think
        CompanionWork.Code -> BcFaceWork.Code
    }

private val CompanionDoneFeel.faceDoneFeel: BcFaceDoneFeel
    get() = when (this) {
        CompanionDoneFeel.Quick -> BcFaceDoneFeel.Quick

        CompanionDoneFeel.Sprint -> BcFaceDoneFeel.Sprint

        CompanionDoneFeel.Relief -> BcFaceDoneFeel.Relief
    }

@Composable
private fun Words(title: String, detail: String) {
    BcText(title, style = BcTextStyle.Display, textAlign = TextAlign.Center)
    BcText(detail, style = BcTextStyle.Body, color = BcTextColor.Muted, textAlign = TextAlign.Center)
}
