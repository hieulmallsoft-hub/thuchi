// Lucian UX/UI Prompt #066 · MIT License (c) 2026 Seokwoooo · https://lucianlabs.dev/uxui-prompt/#066
package com.sothuchi.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sothuchi.app.ui.motion.rememberReduceMotion
import com.sothuchi.app.ui.tr

/** The curve most of the movement uses (cubic-bezier .2 .8 .2 1). */
private val Ease = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

/** A small overshoot for the press bounce (cubic-bezier .34 1.45 .64 1). */
private val Bounce = CubicBezierEasing(0.34f, 1.45f, 0.64f, 1f)

/**
 * Sign-in with a provider. Pressing it folds the email form away, the button shows a spinner while the
 * request runs, and when it ends without an account a "use another method" button brings the form back.
 * On success the screen itself changes to the signed-in view, so the connected state is not shown here.
 *
 * [busy] is the request running; [onPick] starts it; [onUseAnother] clears what it left behind.
 * [message] shows the outcome of the request when the form is folded away; [email] is the email form.
 */
@Composable
fun SocialSignIn(
    label: String,
    logo: Painter,
    busy: Boolean,
    orText: String,
    onPick: () -> Unit,
    onUseAnother: () -> Unit,
    message: @Composable () -> Unit,
    email: @Composable () -> Unit,
) {
    val reduce = rememberReduceMotion()
    val fast = if (reduce) 0 else 300
    val slow = if (reduce) 0 else 450
    var picked by rememberSaveable { mutableStateOf(false) }
    // The request has finished and there is still no account: offer the way back.
    val ended = picked && !busy

    Column(Modifier.fillMaxWidth()) {
        ProviderButton(label, logo, busy, reduce) {
            picked = true
            onPick()
        }
        AnimatedVisibility(
            visible = ended,
            enter = fadeIn(tween(fast)) + expandVertically(tween(slow, easing = Ease)),
            exit = fadeOut(tween(fast)) + shrinkVertically(tween(slow, easing = Ease)),
        ) {
            OutlinedButton(
                onClick = {
                    picked = false
                    onUseAnother()
                },
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(46.dp),
                shape = RoundedCornerShape(15.dp),
            ) { Text(tr("Use another method", "Dùng cách khác"), fontWeight = FontWeight.Bold) }
        }
        if (picked) Box(Modifier.padding(top = 10.dp)) { message() }
    }
    AnimatedVisibility(
        visible = !picked,
        enter = fadeIn(tween(fast)) + expandVertically(tween(slow, easing = Ease)),
        exit = fadeOut(tween(fast)) + shrinkVertically(tween(slow, easing = Ease)),
    ) {
        Column(Modifier.fillMaxWidth().padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OrLine(orText)
            email()
        }
    }
}

/** The provider button: logo, label, and a spinner slot on the right that opens while connecting. */
@Composable
private fun ProviderButton(label: String, logo: Painter, busy: Boolean, reduce: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val press by animateFloatAsState(
        if (pressed && !reduce) 0.98f else 1f,
        tween(if (reduce) 0 else 300, easing = Bounce), label = "press",
    )
    val slot by animateDpAsState(
        if (busy) 22.dp else 0.dp, tween(if (reduce) 0 else 300, easing = Ease), label = "spinner-slot",
    )
    val connecting = tr("Connecting", "Đang kết nối")
    Surface(
        onClick = onClick,
        enabled = !busy,
        modifier = Modifier.fillMaxWidth().height(54.dp)
            .graphicsLayer { scaleX = press; scaleY = press }
            .semantics { if (busy) stateDescription = connecting },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
        interactionSource = source,
    ) {
        Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(logo, contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Text(
                label, Modifier.weight(1f),
                fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Box(Modifier.width(slot).height(22.dp), contentAlignment = Alignment.Center) {
                if (slot > 0.dp) Spinner(reduce)
            }
        }
    }
}

/** A thick-ish arc that turns while connecting. With "remove animations" on it stays still. */
@Composable
private fun Spinner(reduce: Boolean) {
    val turn = rememberInfiniteTransition(label = "spin")
    val angle by turn.animateFloat(0f, 360f, infiniteRepeatable(tween(700, easing = LinearEasing)), label = "spin")
    val color = LocalContentColor.current
    Canvas(Modifier.size(22.dp)) {
        val w = 2.5.dp.toPx()
        drawArc(
            color = color,
            startAngle = if (reduce) 0f else angle,
            sweepAngle = 270f,
            useCenter = false,
            topLeft = Offset(w / 2, w / 2),
            size = Size(size.width - w, size.height - w),
            style = Stroke(width = w),
        )
    }
}

/** A hairline, the word, a hairline. */
@Composable
private fun OrLine(text: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Hairline()
        Text(
            text, Modifier.padding(horizontal = 10.dp),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Hairline()
    }
}

@Composable
private fun RowScope.Hairline() {
    Box(Modifier.weight(1f).height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
}
