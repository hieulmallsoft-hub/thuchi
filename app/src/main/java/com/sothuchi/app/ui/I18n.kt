package com.sothuchi.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import com.sothuchi.app.domain.formatMoney
import com.sothuchi.app.l10n.L10n
import java.time.LocalDate
import java.time.YearMonth

/** True when the app shows Vietnamese. Each string is written in both languages right where it is used. */
val LocalVi = staticCompositionLocalOf { false }

/** ISO code of the currency amounts are shown in; set from the settings at the root of the app. */
val LocalCurrency = staticCompositionLocalOf { "VND" }

/** The eye button on Overview: while on, every amount shown anywhere in the app is masked. */
val LocalHideAmounts = staticCompositionLocalOf { false }
const val MASKED = "••••••"

/** The language code the screens are in: vi, en, or one with a dictionary (es, fr, zh, ja, ko, th). */
val LocalLang = staticCompositionLocalOf { "en" }

@Composable @ReadOnlyComposable
fun tr(en: String, vi: String): String = when (val lang = LocalLang.current) {
    "vi" -> vi
    "en" -> en
    else -> com.sothuchi.app.l10n.L10n.lookup(lang, en) ?: en
}

@Composable @ReadOnlyComposable
fun money(v: Long, signed: Boolean = false): String = if (LocalHideAmounts.current) MASKED else formatMoney(v, LocalVi.current, signed, LocalCurrency.current)

/** [v] in the given currency (a wallet's own), hidden when amounts are hidden. */
@Composable @ReadOnlyComposable
fun moneyIn(v: Long, code: String, signed: Boolean = false): String = if (LocalHideAmounts.current) MASKED else formatMoney(v, LocalVi.current, signed, code)

fun monthLabel(ym: YearMonth, vi: Boolean): String = when {
    vi -> "Tháng ${ym.monthValue}/${ym.year}"
    L10n.code == "en" -> ym.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH) + " " + ym.year
    else -> ym.format(java.time.format.DateTimeFormatter.ofPattern("LLLL yyyy", L10n.locale))
}

/** "Today", "Yesterday", or a weekday and date. */
fun dayLabel(d: LocalDate, vi: Boolean, today: LocalDate = LocalDate.now()): String = when (d) {
    today -> L10n.pick("Today", "Hôm nay")
    today.minusDays(1) -> L10n.pick("Yesterday", "Hôm qua")
    else -> {
        val other = !vi && L10n.code != "en"
        val wd = when {
            vi -> listOf("Thứ 2", "Thứ 3", "Thứ 4", "Thứ 5", "Thứ 6", "Thứ 7", "Chủ nhật")[d.dayOfWeek.value - 1]
            other -> d.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, L10n.locale)
            else -> d.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.ENGLISH)
        }
        val short = java.time.format.DateTimeFormatter.ofPattern("M/d", L10n.locale)
        val date = when {
            vi -> "%02d/%02d".format(d.dayOfMonth, d.monthValue)
            other -> d.format(short)
            else -> "%02d/%02d".format(d.monthValue, d.dayOfMonth)
        }
        if (d.year == today.year) "$wd, $date" else "$wd, $date/${d.year}"
    }
}
