package com.sothuchi.app.ui.fx

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sothuchi.app.domain.TreeStage
import com.sothuchi.app.domain.leadingBlanks
import com.sothuchi.app.ui.LocalVi
import com.sothuchi.app.ui.mascot.CatMascot
import com.sothuchi.app.ui.mascot.CatMood
import com.sothuchi.app.ui.motion.LocalReduceMotion
import com.sothuchi.app.ui.motion.Motion
import com.sothuchi.app.ui.motion.rememberAnimationClock
import com.sothuchi.app.ui.tr
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private const val TAU = (2 * PI).toFloat()

/** What each jar last held, so coming back after saving more shows the new coin dropping in. */
private object LastJar {
    private val values = HashMap<String, Long>()
    fun get(key: String): Long? = values[key]
    fun put(key: String, value: Long) { values[key] = value }
}

/**
 * A jar that fills with coins as much of the income was kept (0 to 1). When [saved] is more than the last time
 * this jar was shown under [memoryKey], a coin drops in and the cat beside it is happy. [saved] and [rate] come
 * from the person's real entries (see `savingOf`); a jar with nothing kept stays empty.
 */
@Composable
fun SavingsJar(saved: Long, rate: Float, memoryKey: String, modifier: Modifier = Modifier) {
    val grew = remember(memoryKey) { LastJar.get(memoryKey)?.let { saved > it } == true }
    val calm = LocalReduceMotion.current
    val drop = remember(memoryKey) { Animatable(if (grew && !calm) 0f else 1f) }
    LaunchedEffect(memoryKey, saved) {
        if (grew && !calm) { drop.snapTo(0f); drop.animateTo(1f, tween(Motion.CELEBRATION - 100)) }
        LastJar.put(memoryKey, saved)
    }
    val target = if (saved > 0) max(rate, 0.07f) else 0f
    val level by animateFloatAsState(target, Motion.settle(), label = "jarLevel")
    val clock = rememberAnimationClock()
    Row(modifier, verticalAlignment = Alignment.Bottom) {
        Canvas(Modifier.size(width = 112.dp, height = 132.dp)) {
            val w = size.width
            val h = size.height
            val body = Offset(w * 0.10f, h * 0.24f)
            val bodySize = Size(w * 0.80f, h * 0.74f)
            val corner = CornerRadius(w * 0.22f)
            drawRoundRect(Color.White.copy(alpha = 0.55f), body, bodySize, corner)
            // Coins stacked from the bottom, one row per step of the level.
            val rows = 7
            val coinW = w * 0.25f
            val coinH = h * 0.085f
            val filled = level * rows
            for (r in 0 until ceil(filled).toInt().coerceAtMost(rows)) {
                val part = min(1f, filled - r)
                val y = body.y + bodySize.height - coinH * 1.15f - r * coinH * 0.88f
                for (k in 0 until 3) {
                    val x = w * 0.5f + (k - 1) * coinW * 0.95f + (if (r % 2 == 0) -coinW * 0.25f else coinW * 0.25f)
                    val lift = (1f - part) * 8.dp.toPx()
                    withTransform({ translate(0f, lift) }) {
                        drawOval(GoldEdge.copy(alpha = part), Offset(x - coinW / 2, y), Size(coinW, coinH))
                        drawOval(Gold.copy(alpha = part), Offset(x - coinW / 2 + 1.5f, y + 1f), Size(coinW - 3f, coinH - 3f))
                    }
                }
            }
            // A coin falling in through the neck.
            val d = drop.value
            if (d < 1f) {
                val cy = lerpf(-h * 0.05f, h * 0.62f, d * d)
                drawCircle(GoldEdge, w * 0.085f, Offset(w * 0.5f, cy))
                drawCircle(Gold, w * 0.065f, Offset(w * 0.5f, cy))
            }
            // Glass shine and outline, then the lid.
            drawRoundRect(Color.White.copy(alpha = 0.5f), Offset(w * 0.18f, h * 0.34f), Size(w * 0.06f, h * 0.38f), CornerRadius(w * 0.03f))
            drawRoundRect(Ink, body, bodySize, corner, style = Stroke(3.dp.toPx()))
            drawRoundRect(Coral, Offset(w * 0.20f, h * 0.07f), Size(w * 0.60f, h * 0.15f), CornerRadius(w * 0.07f))
            drawRoundRect(Ink, Offset(w * 0.20f, h * 0.07f), Size(w * 0.60f, h * 0.15f), CornerRadius(w * 0.07f), style = Stroke(3.dp.toPx()))
            if (saved > 0) {
                val t = clock.value
                for (i in 0 until 3) {
                    val a = 0.5f + 0.5f * sin(t * 2.2f + i * 2.1f)
                    drawSparkle(
                        Offset(w * (0.04f + 0.46f * i), h * (0.20f + 0.26f * ((i + 1) % 3))), (4f + 3f * a).dp.toPx(), Gold, a * 0.9f,
                    )
                }
            }
        }
        CatMascot(if (grew) CatMood.HAPPY else CatMood.IDLE, Modifier.width(62.dp).offset(x = (-4).dp))
    }
}

