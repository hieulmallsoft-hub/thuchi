package com.sothuchi.app.domain

import com.sothuchi.app.data.Snapshot
import java.security.MessageDigest

/** What to do to bring the phone and the account together. */
enum class SyncStep { NOTHING, UPLOAD, DOWNLOAD, ASK }

/**
 * Decides which side wins, from fingerprints of the data: [local] on this phone, [remote] in the account (null if
 * it has nothing yet) and [last], what both held after the previous sync (null if this phone never synced with
 * this account). A side is only overwritten when it has not changed since then; otherwise the person is asked,
 * so nothing is lost silently.
 */
fun syncStep(local: String, last: String?, remote: String?, phoneIsNew: Boolean): SyncStep = when {
    remote == null -> SyncStep.UPLOAD
    local == remote -> SyncStep.NOTHING
    last == null -> if (phoneIsNew) SyncStep.DOWNLOAD else SyncStep.ASK
    local == last -> SyncStep.DOWNLOAD
    remote == last -> SyncStep.UPLOAD
    else -> SyncStep.ASK
}

/** The same data gives the same fingerprint, whatever order the lists happen to be in. */
fun fingerprint(s: Snapshot): String {
    val sorted = Snapshot(
        s.wallets.sortedBy { it.id }, s.categories.sortedBy { it.id }, s.txns.sortedBy { it.id }, s.budgets.sortedBy { it.categoryId },
        gifts = s.gifts.sortedBy { it.id },
    )
    return MessageDigest.getInstance("SHA-256").digest(Backup.toJson(sorted, exportedAt = 0).toByteArray())
        .joinToString("") { "%02x".format(it) }
}

/** Nothing typed in yet: only the starter wallets and categories. Safe to replace with the account's data. */
fun isUntouched(s: Snapshot): Boolean = s.txns.isEmpty() && s.budgets.isEmpty() && s.gifts.isEmpty() && s.wallets.all { it.initialBalance == 0L }
