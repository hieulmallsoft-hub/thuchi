package com.sothuchi.app.ui.fx

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.sothuchi.app.ui.motion.LocalReduceMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/** Length of the whole scene in seconds. */
internal const val SCRATCH_TOTAL = 3.9f

private const val WALK_END = 1.4f
private const val RISE_END = 1.75f
private const val TEAR_START = 2.95f
private const val TEAR_END = 3.7f
private const val RUN_START = 3.15f

private val WallPink = Color(0xFFFFE3DB)
private val WallStripe = Color(0xFFFFD3C8)
private val Baseboard = Color(0xFFFFFBF5)
private val Wood = Color(0xFFE9B98A)

private fun ease(x: Float): Float = x.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
private fun span(t: Float, a: Float, b: Float): Float = ((t - a) / (b - a)).coerceIn(0f, 1f)
private fun lerp(a: Float, b: Float, k: Float) = a + (b - a) * k
private fun lerp(a: Pair<Float, Float>, b: Pair<Float, Float>, k: Float) = lerp(a.first, b.first, k) to lerp(a.second, b.second, k)

/** How far the cat has risen onto its hind legs, 0 (walking) to 1 (up against the wall), at [t] seconds. Pure. */
internal fun rearing(t: Float): Float = ease(span(t, WALK_END, RISE_END)) * (1f - ease(span(t, TEAR_START, TEAR_START + 0.25f)))

/**
 * Shows [content] (the sign-in form) behind a wall. A cat walks in, rears up, scratches the wall, and the
 * claw marks tear open to show [content]; then the cat runs off. Plays once per visit, a tap skips it, and
 * with animations removed on the phone the form is simply there.
 */
@Composable
fun ScratchReveal(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    var done by rememberSaveable { mutableStateOf(false) }
    val calm = LocalReduceMotion.current
    val playing = !done && !calm
    val time = remember { Animatable(0f) }
    LaunchedEffect(playing) {
        if (!playing) return@LaunchedEffect
        time.animateTo(SCRATCH_TOTAL, tween((SCRATCH_TOTAL * 1000).toInt(), easing = LinearEasing))
        done = true
    }
    // Tall enough for the cat to stand and reach up while the wall covers the form.
    Box(modifier.heightIn(min = if (playing) 440.dp else 0.dp)) {
        content()
        if (playing) {
            Canvas(
                Modifier.matchParentSize().clip(RoundedCornerShape(24.dp))
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .pointerInput(Unit) { detectTapGestures { done = true } },
            ) { drawScratchScene(time.value) }
        }
    }
}

/** Where the paw lands, relative to the hind feet and in cat units, for a front leg at [angle] with the cat risen by [rise] degrees. */
private fun pawTip(angle: Float, rise: Float): Offset {
    val a = angle * PI.toFloat() / 180f
    val kx = 128f + sin(a) * 14f
    val ky = 80f + cos(a) * 14f
    val fx = kx + sin(a) * 15f
    val fy = ky + cos(a) * 15f
    val dx = fx - 66f
    val dy = fy - 112f
    val th = -rise * PI.toFloat() / 180f
    return Offset(dx * cos(th) - dy * sin(th), dx * sin(th) + dy * cos(th))
}

private const val RISE_DEG = 55f
private const val PAW_MEAN = 66f

