package com.sothuchi.app

import com.sothuchi.app.data.Budget
import com.sothuchi.app.data.Category
import com.sothuchi.app.data.Snapshot
import com.sothuchi.app.data.Txn
import com.sothuchi.app.data.TxnType
import com.sothuchi.app.data.Wallet
import com.sothuchi.app.domain.AmountInput
import com.sothuchi.app.domain.Backup
import com.sothuchi.app.domain.balances
import com.sothuchi.app.domain.budgetStatuses
import com.sothuchi.app.domain.byCategory
import com.sothuchi.app.domain.dailyTotals
import com.sothuchi.app.domain.formatCompact
import com.sothuchi.app.domain.formatMoney
import com.sothuchi.app.domain.matches
import com.sothuchi.app.domain.percentChange
import com.sothuchi.app.domain.summary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class LogicTest {

    private val cash = Wallet(1, "Tiền mặt", "💵", 0, initialBalance = 500_000)
    private val bank = Wallet(2, "Ngân hàng", "🏦", 0, initialBalance = 10_000_000)
    private val food = Category(10, "Ăn uống", "🍜", 0, TxnType.EXPENSE)
    private val coffee = Category(11, "Cà phê", "☕", 0, TxnType.EXPENSE)
    private val salary = Category(20, "Lương", "💼", 0, TxnType.INCOME)
    private val dec = YearMonth.of(2026, 12)
    private fun d(day: Int, m: Int = 12) = LocalDate.of(2026, m, day)

    private val txns = listOf(
        Txn(1, TxnType.INCOME, 15_000_000, 2, categoryId = 20, date = d(1)),
        Txn(2, TxnType.EXPENSE, 45_000, 1, categoryId = 10, date = d(2), note = "Phở bò"),
        Txn(3, TxnType.EXPENSE, 30_000, 1, categoryId = 11, date = d(2)),
        Txn(4, TxnType.TRANSFER, 2_000_000, 2, toWalletId = 1, date = d(3)),
        Txn(5, TxnType.EXPENSE, 120_000, 1, categoryId = 10, date = d(5)),
        Txn(6, TxnType.EXPENSE, 80_000, 1, categoryId = 10, date = d(28, 11)),
    )

    @Test fun `money is grouped the local way`() {
        assertEquals("1.250.000 ₫", formatMoney(1_250_000, vi = true))
        assertEquals("1,250,000 ₫", formatMoney(1_250_000, vi = false))
        assertEquals("-45.000 ₫", formatMoney(-45_000, vi = true))
        assertEquals("+500 ₫", formatMoney(500, vi = true, signed = true))
        assertEquals("0 ₫", formatMoney(0, vi = true))
    }

    @Test fun `compact labels for charts`() {
        assertEquals("350k", formatCompact(350_000, vi = true))
        assertEquals("1,2tr", formatCompact(1_200_000, vi = true))
        assertEquals("1.2M", formatCompact(1_200_000, vi = false))
        assertEquals("15tr", formatCompact(15_000_000, vi = true))
        assertEquals("2tỷ", formatCompact(2_000_000_000, vi = true))
        assertEquals("900", formatCompact(900, vi = true))
    }

    @Test fun `keypad builds the amount digit by digit`() {
        var a = AmountInput()
        for (k in listOf("0", "4", "5", "000")) a = a.press(k)
        assertEquals(45_000, a.value)
        a = a.press("⌫")
        assertEquals(4_500, a.value)
        repeat(20) { a = a.press("9") }
        assertEquals(AmountInput.MAX_DIGITS, a.digits.length)
    }

    @Test fun `balances follow income, spending and transfers`() {
        val b = balances(listOf(cash, bank), txns)
        assertEquals(500_000 - 45_000 - 30_000 + 2_000_000 - 120_000 - 80_000L, b[1])
        assertEquals(10_000_000 + 15_000_000 - 2_000_000L, b[2])
    }

    @Test fun `month summary ignores transfers and other months`() {
        val s = summary(txns, dec)
        assertEquals(15_000_000, s.income)
        assertEquals(195_000, s.expense)
        assertEquals(15_000_000 - 195_000L, s.net)
    }

    @Test fun `spending by category, biggest first`() {
        val shares = byCategory(txns, listOf(food, coffee, salary), dec, TxnType.EXPENSE)
        assertEquals(listOf(10L, 11L), shares.map { it.category?.id })
        assertEquals(165_000, shares[0].total)
        assertEquals(165f / 195f, shares[0].fraction, 0.0001f)
        assertEquals(2, shares[0].count)
    }

    @Test fun `daily totals per day of month`() {
        val days = dailyTotals(txns, dec, TxnType.EXPENSE)
        assertEquals(31, days.size)
        assertEquals(75_000, days[1])
        assertEquals(120_000, days[4])
        assertEquals(0, days[0])
    }

    @Test fun `budget shows spent, left and over`() {
        val st = budgetStatuses(listOf(Budget(10, 150_000), Budget(11, 100_000)), listOf(food, coffee), txns, dec)
        assertEquals(10L, st[0].category.id) // the one over its limit comes first
        assertTrue(st[0].over)
        assertEquals(-15_000, st[0].left)
        assertFalse(st[1].over)
        assertEquals(70_000, st[1].left)
    }

    @Test fun `percent change`() {
        assertEquals(50, percentChange(150, 100))
        assertEquals(-25, percentChange(75, 100))
        assertNull(percentChange(100, 0))
    }

    @Test fun `search ignores Vietnamese accents and finds amounts`() {
        val cats = listOf(food, coffee).associateBy { it.id }
        val wallets = listOf(cash, bank).associateBy { it.id }
        assertTrue(matches(txns[1], "pho bo", cats, wallets))
        assertTrue(matches(txns[2], "ca phe", cats, wallets))
        assertTrue(matches(txns[1], "45.000", cats, wallets))
        assertTrue(matches(txns[3], "ngan hang", cats, wallets))
        assertFalse(matches(txns[2], "pho", cats, wallets))
    }

    @Test fun `backup survives a round trip`() {
        val s = Snapshot(listOf(cash, bank), listOf(food, coffee, salary), txns, listOf(Budget(10, 150_000)))
        assertEquals(s, Backup.fromJson(Backup.toJson(s)))
    }

    @Test fun `restore refuses files that aren't ours or are broken`() {
        assertThrows(IllegalArgumentException::class.java) { Backup.fromJson("hello") }
        assertThrows(IllegalArgumentException::class.java) { Backup.fromJson("""{"app":"other","version":1}""") }
        assertThrows(IllegalArgumentException::class.java) { Backup.fromJson("""{"app":"sothuchi","version":99}""") }
        // A transaction pointing at a wallet that isn't in the file.
        val broken = Backup.toJson(Snapshot(listOf(cash), emptyList(), listOf(Txn(1, TxnType.EXPENSE, 1000, 7, date = d(1))), emptyList()))
        assertThrows(IllegalArgumentException::class.java) { Backup.fromJson(broken) }
    }

    @Test fun `csv for Excel has BOM, signed amounts, quoting and no formulas`() {
        val s = Snapshot(listOf(cash), listOf(food), listOf(Txn(1, TxnType.EXPENSE, 45_000, 1, categoryId = 10, date = d(2), note = "=HYPERLINK(\"x\"), cơm")), emptyList())
        val csv = Backup.toCsv(s, vi = true)
        assertTrue(csv.startsWith("﻿Ngày,Loại,Số tiền"))
        assertTrue(csv.contains("2026-12-02,Chi,-45000,Tiền mặt,,Ăn uống,\"'=HYPERLINK(\"\"x\"\"), cơm\""))
        assertEquals("-45000", Backup.csvCell("-45000"))
    }
}
