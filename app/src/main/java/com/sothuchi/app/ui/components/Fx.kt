package com.sothuchi.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sothuchi.app.R
import com.sothuchi.app.data.TxnType
import com.sothuchi.app.ui.motion.LocalReduceMotion
import com.sothuchi.app.ui.motion.Motion
import com.sothuchi.app.ui.theme.Red
import com.sothuchi.app.ui.tr
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.atan2
import kotlin.math.min

/*
 * Effects that play over the screen. None of them takes touches or waits for anything: they only draw.
 */

/** Which reward to play for a saved entry. */
enum class SaveKind { COIN, RECEIPT, CHECK }

private val CoinGold = Color(0xFFF9C74F)
private val CoinEdge = Color(0xFFD9962B)

private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

/**
 * The cat's paw sweeps across the screen from the lower left to the upper right, leaving small prints that
 * fade out. Plays each time [trigger] goes up; the caller decides when that is, so it stays an occasional treat.
 */
@Composable
fun PawSwipe(trigger: Int, modifier: Modifier = Modifier) {
    val progress = remember { Animatable(1f) }
    var played by rememberSaveable { mutableIntStateOf(trigger) }
    val paw = painterResource(R.drawable.paw)
    val calm = LocalReduceMotion.current
    LaunchedEffect(trigger) {
        if (trigger == played) return@LaunchedEffect
        played = trigger
        if (calm) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(1f, tween(Motion.CELEBRATION - 100, easing = LinearEasing))
    }
    val glow = MaterialTheme.colorScheme.primary
    Canvas(modifier.fillMaxSize()) {
        val p = progress.value
        if (p >= 1f) return@Canvas
        val from = Offset(size.width * 0.08f, size.height * 0.80f)
        val to = Offset(size.width * 0.92f, size.height * 0.20f)
        val angle = Math.toDegrees(atan2((to.y - from.y).toDouble(), (to.x - from.x).toDouble())).toFloat() + 90f
        val side = size.minDimension * 0.045f
        val prints = 6
        for (i in 0 until prints) {
            val at = (i + 0.6f) / (prints + 0.6f)
            val age = (p - at) / 0.5f
            if (age < 0f || age > 1f) continue
            val pop = min(1f, age * 7f)
            val x = lerp(from.x, to.x, at) + (if (i % 2 == 0) -1 else 1) * side * 0.8f
            val y = lerp(from.y, to.y, at)
            val s = 22.dp.toPx() * (0.6f + 0.4f * pop)
            withTransform({
                translate(x - s / 2, y - s / 2)
                rotate(angle + (if (i % 2 == 0) -12f else 12f), Offset(s / 2, s / 2))
            }) {
                with(paw) { draw(Size(s, s), alpha = (1f - age) * 0.85f) }
            }
        }
        // The paw itself, a little bigger, arriving first and fading out at the end.
        val lead = Offset(lerp(from.x, to.x, p), lerp(from.y, to.y, p))
        val fade = min(1f, min(p / 0.12f, (1f - p) / 0.2f))
        drawCircle(glow.copy(alpha = 0.10f * fade), 110.dp.toPx(), lead)
        val s = 54.dp.toPx()
        withTransform({
            translate(lead.x - s / 2, lead.y - s / 2)
            rotate(angle, Offset(s / 2, s / 2))
        }) {
            with(paw) { draw(Size(s, s), alpha = fade) }
        }
    }
}

/**
 * What plays after an entry is saved, each time [trigger] goes up:
 * - income: coins fly into the wallet (up to the balance on Overview, else down to its tab);
 * - spending: a receipt pops up and slips away;
 * - anything else: a check mark.
 */
@Composable
fun SaveFx(trigger: Int, kind: SaveKind, toBalance: Boolean, modifier: Modifier = Modifier) {
    when (kind) {
        SaveKind.CHECK -> SavedBurst(trigger, modifier)
        SaveKind.COIN -> CoinsFx(trigger, toBalance, modifier)
        SaveKind.RECEIPT -> ReceiptFx(trigger, modifier)
    }
}

