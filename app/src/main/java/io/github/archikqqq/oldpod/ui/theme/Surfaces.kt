package io.github.archikqqq.oldpod.ui.theme

import android.graphics.Bitmap
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import kotlin.random.Random

val Desk = Color(0xFF282B31)
val Bezel = Color(0xFF18181B)
val LcdInk = Color(0xFF202C39)
val LightEdge = Color(0xFFF7F5F0)
val DarkEdge = Color(0xFF18181B)
val LcdPaper = Color(0xFFEDF1F3)
val Selection = Brush.horizontalGradient(listOf(Color(0xFF3A7BD5), Color(0xFF2B5876)))

object MatteGrain {
    private const val Size = 256
    private val image = run {
        val random = Random(31)
        val pixels = IntArray(Size * Size) {
            val gray = random.nextInt(20, 236)
            android.graphics.Color.rgb(gray, gray, gray)
        }
        Bitmap.createBitmap(pixels, Size, Size, Bitmap.Config.ARGB_8888).asImageBitmap()
    }
    val brush = ShaderBrush(ImageShader(image, TileMode.Repeated, TileMode.Repeated))

    fun warmUp() = Unit
}

fun Modifier.matte(color: Color) = drawWithCache {
    val light = Brush.verticalGradient(listOf(
        LightEdge.copy(alpha = 0.21f), LightEdge.copy(alpha = 0.05f),
        Color.Transparent, DarkEdge.copy(alpha = 0.18f),
    ))
    val edge = Brush.verticalGradient(listOf(LightEdge.copy(alpha = 0.58f), DarkEdge.copy(alpha = 0.62f)))
    onDrawWithContent {
        drawRect(color)
        drawRect(MatteGrain.brush, alpha = 0.06f, blendMode = BlendMode.Overlay)
        drawRect(light)
        drawLine(edge, Offset(0.75f, 0f), Offset(0.75f, size.height), 1.5f)
        drawLine(edge, Offset(size.width - 0.75f, 0f), Offset(size.width - 0.75f, size.height), 1.5f)
        drawContent()
    }
}

@Composable
fun PodText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = LcdInk,
    size: Int = 14,
    bold: Boolean = false,
    numbers: Boolean = false,
    align: TextAlign = TextAlign.Start,
    lines: Int = 1,
) {
    BasicText(
        text, modifier,
        style = TextStyle(
            color = color, fontSize = size.sp, lineHeight = (size + 3).sp,
            fontFamily = FontFamily.SansSerif,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            letterSpacing = (-0.25).sp, fontFeatureSettings = if (numbers) "tnum" else null,
            textAlign = align,
        ),
        maxLines = lines, overflow = TextOverflow.Ellipsis,
    )
}
