package io.github.archikqqq.oldpod.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import io.github.archikqqq.oldpod.ui.theme.DarkEdge
import io.github.archikqqq.oldpod.ui.theme.Desk
import io.github.archikqqq.oldpod.ui.theme.DeviceStyle
import io.github.archikqqq.oldpod.ui.theme.LightEdge
import io.github.archikqqq.oldpod.ui.theme.MaterialPart
import io.github.archikqqq.oldpod.ui.theme.matte
import io.github.archikqqq.oldpod.ui.wheel.ClickWheel
import io.github.archikqqq.oldpod.ui.wheel.WheelKey

@Composable
fun Device(
    style: DeviceStyle,
    modifier: Modifier,
    onStep: (Int) -> Unit,
    onTap: (WheelKey) -> Unit,
    onHold: (WheelKey) -> Unit,
    onRelease: () -> Unit,
    lcd: @Composable (Modifier) -> Unit,
) {
    BoxWithConstraints(
        modifier.fillMaxSize().background(Desk).padding(10.dp),
        contentAlignment = Alignment.Center,
    ) {
        val landscape = maxWidth > maxHeight * 1.20f
        val chassisWidth = minOf(maxWidth, if (landscape) 660.dp else 410.dp)
        val chassisHeight = minOf(maxHeight, if (landscape) 365.dp else 670.dp)
        val edge = CutCornerShape(15.dp)
        val enclosure = Modifier.width(chassisWidth).height(chassisHeight).clip(edge)
            .matte(style[MaterialPart.BODY].color)
            .border(1.dp, Brush.verticalGradient(listOf(LightEdge.copy(alpha = .85f), DarkEdge)), edge)
            .padding(12.dp)
        if (landscape) {
            val wheel = minOf(chassisHeight - 45.dp, chassisWidth * .40f, 255.dp)
            Row(enclosure, horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                lcd(Modifier.weight(1f).height(minOf(chassisHeight - 24.dp, 280.dp)))
                ClickWheel(wheel, style, onStep, onTap, onHold, onRelease)
            }
        } else {
            val wheel = minOf(chassisWidth * .76f, chassisHeight * .48f, 290.dp)
            Column(enclosure, horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)) {
                lcd(Modifier.width(chassisWidth - 24.dp).weight(1f))
                Box(Modifier.height(wheel + minOf(45.dp, chassisHeight * .07f)),
                    contentAlignment = Alignment.Center) {
                    ClickWheel(wheel, style, onStep, onTap, onHold, onRelease)
                }
            }
        }
    }
}
