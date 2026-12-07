package io.github.archikqqq.oldpod.ui.screens

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.BatteryManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.media3.session.MediaController
import io.github.archikqqq.oldpod.data.media.Album
import io.github.archikqqq.oldpod.data.media.Library
import io.github.archikqqq.oldpod.data.media.Song
import io.github.archikqqq.oldpod.data.media.observeLibrary
import io.github.archikqqq.oldpod.service.playback.Playback
import io.github.archikqqq.oldpod.service.playback.playSongs
import io.github.archikqqq.oldpod.service.playback.scrub
import io.github.archikqqq.oldpod.service.playback.snapshot
import io.github.archikqqq.oldpod.service.playback.toggle
import io.github.archikqqq.oldpod.ui.coverflow.CoverFlow
import io.github.archikqqq.oldpod.ui.theme.DeviceSettings
import io.github.archikqqq.oldpod.ui.theme.DeviceStyle
import io.github.archikqqq.oldpod.ui.theme.Feedback
import io.github.archikqqq.oldpod.ui.theme.MaterialPart
import io.github.archikqqq.oldpod.ui.theme.Matte
import io.github.archikqqq.oldpod.ui.theme.PodText
import io.github.archikqqq.oldpod.ui.wheel.WheelKey
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private sealed class Page(val title: String) {
    data object Home : Page("OldPod")
    data object Music : Page("Музыка")
    data object Flow : Page("Cover Flow")
    data object Playlists : Page("Плейлисты")
    data object Artists : Page("Артисты")
    data object Albums : Page("Альбомы")
    data object AllSongs : Page("Треки")
    data object Now : Page("Сейчас играет")
    data object Settings : Page("Настройки")
    data class Permission(val target: Page) : Page("Медиатека")
    data class Tracks(val label: String, val songs: List<Song>) : Page(label)
    data class FlowTracks(val album: Album) : Page("Cover Flow")
    data class Colors(val part: MaterialPart) : Page(part.label)
    data class Toggle(val feedback: Feedback) : Page(feedback.label)
}

