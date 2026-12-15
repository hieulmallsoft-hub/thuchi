package com.sothuchi.app.domain

import com.sothuchi.app.data.Txn
import java.time.LocalDate
import java.time.YearMonth

/*
 * What the jar, the tree, the paw calendar and the badges show. All of it is worked out from the entries the
 * person already made; nothing here is stored or changes any entry.
 */

/** What was left over in a month: income minus spending, as an amount and as a share of the income. */
data class Saving(val income: Long, val expense: Long) {
    val net: Long get() = income - expense

    /** The part of the income that was kept. Never below 0. */
    val saved: Long get() = maxOf(0L, net)

    /** 0 when nothing came in, else the kept share of the income from 0 to 1. */
    val rate: Float get() = if (income <= 0) 0f else (saved.toFloat() / income).coerceIn(0f, 1f)
}

fun savingOf(txns: List<Txn>, ym: YearMonth): Saving {
    val s = summary(txns, ym)
    return Saving(s.income, s.expense)
}

/** How far the tree has grown. */
enum class TreeStage { SEED, SPROUT, SMALL, MATURE, FULL }

/** Keeping more of the income grows the tree: nothing kept is a seed, over a third kept is a full tree. */
fun treeStage(rate: Float): TreeStage = when {
    rate <= 0f -> TreeStage.SEED
    rate < 0.10f -> TreeStage.SPROUT
    rate < 0.20f -> TreeStage.SMALL
    rate < 0.35f -> TreeStage.MATURE
    else -> TreeStage.FULL
}

/** The days of [ym] (1-based) on which at least one entry was made. */
fun daysWithEntries(txns: List<Txn>, ym: YearMonth): Set<Int> =
    txns.asSequence().filter { YearMonth.from(it.date) == ym }.map { it.date.dayOfMonth }.toSet()

/** Weekday columns of a month calendar that starts on Monday: how many empty cells come before the 1st. */
fun leadingBlanks(ym: YearMonth): Int = ym.atDay(1).dayOfWeek.value - 1

/** The longest run of days in a row with at least one entry. */
fun longestStreak(txns: List<Txn>): Int {
    val days = txns.map { it.date.toEpochDay() }.toSortedSet()
    var best = 0
    var run = 0
    var prev = Long.MIN_VALUE
    for (d in days) {
        run = if (prev != Long.MIN_VALUE && d == prev + 1) run + 1 else 1
        if (run > best) best = run
        prev = d
    }
    return best
}

/** Goals the person can reach with what they record. */
enum class Achievement(val id: String, val streak: Int = 0) {
    FIRST_ENTRY("first_entry"),
    WEEK_STREAK("week_streak", streak = 7),
    SAVER("saver"),
}

/** Needs a month where at least a fifth of the income was kept. */
const val SAVER_RATE = 0.20f

/** Which achievements the entries reach right now, as of [today] (a month still to come counts for nothing). */
fun earned(txns: List<Txn>, today: LocalDate = LocalDate.now()): Set<Achievement> {
    if (txns.isEmpty()) return emptySet()
    val out = mutableSetOf(Achievement.FIRST_ENTRY)
    if (longestStreak(txns) >= Achievement.WEEK_STREAK.streak) out += Achievement.WEEK_STREAK
    val now = YearMonth.from(today)
    val saver = txns.map { YearMonth.from(it.date) }.distinct().filter { it <= now }.any {
        val s = savingOf(txns, it)
        s.income > 0 && s.rate >= SAVER_RATE
    }
    if (saver) out += Achievement.SAVER
    return out
}
