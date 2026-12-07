package io.github.archikqqq.oldpod.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class NavigationStackTest {
    @Test fun backRestoresThePreviousFrameAndSelection() {
        val root = Frame("Home", 3)
        val stack = NavigationStack(root)
        val artists = Frame("Artists", 7)
        stack.push(artists)
        stack.push(Frame("Albums", 2))
        stack.pop()
        assertSame(artists, stack.current)
        assertEquals(7, stack.current.selection)
        stack.pop()
        stack.pop()
        assertSame(root, stack.current)
        assertEquals(0, stack.depth)
    }

    @Test fun mainMenuClearsNestedFrames() {
        val stack = NavigationStack("Home")
        stack.push("Search")
        stack.push("Now Playing")
        stack.home()
        assertEquals("Home", stack.current)
        assertEquals(0, stack.depth)
    }

    private data class Frame(val title: String, val selection: Int)
}
