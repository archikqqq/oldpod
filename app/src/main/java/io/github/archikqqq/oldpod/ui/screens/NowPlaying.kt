package io.github.archikqqq.oldpod.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.archikqqq.oldpod.service.playback.Playback
import io.github.archikqqq.oldpod.data.media.rememberArtwork
import io.github.archikqqq.oldpod.ui.coverflow.CoverFace
import io.github.archikqqq.oldpod.ui.theme.Accent
import io.github.archikqqq.oldpod.ui.theme.IPodTokens
import io.github.archikqqq.oldpod.ui.theme.PodText
import java.util.Locale

enum class WheelMode { VOLUME, SCRUB, RATING }

@Composable
fun NowPlaying(
    playback: Playback,
    mode: WheelMode,
    rating: Int,
    volume: Int,
    maxVolume: Int,
    showVolume: Boolean,
    holdingScrub: Boolean,
) {
    if (playback.count == 0) {
        Box(Modifier.fillMaxWidth().fillMaxHeight().padding(10.dp), contentAlignment = Alignment.Center) {
            PodText("Select a song from your library", align = TextAlign.Center, lines = 2)
        }
        return
    }

    Column(Modifier.fillMaxWidth().fillMaxHeight().padding(horizontal = 13.dp, vertical = 10.dp)) {
        PodText("${playback.index} of ${playback.count}", color = Accent, size = 14, numbers = true, bold = true)
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.CenterStart) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                CoverFace(rememberArtwork(playback.artwork), Modifier.size(IPodTokens.ArtworkSize.dp))
                Spacer(Modifier.width(13.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    PodText(playback.title, Modifier.fillMaxWidth(), size = 20, bold = true, marquee = true)
                    PodText(playback.artist, size = 15)
                    PodText(playback.album, color = Accent, size = 14)
                    if (playback.error) PodText("Unable to play this song", color = Color(0xFFA63236), size = 12)
                    else if (playback.buffered) PodText("Loading…", size = 12)
                }
            }
        }
        val visibleMode = if (holdingScrub) WheelMode.SCRUB else mode
        when {
            visibleMode == WheelMode.RATING -> {
                Box(Modifier.fillMaxWidth().height(29.dp).semantics { contentDescription = "Rating: $rating of 5" },
                    contentAlignment = Alignment.Center) {
                    PodText("★".repeat(rating) + "☆".repeat(5 - rating), color = Accent, size = 18)
                }
            }
            visibleMode == WheelMode.VOLUME && showVolume -> {
                PodText("Volume", Modifier.fillMaxWidth(), size = 10, align = TextAlign.Center)
                ProgressMeter(volume.toFloat() / maxVolume.coerceAtLeast(1), false)
            }
            else -> {
                val duration = playback.duration
                ProgressMeter(if (duration > 0) playback.elapsed.toFloat() / duration else 0f, visibleMode == WheelMode.SCRUB)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    PodText(formatTime(playback.elapsed), size = 11, numbers = true)
                    PodText("-${formatTime((duration - playback.elapsed).coerceAtLeast(0))}", size = 11, numbers = true)
                }
            }
        }
    }
}

private fun formatTime(milliseconds: Long): String {
    val seconds = milliseconds / 1000
    return if (seconds >= 3600) String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
        else String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60)
}

@Composable
private fun ProgressMeter(value: Float, diamond: Boolean) {
    Canvas(Modifier.fillMaxWidth().height(13.dp)) {
        val left = if (diamond) 5.dp.toPx() else 0f
        val width = (size.width - left * 2).coerceAtLeast(0f)
        val height = 6.dp.toPx()
        val y = (size.height - height) / 2f
        val x = left + width * value.coerceIn(0f, 1f)
        drawRect(Color(0xFF9EADBA), Offset(left, y), Size(width, height))
        drawRect(Brush.verticalGradient(listOf(Color(0xFF52A48F), Accent), y, y + height),
            Offset(left, y), Size(x - left, height))
        drawLine(Color(0xFF647685), Offset(left, y), Offset(left + width, y), 1f)
        if (diamond) {
            val radius = 4.dp.toPx()
            val middle = size.height / 2
            drawPath(Path().apply {
                moveTo(x, middle - radius)
                lineTo(x + radius, middle)
                lineTo(x, middle + radius)
                lineTo(x - radius, middle)
                close()
            }, Accent)
        }
    }
}
