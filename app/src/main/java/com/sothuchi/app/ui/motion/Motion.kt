package com.sothuchi.app.ui.motion

import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

/**
 * The app's motion rules in one place, so every screen moves the same way.
 *
 * Lengths follow three bands: a micro-interaction (a tap, a toggle) takes 120–220 ms, a screen change
 * 200–350 ms and a celebration 500–900 ms. Springs are used where something should feel physical
 * (press, pop, the bar's pill); tweens with the "emphasized" curves where it should feel calm (screens).
 *
 * None of this waits for the person: animations run beside the action, never in front of it.
 */
object Motion {
    // Micro-interactions
    const val QUICK = 120
    const val MICRO = 180
    const val MICRO_MAX = 220

    // Screen changes
    const val FADE_OUT = 90
    const val STANDARD = 280
    const val SHEET = 340
    const val STANDARD_MAX = 350

    // Rewards
    const val COUNT = 650
    const val CELEBRATION = 700
    const val CELEBRATION_MAX = 900

    /** Slow at the end: things arriving. */
    val Decelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

    /** Slow at the start: things leaving. */
    val Accelerate = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

    /** Gap between the items of a list that arrives one by one, and how many of them wait their turn. */
    const val STAGGER_MS = 45
    const val STAGGER_MAX_ITEMS = 8

    /** How long item [index] of a staggered list waits. Later items don't wait longer: the whole list stays quick. */
    fun staggerDelay(index: Int): Int = index.coerceIn(0, STAGGER_MAX_ITEMS) * STAGGER_MS

    fun <T> standard(durationMs: Int = STANDARD, delayMs: Int = 0): FiniteAnimationSpec<T> = tween(durationMs, delayMs, Decelerate)
    fun <T> leave(durationMs: Int = STANDARD - 60): FiniteAnimationSpec<T> = tween(durationMs, 0, Accelerate)
    fun <T> micro(durationMs: Int = MICRO): FiniteAnimationSpec<T> = tween(durationMs, 0, Decelerate)

    /** A little overshoot: the press, the pop, the pill. */
    fun <T> bouncy(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow)

    /** Settles without wobbling: things that slide into place. */
    fun <T> settle(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)

    /** The band a duration belongs to, for the tests that keep the numbers above honest. */
    val microRange = QUICK..MICRO_MAX
    val screenRange = 200..STANDARD_MAX
    val celebrationRange = 500..CELEBRATION_MAX
}

/**
 * True when the phone is set to remove animations. Compose already finishes its own animations at once then;
 * this is for what it can't: waits between steps, particles, and anything driven by a clock.
 */
val LocalReduceMotion: ProvidableCompositionLocal<Boolean> = staticCompositionLocalOf { false }

@Composable
fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}
