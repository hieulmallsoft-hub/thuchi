package com.sothuchi.app.ui.components

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import com.sothuchi.app.domain.AmountInput
import com.sothuchi.app.domain.group
import com.sothuchi.app.ui.LocalVi

/**
 * Text field for an amount in the app's currency: digits shown grouped (1.250.000) while typing, and for currencies
 * with decimals (dollars, euros) a decimal point and that many places. [value] and [onChange] are in the smallest unit.
 */
@Composable
fun MoneyField(value: Long, onChange: (Long) -> Unit, label: String, modifier: Modifier = Modifier) {
    val vi = LocalVi.current
    val currency = com.sothuchi.app.ui.LocalCurrency.current
    val decimals = com.sothuchi.app.domain.fractionDigits(currency)
    val symbol = com.sothuchi.app.domain.currencySymbol(currency, vi)
    if (decimals == 0) {
        OutlinedTextField(
            value = if (value <= 0) "" else value.toString(),
            onValueChange = { s ->
                val d = s.filter(Char::isDigit).trimStart('0').take(AmountInput.MAX_DIGITS)
                onChange(d.toLongOrNull() ?: 0L)
            },
            label = { Text(label) },
            suffix = { Text(symbol) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            visualTransformation = ThousandsTransformation(vi),
            modifier = modifier,
        )
    } else {
        // The text is kept as typed ("12." is allowed on the way to "12.5"); the amount follows it.
        var text by remember { mutableStateOf(AmountInput.of(value, decimals).text) }
        OutlinedTextField(
            value = text,
            onValueChange = { s ->
                val clean = s.replace(',', '.').filter { it.isDigit() || it == '.' }
                val whole = clean.substringBefore('.').trimStart('0').take(AmountInput.MAX_DIGITS)
                val frac = if ('.' in clean) clean.substringAfter('.').filter(Char::isDigit).take(decimals) else null
                text = whole + (frac?.let { ".$it" } ?: "")
                onChange(AmountInput(whole, frac).minor(decimals))
            },
            label = { Text(label) },
            suffix = { Text(symbol) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = modifier,
        )
    }
}

/** Shows "1250000" as "1.250.000" (or "1,250,000") and keeps the cursor in the right place. */
class ThousandsTransformation(private val vi: Boolean) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        if (raw.isEmpty()) return TransformedText(text, OffsetMapping.Identity)
        val out = group(raw.toLong(), vi)
        // A separator goes before digit i (i >= 1) when (length - i) is a multiple of 3. The cursor before
        // digit k therefore has every separator in front of digits 1..k-1 to its left.
        fun sepsBefore(k: Int): Int = (1 until k).count { (raw.length - it) % 3 == 0 }
        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                val k = offset.coerceIn(0, raw.length)
                return k + sepsBefore(k)
            }
            override fun transformedToOriginal(offset: Int): Int =
                (0 until offset.coerceIn(0, out.length)).count { out[it].isDigit() }
        }
        return TransformedText(AnnotatedString(out), mapping)
    }
}
