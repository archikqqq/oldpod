package io.github.archikqqq.oldpod.service.playback

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QueueTest {
    @Test fun onlyAcceptsExistingQueuePositions() {
        assertFalse(validQueueIndex(0, 0))
        assertFalse(validQueueIndex(3, -1))
        assertTrue(validQueueIndex(3, 0))
        assertTrue(validQueueIndex(3, 2))
        assertFalse(validQueueIndex(3, 3))
    }
}
