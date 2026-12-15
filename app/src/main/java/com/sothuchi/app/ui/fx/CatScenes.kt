package com.sothuchi.app.ui.fx

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.sothuchi.app.R
import com.sothuchi.app.ui.mascot.CatMascot
import com.sothuchi.app.ui.mascot.CatMood
import com.sothuchi.app.ui.motion.LocalReduceMotion
import com.sothuchi.app.ui.motion.Motion
import com.sothuchi.app.ui.motion.rememberAnimationClock
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

/** One round of the yarn game, in seconds. */
internal const val YARN_CYCLE = 5.2f

private fun easeOut(x: Float) = 1f - (1f - x.coerceIn(0f, 1f)).let { it * it * it }
private fun easeInOut(x: Float): Float { val v = x.coerceIn(0f, 1f); return v * v * (3 - 2 * v) }

/**
 * Where the ball is [t] seconds in, from 0 (at the cat's paw) to 1 (as far as it rolls). The cat taps it away,
 * it rolls out and slows, rests a moment, rolls back, and waits to be tapped again. Pure, so it can be tested.
 */
internal fun yarnPosition(t: Float): Float {
    val c = t % YARN_CYCLE
    return when {
        c < 0.45f -> 0f
        c < 2.55f -> easeOut((c - 0.45f) / 2.1f)
        c < 3.05f -> 1f
        c < 4.85f -> 1f - easeInOut((c - 3.05f) / 1.8f)
        else -> 0f
    }
}

/** How hard the cat's paw is pressed down, 0 to 1: a tap just before the ball leaves, and a small pat when it comes back. */
internal fun yarnPat(t: Float): Float {
    val c = t % YARN_CYCLE
    return when {
        c in 0.05f..0.45f -> sin((c - 0.05f) / 0.4f * PI.toFloat())
        c in 4.7f..5.1f -> 0.5f * sin((c - 4.7f) / 0.4f * PI.toFloat())
        else -> 0f
    }.coerceIn(0f, 1f) // sin(PI) in floats lands a hair below 0
}

/**
 * The cat plays with a ball of yarn: taps it away, watches it roll, waits for it to come back. For waiting
 * moments (an empty list); it only moves while on screen and shows a still picture with animations off.
 */
