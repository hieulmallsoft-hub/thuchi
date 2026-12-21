package com.sothuchi.app.ui.mascot

import com.sothuchi.app.data.Snapshot
import com.sothuchi.app.data.TxnType
import com.sothuchi.app.domain.budgetStatuses
import com.sothuchi.app.domain.formatMoney
import com.sothuchi.app.l10n.L10n
import java.time.LocalDate
import java.time.YearMonth

/** Where a tip's button leads. */
enum class CoachTarget { BUDGETS, STATS }

/**
 * One remark from the cat: what it noticed, the concrete step to take, and the button that takes it.
 * [key] names the kind of remark, so the same one is not repeated too soon.
 */
data class CoachTip(val key: String, val text: String, val action: String, val target: CoachTarget, val mood: CatMood)

private const val COOLDOWN_DAYS = 7L

/**
 * The remark to show today, or null. Only remarks [canOffer] accepts are considered, in order of importance:
 * a budget nearly used up, a category that jumped this week, and a month that is going well.
 * Read-only: nothing here changes money data. [s] is the data in the main [currency].
 */
fun coachTip(s: Snapshot, today: LocalDate, lang: String, currency: String, canOffer: (String) -> Boolean): CoachTip? {
    val candidates = listOf(
        budgetTip(s, today, lang, currency),
        spikeTip(s, today, lang),
        savingsTip(s, today, lang, currency),
    )
    return candidates.firstOrNull { it != null && canOffer(it.key) }
}

private fun pct(part: Long, whole: Long): Long = if (whole <= 0) 0 else part * 100 / whole

private fun budgetTip(s: Snapshot, today: LocalDate, lang: String, currency: String): CoachTip? {
    val ym = YearMonth.from(today)
    val vi = lang == "vi"
    val b = budgetStatuses(s.budgets, s.categories, s.txns, ym)
        .filter { !it.over && it.limit > 0 && it.fraction >= 0.8f }
        .maxByOrNull { it.fraction } ?: return null
    val daysLeft = ym.lengthOfMonth() - today.dayOfMonth + 1
    val perDay = b.left / daysLeft
    val used = (b.fraction * 100).toInt()
    val name = b.category.name
    val text = if (vi)
        "$name đã dùng $used% ngân sách, còn ${formatMoney(b.left, true, code = currency)} cho $daysLeft ngày, khoảng ${formatMoney(perDay, true, code = currency)} mỗi ngày."
    else
        "$name has used $used% of its budget: ${formatMoney(b.left, false, code = currency)} left for $daysLeft days, about ${formatMoney(perDay, false, code = currency)} a day."
    return CoachTip("budget:${b.category.id}", text, L10n.pick(lang, "See budgets", "Xem ngân sách"), CoachTarget.BUDGETS, CatMood.WORRIED)
}

/** A category with at least 3 entries this week that cost at least 40% more than the same days before. */
private fun spikeTip(s: Snapshot, today: LocalDate, lang: String): CoachTip? {
    val expenses = s.txns.filter { it.type == TxnType.EXPENSE && it.categoryId != null }
    val thisWeek = expenses.filter { !it.date.isBefore(today.minusDays(6)) && !it.date.isAfter(today) }.groupBy { it.categoryId!! }
    val lastWeek = expenses.filter { !it.date.isBefore(today.minusDays(13)) && it.date.isBefore(today.minusDays(6)) }.groupBy { it.categoryId!! }
    val (categoryId, count, rise) = thisWeek.mapNotNull { (id, list) ->
        val was = lastWeek[id]?.sumOf { it.amount } ?: 0L
        val now = list.sumOf { it.amount }
        if (list.size < 3 || was <= 0 || now * 10 < was * 14) null else Triple(id, list.size, pct(now - was, was))
    }.maxByOrNull { it.third } ?: return null
    val name = s.categories.firstOrNull { it.id == categoryId }?.name ?: return null
    val text = if (lang == "vi")
        "Tuần này bạn chi cho $name $count lần, nhiều hơn tuần trước $rise%. Đặt ngân sách để giữ mức này."
    else
        "This week you spent on $name $count times, $rise% more than last week. A budget keeps it in check."
    return CoachTip("spike:$categoryId", text, L10n.pick(lang, "Set a budget", "Đặt ngân sách"), CoachTarget.BUDGETS, CatMood.WORRIED)
}

/** From the 10th of the month, when at least a fifth of this month's income is still kept. */
private fun savingsTip(s: Snapshot, today: LocalDate, lang: String, currency: String): CoachTip? {
    val ym = YearMonth.from(today)
    if (today.dayOfMonth < 10) return null
    val inThisMonth = s.txns.filter { YearMonth.from(it.date) == ym }
    val income = inThisMonth.filter { it.type == TxnType.INCOME }.sumOf { it.amount }
    val spent = inThisMonth.filter { it.type == TxnType.EXPENSE }.sumOf { it.amount }
    if (income <= 0) return null
    val kept = pct(income - spent, income)
    if (kept < 20) return null
    val text = if (lang == "vi") "Tháng này bạn giữ lại được $kept% thu nhập. Giữ đà này nhé!"
    else "This month you have kept $kept% of your income. Keep it going!"
    return CoachTip("saved:$ym", text, L10n.pick(lang, "See reports", "Xem thống kê"), CoachTarget.STATS, CatMood.HAPPY)
}
