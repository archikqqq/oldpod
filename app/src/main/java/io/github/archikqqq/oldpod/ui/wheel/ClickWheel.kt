package io.github.archikqqq.oldpod.ui.wheel

import android.media.AudioAttributes
import android.media.SoundPool
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.archikqqq.oldpod.ui.theme.DeviceStyle
import io.github.archikqqq.oldpod.ui.theme.Feedback
import io.github.archikqqq.oldpod.ui.theme.IPodTokens
import io.github.archikqqq.oldpod.ui.theme.rim
import io.github.archikqqq.oldpod.ui.theme.MaterialPart
import io.github.archikqqq.oldpod.ui.theme.PodText
import io.github.archikqqq.oldpod.ui.theme.matte
import kotlin.math.PI
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.exp
import kotlin.math.sin

enum class WheelKey(val label: String) {
    MENU("Back"), SELECT("Select"), PLAY("Play / Pause"),
    PREVIOUS("Previous track"), NEXT("Next track"),
}

private const val CenterRatio = IPodTokens.CenterRatio

@Composable
fun ClickWheel(
    diameter: Dp,
    style: DeviceStyle,
    onStep: (Int, Double) -> Unit,
    onTap: (WheelKey) -> Unit,
    onHold: (WheelKey) -> Unit,
    onRelease: () -> Unit,
) {
    val wheel = style[MaterialPart.WHEEL]
    val center = style[MaterialPart.CENTER]
    val tick = rememberClick()
    val view = LocalView.current
    var pressing by remember { mutableStateOf<WheelKey?>(null) }
    var lastFeedback by remember { mutableLongStateOf(-IPodTokens.FeedbackInterval) }
    val step by rememberUpdatedState<(Int, Double) -> Unit> { detents, velocity ->
        val now = SystemClock.uptimeMillis()
        if (now - lastFeedback >= IPodTokens.FeedbackInterval) {
            lastFeedback = now
            if (style[Feedback.HAPTIC]) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            if (style[Feedback.SOUND]) tick.play()
        }
        onStep(detents, velocity)
    }
    val tap by rememberUpdatedState(onTap)
    val hold by rememberUpdatedState(onHold)
    val release by rememberUpdatedState(onRelease)

    Box(
        Modifier.size(diameter)
            .offset {
                val shifted = pressing != null && pressing != WheelKey.SELECT
                IntOffset(0, if (shifted) IPodTokens.PressShift.dp.roundToPx() else 0)
            }
            .clip(CircleShape).matte(wheel.color, pressed = pressing != null && pressing != WheelKey.SELECT)
            .border(IPodTokens.GrooveWidth.dp, rim(wheel.color, inset = true), CircleShape)
            .semantics {
                contentDescription = "Click Wheel"
                customActions = WheelKey.entries.map { key -> CustomAccessibilityAction(key.label) { tap(key); true } } +
                    listOf(
                        CustomAccessibilityAction("Up") { step(-1, 0.0); true },
                        CustomAccessibilityAction("Down") { step(1, 0.0); true },
                        CustomAccessibilityAction("Main Menu") { hold(WheelKey.MENU); true },
                    )
            }
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (event.key) {
                    Key.DirectionUp -> step(-1, 0.0)
                    Key.DirectionDown -> step(1, 0.0)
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
                    var motion = WheelMotion(angle(start), down.uptimeMillis)
                    pressing = key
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
                                waiting = if (key == WheelKey.MENU) Long.MAX_VALUE else IPodTokens.SeekRepeatMillis
                                continue
                            }
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (change.isConsumed) break
                            val point = change.position - origin
                            val canRotate = key != WheelKey.SELECT && point.getDistance() in inner..outer
                            if ((!canRotate && key != WheelKey.SELECT) ||
                                (key == WheelKey.SELECT && zone(point, inner) != key)
                            ) {
                                moved = true
                                if (!held) waiting = Long.MAX_VALUE
                            }
                            if (!held && canRotate) {
                                val raw = angle(point)
                                if (!inRing) motion = WheelMotion(raw, change.uptimeMillis)
                                val detents = motion.move(raw, change.uptimeMillis)
                                if (detents != 0) {
                                    moved = true
                                    pressing = null
                                    waiting = Long.MAX_VALUE
                                    step(detents, motion.velocity)
                                }
                            }
                            if (!change.pressed) {
                                change.consume()
                                if (!held && !moved && zone(point, inner) == key) tap(key)
                                break
                            }
                            inRing = canRotate
                            if (!held && longPress && !moved) {
                                waiting = (down.uptimeMillis + viewConfiguration.longPressTimeoutMillis -
                                    change.uptimeMillis).coerceAtLeast(1)
                            }
                            change.consume()
                        }
                    } finally {
                        pressing = null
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

        Canvas(Modifier.matchParentSize()) {
            val radius = size.minDimension * .455f
            repeat(24) { index ->
                val angle = index * PI / 12
                val end = Offset((radius * sin(angle)).toFloat(), (-radius * kotlin.math.cos(angle)).toFloat())
                val length = if (index % 6 == 0) .945f else .975f
                drawLine(wheel.ink.copy(alpha = .60f), this.center + end * length, this.center + end, 1.dp.toPx())
            }
        }
        Box(Modifier.align(Alignment.Center).size(diameter * CenterRatio)
            .offset { IntOffset(0, if (pressing == WheelKey.SELECT) IPodTokens.PressShift.dp.roundToPx() else 0) }
            .clip(CircleShape).matte(center.color, centerButton = true, pressed = pressing == WheelKey.SELECT)
            .border(IPodTokens.GrooveWidth.dp, rim(center.color), CircleShape))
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

private fun angle(point: Offset) = wheelStep(point.x.toDouble(), point.y.toDouble())

private class MechanicalClick {
    private val pool = SoundPool.Builder().setMaxStreams(1)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
        .build()
    private var ready = false
    private var sample = 0

    fun load(context: android.content.Context) {
        pool.setOnLoadCompleteListener { _, _, status -> ready = status == 0 }
        val file = File(context.cacheDir, "wheel-tick-v02.wav")
        sample = runCatching {
            if (!file.isFile) file.writeBytes(clickWave())
            pool.load(file.path, 1)
        }.getOrDefault(0)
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

private fun clickWave(): ByteArray {
    val rate = IPodTokens.SampleRate
    val count = (rate * IPodTokens.SampleSeconds).toInt()
    val pcmBytes = count * 2
    return ByteBuffer.allocate(44 + pcmBytes).order(ByteOrder.LITTLE_ENDIAN).apply {
        put("RIFF".toByteArray())
        putInt(36 + pcmBytes)
        put("WAVEfmt ".toByteArray())
        putInt(16)
        putShort(1)
        putShort(1)
        putInt(rate)
        putInt(rate * 2)
        putShort(2)
        putShort(16)
        put("data".toByteArray())
        putInt(pcmBytes)
        repeat(count) { index ->
            val t = index.toDouble() / rate
            val wave = sin(2 * PI * IPodTokens.ClickHz * t) * exp(-6 * index.toDouble() / count)
            putShort((wave * 24000).toInt().toShort())
        }
    }.array()
}