@Composable
fun CatYarn(modifier: Modifier = Modifier) {
    val clock = rememberAnimationClock()
    BoxWithConstraints(modifier.fillMaxWidth().height(150.dp)) {
        val catWidth = 112.dp
        val start = 24.dp
        val reach = (maxWidth - start - catWidth - 28.dp).coerceIn(70.dp, 170.dp)
        Box(Modifier.align(Alignment.CenterStart).padding(start = start)) {
            CatMascot(
                CatMood.IDLE, Modifier.width(catWidth),
                // The eyes and the head follow the ball; the paw taps; the tail wags while it is rolling.
                look = { Offset(0.35f + 0.65f * yarnPosition(clock.value), 0.55f) },
                adjust = { pose ->
                    val t = clock.value
                    val moving = abs(yarnPosition(t + 0.05f) - yarnPosition(t - 0.05f)) * 6f
                    pose.copy(
                        rightPaw = yarnPat(t),
                        headDrop = 5f * (1f - yarnPosition(t)),
                        tail = pose.tail + sin(t * 11f) * 14f * min(1f, moving),
                    )
                },
            )
        }
        Canvas(Modifier.fillMaxSize()) {
            val t = clock.value
            val r = 15.dp.toPx()
            val floor = size.height - 14.dp.toPx()
            val homeX = start.toPx() + catWidth.toPx() * 0.86f + r
            val x = homeX + reach.toPx() * yarnPosition(t)
            // A line of thread from the cat's side to the ball, drooping a little.
            val thread = Path().apply {
                moveTo(homeX - r, floor - r)
                quadraticTo((homeX + x) / 2, floor + 6.dp.toPx(), x - r * 0.5f, floor - r * 0.7f)
            }
            drawPath(thread, Blush, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
            drawOval(Ink.copy(alpha = 0.12f), Offset(x - r, floor - 3.dp.toPx()), Size(r * 2, 6.dp.toPx()))
            val spin = x / r * 57.3f
            drawCircle(Coral, r, Offset(x, floor - r))
            withTransform({ rotate(spin, Offset(x, floor - r)) }) {
                for (k in 0 until 3) {
                    val inset = r * (0.25f + 0.2f * k)
                    drawArc(
                        Blush.copy(alpha = 0.9f), startAngle = 200f, sweepAngle = 120f, useCenter = false,
                        topLeft = Offset(x - r + inset * 0.2f, floor - 2 * r + inset - r * 0.4f + k * 2f),
                        size = Size((r - inset * 0.2f) * 2, (r - inset * 0.2f) * 2),
                        style = Stroke(2.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
            }
            drawCircle(Ink, r, Offset(x, floor - r), style = Stroke(2.5.dp.toPx()))
        }
    }
}

/**
 * The cat's head rises from the bottom edge of its box, looks at you, blinks and tips its head, then slips
 * back down. It first comes up after [firstAfterMs] and again every [everyMs] while the screen is on show.
 * Draws only, so touches pass through to what is under it. Give it a place at the bottom of a screen.
 */
@Composable
fun CatPeek(modifier: Modifier = Modifier, width: Dp = 130.dp, firstAfterMs: Long = 3500L, everyMs: Long = 40_000L) {
    val rise = remember { Animatable(0f) }
    val calm = LocalReduceMotion.current
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner, calm) {
        if (calm) return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            delay(firstAfterMs)
            while (true) {
                rise.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessLow))
                delay(2800)
                rise.animateTo(0f, tween(Motion.STANDARD, easing = Motion.Accelerate))
                delay(everyMs)
            }
        }
    }
    // The picture is taller than the part that shows: head and ears, cut off at the chin.
    val catHeight = width * (302f / 256f)
    val window = catHeight * 0.62f
    val showing by remember { derivedStateOf { rise.value > 0.001f } }
    Box(modifier.width(width).height(window).clipToBounds()) {
        if (showing) {
            val clock = rememberAnimationClock()
            CatMascot(
                CatMood.IDLE,
                Modifier.width(width).offset(y = window * (1f - rise.value)),
                adjust = { it.copy(headTilt = sin(clock.value * 1.6f) * 5f * rise.value) },
            )
        }
    }
}

/**
 * A cat's paw reaches in from the side, taps the add button (at the bottom centre, [bottomInset] above the
 * very bottom plus the bar) and leaves a ripple. It runs beside the tap and never delays what the tap does.
 */
@Composable
fun PawTapFx(trigger: Int, bottomInset: Dp, modifier: Modifier = Modifier) {
    val progress = remember { Animatable(1f) }
    var played by rememberSaveable { mutableIntStateOf(trigger) }
    val calm = LocalReduceMotion.current
    val paw = painterResource(R.drawable.paw)
    LaunchedEffect(trigger) {
        if (trigger == played) return@LaunchedEffect
        played = trigger
        if (calm) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(1f, tween(Motion.MICRO_MAX + 300, easing = LinearEasing))
    }
    Canvas(modifier.fillMaxSize()) {
        val p = progress.value
        if (p >= 1f) return@Canvas
        val centre = Offset(size.width / 2, size.height - bottomInset.toPx() - 51.dp.toPx())
        // In, touch, out: the paw is at the button around 40% of the way.
        val reach = when {
            p < 0.4f -> easeOut(p / 0.4f)
            else -> 1f - easeInOut((p - 0.4f) / 0.6f)
        }
        val s = 46.dp.toPx()
        val at = Offset(centre.x + 96.dp.toPx() * (1f - reach) + 30.dp.toPx(), centre.y - 26.dp.toPx() + 18.dp.toPx() * (1f - reach))
        withTransform({
            translate(at.x - s / 2, at.y - s / 2)
            rotate(-28f, Offset(s / 2, s / 2))
        }) { with(paw) { draw(Size(s, s), alpha = min(1f, reach * 1.4f)) } }
        val ring = ((p - 0.36f) / 0.5f).coerceIn(0f, 1f)
        if (ring > 0f) drawCircle(Blush.copy(alpha = (1f - ring) * 0.8f), (31 + 30 * ring).dp.toPx(), centre, style = Stroke(3.dp.toPx()))
    }
}
