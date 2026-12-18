package io.github.bahuauddimitri.bercail.core.domain.companion

import io.github.bahuauddimitri.bercail.core.domain.access.SourceLine

/**
 * The companion in the settings, once it is turned on: Bercail needs Bluetooth to hear the PC ([allowed]). It knows
 * the phone lies on its side by itself, Android's automatic rotation on or off.
 */
fun companionSourceLine(allowed: Boolean): SourceLine = when {
    !allowed -> SourceLine(
        COMPANION,
        "Toucher pour autoriser · Android range ce droit sous « Appareils à proximité »",
        touchable = true
    )

    else -> SourceLine(
        COMPANION,
        "Bercail écoute ton ordinateur pendant l'écran de veille, en charge et sur le côté",
        touchable = false
    )
}

private const val COMPANION = "Ordinateur en Bluetooth"