@Composable
private fun CoinsFx(trigger: Int, toBalance: Boolean, modifier: Modifier) {
    val progress = remember { Animatable(1f) }
    var played by rememberSaveable { mutableIntStateOf(trigger) }
    val calm = LocalReduceMotion.current
    LaunchedEffect(trigger) {
        if (trigger == played) return@LaunchedEffect
        played = trigger
        if (calm) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(1f, tween(Motion.CELEBRATION, easing = LinearEasing))
    }
    Canvas(modifier.fillMaxSize()) {
        val p = progress.value
        if (p >= 1f) return@Canvas
        val start = Offset(size.width * 0.5f, size.height * 0.72f)
        val end = if (toBalance) Offset(size.width * 0.5f, size.height * 0.27f) else Offset(size.width * 0.1f, size.height - 56.dp.toPx())
        val coins = 3
        for (i in 0 until coins) {
            // Each coin leaves a little after the one before, and bends its path a different way.
            val local = ((p - i * 0.11f) / 0.66f).coerceIn(0f, 1f)
            if (local <= 0f || local >= 1f) continue
            val t = LinearOutSlowInEasing.transform(local)
            val bend = (i - 1) * size.width * 0.16f
            val control = Offset((start.x + end.x) / 2 + bend, min(start.y, end.y) - size.height * 0.08f)
            val x = (1 - t) * (1 - t) * start.x + 2 * (1 - t) * t * control.x + t * t * end.x
            val y = (1 - t) * (1 - t) * start.y + 2 * (1 - t) * t * control.y + t * t * end.y
            val radius = 15.dp.toPx() * lerp(1f, 0.55f, t)
            val alpha = min(1f, min(local / 0.12f, (1f - local) / 0.18f))
            drawCircle(CoinEdge.copy(alpha = alpha), radius, Offset(x, y))
            drawCircle(CoinGold.copy(alpha = alpha), radius * 0.82f, Offset(x, y))
            drawCircle(Color.White.copy(alpha = 0.55f * alpha), radius * 0.2f, Offset(x - radius * 0.3f, y - radius * 0.3f))
        }
        // A ring where the last coin lands.
        val land = ((p - 0.6f) / 0.4f).coerceIn(0f, 1f)
        if (land > 0f) drawCircle(CoinGold.copy(alpha = (1f - land) * 0.7f), lerp(8.dp.toPx(), 38.dp.toPx(), land), end, style = Stroke(3.dp.toPx()))
    }
}

@Composable
private fun ReceiptFx(trigger: Int, modifier: Modifier) {
    val pop = remember { Animatable(0f) }
    val away = remember { Animatable(0f) }
    var played by rememberSaveable { mutableIntStateOf(trigger) }
    val calm = LocalReduceMotion.current
    LaunchedEffect(trigger) {
        if (trigger == played) return@LaunchedEffect
        played = trigger
        if (calm) return@LaunchedEffect
        pop.snapTo(0.4f); away.snapTo(0f)
        launch { pop.animateTo(1f, Motion.bouncy()) }
        delay(Motion.CELEBRATION - 280L)
        away.animateTo(1f, tween(280, easing = Motion.Accelerate))
    }
    if (away.value >= 1f || pop.value == 0f) return
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(76.dp).graphicsLayer {
                scaleX = pop.value; scaleY = pop.value
                rotationZ = -8f * (1f - away.value) + 10f * away.value
                translationY = away.value * 70.dp.toPx()
                alpha = 1f - away.value
            }.background(MaterialTheme.colorScheme.surface, RoundedCornerShape(22.dp)).padding(2.dp)
                .background(Red.copy(alpha = 0.12f), RoundedCornerShape(20.dp)),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.AutoMirrored.Outlined.ReceiptLong, null, Modifier.size(40.dp), tint = Red) }
    }
}

/**
 * The speed dial over the add button: Expense, Income and Transfer fan out of it with a little spring, one
 * after another. Tapping outside closes it. The bar and its tabs stay usable underneath.
 */
