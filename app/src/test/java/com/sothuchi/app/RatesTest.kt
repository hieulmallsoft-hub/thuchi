package com.sothuchi.app

import com.sothuchi.app.data.Budget
import com.sothuchi.app.data.Snapshot
import com.sothuchi.app.data.Txn
import com.sothuchi.app.data.TxnType
import com.sothuchi.app.data.Wallet
import com.sothuchi.app.domain.RateTable
import com.sothuchi.app.domain.Backup
import com.sothuchi.app.domain.balances
import com.sothuchi.app.domain.convertBase
import com.sothuchi.app.domain.nativeBalances
import com.sothuchi.app.domain.toBase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class RatesTest {
    // 1 USD = 25,000 VND = 150 JPY = 0.5 EUR
    private val rates = RateTable(mapOf("VND" to 25000.0, "JPY" to 150.0, "EUR" to 0.5), 0)
    private val day = LocalDate.of(2026, 12, 1)

    @Test fun convertsBetweenDecimalsAndZeroDecimals() {
        assertEquals(1000L, rates.convert(250_000, "VND", "USD")) // 250,000 ₫ = $10.00 = 1000 cents
        assertEquals(250_000L, rates.convert(1000, "USD", "VND"))
        assertEquals(1500L, rates.convert(1000, "USD", "JPY"))
        assertEquals(500L, rates.convert(1000, "USD", "EUR"))
        assertNull(rates.convert(1, "VND", "XYZ"))
    }

    @Test fun sameCurrencyIsUntouched() = assertEquals(123L, rates.convert(123, "VND", "VND"))

    @Test fun viewIsUnchangedWhenAllWalletsFollowTheApp() {
        val s = Snapshot(wallets = listOf(Wallet(1, "A", "x", 0, 100)))
        assertEquals(s, s.toBase("VND", rates))
    }

    @Test fun foreignWalletCountsInTheMainCurrency() {
        val s = Snapshot(
            wallets = listOf(Wallet(1, "Cash", "x", 0, 1_000_000), Wallet(2, "Travel", "x", 0, 1000, currency = "USD")),
            txns = listOf(Txn(1, TxnType.EXPENSE, 400, 2, null, null, "", day)), // $4.00
        )
        val v = s.toBase("VND", rates)
        // $10.00 - $4.00 = $6.00 = 150,000 ₫, plus 1,000,000 ₫
        assertEquals(1_150_000L, balances(v.wallets, v.txns).values.sum())
        assertEquals(100_000L, v.txns[0].amount)
        // the stored data is still in dollars
        assertEquals(600L, nativeBalances(v.raw!!)[2])
    }

    @Test fun transferBetweenCurrenciesAddsWhatArrived() {
        val s = Snapshot(
            wallets = listOf(Wallet(1, "Cash", "x", 0, 2_500_000), Wallet(2, "USD", "x", 0, 0, currency = "USD")),
            txns = listOf(Txn(1, TxnType.TRANSFER, 2_500_000, 1, 2, null, "", day, toAmount = 100)),
        )
        val b = nativeBalances(s)
        assertEquals(0L, b[1]); assertEquals(100L, b[2])
    }

    @Test fun switchingMainCurrencyConvertsOnlyWhatFollowsIt() {
        val s = Snapshot(
            wallets = listOf(Wallet(1, "Cash", "x", 0, 25_000_000), Wallet(2, "USD", "x", 0, 500, currency = "USD")),
            txns = listOf(
                Txn(1, TxnType.INCOME, 2_500_000, 1, null, 1, "", day),
                Txn(2, TxnType.INCOME, 200, 2, null, 1, "", day),
            ),
            budgets = listOf(Budget(1, 5_000_000)),
        )
        val c = s.convertBase("VND", "EUR", rates)!!
        assertEquals(50_000L, c.wallets[0].initialBalance) // 25,000,000 ₫ = $1,000 = €500.00
        assertEquals(500L, c.wallets[1].initialBalance) // the dollar wallet is untouched
        assertEquals(5_000L, c.txns[0].amount)
        assertEquals(200L, c.txns[1].amount)
        assertEquals(10_000L, c.budgets[0].monthlyLimit)
        assertNull(s.convertBase("VND", "XYZ", rates))
    }

    @Test fun backupKeepsWalletCurrencyAndReceivedAmount() {
        val s = Snapshot(
            wallets = listOf(Wallet(1, "A", "x", 0, 0), Wallet(2, "B", "x", 0, 0, currency = "USD")),
            txns = listOf(Txn(1, TxnType.TRANSFER, 5, 1, 2, null, "", day, 1, toAmount = 3)),
        )
        val back = Backup.fromJson(Backup.toJson(s))
        assertEquals("USD", back.wallets[1].currency); assertEquals("", back.wallets[0].currency)
        assertEquals(3L, back.txns[0].toAmount)
    }

    @Test fun manySmallEntriesDoNotDriftTheBalance() {
        // 200 coffees of 4,300 ₫ each: rounded one by one to euro cents they would add up differently.
        val txns = (1..200).map { Txn(it.toLong(), TxnType.EXPENSE, 4_300, 1, null, 1, "", day) }
        val s = Snapshot(wallets = listOf(Wallet(1, "Cash", "x", 0, 5_000_000)), txns = txns)
        val c = s.convertBase("VND", "EUR", rates)!!
        val oldBalance = nativeBalances(s)[1]!!            // 4,140,000 ₫
        assertEquals(rates.convert(oldBalance, "VND", "EUR"), nativeBalances(c)[1])
    }

    @Test fun aTinyEntryNeverBecomesZero() {
        val s = Snapshot(
            wallets = listOf(Wallet(1, "Cash", "x", 0, 0)),
            txns = listOf(Txn(1, TxnType.EXPENSE, 100, 1, null, 1, "", day)), // 100 ₫ is under half a cent
        )
        val c = s.convertBase("VND", "USD", rates)!!
        assertEquals(1L, c.txns[0].amount)
    }
}
