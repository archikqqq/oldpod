package io.github.archikqqq.oldpod.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.archikqqq.oldpod.ui.theme.Bezel
import io.github.archikqqq.oldpod.ui.theme.Shadow
import io.github.archikqqq.oldpod.ui.theme.Accent
import io.github.archikqqq.oldpod.ui.theme.IPodTokens
import io.github.archikqqq.oldpod.ui.theme.LcdInk
import io.github.archikqqq.oldpod.ui.theme.LcdPaper
import io.github.archikqqq.oldpod.ui.theme.PodText
import io.github.archikqqq.oldpod.ui.theme.Selection
import kotlin.math.ceil

internal val Divider = Color(0xFFD7E1DE)
private val StatusInk = Color(0xFFF2F7F2)
internal data class BatteryState(val percent: Int, val charging: Boolean = false)

@Composable
internal fun Lcd(
    title: String,
    battery: BatteryState,
    playing: Boolean,
    scrubbing: Boolean,
    modifier: Modifier = Modifier,
    body: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints(modifier) {
        val scale = with(LocalDensity.current) { maxWidth.toPx() } / IPodTokens.LcdWidth
        if (scale <= 0f) return@BoxWithConstraints
        CompositionLocalProvider(LocalDensity provides Density(scale, fontScale = 1f)) {
            Column(Modifier.fillMaxSize().clipToBounds().background(LcdPaper).drawWithContent {
                drawContent()
                val depth = IPodTokens.RecessDepth.dp.toPx()
                val shade = listOf(Shadow.copy(alpha = .46f), Color.Transparent)
                drawRect(Brush.verticalGradient(shade, endY = depth), size = Size(size.width, depth))
                drawRect(Brush.horizontalGradient(shade, endX = depth), size = Size(depth, size.height))
                drawRect(Brush.linearGradient(listOf(Color.White.copy(alpha = .09f), Color.Transparent),
                    end = Offset(size.width * .61f, size.height * .76f)), blendMode = BlendMode.Screen)
            }) {
                Box(Modifier.fillMaxWidth().height(IPodTokens.StatusHeight.dp)
                    .background(Brush.horizontalGradient(listOf(Bezel, Accent, Bezel)))
                    .drawWithContent {
                        drawContent()
                        val line = 1.dp.toPx()
                        val bottom = size.height - line / 2
                        drawLine(Accent, Offset(0f, bottom), Offset(size.width, bottom), line)
                    }.padding(horizontal = 12.dp)) {
                    val state = when {
                        scrubbing -> "Seeking"
                        playing -> "Playing"
                        else -> "Paused"
                    }
                    StatusGlyph(playing, scrubbing,
                        Modifier.align(Alignment.CenterStart).semantics { contentDescription = state })
                    PodText(title, Modifier.fillMaxWidth().align(Alignment.Center).padding(horizontal = 46.dp),
                        color = StatusInk, size = 14, bold = true, align = TextAlign.Center)
                    Battery(battery, Modifier.align(Alignment.CenterEnd))
                }
                body()
            }
        }
    }
}

@Composable
private fun StatusGlyph(playing: Boolean, scrub: Boolean, modifier: Modifier) {
    Canvas(modifier.size(20.dp, 12.dp)) {
        fun triangle(x: Float, width: Float) = drawPath(Path().apply {
            moveTo(x, 0f)
            lineTo(x + width, size.height / 2)
            lineTo(x, size.height)
            close()
        }, StatusInk)
        when {
            scrub -> { triangle(0f, size.width * .42f); triangle(size.width * .43f, size.width * .42f) }
            playing -> triangle(0f, size.width * .5f)
            else -> {
                drawRect(StatusInk, Offset.Zero, Size(size.width * .13f, size.height))
                drawRect(StatusInk, Offset(size.width * .26f, 0f), Size(size.width * .13f, size.height))
            }
        }
    }
}

