package com.sothuchi.app.domain

import com.sothuchi.app.data.Budget
import com.sothuchi.app.data.Category
import com.sothuchi.app.data.Txn
import com.sothuchi.app.data.TxnType
import com.sothuchi.app.data.Wallet
import java.time.YearMonth
import kotlin.math.roundToInt

/** Current balance of every wallet: starting money plus everything that came in, minus everything that went out. */
fun balances(wallets: List<Wallet>, txns: List<Txn>): Map<Long, Long> {
    val b = wallets.associate { it.id to it.initialBalance }.toMutableMap()
    for (t in txns) {
        when (t.type) {
            TxnType.INCOME -> b[t.walletId] = (b[t.walletId] ?: 0) + t.amount
            TxnType.EXPENSE -> b[t.walletId] = (b[t.walletId] ?: 0) - t.amount
            TxnType.TRANSFER -> {
                b[t.walletId] = (b[t.walletId] ?: 0) - t.amount
                t.toWalletId?.let { b[it] = (b[it] ?: 0) + t.amount }
            }
        }
    }
    return b
}

fun List<Txn>.inMonth(ym: YearMonth): List<Txn> = filter { YearMonth.from(it.date) == ym }

data class MonthSummary(val income: Long, val expense: Long) {
    val net: Long get() = income - expense
}

/** Income and spending in a month. Transfers between your own wallets are neither. */
fun summary(txns: List<Txn>, ym: YearMonth): MonthSummary {
    var inc = 0L; var exp = 0L
    for (t in txns) {
        if (YearMonth.from(t.date) != ym) continue
        when (t.type) {
            TxnType.INCOME -> inc += t.amount
            TxnType.EXPENSE -> exp += t.amount
            TxnType.TRANSFER -> Unit
        }
    }
    return MonthSummary(inc, exp)
}

data class CategoryShare(val category: Category?, val total: Long, val fraction: Float, val count: Int)

/** Totals per category for one month and type, biggest first. */
fun byCategory(txns: List<Txn>, categories: List<Category>, ym: YearMonth, type: TxnType): List<CategoryShare> {
    val cats = categories.associateBy { it.id }
    val rows = txns.filter { it.type == type && YearMonth.from(it.date) == ym }.groupBy { it.categoryId }
    val grand = rows.values.sumOf { list -> list.sumOf { it.amount } }
    return rows.map { (id, list) ->
        val total = list.sumOf { it.amount }
        CategoryShare(cats[id], total, if (grand == 0L) 0f else total.toFloat() / grand, list.size)
    }.sortedByDescending { it.total }
}

/** Total per day of the month (index 0 = day 1). */
fun dailyTotals(txns: List<Txn>, ym: YearMonth, type: TxnType): LongArray {
    val days = LongArray(ym.lengthOfMonth())
    for (t in txns) if (t.type == type && YearMonth.from(t.date) == ym) days[t.date.dayOfMonth - 1] += t.amount
    return days
}

data class BudgetStatus(val category: Category, val limit: Long, val spent: Long) {
    val fraction: Float get() = if (limit <= 0) 0f else spent.toFloat() / limit
    val left: Long get() = limit - spent
    val over: Boolean get() = spent > limit
}

/** How each budgeted category is doing this month; the closest to (or furthest over) its limit first. */
fun budgetStatuses(budgets: List<Budget>, categories: List<Category>, txns: List<Txn>, ym: YearMonth): List<BudgetStatus> {
    val cats = categories.associateBy { it.id }
    val spent = txns.filter { it.type == TxnType.EXPENSE && YearMonth.from(it.date) == ym }
        .groupBy { it.categoryId }.mapValues { (_, l) -> l.sumOf { it.amount } }
    return budgets.mapNotNull { b ->
        val c = cats[b.categoryId] ?: return@mapNotNull null
        BudgetStatus(c, b.monthlyLimit, spent[b.categoryId] ?: 0)
    }.sortedByDescending { it.fraction }
}

/** Change from [previous] to [current] in whole percent; null when there is nothing to compare with. */
fun percentChange(current: Long, previous: Long): Int? =
    if (previous <= 0) null else (((current - previous).toDouble() / previous) * 100).roundToInt()

/** History search: note, category name or wallet name contains the query (accents ignored), or the amount matches. */
fun matches(t: Txn, query: String, categories: Map<Long, Category>, wallets: Map<Long, Wallet>): Boolean {
    val q = fold(query.trim())
    if (q.isEmpty()) return true
    val digits = query.filter(Char::isDigit)
    if (digits.isNotEmpty() && digits.length == query.trim().replace(".", "").replace(",", "").length) {
        return t.amount.toString().contains(digits)
    }
    val hay = listOfNotNull(t.note, t.categoryId?.let { categories[it]?.name }, wallets[t.walletId]?.name, t.toWalletId?.let { wallets[it]?.name })
    return hay.any { fold(it).contains(q) }
}

/** Lowercase without Vietnamese accents, so "ca phe" finds "Cà phê". */
fun fold(s: String): String = java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFD)
    .replace(Regex("\\p{M}+"), "").replace('đ', 'd')
