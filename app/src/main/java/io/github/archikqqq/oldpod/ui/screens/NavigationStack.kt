package io.github.archikqqq.oldpod.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

internal class NavigationStack<T>(private val root: T) {
    private var frames by mutableStateOf(listOf(root))
    val current get() = frames.last()
    val depth get() = frames.lastIndex

    fun push(frame: T) {
        frames = frames + frame
    }

    fun pop() {
        if (depth > 0) frames = frames.dropLast(1)
    }

    fun home() {
        frames = listOf(root)
    }
}
