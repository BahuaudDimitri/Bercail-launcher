package io.github.bahuauddimitri.bercail.core.domain.companion

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.scan

/** What the link with the PC hears: a line, or Android's answer that Bercail may not use Bluetooth. */
sealed interface LinkEvent {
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

/** What the screen saver shows: nothing (pixels off), or a word with a line under it. */
sealed interface CompanionScreen {
    data object Dark : CompanionScreen

    data class Lit(val title: String, val detail: String) : CompanionScreen
}

/**
 * The screen saver over time. It starts dark and only listens while the phone lies on its side ([sideways]); stood
 * up, the listening closes and the screen goes dark again. The last message of the PC decides the word.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun CompanionLink.screen(sideways: Flow<Boolean>): Flow<CompanionScreen> =
    sideways.distinctUntilChanged().flatMapLatest { lying ->
        if (lying) {
            listen().scan<LinkEvent, CompanionScreen>(
                CompanionScreen.Dark,
                ::after
            )
        } else {
            flowOf(CompanionScreen.Dark)
        }
    }.distinctUntilChanged()

/** The same, but only while the companion is turned on in the settings ([enabled]); off, the screen stays dark. */
fun CompanionLink.screen(sideways: Flow<Boolean>, enabled: Flow<Boolean>): Flow<CompanionScreen> =
    screen(combine(sideways, enabled, Boolean::and))

private fun after(shown: CompanionScreen, event: LinkEvent): CompanionScreen = when (event) {
    LinkEvent.NotAllowed -> NOT_ALLOWED
    is LinkEvent.Line -> companionMessageOf(event.text)?.let(::screenOf) ?: shown
}

private fun screenOf(message: CompanionMessage): CompanionScreen =
    message.state.word?.let { CompanionScreen.Lit(it, message.name) } ?: CompanionScreen.Dark

private val NOT_ALLOWED = CompanionScreen.Lit(
    "Bluetooth non autorisé",
    "Autorise « Appareils à proximité » pour Bercail dans les réglages d'Android"
)
