package com.nanzhufeng.expensecapture.ui.presentation

import org.junit.Assert.assertEquals
import org.junit.Test

class MoneyTextTest {
    @Test
    fun visibleAmountsAlwaysKeepTwoDecimals() {
        assertEquals("5.00", MoneyText.plain(5.0))
        assertEquals("34.10", MoneyText.plain(34.1))
        assertEquals("12,345.60", MoneyText.plain(12_345.6))
        assertEquals("12345.60", MoneyText.plain(12_345.6, grouping = false))
    }

    @Test
    fun currencyMarkersAreCentralized() {
        assertEquals("¥34.10", MoneyText.currency(34.1, "CNY"))
        assertEquals("¥12,345.60", MoneyText.currency(12_345.6, "CNY"))
        assertEquals("HK$34.10", MoneyText.currency(34.1, "HKD"))
        assertEquals("US$34.10", MoneyText.currency(34.1, "USD"))
        assertEquals("EUR 34.10", MoneyText.currency(34.1, "EUR"))
    }

    @Test
    fun signsArePlacedBeforeCurrencyMarker() {
        assertEquals("-¥34.10", MoneyText.cny(-34.1))
        assertEquals("-34.10", MoneyText.plain(-34.1))
    }

    @Test
    fun editableAndOptionalZeroHaveExplicitSemantics() {
        assertEquals("", MoneyText.editable(0.0))
        assertEquals("12345.60", MoneyText.editable(12_345.6))
        assertEquals("", MoneyText.plain(0.0, zeroAsBlank = true))
        assertEquals("0.00", MoneyText.plain(0.0))
    }
}
