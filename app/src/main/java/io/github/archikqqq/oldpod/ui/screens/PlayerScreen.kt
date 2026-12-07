package io.github.archikqqq.oldpod.ui.screens

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.BatteryManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.media3.session.MediaController
import io.github.archikqqq.oldpod.data.media.Album
import io.github.archikqqq.oldpod.data.media.AlbumKey
import io.github.archikqqq.oldpod.data.media.Library
import io.github.archikqqq.oldpod.data.media.Song
import io.github.archikqqq.oldpod.data.media.albumKey
import io.github.archikqqq.oldpod.data.media.groupAlbums
import io.github.archikqqq.oldpod.data.media.observeLibrary
import io.github.archikqqq.oldpod.service.playback.Playback
import io.github.archikqqq.oldpod.service.playback.playSongs
import io.github.archikqqq.oldpod.service.playback.scrub
import io.github.archikqqq.oldpod.service.playback.snapshot
import io.github.archikqqq.oldpod.service.playback.toggle
import io.github.archikqqq.oldpod.ui.coverflow.CoverFlow
import io.github.archikqqq.oldpod.ui.theme.Accent
import io.github.archikqqq.oldpod.ui.theme.DeviceSettings
import io.github.archikqqq.oldpod.ui.theme.DeviceStyle
import io.github.archikqqq.oldpod.ui.theme.Feedback
import io.github.archikqqq.oldpod.ui.theme.IPodTokens
import io.github.archikqqq.oldpod.ui.theme.MaterialPart
import io.github.archikqqq.oldpod.ui.theme.Matte
import io.github.archikqqq.oldpod.ui.theme.PodText
import io.github.archikqqq.oldpod.ui.wheel.WheelKey
import io.github.archikqqq.oldpod.ui.wheel.listMultiplier
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private sealed class Page(val title: String) {
    data object Home : Page("OldPod")
    data object Music : Page("Music")
    data object Flow : Page("Cover Flow")
    data object Playlists : Page("Playlists")
    data object Artists : Page("Artists")
    data object Albums : Page("Albums")
    data object Songs : Page("Songs")
    data object Search : Page("Search")
    data object Recent : Page("Recently Added")
    data object Rated : Page("Top Rated")
    data object Now : Page("Now Playing")
    data object Settings : Page("Settings")
    data class Permission(val target: Page) : Page("Music Access")
    data class Artist(val name: String) : Page(name)
    data class Tracks(val label: String, val album: AlbumKey, val artist: String? = null) : Page(label)
    data class FlowTracks(val album: AlbumKey, val albumTitle: String) : Page("Cover Flow")
    data class Colors(val part: MaterialPart) : Page(part.label)
    data class Toggle(val feedback: Feedback) : Page(feedback.label)
}

private val home = listOf(Page.Music, Page.Flow, Page.Playlists, Page.Artists, Page.Albums,
    Page.Songs, Page.Search, Page.Now, Page.Settings)
private val music = listOf(Page.Playlists, Page.Artists, Page.Albums, Page.Songs, Page.Search)
private val searchKeys = ('A'..'Z').map(Char::toString) + ('0'..'9').map(Char::toString) +
    listOf("Space", "Delete", "Done")
private val menuEasing = CubicBezierEasing(.25f, .1f, .25f, 1f)

private class MenuFrame(val page: Page, val depth: Int, initial: Int = 0) {
    var selection by mutableIntStateOf(initial)
    var query by mutableStateOf("")
    var keyIndex by mutableIntStateOf(0)
    var resultsFocused by mutableStateOf(false)
}

private data class Entry(
    val row: LcdRow,
    val destination: Page? = null,
    val action: (() -> Unit)? = null,
)

