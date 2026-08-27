package com.nanzhufeng.expensecapture.data.exchangerate

import org.junit.Assert.assertEquals
import org.junit.Test

class ExchangeRateRefreshSchedulerTest {
    @Test
    fun uniqueWorkNameIsStablePerCurrencyAndTransactionDay() {
        assertEquals(
            "exchange-rate-USD-20646",
            ExchangeRateRefreshScheduler.uniqueWorkName(RateRequest("USD", 20_646L))
        )
    }
}
