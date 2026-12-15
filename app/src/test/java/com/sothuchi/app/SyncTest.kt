package com.sothuchi.app

import com.sothuchi.app.data.Snapshot
import com.sothuchi.app.data.Txn
import com.sothuchi.app.data.TxnType
import com.sothuchi.app.data.Wallet
import com.sothuchi.app.domain.SyncStep
import com.sothuchi.app.domain.fingerprint
import com.sothuchi.app.domain.isUntouched
import com.sothuchi.app.domain.syncStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SyncTest {
    private val wallet = Wallet(id = 1, name = "Cash", icon = "x", color = 1)
    private fun txn(id: Long, amount: Long) =
        Txn(id = id, type = TxnType.EXPENSE, amount = amount, walletId = 1, date = LocalDate.of(2026, 1, 1), createdAt = 5)

    @Test fun emptyAccountTakesThePhonesData() = assertEquals(SyncStep.UPLOAD, syncStep("a", null, null, false))

    @Test fun sameDataNeedsNothing() = assertEquals(SyncStep.NOTHING, syncStep("a", null, "a", false))

    @Test fun newPhoneTakesTheAccountsData() = assertEquals(SyncStep.DOWNLOAD, syncStep("seed", null, "r", true))

    @Test fun firstSignInWithDataOnBothSidesAsks() = assertEquals(SyncStep.ASK, syncStep("a", null, "b", false))

    @Test fun onlyTheSideThatChangedWins() {
        assertEquals(SyncStep.UPLOAD, syncStep("new", "old", "old", false))
        assertEquals(SyncStep.DOWNLOAD, syncStep("old", "old", "new", false))
    }

    @Test fun bothChangedAsks() = assertEquals(SyncStep.ASK, syncStep("a", "old", "b", false))

    // "Delete all data" leaves a phone that looks new; after a sync that is a change to send, not to undo.
    @Test fun wipingASyncedPhoneIsUploaded() = assertEquals(SyncStep.UPLOAD, syncStep("seed", "old", "old", true))

    @Test fun fingerprintIgnoresOrderButSeesChanges() {
        val a = Snapshot(wallets = listOf(wallet), txns = listOf(txn(1, 10), txn(2, 20)))
        assertEquals(fingerprint(a), fingerprint(a.copy(txns = a.txns.reversed())))
        assertNotEquals(fingerprint(a), fingerprint(a.copy(txns = listOf(txn(1, 10), txn(2, 21)))))
    }

    @Test fun untouchedMeansOnlyStarterData() {
        assertTrue(isUntouched(Snapshot(wallets = listOf(wallet))))
        assertFalse(isUntouched(Snapshot(wallets = listOf(wallet.copy(initialBalance = 1)))))
        assertFalse(isUntouched(Snapshot(wallets = listOf(wallet), txns = listOf(txn(1, 10)))))
    }
}
