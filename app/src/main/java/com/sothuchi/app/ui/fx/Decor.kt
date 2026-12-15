package com.sothuchi.app.ui.fx

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import com.sothuchi.app.ui.mascot.hash01
import com.sothuchi.app.ui.motion.rememberAnimationClock
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * The small things the cat's world is made of: a four-point sparkle, a paw print, confetti. Everything draws
 * with the same colours as the mascot so the scenes look like they belong to one character.
 */

internal val Blush = Color(0xFFF4AFA3)
internal val Gold = Color(0xFFF9C74F)
internal val GoldEdge = Color(0xFFD9962B)
internal val Mint = Color(0xFF8ED1B2)
internal val MintDeep = Color(0xFF5FB08A)
internal val Sky = Color(0xFF9CC9EE)
internal val Ink = Color(0xFF6B3F33)
internal val Coral = Color(0xFFE66F5E)

private const val TAU = (2 * PI).toFloat()

/** A four-point sparkle of radius [r] centred on [c]. */
fun DrawScope.drawSparkle(c: Offset, r: Float, color: Color, alpha: Float = 1f) {
    val k = r * 0.14f
    val p = Path().apply {
        moveTo(c.x, c.y - r)
        quadraticTo(c.x + k, c.y - k, c.x + r, c.y)
        quadraticTo(c.x + k, c.y + k, c.x, c.y + r)
        quadraticTo(c.x - k, c.y + k, c.x - r, c.y)
        quadraticTo(c.x - k, c.y - k, c.x, c.y - r)
        close()
    }
    drawPath(p, color, alpha)
}

/** A paw print of width about [s], toes up, centred on [c]. */
fun DrawScope.drawPawPrint(c: Offset, s: Float, color: Color, alpha: Float = 1f) {
    drawOval(color, Offset(c.x - s * 0.30f, c.y - s * 0.02f), Size(s * 0.60f, s * 0.46f), alpha)
    for ((dx, dy, r) in listOf(Triple(-0.36f, -0.10f, 0.10f), Triple(-0.13f, -0.31f, 0.12f), Triple(0.13f, -0.31f, 0.12f), Triple(0.36f, -0.10f, 0.10f))) {
        drawCircle(color, s * r, Offset(c.x + s * dx, c.y + s * dy), alpha)
    }
}

private val ConfettiColors = listOf(Coral, Gold, Mint, Sky, Blush)

/**
 * Confetti and stars thrown up from [origin] and falling back, [progress] from 0 to 1. A pure function of the
 * progress, so it replays identically and costs nothing when not drawn.
 */
fun DrawScope.drawConfetti(progress: Float, origin: Offset, spread: Float, count: Int = 34, seed: Int = 7) {
    val p = progress.coerceIn(0f, 1f)
    if (p <= 0f || p >= 1f) return
    val fade = 1f - ((p - 0.7f) / 0.3f).coerceIn(0f, 1f)
    for (i in 0 until count) {
        val angle = (-PI / 2 + (hash01(seed + i) - 0.5f) * PI * 1.15f).toFloat()
        val speed = spread * (0.55f + 0.85f * hash01(seed + i + 500))
        val x = origin.x + cos(angle) * speed * p
        val y = origin.y + sin(angle) * speed * p + spread * 0.95f * p * p
        val color = ConfettiColors[i % ConfettiColors.size]
        if (i % 6 == 0) {
            drawSparkle(Offset(x, y), 7.dp.toPx() * (0.7f + 0.6f * hash01(seed + i + 900)), color, fade)
        } else {
            val w = 6.dp.toPx() * (0.8f + 0.6f * hash01(seed + i + 300))
            withTransform({
                translate(x, y)
                rotate(hash01(seed + i + 700) * 360f + p * 540f * (if (i % 2 == 0) 1 else -1))
            }) { drawRect(color, Offset(-w / 2, -w / 4), Size(w, w / 2), fade) }
        }
    }
}

/**
 * A few stars, paw prints and dots that drift slowly behind the content. Faint and slow on purpose: it is
 * a mood, not something to look at. Draws nothing that takes touches, and stands still when animations are off.
 */
@Composable
fun FloatingDecor(modifier: Modifier = Modifier, seed: Int = 3, count: Int = 9) {
    val clock = rememberAnimationClock()
    val tint = MaterialTheme.colorScheme.primary
    Canvas(modifier) {
        val t = clock.value
        for (i in 0 until count) {
            fun h(k: Int) = hash01(seed * 97 + i * 13 + k)
            val period = 7f + 6f * h(3)
            val x = h(1) * size.width + cos(t * TAU / (period * 1.3f) + h(5) * TAU) * 5.dp.toPx()
            val y = h(2) * size.height + sin(t * TAU / period + h(4) * TAU) * 8.dp.toPx()
            val twinkle = 0.55f + 0.45f * sin(t * TAU / (3f + 2f * h(7)) + h(8) * TAU)
            val alpha = (0.14f + 0.18f * h(6)) * twinkle
            val c = Offset(x, y)
            when (i % 3) {
                0 -> drawSparkle(c, (5f + 4f * h(9)).dp.toPx(), if (i % 2 == 0) Gold else Blush, alpha * 1.6f)
                1 -> withTransform({ rotate(-25f + 50f * h(10), c) }) { drawPawPrint(c, (13f + 6f * h(11)).dp.toPx(), tint, alpha) }
                else -> drawCircle(Blush, (2f + 2f * h(12)).dp.toPx(), c, alpha * 1.4f)
            }
        }
    }
}