@Composable
fun PlayerScreen(
    settings: DeviceSettings,
    audio: AudioManager,
    hasPermission: Boolean,
    permissionDenied: Boolean,
    controller: MediaController?,
    requestPermission: () -> Unit,
) {
    val context = LocalContext.current
    val style by settings.device.collectAsState(DeviceStyle())
    val ratings by settings.ratings.collectAsState(emptyMap())
    val scope = rememberCoroutineScope()
    val stack = remember { NavigationStack(MenuFrame(Page.Home, 0)) }
    val frame = stack.current
    val page = frame.page
    val battery = batteryLevel()
    var library by remember { mutableStateOf(Library()) }
    var libraryError by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(hasPermission) }
    LaunchedEffect(hasPermission) {
        libraryError = false
        loading = hasPermission
        if (hasPermission) {
            observeLibrary(context.contentResolver).catch {
                libraryError = true
                loading = false
            }.collect {
                library = it
                loading = false
            }
        } else {
            library = Library()
        }
    }

    var playback by remember { mutableStateOf(Playback()) }
    LaunchedEffect(controller) {
        if (controller != null) {
            while (isActive) {
                playback = controller.snapshot()
                delay(180)
            }
        }
    }

    var mode by remember { mutableStateOf(WheelMode.VOLUME) }
    var scrubbing by remember { mutableStateOf(false) }
    var volume by remember { mutableIntStateOf(audio.getStreamVolume(AudioManager.STREAM_MUSIC)) }
    var volumeChange by remember { mutableIntStateOf(0) }
    var showVolume by remember { mutableStateOf(false) }
    var fastChange by remember { mutableIntStateOf(0) }
    var fastFrame by remember { mutableStateOf<MenuFrame?>(null) }
    LaunchedEffect(volumeChange) {
        if (volumeChange > 0) {
            delay(IPodTokens.VolumeMillis)
            showVolume = false
        }
    }
    LaunchedEffect(fastChange) {
        if (fastFrame != null) {
            delay(IPodTokens.VelocityPause)
            fastFrame = null
        }
    }

    fun open(target: Page) {
        val next = if (!hasPermission && (target in music || target in listOf(Page.Music, Page.Flow, Page.Now))) {
            Page.Permission(target)
        } else target
        val initial = when (next) {
            is Page.Colors -> style[next.part].ordinal
            is Page.Toggle -> if (style[next.feedback]) 0 else 1
            else -> 0
        }
        if (next == Page.Now) {
            mode = WheelMode.VOLUME
            showVolume = false
        }
        stack.push(MenuFrame(next, stack.depth + 1, initial))
    }

    fun play(songs: List<Song>, index: Int) {
        controller?.let {
            if (it.playSongs(songs, index)) {
                playback = it.snapshot()
                open(Page.Now)
            }
        }
    }

    LaunchedEffect(page, hasPermission) {
        if (page is Page.Permission && hasPermission) {
            stack.pop()
            if (page.target != Page.Home) open(page.target)
        }
    }
    LaunchedEffect(permissionDenied) {
        if (permissionDenied && !hasPermission && stack.depth == 0) open(Page.Permission(Page.Home))
    }

    val ratedSongs = remember(library, ratings) {
        library.songs.mapNotNull { song ->
            val rating = ratings[song.uri.toString()] ?: ratings[song.legacyId]
            rating?.takeIf { it > 0 }?.let { song to it }
        }.sortedByDescending { it.second }.map { it.first }
    }
    val artistAlbums = remember(library) {
        library.artists.associate { (name, songs) -> name to groupAlbums(songs) }
    }

    fun entriesFor(screen: MenuFrame): List<Entry> {
        val current = screen.page
        return when (current) {
            Page.Home -> home.map { Entry(LcdRow(it.title), it) }
            Page.Music -> music.map { Entry(LcdRow(it.title), it) }
            Page.Playlists -> listOf(Page.Recent, Page.Rated).map { Entry(LcdRow(it.title), it) }
            Page.Artists -> library.artists.map { (name, _) -> Entry(LcdRow(name), Page.Artist(name)) }
            Page.Albums -> albumEntries(library.albums)
            is Page.Artist -> albumEntries(artistAlbums[current.name].orEmpty(), current.name)
            Page.Songs -> trackEntries(library.songs, ::play)
            Page.Recent -> trackEntries(library.recent, ::play)
            Page.Rated -> trackEntries(ratedSongs, ::play)
            Page.Search -> {
                val query = screen.query.trim()
                val matches = if (query.isEmpty()) emptyList() else library.songs.filter {
                    it.title.contains(query, ignoreCase = true) || it.artist.contains(query, ignoreCase = true) ||
                        it.album.contains(query, ignoreCase = true)
                }
                trackEntries(matches, ::play)
            }
            is Page.Tracks -> {
                val albums = current.artist?.let { artistAlbums[it] }.orEmpty().ifEmpty {
                    if (current.artist == null) library.albums else emptyList()
                }
                trackEntries(albums.firstOrNull { it.songs.first().albumKey() == current.album }?.songs.orEmpty(), ::play)
            }
            is Page.FlowTracks -> trackEntries(
                library.albums.firstOrNull { it.songs.first().albumKey() == current.album }?.songs.orEmpty(), ::play)
            Page.Settings -> MaterialPart.entries.map {
                Entry(LcdRow(it.label, swatch = style[it].color), Page.Colors(it))
            } + Feedback.entries.map {
                Entry(LcdRow(it.label, if (style[it]) "On" else "Off"), Page.Toggle(it))
            } + Entry(LcdRow("Reset to Default", opens = false), action = {
                scope.launch { settings.resetAppearance() }
            })
            is Page.Colors -> Matte.entries.map { color ->
                Entry(LcdRow(color.label, swatch = color.color, opens = false), action = {
                    scope.launch {
                        settings.setMaterial(current.part, color)
                        if (stack.current === screen) stack.pop()
                    }
                })
            }
            is Page.Toggle -> listOf("On", "Off").mapIndexed { index, label ->
                Entry(LcdRow(label, opens = false), action = {
                    scope.launch {
                        settings.setFeedback(current.feedback, index == 0)
                        if (stack.current === screen) stack.pop()
                    }
                })
            }
            is Page.Permission -> listOf(Entry(LcdRow("Allow access to music"), action = requestPermission))
            else -> emptyList()
        }
    }

    val entries = entriesFor(frame)
    val itemCount = if (page == Page.Flow) library.albums.size else entries.size
    val index = selectedIndex(frame, itemCount)
    val previewStyle = if (page is Page.Colors) {
        style.copy(materials = style.materials + (page.part to Matte.entries[index]))
    } else style

    fun step(detents: Int, velocity: Double) {
        if (page == Page.Search && !frame.resultsFocused) {
            frame.keyIndex = (frame.keyIndex + detents).mod(searchKeys.size)
            return
        }
        if (page != Page.Now) {
            val multiplier = if (page == Page.Flow || page is Page.Colors || page is Page.Toggle) 1
                else listMultiplier(velocity)
            frame.selection = (selectedIndex(frame, itemCount) + detents * multiplier).coerceIn(0, (itemCount - 1).coerceAtLeast(0))
            if (multiplier >= 4 && itemCount > 1) {
                fastFrame = frame
                fastChange++
            }
            return
        }
        when (mode) {
            WheelMode.VOLUME -> {
                val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                val min = if (android.os.Build.VERSION.SDK_INT >= 28) audio.getStreamMinVolume(AudioManager.STREAM_MUSIC) else 0
                val next = (audio.getStreamVolume(AudioManager.STREAM_MUSIC) + detents).coerceIn(min, max)
                audio.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
                volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
                showVolume = true
                volumeChange++
            }
            WheelMode.SCRUB -> controller?.scrub(detents * 5000L)
            WheelMode.RATING -> {
                val id = controller?.currentMediaItem?.mediaId
                if (!id.isNullOrEmpty()) {
                    val legacy = library.songs.firstOrNull { it.uri.toString() == id }?.legacyId
                    scope.launch { settings.changeRating(id, legacy, detents) }
                }
            }
        }
    }

    fun back() {
        if (page == Page.Search && frame.resultsFocused) frame.resultsFocused = false
        else stack.pop()
    }

    fun tap(button: WheelKey) {
        when (button) {
            WheelKey.MENU -> back()
            WheelKey.SELECT -> when {
                page == Page.Now -> if (playback.count > 0) {
                    mode = WheelMode.entries[(mode.ordinal + 1) % WheelMode.entries.size]
                    showVolume = false
                }
                page == Page.Flow -> library.albums.getOrNull(selectedIndex(frame, itemCount))?.let {
                    open(Page.FlowTracks(it.songs.first().albumKey(), it.title))
                }
                page == Page.Search && !frame.resultsFocused -> {
                    when (val char = searchKeys[frame.keyIndex]) {
                        "Done" -> frame.resultsFocused = true
                        "Delete" -> frame.query = frame.query.dropLast(1)
                        "Space" -> frame.query += " "
                        else -> frame.query += char
                    }
                    frame.selection = 0
                }
                else -> entries.getOrNull(selectedIndex(frame, itemCount))?.let { entry ->
                    entry.destination?.let(::open) ?: entry.action?.invoke()
                }
            }
            WheelKey.PLAY -> {
                if (controller?.mediaItemCount == 0 && library.songs.isNotEmpty()) play(library.songs, 0)
                else controller?.toggle()
            }
            WheelKey.PREVIOUS -> controller?.seekToPreviousMediaItem()
            WheelKey.NEXT -> controller?.seekToNextMediaItem()
        }
    }

    fun hold(button: WheelKey) {
        when (button) {
            WheelKey.MENU -> stack.home()
            WheelKey.PREVIOUS, WheelKey.NEXT -> if (controller?.isCurrentMediaItemSeekable == true) {
                scrubbing = true
                controller.scrub(if (button == WheelKey.NEXT) 2500L else -2500L)
            }
            else -> Unit
        }
    }

    BackHandler(enabled = stack.depth > 0, onBack = ::back)
    Device(previewStyle, ::step, ::tap, ::hold, { scrubbing = false }) { modifier ->
        Lcd(page.title, battery, playback.playing, scrubbing || page == Page.Now && mode == WheelMode.SCRUB, modifier) {
            val empty = when {
                loading -> "Loading Music…"
                libraryError -> "Music Library Unavailable"
                else -> "No Music"
            }
            AnimatedContent(frame, Modifier.weight(1f).clipToBounds(), transitionSpec = {
                val direction = if (targetState.depth > initialState.depth) 1 else -1
                slideInHorizontally(tween(IPodTokens.SlideMillis, easing = menuEasing)) { it * direction } togetherWith
                    slideOutHorizontally(tween(IPodTokens.SlideMillis, easing = menuEasing)) { -it * direction }
            }, contentKey = { if (it.page is Page.FlowTracks) Page.Flow else it.page }, label = "Menu navigation") { screen ->
                val rows = if (screen === frame) entries else entriesFor(screen)
                val screenPage = screen.page
                val selection = selectedIndex(screen, rows.size)
                when (screenPage) {
                    Page.Flow, is Page.FlowTracks -> {
                        val flowSelection = if (screenPage is Page.FlowTracks) {
                            library.albums.indexOfFirst { it.songs.first().albumKey() == screenPage.album }.coerceAtLeast(0)
                        } else selectedIndex(screen, library.albums.size)
                        AlbumScreen(library.albums, flowSelection, screenPage is Page.FlowTracks,
                            (screenPage as? Page.FlowTracks)?.albumTitle, rows, selection, empty, screen === fastFrame)
                    }
                    Page.Now -> NowPlaying(playback, mode, ratings[playback.id]
                        ?: library.songs.firstOrNull { it.uri.toString() == playback.id }?.let { ratings[it.legacyId] } ?: 0,
                        volume, audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC), showVolume, scrubbing)
                    Page.Search -> SearchScreen(screen, rows, selection,
                        if (loading || library.songs.isEmpty()) empty
                        else if (screen.query.isBlank()) "Enter a search term" else "No Results",
                        screen === fastFrame)
                    is Page.Permission -> Column(Modifier.fillMaxSize()) {
                        PodText("OldPod needs access to audio files on this device.",
                            Modifier.padding(12.dp), lines = 3)
                        LcdList(rows.map(Entry::row), selection, Modifier.weight(1f))
                    }
                    else -> LcdList(rows.map(Entry::row), selection, Modifier.fillMaxSize(),
                        empty = if (screenPage == Page.Rated && !loading && library.songs.isNotEmpty()) "No Rated Songs"
                        else empty, fastScroll = screen === fastFrame)
                }
            }
        }
    }
}