private fun lerpf(a: Float, b: Float, t: Float) = a + (b - a) * t

/**
 * The tree for [stage]: a seed, a sprout, a small tree, a leafy one, and one with fruit. When the stage changes
 * it grows or shrinks smoothly, and it sways gently while on screen.
 */
@Composable
fun FinancialTree(stage: TreeStage, modifier: Modifier = Modifier) {
    val growth by animateFloatAsState(stage.ordinal.toFloat(), spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessLow), label = "treeGrowth")
    val clock = rememberAnimationClock()
    Canvas(modifier.size(width = 112.dp, height = 132.dp)) {
        val w = size.width
        val h = size.height
        val g = growth
        val ground = h * 0.88f
        val cx = w / 2
        val sway = sin(clock.value * 1.3f) * (0.006f + 0.010f * g) * w
        // Soil.
        drawOval(Color(0xFFC8A47E), Offset(w * 0.12f, ground - h * 0.05f), Size(w * 0.76f, h * 0.13f))
        drawOval(Ink, Offset(w * 0.12f, ground - h * 0.05f), Size(w * 0.76f, h * 0.13f), style = Stroke(2.5.dp.toPx()))
        val trunkH = lerpf(0f, h * 0.40f, ((g - 0.4f) / 2.6f).coerceIn(0f, 1f))
        val topX = cx + sway * 1.4f
        val topY = ground - trunkH
        if (g < 0.6f) {
            // The seed, sitting in the soil.
            val s = (1f - g / 0.6f * 0.3f)
            drawOval(Color(0xFF9A6B4F), Offset(cx - w * 0.07f * s, ground - h * 0.10f), Size(w * 0.14f * s, h * 0.085f))
            drawOval(Ink, Offset(cx - w * 0.07f * s, ground - h * 0.10f), Size(w * 0.14f * s, h * 0.085f), style = Stroke(2.dp.toPx()))
        }
        if (trunkH > 0f) {
            drawLine(Ink, Offset(cx, ground - h * 0.02f), Offset(topX, topY), w * 0.075f + 4.dp.toPx(), StrokeCap.Round)
            drawLine(Color(0xFFB07A5B), Offset(cx, ground - h * 0.02f), Offset(topX, topY), w * 0.075f, StrokeCap.Round)
        }
        // Leaves: two for a sprout, growing into a round crown.
        val crown = lerpf(w * 0.05f, w * 0.30f, ((g - 0.6f) / 3.4f).coerceIn(0f, 1f))
        if (g >= 0.5f) {
            val centre = Offset(topX, topY - crown * 0.55f)
            val bumps = listOf(Offset(0f, 0f), Offset(-crown * 0.62f, crown * 0.22f), Offset(crown * 0.62f, crown * 0.22f), Offset(0f, -crown * 0.48f))
            val bumpCount = if (g < 1.5f) 2 else 4
            val rad = if (g < 1.5f) crown * 0.85f else crown * 0.78f
            for (b in bumps.take(bumpCount)) drawCircle(Ink, rad + 2.5.dp.toPx(), centre + b)
            for ((i, b) in bumps.take(bumpCount).withIndex()) drawCircle(if (i % 2 == 0) Mint else MintDeep, rad, centre + b)
            if (g >= 2.4f) {
                // A small kawaii face on the crown, like the cat's.
                val eye = crown * 0.20f
                drawCircle(Ink, 2.2.dp.toPx(), centre + Offset(-eye, crown * 0.05f))
                drawCircle(Ink, 2.2.dp.toPx(), centre + Offset(eye, crown * 0.05f))
                drawCircle(Blush, 3.4.dp.toPx(), centre + Offset(-eye * 1.9f, crown * 0.16f), 0.8f)
                drawCircle(Blush, 3.4.dp.toPx(), centre + Offset(eye * 1.9f, crown * 0.16f), 0.8f)
                drawArc(Ink, 20f, 140f, false, centre + Offset(-eye * 0.5f, crown * 0.06f), Size(eye, eye * 0.8f), style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round))
            }
            if (g >= 3.5f) {
                val fruit = ((g - 3.5f) * 2f).coerceIn(0f, 1f)
                for ((fx, fy) in listOf(-0.55f to -0.05f, 0.5f to 0.18f, 0.1f to -0.62f, -0.2f to 0.55f)) {
                    drawCircle(Ink, 5.5.dp.toPx() * fruit, centre + Offset(crown * fx, crown * fy))
                    drawCircle(Coral, 4.2.dp.toPx() * fruit, centre + Offset(crown * fx, crown * fy))
                }
                val t = clock.value
                drawSparkle(Offset(w * 0.12f, h * 0.2f), (5f + 2f * sin(t * 2f)).dp.toPx(), Gold, 0.9f)
                drawSparkle(Offset(w * 0.88f, h * 0.3f), (4f + 2f * sin(t * 2f + 2f)).dp.toPx(), Gold, 0.9f)
            }
        }
    }
}

