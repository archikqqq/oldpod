package io.github.archikqqq.oldpod.ui.wheel

import org.junit.Assert.assertEquals
import org.junit.Test

class WheelMotionTest {
    @Test fun quantizesClockwiseFromTop() {
        assertEquals(0, wheelStep(0.0, -1.0))
        assertEquals(24, wheelStep(1.0, 0.0))
        assertEquals(48, wheelStep(0.0, 1.0))
        assertEquals(72, wheelStep(-1.0, 0.0))
    }

    @Test fun wrapsAndAccumulatesFourRawStepsPerDetent() {
        val clockwise = WheelMotion(94, 0)
        assertEquals(0, clockwise.move(0, 20))
        assertEquals(1, clockwise.move(2, 40))
        assertEquals(2, clockwise.move(13, 60))
        assertEquals(1, clockwise.move(14, 80))
        assertEquals(-1, WheelMotion(1, 0).move(93, 20))
        assertEquals(48, wrapDelta(48))
        assertEquals(-48, wrapDelta(-48))
    }

    @Test fun directionChangeDiscardsTheRemainderAndVelocity() {
        val wheel = WheelMotion(0, 0)
        assertEquals(0, wheel.move(3, 10))
        assertEquals(0, wheel.move(2, 20))
        assertEquals(23.4375, wheel.velocity, 0.0)
        assertEquals(-1, wheel.move(95, 30))
        wheel.move(95, 280)
        assertEquals(0.0, wheel.velocity, 0.0)
    }

    @Test fun accelerationUsesAllFourBands() {
        assertEquals(1, listMultiplier(179.99))
        assertEquals(2, listMultiplier(180.0))
        assertEquals(4, listMultiplier(360.0))
        assertEquals(4, listMultiplier(720.0))
        assertEquals(8, listMultiplier(720.01))
    }
}
