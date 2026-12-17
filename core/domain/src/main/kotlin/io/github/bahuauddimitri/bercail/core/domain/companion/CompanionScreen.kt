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
 * What the screen saver shows: nothing (pixels off), nothing while the PC may come ([Listening]), a session of the
 * PC and what it does, or a word with a line under it.
 */
sealed interface CompanionScreen {
    data object Dark : CompanionScreen

    data object Listening : CompanionScreen

    /** A session on the PC, in the folder [name]. Never [CompanionState.Off], which is dark. */
    data class Session(val state: CompanionState, val name: String) : CompanionScreen {
        val word: String get() = state.word.orEmpty()
    }

    data class Lit(val title: String, val detail: String) : CompanionScreen
}

/**
 * The screen saver over time. It starts dark and only listens while the phone lies on its side ([sideways]); stood
 * up, the listening closes and the screen goes dark again. The last message of the PC decides the word; a PC that
 * « works » without news for [QUIET_MINUTES] minutes gives a « ? », since a working session sends news often.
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
                if (shown is CompanionScreen.Session && shown.state == CompanionState.Work) {
                    delay(QUIET_LIMIT)
                    emit(CompanionScreen.Lit("?", "${shown.name} · sans nouvelles depuis $QUIET_MINUTES min"))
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
    is LinkEvent.Line -> companionMessageOf(event.text)?.let(::screenOf) ?: shown
}

/** A line came, so the link listens: « off » goes back to listening in the dark. */
private fun screenOf(message: CompanionMessage): CompanionScreen = when (message.state) {
    CompanionState.Off -> CompanionScreen.Listening
    else -> CompanionScreen.Session(message.state, message.name)
}

/** Minutes without news after which « works » is no longer believed. */
const val QUIET_MINUTES = 10

private val QUIET_LIMIT = QUIET_MINUTES.minutes

private val NOT_ALLOWED = CompanionScreen.Lit(
    "Bluetooth non autorisé",
    "Autorise « Appareils à proximité » pour Bercail dans les réglages d'Android"
)
