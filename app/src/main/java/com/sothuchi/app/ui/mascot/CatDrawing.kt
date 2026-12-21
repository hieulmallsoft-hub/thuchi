package com.sothuchi.app.ui.mascot

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * The cat, drawn part by part so each can move on its own. Coordinates are in a fixed space; the drawing
 * covers x -14..242 and y -40..262 of it, leaving head room for jumps, Z letters and confetti.
 */
internal const val CAT_WIDTH = 256f
internal const val CAT_HEIGHT = 302f
private const val ORIGIN_X = 14f
private const val ORIGIN_Y = 40f

private val Line = Color(0xFF6B3F33)
private val Cream = Color(0xFFFFFBF5)
private val Orange = Color(0xFFF8B766)
private val Pink = Color(0xFFFFC4B8)
private val Blush = Color(0xFFFAB0A6)
private val Collar = Color(0xFFEC7565)
private val Gold = Color(0xFFF9C74F)
private val Tongue = Color(0xFFC9564C)
private val Mint = Color(0xFF8ED1B2)
private val Sky = Color(0xFF9CC9EE)

/** Outlines are parsed once and reused on every frame. */
private fun path(d: String): Path = PathParser().parsePathString(d).toPath()

private object Shape {
    val tail = path("M160,230C202,232 214,196 206,168C202,154 188,154 186,166")
    val arm = path("M70,196C36,186 8,156 4,116C2,92 20,80 36,86C48,90 48,104 50,116C56,140 72,158 92,168Z")
    val body = path("M70,160C52,190 48,230 56,262L166,262C174,228 168,190 148,160Z")
    val bodyPatch = path("M152,172C166,194 170,214 168,234C154,232 142,218 140,198C139,186 144,176 152,172Z")
    val frontPaw = path("M68,262C66,246 74,240 88,240C102,240 110,246 108,262Z")
    val earLeft = path("M30,86C24,52 30,18 42,16C52,15 76,34 90,46Z")
    val earRight = path("M170,86C176,52 170,18 158,16C148,15 124,34 110,46Z")
    val innerLeft = path("M40,60C38,44 40,32 45,30C51,30 62,38 70,46Z")
    val innerRight = path("M160,60C162,44 160,32 155,30C149,30 138,38 130,46Z")
    val head = path("M100,34C150,34 182,62 182,102C182,142 150,162 100,162C50,162 18,142 18,102C18,62 50,34 100,34Z")
    val headPatch = path("M27,72C40,48 62,36 90,35C92,52 82,68 64,72C50,75 36,74 27,72Z")
    val happyEyes = path("M54,102Q67,84 80,102M120,102Q133,84 146,102")
    val closedEyes = path("M54,96Q67,108 80,96M120,96Q133,108 146,96")
    val smile = path("M82,116Q91,128 100,117Q109,128 118,116")
    val openMouth = path("M84,116C85,146 115,146 116,116Q108,120 100,114Q92,120 84,116Z")
    val tongue = path("M91,134Q100,126 109,134Q100,142 91,134Z")
    val worry = path("M86,128Q93,120 100,126Q107,132 114,124")
    val whiskers = path("M32,100L6,94M32,113L4,114M36,125L12,134M168,100L194,94M168,113L196,114M164,125L188,134")
    val collar = path("M76,156Q120,184 164,156")
    val drop = path("M0,0C6,10 12,16 12,24C12,31 7,36 0,36C-7,36 -12,31 -12,24C-12,16 -6,10 0,0Z")
    val sparkle = path("M0,-12Q2,-2 12,0Q2,2 0,12Q-2,2 -12,0Q-2,-2 0,-12Z")
    val zed = path("M-9,-9L9,-9L-9,9L9,9")
}

private fun stroke(width: Float) = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round)

private fun DrawScope.shape(p: Path, fill: Color, width: Float = 6f) {
    drawPath(p, fill)
    drawPath(p, Line, style = stroke(width))
}

private fun DrawScope.oval(cx: Float, cy: Float, rx: Float, ry: Float, color: Color) =
    drawOval(color, Offset(cx - rx, cy - ry), Size(rx * 2, ry * 2))

/** Draws the whole cat in [pose], scaled to the canvas width. */
internal fun DrawScope.drawCat(pose: CatPose) {
    val unit = size.width / CAT_WIDTH
    withTransform({
        scale(unit, unit, Offset.Zero)
        translate(ORIGIN_X, ORIGIN_Y)
    }) {
        translate(top = -pose.lift) {
            tail(pose)
            body(pose)
            head(pose)
            collar(pose)
            // Raised paws go in front of the face.
            arm(pose.leftPaw, pose.wave)
            if (pose.cover > 0.01f) coverEyes(pose)
            scale(-1f, 1f, Offset(120f, 0f)) { arm(pose.rightPaw, pose.wave) }
            if (pose.sweat > 0f) sweat(pose)
        }
        if (pose.sparkle > 0f) sparkles(pose)
        if (pose.confetti >= 0f) confetti(pose.confetti, pose.sparkle)
        if (pose.sleeping >= 0f) zzz(pose.sleeping)
    }
}

