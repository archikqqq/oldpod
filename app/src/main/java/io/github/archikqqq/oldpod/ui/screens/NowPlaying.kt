package io.github.archikqqq.oldpod.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.archikqqq.oldpod.service.playback.Playback
import io.github.archikqqq.oldpod.ui.coverflow.CoverWithReflection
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
            PodText("Выберите трек в медиатеке", align = TextAlign.Center, lines = 2)
        }
        return
    }

    Column(Modifier.fillMaxWidth().fillMaxHeight().padding(horizontal = 10.dp, vertical = 7.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val side = minOf(maxWidth * .42f, maxHeight / 1.24f)
            Row(Modifier.fillMaxWidth().align(Alignment.Center), verticalAlignment = Alignment.CenterVertically) {
                CoverWithReflection(playback.artwork, Modifier.size(side, side * 1.24f).graphicsLayer {
                    rotationY = 13f
                    cameraDistance = 11 * density * 72
                })
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    PodText("${playback.index} из ${playback.count}", size = 10, numbers = true)
                    PodText(playback.title, size = 15, bold = true, lines = 2)
                    PodText(playback.artist, size = 12)
                    PodText(playback.album, color = Color(0xFF536574), size = 11)
                    if (playback.error) PodText("Не удалось открыть трек", color = Color(0xFFA63236), size = 10)
                    else if (playback.buffered) PodText("Загрузка…", size = 10)
                }
            }
        }
        val visibleMode = if (holdingScrub) WheelMode.SCRUB else mode
        when {
            visibleMode == WheelMode.RATING -> {
                Box(Modifier.fillMaxWidth().height(29.dp).semantics { contentDescription = "Оценка $rating из 5" },
                    contentAlignment = Alignment.Center) {
                    PodText("★".repeat(rating) + "☆".repeat(5 - rating), color = Color(0xFF285F93), size = 18)
                }
            }
            visibleMode == WheelMode.VOLUME && showVolume -> {
                PodText("Громкость", Modifier.fillMaxWidth(), size = 10, align = TextAlign.Center)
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
        drawRect(Brush.verticalGradient(listOf(Color(0xFFB7DDFB), Color(0xFF3977B5)), y, y + height),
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
            }, Color(0xFF285F93))
        }
    }
}
