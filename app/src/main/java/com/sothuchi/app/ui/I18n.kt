package com.sothuchi.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import com.sothuchi.app.domain.formatMoney
import java.time.LocalDate
import java.time.YearMonth

/** True when the app shows Vietnamese. Each string is written in both languages right where it is used. */
val LocalVi = staticCompositionLocalOf { false }

/** The eye button on Overview: while on, every amount shown anywhere in the app is masked. */
val LocalHideAmounts = staticCompositionLocalOf { false }
const val MASKED = "••••••"

@Composable @ReadOnlyComposable
fun tr(en: String, vi: String): String = if (LocalVi.current) vi else en

@Composable @ReadOnlyComposable
fun money(v: Long, signed: Boolean = false): String = if (LocalHideAmounts.current) MASKED else formatMoney(v, LocalVi.current, signed)

fun monthLabel(ym: YearMonth, vi: Boolean): String =
    if (vi) "Tháng ${ym.monthValue}/${ym.year}"
    else ym.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH) + " " + ym.year

/** "Today", "Yesterday", or a weekday and date. */
fun dayLabel(d: LocalDate, vi: Boolean, today: LocalDate = LocalDate.now()): String = when (d) {
    today -> if (vi) "Hôm nay" else "Today"
    today.minusDays(1) -> if (vi) "Hôm qua" else "Yesterday"
    else -> {
        val wd = if (vi) listOf("Thứ 2", "Thứ 3", "Thứ 4", "Thứ 5", "Thứ 6", "Thứ 7", "Chủ nhật")[d.dayOfWeek.value - 1]
        else d.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.ENGLISH)
        val date = if (vi) "%02d/%02d".format(d.dayOfMonth, d.monthValue) else "%02d/%02d".format(d.monthValue, d.dayOfMonth)
        if (d.year == today.year) "$wd, $date" else "$wd, $date/${d.year}"
    }
}
