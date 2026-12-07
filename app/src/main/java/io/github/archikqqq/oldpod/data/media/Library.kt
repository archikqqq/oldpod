package io.github.archikqqq.oldpod.data.media

import android.content.ContentResolver
import android.content.ContentUris
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

data class Song(
    val uri: Uri,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val dateAdded: Long,
    val track: Int,
)

data class Album(val title: String, val artist: String, val songs: List<Song>) {
    val cover get() = songs.first().uri
}

data class Playlist(val name: String, val songs: List<Song>)

data class Library(val songs: List<Song> = emptyList(), val playlists: List<Playlist> = emptyList()) {
    val albums = songs.groupBy { Triple(it.albumId, it.album, if (it.albumId == 0L) it.artist else "") }
        .values.map { group ->
            val tracks = group.sortedWith(compareBy<Song> { if (it.track > 0) it.track else Int.MAX_VALUE }
                .thenBy { it.title })
            val artist = group.first().artist.takeIf { name -> group.all { it.artist == name } }
            Album(group.first().album, artist ?: "Разные исполнители", tracks)
        }.sortedBy { it.title.lowercase() }
    val artists = songs.groupBy(Song::artist).entries.sortedBy { it.key.lowercase() }
}

private val audio = if (Build.VERSION.SDK_INT >= 29) {
    MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
} else {
    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
}

fun observeLibrary(resolver: ContentResolver) = callbackFlow {
    val observer = object : ContentObserver(null) {
        override fun onChange(selfChange: Boolean) { trySend(Unit) }
    }
    resolver.registerContentObserver(audio, true, observer)
    trySend(Unit)
    awaitClose { resolver.unregisterContentObserver(observer) }
}.conflate().map { withContext(Dispatchers.IO) { readLibrary(resolver) } }

private fun readLibrary(resolver: ContentResolver): Library {
    val fields = arrayOf("_id", "title", "artist", "album", "album_id", "date_added", "track", "_display_name")
    val songsById = linkedMapOf<Long, Song>()
    val extensions = listOf("mp3", "flac", "m4a", "wav", "ogg")
    val fileFilter = extensions.joinToString(" OR ") { "${fields.last()} LIKE ?" }
    val arguments = extensions.map { "%.$it" }.toTypedArray()
    resolver.query(audio, fields, "is_music != 0 OR ($fileFilter)", arguments, "title COLLATE NOCASE")?.use { cursor ->
        while (cursor.moveToNext()) {
            val id = cursor.getLong(0)
            songsById[id] = Song(
                ContentUris.withAppendedId(audio, id),
                cursor.getString(1).label(cursor.getString(7).label("Без названия")),
                cursor.getString(2).label("Неизвестный артист"),
                cursor.getString(3).label("Неизвестный альбом"),
                cursor.getLong(4), cursor.getLong(5), cursor.getInt(6),
            )
        }
    }
    val playlists = readDevicePlaylists(resolver, songsById).toMutableList()
    val recent = songsById.values.sortedByDescending(Song::dateAdded).take(25)
    if (recent.isNotEmpty()) playlists.add(0, Playlist("Недавно добавленные", recent))
    return Library(songsById.values.toList(), playlists)
}

// Android deprecated writing system playlists; existing lists can still be read when exposed.
@Suppress("DEPRECATION")
private fun readDevicePlaylists(resolver: ContentResolver, songs: Map<Long, Song>): List<Playlist> {
    val playlists = mutableListOf<Playlist>()
    val uri = MediaStore.Audio.Playlists.EXTERNAL_CONTENT_URI
    try {
        resolver.query(uri, arrayOf("_id", "name"), null, null, "name COLLATE NOCASE")?.use { rows ->
            while (rows.moveToNext()) {
                val membersUri = MediaStore.Audio.Playlists.Members.getContentUri("external", rows.getLong(0))
                val tracks = buildList {
                    resolver.query(membersUri, arrayOf("audio_id"), null, null, "play_order")?.use { members ->
                        while (members.moveToNext()) songs[members.getLong(0)]?.let(::add)
                    }
                }
                playlists.add(Playlist(rows.getString(1).label("Без названия"), tracks))
            }
        }
    } catch (_: SecurityException) {
        return playlists
    } catch (_: IllegalArgumentException) {
        return playlists
    }
    return playlists
}

private fun String?.label(fallback: String) =
    this?.takeIf { it.isNotBlank() && it != MediaStore.UNKNOWN_STRING } ?: fallback
