package com.sothuchi.app

import com.sothuchi.app.data.Budget
import com.sothuchi.app.data.Category
import com.sothuchi.app.data.Snapshot
import com.sothuchi.app.data.Txn
import com.sothuchi.app.data.TxnType
import com.sothuchi.app.ui.mascot.CoachTarget
import com.sothuchi.app.ui.mascot.coachTip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CoachTest {
    private val today = LocalDate.of(2026, 12, 21)
    private val food = Category(1, "Food & drinks", "x", 0, TxnType.EXPENSE)
    private val all = { _: String -> true }

    private fun spend(id: Long, amount: Long, daysAgo: Long) =
        Txn(id, TxnType.EXPENSE, amount, 1, categoryId = 1, date = today.minusDays(daysAgo))

    @Test fun `a budget nearly used up gets a remark that leads to budgets`() {
        val s = Snapshot(categories = listOf(food), txns = listOf(spend(1, 850_000, 1)), budgets = listOf(Budget(1, 1_000_000)))
        val t = coachTip(s, today, "en", "VND", all)
        assertEquals("budget:1", t?.key)
        assertEquals(CoachTarget.BUDGETS, t?.target)
    }

    @Test fun `a budget already over is not nagged about as nearly used up`() {
        val s = Snapshot(categories = listOf(food), txns = listOf(spend(1, 1_200_000, 1)), budgets = listOf(Budget(1, 1_000_000)))
        assertNull(coachTip(s, today, "en", "VND") { it != "budget:1" })
    }

    @Test fun `a jump in one category this week is noticed`() {
        val s = Snapshot(
            categories = listOf(food),
            txns = listOf(spend(1, 100_000, 9), spend(2, 150_000, 1), spend(3, 150_000, 2), spend(4, 100_000, 3)),
        )
        val t = coachTip(s, today, "vi", "VND", all)
        assertEquals("spike:1", t?.key)
        assertTrue(t!!.text.contains("3 lần"))
    }

    @Test fun `a remark that was just shown or is cooling down is skipped`() {
        val s = Snapshot(categories = listOf(food), txns = listOf(spend(1, 850_000, 1)), budgets = listOf(Budget(1, 1_000_000)))
        assertNull(coachTip(s, today, "en", "VND") { false })
    }

    @Test fun `nothing to say gives no remark`() {
        assertNull(coachTip(Snapshot(categories = listOf(food)), today, "en", "VND", all))
    }
}
