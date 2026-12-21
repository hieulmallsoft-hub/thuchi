package com.sothuchi.app

import com.sothuchi.app.data.Seed
import com.sothuchi.app.domain.AmountInput
import com.sothuchi.app.domain.formatCompact
import com.sothuchi.app.domain.formatMoney
import com.sothuchi.app.domain.formatTyped
import com.sothuchi.app.domain.fractionDigits
import com.sothuchi.app.domain.parseVoice
import com.sothuchi.app.domain.plainAmount
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Locale

class CurrencyTest {
    private val saved = Locale.getDefault()
    @Before fun us() = Locale.setDefault(Locale.US)
    @After fun back() = Locale.setDefault(saved)

    @Test fun decimalPlacesFollowTheCurrency() {
        assertEquals(0, fractionDigits("VND"))
        assertEquals(0, fractionDigits("JPY"))
        assertEquals(2, fractionDigits("USD"))
        assertEquals(2, fractionDigits("EUR"))
        assertEquals(3, fractionDigits("KWD"))
    }

    @Test fun amountsAreWrittenInTheCurrencysOwnStyle() {
        assertEquals("$1,250.50", formatMoney(125_050, vi = false, code = "USD"))
        assertEquals("-$0.05", formatMoney(-5, vi = false, code = "USD"))
        assertEquals("+$3.00", formatMoney(300, vi = false, signed = true, code = "USD"))
        assertEquals("¥1,250", formatMoney(1_250, vi = false, code = "JPY").replace('￥', '¥'))
        assertTrue(formatMoney(125_050, vi = true, code = "USD").contains("1.250,50"))
        // Đồng is unchanged for the people who already use the app.
        assertEquals("1.250.000 ₫", formatMoney(1_250_000, vi = true))
    }

    @Test fun keypadTypesDecimals() {
        var a = AmountInput()
        for (k in listOf("1", "2", ".", "5")) a = a.press(k, maxDecimals = 2)
        assertEquals(1250L, a.minor(2))
        a = a.press("7", 2).press("9", 2) // a third decimal does not fit
        assertEquals("12.57", a.text)
        a = a.press("⌫", 2).press("⌫", 2)
        assertEquals("12.", a.text)
        a = a.press("⌫", 2)
        assertEquals("12", a.text)
        // Currencies without decimals ignore the point.
        assertEquals("5", AmountInput().press("5").press(".", 0).text)
        assertEquals(AmountInput.parse("12.5"), AmountInput.of(1250, 2))
        assertEquals(AmountInput("", "05"), AmountInput.of(5, 2))
        assertEquals("0,05", formatTyped(AmountInput.of(5, 2), vi = true))
    }

    @Test fun compactAndSpreadsheetForms() {
        assertEquals("12K", formatCompact(1_200_000, vi = false, digits = 2))
        assertEquals("12.5", formatCompact(1_250, vi = false, digits = 2))
        assertEquals("1250.50", plainAmount(125_050, "USD"))
        assertEquals("-45000", plainAmount(-45_000, "VND"))
    }

    @Test fun spokenAmountsInOtherMoney() {
        val cats = Seed.categories(vi = false).mapIndexed { i, c -> c.copy(id = i + 1L) }
        assertEquals(1250L, parseVoice("lunch 12.50 dollars", cats, decimals = 2, thousandsShorthand = false).amount)
        assertEquals(5_000L, parseVoice("coffee \$50", cats, decimals = 2, thousandsShorthand = false).amount)
        assertEquals(150_000_00L, parseVoice("salary 1.5 thousand", cats, decimals = 2, thousandsShorthand = false).amount.let { it * 100 })
        assertEquals(2_000_000L, parseVoice("rent 2 million", cats, decimals = 0, thousandsShorthand = false).amount)
        // Without the đồng habit, a plain 50 stays 50.
        assertEquals(50L, parseVoice("taxi 50", cats, decimals = 0, thousandsShorthand = false).amount)
    }
}