/**
 * A month as a calendar (Monday first). A day with at least one entry in [days] gets a paw print stamped on it,
 * one after another when the month appears; days without entries stay bare. Today has a ring.
 */
@Composable
fun PawCalendar(ym: YearMonth, days: Set<Int>, modifier: Modifier = Modifier, today: LocalDate = LocalDate.now()) {
    val vi = LocalVi.current
    val labels = when {
        vi -> listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")
        com.sothuchi.app.l10n.L10n.code == "en" -> listOf("M", "T", "W", "T", "F", "S", "S")
        else -> java.time.DayOfWeek.values().map { it.getDisplayName(java.time.format.TextStyle.NARROW, com.sothuchi.app.l10n.L10n.locale) }
    }
    val blanks = leadingBlanks(ym)
    val rows = ceil((blanks + ym.lengthOfMonth()) / 7f).toInt()
    val stamped = days.sorted()
    Column(modifier) {
        Row(Modifier.fillMaxWidth()) {
            labels.forEach {
                Text(
                    it, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold,
                )
            }
        }
        for (r in 0 until rows) Row(Modifier.fillMaxWidth()) {
            for (c in 0 until 7) {
                val day = r * 7 + c - blanks + 1
                Box(Modifier.weight(1f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                    if (day in 1..ym.lengthOfMonth()) PawDay(ym, day, day in days, stamped.indexOf(day), ym.atDay(day) == today, ym.atDay(day) > today)
                }
            }
        }
    }
}

@Composable
private fun PawDay(ym: YearMonth, day: Int, has: Boolean, rank: Int, isToday: Boolean, future: Boolean) {
    val calm = LocalReduceMotion.current
    val stamp = remember(ym, day) { Animatable(if (has && !calm) 0f else 1f) }
    LaunchedEffect(ym, day, has) {
        if (!has || calm) { stamp.snapTo(1f); return@LaunchedEffect }
        stamp.snapTo(0f)
        delay(Motion.staggerDelay(rank / 2).toLong() + 120L)
        stamp.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium))
    }
    val ring = if (isToday) MaterialTheme.colorScheme.primary else Color.Transparent
    Canvas(Modifier.fillMaxSize().padding(2.dp)) {
        if (isToday) drawCircle(ring, size.minDimension / 2, style = Stroke(1.8.dp.toPx()))
        if (has) {
            val s = stamp.value
            val size = this.size.minDimension * 0.92f * (1.5f - 0.5f * s)
            drawPawPrint(Offset(this.size.width / 2, this.size.height * 0.58f), size, if (isToday) Coral else Blush, min(1f, s * 2f))
        }
    }
    Text(
        "$day", style = MaterialTheme.typography.labelSmall, fontSize = 10.sp,
        color = if (has) Ink else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (future) 0.35f else 0.8f),
        fontWeight = if (has || isToday) FontWeight.Bold else FontWeight.Normal,
    )
}

