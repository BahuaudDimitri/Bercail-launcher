package io.github.bahuauddimitri.bercail.core.domain.settings

import io.github.bahuauddimitri.bercail.core.domain.apps.DockIcon
import io.github.bahuauddimitri.bercail.core.domain.apps.MAX_DOCK_APPS
import io.github.bahuauddimitri.bercail.core.domain.messages.MAX_FAVORITE_PEOPLE
import io.github.bahuauddimitri.bercail.core.domain.weather.City
import kotlinx.coroutines.flow.Flow

/** What is behind the home screen when nothing is loaded in a media app. */
enum class IdleBackground { Wallpaper, Brume, Pond }

/** The settings of Bercail, with their defaults. */
data class Settings(
    val favoritePeople: List<String> = emptyList(),
    /** The apps of the dock, in the order they were touched. */
    val dockApps: List<String> = emptyList(),
    val drawerExpandedAtStart: Boolean = false,
    val idleBackground: IdleBackground = IdleBackground.Wallpaper,
    /** The city whose weather is shown, or nothing for the place where the phone is. */
    val weatherCity: City? = null,
    /** The media app shown first in the « Écouter » sheet; without a choice, Spotify if it is there. */
    val mainMediaApp: String? = null,
    /** The icon pack the dock draws its apps with, by its package; nothing for « Aucun », the dock's own glyphs. */
    val iconPack: String? = null,
    /** The icon chosen for some apps of the dock, by their id; the others keep « Icône du pack ». */
    val dockIcons: Map<String, DockIcon> = emptyMap(),
    /** Whether the screen saver listens to the PC; off until the user turns it on. */
    val companionEnabled: Boolean = false
) {
    /** The icon the app is drawn with in the dock: the one chosen, or « Icône du pack ». */
    fun dockIconOf(appId: String): DockIcon = dockIcons[appId] ?: DockIcon.FromPack

    /** Chooses the icon of an app of the dock; « Icône du pack », the default, is kept as no choice. */
    fun withDockIcon(appId: String, icon: DockIcon): Settings =
        copy(dockIcons = if (icon == DockIcon.FromPack) dockIcons - appId else dockIcons + (appId to icon))

    /**
     * Adds the app at the end of the dock, unless it is full, or takes it out if it is in. Apps no longer
     * [installed] leave the dock first: they keep no place.
     */
    fun withDockAppToggled(appId: String, installed: Collection<String>): Settings {
        val dock = dockApps.filter { it in installed }
        return when {
            appId in dock -> copy(dockApps = dock - appId)
            dock.size < MAX_DOCK_APPS -> copy(dockApps = dock + appId)
            else -> copy(dockApps = dock)
        }
    }

    /**
     * Puts an app of the dock at the place [to] (from 0), the others shifting to make room; a place beyond the dock
     * is its nearest end. An app not in the dock changes nothing. Apps no longer [installed] leave the dock first.
     */
    fun withDockAppMoved(appId: String, to: Int, installed: Collection<String>): Settings {
        val dock = dockApps.filter { it in installed }
        if (appId !in dock) return copy(dockApps = dock)
        val others = dock - appId
        val place = to.coerceIn(0, others.size)
        return copy(dockApps = others.take(place) + appId + others.drop(place))
    }

    /** Adds the conversation to the favorite people, unless they are already four, or removes it if it is one. */
    fun withFavoritePersonToggled(id: String): Settings = when {
        id in favoritePeople -> copy(favoritePeople = favoritePeople - id)
        favoritePeople.size < MAX_FAVORITE_PEOPLE -> copy(favoritePeople = favoritePeople + id)
        else -> this
    }
}

interface SettingsSource {
    val settings: Flow<Settings>

    /** Changes the settings and keeps them for the next time. */
    suspend fun update(transform: (Settings) -> Settings)
}
