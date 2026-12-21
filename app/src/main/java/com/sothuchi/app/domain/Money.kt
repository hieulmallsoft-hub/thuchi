package com.sothuchi.app.domain

import kotlin.math.absoluteValue

/** Decimal places the currency uses (VND and JPY none, USD and EUR two, KWD three). Amounts are stored in the smallest unit. */
fun fractionDigits(code: String): Int =
    runCatching { java.util.Currency.getInstance(code).defaultFractionDigits }.getOrDefault(0).coerceAtLeast(0)

internal fun pow10(d: Int): Long { var r = 1L; repeat(d) { r *= 10 }; return r }

/** The locale that decides separators and where the symbol goes: the app language, with the phone's region when it speaks the same one. */
fun moneyLocale(vi: Boolean): java.util.Locale =
    if (vi) java.util.Locale.forLanguageTag("vi-VN") else com.sothuchi.app.l10n.L10n.locale

/** The short sign for a currency ("₫", "$", "€"), in the reader's own style. */
fun currencySymbol(code: String, vi: Boolean): String =
    if (code == "VND") "₫" else runCatching { java.util.Currency.getInstance(code).getSymbol(moneyLocale(vi)) }.getOrDefault(code)

/**
 * [v] is in the currency's smallest unit (đồng, cents, yen): "1.250.000 ₫" in Vietnamese, "1,250,000 ₫" in English,
 * "$1,250.50" or "1.250,50 €" for the others, laid out the way that currency is written where the reader lives.
 */
fun formatMoney(v: Long, vi: Boolean, signed: Boolean = false, code: String = "VND"): String {
    val sign = when {
        v < 0 -> "-"
        signed && v > 0 -> "+"
        else -> ""
    }
    if (code == "VND") {
        // Vietnamese keeps its dots; anyone else gets their own grouping (1 250 000, 1.250.000, 1,250,000).
        if (vi) return "$sign${group(v, vi)} ₫"
        val whole = java.text.NumberFormat.getIntegerInstance(moneyLocale(vi)).format(java.math.BigDecimal(v).abs())
        return "$sign$whole ₫"
    }
    val d = fractionDigits(code)
    val amount = java.math.BigDecimal(v).abs().movePointLeft(d)
    val format = java.text.NumberFormat.getCurrencyInstance(moneyLocale(vi)).apply {
        runCatching { currency = java.util.Currency.getInstance(code) }
        minimumFractionDigits = d
        maximumFractionDigits = d
    }
    return sign + format.format(amount)
}

/** A typed amount as it is shown on the pad: grouped whole part, then the decimals typed so far. */
fun formatTyped(a: AmountInput, vi: Boolean): String {
    val whole = group(a.value, vi)
    val point = if (vi) "," else "."
    return if (a.frac == null) whole else whole + point + a.frac
}

/** [v] written plainly for a spreadsheet: 1250.50, with a dot and no grouping. */
fun plainAmount(v: Long, code: String): String {
    val d = fractionDigits(code)
    return if (d == 0) v.toString() else java.math.BigDecimal.valueOf(v, d).toPlainString()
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

/** Short form for chart labels: 350k, 1,2tr, 3tỷ (VI) or 350K, 1.2M, 3B (EN). [digits] is the currency's decimal places. */
fun formatCompact(v: Long, vi: Boolean, digits: Int = 0): String {
    val x = Math.abs(v) / pow10(digits).toDouble()
    val sign = if (v < 0) "-" else ""
    fun one(x: Double): String {
        val s = if (x >= 100 || x == Math.floor(x)) "%.0f".format(java.util.Locale.US, x) else "%.1f".format(java.util.Locale.US, x)
        return if (vi) s.replace('.', ',') else s
    }
    return sign + when {
        x >= 1_000_000_000 -> one(x / 1e9) + if (vi) "tỷ" else "B"
        x >= 1_000_000 -> one(x / 1e6) + if (vi) "tr" else "M"
        x >= 1_000 -> one(x / 1e3) + if (vi) "k" else "K"
        else -> if (x == Math.floor(x)) "%.0f".format(java.util.Locale.US, x) else one(x)
    }
}

/**
 * The number typed on the in-app keypad: the whole part as digits and, once the point is pressed, the decimals,
 * so nothing is lost to rounding. The whole part is capped at 13 digits, far above any personal transaction.
 */
data class AmountInput(val digits: String = "", val frac: String? = null) {
    /** The whole part (đồng, dollars). */
    val value: Long get() = digits.toLongOrNull() ?: 0L

    /** The amount in the currency's smallest unit, given its [decimals]. Extra decimals typed are dropped. */
    fun minor(decimals: Int): Long = value * pow10(decimals) + (frac.orEmpty().take(decimals).padEnd(decimals, '0').toLongOrNull() ?: 0L)

    /** What to keep across a screen rotation. */
    val text: String get() = digits + (frac?.let { ".$it" } ?: "")

    /** [maxDecimals] is how many places the currency has; with 0 the point key does nothing. */
    fun press(key: String, maxDecimals: Int = 0): AmountInput = when (key) {
        "⌫" -> if (frac != null) (if (frac.isEmpty()) copy(frac = null) else copy(frac = frac.dropLast(1))) else AmountInput(digits.dropLast(1))
        "C" -> AmountInput()
        "." -> if (maxDecimals > 0 && frac == null) copy(frac = "") else this
        else -> if (!key.all(Char::isDigit)) this
        else if (frac != null) copy(frac = (frac + key).take(maxDecimals))
        else (digits + key).trimStart('0').let { if (it.length > MAX_DIGITS) this else AmountInput(it) }
    }

    companion object {
        const val MAX_DIGITS = 13
        fun of(minor: Long, decimals: Int = 0): AmountInput {
            if (minor <= 0) return AmountInput()
            val unit = pow10(decimals)
            val rest = minor % unit
            return AmountInput((minor / unit).let { if (it == 0L) "" else it.toString() }, if (rest == 0L) null else rest.toString().padStart(decimals, '0').trimEnd('0'))
        }
        fun parse(text: String): AmountInput = text.split('.', limit = 2).let { AmountInput(it[0], it.getOrNull(1)) }
    }
}
