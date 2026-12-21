package com.sothuchi.app.ui.mascot

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin

enum class Eyes { OPEN, HAPPY, WIDE, CLOSED }

enum class Mouth { SMILE, OPEN, WORRY }

/** Where every movable part of the cat is at one instant. Angles in degrees, distances in drawing units. */
data class CatPose(
    val eyes: Eyes = Eyes.OPEN,
    /** 1 open, 0 shut: the blink. */
    val eyeOpen: Float = 1f,
    val mouth: Mouth = Mouth.SMILE,
    /** The whole cat off the ground. */
    val lift: Float = 0f,
    /** Body stretch from breathing, around 0. */
    val breathe: Float = 0f,
    val headTilt: Float = 0f,
    val headDrop: Float = 0f,
    /** Ears folded down and out. */
    val earDroop: Float = 0f,
    val earWiggle: Float = 0f,
    val tail: Float = 0f,
    /** 0 paw on the ground, 1 held up. */
    val leftPaw: Float = 0f,
    val rightPaw: Float = 0f,
    val wave: Float = 0f,
    val bell: Float = 0f,
    /** Visibility of the little ticks and sparkles. */
    val sparkle: Float = 0f,
    /** Seconds into the confetti, or negative for none. */
    val confetti: Float = -1f,
    /** Visibility of the sweat drop, and how far it has slid. */
    val sweat: Float = 0f,
    val sweatSlide: Float = 0f,
    /** Seconds of sleeping (drives the rising Z letters), or negative when awake. */
    val sleeping: Float = -1f,
    /** Where the eyes glance, each from -1 (left, up) to 1 (right, down). */
    /** 0 paws down, 1 both paws over the eyes (while a password is typed). */
    val cover: Float = 0f,
    val lookX: Float = 0f,
    val lookY: Float = 0f,
)

private const val TAU = (2 * PI).toFloat()

private fun wave(t: Float, period: Float) = sin(t * TAU / period)

/** Eases a passing mood in and out, so it starts and ends at rest instead of jumping. */
private fun envelope(t: Float, total: Float): Float {
    val x = min(t / 0.25f, (total - t) / 0.4f).coerceIn(0f, 1f)
    return x * x * (3 - 2 * x)
}

/** A repeatable pseudo-random number in [0, 1) for [n]: the same each time, so the pose stays a pure function of time. */
internal fun hash01(n: Int): Float {
    val x = sin(n * 12.9898f) * 43758.5453f
    return x - floor(x)
}

/** Length of one stretch of the blink schedule, in seconds. */
internal const val BLINK_CYCLE = 4.2f

/**
 * A quick shut-and-open about once per cycle, never at the same moment twice, and now and then a double blink,
 * so the cat looks alive instead of ticking like a clock.
 */
internal fun blink(t: Float): Float {
    val cycle = floor(t / BLINK_CYCLE).toInt()
    val local = t - cycle * BLINK_CYCLE
    fun dip(centre: Float) = if (abs(local - centre) < 0.09f) abs(local - centre) / 0.09f else 1f
    val at = 0.8f + hash01(cycle) * 2.6f
    var open = dip(at)
    if (hash01(cycle + 101) > 0.72f) open = minOf(open, dip(at + 0.32f))
    return open
}

/** A burst of quick tail wagging every few seconds while the cat rests (degrees, around 0). */
internal fun tailWag(t: Float): Float {
    val local = t % 7f
    val burst = if (local in 5.2f..6.6f) envelope(local - 5.2f, 1.4f) else 0f
    return wave(t, 0.45f) * 22f * burst
}

/**
 * The cat's pose [t] seconds into [mood]. [gentle] tones HAPPY down (used for spending, which is
 * worth a smile but not a party). Pure, so it can be tested without a screen.
 */
fun catPose(mood: CatMood, t: Float, gentle: Boolean = false): CatPose {
    val rest = CatPose(breathe = wave(t, 3.2f) * 0.012f, tail = wave(t, 2.6f) * 9f + tailWag(t), headTilt = wave(t, 7f) * 3f, eyeOpen = blink(t))
    val total = mood.durationMs?.let { it / 1000f } ?: 0f
    val e = if (mood.durationMs == null) 1f else envelope(t, total)
    return when (mood) {
        CatMood.IDLE -> rest
        CatMood.HELLO -> rest.copy(
            eyes = Eyes.HAPPY, mouth = Mouth.OPEN, leftPaw = e, wave = sin(t * TAU * 2.2f) * 16f * e,
            headTilt = -7f * e + rest.headTilt * (1 - e), sparkle = e,
        )
        CatMood.HAPPY -> {
            val k = if (gentle) 0.4f else 1f
            rest.copy(
                eyes = Eyes.HAPPY, mouth = Mouth.OPEN, lift = abs(sin(t * PI.toFloat() * 2f)) * 16f * e * k,
                earWiggle = sin(t * TAU * 3.5f) * 9f * e * k, bell = sin(t * 14f) * 12f * e * k,
                sparkle = if (gentle) 0f else e,
            )
        }
        CatMood.CELEBRATE -> rest.copy(
            eyes = Eyes.HAPPY, mouth = Mouth.OPEN, lift = abs(sin(t * PI.toFloat() * 1.6f)) * 30f * e,
            leftPaw = e, rightPaw = e, wave = sin(t * TAU * 2f) * 8f * e, bell = sin(t * 16f) * 18f * e,
            tail = wave(t, 0.8f) * 16f, headTilt = wave(t, 1.25f) * 5f * e, sparkle = e, confetti = t,
        )
        CatMood.WORRIED -> rest.copy(
            eyes = Eyes.WIDE, mouth = Mouth.WORRY, earDroop = 24f * e, headDrop = 5f * e,
            headTilt = wave(t, 0.9f) * 2.5f * e, tail = wave(t, 2f) * 4f,
            sweat = e, sweatSlide = (t * 0.8f) % 1f,
        )
        CatMood.LISTEN -> rest.copy(
            eyes = Eyes.OPEN, mouth = Mouth.SMILE, headTilt = 10f + rest.headTilt,
            earWiggle = sin(t * TAU * 1.3f) * 5f, tail = wave(t, 1.6f) * 6f,
        )
        CatMood.SLEEP -> CatPose(
            eyes = Eyes.CLOSED, breathe = wave(t, 4.5f) * 0.022f, headTilt = 9f, headDrop = 10f + wave(t, 4.5f) * 1.5f,
            earDroop = 9f, sleeping = t,
        )
    }
}