@Composable
private fun Battery(battery: BatteryState, modifier: Modifier) {
    val percent = battery.percent
    Row(modifier.semantics { contentDescription = if (battery.charging) "Battery $percent%, charging" else "Battery $percent%" },
        horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        PodText(if (battery.charging) "ϟ" else "$percent%", color = StatusInk, size = 10, numbers = true)
        Canvas(Modifier.size(20.dp, 10.dp)) {
            val unit = size.width / 20
            val stroke = unit
            drawRect(StatusInk, Offset(stroke / 2, stroke / 2), Size(17 * unit, size.height - stroke), style = Stroke(stroke))
            drawRect(StatusInk, Offset(18 * unit, size.height * .28f), Size(2 * unit, size.height * .44f))
            val bars = ceil(percent / 25f).toInt()
            val ink = if (percent <= 15) Color(0xFFA63236) else Color(0xFFA8E3B5)
            repeat(bars) { index ->
                drawRect(ink, Offset((2 + index * 3.5f) * unit, size.height * .22f),
                    Size(2.6f * unit, size.height * .56f))
            }
        }
    }
}

data class LcdRow(val label: String, val detail: String? = null, val swatch: Color? = null, val opens: Boolean = true)

@Composable
fun LcdList(
    rows: List<LcdRow>,
    selection: Int,
    modifier: Modifier = Modifier,
    empty: String = "No Music",
    fastScroll: Boolean = false,
) {
    if (rows.isEmpty()) {
        Box(modifier.fillMaxSize().padding(10.dp), contentAlignment = Alignment.Center) {
            PodText(empty, size = 13, lines = 3, align = TextAlign.Center)
        }
        return
    }
    val state = rememberLazyListState()
    LaunchedEffect(selection, rows.size) {
        if (selection !in rows.indices) return@LaunchedEffect
        val visible = state.layoutInfo.visibleItemsInfo
        when {
            visible.isEmpty() || selection < visible.first().index -> state.scrollToItem(selection)
            selection > visible.last().index -> {
                val fullRows = (state.layoutInfo.viewportSize.height / visible.first().size).coerceAtLeast(1)
                state.scrollToItem((selection - fullRows + 1).coerceAtLeast(0))
            }
            selection == visible.last().index &&
                visible.last().offset + visible.last().size > state.layoutInfo.viewportEndOffset -> {
                val fullRows = (state.layoutInfo.viewportSize.height / visible.first().size).coerceAtLeast(1)
                state.scrollToItem((selection - fullRows + 1).coerceAtLeast(0))
            }
        }
    }
    Box(modifier.background(LcdPaper)) {
        val overflowing = state.canScrollBackward || state.canScrollForward
        LazyColumn(Modifier.fillMaxSize().padding(end = if (overflowing) IPodTokens.ScrollbarWidth.dp else 0.dp),
            state = state, userScrollEnabled = false) {
            itemsIndexed(rows) { index, row ->
                val highlighted = index == selection
                val ink = if (highlighted) Color.White else LcdInk
                Row(
                    Modifier.fillMaxWidth().height(IPodTokens.RowHeight.dp)
                        .then(if (highlighted) Modifier.background(Selection) else Modifier)
                        .semantics { selected = highlighted }
                        .drawWithContent {
                            drawContent()
                            val line = 1.dp.toPx()
                            if (!highlighted) drawLine(Divider, Offset(0f, size.height - line / 2),
                                Offset(size.width, size.height - line / 2), line)
                        }.padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    row.swatch?.let { Box(Modifier.size(12.dp).background(it).border(1.dp, Bezel.copy(alpha = .55f))) }
                    PodText(row.label, Modifier.weight(1f), color = ink, size = IPodTokens.RowText, bold = highlighted)
                    row.detail?.let { PodText(it, Modifier.weight(.42f, fill = false),
                        color = ink.copy(alpha = .86f), size = 12, align = TextAlign.End) }
                    if (row.opens) PodText("›", color = ink, size = 17, bold = true)
                }
            }
        }
        if (overflowing) {
            Canvas(Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(IPodTokens.ScrollbarWidth.dp)) {
                val row = IPodTokens.RowHeight.dp.toPx()
                val content = row * rows.size
                val height = (size.height * size.height / content).coerceIn(0f, size.height)
                val scroll = state.firstVisibleItemIndex * row + state.firstVisibleItemScrollOffset
                val y = if (content > 0) size.height * scroll / content else 0f
                drawRect(Divider)
                drawRect(Accent, Offset(0f, y), Size(size.width, height))
            }
        }
        val letter = rows.getOrNull(selection)?.label?.firstOrNull()?.uppercase()
        if (fastScroll && letter != null) {
            Box(Modifier.align(Alignment.Center).size(48.dp).background(Bezel.copy(alpha = .92f)),
                contentAlignment = Alignment.Center) {
                PodText(letter, color = StatusInk, size = 30, bold = true)
            }
        }
    }
}
