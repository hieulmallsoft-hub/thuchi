package com.sothuchi.app

import com.sothuchi.app.ui.motion.Motion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Keeps the motion numbers inside the bands the app promises, so a tweak can't quietly slow the app down. */
class MotionTest {

    @Test fun microInteractionsAreQuick() {
        for (ms in listOf(Motion.QUICK, Motion.MICRO, Motion.MICRO_MAX)) assertTrue("$ms", ms in Motion.microRange)
    }

    @Test fun screenChangesStayBetween200And350Ms() {
        for (ms in listOf(Motion.STANDARD, Motion.SHEET, Motion.STANDARD_MAX)) assertTrue("$ms", ms in Motion.screenRange)
        // A fade-through needs the old screen out of the way before the new one is fully in, within one band.
        assertTrue(Motion.FADE_OUT < Motion.STANDARD)
    }

    @Test fun celebrationsLastHalfASecondToNinetyHundredMs() {
        for (ms in listOf(Motion.CELEBRATION, Motion.CELEBRATION_MAX)) assertTrue("$ms", ms in Motion.celebrationRange)
        assertTrue(Motion.COUNT in Motion.celebrationRange)
    }

    @Test fun aListNeverWaitsLongForItsLastItem() {
        assertEquals(0, Motion.staggerDelay(0))
        assertEquals(0, Motion.staggerDelay(-3))
        // However long the list, the last item starts within STAGGER_MAX_ITEMS steps.
        val longest = Motion.staggerDelay(10_000)
        assertEquals(Motion.STAGGER_MAX_ITEMS * Motion.STAGGER_MS, longest)
        assertTrue("whole list is in within a screen change: ${longest + Motion.STANDARD}", longest < Motion.STANDARD * 1.5)
        assertTrue(Motion.staggerDelay(1) < Motion.staggerDelay(2))
    }
}