/**
 * A wallet whose flap lifts and lets coins pop out when [open], and closes again on tap. The caller shows the
 * real balance beside it; this is only the picture, so it needs no data of its own.
 */
@Composable
fun WalletOpening(open: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val f by animateFloatAsState(if (open) 1f else 0f, Motion.bouncy(), label = "walletOpen")
    val density = LocalDensity.current
    val dark = Color(0xFFC85A4B)
    Box(
        modifier.size(width = 112.dp, height = 112.dp)
            .clickable(remember { MutableInteractionSource() }, null, onClick = onToggle),
    ) {
        // The inside of the wallet.
        Box(
            Modifier.align(Alignment.BottomCenter).size(width = 104.dp, height = 76.dp)
                .background(dark, RoundedCornerShape(16.dp)).border(2.5.dp, Ink, RoundedCornerShape(16.dp)),
        )
        // The front pocket.
        Box(
            Modifier.align(Alignment.BottomCenter).size(width = 104.dp, height = 52.dp)
                .background(Coral, RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 16.dp, bottomEnd = 16.dp))
                .border(2.5.dp, Ink, RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 16.dp, bottomEnd = 16.dp)),
        )
        // The flap, hinged at its top edge, folding back as it opens.
        Box(
            Modifier.align(Alignment.BottomCenter).offset(y = (-38).dp).size(width = 104.dp, height = 38.dp)
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0.5f, 0f)
                    rotationX = -f * 160f
                    cameraDistance = 16f * density.density
                }
                .background(Color(0xFFEF8A7A), RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 22.dp, bottomEnd = 22.dp))
                .border(2.5.dp, Ink, RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 22.dp, bottomEnd = 22.dp)),
        )
        // Coins rise out of the wallet, in front of the folded flap, and fall back in when it closes.
        for ((i, dx) in listOf(-26, 0, 26).withIndex()) {
            val rise = (f * (34 + 4 * (i % 2))).dp
            Box(
                Modifier.align(Alignment.BottomCenter).offset(x = dx.dp, y = (-34).dp - rise)
                    .size(24.dp).graphicsLayer { alpha = min(1f, f * 2f); scaleX = 0.6f + 0.4f * f; scaleY = 0.6f + 0.4f * f }
                    .background(Gold, CircleShape).border(2.5.dp, GoldEdge, CircleShape),
            )
        }
        Box(
            Modifier.align(Alignment.BottomCenter).offset(y = (-36).dp).size(14.dp).graphicsLayer { alpha = 1f - min(1f, f * 3f) }
                .background(Gold, CircleShape).border(2.dp, Ink, CircleShape),
        )
    }
}