private fun DrawScope.drawScratchScene(t: Float) {
    val w = size.width
    val h = size.height
    val dp = density
    val cs = 0.85f * dp
    val floorY = h * 0.8f

    // The wall: stripes, a baseboard, and a wooden floor.
    drawRect(WallPink)
    var x = 0f
    while (x < w) {
        drawRect(WallStripe, Offset(x, 0f), Size(18 * dp, floorY))
        x += 36 * dp
    }
    drawRect(Baseboard, Offset(0f, floorY - 10 * dp), Size(w, 12 * dp))
    drawRect(Wood, Offset(0f, floorY + 2 * dp), Size(w, h - floorY))
    drawLine(Ink.copy(alpha = 0.25f), Offset(0f, floorY + 2 * dp), Offset(w, floorY + 2 * dp), 2 * dp)

    // Where the cat stops, so that its paw just reaches the wall.
    val wallX = w * 0.7f
    val tip = pawTip(PAW_MEAN, RISE_DEG)
    val pivotStop = wallX - tip.x * cs - 4 * dp
    val originStop = pivotStop - 66f * cs
    val markY = floorY + tip.y * cs + 6 * dp

    // The claw marks: three slanted lines that grow one after another, then the tear follows the same lines.
    val dir = Offset(-0.3f, 0.954f)
    val markHalf = 34 * dp
    fun base(k: Int) = Offset(wallX + (k - 1) * 20 * dp + 14 * dp, markY)
    for (k in 0 until 3) {
        val grow = ease(span(t, 1.95f + 0.2f * k, 2.2f + 0.2f * k))
        if (grow > 0f) {
            val b = base(k)
            drawLine(Ink, b - dir * markHalf, b - dir * markHalf + dir * (2 * markHalf * grow), 3.5f * dp, StrokeCap.Round)
        }
    }

    val p = span(t, TEAR_START, TEAR_END)
    if (p > 0f) {
        val ext = ease(span(p, 0f, 0.35f))
        val open = ease(span(p, 0.2f, 1f)).pow(1.6f)
        val half = lerp(markHalf, 2.2f * h, ext)
        val width = lerp(3.5f * dp, 1.5f * w, open)
        for (k in 0 until 3) { // the torn paper rim first, then the holes
            val b = base(k)
            drawLine(Baseboard, b - dir * half, b + dir * half, width + 9 * dp, StrokeCap.Round)
        }
        for (k in 0 until 3) {
            val b = base(k)
            drawLine(Color.Black, b - dir * half, b + dir * half, width, StrokeCap.Round, blendMode = BlendMode.Clear)
        }
    }

    // The cat: walks in, rears up, scratches with alternate paws, drops, and runs off to the right.
    val running = t >= RUN_START
    val moving = if (running) 1f else 1f - ease(span(t, WALK_END - 0.3f, WALK_END))
    val gaitT = if (running) t else t * 0.9f
    val gaitScale = if (running) 1f else 0.7f * moving
    fun gait(offset: Float) = legSwing(gaitT, offset).let { (a, b) -> a * gaitScale to b * gaitScale }
    val rise = rearing(t)
    val scratching = span(t, RISE_END, TEAR_START)
    val ph = (t - RISE_END) * 9f
    val pawNear = (PAW_MEAN + sin(ph) * 24f * scratching) to 0f
    val pawFar = (PAW_MEAN + sin(ph + PI.toFloat()) * 24f * scratching) to 0f
    val still = 0f to 0f
    val farBack = lerp(gait(0.5f), still, rise)
    val nearBack = lerp(gait(0.62f), still, rise)
    val farFront = lerp(gait(0f), pawFar, rise)
    val nearFront = lerp(gait(0.12f), pawNear, rise)

    val originStart = -230f * cs
    val originX = when {
        running -> originStop + (w + 260f * cs - originStop) * ease(span(t, RUN_START, SCRATCH_TOTAL)).let { it * it }
        else -> lerp(originStart, originStop, 1f - (1f - span(t, 0f, WALK_END)).pow(2))
    }
    val originY = floorY - 112f * cs
    drawOval(Ink.copy(alpha = 0.14f), Offset(originX + 56f * cs, floorY - 3 * dp), Size(110f * cs, 8 * dp))
    withTransform({ translate(originX, originY); scale(cs, cs, Offset.Zero) }) {
        withTransform({ rotate(-rise * RISE_DEG, Offset(66f, 112f)) }) {
            drawSideCat(
                t, t / STRIDE_SECONDS, 1e5f, sin(t * 6f) * 6f + (1f - rise) * 0f,
                farBack, farFront, nearBack, nearFront,
            )
        }
    }
}
