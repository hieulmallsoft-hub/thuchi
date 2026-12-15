package com.sothuchi.app.ui.motion

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle

/**
 * Seconds since this was shown, for things that keep moving (floating stars, a swaying tree, a rolling ball).
 * It only ticks while the screen is on show: nothing runs once the app goes to the background, and with
 * animations removed on the phone it stays at 0, so everything draws as a still picture.
 *
 * Read the value while drawing (inside a Canvas or graphicsLayer lambda), not while composing, so a new frame
 * redraws only that and never recomposes anything. [frameMs] limits how often it ticks (30 frames a second by
 * default is plenty for slow decoration and halves the work).
 */
@Composable
fun rememberAnimationClock(frameMs: Long = 33L): State<Float> {
    val seconds = remember { mutableFloatStateOf(0f) }
    val calm = LocalReduceMotion.current
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(calm, owner) {
        if (calm) return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val start = androidx.compose.runtime.withFrameNanos { it } - (seconds.floatValue * 1e9f).toLong()
            var last = 0L
            while (true) {
                androidx.compose.runtime.withFrameNanos { now ->
                    if ((now - last) / 1_000_000L >= frameMs) {
                        last = now
                        seconds.floatValue = (now - start) / 1e9f
                    }
                }
            }
        }
    }
    return seconds
}
