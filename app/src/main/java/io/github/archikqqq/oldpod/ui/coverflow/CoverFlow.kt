package io.github.archikqqq.oldpod.ui.coverflow

import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.github.archikqqq.oldpod.data.media.Album
import io.github.archikqqq.oldpod.data.media.rememberArtwork
import io.github.archikqqq.oldpod.ui.theme.PodText
import kotlin.math.abs
import kotlin.math.floor

private val FlowTop = Color(0xFF333842)
private val FlowFloor = Color(0xFF24262C)
private val FlowText = Color(0xFFEAEAF0)

@Composable
fun CoverFlow(
    albums: List<Album>,
    selected: Int,
    modifier: Modifier = Modifier,
    preview: Boolean = false,
) {
    val page by animateFloatAsState(selected.toFloat(), tween(270), label = "Cover Flow position")
    val album = albums.getOrNull(selected)
    BoxWithConstraints(modifier.clipToBounds().background(Brush.verticalGradient(listOf(FlowTop, FlowFloor)))) {
        val side = minOf(maxWidth * if (preview) .58f else .43f, maxHeight * if (preview) .60f else .54f)
        if (album == null) {
            CoverWithReflection(null, Modifier.align(Alignment.Center).size(side, side * 1.24f))
            return@BoxWithConstraints
        }
        val visibleCenter = floor(page).toInt()
        val first = (visibleCenter - 3).coerceAtLeast(0)
        val last = (visibleCenter + 4).coerceAtMost(albums.lastIndex)
        for (index in first..last) {
            key(albums[index].cover) {
                val offset = index - page
                val distance = abs(offset)
                CoverWithReflection(
                    albums[index].cover,
                    Modifier.align(if (preview) Alignment.Center else Alignment.TopCenter)
                        .padding(top = if (preview) 0.dp else 10.dp)
                        .size(side, side * 1.24f)
                        .zIndex(-distance)
                        .graphicsLayer {
                            val angle = offset.coerceIn(-1f, 1f)
                            rotationY = -angle * 60f
                            scaleX = 1f - distance.coerceAtMost(3f) * .075f
                            scaleY = scaleX
                            translationX = side.toPx() * (angle * .65f + (offset - angle) * .29f)
                            cameraDistance = 11 * density * 72
                        },
                )
            }
        }
        if (!preview) {
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp)) {
                PodText(album.title, Modifier.fillMaxWidth(), FlowText, 15, bold = true, align = TextAlign.Center)
                PodText(album.artist, Modifier.fillMaxWidth(), Color(0xFFC1CBD5), 12, align = TextAlign.Center)
            }
        }
    }
}

@Composable
fun CoverWithReflection(uri: Uri?, modifier: Modifier = Modifier) {
    val artwork = rememberArtwork(uri)
    BoxWithConstraints(modifier.clipToBounds()) {
        val side = minOf(maxWidth, maxHeight / 1.24f)
        Column(Modifier.align(Alignment.TopCenter).size(side, side * 1.24f)) {
            CoverFace(artwork, Modifier.size(side))
            Box(Modifier.fillMaxWidth().height(side * .24f).clipToBounds()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithCache {
                    val fade = Brush.verticalGradient(listOf(Color.White.copy(alpha = .30f), Color.Transparent))
                    onDrawWithContent {
                        drawContent()
                        drawRect(fade, blendMode = BlendMode.DstIn)
                    }
                },
            ) {
                CoverFace(artwork, Modifier.layout { measurable, constraints ->
                    val pixels = side.roundToPx()
                    val cover = measurable.measure(Constraints.fixed(pixels, pixels))
                    layout(constraints.constrainWidth(pixels), constraints.constrainHeight(pixels)) { cover.place(0, 0) }
                }.graphicsLayer { scaleY = -1f })
            }
        }
    }
}

@Composable
private fun CoverFace(art: androidx.compose.ui.graphics.ImageBitmap?, modifier: Modifier) {
    if (art != null) {
        Image(art, null, modifier, contentScale = ContentScale.Crop)
    } else {
        Canvas(modifier.background(Brush.linearGradient(listOf(Color(0xFF647F96), Color(0xFF304558))))) {
            val width = size.width
            val height = size.height
            val ink = Color(0xFFE2EDF4)
            for (ring in 1..3) {
                drawCircle(ink.copy(alpha = .12f), width * (.16f + .085f * ring),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width * .008f))
            }
            drawPath(Path().apply {
                moveTo(width * .49f, height * .64f)
                lineTo(width * .49f, height * .32f)
                lineTo(width * .69f, height * .27f)
                lineTo(width * .69f, height * .36f)
                lineTo(width * .55f, height * .40f)
                lineTo(width * .55f, height * .64f)
                close()
            }, ink)
            drawOval(ink, androidx.compose.ui.geometry.Offset(width * .36f, height * .58f),
                androidx.compose.ui.geometry.Size(width * .19f, height * .13f))
        }
    }
}
