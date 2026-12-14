package com.sothuchi.app.domain

import kotlin.math.absoluteValue

/** "1.250.000 ₫" in Vietnamese, "1,250,000 ₫" in English. */
fun formatMoney(v: Long, vi: Boolean, signed: Boolean = false): String {
    val sign = when {
        v < 0 -> "-"
        signed && v > 0 -> "+"
        else -> ""
    }
    return "$sign${group(v, vi)} ₫"
}

/** Digits grouped by thousands, without sign or currency. */
fun group(v: Long, vi: Boolean): String {
    val digits = if (v == Long.MIN_VALUE) "9223372036854775808" else v.absoluteValue.toString()
    val sep = if (vi) '.' else ','
    val sb = StringBuilder()
    digits.forEachIndexed { i, c ->
        if (i > 0 && (digits.length - i) % 3 == 0) sb.append(sep)
        sb.append(c)
    }
    return sb.toString()
}

/** Short form for chart labels: 350k, 1,2tr, 3tỷ (VI) or 350K, 1.2M, 3B (EN). */
fun formatCompact(v: Long, vi: Boolean): String {
    val a = v.absoluteValue
    val sign = if (v < 0) "-" else ""
    fun one(x: Double): String {
        val s = if (x >= 100 || x == Math.floor(x)) "%.0f".format(java.util.Locale.US, x) else "%.1f".format(java.util.Locale.US, x)
        return if (vi) s.replace('.', ',') else s
    }
    return sign + when {
        a >= 1_000_000_000 -> one(a / 1e9) + if (vi) "tỷ" else "B"
        a >= 1_000_000 -> one(a / 1e6) + if (vi) "tr" else "M"
        a >= 1_000 -> one(a / 1e3) + if (vi) "k" else "K"
        else -> a.toString()
    }
}

/**
 * The number typed on the in-app keypad, kept as digits so nothing is lost to rounding.
 * Capped at 13 digits (just under 10,000 tỷ), far above any personal transaction.
 */
data class AmountInput(val digits: String = "") {
    val value: Long get() = digits.toLongOrNull() ?: 0L

    fun press(key: String): AmountInput {
        val next = when (key) {
            "⌫" -> digits.dropLast(1)
            "C" -> ""
            else -> if (key.all(Char::isDigit)) (digits + key).trimStart('0') else digits
        }
        return if (next.length > MAX_DIGITS) this else AmountInput(next)
    }

    companion object {
        const val MAX_DIGITS = 13
        fun of(v: Long) = AmountInput(if (v <= 0) "" else v.toString())
    }
}
