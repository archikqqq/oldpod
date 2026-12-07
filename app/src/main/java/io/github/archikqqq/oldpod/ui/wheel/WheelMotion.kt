package io.github.archikqqq.oldpod.ui.wheel

internal class WheelMotion(initialAngle: Double) {
    private var lastAngle = initialAngle
    private var pendingDegrees = 0.0

    fun resumeAt(angle: Double) {
        lastAngle = angle
    }

    fun move(angle: Double): Int {
        val delta = angle - lastAngle
        lastAngle = angle
        pendingDegrees += when {
            delta > 180.0 -> delta - 360.0
            delta < -180.0 -> delta + 360.0
            else -> delta
        }
        val steps = (pendingDegrees / 16.0).toInt()
        pendingDegrees -= steps * 16.0
        return steps
    }
}
