package com.sothuchi.app.ui.fx

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sothuchi.app.ui.motion.rememberAnimationClock
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

private val Fur = Color(0xFFF8B766)
private val FurDark = Color(0xFFE59A47)
private val Belly = Color(0xFFFFFBF5)

/** Seconds for one full stride (all four legs back to where they started). */
internal const val STRIDE_SECONDS = 0.5f

/**
 * Swing of a leg at time [t], in degrees from straight down (positive = forward), and how far its knee is
 * bent (0 to 1). [offset] is where in the stride the leg is: front and back pairs run half a stride apart.
 * Pure, so it can be tested.
 */
internal fun legSwing(t: Float, offset: Float): Pair<Float, Float> {
    val phase = ((t / STRIDE_SECONDS + offset) % 1f) * 2f * PI.toFloat()
    val angle = sin(phase) * 42f
    // The knee folds while the leg comes forward again (the cosine is falling), and stays straight on the push.
    val bend = max(0f, -cos(phase))
    return angle to bend
}

/**
 * A little orange cat seen from the side, running on the spot while the ground slides by. Shown while
 * something loads. With animations removed on the phone it is a still picture of the cat mid-stride.
 */
@Composable
fun CatRunner(modifier: Modifier = Modifier, width: Dp = 120.dp) {
    val clock = rememberAnimationClock(frameMs = 16L)
    Canvas(modifier.width(width).aspectRatio(200f / 120f)) {
        val t = clock.value
        val s = size.width / 200f
        withTransform({ scale(s, s, Offset.Zero) }) { drawRunner(t) }
    }
}

private fun DrawScope.drawRunner(t: Float) {
    val ink = Ink
    val groundY = 112f
    val stride = t / STRIDE_SECONDS
    val bob = -abs(sin(stride * PI.toFloat())) * 5f

    // The ground: dashes slide backwards under the cat.
    val dash = 26f
    val shift = (t * 150f) % (dash * 2)
    var x = -dash * 2 + (-shift)
    while (x < 210f) {
        drawLine(ink.copy(alpha = 0.18f), Offset(x, groundY), Offset(x + dash, groundY), 3f, StrokeCap.Round)
        x += dash * 2
    }

    // Speed lines and dust puffs trail behind.
    for (k in 0 until 3) {
        val life = ((t * 1.6f + k / 3f) % 1f)
        val px = 52f - life * 46f
        drawCircle(Belly.copy(alpha = (1f - life) * 0.9f), 3f + life * 5f, Offset(px, groundY - 5f - life * 9f))
        drawCircle(ink.copy(alpha = (1f - life) * 0.25f), 3f + life * 5f, Offset(px, groundY - 5f - life * 9f), style = Stroke(1.5f))
    }
    for (k in 0 until 3) {
        val y = 44f + k * 17f
        val life = ((t * 2.2f + k * 0.37f) % 1f)
        val x0 = 50f - life * 34f
        drawLine(ink.copy(alpha = 0.3f * (1f - life)), Offset(x0, y), Offset(x0 - 18f, y), 3f, StrokeCap.Round)
    }

    // A soft shadow that shrinks while the cat is in the air.
    drawOval(ink.copy(alpha = 0.12f - bob * 0.004f), Offset(62f, groundY - 4f), androidx.compose.ui.geometry.Size(96f + bob, 8f))

    translate(0f, bob) {
        drawSideCat(
            t, stride, groundY - bob, sin(stride * 2f * PI.toFloat()) * 7f,
            legSwing(t, 0.5f), legSwing(t, 0.0f), legSwing(t, 0.5f + 0.12f), legSwing(t, 0.12f),
        )
    }
}

/**
 * The side-view cat itself, facing right, in a 200 by 120 box with its feet on [groundY]. Each leg is
 * (angle, knee bend) as [legSwing] gives; [flick] bends the tail tip up or down. Shared by the runner and
 * the scratching scene.
 */
