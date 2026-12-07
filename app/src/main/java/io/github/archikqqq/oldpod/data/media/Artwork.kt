package io.github.archikqqq.oldpod.data.media

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

private data class Artwork(val image: ImageBitmap?)
private val artworkCache = LruCache<Uri, Artwork>(64)
private val decoders = Semaphore(2)

@Composable
fun rememberArtwork(uri: Uri?): ImageBitmap? {
    val context = LocalContext.current.applicationContext
    val result = key(uri) {
        produceState(uri?.let(artworkCache::get)) {
            value = uri?.let { loadArtwork(context, it) }
        }.value
    }
    return result?.image
}

private suspend fun loadArtwork(context: Context, uri: Uri): Artwork = withContext(Dispatchers.IO) {
    artworkCache.get(uri) ?: decoders.withPermit {
        artworkCache.get(uri) ?: Artwork(decodeArtwork(context, uri)).also { artworkCache.put(uri, it) }
    }
}

private fun decodeArtwork(context: Context, uri: Uri): ImageBitmap? {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        val data = retriever.embeddedPicture ?: return null
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(data, 0, data.size, options)
        var sample = 1
        while (maxOf(options.outWidth, options.outHeight) / sample > 512) sample *= 2
        options.inSampleSize = sample
        options.inJustDecodeBounds = false
        BitmapFactory.decodeByteArray(data, 0, data.size, options)?.asImageBitmap()
    } catch (_: RuntimeException) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}
