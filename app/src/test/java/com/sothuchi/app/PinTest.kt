package com.sothuchi.app

import com.sothuchi.app.data.Pin
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinTest {
    @Test fun onlyTheRightCodeMatches() {
        val stored = Pin.hash("1234")
        assertTrue(Pin.matches("1234", stored))
        assertFalse(Pin.matches("1235", stored))
        assertFalse(Pin.matches("", stored))
        assertFalse(Pin.matches("1234", ""))
    }

    @Test fun sameCodeIsStoredDifferentlyEachTime() {
        assertNotEquals(Pin.hash("0000"), Pin.hash("0000"))
    }
}
