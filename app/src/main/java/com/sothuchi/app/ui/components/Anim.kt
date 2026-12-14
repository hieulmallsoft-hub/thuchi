package com.sothuchi.app.ui.components

import com.sothuchi.app.ui.MASKED
import com.sothuchi.app.ui.LocalHideAmounts
import com.sothuchi.app.ui.theme.Green
import androidx.compose.ui.Alignment
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.Icon
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.animation.core.*
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToLong

/**
 * Clickable that shrinks a little while pressed and springs back: makes taps feel physical.
 * Put it before background/border modifiers so they shrink too; [shape] clips the ripple.
 */
@Composable
fun Modifier.bounceClick(enabled: Boolean = true, pressedScale: Float = 0.92f, shape: Shape? = null, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) pressedScale else 1f,
        spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium), label = "press",
    )
    return this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .then(if (shape != null) Modifier.clip(shape) else Modifier)
        .clickable(source, LocalIndication.current, enabled = enabled, onClick = onClick)
}

/** Fades and slides content up when it first appears; [index] staggers a list so items arrive one by one. */
@Composable
fun Modifier.appear(index: Int = 0, distance: Float = 36f): Modifier {
    val alpha = remember { Animatable(0f) }
    val shift = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        delay(index.coerceAtMost(10) * 55L)
        launch { alpha.animateTo(1f, tween(350)) }
        shift.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow))
    }
    return graphicsLayer {
        this.alpha = alpha.value
        translationY = shift.value * distance.dp.toPx()
    }
}

/**
 * A number that counts from its previous value to the new one (from 0 the first time), formatted by [format].
 * Uses Long arithmetic so big amounts stay exact.
 */
@Composable
fun AnimatedAmount(
    value: Long,
    format: (Long) -> String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
    style: TextStyle = LocalTextStyle.current,
    hidden: Boolean = false,
    durationMs: Int = 800,
) {
    var shown by remember { mutableLongStateOf(0L) }
    LaunchedEffect(value) {
        val start = shown
        val p = Animatable(0f)
        p.animateTo(1f, tween(durationMs, easing = FastOutSlowInEasing)) {
            shown = start + ((value - start) * this.value.toDouble()).roundToLong()
        }
        shown = value
    }
    Text(
        if (hidden || LocalHideAmounts.current) MASKED else format(shown),
        modifier, color = color, fontSize = fontSize, fontWeight = fontWeight, style = style, maxLines = 1,
    )
}

/** An emoji that gently floats up and down, for empty states. */
@Composable
fun FloatingEmoji(emoji: String, fontSize: TextUnit) {
    val t = rememberInfiniteTransition(label = "float")
    val y by t.animateFloat(
        -5f, 5f, infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "y",
    )
    val r by t.animateFloat(
        -4f, 4f, infiniteRepeatable(tween(1900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "r",
    )
    Text(emoji, fontSize = fontSize, modifier = Modifier.offset(y = y.dp).graphicsLayer { rotationZ = r })
}

/** Shakes sideways: call [shake] when something is wrong (e.g. Save with no amount). */
class Shaker {
    val offset = Animatable(0f)
    suspend fun shake() {
        for (x in listOf(14f, -12f, 9f, -6f, 3f)) offset.animateTo(x, tween(45))
        offset.animateTo(0f, spring(dampingRatio = 0.4f))
    }
}

fun Modifier.shake(s: Shaker): Modifier = graphicsLayer { translationX = s.offset.value * density }

/**
 * A check mark that pops up in the middle of the screen and fades away, each time [trigger] goes up.
 * It only draws (no pointer input), so it never delays or blocks the next tap.
 */
@Composable
fun SavedBurst(trigger: Int, modifier: Modifier = Modifier) {
    val pop = remember { Animatable(0f) }
    val alpha = remember { Animatable(0f) }
    val ring = remember { Animatable(0f) }
    // Remember what was already played, so a rotation doesn't replay it.
    var played by rememberSaveable { mutableIntStateOf(trigger) }
    LaunchedEffect(trigger) {
        if (trigger == played) return@LaunchedEffect
        played = trigger
        pop.snapTo(0.3f); ring.snapTo(0f); alpha.snapTo(1f)
        launch { pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow)) }
        launch { ring.animateTo(1f, tween(600, easing = LinearOutSlowInEasing)) }
        delay(550)
        alpha.animateTo(0f, tween(220))
    }
    if (alpha.value == 0f) return
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(84.dp).graphicsLayer { scaleX = 1f + ring.value; scaleY = 1f + ring.value; this.alpha = (1f - ring.value) * alpha.value }
                .border(2.dp, Green, CircleShape),
        )
        Box(
            Modifier.size(84.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value; this.alpha = alpha.value }
                .background(Green, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Default.Check, null, Modifier.size(44.dp), tint = Color.White) }
    }
}
