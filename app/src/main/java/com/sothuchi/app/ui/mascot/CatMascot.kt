package com.sothuchi.app.ui.mascot

import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.sothuchi.app.ui.tr
import kotlinx.coroutines.delay

/** How often the pose is updated. Resting moods move slowly, so they can be drawn half as often. */
private const val LIVELY_FRAME_MS = 16L
private const val CALM_FRAME_MS = 33L

/** True when the phone is set to remove animations. */
@Composable
private fun reducedMotion(): Boolean {
    val context = LocalContext.current
    return remember { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}

/**
 * The app's cat. Give it a width (it keeps its own shape) and a [mood].
 *
 * A passing mood plays once from [startedAt] (milliseconds on [mascotClock]; "now" when null), then the
 * cat rests. It only animates while the screen is visible. With animations removed on the phone it shows
 * a still picture of the mood instead.
 */
@Composable
fun CatMascot(
    mood: CatMood, modifier: Modifier = Modifier, gentle: Boolean = false, startedAt: Long? = null,
    /** Where the eyes glance, each from -1 to 1; read while drawing, so a change never recomposes anything. */
    look: () -> Offset = { Offset.Zero },
    /** Changes the pose just before it is drawn: how a scene (playing with yarn, peeking) moves paws and head. */
    adjust: (CatPose) -> CatPose = { it },
) {
    val still = reducedMotion()
    val start = remember(mood, startedAt) { startedAt ?: mascotClock() }
    var seconds by remember(start) { mutableFloatStateOf((mascotClock() - start) / 1000f) }
    var over by remember(start) { androidx.compose.runtime.mutableStateOf(false) }
    val shown = if (over) CatMood.IDLE else mood

    val owner = LocalLifecycleOwner.current
    LaunchedEffect(start, still, owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val elapsed = mascotClock() - start
                if (mood.durationMs != null && elapsed >= mood.durationMs) over = true
                if (still) {
                    // Nothing moves: only wait for a passing mood to end.
                    if (over || mood.durationMs == null) break
                    delay(mood.durationMs - elapsed)
                } else {
                    seconds = elapsed / 1000f
                    delay(if (over || mood.durationMs == null) CALM_FRAME_MS else LIVELY_FRAME_MS)
                }
            }
        }
    }

    val description = when (shown) {
        CatMood.IDLE -> tr("The cat is resting", "Mèo đang ngồi chơi")
        CatMood.HELLO -> tr("The cat is waving hello", "Mèo đang vẫy tay chào")
        CatMood.HAPPY -> tr("The cat is happy", "Mèo đang vui")
        CatMood.CELEBRATE -> tr("The cat is celebrating", "Mèo đang ăn mừng")
        CatMood.WORRIED -> tr("The cat is worried: a budget is used up", "Mèo đang lo: có ngân sách bị vượt")
        CatMood.LISTEN -> tr("The cat is listening", "Mèo đang lắng nghe")
        CatMood.SLEEP -> tr("The cat is asleep", "Mèo đang ngủ")
    }
    Canvas(modifier.aspectRatio(CAT_WIDTH / CAT_HEIGHT).semantics { contentDescription = description }) {
        // The time is read here, inside the draw step, so a new frame only redraws the canvas.
        val t = if (still) 1f else seconds
        val glance = look()
        val base = catPose(shown, t, gentle)
        // Looking sideways tips the head a little the same way, so the glance reads as attention, not just eyes.
        drawCat(adjust(base.copy(lookX = glance.x, lookY = glance.y, headTilt = base.headTilt + glance.x * 4f)))
    }
}
