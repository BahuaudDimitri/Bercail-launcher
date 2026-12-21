package io.github.bahuauddimitri.bercail.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.bahuauddimitri.bercail.core.domain.access.Access
import io.github.bahuauddimitri.bercail.core.domain.access.AccessSource
import io.github.bahuauddimitri.bercail.core.domain.agenda.AgendaEvent
import io.github.bahuauddimitri.bercail.core.domain.agenda.AgendaSource
import io.github.bahuauddimitri.bercail.core.domain.agenda.DayLine
import io.github.bahuauddimitri.bercail.core.domain.agenda.DayRow
import io.github.bahuauddimitri.bercail.core.domain.agenda.Glance
import io.github.bahuauddimitri.bercail.core.domain.agenda.closedGlance
import io.github.bahuauddimitri.bercail.core.domain.agenda.dayLineAt
import io.github.bahuauddimitri.bercail.core.domain.agenda.dayRowsAt
import io.github.bahuauddimitri.bercail.core.domain.agenda.glanceAt
import io.github.bahuauddimitri.bercail.core.domain.agenda.inWords
import io.github.bahuauddimitri.bercail.core.domain.apps.App
import io.github.bahuauddimitri.bercail.core.domain.apps.DockIcon
import io.github.bahuauddimitri.bercail.core.domain.apps.dockOf
import io.github.bahuauddimitri.bercail.core.domain.home.HomeControl
import io.github.bahuauddimitri.bercail.core.domain.home.HomeSource
import io.github.bahuauddimitri.bercail.core.domain.home.homeSummary
import io.github.bahuauddimitri.bercail.core.domain.media.LastHeard
import io.github.bahuauddimitri.bercail.core.domain.media.MediaAppRow
import io.github.bahuauddimitri.bercail.core.domain.media.MediaContent
import io.github.bahuauddimitri.bercail.core.domain.media.MediaState
import io.github.bahuauddimitri.bercail.core.domain.media.mediaAppRows
import io.github.bahuauddimitri.bercail.core.domain.messages.Conversation
import io.github.bahuauddimitri.bercail.core.domain.messages.MessagesSource
import io.github.bahuauddimitri.bercail.core.domain.messages.MessagesSummary
import io.github.bahuauddimitri.bercail.core.domain.messages.favoritesAmong
import io.github.bahuauddimitri.bercail.core.domain.messages.messagesSummary
import io.github.bahuauddimitri.bercail.core.domain.messages.unreadOutsideFavorites
import io.github.bahuauddimitri.bercail.core.domain.screen.HomeBackground
import io.github.bahuauddimitri.bercail.core.domain.screen.HomePage
import io.github.bahuauddimitri.bercail.core.domain.screen.POND_SPOT_COUNT
import io.github.bahuauddimitri.bercail.core.domain.screen.PondGround
import io.github.bahuauddimitri.bercail.core.domain.screen.PondSpot
import io.github.bahuauddimitri.bercail.core.domain.screen.backgroundFor
import io.github.bahuauddimitri.bercail.core.domain.screen.nextPondSpot
import io.github.bahuauddimitri.bercail.core.domain.screen.pondDaySeed
import io.github.bahuauddimitri.bercail.core.domain.screen.pondGroundFor
import io.github.bahuauddimitri.bercail.core.domain.screen.pondSeasonFor
import io.github.bahuauddimitri.bercail.core.domain.settings.Settings
import io.github.bahuauddimitri.bercail.core.domain.settings.SettingsSource
import io.github.bahuauddimitri.bercail.core.domain.time.AlarmSource
import io.github.bahuauddimitri.bercail.core.domain.time.Clock
import io.github.bahuauddimitri.bercail.core.domain.time.DayPart
import io.github.bahuauddimitri.bercail.core.domain.time.WakeUp
import io.github.bahuauddimitri.bercail.core.domain.time.wakeUpAt
import io.github.bahuauddimitri.bercail.core.domain.weather.Forecast
import io.github.bahuauddimitri.bercail.core.domain.weather.WeatherCondition
import io.github.bahuauddimitri.bercail.core.domain.weather.WeatherSource
import io.github.bahuauddimitri.bercail.core.domain.weather.weatherAt
import java.time.LocalDateTime
import kotlin.random.Random
import kotlin.time.Duration
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
/** Everything the home screen shows. Texts are already written by the domain rules. */
data class HomeUiState(
    val glance: Glance = Glance("", "", after = null),
    val weatherLine: String? = null,
    val weather: WeatherCondition = WeatherCondition.Clear,
    val dayPart: DayPart = DayPart.Morning,
    val dayLine: DayLine = DayLine(now = 0f, marks = emptyList()),
    /** The alarm at the end of the line of the day, or « Aucun réveil »: either way it opens the alarms. */
    val wakeUp: WakeUp = WakeUp.None,
    /** False until the user lets Bercail read the calendar: the screen then offers to link it. */
    val agendaAllowed: Boolean = true,
    /**
     * The « Aujourd'hui » sheet: whether it is open, the date under its title, the appointments of the day, and the
     * one it opens on (the one the search or the line pointed at), which it only scrolls to.
     */
    val dayOpen: Boolean = false,
    val dayDate: String = "",
    val dayRows: List<DayRow> = emptyList(),
    val dayFocus: String? = null,
    val messages: MessagesSummary = MessagesSummary(unread = 0, senders = emptyList()),

    /** False until the user lets Bercail read Beeper: the drawer then offers to link it. */
    val messagesAllowed: Boolean = true,
    val favorites: List<Conversation> = emptyList(),
    val otherUnread: Int = 0,
    val controls: List<HomeControl> = emptyList(),

    /** The apps of the dock, in the band above the search bar: five at most, in the order chosen. */
    val dock: List<App> = emptyList(),

    /** The icon pack the dock draws its apps with, by its package; nothing for their own glyphs. */
    val dockIconPack: String? = null,

    /** The icon chosen for some apps of the dock, by their id; the others keep « Icône du pack ». */
    val dockIcons: Map<String, DockIcon> = emptyMap(),

    /** The shortcuts of an app of the dock, open above its icon after a long press. */
    val dockMenu: DockMenu? = null,
    val homeSummary: String = "",
    val media: MediaState = MediaState.None,
    /** False until the user lets Bercail see what the media apps play: the « Écouter » sheet offers to allow it. */
    val mediaAllowed: Boolean = true,
    /** The « Écouter » sheet, where the music pill leads while nothing is loaded. */
    val listenOpen: Boolean = false,

    /** The lines of the « Écouter » sheet while it is open: the main media app first. */
    val mediaApps: List<MediaAppRow> = emptyList(),

    /** The conversation sheet, or nothing while it is closed. */
    val talk: TalkUiState? = null,
    val page: HomePage = HomePage.Home,
    val drawerExpanded: Boolean = false,
    val background: HomeBackground = HomeBackground.Wallpaper,
    val pondSpot: PondSpot = PondSpot(0),
    val pondGround: PondGround = PondGround.SummerPond,
    val pondDaySeed: Int = 1,
    /** False until the sources have been read once: nothing is drawn before. */
    val loaded: Boolean = false
)

