package com.sothuchi.app.domain

import com.sothuchi.app.data.Snapshot
import com.sothuchi.app.data.Txn
import com.sothuchi.app.data.TxnType
import com.sothuchi.app.data.Wallet
import org.json.JSONObject

/** Exchange rates: how many units of each currency one US dollar buys, and when that was read. */
class RateTable(val perUsd: Map<String, Double>, val fetchedAt: Long) {
    fun has(code: String) = code == "USD" || perUsd.containsKey(code)
    private fun rate(code: String): Double? = if (code == "USD") 1.0 else perUsd[code]

    /** One [from] in [to], or null when either is unknown. */
    fun between(from: String, to: String): Double? {
        if (from == to) return 1.0
        val a = rate(from) ?: return null
        val b = rate(to) ?: return null
        return b / a
    }

    /** [minor] (smallest unit of [from]) written in the smallest unit of [to]; null when a rate is missing. */
    fun convert(minor: Long, from: String, to: String): Long? {
        if (from == to) return minor
        val r = between(from, to) ?: return null
        val v = java.math.BigDecimal(minor).movePointLeft(fractionDigits(from)).multiply(java.math.BigDecimal(r))
        return v.movePointRight(fractionDigits(to)).setScale(0, java.math.RoundingMode.HALF_UP).toLong()
    }

    fun toJson(): String = JSONObject().put("at", fetchedAt).put("r", JSONObject(perUsd as Map<*, *>)).toString()

    companion object {
        fun fromJson(s: String): RateTable? = runCatching {
            val o = JSONObject(s); val r = o.getJSONObject("r")
            RateTable(r.keys().asSequence().associateWith { r.getDouble(it) }, o.getLong("at"))
        }.getOrNull()
    }
}

/** The money a wallet holds: its own currency, or the app's main one. */
fun Wallet.cur(base: String): String = currency.ifBlank { base }

/** Each wallet's balance in its own money (a transfer between currencies adds what arrived, not what left). */
fun nativeBalances(s: Snapshot): Map<Long, Long> {
    val b = s.wallets.associate { it.id to it.initialBalance }.toMutableMap()
    for (t in s.txns) when (t.type) {
        TxnType.INCOME -> b[t.walletId] = (b[t.walletId] ?: 0) + t.amount
        TxnType.EXPENSE -> b[t.walletId] = (b[t.walletId] ?: 0) - t.amount
        TxnType.TRANSFER -> {
            b[t.walletId] = (b[t.walletId] ?: 0) - t.amount
            t.toWalletId?.let { b[it] = (b[it] ?: 0) + (t.toAmount ?: t.amount) }
        }
    }
    return b
}

/**
 * The data as the screens read it: every amount in the main currency [base], at today's rates, so totals, charts and
 * budgets just add up. [Snapshot.raw] keeps the stored data. Unchanged (and fast) when every wallet is in [base].
 */
fun Snapshot.toBase(base: String, rates: RateTable?): Snapshot {
    if (wallets.none { it.cur(base) != base }) return this
    val byId = wallets.associateBy { it.id }
    fun conv(v: Long, from: String) = rates?.convert(v, from, base) ?: v
    return Snapshot(
        wallets = wallets.map { w -> w.copy(currency = base, initialBalance = conv(w.initialBalance, w.cur(base))) },
        categories = categories,
        txns = txns.map { t ->
            val from = byId[t.walletId]?.cur(base) ?: base
            t.copy(amount = conv(t.amount, from), toAmount = null)
        },
        budgets = budgets,
        gifts = gifts,
        raw = this.copy(raw = null),
    )
}

/** What the receiving wallet gets for a transfer of [amount] out of [from]'s money into [to]'s, at the current rate. */
fun transferReceived(amount: Long, from: String, to: String, rates: RateTable?): Long? =
    if (from == to) null else rates?.convert(amount, from, to)

/**
 * Rewrites the stored data so everything that was in [from] is in [to], at today's rates; wallets with their own currency stay.
 * Each entry is rounded on its own, so the starting balances are then nudged until every wallet's balance is exactly the old
 * balance converted: the totals match the rate to the last unit, however many small entries there are.
 */
fun Snapshot.convertBase(from: String, to: String, rates: RateTable): Snapshot? {
    if (from == to) return this
    val byId = wallets.associateBy { it.id }
    fun follows(id: Long?) = id?.let { byId[it] }?.currency?.isBlank() == true
    // A currency without a rate makes the whole conversion impossible; nothing is half-converted.
    if (!rates.has(from) || !rates.has(to)) return null
    fun c(v: Long) = rates.convert(v, from, to)!!
    // Never let a real entry round down to nothing.
    fun cPos(v: Long) = if (v > 0) c(v).coerceAtLeast(1) else c(v)
    val before = nativeBalances(this)
    val moved = copy(
        wallets = wallets.map { w -> if (w.currency.isBlank()) w.copy(initialBalance = c(w.initialBalance)) else w },
        txns = txns.map { t ->
            t.copy(
                amount = if (follows(t.walletId)) cPos(t.amount) else t.amount,
                toAmount = t.toAmount?.let { if (follows(t.toWalletId)) cPos(it) else it },
            )
        },
        budgets = budgets.map { it.copy(monthlyLimit = cPos(it.monthlyLimit)) },
    )
    val after = nativeBalances(moved)
    return moved.copy(
        wallets = moved.wallets.map { w ->
            if (w.currency.isNotBlank()) w
            else w.copy(initialBalance = w.initialBalance + (c(before[w.id] ?: 0) - (after[w.id] ?: 0)))
        },
    )
}
