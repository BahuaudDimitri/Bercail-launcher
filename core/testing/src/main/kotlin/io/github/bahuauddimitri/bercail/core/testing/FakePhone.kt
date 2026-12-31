package io.github.bahuauddimitri.bercail.core.testing

import io.github.bahuauddimitri.bercail.core.domain.Picture
import io.github.bahuauddimitri.bercail.core.domain.SourceBounds
import io.github.bahuauddimitri.bercail.core.domain.apps.App
import io.github.bahuauddimitri.bercail.core.domain.apps.AppShortcut
import io.github.bahuauddimitri.bercail.core.domain.apps.AppsSource
import io.github.bahuauddimitri.bercail.core.domain.apps.IconPack
import io.github.bahuauddimitri.bercail.core.domain.apps.PackCatalog
import io.github.bahuauddimitri.bercail.core.domain.apps.PackIcon
import io.github.bahuauddimitri.bercail.core.domain.apps.Phone
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** The apps of a phone the tests fill by hand. It remembers which apps were opened; no icon unless painted. */
@Suppress("TooManyFunctions") // One override per question of the source, and the tests' helpers to fill it.
class FakeAppsSource(apps: List<App> = emptyList()) : AppsSource {
    override val apps = MutableStateFlow(apps)

    /** The ids of the apps opened so far, in order. */
    val opened = mutableListOf<String>()

    /** Where each app opened so far came from, in order: the place of what was touched, or nothing. */
    val openedFrom = mutableListOf<SourceBounds?>()

    /** The apps whose icon was asked for so far, in order. */
    val iconRequests = mutableListOf<String>()
    private val icons = mutableMapOf<String, Picture>()

    override suspend fun icon(appId: String): Picture? {
        iconRequests += appId
        return icons[appId]
    }

    /** Gives an app a plain square icon of one color (ARGB). */
    fun paintIcon(appId: String, color: Int, size: Int = 4) {
        icons[appId] = Picture(size, size, IntArray(size * size) { color })
    }

    /** The apps whose glyph was asked for so far, in order. */
    val glyphRequests = mutableListOf<String>()
    private val glyphs = mutableMapOf<String, Picture>()

    /** The icon packs installed; none unless the tests install some. */
    override val iconPacks = MutableStateFlow<List<IconPack>>(emptyList())

    /** The packs the glyphs were asked with so far, in order: nothing for the app's own glyph. */
    val glyphPacks = mutableListOf<String?>()

    /** The drawings chosen for the glyphs asked so far, in order: nothing when none was. */
    val glyphDrawings = mutableListOf<PackIcon?>()

    /**
     * The [drawing] chosen for the app while its pack is installed and paints it ([packIcons]); otherwise the glyph
     * the installed [iconPack] paints for the app ([paintGlyph]), or else its own.
     */
    override suspend fun glyph(appId: String, iconPack: String?, drawing: PackIcon?): Picture? {
        glyphRequests += appId
        glyphPacks += iconPack
        glyphDrawings += drawing
        val chosen = drawing?.takeIf { icon -> iconPacks.value.any { it.id == icon.pack } }?.let(packIcons::get)
        val installed = iconPacks.value.any { it.id == iconPack }
        return chosen ?: glyphs["$iconPack$PACK_SEPARATOR$appId"]?.takeIf { installed } ?: glyphs[appId]
    }

    /** What each pack holds, by its package, as the tests give it; an empty catalog for the others. */
    val catalogs = mutableMapOf<String, PackCatalog>()

    /** The packs whose catalog was read so far, in order. */
    val catalogRequests = mutableListOf<String>()

    override suspend fun iconCatalog(pack: IconPack): PackCatalog {
        catalogRequests += pack.id
        return catalogs[pack.id] ?: PackCatalog(pack, emptyList(), emptyMap())
    }

    /** The glyph of each drawing of a pack, as the tests paint it; none for the others. */
    val packIcons = mutableMapOf<PackIcon, Picture>()

    /** The drawings whose glyph was asked so far, in order. */
    val packIconRequests = mutableListOf<PackIcon>()

    /** The glyph painted for the drawing while its pack is installed. */
    override suspend fun packIconGlyph(icon: PackIcon): Picture? {
        packIconRequests += icon
        return packIcons[icon]?.takeIf { iconPacks.value.any { it.id == icon.pack } }
    }

    /**
     * Gives an app a glyph: a white square filling the picture or, [framed] as a real icon is, filling only its
     * middle third. With an [iconPack], the glyph that pack draws for it, a white disc to tell them apart.
     */
    fun paintGlyph(appId: String, size: Int = 4, framed: Boolean = false, iconPack: String? = null) {
        val edge = if (framed) size / FRAME_PARTS else 0
        fun inside(at: Int) = at >= edge && at < size - edge
        fun inDisc(x: Int, y: Int): Boolean {
            val middle = (size - 1) / 2f
            val radius = (size - 2 * edge) / 2f
            return (x - middle) * (x - middle) + (y - middle) * (y - middle) <= radius * radius
        }
        fun painted(x: Int, y: Int) = inside(x) && inside(y) && (iconPack == null || inDisc(x, y))
        val pixels = IntArray(size * size) { if (painted(it % size, it / size)) OPAQUE_WHITE else CLEAR }
        val key = if (iconPack == null) appId else "$iconPack$PACK_SEPARATOR$appId"
        glyphs[key] = Picture(size, size, pixels)
    }

    override fun open(appId: String, from: SourceBounds?) {
        opened += appId
        openedFrom += from
    }

    /** The shortcuts each app offers, as given by the tests; none unless given. */
    val offeredShortcuts = mutableMapOf<String, List<AppShortcut>>()

    /** The apps whose shortcuts were read so far, in order. */
    val shortcutRequests = mutableListOf<String>()

    /** The shortcuts opened so far, in order. */
    val openedShortcuts = mutableListOf<AppShortcut>()

    /** Where each shortcut opened so far came from, in order: the place of the touched row, or nothing. */
    val openedShortcutsFrom = mutableListOf<SourceBounds?>()

    override suspend fun shortcuts(appId: String): List<AppShortcut> {
        shortcutRequests += appId
        return offeredShortcuts[appId].orEmpty()
    }

    /** A shortcut has the glyph painted under its id ([paintGlyph]). */
    override suspend fun shortcutGlyph(shortcut: AppShortcut): Picture? = glyphs[shortcut.id]

    override fun openShortcut(shortcut: AppShortcut, from: SourceBounds?) {
        openedShortcuts += shortcut
        openedShortcutsFrom += from
    }

    fun install(app: App) = apps.update { it + app }

    fun uninstall(appId: String) = apps.update { all -> all.filterNot { it.id == appId } }
}

private const val OPAQUE_WHITE = -0x1
private const val CLEAR = 0

/** Glyphs painted by an icon pack are kept under the pack, then the app. */
private const val PACK_SEPARATOR = "|"

/** A framed glyph leaves a third of its width clear on each side. */
private const val FRAME_PARTS = 3

/** A phone that only remembers where it was sent. */
class FakePhone : Phone {
    /** Where the phone was sent so far, in order: "web: chat", "store: chat", "settings", "app settings"… */
    val visits = mutableListOf<String>()

    override fun searchWeb(query: String) {
        visits += "web: $query"
    }

    override fun searchStore(query: String) {
        visits += "store: $query"
    }

    override fun openSettings() {
        visits += "settings"
    }

    override fun openHomeScreenSettings() {
        visits += "home screen settings"
    }

    override fun openAppSettings() {
        visits += "app settings"
    }

    override fun openScreenSaverSettings() {
        visits += "screen saver settings"
    }
}
