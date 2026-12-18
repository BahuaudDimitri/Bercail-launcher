package io.github.bahuauddimitri.bercail.core.domain.companion

import io.github.bahuauddimitri.bercail.core.domain.access.SourceLine
import io.github.bahuauddimitri.bercail.core.domain.settings.SettingsSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** The phone on the desk: charging and lying on its side. Followed only while collected. */
interface DeskPosture {
    val lyingCharging: Flow<Boolean>
}

/** Android's screen timeout, which Bercail may only change once the user has let it. */
interface ScreenTimeout {
    val writable: Boolean
    var millis: Int

    /** The user's own delay while Bercail has shortened it, kept across restarts; nothing otherwise. */
    var saved: Int?
}

/** How soon the screen goes once the phone lies on its side on the home screen, charging. */
const val NAP_MILLIS = 15_000

/**
 * The delay given back when the one kept aside is no longer than the nap itself: a short delay left over from a
 * test by hand must not become the user's own, or the phone would go dark after 15 s everywhere.
 */
const val FALLBACK_MILLIS = 30 * 60_000

/**
 * The quick nap. While the home screen shows, with the companion on, charging and on its side, the screen goes
 * after [NAP_MILLIS], and Android starts the screen saver. The user's own delay comes back as soon as one of these
 * ends, the home screen being hidden included (the screen saver hides it). Kept aside, it survives a crash.
 */
class CompanionNap(
    private val settings: SettingsSource,
    private val posture: DeskPosture,
    private val timeout: ScreenTimeout
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    suspend fun whileHomeShown() {
        try {
            settings.settings.map { it.companionEnabled }
                .distinctUntilChanged()
                .flatMapLatest { enabled -> if (enabled) posture.lyingCharging else flowOf(false) }
                .distinctUntilChanged()
                .collect { lying -> if (lying) shorten() else restore() }
        } finally {
            restore()
        }
    }

    private fun shorten() {
        if (!timeout.writable) return
        if (timeout.saved == null) timeout.saved = usersOwn(timeout.millis)
        timeout.millis = NAP_MILLIS
    }

    private fun usersOwn(millis: Int): Int = if (millis > NAP_MILLIS) millis else FALLBACK_MILLIS

    private fun restore() {
        val saved = timeout.saved ?: return
        if (timeout.writable) timeout.millis = usersOwn(saved)
        timeout.saved = null
    }
}

/** The quick nap in the settings: Android lets an app change the screen timeout only on a page of its own. */
fun napSourceLine(allowed: Boolean): SourceLine = if (allowed) {
    SourceLine(NAP, "Sur l'accueil, en charge et sur le côté, l'écran de veille démarre après 15 s", touchable = false)
} else {
    SourceLine(
        NAP,
        "Toucher pour autoriser · Android range ce droit sous « Modifier les paramètres système »",
        touchable = true
    )
}

private const val NAP = "Veille rapide sur le côté"
