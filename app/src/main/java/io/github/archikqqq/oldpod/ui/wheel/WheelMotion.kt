package io.github.archikqqq.oldpod.ui.wheel

import io.github.archikqqq.oldpod.ui.theme.IPodTokens
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2

internal class WheelMotion(initialStep: Int, initialTime: Long) {
    private var lastStep = initialStep
    private var lastTime = initialTime
    private var lastMovement = initialTime
    private var direction = 0
    private var pending = 0
    var velocity = 0.0
        private set

    fun move(step: Int, time: Long): Int {
        val delta = wrapDelta(step - lastStep)
        val elapsed = (time - lastTime).coerceAtLeast(1)
        if (time - lastMovement >= IPodTokens.VelocityPause) velocity = 0.0
        lastStep = step
        lastTime = time
        if (delta == 0) return 0
        lastMovement = time
        val nextDirection = if (delta > 0) 1 else -1
        if (direction != 0 && nextDirection != direction) {
            pending = 0
            velocity = 0.0
        }
        direction = nextDirection
        val instant = abs(delta) * (360.0 / IPodTokens.RawSteps) * 1000 / elapsed
        velocity = (15 * velocity + instant) / 16
        pending += delta
        val detents = pending / IPodTokens.DetentSteps
        pending %= IPodTokens.DetentSteps
        return detents
    }
}

internal fun wheelStep(x: Double, y: Double): Int {
    val turn = 2 * PI
    val angle = (atan2(y, x) + PI / 2 + turn) % turn
    return (angle * IPodTokens.RawSteps / turn).toInt().coerceAtMost(IPodTokens.RawSteps - 1)
}

internal fun wrapDelta(delta: Int): Int = when {
    delta < -IPodTokens.RawSteps / 2 -> delta + IPodTokens.RawSteps
    delta > IPodTokens.RawSteps / 2 -> delta - IPodTokens.RawSteps
    else -> delta
}

internal fun listMultiplier(velocity: Double): Int = when {
    velocity > IPodTokens.AccelerationFast -> 8
    velocity >= IPodTokens.AccelerationMiddle -> 4
    velocity >= IPodTokens.AccelerationStart -> 2
    else -> 1
}
