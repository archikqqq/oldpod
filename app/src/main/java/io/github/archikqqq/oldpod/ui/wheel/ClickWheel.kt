package io.github.archikqqq.oldpod.ui.wheel

import android.media.AudioAttributes
import android.media.SoundPool
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.archikqqq.oldpod.R
import io.github.archikqqq.oldpod.ui.theme.DarkEdge
import io.github.archikqqq.oldpod.ui.theme.DeviceStyle
import io.github.archikqqq.oldpod.ui.theme.Feedback
import io.github.archikqqq.oldpod.ui.theme.LightEdge
import io.github.archikqqq.oldpod.ui.theme.MaterialPart
import io.github.archikqqq.oldpod.ui.theme.PodText
import io.github.archikqqq.oldpod.ui.theme.matte
import kotlin.math.PI
import kotlin.math.atan2

enum class WheelKey(val label: String) {
    MENU("Назад"), SELECT("Выбрать"), PLAY("Воспроизведение / пауза"),
    PREVIOUS("Предыдущий трек"), NEXT("Следующий трек"),
}

private const val CenterRatio = 0.36f

@Composable
fun ClickWheel(
    diameter: Dp,
    style: DeviceStyle,
    onStep: (Int) -> Unit,
    onTap: (WheelKey) -> Unit,
    onHold: (WheelKey) -> Unit,
    onRelease: () -> Unit,
) {
    val wheel = style[MaterialPart.WHEEL]
    val center = style[MaterialPart.CENTER]
    val tick = rememberClick()
    val view = LocalView.current
    val step by rememberUpdatedState<(Int) -> Unit> { direction ->
        if (style[Feedback.HAPTIC]) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        if (style[Feedback.SOUND]) tick.play()
        onStep(direction)
    }
    val tap by rememberUpdatedState(onTap)
    val hold by rememberUpdatedState(onHold)
    val release by rememberUpdatedState(onRelease)

    Box(
        Modifier.size(diameter).clip(CircleShape).matte(wheel.color)
            .border(1.dp, Brush.verticalGradient(listOf(DarkEdge.copy(alpha = .7f), LightEdge)), CircleShape)
            .semantics {
                contentDescription = "Колёсико"
                customActions = WheelKey.entries.map { key -> CustomAccessibilityAction(key.label) { tap(key); true } } +
                    listOf(
                        CustomAccessibilityAction("Вверх") { step(-1); true },
                        CustomAccessibilityAction("Вниз") { step(1); true },
                        CustomAccessibilityAction("Главное меню") { hold(WheelKey.MENU); true },
                    )
            }
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (event.key) {
                    Key.DirectionUp -> step(-1)
                    Key.DirectionDown -> step(1)
                    Key.DirectionCenter, Key.Enter, Key.Spacebar -> tap(WheelKey.SELECT)
                    Key.DirectionLeft -> tap(WheelKey.PREVIOUS)
                    Key.DirectionRight -> tap(WheelKey.NEXT)
                    Key.Escape -> tap(WheelKey.MENU)
                    else -> return@onKeyEvent false
                }
                true
            }
            .focusable()
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    val origin = Offset(size.width / 2f, size.height / 2f)
                    val outer = minOf(origin.x, origin.y)
                    val inner = outer * CenterRatio
                    val start = down.position - origin
                    if (start.getDistance() >= outer) return@awaitEachGesture
                    down.consume()
                    val key = zone(start, inner)
                    val motion = WheelMotion(angle(start))
                    val longPress = key in listOf(WheelKey.MENU, WheelKey.PREVIOUS, WheelKey.NEXT)
                    var waiting = if (longPress) viewConfiguration.longPressTimeoutMillis else Long.MAX_VALUE
                    var held = false
                    var moved = false
                    var inRing = key != WheelKey.SELECT
                    try {
                        while (true) {
                            val event = if (waiting == Long.MAX_VALUE) awaitPointerEvent()
                                else withTimeoutOrNull(waiting) { awaitPointerEvent() }
                            if (event == null) {
                                held = true
                                hold(key)
                                waiting = if (key == WheelKey.MENU) Long.MAX_VALUE else 140
                                continue
                            }
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (change.isConsumed) break
                            val point = change.position - origin
                            val canRotate = key != WheelKey.SELECT && point.getDistance() in inner..outer
                            if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop ||
                                !canRotate && key != WheelKey.SELECT || zone(point, inner) != key && key == WheelKey.SELECT
                            ) {
                                moved = true
                                if (!held) waiting = Long.MAX_VALUE
                            }
                            if (!change.pressed) {
                                change.consume()
                                if (!held && !moved && zone(point, inner) == key) tap(key)
                                break
                            }
                            if (!held && canRotate) {
                                val degrees = angle(point)
                                if (!inRing) motion.resumeAt(degrees)
                                val detents = motion.move(degrees)
                                if (detents != 0) {
                                    moved = true
                                    waiting = Long.MAX_VALUE
                                    repeat(kotlin.math.abs(detents)) { step(if (detents > 0) 1 else -1) }
                                }
                            }
                            inRing = canRotate
                            if (!held && longPress && !moved) {
                                waiting = (down.uptimeMillis + viewConfiguration.longPressTimeoutMillis -
                                    change.uptimeMillis).coerceAtLeast(1)
                            }
                            change.consume()
                        }
                    } finally {
                        if (held) release()
                    }
                }
            },
    ) {
        PodText("MENU", Modifier.align(Alignment.TopCenter).padding(top = diameter * .105f),
            wheel.ink, 13, bold = true)
        WheelGlyph(WheelKey.PREVIOUS, wheel.ink, Modifier.align(Alignment.CenterStart).padding(start = diameter * .105f))
        WheelGlyph(WheelKey.NEXT, wheel.ink, Modifier.align(Alignment.CenterEnd).padding(end = diameter * .105f))
        WheelGlyph(WheelKey.PLAY, wheel.ink, Modifier.align(Alignment.BottomCenter).padding(bottom = diameter * .105f))

        Box(Modifier.align(Alignment.Center).size(diameter * CenterRatio).clip(CircleShape)
            .matte(center.color)
            .border(1.dp, Brush.verticalGradient(listOf(DarkEdge.copy(alpha = .88f), LightEdge.copy(alpha = .6f))), CircleShape))
    }
}

