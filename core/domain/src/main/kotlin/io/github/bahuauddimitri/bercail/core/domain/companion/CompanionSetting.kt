package io.github.bahuauddimitri.bercail.core.domain.companion

import io.github.bahuauddimitri.bercail.core.domain.access.SourceLine

/**
 * The companion in the settings, once it is turned on: Bercail needs Bluetooth to hear the PC ([allowed]), and
 * Android's automatic rotation ([autoRotate]) to know that the phone lies on its side. Without it the screen saver
 * stays dark.
 */
fun companionSourceLine(allowed: Boolean, autoRotate: Boolean): SourceLine = when {
    !allowed -> SourceLine(
        COMPANION,
        "Toucher pour autoriser · Android range ce droit sous « Appareils à proximité »",
        touchable = true
    )

    !autoRotate -> SourceLine(
        COMPANION,
        "Active la rotation automatique d'Android : " +
            "sans elle, Bercail ne sait pas que le téléphone est sur le côté",
        touchable = false
    )

    else -> SourceLine(
        COMPANION,
        "Bercail écoute ton ordinateur pendant l'écran de veille, en charge et sur le côté",
        touchable = false
    )
}

private const val COMPANION = "Ordinateur en Bluetooth"
