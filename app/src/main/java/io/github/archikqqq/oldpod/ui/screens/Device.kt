package io.github.archikqqq.oldpod.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeContent
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import io.github.archikqqq.oldpod.ui.theme.Bezel
import io.github.archikqqq.oldpod.ui.theme.DeviceStyle
import io.github.archikqqq.oldpod.ui.theme.IPodTokens
import io.github.archikqqq.oldpod.ui.theme.MaterialPart
import io.github.archikqqq.oldpod.ui.theme.matte
import io.github.archikqqq.oldpod.ui.theme.rim
import io.github.archikqqq.oldpod.ui.wheel.ClickWheel
import io.github.archikqqq.oldpod.ui.wheel.WheelKey

@Composable
fun Device(
    style: DeviceStyle,
    onStep: (Int, Double) -> Unit,
    onTap: (WheelKey) -> Unit,
    onHold: (WheelKey) -> Unit,
    onRelease: () -> Unit,
    lcd: @Composable (Modifier) -> Unit,
) {
    val body = style[MaterialPart.BODY].color
    Box(Modifier.fillMaxSize().matte(body, glossy = true).border(IPodTokens.RimWidth.dp, rim(body), RectangleShape)) {
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeContent)) {
            val wide = maxWidth > maxHeight * 1.15f
            val ratio = IPodTokens.LcdHeight / IPodTokens.LcdWidth
            val lcdWidth = if (wide) minOf(maxWidth * .50f, maxHeight * .90f / ratio)
                else minOf(maxWidth * IPodTokens.LcdWidthRatio, maxHeight * .49f / ratio)
            val wheel = if (wide) minOf(maxWidth * .40f, maxHeight * .88f)
                else minOf(maxWidth * IPodTokens.WheelWidthRatio, maxHeight - lcdWidth * ratio - 16.dp)
            val glass = CutCornerShape(8.dp)
            val display = Modifier.size(lcdWidth, lcdWidth * ratio).clip(glass).background(Bezel)
                .border(IPodTokens.RimWidth.dp, rim(Bezel, inset = true), glass)
            if (wide) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically) {
                    lcd(display)
                    ClickWheel(wheel, style, onStep, onTap, onHold, onRelease)
                }
            } else {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly,
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    lcd(display)
                    ClickWheel(wheel.coerceAtLeast(0.dp), style, onStep, onTap, onHold, onRelease)
                }
            }
        }
    }
}
