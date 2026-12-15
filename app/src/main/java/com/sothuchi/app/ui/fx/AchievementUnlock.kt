package com.sothuchi.app.ui.fx

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sothuchi.app.domain.Achievement
import com.sothuchi.app.ui.mascot.CatMascot
import com.sothuchi.app.ui.mascot.CatMood
import com.sothuchi.app.ui.motion.LocalReduceMotion
import com.sothuchi.app.ui.motion.Motion
import com.sothuchi.app.ui.tr
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What an achievement looks like to the person: a symbol, a name and what it took. */
data class AchievementText(val symbol: String, val title: String, val how: String)

@Composable
fun achievementText(a: Achievement): AchievementText = when (a) {
    Achievement.FIRST_ENTRY -> AchievementText("🐾", tr("First entry", "Ghi chép đầu tiên"), tr("You recorded your first entry.", "Bạn đã ghi khoản thu chi đầu tiên."))
    Achievement.WEEK_STREAK -> AchievementText("🔥", tr("7 days in a row", "7 ngày liên tiếp"), tr("You recorded something 7 days running.", "Bạn ghi chép 7 ngày liền, mèo tự hào về bạn."))
    Achievement.SAVER -> AchievementText("🌱", tr("A month to be proud of", "Tháng dư dả"), tr("You kept at least 20% of a month's income.", "Giữ lại ít nhất 20% thu nhập của một tháng."))
}

/** A round medal: gold with the symbol when [unlocked], a pale outline when not yet. */
@Composable
fun AchievementBadge(a: Achievement, unlocked: Boolean, size: Dp = 52.dp, modifier: Modifier = Modifier) {
    val text = achievementText(a)
    Box(
        modifier.size(size).clip(CircleShape)
            .background(if (unlocked) Brush.linearGradient(listOf(Color(0xFFFFE08A), Gold, GoldEdge)) else Brush.linearGradient(listOf(Color(0xFFEFE6DF), Color(0xFFE2D6CD))))
            .border(2.5.dp, if (unlocked) Ink else Ink.copy(alpha = 0.25f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(text.symbol, fontSize = (size.value * 0.46f).sp, modifier = Modifier.graphicsLayer { alpha = if (unlocked) 1f else 0.28f })
    }
}

/**
 * Plays when [achievement] is newly reached: the card drops in from the top, its medal pops and a light sweeps
 * over it, stars and confetti burst, and the cat celebrates. It covers nothing the person needs (the card is
 * at the top, the confetti only draws) and closes itself after a few seconds, or on a tap on the card.
 */
@Composable
fun AchievementUnlock(achievement: Achievement?, onDone: () -> Unit, modifier: Modifier = Modifier) {
    if (achievement == null) return
    val calm = LocalReduceMotion.current
    val slide = androidx.compose.runtime.remember(achievement) { Animatable(if (calm) 1f else 0f) }
    val pop = androidx.compose.runtime.remember(achievement) { Animatable(if (calm) 1f else 0.3f) }
    val sweep = androidx.compose.runtime.remember(achievement) { Animatable(if (calm) 1f else 0f) }
    val burst = androidx.compose.runtime.remember(achievement) { Animatable(if (calm) 1f else 0f) }
    LaunchedEffect(achievement) {
        if (!calm) {
            launch { slide.animateTo(1f, Motion.standard(Motion.SHEET)) }
            launch { pop.animateTo(1f, Motion.bouncy()) }
            launch { delay(260); sweep.animateTo(1f, tween(Motion.CELEBRATION - 100, easing = LinearEasing)) }
            launch { delay(180); burst.animateTo(1f, tween(Motion.CELEBRATION_MAX, easing = LinearEasing)) }
        }
        delay(4200)
        slide.animateTo(0f, Motion.leave())
        onDone()
    }
    val text = achievementText(achievement)
    Box(modifier.fillMaxSize()) {
        // Confetti only draws, so the screen underneath keeps working through it.
        Canvas(Modifier.fillMaxSize()) {
            drawConfetti(burst.value, Offset(size.width / 2, 150.dp.toPx()), spread = size.width * 0.6f, seed = achievement.ordinal * 31 + 5)
        }
        Row(
            Modifier.statusBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp).fillMaxWidth()
                .graphicsLayer { translationY = -(1f - slide.value) * 180.dp.toPx(); alpha = slide.value }
                .clip(RoundedCornerShape(26.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.5.dp, Gold, RoundedCornerShape(26.dp))
                .clickable(remember { MutableInteractionSource() }, null) { onDone() }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value }
                    .drawWithContent {
                        drawContent()
                        // A band of light crossing the medal, left to right.
                        val x = -size.width + (size.width * 3f) * sweep.value
                        if (sweep.value in 0.01f..0.99f) drawRect(
                            Brush.linearGradient(
                                listOf(Color.Transparent, Color.White.copy(alpha = 0.75f), Color.Transparent),
                                start = Offset(x, 0f), end = Offset(x + size.width * 0.8f, size.height * 0.6f),
                            ),
                        )
                    }.clip(CircleShape),
            ) { AchievementBadge(achievement, unlocked = true, size = 60.dp) }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(tr("New badge!", "Huy hiệu mới!"), style = MaterialTheme.typography.labelMedium, color = Coral, fontWeight = FontWeight.Bold)
                Text(text.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                Text(text.how, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            CatMascot(CatMood.CELEBRATE, Modifier.width(60.dp))
        }
    }
}
