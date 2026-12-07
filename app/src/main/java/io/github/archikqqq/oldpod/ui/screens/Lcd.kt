package io.github.archikqqq.oldpod.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.archikqqq.oldpod.ui.theme.Bezel
import io.github.archikqqq.oldpod.ui.theme.LcdInk
import io.github.archikqqq.oldpod.ui.theme.LcdPaper
import io.github.archikqqq.oldpod.ui.theme.PodText
import io.github.archikqqq.oldpod.ui.theme.Selection
import kotlin.math.ceil

internal val Divider = Color(0xFFD8E1E9)

@Composable
fun Lcd(
    title: String,
    battery: Int,
    playing: Boolean,
    scrubbing: Boolean,
    modifier: Modifier = Modifier,
    body: @Composable ColumnScope.() -> Unit,
) {
    val glass = RoundedCornerShape(3.dp)
    Column(modifier.clip(RoundedCornerShape(6.dp)).background(Bezel)
        .border(1.dp, Brush.verticalGradient(listOf(Color(0xFF464853), Color(0xFF67676B))), RoundedCornerShape(6.dp))
        .padding(7.dp).clip(glass).background(LcdPaper).drawWithContent {
            drawContent()
            val depth = 4.dp.toPx()
            drawRect(Brush.verticalGradient(listOf(Bezel.copy(alpha = .36f), Color.Transparent), endY = depth),
                size = Size(size.width, depth))
            drawRect(Brush.horizontalGradient(listOf(Bezel.copy(alpha = .25f), Color.Transparent), endX = depth),
                size = Size(depth, size.height))
        },
    ) {
        Box(Modifier.fillMaxWidth().height(29.dp)
            .background(Brush.verticalGradient(listOf(Color(0xFFF9FCFC), Color(0xFFD3DFE8))))
            .drawWithContent {
                drawContent()
                drawLine(Color(0xFF9AAAB8), Offset(0f, size.height - 1), Offset(size.width, size.height - 1))
            }.padding(horizontal = 7.dp),
        ) {
            val state = when {
                scrubbing -> "Перемотка"
                playing -> "Воспроизведение"
                else -> "Пауза"
            }
            StatusGlyph(playing, scrubbing, Modifier.align(Alignment.CenterStart).semantics { contentDescription = state })
            PodText(title, Modifier.fillMaxWidth().align(Alignment.Center).padding(horizontal = 46.dp),
                size = 14, bold = true, align = TextAlign.Center)
            Battery(battery, Modifier.align(Alignment.CenterEnd))
        }
        body()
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
        }, LcdInk)
        when {
            scrub -> { triangle(0f, size.width * .42f); triangle(size.width * .43f, size.width * .42f) }
            playing -> triangle(0f, size.width * .5f)
            else -> {
                drawRect(LcdInk, Offset.Zero, Size(size.width * .13f, size.height))
                drawRect(LcdInk, Offset(size.width * .26f, 0f), Size(size.width * .13f, size.height))
            }
        }
    }
}

@Composable
private fun Battery(percent: Int, modifier: Modifier) {
    Row(modifier.semantics { contentDescription = "Батарея $percent%" },
        horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        PodText("$percent%", size = 9, numbers = true)
        Canvas(Modifier.size(20.dp, 10.dp)) {
            val unit = size.width / 20
            val stroke = unit
            drawRect(LcdInk, Offset(stroke / 2, stroke / 2), Size(17 * unit, size.height - stroke), style = Stroke(stroke))
            drawRect(LcdInk, Offset(18 * unit, size.height * .28f), Size(2 * unit, size.height * .44f))
            val bars = ceil(percent / 25f).toInt()
            val ink = if (percent <= 15) Color(0xFFA63236) else Color(0xFF456B54)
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
    compact: Boolean = false,
    empty: String = "Список пуст",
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
    LazyColumn(modifier, state = state, userScrollEnabled = false) {
        itemsIndexed(rows) { index, row ->
            val highlighted = index == selection
            val ink = if (highlighted) Color.White else LcdInk
            Row(
                Modifier.fillMaxWidth().height(if (row.detail != null) 38.dp else if (compact) 24.dp else 31.dp)
                    .then(if (highlighted) Modifier.background(Selection) else Modifier)
                    .semantics { selected = highlighted }
                    .drawWithContent {
                        drawContent()
                        if (!highlighted) drawLine(Divider, Offset(0f, size.height - 1), Offset(size.width, size.height - 1))
                    }.padding(horizontal = if (compact) 6.dp else 10.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                row.swatch?.let { Box(Modifier.size(12.dp).background(it).border(1.dp, Bezel.copy(alpha = .55f))) }
                Column(Modifier.weight(1f)) {
                    PodText(row.label, color = ink, size = if (compact) 12 else 14, bold = highlighted)
                    row.detail?.let { PodText(it, color = ink.copy(alpha = .83f), size = 11) }
                }
                if (row.opens) PodText("›", color = ink, size = 17, bold = true)
            }
        }
    }
}