private val home = listOf(Page.Music, Page.Flow, Page.Playlists, Page.Artists, Page.Albums, Page.AllSongs, Page.Now, Page.Settings)
private val music = listOf(Page.Flow, Page.Playlists, Page.Artists, Page.Albums, Page.AllSongs)
private class Frame(val page: Page, initial: Int = 0) {
    var selection by mutableIntStateOf(initial)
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
    controller: MediaController?,
    requestPermission: () -> Unit,
) {
    val context = LocalContext.current
    val style by settings.device.collectAsState(DeviceStyle())
    val scope = rememberCoroutineScope()
    val stack = remember { mutableStateListOf(Frame(Page.Home)) }
    val frame = stack.last()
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
    LaunchedEffect(volumeChange) {
        if (volumeChange > 0) {
            showVolume = true
            delay(1750)
            showVolume = false
        }
    }
    val rating by remember(settings, playback.id) { settings.rating(playback.id) }.collectAsState(0)

    fun open(target: Page) {
        val next = if (!hasPermission && (target in music || target == Page.Music)) Page.Permission(target) else target
        val initial = when (next) {
            is Page.Colors -> style[next.part].ordinal
            is Page.Toggle -> if (style[next.feedback]) 0 else 1
            else -> 0
        }
        if (next == Page.Now) {
            mode = WheelMode.VOLUME
            showVolume = false
        }
        stack.add(Frame(next, initial))
    }

    fun back() {
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
    }

    fun play(songs: List<Song>, index: Int) {
        controller?.let {
            it.playSongs(songs, index)
            playback = it.snapshot()
            open(Page.Now)
        }
    }

    LaunchedEffect(page, hasPermission) {
        if (page is Page.Permission && hasPermission) {
            back()
            open(page.target)
        }
    }

    val entries = when (page) {
        Page.Home -> home.map { Entry(LcdRow(it.title), it) }
        Page.Music -> music.map { Entry(LcdRow(it.title), it) }
        Page.Playlists -> library.playlists.map { Entry(LcdRow(it.name), Page.Tracks(it.name, it.songs)) }
        Page.Artists -> library.artists.map { (name, songs) -> Entry(LcdRow(name), Page.Tracks(name, songs)) }
        Page.Albums -> library.albums.map { Entry(LcdRow(it.title, it.artist), Page.Tracks(it.title, it.songs)) }
        Page.AllSongs -> trackEntries(library.songs, ::play)
        is Page.Tracks -> trackEntries(page.songs, ::play)
        is Page.FlowTracks -> trackEntries(page.album.songs, ::play)
        Page.Settings -> MaterialPart.entries.map { Entry(LcdRow(it.label, swatch = style[it].color), Page.Colors(it)) } +
            Feedback.entries.map { Entry(LcdRow(it.label, if (style[it]) "Вкл" else "Выкл"), Page.Toggle(it)) }
        is Page.Colors -> Matte.entries.map { color ->
            Entry(LcdRow(color.label, swatch = color.color, opens = false), action = {
                scope.launch {
                    settings.setMaterial(page.part, color)
                    if (stack.last() === frame) back()
                }
            })
        }
        is Page.Toggle -> listOf("Вкл", "Выкл").mapIndexed { index, label ->
            Entry(LcdRow(label, opens = false), action = {
                scope.launch {
                    settings.setFeedback(page.feedback, index == 0)
                    if (stack.last() === frame) back()
                }
            })
        }
        is Page.Permission -> listOf(Entry(LcdRow("Разрешить доступ к музыке"), action = requestPermission))
        else -> emptyList()
    }
    val itemCount = if (page == Page.Flow) library.albums.size else entries.size
    val index = frame.selection.coerceIn(0, (itemCount - 1).coerceAtLeast(0))
    val previewStyle = if (page is Page.Colors) {
        style.copy(materials = style.materials + (page.part to Matte.entries[index]))
    } else style

    fun step(direction: Int) {
        if (page != Page.Now) {
            frame.selection = (frame.selection.coerceIn(0, (itemCount - 1).coerceAtLeast(0)) + direction)
                .coerceIn(0, (itemCount - 1).coerceAtLeast(0))
            return
        }
        when (mode) {
            WheelMode.VOLUME -> {
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC,
                    if (direction > 0) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER, 0)
                volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
                volumeChange++
            }
            WheelMode.SCRUB -> controller?.scrub(direction * 5000L)
            WheelMode.RATING -> {
                val id = controller?.currentMediaItem?.mediaId
                if (!id.isNullOrEmpty()) scope.launch { settings.changeRating(id, direction) }
            }
        }
    }

    fun tap(button: WheelKey) {
        when (button) {
            WheelKey.MENU -> back()
            WheelKey.SELECT -> when (page) {
                Page.Now -> if (playback.count > 0) mode = WheelMode.entries[(mode.ordinal + 1) % WheelMode.entries.size]
                Page.Flow -> library.albums.getOrNull(index)?.let { open(Page.FlowTracks(it)) }
                else -> entries.getOrNull(frame.selection.coerceIn(0, entries.lastIndex.coerceAtLeast(0)))?.let { entry ->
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
            WheelKey.MENU -> stack.subList(1, stack.size).clear()
            WheelKey.PREVIOUS, WheelKey.NEXT -> if (controller?.isCurrentMediaItemSeekable == true) {
                scrubbing = true
                controller.scrub(if (button == WheelKey.NEXT) 2500L else -2500L)
            }
            else -> Unit
        }
    }

    // The device UI navigates only through the wheel, even when Android sends a Back gesture.
    BackHandler(enabled = stack.size > 1) {}
    Device(previewStyle, Modifier.windowInsetsPadding(WindowInsets.safeDrawing), ::step, ::tap, ::hold, { scrubbing = false }) { modifier ->
        Lcd(page.title, battery, playback.playing, scrubbing || page == Page.Now && mode == WheelMode.SCRUB, modifier) {
            val empty = when {
                loading -> "Загрузка медиатеки…"
                libraryError -> "Медиатека недоступна"
                else -> "Нет локальных аудиофайлов"
            }
            when (page) {
                Page.Home -> HomeScreen(entries.map(Entry::row), index, library.albums)
                Page.Flow, is Page.FlowTracks -> {
                    val flowSelection = if (page is Page.FlowTracks) {
                        val album = page.album
                        library.albums.indexOfFirst { it.cover == album.cover }.coerceAtLeast(0)
                    } else index
                    AlbumScreen(library.albums, flowSelection, page is Page.FlowTracks, entries, index, empty)
                }
                Page.Now -> NowPlaying(playback, mode, rating, volume, audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC),
                    showVolume, scrubbing)
                else -> key(frame) {
                    LcdList(entries.map(Entry::row), index, Modifier.fillMaxSize(), empty = empty)
                }
            }
        }
    }
}

