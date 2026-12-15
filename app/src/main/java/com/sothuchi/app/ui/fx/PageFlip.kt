package com.sothuchi.app.ui.fx

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Box
import com.sothuchi.app.ui.motion.Motion

private class FlipTrack(var forward: Boolean = true, var z: Float = 0f)

/**
 * Turns the page when [page] changes, like flipping a calendar: going forward the old page lifts off at its right
 * edge and folds away to the left over the new one; going back the earlier page swings in from the left over
 * the current one. [isForward] says which way a change goes (a later month is forward). Both pages are real
 * content, so nothing shows wrong figures during the turn. With animations off it simply swaps.
 */
@Composable
fun <T> PageFlip(page: T, isForward: (from: T, to: T) -> Boolean, modifier: Modifier = Modifier, content: @Composable (T) -> Unit) {
    val track = remember { FlipTrack() }
    AnimatedContent(
        page, modifier,
        transitionSpec = {
            track.forward = isForward(initialState, targetState)
            // The page that is on top keeps a higher z than the one under it, however many turns came before.
            track.z += if (track.forward) -1f else 1f
            ContentTransform(EnterTransition.None, ExitTransition.None, targetContentZIndex = track.z)
        },
        label = "pageFlip",
    ) { shown ->
        // 0 when at rest, 1 when fully turned away: entering pages start at 1, leaving pages end at 1.
        val away by transition.animateFloat(
            transitionSpec = { Motion.standard(Motion.SHEET) }, label = "away",
        ) { state -> if (state == EnterExitState.Visible) 0f else 1f }
        val entering = shown == page
        val lifts = if (track.forward) !entering else entering
        Box(
            Modifier.graphicsLayer {
                if (lifts) {
                    transformOrigin = TransformOrigin(0f, 0.5f)
                    cameraDistance = 20f * density
                    rotationY = -90f * away
                    alpha = if (away >= 0.995f) 0f else 1f
                } else {
                    val rest = 1f - away
                    scaleX = 0.96f + 0.04f * rest
                    scaleY = 0.96f + 0.04f * rest
                    alpha = 0.5f + 0.5f * rest
                }
            },
        ) { content(shown) }
    }
}