private fun selectedIndex(frame: MenuFrame, count: Int) = frame.selection.coerceIn(0, (count - 1).coerceAtLeast(0))

private fun albumEntries(albums: List<Album>, artist: String? = null) =
    albums.map { Entry(LcdRow(it.title, it.artist), Page.Tracks(it.title, it.songs.first().albumKey(), artist)) }

private fun trackEntries(songs: List<Song>, play: (List<Song>, Int) -> Unit) =
    songs.mapIndexed { index, song ->
        Entry(LcdRow(song.title, song.artist, opens = false), action = { play(songs, index) })
    }

@Composable
private fun SearchScreen(frame: MenuFrame, entries: List<Entry>, index: Int, empty: String, fast: Boolean) {
    Column(Modifier.fillMaxSize()) {
        PodText(frame.query.ifEmpty { "Search library" }, Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
            color = Accent, size = 17, bold = true, marquee = true)
        Row(Modifier.fillMaxWidth().height(28.dp).background(Divider),
            horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            for (offset in -3..3) {
                val label = searchKeys[(frame.keyIndex + offset).mod(searchKeys.size)]
                val selected = !frame.resultsFocused && offset == 0
                PodText(label, Modifier.then(if (selected) Modifier.background(Accent) else Modifier)
                    .padding(horizontal = 4.dp), color = if (selected) Color.White else Accent, size = 12, bold = selected)
            }
        }
        LcdList(entries.map(Entry::row), if (frame.resultsFocused) index else -1,
            Modifier.weight(1f).fillMaxWidth(), empty = empty, fastScroll = fast)
    }
}

