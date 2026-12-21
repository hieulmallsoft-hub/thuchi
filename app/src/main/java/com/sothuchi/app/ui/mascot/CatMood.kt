package com.sothuchi.app.ui.mascot

/**
 * What the cat is doing. [durationMs] is how long the mood lasts before going back to [IDLE];
 * null means it goes on as long as it is on screen. [priority] decides which of two moods asked for
 * at once is shown.
 *
 * Adding a mood: add it here, give it a pose in [catPose], and post it from where its event happens.
 */
enum class CatMood(val durationMs: Long?, val priority: Int) {
    IDLE(null, 0),
    HELLO(3200, 1),
    HAPPY(2400, 2),
    CELEBRATE(3400, 4),
    WORRIED(3600, 3),
    /** Ears up and head tilted while the voice screen listens. Goes on until the screen closes. */
    LISTEN(null, 0),
    SLEEP(null, 0),
}