/**
 * Turns what the sources say into what the home screen shows. Nothing is listened to while the screen is hidden:
 * the sources are only collected while someone collects [state].
 */
class HomeViewModel private constructor(
    clock: Clock,
    private val alarm: AlarmSource,
    private val agenda: AgendaSource,
    weather: WeatherSource,
    messages: MessagesSource,
    private val home: HomeSource,
    settings: SettingsSource,
    access: AccessSource,
    private val listen: ListenSources,
    private val remote: HomeRemote,
    private val talk: HomeTalk,
    private val dock: HomeDock
) : ViewModel(),
    HomeActions,
    ListenActions by remote,
    TalkActions by talk,
    DockActions by dock {
    constructor(
        clock: Clock,
        alarm: AlarmSource,
        agenda: AgendaSource,
        weather: WeatherSource,
        messages: MessagesSource,
        home: HomeSource,
        listen: ListenSources,
        settings: SettingsSource,
        access: AccessSource
    ) : this(
        clock, alarm, agenda, weather, messages, home, settings, access, listen,
        HomeRemote(
            listen
        ),
        HomeTalk(messages, clock),
        HomeDock(listen.apps)
    )

    init {
        addCloseable(remote)
        addCloseable(talk)
        addCloseable(dock)
    }

    private val wantedPage = MutableStateFlow(HomePage.Home)

    /** What the user did with the drawer; until then, the setting decides. */
    private val drawerChoice = MutableStateFlow<Boolean?>(null)
    private val daySheet = MutableStateFlow(DaySheet())
    private val pondSpot = MutableStateFlow(PondSpot(0))

    /** The day as it was last shown: what a touch on the sheet refers to. */
    private var shown: Day? = null

    @OptIn(ExperimentalCoroutinesApi::class)
    private val day: Flow<Day> = combine(
        clock.minutes,
        clock.minutes.map { it.toLocalDate() }.distinctUntilChanged().flatMapLatest(agenda::eventsOn),
        weather.forecast,
        access.granted,
        alarm.next
    ) { now, events, forecast, granted, next ->
        // Without the user's agreement, nothing of the calendar is shown, whatever the source says.
        // The alarm needs no agreement: it shows as soon as there is one.
        val allowed = Access.Calendar in granted
        Day(now, if (allowed) events else emptyList(), forecast, allowed, next)
    }.onEach { shown = it }

    /** The band and its sheet: the conversations, the house, the settings, and the installed apps for the dock. */
    private val drawer: Flow<Drawer> = combine(
        messages.conversations,
        home.controls,
        settings.settings,
        access.granted,
        listen.apps.apps
    ) { conversations, controls, current, granted, installed ->
        // Without the user's agreement, nothing of the conversations is shown, whatever the source says.
        val allowed = Access.Messages in granted
        val conversationsShown = if (allowed) conversations else emptyList()
        Drawer(conversationsShown, controls, current, allowed, dockOf(installed, current.dockApps))
    }.onEach { talk.people.value = it.conversations }

    /**
     * What plays, once the user has agreed to let Bercail see it. When the content goes away, the Listen page goes
     * with it, and does not come back by itself; when a content comes, or starts playing, the « Écouter » sheet has
     * done its job. Opened by a long press on the pill over what plays, it stays while the track changes or pauses.
     */
    private val listening: Flow<Listening> = combine(listen.media.state, access.granted) { playing, granted ->
        val allowed = Access.Notifications in granted
        Listening(if (allowed) playing else MediaState.None, allowed)
    }.onEach {
        val before = remote.shown
        remote.shown = it.media
        if (startsPlaying(before, it.media)) remote.sheetOpen.value = false
        if (!it.media.isLoaded) wantedPage.value = HomePage.Home
        (it.media as? MediaState.Loaded)?.content?.let(::remember)
    }

    /** What was last noted as heard: the same content is not written twice. */
    private var noted: LastHeard? = null

    /** The media apps of the phone, looked for only while the « Écouter » sheet is open. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val mediaApps: Flow<List<MediaAppRow>> = remote.sheetOpen.flatMapLatest { open ->
        val chosen = settings.settings.map { it.mainMediaApp }.distinctUntilChanged()
        if (open) {
            combine(listen.mediaApps.apps, chosen, listen.mediaApps.lastHeard, ::mediaAppRows)
        } else {
            flowOf(emptyList())
        }
    }

    private val choices: Flow<Choices> =
        combine(wantedPage, drawerChoice, daySheet, remote.sheetOpen, pondSpot, ::Choices)

    /** What the sheets over the home screen show: the media apps, a conversation. */
    private val sheets: Flow<Sheets> = combine(mediaApps, talk.state, dock.menu, ::Sheets)

    val state: StateFlow<HomeUiState> = combine(day, drawer, listening, choices, sheets, ::stateOf)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), HomeUiState())

    /** Where the content is. Only the remote of the Listen page collects it. */
    val position: StateFlow<Duration> =
        listen.media.position.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), Duration.ZERO)

    /** Silently picks a fresh non-repeating safe-zone spot while the home screen is hidden. */
    fun onRefreshPondSpot() {
        pondSpot.value = nextPondSpot(pondSpot.value, Random.nextInt(1, POND_SPOT_COUNT), Random.nextBoolean())
    }

    override fun onDrawerExpandedChange(expanded: Boolean) {
        drawerChoice.value = expanded
    }

    override fun onPageWanted(page: HomePage) {
        wantedPage.value = page
    }

    override fun onDayOpenChange(open: Boolean, focus: String?) {
        daySheet.value = DaySheet(open, focus.takeIf { open })
    }

    override fun onOpenEvent(id: String) {
        shown?.events?.firstOrNull { it.id == id }?.let(agenda::open)
    }

    override fun onOpenCalendar() {
        shown?.let { agenda.openCalendar(it.now.toLocalDate()) }
    }

    override fun onOpenAlarms() = alarm.openAlarms()

    override fun onToggleControl(id: String) {
        viewModelScope.launch { home.toggle(id) }
    }

    /** Keeps what plays for the day its app is gone: the main app will offer to play it again. */
    private fun remember(content: MediaContent) {
        val heard = LastHeard(content.appId, content.title)
        if (content.appId.isEmpty() || heard == noted) return
        noted = heard
        viewModelScope.launch { listen.mediaApps.remember(heard) }
    }

    private fun stateOf(day: Day, drawer: Drawer, listening: Listening, choices: Choices, sheets: Sheets): HomeUiState {
        val media = listening.media
        val part = DayPart.at(day.now.toLocalTime())
        val favorites = favoritesAmong(drawer.conversations, drawer.settings.favoritePeople)
        val weather = day.forecast?.let { weatherAt(day.now, it) }
        val condition = weather?.condition ?: WeatherCondition.Clear
        val today = day.now.toLocalDate()
        val seed = pondDaySeed(today)
        val season = pondSeasonFor(today.month)
        return HomeUiState(
            glance = if (day.agendaAllowed) glanceAt(day.now, day.events) else closedGlance,
            weatherLine = weather?.line,
            weather = condition,
            dayPart = part,
            dayLine = dayLineAt(day.now, day.events),
            wakeUp = wakeUpAt(day.now, day.alarm, day.forecast),
            agendaAllowed = day.agendaAllowed,
            dayOpen = choices.day.open,
            dayDate = day.now.toLocalDate().inWords(),
            dayRows = dayRowsAt(day.now, day.events),
            dayFocus = choices.day.focus,
            messages = messagesSummary(drawer.conversations),
            messagesAllowed = drawer.messagesAllowed,
            favorites = favorites,
            otherUnread = unreadOutsideFavorites(drawer.conversations, favorites.map { it.id }),
            controls = drawer.controls,
            dock = drawer.dock,
            dockIconPack = drawer.settings.iconPack,
            dockIcons = drawer.settings.dockIcons,
            homeSummary = homeSummary(drawer.controls),
            media = media,
            mediaAllowed = listening.allowed,
            listenOpen = choices.listen,
            mediaApps = sheets.mediaApps,
            talk = sheets.talk,
            dockMenu = sheets.dockMenu,
            page = choices.page.allowedWith(media),
            drawerExpanded = choices.drawerExpanded ?: drawer.settings.drawerExpandedAtStart,
            background = backgroundFor(media, drawer.settings.idleBackground),
            pondSpot = choices.pondSpot,
            pondGround = pondGroundFor(condition, part, season, seed, choices.pondSpot.alternateGround),
            pondDaySeed = seed,
            loaded = true
        )
    }

    private data class Day(
        val now: LocalDateTime,
        val events: List<AgendaEvent>,
        val forecast: Forecast?,
        val agendaAllowed: Boolean,
        val alarm: LocalDateTime?
    )

    private data class Drawer(
        val conversations: List<Conversation>,
        val controls: List<HomeControl>,
        val settings: Settings,
        val messagesAllowed: Boolean,
        val dock: List<App>
    )

    /** The « Aujourd'hui » sheet as the user left it. [focus] is the appointment it opens on. */
    private data class DaySheet(val open: Boolean = false, val focus: String? = null)

    private data class Sheets(val mediaApps: List<MediaAppRow>, val talk: TalkUiState?, val dockMenu: DockMenu?)

    /** What plays, and whether the user lets Bercail see it. */
    private data class Listening(val media: MediaState, val allowed: Boolean)

    /** What the user chose on the screen: the page, the drawer, the sheets of the day and of the media apps. */
    private data class Choices(
        val page: HomePage,
        val drawerExpanded: Boolean?,
        val day: DaySheet,
        val listen: Boolean,
        val pondSpot: PondSpot
    )
}

/** Whether a content has come since [before], or starts playing: a pause, or a new track while it plays, do not. */
private fun startsPlaying(before: MediaState, now: MediaState): Boolean =
    (now.isLoaded && !before.isLoaded) || (now.isPlaying && !before.isPlaying)
