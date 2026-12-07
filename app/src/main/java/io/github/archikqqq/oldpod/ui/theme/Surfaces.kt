package io.github.archikqqq.oldpod.ui.theme

import android.graphics.Bitmap
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.basicMarquee
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.MarqueeSpacing
import io.github.archikqqq.oldpod.R
import kotlin.random.Random

val Bezel = Color(0xFF202428)
val LcdInk = Color(0xFF101012)
val Shadow = Color(0xFF060608)
val LcdPaper = Color(0xFFFBFCFA)
val Accent = Color(0xFF1E645B)
val Selection = Brush.horizontalGradient(listOf(Color(0xFF185B51), Color(0xFF30796C)))

private val sourceSans = FontFamily(
    Font(R.font.source_sans_3_regular),
    Font(R.font.source_sans_3_semibold, FontWeight.SemiBold),
)

object MatteGrain {
    private const val Size = IPodTokens.GrainSize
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

fun rim(color: Color, inset: Boolean = false): Brush {
    val light = lerp(color, Color.White, .62f)
    val dark = lerp(color, Shadow, .44f)
    return Brush.linearGradient(if (inset) listOf(dark, color, light) else listOf(light, color, dark))
}

fun Modifier.matte(
    color: Color,
    glossy: Boolean = false,
    centerButton: Boolean = false,
    pressed: Boolean = false,
) = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithCache {
    val lit = lerp(color, Color.White, if (glossy) .6f else .26f)
    val dark = lerp(color, Shadow, if (pressed) .55f else .21f)
    val light = if (centerButton) {
        Brush.radialGradient(listOf(lit, color, dark), Offset(size.width * .31f, size.height * .25f),
            radius = size.minDimension * .83f)
    } else {
        Brush.linearGradient(listOf(lit, color, dark))
    }
    val grainBlend = if (color.luminance() < .18f) BlendMode.Softlight else BlendMode.Multiply
    val innerShadow = Brush.verticalGradient(listOf(Shadow.copy(alpha = .46f), Color.Transparent),
        endY = 9.dp.toPx())
    onDrawWithContent {
        drawRect(light)
        drawRect(MatteGrain.brush, alpha = IPodTokens.GrainAlpha, blendMode = grainBlend)
        if (pressed) drawRect(innerShadow)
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
    marquee: Boolean = false,
) {
    BasicText(
        text, if (marquee) modifier.basicMarquee(
            iterations = Int.MAX_VALUE,
            initialDelayMillis = IPodTokens.MarqueePause,
            repeatDelayMillis = IPodTokens.MarqueePause,
            velocity = IPodTokens.MarqueeSpeed.dp,
            spacing = MarqueeSpacing(IPodTokens.MarqueeGap.dp),
        ) else modifier,
        style = TextStyle(
            color = color, fontSize = size.sp, lineHeight = (size + 3).sp,
            fontFamily = sourceSans,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
            letterSpacing = (-0.25).sp, fontFeatureSettings = if (numbers) "tnum" else null,
            textAlign = align,
        ),
        maxLines = lines, overflow = TextOverflow.Ellipsis,
    )
}
