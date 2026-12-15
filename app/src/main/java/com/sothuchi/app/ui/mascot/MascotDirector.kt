package com.sothuchi.app.ui.mascot

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Milliseconds on a clock that never jumps. */
fun mascotClock(): Long = System.nanoTime() / 1_000_000

/** A mood being played, and since when. */
data class Playing(val mood: CatMood, val gentle: Boolean, val startedAt: Long)

/**
 * Remembers what the cat should react to until it is actually on screen. An event is played once: coming
 * back to a screen later does not replay it. Used from the main thread only.
 */
class MascotDirector(private val now: () -> Long = ::mascotClock) {

    private data class Waiting(val mood: CatMood, val gentle: Boolean, val at: Long)

    private var waiting: Waiting? = null
    private var playing: Playing? = null

    private val _changes = MutableStateFlow(0)

    /** Ticks whenever something new was posted, so a cat already on screen looks again. */
    val changes: StateFlow<Int> = _changes.asStateFlow()

    /** Something happened. If something more important is still waiting to be shown, that stays. */
    fun post(mood: CatMood, gentle: Boolean = false) {
        val time = now()
        val current = waiting
        if (current != null && fresh(current, time) && current.mood.priority > mood.priority) return
        waiting = Waiting(mood, gentle, time)
        _changes.value++
    }

    /** Called by the visible cat: what to play now, or null to rest. */
    fun take(): Playing? {
        val time = now()
        waiting?.let {
            if (fresh(it, time)) playing = Playing(it.mood, it.gentle, time)
            waiting = null
        }
        return playing?.takeIf { time - it.startedAt < (it.mood.durationMs ?: 0) }
    }

    /** A reaction nobody saw soon enough is dropped; the greeting waits however long the app takes to open. */
    private fun fresh(w: Waiting, time: Long) = w.mood == CatMood.HELLO || time - w.at <= FRESH_MS

    companion object {
        const val FRESH_MS = 8_000L
    }
}