private fun DrawScope.tail(pose: CatPose) = withTransform({ rotate(pose.tail, Offset(160f, 232f)) }) {
    drawPath(Shape.tail, Line, style = stroke(28f))
    drawPath(Shape.tail, Orange, style = stroke(17f))
}

private fun DrawScope.body(pose: CatPose) = withTransform({ scale(1f - pose.breathe / 2, 1f + pose.breathe, Offset(111f, 262f)) }) {
    shape(Shape.body, Cream)
    drawPath(Shape.bodyPatch, Orange)
    // A front paw leaves the ground when its arm is raised.
    listOf(0f to pose.leftPaw, 46f to pose.rightPaw).forEach { (dx, raised) ->
        if (raised < 0.3f) translate(left = dx) { shape(Shape.frontPaw, Cream) }
    }
}

/** The left arm, swinging up around the shoulder as [raised] goes from 0 to 1. */
private fun DrawScope.arm(raised: Float, wave: Float) {
    if (raised < 0.3f) return
    val up = (raised - 0.3f) / 0.7f
    withTransform({ rotate(-55f * (1 - up) + wave, Offset(80f, 182f)) }) {
        shape(Shape.arm, Cream)
        oval(27f, 109f, 10f, 11f, Pink)
        for ((x, y) in listOf(17f to 95f, 29f to 90f, 41f to 95f)) drawCircle(Pink, 4.8f, Offset(x, y))
    }
}

/**
 * Both arms reach up from the shoulders and the paws settle over the eyes. The head moves with [CatPose.headDrop]
 * and [CatPose.headTilt], so the paws follow it.
 */
private fun DrawScope.coverEyes(pose: CatPose) {
    val k = pose.cover.coerceIn(0f, 1f)
    val e = k * k * (3 - 2 * k)
    for (side in listOf(-1f, 1f)) {
        val shoulder = Offset(120f + side * 40f, 196f)
        val up = Offset(120f + side * 74f, 190f)
        // The paw sits on the eye: the eye centre is 33 left or right of the middle, 96 down, in the head's own frame.
        val eye = Offset(120f + side * 33f, 98f + pose.headDrop)
        val paw = Offset(up.x + (eye.x - up.x) * e, up.y + (eye.y - up.y) * e)
        val arm = Path().apply { moveTo(shoulder.x, shoulder.y); lineTo(paw.x, paw.y) }
        drawPath(arm, Line, style = stroke(36f))
        drawPath(arm, Cream, style = stroke(24f))
        oval(paw.x, paw.y, 25f, 22f, Cream)
        drawOval(Line, Offset(paw.x - 25f, paw.y - 22f), Size(50f, 44f), style = stroke(6f))
        for (dx in listOf(-11f, 0f, 11f)) drawLine(Line, Offset(paw.x + dx, paw.y + 6f), Offset(paw.x + dx, paw.y + 16f), 3.5f, StrokeCap.Round)
    }
}

private fun DrawScope.head(pose: CatPose) = withTransform({
    translate(20f, pose.headDrop)
    rotate(pose.headTilt, Offset(100f, 158f))
}) {
    withTransform({ rotate(-pose.earDroop + pose.earWiggle, Offset(58f, 72f)) }) {
        shape(Shape.earLeft, Orange)
        drawPath(Shape.innerLeft, Pink)
    }
    withTransform({ rotate(pose.earDroop - pose.earWiggle, Offset(142f, 72f)) }) {
        shape(Shape.earRight, Cream)
        drawPath(Shape.innerRight, Pink)
    }
    drawPath(Shape.head, Cream)
    drawPath(Shape.headPatch, Orange)
    drawPath(Shape.head, Line, style = stroke(6f))
    oval(50f, 118f, 15f, 9f, Blush)
    oval(150f, 118f, 15f, 9f, Blush)
    eyes(pose)
    when (pose.mouth) {
        Mouth.SMILE -> drawPath(Shape.smile, Line, style = stroke(6f))
        Mouth.OPEN -> {
            shape(Shape.openMouth, Tongue, 5f)
            drawPath(Shape.tongue, Pink)
        }
        Mouth.WORRY -> drawPath(Shape.worry, Line, style = stroke(6f))
    }
    oval(100f, 108f, 5f, 4f, Line)
    drawPath(Shape.whiskers, Line, style = stroke(4.5f))
}

