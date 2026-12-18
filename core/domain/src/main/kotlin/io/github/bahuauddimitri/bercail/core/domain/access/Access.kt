package io.github.bahuauddimitri.bercail.core.domain.access

import kotlinx.coroutines.flow.Flow

/**
 * What Bercail reads on the phone only once the user has agreed, on the screen Android shows for it.
 * [Notifications] is what Android calls "notification access": the only way to know what the media apps play.
 * [Messages] is the right Beeper gives to read the conversations it keeps, and to answer in them.
 * [Bluetooth] is what Android calls "nearby devices": the companion needs it to hear the PC.
 * [SystemSettings] is "modify system settings", given on a page of its own: the quick nap changes the screen timeout.
 */
enum class Access { Calendar, Location, Notifications, Messages, Bluetooth, SystemSettings }

interface AccessSource {
    /** What the user has agreed to so far. It changes when they agree, or change their mind in Android's settings. */
    val granted: Flow<Set<Access>>
}

/** One source in the settings: what it is, where it stands, and whether a touch does something. */
data class SourceLine(val title: String, val detail: String, val touchable: Boolean)

fun agendaSourceLine(allowed: Boolean): SourceLine = if (allowed) {
    SourceLine(AGENDA, "Bercail lit tes rendez-vous, sans rien y changer", touchable = false)
} else {
    SourceLine(AGENDA, "Toucher pour autoriser Bercail à lire tes rendez-vous", touchable = true)
}

private const val AGENDA = "Agenda du téléphone"

/**
 * The weather in the settings: the forecasts are those of [city] when one was chosen, of the place where the
 * phone is otherwise. The line always leads to the choice of the place.
 */
fun weatherSourceLine(allowed: Boolean, city: String? = null): SourceLine {
    val place = city ?: "Ta position approximative".takeIf { allowed }
    val detail = place?.let { "$it · Open-Meteo, une fois par heure au plus" }
    return SourceLine(
        WEATHER,
        detail ?: "Toucher pour choisir : ta position approximative ou une ville",
        touchable = true
    )
}

private const val WEATHER = "Lieu des prévisions"

/**
 * What plays in the media apps: Android only tells it to an app that has its "notification access". The same
 * access tells Bercail that a messaging app just showed a notification, which is how it knows a message arrived.
 */
fun mediaSourceLine(allowed: Boolean): SourceLine = if (allowed) {
    SourceLine(
        MEDIA,
        "Bercail voit ce qui joue et sait qu'un message arrive, sans lire aucune notification",
        touchable = false
    )
} else {
    SourceLine(
        MEDIA,
        "Toucher pour autoriser · Android range ce droit sous « Accès aux notifications »",
        touchable = true
    )
}

private const val MEDIA = "Musique en cours"

/**
 * The conversations: Beeper keeps them, and lets another app read them and answer once the user has agreed. Beeper
 * does not tell when a message arrives: Bercail only knows at once when it is [toldOfArrivals], which takes the
 * "notification access" too.
 */
fun messagesSourceLine(allowed: Boolean, toldOfArrivals: Boolean = true): SourceLine = if (allowed) {
    val detail = if (toldOfArrivals) {
        "Bercail lit tes conversations dans Beeper, sur le téléphone seulement"
    } else {
        "Relié · pour voir un message dès qu'il arrive, autorise aussi « $MEDIA », plus haut"
    }
    SourceLine(MESSAGES, detail, touchable = false)
} else {
    SourceLine(MESSAGES, "Toucher pour autoriser Bercail à lire tes conversations et à y répondre", touchable = true)
}

private const val MESSAGES = "Messages de Beeper"