@Composable
fun AddFan(open: Boolean, bottomBarHeight: androidx.compose.ui.unit.Dp, onDismiss: () -> Unit, onPick: (TxnType) -> Unit, onVoice: () -> Unit = {}) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(open) {
        if (open) shown = true else { delay(Motion.STANDARD.toLong()); shown = false }
    }
    val scrim by animateFloatAsState(if (open) 1f else 0f, Motion.micro(), label = "fanScrim")
    if (!shown && !open) return
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize().padding(bottom = bottomBarHeight)
                .background(Color(0xFF241433).copy(alpha = 0.62f * scrim))
                .clickable(remember { MutableInteractionSource() }, null, onClick = onDismiss),
        )
        // Where the add button's centre is, measured up from the bottom edge.
        Box(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 51.dp).size(0.dp)) {
            // Glass bubbles on an arc around the add button, each drifting gently like a bubble in water.
            data class Slot(val type: TxnType?, val icon: ImageVector, val label: String, val color: Color, val degrees: Float)
            val slots = listOf(
                Slot(TxnType.EXPENSE, Icons.Default.ArrowDownward, tr("Expense", "Chi tiền"), Color(0xFFFF8A7A), -157f),
                Slot(TxnType.INCOME, Icons.Default.ArrowUpward, tr("Income", "Thu tiền"), Color(0xFF7FD08A), -112f),
                Slot(TxnType.TRANSFER, Icons.Default.SwapHoriz, tr("Transfer", "Chuyển ví"), Color(0xFFFFC066), -68f),
                Slot(null, Icons.Default.Mic, tr("Speak", "Nói"), Color(0xFFB59CFF), -23f),
            )
            val calm = com.sothuchi.app.ui.motion.LocalReduceMotion.current
            val drift = androidx.compose.animation.core.rememberInfiniteTransition(label = "drift")
            slots.forEachIndexed { i, s ->
                var armed by remember { mutableStateOf(false) }
                LaunchedEffect(open) { if (open) delay(i * 60L); armed = open }
                val t by animateFloatAsState(
                    if (armed) 1f else 0f,
                    spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMediumLow), label = "fan$i",
                )
                val bob by drift.animateFloat(
                    -1f, 1f,
                    androidx.compose.animation.core.infiniteRepeatable(
                        androidx.compose.animation.core.tween(4500, delayMillis = i * 500, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                        androidx.compose.animation.core.RepeatMode.Reverse,
                    ),
                    label = "bob$i",
                )
                // Out from the button along its angle, sweeping in a little from the side as it opens.
                val angle = Math.toRadians((s.degrees - (1f - t) * 50f).toDouble())
                val radius = 116f * t
                val x = (kotlin.math.cos(angle) * radius).toFloat()
                val y = (kotlin.math.sin(angle) * radius).toFloat() - 38f * t + if (calm) 0f else bob * 4f
                Column(
                    Modifier.wrapContentSize(Alignment.Center, unbounded = true)
                        // The label sits above the bubble, so lift the pair until the bubble is centred on its spot.
                        .offset(x = x.dp, y = (y - 14f).dp)
                        .graphicsLayer { scaleX = t; scaleY = t; alpha = min(1f, t * 1.5f) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        s.label, Modifier.padding(bottom = 6.dp).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.30f))
                            .padding(horizontal = 10.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, color = Color.White,
                    )
                    Box(
                        Modifier.size(64.dp).bounceClick(shape = CircleShape) { if (s.type == null) onVoice() else onPick(s.type) }.drawBehind { glassBubble(s.color) },
                        contentAlignment = Alignment.Center,
                    ) { Icon(s.icon, s.label, Modifier.size(30.dp), tint = Color.White) }
                }
            }
        }
    }
}

/** A glass bubble: clear in the middle, tinted and brighter at the rim, with a highlight on top and a soft glow below. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.glassBubble(tint: Color) {
    val r = size.minDimension / 2f
    val c = center
    // A soft coloured glow under it.
    drawCircle(tint.copy(alpha = 0.35f), r * 1.25f, c.copy(y = c.y + r * 0.12f), blendMode = androidx.compose.ui.graphics.BlendMode.Plus)
    drawCircle(
        androidx.compose.ui.graphics.Brush.radialGradient(
            listOf(tint.copy(alpha = 0.30f), tint.copy(alpha = 0.50f), tint.copy(alpha = 0.80f)),
            center = c, radius = r,
        ),
        r, c,
    )
    // The rim catches light at the top left and bottom right.
    drawCircle(
        androidx.compose.ui.graphics.Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.95f), Color.White.copy(alpha = 0.18f), Color.White.copy(alpha = 0.7f)),
            start = Offset(0f, 0f), end = Offset(size.width, size.height),
        ),
        r - 1.5.dp.toPx(), c, style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()),
    )
    // The highlight.
    drawOval(Color.White.copy(alpha = 0.75f), Offset(c.x - r * 0.62f, c.y - r * 0.78f), androidx.compose.ui.geometry.Size(r * 0.7f, r * 0.34f))
    drawArc(
        Color.White.copy(alpha = 0.45f), 20f, 50f, false, Offset(c.x - r * 0.72f, c.y - r * 0.72f),
        androidx.compose.ui.geometry.Size(r * 1.44f, r * 1.44f), style = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round),
    )
}
