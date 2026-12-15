package com.sothuchi.app

import com.sothuchi.app.ui.fx.YARN_CYCLE
import com.sothuchi.app.ui.fx.yarnPat
import com.sothuchi.app.ui.fx.yarnPosition
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YarnTest {
    private val steps = (0..1040).map { it * 0.01f }

    @Test fun yarnStaysBetweenTheCatAndTheFarEnd() {
        steps.forEach { assertTrue("t=$it", yarnPosition(it) in 0f..1f) }
    }

    @Test fun yarnCycleLoopsWithoutAJump() {
        assertEquals(yarnPosition(0f), yarnPosition(YARN_CYCLE), 0.02f)
        assertEquals(yarnPosition(0f), yarnPosition(YARN_CYCLE * 3), 0.02f)
    }

    @Test fun yarnMovesSmoothly() {
        steps.zipWithNext().forEach { (a, b) -> assertTrue("t=$a", abs(yarnPosition(b) - yarnPosition(a)) < 0.06f) }
    }

    @Test fun catPawSwingStaysInRange() {
        steps.forEach { assertTrue("t=$it", yarnPat(it) in 0f..1f) }
    }
}