private fun trackEntries(songs: List<Song>, play: (List<Song>, Int) -> Unit) =
    songs.mapIndexed { index, song ->
        Entry(LcdRow(song.title, song.artist, opens = false), action = { play(songs, index) })
    }

@Composable
private fun HomeScreen(rows: List<LcdRow>, selected: Int, albums: List<Album>) {
    var preview by remember { mutableIntStateOf(0) }
    LaunchedEffect(selected, albums.size) {
        preview = selected % albums.size.coerceAtLeast(1)
        if (albums.size > 1 && selected != home.lastIndex) {
            while (isActive) {
                delay(3200)
                preview = (preview + 1) % albums.size
            }
        }
    }
    Row(Modifier.fillMaxSize()) {
        LcdList(rows, selected, Modifier.weight(.5f).fillMaxHeight(), compact = true)
        val side = Modifier.weight(.5f).fillMaxHeight()
        if (selected == home.lastIndex) SettingsPreview(side)
        else CoverFlow(albums, preview, side, preview = true)
    }
}

@Composable
private fun SettingsPreview(modifier: Modifier) {
    Box(modifier.background(Brush.verticalGradient(listOf(Color(0xFF3B4857), Color(0xFF252930)))),
        contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(62.dp)) {
            val trackInk = Color(0xFF94A6B7)
            val knobInk = Color(0xFFE0E9EF)
            for ((row, stop) in listOf(.27f, .68f, .46f).withIndex()) {
                val y = size.height * (.20f + row * .30f)
                drawLine(trackInk, Offset(0f, y), Offset(size.width, y), strokeWidth = 2.dp.toPx())
                drawRect(knobInk, Offset(size.width * stop - 3.dp.toPx(), y - 6.dp.toPx()),
                    Size(6.dp.toPx(), 12.dp.toPx()))
            }
        }
    }
}

@Composable
private fun AlbumScreen(albums: List<Album>, selected: Int, opened: Boolean, entries: List<Entry>, index: Int, empty: String) {
    val rotation by animateFloatAsState(if (opened) 180f else 0f, tween(340), label = "Album flip")
    Box(Modifier.fillMaxSize()) {
        if (albums.isEmpty()) {
            PodText(empty, Modifier.align(Alignment.Center))
        } else {
            Box(Modifier.fillMaxSize().graphicsLayer {
                cameraDistance = 11 * density * 72
                rotationY = if (rotation < 90f) rotation else rotation - 180f
            }) {
                if (rotation < 90f) CoverFlow(albums, selected, Modifier.fillMaxSize())
                else Column(Modifier.fillMaxSize()) {
                    val label = albums.getOrNull(selected)?.title.orEmpty()
                    Box(Modifier.fillMaxWidth().background(Divider)) {
                        PodText(label, Modifier.align(Alignment.Center), size = 13, bold = true)
                    }
                    LcdList(entries.map(Entry::row), index, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun batteryLevel(): Int {
    val context = LocalContext.current
    val manager = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
    var percent by remember { mutableIntStateOf(manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100)) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                if (level >= 0) percent = (level * 100 / scale).coerceIn(0, 100)
            }
        }
        context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        onDispose { context.unregisterReceiver(receiver) }
    }
    return percent
}
