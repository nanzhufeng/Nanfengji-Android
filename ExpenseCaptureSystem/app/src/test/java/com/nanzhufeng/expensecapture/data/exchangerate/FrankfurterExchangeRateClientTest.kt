package com.nanzhufeng.expensecapture.data.exchangerate

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class FrankfurterExchangeRateClientTest {
    @Test
    fun requestPinsEcbAndTheTransactionDate() {
        val request = RateRequest("USD", LocalDate.of(2026, 7, 12).toEpochDay())

        val url = FrankfurterExchangeRateClient.requestUrl(request)

        assertEquals(
            "https://api.frankfurter.dev/v2/rate/USD/CNY?date=2026-07-12&providers=ECB",
            url.toString()
        )
    }

    @Test
    fun parsesWeekendResponseUsingTheReturnedPreviousBusinessDay() {
        val quote = FrankfurterExchangeRateClient.parseResponse(
            """{"date":"2026-07-10","base":"USD","quote":"CNY","rate":6.7745}"""
        )

        assertEquals(LocalDate.of(2026, 7, 10), quote.referenceDate)
        assertEquals("USD", quote.base)
        assertEquals("CNY", quote.quote)
        assertEquals(6.7745, quote.rate, 0.0)
    }
}
