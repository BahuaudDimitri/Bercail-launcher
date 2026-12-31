package io.github.bahuauddimitri.bercail.core.domain.companion

import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.transformLatest

/**
 * What the link with the PC hears: its socket now open ([Listening]), a line, or Android's answer that Bercail may
 * not use Bluetooth.
 */
sealed interface LinkEvent {
    data object Listening : LinkEvent

    data class Line(val text: String) : LinkEvent

    data object NotAllowed : LinkEvent
}

/**
 * The Bluetooth link with the PC. The phone only listens, and only while [listen] is collected: the listening
 * opens when the collection starts and closes when it stops. The phone never sends anything back.
 */
interface CompanionLink {
    fun listen(): Flow<LinkEvent>
}

/**
 * What the screen saver shows: nothing (pixels off), the sleeping face while the PC has nothing going on ([Asleep]),
 * nothing while the PC may come after a long sleep ([Listening]), the open sessions of the PC, or a word with a line
 * under it, only for what asks for a gesture.
 */
sealed interface CompanionScreen {
    data object Dark : CompanionScreen

    data object Listening : CompanionScreen

    data object Asleep : CompanionScreen

    /**
     * The open sessions of the PC, as it sent them, the most recent first; never empty, never [CompanionState.Off].
     * The face shows the [lead]: the first that waits for an answer, or else the most recent (after a [Done] lead has
     * played once while another session is still active, [settledDone] lets the face settle back on that session).
     * [quiet]: the lead « works » but the PC has said nothing for [QUIET_MINUTES] minutes, so the face no longer
     * believes it.
     */
    data class Sessions(
        val all: List<CompanionMessage>,
        val quiet: Boolean = false,
        val settledDone: Boolean = false,
        val doneFeel: CompanionDoneFeel = CompanionDoneFeel.Sprint
    ) : CompanionScreen {
        val leadIndex: Int
            get() = all.indexOfFirst { it.state == CompanionState.Wait }.takeIf { it >= 0 }
                ?: if (settledDone) {
                    all.indexOfFirst { it.state == CompanionState.Work }.takeIf { it >= 0 }
                        ?: all.indexOfFirst { it.state == CompanionState.Fail }.takeIf { it >= 0 }
                        ?: 0
                } else {
                    0
                }

        val lead: CompanionMessage get() = all[leadIndex]

        /** How many sessions wait for an answer. */
        val waiting: Int get() = all.count { it.state == CompanionState.Wait }
    }

    data class Lit(val title: String, val detail: String) : CompanionScreen
}

/**
 * The screen saver over time. It starts dark and only listens while the phone lies on its side ([sideways]); stood
 * up, the listening closes and the screen goes dark again. The last line of the PC gives the sessions shown; a lead
 * that « works » without news for [QUIET_MINUTES] minutes turns [CompanionScreen.Sessions.quiet], since a working
 * session sends news often.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun CompanionLink.screen(sideways: Flow<Boolean>): Flow<CompanionScreen> =
    sideways.distinctUntilChanged().flatMapLatest { lying ->
        if (lying) {
            listenWithMemory().transformLatest<CompanionScreen, CompanionScreen> { shown ->
                when {
                    shown == CompanionScreen.Listening -> doze()

                    shown is CompanionScreen.Sessions && shown.all.all { it.state == CompanionState.Done } -> {
                        emit(shown)
                        delay(DONE_PLAY)
                        doze()
                    }

                    shown is CompanionScreen.Sessions && shown.lead.state == CompanionState.Done -> {
                        emit(shown)
                        delay(DONE_PLAY)
                        val settled = shown.copy(settledDone = true)
                        emit(settled)
                        if (settled.lead.state == CompanionState.Work) {
                            delay(QUIET_LIMIT)
                            emit(settled.copy(quiet = true))
                        }
                    }

                    shown is CompanionScreen.Sessions && shown.lead.state == CompanionState.Work -> {
                        emit(shown)
                        delay(QUIET_LIMIT)
                        emit(shown.copy(quiet = true))
                    }

                    else -> emit(shown)
                }
            }
        } else {
            flowOf(CompanionScreen.Dark)
        }
    }.distinctUntilChanged()

/** The same, but only while the companion is turned on in the settings ([enabled]); off, the screen stays dark. */
fun CompanionLink.screen(sideways: Flow<Boolean>, enabled: Flow<Boolean>): Flow<CompanionScreen> =
    screen(combine(sideways, enabled, Boolean::and))

/**
 * Nothing going on: the face sleeps until the next news, then, after [DOZE_MINUTES] minutes without any, the screen
 * goes black to spare the OLED screen. The listening goes on.
 */
private suspend fun FlowCollector<CompanionScreen>.doze() {
    emit(CompanionScreen.Asleep)
    delay(DOZE_LIMIT)
    emit(CompanionScreen.Listening)
}

/** Seconds that « a fini » plays once before the face falls asleep: the jump, then the check. */
const val DONE_SECONDS = 4

private val DONE_PLAY = DONE_SECONDS.seconds

/** Minutes of sleep without news after which the screen goes black. */
const val DOZE_MINUTES = 30

private val DOZE_LIMIT = DOZE_MINUTES.minutes

private fun CompanionLink.listenWithMemory(): Flow<CompanionScreen> = channelFlow {
    var shown: CompanionScreen = CompanionScreen.Dark
    val memory = SessionMemory(this)
    send(shown)
    listen().collect { event ->
        shown = when (event) {
            LinkEvent.Listening -> if (shown == CompanionScreen.Dark) CompanionScreen.Listening else shown

            LinkEvent.NotAllowed -> {
                memory.clear()
                NOT_ALLOWED
            }

            is LinkEvent.Line -> companionSessionsOf(event.text)?.let(memory::apply) ?: shown
        }
        send(shown)
    }
}

/** Minutes without news after which « works » is no longer believed. */
const val QUIET_MINUTES = 10

private val QUIET_LIMIT = QUIET_MINUTES.minutes

private val NOT_ALLOWED = CompanionScreen.Lit(
    "Bluetooth non autorisé",
    "Autorise « Appareils à proximité » pour Bercail dans les réglages d'Android"
)
