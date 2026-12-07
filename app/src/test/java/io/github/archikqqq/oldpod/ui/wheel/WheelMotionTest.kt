package io.github.archikqqq.oldpod.ui.wheel

import org.junit.Assert.assertEquals
import org.junit.Test

class WheelMotionTest {
    @Test fun crossesBothSidesOfTheAngleSeamWithoutPhantomDetents() {
        val clockwise = WheelMotion(175.0)
        assertEquals(0, clockwise.move(-178.0))
        assertEquals(1, clockwise.move(-169.0))
        val counterclockwise = WheelMotion(-175.0)
        assertEquals(0, counterclockwise.move(178.0))
        assertEquals(-1, counterclockwise.move(169.0))
    }

    @Test fun emitsMultipleDetentsAndCarriesTheRemainderAcrossEvents() {
        val wheel = WheelMotion(0.0)
        assertEquals(2, wheel.move(46.0))
        assertEquals(0, wheel.move(44.0))
        assertEquals(1, wheel.move(48.0))
        assertEquals(-3, wheel.move(0.0))
    }
}
