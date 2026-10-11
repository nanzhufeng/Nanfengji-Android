package com.nanzhufeng.expensecapture.data.exchangerate

import com.nanzhufeng.expensecapture.data.db.DailyExchangeRateEntity
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.db.RateCacheStatus
import com.nanzhufeng.expensecapture.data.db.RateSource
import com.nanzhufeng.expensecapture.data.db.RateStatus
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExchangeRateSnapshotServiceTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val transactionDate = LocalDate.of(2026, 7, 12)
    private val requestedDay = transactionDate.toEpochDay()

    @Test
    fun cachedForeignRateResolvesAtWriteTime() = runTest {
        val store = FakeRateStore().apply {
            cached = resolvedCache(referenceDate = LocalDate.of(2026, 7, 10), rate = 6.7745)
        }
        val scheduler = RecordingScheduler()
        val service = ExchangeRateSnapshotService(store, FakeClient(), scheduler, zoneId = zone)

        val prepared = service.prepare(expense("USD", Region.US), previous = null)

        assertEquals(RateStatus.RESOLVED, prepared.rateStatus)
        assertEquals(6.7745, prepared.cnyRate ?: 0.0, 0.0)
        assertEquals(LocalDate.of(2026, 7, 10).toEpochDay(), prepared.rateReferenceEpochDay)
        assertEquals(RateSource.ECB_FRANKFURTER, prepared.rateSource)
        assertEquals(emptyList<RateRequest>(), scheduler.requests)
    }

    @Test
    fun cacheMissStaysPendingAndSchedulesOneDateKey() = runTest {
        val scheduler = RecordingScheduler()
        val service = ExchangeRateSnapshotService(FakeRateStore(), FakeClient(), scheduler, zoneId = zone)

        val prepared = service.prepare(expense("HKD", Region.HK), previous = null)

        assertEquals(RateStatus.PENDING, prepared.rateStatus)
        assertNull(prepared.cnyRate)
        assertEquals(listOf(RateRequest("HKD", requestedDay)), scheduler.requests)
    }

    @Test
    fun resolvedSnapshotIsPreservedWhenCurrencyAndTransactionDateAreUnchanged() = runTest {
        val existing = expense("USD", Region.US).copy(
            cnyRate = 7.1,
            rateReferenceEpochDay = LocalDate.of(2026, 7, 10).toEpochDay(),
            rateSource = RateSource.ECB_FRANKFURTER,
            rateStatus = RateStatus.RESOLVED
        )
        val scheduler = RecordingScheduler()
        val service = ExchangeRateSnapshotService(FakeRateStore(), FakeClient(), scheduler, zoneId = zone)

        val prepared = service.prepare(existing.copy(amount = 120.0), previous = existing)

        assertEquals(7.1, prepared.cnyRate ?: 0.0, 0.0)
        assertEquals(RateStatus.RESOLVED, prepared.rateStatus)
        assertEquals(emptyList<RateRequest>(), scheduler.requests)
    }

    @Test
    fun validResolvedSnapshotFromPortableImportIsPreservedWithoutNetworkLookup() = runTest {
        val imported = expense("USD", Region.US).copy(
            cnyRate = 6.7745,
            rateReferenceEpochDay = LocalDate.of(2026, 7, 10).toEpochDay(),
            rateSource = RateSource.ECB_FRANKFURTER,
            rateStatus = RateStatus.RESOLVED
        )
        val scheduler = RecordingScheduler()
        val service = ExchangeRateSnapshotService(FakeRateStore(), FakeClient(), scheduler, zoneId = zone)

        val prepared = service.prepare(imported, previous = null)

        assertEquals(imported.copy(currencyCode = "USD"), prepared)
        assertEquals(emptyList<RateRequest>(), scheduler.requests)
    }

    @Test
    fun workerFillAcceptsPreviousBusinessDayAndOnlyTargetsPendingRows() = runTest {
        val store = FakeRateStore()
        val client = FakeClient(
            quote = ExchangeRateQuote(
                referenceDate = LocalDate.of(2026, 7, 10),
                base = "USD",
                quote = "CNY",
                rate = 6.7745
            )
        )
        val service = ExchangeRateSnapshotService(
            store, client, RecordingScheduler(), zoneId = zone,
            currentEpochDay = { LocalDate.of(2026, 7, 15).toEpochDay() }
        )

        service.fillPending(RateRequest("USD", requestedDay))

        assertEquals(RateCacheStatus.RESOLVED, store.saved?.status)
        assertEquals(6.7745, store.appliedRate ?: 0.0, 0.0)
        assertEquals("USD", store.appliedCurrency)
        assertEquals(requestedDay, store.appliedDay)
        assertEquals(LocalDate.of(2025, 6, 10).toEpochDay(), store.prunedBefore)
    }

    @Test fun changingForeignCurrencyDoesNotReusePreviousCurrencyRate() = runTest {
        val previous = expense("USD", Region.US).copy(cnyRate = 7.1,
            rateReferenceEpochDay = requestedDay, rateSource = RateSource.ECB_FRANKFURTER, rateStatus = RateStatus.RESOLVED)
        val scheduler = RecordingScheduler()
        val service = ExchangeRateSnapshotService(FakeRateStore(), FakeClient(), scheduler, zoneId = zone)
        val saved = service.prepare(previous.copy(currencyCode = "HKD", region = Region.HK), previous)
        assertEquals("HKD", saved.currencyCode)
        assertEquals(100.0, saved.amount, 0.0)
        assertNull(saved.cnyRate)
        assertEquals(RateStatus.PENDING, saved.rateStatus)
        assertEquals(listOf(RateRequest("HKD", requestedDay)), scheduler.requests)
    }

    private fun expense(currencyCode: String, region: Region) = ExpenseEntity(
        amount = 100.0,
        merchant = "测试",
        normalizedMerchant = "测试",
        rawText = "测试",
        l1Category = L1Category.FOOD,
        region = region,
        currencyCode = currencyCode,
        timestamp = transactionDate.atTime(12, 0).atZone(zone).toInstant().toEpochMilli(),
        source = SourceType.MANUAL,
        confidence = 1.0,
        eventType = EventType.EXPENSE,
        includedInSpending = true,
        dedupGroupId = "rate-service"
    )

    private fun resolvedCache(referenceDate: LocalDate, rate: Double) = DailyExchangeRateEntity(
        currencyCode = "USD",
        requestedEpochDay = requestedDay,
        referenceEpochDay = referenceDate.toEpochDay(),
        rateToCny = rate,
        source = RateSource.ECB_FRANKFURTER,
        fetchedAt = 1L,
        status = RateCacheStatus.RESOLVED
    )

    private class FakeRateStore : ExchangeRateStore {
        var cached: DailyExchangeRateEntity? = null
        var saved: DailyExchangeRateEntity? = null
        var appliedCurrency: String? = null
        var appliedDay: Long? = null
        var appliedRate: Double? = null
        var prunedBefore: Long? = null

        override suspend fun find(currencyCode: String, requestedEpochDay: Long): DailyExchangeRateEntity? = cached

        override suspend fun save(rate: DailyExchangeRateEntity) {
            saved = rate
        }

        override suspend fun applyToPending(request: RateRequest, quote: ExchangeRateQuote): Int {
            appliedCurrency = request.currencyCode
            appliedDay = request.requestedEpochDay
            appliedRate = quote.rate
            return 1
        }

        override suspend fun pruneBefore(minimumEpochDay: Long): Int {
            prunedBefore = minimumEpochDay
            return 0
        }
    }

    private class FakeClient(
        private val quote: ExchangeRateQuote = ExchangeRateQuote(
            LocalDate.of(2026, 7, 10), "USD", "CNY", 6.7745
        )
    ) : ExchangeRateClient {
        override suspend fun fetch(request: RateRequest): ExchangeRateQuote = quote
    }

    private class RecordingScheduler : ExchangeRateRequestScheduler {
        val requests = mutableListOf<RateRequest>()
        override fun enqueue(request: RateRequest) {
            requests += request
        }
    }
}