internal fun DrawScope.drawSideCat(
    t: Float, stride: Float, groundY: Float, flick: Float,
    farBack: Pair<Float, Float>, farFront: Pair<Float, Float>, nearBack: Pair<Float, Float>, nearFront: Pair<Float, Float>,
) {
    val ink = Ink
    // Tail first, so it sits behind.
    val tail = Path().apply {
        moveTo(66f, 66f)
        cubicTo(46f, 64f, 36f, 46f + flick, 44f, 30f + flick)
    }
    drawPath(tail, ink, style = Stroke(11f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(tail, Fur, style = Stroke(6.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))

    // The far legs (darker) first, then the body, then the near legs.
    leg(60f, 80f, groundY, farBack, FurDark)
    leg(134f, 80f, groundY, farFront, FurDark)

    val body = Path().apply {
        moveTo(64f, 70f)
        cubicTo(64f, 52f, 96f, 48f, 124f, 54f)
        cubicTo(148f, 60f, 148f, 88f, 124f, 90f)
        cubicTo(104f, 92f, 64f, 92f, 64f, 70f)
        close()
    }
    drawPath(body, Fur)
    drawPath(body, ink, style = Stroke(3.5f, join = StrokeJoin.Round))
    // A cream belly patch and two stripes.
    drawOval(Belly, Offset(86f, 78f), androidx.compose.ui.geometry.Size(44f, 11f))
    drawLine(FurDark, Offset(90f, 56f), Offset(94f, 66f), 3.5f, StrokeCap.Round)
    drawLine(FurDark, Offset(102f, 55f), Offset(106f, 66f), 3.5f, StrokeCap.Round)

    leg(66f, 80f, groundY, nearBack, Fur)
    leg(128f, 80f, groundY, nearFront, Fur)

    head(t, stride)
}

/** One leg: thigh then shin, hung from ([hx], [hy]); [swing] is (angle, knee bend), [groundY] is only a floor clamp. */
private fun DrawScope.leg(hx: Float, hy: Float, groundY: Float, swing: Pair<Float, Float>, color: Color) {
    val (angle, bend) = swing
    val upper = 14f
    val lower = 15f
    val a = angle * PI.toFloat() / 180f
    val kx = hx + sin(a) * upper
    val ky = hy + cos(a) * upper
    // The shin folds back up behind the knee while the leg is swung forward again.
    val b = a - bend * 0.9f
    val fx = kx + sin(b) * lower
    val fy = minOf(ky + cos(b) * lower, groundY + 3f)
    val p = Path().apply { moveTo(hx, hy); lineTo(kx, ky); lineTo(fx, fy) }
    drawPath(p, Ink, style = Stroke(11f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(p, color, style = Stroke(6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawCircle(Belly, 3.4f, Offset(fx, fy))
}

private fun DrawScope.head(t: Float, stride: Float) {
    val cx = 148f
    val cy = 52f + sin(stride * 2f * PI.toFloat()) * 1.2f
    // Ears: two rounded triangles, laid back by the wind.
    for (dx in listOf(-12f, 8f)) {
        val ear = Path().apply {
            moveTo(cx + dx - 6f, cy - 14f)
            lineTo(cx + dx - 1f - 4f, cy - 30f)
            lineTo(cx + dx + 9f, cy - 17f)
            close()
        }
        drawPath(ear, Fur)
        drawPath(ear, Ink, style = Stroke(3.5f, join = StrokeJoin.Round))
        drawCircle(Blush, 2.6f, Offset(cx + dx + 1f, cy - 19f))
    }
    drawCircle(Fur, 21f, Offset(cx, cy))
    drawCircle(Ink, 21f, Offset(cx, cy), style = Stroke(3.5f))
    // Muzzle, nose, eye (wide and bright), whiskers streaming backwards.
    drawOval(Belly, Offset(cx + 2f, cy + 2f), androidx.compose.ui.geometry.Size(18f, 13f))
    drawCircle(Coral, 2.6f, Offset(cx + 17f, cy + 3f))
    val happy = sin(t * 6f) > -0.2f
    if (happy) {
        drawCircle(Ink, 3.4f, Offset(cx + 8f, cy - 4f))
        drawCircle(Color.White, 1.2f, Offset(cx + 9f, cy - 5.3f))
    } else {
        drawLine(Ink, Offset(cx + 4f, cy - 4f), Offset(cx + 12f, cy - 4f), 2.5f, StrokeCap.Round)
    }
    drawArc(Ink, 20f, 110f, false, Offset(cx + 8f, cy + 5f), androidx.compose.ui.geometry.Size(8f, 6f), style = Stroke(2f, cap = StrokeCap.Round))
    val w = sin(stride * 4f * PI.toFloat()) * 1.5f
    drawLine(Ink.copy(alpha = 0.6f), Offset(cx + 4f, cy + 6f), Offset(cx - 14f, cy + 3f + w), 1.8f, StrokeCap.Round)
    drawLine(Ink.copy(alpha = 0.6f), Offset(cx + 4f, cy + 9f), Offset(cx - 13f, cy + 11f - w), 1.8f, StrokeCap.Round)
}

/**
 * The running cat with a line under it, for a page that is still loading. Fill the page with it, or put it
 * in a box: it centres itself.
 */
@Composable
fun CatLoading(modifier: Modifier = Modifier, message: String? = null) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        CatRunner(width = 150.dp)
        if (message != null) Text(
            message, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/**
 * A small pill with the running cat that slides down from the top while [active] (a slow network, a sync).
 * It waits [delayMs] first, so a quick job never flashes it, and then stays at least [minShowMs] so it
 * doesn't blink. Draws over the page and doesn't take touches; place it inside a Box.
 */
@Composable
fun CatBusyPill(active: Boolean, message: String, modifier: Modifier = Modifier, delayMs: Long = 700L, minShowMs: Long = 900L) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(active) {
        if (active) {
            delay(delayMs)
            shown = true
        } else if (shown) {
            delay(minShowMs)
            shown = false
        }
    }
    AnimatedVisibility(
        shown, modifier,
        enter = slideInVertically { -it } + fadeIn(), exit = slideOutVertically { -it } + fadeOut(),
    ) {
        Surface(
            shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surface,
            shadowElevation = 6.dp, border = androidx.compose.foundation.BorderStroke(1.dp, Blush.copy(alpha = 0.6f)),
        ) {
            Row(Modifier.padding(start = 6.dp, end = 16.dp, top = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                CatRunner(width = 64.dp)
                Text(message, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}
