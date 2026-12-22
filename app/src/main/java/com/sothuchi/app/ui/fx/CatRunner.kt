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
/** Cream in shadow, for the legs on the far side. */
private val FarCream = Color(0xFFEFDCCB)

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
    // Tail first, so it sits behind: thick and fluffy, with a cream tip.
    val tail = Path().apply {
        moveTo(66f, 68f)
        cubicTo(42f, 68f, 30f, 48f + flick, 40f, 30f + flick)
    }
    drawPath(tail, ink, style = Stroke(15f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(tail, Fur, style = Stroke(9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawCircle(ink, 6f, Offset(40f, 30f + flick))
    drawCircle(Belly, 4.4f, Offset(40f, 30f + flick))

    // The far legs (shaded) first, then the body, then the near legs.
    leg(60f, 80f, groundY, farBack, FarCream)
    leg(134f, 80f, groundY, farFront, FarCream)

    // A round cream body with an orange patch over the back, like the mascot.
    val body = Path().apply {
        moveTo(62f, 72f)
        cubicTo(58f, 50f, 98f, 42f, 126f, 52f)
        cubicTo(154f, 62f, 152f, 92f, 124f, 93f)
        cubicTo(102f, 95f, 64f, 94f, 62f, 72f)
        close()
    }
    drawPath(body, Belly)
    val patch = Path().apply {
        moveTo(62f, 70f)
        cubicTo(60f, 54f, 84f, 46f, 104f, 50f)
        cubicTo(112f, 60f, 102f, 68f, 92f, 73f)
        cubicTo(84f, 78f, 70f, 80f, 62f, 70f)
        close()
    }
    drawPath(patch, Fur)
    drawPath(body, ink, style = Stroke(4f, join = StrokeJoin.Round))
    drawLine(FurDark, Offset(82f, 58f), Offset(85f, 68f), 3f, StrokeCap.Round)
    drawLine(FurDark, Offset(96f, 54f), Offset(99f, 64f), 3f, StrokeCap.Round)

    leg(66f, 80f, groundY, nearBack, Belly)
    leg(128f, 80f, groundY, nearFront, Belly)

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
    drawPath(p, Ink, style = Stroke(12f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(p, color, style = Stroke(7f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    // A round paw with a little toe line.
    drawCircle(Ink, 7.5f, Offset(fx, fy))
    drawCircle(color, 5.4f, Offset(fx, fy))
    drawLine(Ink.copy(alpha = 0.5f), Offset(fx + 1f, fy + 2f), Offset(fx + 3f, fy + 2f), 1.2f, StrokeCap.Round)
}

private fun DrawScope.head(t: Float, stride: Float) {
    val cx = 148f
    val cy = 52f + sin(stride * 2f * PI.toFloat()) * 1.2f
    val r = 24f
    // Ears: rounded, with pink insides. The far ear is shaded.
    for ((dx, fill) in listOf(-14f to FurDark, 6f to Fur)) {
        val ear = Path().apply {
            moveTo(cx + dx - 9f, cy - 10f)
            lineTo(cx + dx - 6f, cy - 32f)
            lineTo(cx + dx + 11f, cy - 17f)
            close()
        }
        drawPath(ear, fill)
        drawPath(ear, Ink, style = Stroke(3.5f, join = StrokeJoin.Round))
        val inner = Path().apply {
            moveTo(cx + dx - 4f, cy - 14f)
            lineTo(cx + dx - 3f, cy - 25f)
            lineTo(cx + dx + 6f, cy - 17f)
            close()
        }
        drawPath(inner, Color(0xFFFFC4B8))
    }
    // Round head: cream face with an orange cap over the top-back.
    drawCircle(Belly, r, Offset(cx, cy))
    val cap = Path().apply {
        moveTo(cx - r + 1f, cy - 1f)
        cubicTo(cx - r, cy - 14f, cx - 10f, cy - r - 1f, cx + 4f, cy - r + 0.5f)
        cubicTo(cx - 2f, cy - 14f, cx - 8f, cy - 6f, cx - r + 1f, cy - 1f)
        close()
    }
    drawPath(cap, Fur)
    drawCircle(Ink, r, Offset(cx, cy), style = Stroke(3.5f))

    // Big shiny eye that blinks now and then, a blush cheek, a little coral nose and a smile.
    val blink = sin(t * 6f) < -0.2f
    if (blink) {
        drawArc(Ink, 190f, 160f, false, Offset(cx + 2f, cy - 9f), androidx.compose.ui.geometry.Size(12f, 10f), style = Stroke(2.6f, cap = StrokeCap.Round))
    } else {
        drawCircle(Ink, 5.4f, Offset(cx + 8f, cy - 2f))
        drawCircle(Color.White, 2.2f, Offset(cx + 9.8f, cy - 4f))
        drawCircle(Color.White, 1f, Offset(cx + 6.6f, cy - 0.4f))
    }
    drawOval(Blush.copy(alpha = 0.85f), Offset(cx - 3f, cy + 5f), androidx.compose.ui.geometry.Size(10f, 6f))
    drawCircle(Coral, 3f, Offset(cx + 18f, cy + 4f))
    drawArc(Ink, 25f, 110f, false, Offset(cx + 9f, cy + 5f), androidx.compose.ui.geometry.Size(9f, 6f), style = Stroke(2f, cap = StrokeCap.Round))
    val w = sin(stride * 4f * PI.toFloat()) * 1.5f
    drawLine(Ink.copy(alpha = 0.6f), Offset(cx + 4f, cy + 8f), Offset(cx - 14f, cy + 5f + w), 1.8f, StrokeCap.Round)
    drawLine(Ink.copy(alpha = 0.6f), Offset(cx + 4f, cy + 11f), Offset(cx - 13f, cy + 13f - w), 1.8f, StrokeCap.Round)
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