@Composable
private fun AlbumScreen(
    albums: List<Album>, selected: Int, opened: Boolean, trackTitle: String?,
    entries: List<Entry>, index: Int, empty: String, fast: Boolean,
) {
    val tracks = Triple(trackTitle, entries.map(Entry::row), index)
    var lastTracks by remember { mutableStateOf(tracks) }
    if (opened) SideEffect { lastTracks = tracks }
    val (label, rows, selection) = if (opened) tracks else lastTracks
    val rotation by animateFloatAsState(if (opened) 180f else 0f, tween(IPodTokens.FlipMillis), label = "Album flip")
    Box(Modifier.fillMaxSize()) {
        if (albums.isEmpty() && !opened) {
            PodText(empty, Modifier.align(Alignment.Center))
        } else {
            Box(Modifier.fillMaxSize().graphicsLayer {
                cameraDistance = 11 * density * 72
                rotationY = if (rotation < 90f) rotation else rotation - 180f
            }) {
                if (rotation < 90f) CoverFlow(albums, selected, Modifier.fillMaxSize())
                else Column(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxWidth().background(Divider).padding(horizontal = 10.dp)) {
                        PodText(label ?: albums.getOrNull(selected)?.title.orEmpty(),
                            Modifier.align(Alignment.Center), size = 13, bold = true)
                    }
                    LcdList(rows, selection, Modifier.weight(1f).fillMaxWidth(), empty = empty, fastScroll = fast)
                }
            }
        }
    }
}

@Composable
private fun batteryLevel(): BatteryState {
    val context = LocalContext.current
    val manager = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
    var battery by remember {
        mutableStateOf(BatteryState(manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100)))
    }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val percent = if (level < 0) battery.percent else (level * 100 / scale).coerceIn(0, 100)
                battery = BatteryState(percent, intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0)
            }
        }
        context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        onDispose { context.unregisterReceiver(receiver) }
    }
    return battery
}
