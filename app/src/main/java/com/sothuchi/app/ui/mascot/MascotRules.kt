package com.sothuchi.app.ui.mascot

import com.sothuchi.app.data.Budget
import com.sothuchi.app.data.Snapshot
import com.sothuchi.app.data.Txn
import com.sothuchi.app.data.TxnType
import com.sothuchi.app.domain.budgetStatuses
import java.time.YearMonth

/*
 * Which events the cat reacts to. Read-only: nothing here changes money data.
 * A savings-goal feature does not exist yet; when it does, post CatMood.CELEBRATE from where a goal is reached.
 */

/** How far each budgeted category is over its limit this month (only those that are over). */
private fun overspend(s: Snapshot, month: YearMonth): Map<Long, Long> =
    budgetStatuses(s.budgets, s.categories, s.txns, month).filter { it.over }.associate { it.category.id to -it.left }

/** A budget went over, or further over, between [before] and [after]. */
private fun wentFurtherOver(before: Snapshot, after: Snapshot, month: YearMonth): Boolean {
    val was = overspend(before, month)
    return overspend(after, month).any { (category, amount) -> amount > (was[category] ?: 0) }
}

/** The reaction to saving [t] (mood and whether to keep it gentle), or null for none. */
fun reactionToSave(before: Snapshot, t: Txn, month: YearMonth): Pair<CatMood, Boolean>? {
    val others = if (t.id == 0L) before.txns else before.txns.filter { it.id != t.id }
    if (wentFurtherOver(before, before.copy(txns = others + t), month)) return CatMood.WORRIED to false
    // Only a new entry is cheered: correcting an old one (or undoing a delete) is not news.
    if (t.id != 0L) return null
    return when (t.type) {
        TxnType.INCOME -> CatMood.HAPPY to false
        TxnType.EXPENSE -> CatMood.HAPPY to true
        TxnType.TRANSFER -> null
    }
}

/** A new or lowered limit that this month's spending already exceeds. */
fun reactionToBudget(before: Snapshot, categoryId: Long, limit: Long, month: YearMonth): CatMood? {
    val rest = before.budgets.filter { it.categoryId != categoryId }
    val after = before.copy(budgets = if (limit <= 0) rest else rest + Budget(categoryId, limit))
    return if (wentFurtherOver(before, after, month)) CatMood.WORRIED else null
}
