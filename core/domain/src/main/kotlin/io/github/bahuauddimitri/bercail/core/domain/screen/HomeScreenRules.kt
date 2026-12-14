package io.github.bahuauddimitri.bercail.core.domain.screen

import io.github.bahuauddimitri.bercail.core.domain.media.CoverColors
import io.github.bahuauddimitri.bercail.core.domain.media.MediaState
import io.github.bahuauddimitri.bercail.core.domain.settings.IdleBackground

/** The two screens of the home: Accueil, and Écoute while a content is loaded. */
enum class HomePage {
    Home,
    Listen;

    /** The page really shown when this one is wanted: Écoute only exists while something is paused or playing. */
    fun allowedWith(media: MediaState): HomePage = if (media.isLoaded) this else Home
}

/** What is behind the home screen. */
sealed interface HomeBackground {
    /** The user's own wallpaper, drawn by the system. */
    data object Wallpaper : HomeBackground

    /** Brume, in the colors of the [cover], or in the colors of the moment without one. */
    data class Brume(val cover: CoverColors?) : HomeBackground

    /** The calm top-down pond with the duck and frog companions adapting to the weather. */
    data object Pond : HomeBackground
}

/**
 * Brume while a content is loaded; otherwise the user's wallpaper, Brume of the moment, or the companions' pond if the
 * setting asks for it.
 */
fun backgroundFor(media: MediaState, idle: IdleBackground): HomeBackground = when {
    media is MediaState.Loaded -> HomeBackground.Brume(media.content.colors)
    idle == IdleBackground.Brume -> HomeBackground.Brume(cover = null)
    idle == IdleBackground.Pond -> HomeBackground.Pond
    else -> HomeBackground.Wallpaper
}
