package com.sothuchi.app

import com.sothuchi.app.data.Budget
import com.sothuchi.app.data.Category
import com.sothuchi.app.data.Snapshot
import com.sothuchi.app.data.Txn
import com.sothuchi.app.data.TxnType
import com.sothuchi.app.ui.mascot.CatMood
import com.sothuchi.app.ui.mascot.BLINK_CYCLE
import com.sothuchi.app.ui.mascot.tailWag
import com.sothuchi.app.ui.mascot.Eyes
import com.sothuchi.app.ui.mascot.MascotDirector
import com.sothuchi.app.ui.mascot.catPose
import com.sothuchi.app.ui.mascot.reactionToBudget
import com.sothuchi.app.ui.mascot.reactionToSave
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class MascotTest {
    private var time = 1_000L
    private val director = MascotDirector { time }

    @Test fun nothingPostedMeansResting() = assertNull(director.take())

    @Test fun aMoodPlaysOnceThenTheCatRests() {
        director.post(CatMood.HAPPY)
        assertEquals(CatMood.HAPPY, director.take()?.mood)
        time += 1_000
        // Coming back to the screen in the middle continues it, from the same start.
        assertEquals(1_000L, director.take()?.startedAt)
        time += 5_000
        assertNull(director.take())
        assertNull(director.take())
    }

    @Test fun anOldReactionIsDroppedButTheGreetingWaits() {
        director.post(CatMood.HAPPY)
        time += MascotDirector.FRESH_MS + 1
        assertNull(director.take())
        director.post(CatMood.HELLO)
        time += 60_000
        assertEquals(CatMood.HELLO, director.take()?.mood)
    }

    @Test fun worryWinsOverJoy() {
        director.post(CatMood.WORRIED)
        director.post(CatMood.HAPPY)
        assertEquals(CatMood.WORRIED, director.take()?.mood)
        director.post(CatMood.HAPPY)
        director.post(CatMood.CELEBRATE)
        assertEquals(CatMood.CELEBRATE, director.take()?.mood)
    }

    @Test fun eachMoodLooksLikeItself() {
        assertTrue(catPose(CatMood.HELLO, 1f).leftPaw > 0.9f)
        assertEquals(0f, catPose(CatMood.HELLO, 1f).rightPaw)
        val party = catPose(CatMood.CELEBRATE, 1f)
        assertTrue(party.leftPaw > 0.9f && party.rightPaw > 0.9f && party.confetti >= 0f)
        val worried = catPose(CatMood.WORRIED, 1f)
        assertTrue(worried.eyes == Eyes.WIDE && worried.earDroop > 0f && worried.sweat > 0f)
        assertTrue(catPose(CatMood.SLEEP, 1f).let { it.eyes == Eyes.CLOSED && it.sleeping >= 0f })
        assertTrue(catPose(CatMood.HAPPY, 0.75f, gentle = true).lift < catPose(CatMood.HAPPY, 0.75f).lift)
    }

    @Test fun theCatMovesWhileResting() {
        assertNotEquals(catPose(CatMood.IDLE, 0.5f), catPose(CatMood.IDLE, 1.5f))
    }

    @Test fun blinksComeAtIrregularMomentsAndEyesStayOpenMostOfTheTime() {
        // The start of every blink in 60 seconds, sampled every 10 ms.
        val starts = mutableListOf<Float>()
        var open = 0
        var total = 0
        var shut = false
        var t = 0f
        while (t < 60f) {
            val v = catPose(CatMood.IDLE, t).eyeOpen
            if (v < 0.5f && !shut) starts += t
            shut = v < 0.5f
            if (v > 0.99f) open++
            total++
            t += 0.01f
        }
        assertTrue("at least one blink every cycle: ${starts.size}", starts.size >= (60f / BLINK_CYCLE).toInt())
        // Not ticking like a clock: the gaps between blinks differ.
        val gaps = starts.zipWithNext { a, b -> b - a }
        assertTrue("gaps vary: $gaps", (gaps.maxOrNull() ?: 0f) - (gaps.minOrNull() ?: 0f) > 0.5f)
        assertTrue("eyes open most of the time", open.toFloat() / total > 0.9f)
        // Every blink fully closes and fully reopens.
        assertEquals(1f, catPose(CatMood.IDLE, 0.2f).eyeOpen)
    }

    @Test fun theTailWagsInBurstsAndRestsBetween() {
        val calm = (0..50).map { Math.abs(tailWag(it / 10f)) }
        assertTrue(calm.all { it < 0.001f })
        assertTrue((520..660).any { Math.abs(tailWag(it / 100f)) > 10f })
        // Wagging begins and ends smoothly.
        assertEquals(0f, tailWag(5.2f), 0.5f)
        assertEquals(0f, tailWag(6.6f), 0.5f)
    }

    @Test fun glancingOnlyMovesTheEyesNotTheMood() {
        val base = catPose(CatMood.IDLE, 1f)
        val looking = base.copy(lookX = 1f, lookY = -1f)
        assertEquals(base.eyes, looking.eyes)
        assertEquals(base.mouth, looking.mouth)
        assertNotEquals(base, looking)
    }

    @Test fun passingMoodsStartAndEndAtRest() {
        for (mood in CatMood.entries) {
            val seconds = (mood.durationMs ?: continue) / 1000f
            for (t in listOf(0f, seconds)) {
                val p = catPose(mood, t)
                assertEquals("$mood at $t", 0f, p.leftPaw, 0.001f)
                assertEquals("$mood at $t", 0f, p.lift, 0.001f)
                assertEquals("$mood at $t", 0f, p.earDroop, 0.001f)
            }
        }
    }

    // ---- Events

    private val month = YearMonth.of(2026, 12)
    private val food = Category(id = 1, name = "Food", icon = "x", color = 1, type = TxnType.EXPENSE)
    private fun spend(id: Long, amount: Long) =
        Txn(id = id, type = TxnType.EXPENSE, amount = amount, walletId = 1, categoryId = 1, date = LocalDate.of(2026, 12, 5), createdAt = 1)
    private val data = Snapshot(categories = listOf(food), txns = listOf(spend(1, 80)), budgets = listOf(Budget(1, 100)))

    @Test fun newEntriesAreCheeredSoftlyForSpending() {
        assertEquals(CatMood.HAPPY to true, reactionToSave(data, spend(0, 10), month))
        assertEquals(CatMood.HAPPY to false, reactionToSave(data, spend(0, 10).copy(type = TxnType.INCOME, categoryId = null), month))
        assertNull(reactionToSave(data, spend(0, 10).copy(type = TxnType.TRANSFER, categoryId = null), month))
        assertNull(reactionToSave(data, spend(1, 90), month))
    }

    @Test fun goingOverABudgetWorries() {
        assertEquals(CatMood.WORRIED to false, reactionToSave(data, spend(0, 30), month))
        assertEquals(CatMood.WORRIED to false, reactionToSave(data, spend(1, 130), month))
        // Exactly on the limit is not over it.
        assertEquals(CatMood.HAPPY to true, reactionToSave(data, spend(0, 20), month))
    }

    @Test fun aLimitBelowWhatIsSpentWorries() {
        assertEquals(CatMood.WORRIED, reactionToBudget(data, 1, 50, month))
        assertNull(reactionToBudget(data, 1, 200, month))
        assertNull(reactionToBudget(data, 1, 0, month))
    }
}
