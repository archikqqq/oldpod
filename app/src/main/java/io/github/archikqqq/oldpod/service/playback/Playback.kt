package io.github.archikqqq.oldpod.service.playback

import android.net.Uri
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import io.github.archikqqq.oldpod.data.media.Song

data class Playback(
    val id: String = "",
    val artwork: Uri? = null,
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val playing: Boolean = false,
    val buffered: Boolean = false,
    val index: Int = 0,
    val count: Int = 0,
    val elapsed: Long = 0,
    val duration: Long = 0,
    val error: Boolean = false,
)

fun MediaController.snapshot(): Playback {
    val item = currentMediaItem ?: return Playback()
    return Playback(
        item.mediaId, item.mediaId.toUri(), mediaMetadata.title?.toString().orEmpty(),
        mediaMetadata.artist?.toString().orEmpty(), mediaMetadata.albumTitle?.toString().orEmpty(),
        isPlaying, playbackState == Player.STATE_BUFFERING,
        currentMediaItemIndex + 1, mediaItemCount,
        currentPosition.coerceAtLeast(0), duration.coerceAtLeast(0), playerError != null,
    )
}

internal fun validQueueIndex(size: Int, index: Int) = index in 0 until size

fun MediaController.playSongs(songs: List<Song>, index: Int): Boolean {
    if (!validQueueIndex(songs.size, index)) return false
    val items = songs.map { song ->
        MediaItem.Builder().setMediaId(song.uri.toString()).setUri(song.uri)
            .setMediaMetadata(MediaMetadata.Builder()
                .setTitle(song.title).setArtist(song.artist).setAlbumTitle(song.album).build())
            .build()
    }
    setMediaItems(items, index, 0)
    prepare()
    play()
    return true
}

fun MediaController.toggle() {
    if (mediaItemCount == 0) return
    if (playWhenReady && playbackState != Player.STATE_ENDED) {
        pause()
    } else {
        if (playbackState == Player.STATE_IDLE) prepare()
        if (playbackState == Player.STATE_ENDED) seekToDefaultPosition()
        play()
    }
}

fun MediaController.scrub(delta: Long) {
    if (isCurrentMediaItemSeekable && duration > 0) {
        seekTo((currentPosition + delta).coerceIn(0, duration))
    }
}
