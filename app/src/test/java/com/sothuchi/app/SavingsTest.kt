package com.sothuchi.app

import com.sothuchi.app.data.Txn
import com.sothuchi.app.data.TxnType
import com.sothuchi.app.domain.Achievement
import com.sothuchi.app.domain.Saving
import com.sothuchi.app.domain.TreeStage
import com.sothuchi.app.domain.daysWithEntries
import com.sothuchi.app.domain.earned
import com.sothuchi.app.domain.leadingBlanks
import com.sothuchi.app.domain.longestStreak
import com.sothuchi.app.domain.savingOf
import com.sothuchi.app.domain.treeStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class SavingsTest {
    private fun txn(type: TxnType, amount: Long, date: LocalDate) = Txn(type = type, amount = amount, walletId = 1, categoryId = 1, date = date)
    private val today = LocalDate.of(2026, 12, 15)

    @Test fun savingIsWhatIsLeftOfTheIncome() {
        val s = Saving(income = 10_000_000, expense = 7_500_000)
        assertEquals(2_500_000, s.saved)
        assertEquals(0.25f, s.rate, 0.0001f)
        // Overspending keeps nothing, and income of 0 gives no rate at all.
        assertEquals(0, Saving(1_000, 5_000).saved)
        assertEquals(0f, Saving(1_000, 5_000).rate, 0f)
        assertEquals(0f, Saving(0, 0).rate, 0f)
    }

    @Test fun savingCountsOnlyTheMonthAskedFor() {
        val txns = listOf(
            txn(TxnType.INCOME, 1_000, LocalDate.of(2026, 12, 1)),
            txn(TxnType.EXPENSE, 400, LocalDate.of(2026, 12, 2)),
            txn(TxnType.INCOME, 9_999, LocalDate.of(2026, 11, 30)),
            txn(TxnType.TRANSFER, 777, LocalDate.of(2026, 12, 3)),
        )
        val s = savingOf(txns, YearMonth.of(2026, 12))
        assertEquals(1_000, s.income); assertEquals(400, s.expense); assertEquals(600, s.saved)
    }

    @Test fun theTreeGrowsWithTheShareKept() {
        assertEquals(TreeStage.SEED, treeStage(0f))
        assertEquals(TreeStage.SPROUT, treeStage(0.05f))
        assertEquals(TreeStage.SMALL, treeStage(0.15f))
        assertEquals(TreeStage.MATURE, treeStage(0.30f))
        assertEquals(TreeStage.FULL, treeStage(0.50f))
        // Never shrinks as the share grows.
        val stages = (0..100).map { treeStage(it / 100f).ordinal }
        assertEquals(stages.sorted(), stages)
    }

    @Test fun onlyDaysWithEntriesGetAPaw() {
        val txns = listOf(
            txn(TxnType.EXPENSE, 1, LocalDate.of(2026, 12, 3)), txn(TxnType.INCOME, 1, LocalDate.of(2026, 12, 3)),
            txn(TxnType.EXPENSE, 1, LocalDate.of(2026, 12, 9)), txn(TxnType.EXPENSE, 1, LocalDate.of(2026, 11, 9)),
        )
        assertEquals(setOf(3, 9), daysWithEntries(txns, YearMonth.of(2026, 12)))
        assertTrue(daysWithEntries(txns, YearMonth.of(2026, 10)).isEmpty())
    }

    @Test fun theCalendarStartsOnMonday() {
        assertEquals(1, leadingBlanks(YearMonth.of(2026, 12)))  // 1 Dec 2026 is a Tuesday
        assertEquals(0, leadingBlanks(YearMonth.of(2026, 6)))   // 1 Jun 2026 is a Monday
        assertEquals(6, leadingBlanks(YearMonth.of(2026, 11)))  // 1 Nov 2026 is a Sunday
    }

    @Test fun streakIsTheLongestRunOfDaysInARow() {
        fun days(vararg d: Int) = d.map { txn(TxnType.EXPENSE, 1, LocalDate.of(2026, 12, it)) }
        assertEquals(0, longestStreak(emptyList()))
        assertEquals(1, longestStreak(days(5, 5, 5)))
        assertEquals(3, longestStreak(days(1, 2, 3, 7, 8)))
        assertEquals(7, longestStreak(days(10, 9, 8, 7, 6, 5, 4, 1)))
    }

    @Test fun achievementsAreEarnedOnlyByReachingThem() {
        assertTrue(earned(emptyList(), today).isEmpty())
        val one = listOf(txn(TxnType.EXPENSE, 100, today))
        assertEquals(setOf(Achievement.FIRST_ENTRY), earned(one, today))

        val week = (1..7).map { txn(TxnType.EXPENSE, 100, today.minusDays(it.toLong())) }
        assertTrue(Achievement.WEEK_STREAK in earned(week, today))
        assertTrue(Achievement.WEEK_STREAK !in earned(week.take(6), today))

        val saver = listOf(txn(TxnType.INCOME, 1_000, today), txn(TxnType.EXPENSE, 700, today))
        assertTrue(Achievement.SAVER in earned(saver, today))
        val spender = listOf(txn(TxnType.INCOME, 1_000, today), txn(TxnType.EXPENSE, 900, today))
        assertTrue(Achievement.SAVER !in earned(spender, today))
        // Spending only, or an entry in a month that hasn't come yet, doesn't make a saver.
        assertTrue(Achievement.SAVER !in earned(listOf(txn(TxnType.INCOME, 1_000, today.plusMonths(2))), today))
    }
}