@Composable
private fun WheelGlyph(key: WheelKey, color: Color, modifier: Modifier) {
    Canvas(modifier.size(24.dp, 14.dp)) {
        val unit = size.width / 24f
        fun triangle(x: Float, direction: Float) {
            drawPath(Path().apply {
                moveTo(x * unit, 2 * unit)
                lineTo((x + direction * 7) * unit, size.height / 2)
                lineTo(x * unit, size.height - 2 * unit)
                close()
            }, color)
        }
        fun bar(x: Float) {
            drawRect(color, Offset(x * unit, 2 * unit), Size(2 * unit, size.height - 4 * unit))
        }
        when (key) {
            WheelKey.PREVIOUS -> { bar(3f); triangle(12f, -1f); triangle(19f, -1f) }
            WheelKey.NEXT -> { bar(19f); triangle(5f, 1f); triangle(12f, 1f) }
            WheelKey.PLAY -> { triangle(4f, 1f); bar(14f); bar(19f) }
            else -> Unit
        }
    }
}

private fun zone(point: Offset, inner: Float): WheelKey {
    if (point.getDistance() < inner) return WheelKey.SELECT
    return if (kotlin.math.abs(point.x) > kotlin.math.abs(point.y)) {
        if (point.x > 0) WheelKey.NEXT else WheelKey.PREVIOUS
    } else {
        if (point.y > 0) WheelKey.PLAY else WheelKey.MENU
    }
}

private fun angle(point: Offset) = atan2(point.y.toDouble(), point.x.toDouble()) * 180 / PI

private class MechanicalClick {
    private val pool = SoundPool.Builder().setMaxStreams(4)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
        .build()
    private var ready = false
    private var sample = 0

    fun load(context: android.content.Context) {
        pool.setOnLoadCompleteListener { _, _, status -> ready = status == 0 }
        sample = pool.load(context, R.raw.wheel_click, 1)
    }

    fun play() {
        if (ready) pool.play(sample, .64f, .64f, 1, 0, 1f)
    }

    fun release() = pool.release()
}

@Composable
private fun rememberClick(): MechanicalClick {
    val context = LocalContext.current
    val sound = remember { MechanicalClick() }
    DisposableEffect(sound) {
        sound.load(context)
        onDispose { sound.release() }
    }
    return sound
}
