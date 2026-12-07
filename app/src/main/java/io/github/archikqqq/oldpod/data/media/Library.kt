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
) {
    val legacyId get() = ContentUris.withAppendedId(audio, ContentUris.parseId(uri)).toString()
}

data class Album(val title: String, val artist: String, val songs: List<Song>) {
    val cover get() = songs.first().uri
}

data class AlbumKey(val volume: String, val id: Long, val title: String, val artistFallback: String)

data class Library(val songs: List<Song> = emptyList()) {
    val albums = groupAlbums(songs)
    val artists = songs.groupBy(Song::artist).entries.sortedBy { it.key.lowercase() }
    val recent = songs.sortedByDescending(Song::dateAdded).take(25)
}

fun Song.albumKey() = AlbumKey(uri.pathSegments.first(), albumId, album, if (albumId == 0L) artist else "")

fun groupAlbums(songs: List<Song>) = songs.groupBy(Song::albumKey)
        .values.map { group ->
            val tracks = group.sortedWith(compareBy<Song> { if (it.track > 0) it.track else Int.MAX_VALUE }
                .thenBy { it.title })
            val artist = group.first().artist.takeIf { name -> group.all { it.artist == name } }
            Album(group.first().album, artist ?: "Various Artists", tracks)
        }.sortedBy { it.title.lowercase() }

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
    val baseFields = arrayOf("_id", "title", "artist", "album", "album_id", "date_added", "track", "_display_name")
    val fields = if (Build.VERSION.SDK_INT >= 29) baseFields + MediaStore.MediaColumns.VOLUME_NAME else baseFields
    val songs = mutableListOf<Song>()
    val extensions = listOf("mp3", "flac", "m4a", "wav", "ogg")
    val fileFilter = extensions.joinToString(" OR ") { "_display_name LIKE ?" }
    val arguments = extensions.map { "%.$it" }.toTypedArray()
    resolver.query(audio, fields, "($fileFilter)", arguments, "title COLLATE NOCASE")?.use { cursor ->
        while (cursor.moveToNext()) {
            val id = cursor.getLong(0)
            val volume = if (Build.VERSION.SDK_INT >= 29) cursor.getString(8) else null
            val collection = if (Build.VERSION.SDK_INT >= 29 && volume != null) {
                MediaStore.Audio.Media.getContentUri(volume)
            } else audio
            songs += Song(
                ContentUris.withAppendedId(collection, id),
                cursor.getString(1).label(cursor.getString(7).label("Untitled")),
                cursor.getString(2).label("Unknown Artist"),
                cursor.getString(3).label("Unknown Album"),
                cursor.getLong(4), cursor.getLong(5), cursor.getInt(6),
            )
        }
    }
    return Library(songs)
}

private fun String?.label(fallback: String) =
    this?.takeIf { it.isNotBlank() && it != MediaStore.UNKNOWN_STRING } ?: fallback
