package io.github.bahuauddimitri.bercail.core.domain.companion

import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.scan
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
 * What the screen saver shows: nothing (pixels off), nothing while the PC may come ([Listening]), the open sessions
 * of the PC, or a word with a line under it, only for what asks for a gesture.
 */
sealed interface CompanionScreen {
    data object Dark : CompanionScreen

    data object Listening : CompanionScreen

    /**
     * The open sessions of the PC, as it sent them, the most recent first; never empty, never [CompanionState.Off].
     * The face shows the [lead]: the first that waits for an answer, or else the most recent. [quiet]: the lead
     * « works » but the PC has said nothing for [QUIET_MINUTES] minutes, so the face no longer believes it.
     */
    data class Sessions(val all: List<CompanionMessage>, val quiet: Boolean = false) : CompanionScreen {
        val lead: CompanionMessage get() = all.firstOrNull { it.state == CompanionState.Wait } ?: all.first()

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
            listen().scan<LinkEvent, CompanionScreen>(
                CompanionScreen.Dark,
                ::after
            ).transformLatest<CompanionScreen, CompanionScreen> { shown ->
                emit(shown)
                if (shown is CompanionScreen.Sessions && shown.lead.state == CompanionState.Work) {
                    delay(QUIET_LIMIT)
                    emit(shown.copy(quiet = true))
                }
            }
        } else {
            flowOf(CompanionScreen.Dark)
        }
    }.distinctUntilChanged()

/** The same, but only while the companion is turned on in the settings ([enabled]); off, the screen stays dark. */
fun CompanionLink.screen(sideways: Flow<Boolean>, enabled: Flow<Boolean>): Flow<CompanionScreen> =
    screen(combine(sideways, enabled, Boolean::and))

private fun after(shown: CompanionScreen, event: LinkEvent): CompanionScreen = when (event) {
    LinkEvent.Listening -> if (shown == CompanionScreen.Dark) CompanionScreen.Listening else shown
    LinkEvent.NotAllowed -> NOT_ALLOWED
    is LinkEvent.Line -> companionSessionsOf(event.text)?.let(::screenOf) ?: shown
}

/** A line came, so the link listens: no open session goes back to listening in the dark. */
private fun screenOf(sessions: List<CompanionMessage>): CompanionScreen =
    if (sessions.isEmpty()) CompanionScreen.Listening else CompanionScreen.Sessions(sessions)

/** Minutes without news after which « works » is no longer believed. */
const val QUIET_MINUTES = 10

private val QUIET_LIMIT = QUIET_MINUTES.minutes

private val NOT_ALLOWED = CompanionScreen.Lit(
    "Bluetooth non autorisé",
    "Autorise « Appareils à proximité » pour Bercail dans les réglages d'Android"
)