private fun DrawScope.eyes(pose: CatPose) {
    when (pose.eyes) {
        Eyes.HAPPY -> drawPath(Shape.happyEyes, Line, style = stroke(7f))
        Eyes.CLOSED -> drawPath(Shape.closedEyes, Line, style = stroke(7f))
        Eyes.OPEN, Eyes.WIDE -> for (x in listOf(67f, 133f)) {
            val wide = pose.eyes == Eyes.WIDE
            val rx = if (wide) 15f else 10f
            val ry = (if (wide) 17f else 13f) * pose.eyeOpen
            if (ry < 2.5f) {
                drawLine(Line, Offset(x - rx, 96f), Offset(x + rx, 96f), 6f, StrokeCap.Round)
                continue
            }
            // The glance moves the dark part: all of it for the plain eye, the pupil inside the white for the wide one.
            val gx = pose.lookX * (if (wide) 5f else 3.5f)
            val gy = pose.lookY * (if (wide) 4f else 2.5f)
            if (wide) {
                oval(x, 95f, rx, ry, Color.White)
                drawOval(Line, Offset(x - rx, 95f - ry), Size(rx * 2, ry * 2), style = stroke(4.5f))
                oval(x + gx, 97f + gy, 8f, minOf(10f, ry), Line)
                drawCircle(Color.White, 3.2f, Offset(x + 3f + gx, 93f + gy))
            } else {
                oval(x + gx, 96f + gy, rx, ry, Line)
                if (ry > 8f) {
                    drawCircle(Color.White, 3.8f, Offset(x + 3.5f + gx, 91f + gy))
                    drawCircle(Color.White, 1.8f, Offset(x - 3.5f + gx, 101f + gy))
                }
            }
        }
    }
}

private fun DrawScope.collar(pose: CatPose) = translate(top = pose.headDrop / 3) {
    drawPath(Shape.collar, Line, style = stroke(17f))
    drawPath(Shape.collar, Collar, style = stroke(10f))
    withTransform({ rotate(pose.bell, Offset(120f, 168f)) }) {
        drawCircle(Gold, 15f, Offset(120f, 180f))
        drawCircle(Line, 15f, Offset(120f, 180f), style = stroke(5f))
        drawLine(Line, Offset(108f, 178f), Offset(132f, 178f), 4f, StrokeCap.Round)
        drawCircle(Line, 3f, Offset(120f, 187f))
    }
}

private fun DrawScope.sweat(pose: CatPose) = translate(212f, 52f + pose.sweatSlide * 22f) {
    val alpha = pose.sweat * (1f - pose.sweatSlide * 0.6f)
    drawPath(Shape.drop, Sky, alpha = alpha)
    drawPath(Shape.drop, Line, alpha = alpha, style = stroke(4f))
}

private fun DrawScope.sparkles(pose: CatPose) {
    val spots = listOf(Offset(2f, 40f), Offset(232f, 56f), Offset(24f, 0f), Offset(214f, 8f))
    spots.forEachIndexed { i, at ->
        // Each twinkles a little out of step with the others.
        val twinkle = 0.65f + 0.35f * sin((pose.lift + pose.wave) / 7f + i * 1.9f)
        translate(at.x, at.y) {
            scale(pose.sparkle * twinkle * if (i < 2) 1.25f else 0.85f, Offset.Zero) { drawPath(Shape.sparkle, Gold) }
        }
    }
}

private fun DrawScope.confetti(t: Float, alpha: Float) {
    val colors = listOf(Collar, Gold, Mint, Sky, Pink)
    repeat(18) { i ->
        // Fixed, evenly scattered paths: no random numbers, so a frame is the same every time it is drawn.
        val fall = (t * (0.55f + (i % 4) * 0.09f) + i * 0.137f) % 1f
        val x = -6f + (i * 47f) % 244f + sin(t * 3f + i) * 9f
        val y = -36f + fall * 280f
        translate(x, y) {
            withTransform({ rotate((t * 220f + i * 40f) % 360f, Offset.Zero) }) {
                if (i % 3 == 0) scale(0.6f, Offset.Zero) { drawPath(Shape.sparkle, colors[i % 5], alpha = alpha) }
                else drawRect(colors[i % 5], Offset(-4f, -7f), Size(8f, 14f), alpha = alpha)
            }
        }
    }
}

/** Three Z letters drifting up and away, one after another. */
private fun DrawScope.zzz(t: Float) {
    repeat(3) { i ->
        val p = (t / 3.6f + i / 3f) % 1f
        val alpha = sin(p * PI.toFloat()).coerceAtLeast(0f)
        translate(188f + p * 36f + cos(p * 6f) * 4f, 58f - p * 82f) {
            scale(0.55f + p * 0.75f, Offset.Zero) { drawPath(Shape.zed, Line, alpha = alpha, style = stroke(5.5f)) }
        }
    }
}
