package com.nanzhufeng.expensecapture.data.exchangerate

import com.nanzhufeng.expensecapture.data.db.DailyExchangeRateDao
import com.nanzhufeng.expensecapture.data.db.DailyExchangeRateEntity
import com.nanzhufeng.expensecapture.data.db.ExpenseDao
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.db.RateCacheStatus
import com.nanzhufeng.expensecapture.data.db.RateSource
import com.nanzhufeng.expensecapture.data.db.RateStatus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class RateRequest(val currencyCode: String, val requestedEpochDay: Long)

data class ExchangeRateQuote(
    val referenceDate: LocalDate,
    val base: String,
    val quote: String,
    val rate: Double
)

interface ExchangeRateClient {
    suspend fun fetch(request: RateRequest): ExchangeRateQuote
}

interface ExchangeRateRequestScheduler {
    fun enqueue(request: RateRequest)
}

fun interface ExpenseRateSnapshotPreparer {
    suspend fun prepare(entity: ExpenseEntity, previous: ExpenseEntity?): ExpenseEntity
}

interface ExchangeRateStore {
    suspend fun find(currencyCode: String, requestedEpochDay: Long): DailyExchangeRateEntity?
    suspend fun save(rate: DailyExchangeRateEntity)
    suspend fun applyToPending(request: RateRequest, quote: ExchangeRateQuote): Int
    suspend fun pruneBefore(minimumEpochDay: Long): Int = 0
}

class RoomExchangeRateStore(
    private val rates: DailyExchangeRateDao,
    private val expenses: ExpenseDao,
    private val zoneId: ZoneId = ZoneId.systemDefault()
) : ExchangeRateStore {
    override suspend fun find(
        currencyCode: String,
        requestedEpochDay: Long
    ): DailyExchangeRateEntity? = rates.find(currencyCode, requestedEpochDay)

    override suspend fun save(rate: DailyExchangeRateEntity) = rates.upsert(rate)

    override suspend fun pruneBefore(minimumEpochDay: Long): Int =
        rates.deleteRequestedBefore(minimumEpochDay)

    override suspend fun applyToPending(request: RateRequest, quote: ExchangeRateQuote): Int {
        val date = LocalDate.ofEpochDay(request.requestedEpochDay)
        val start = date.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val end = date.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        return expenses.resolvePendingRate(
            currencyCode = request.currencyCode,
            startInclusive = start,
            endExclusive = end,
            cnyRate = quote.rate,
            referenceEpochDay = quote.referenceDate.toEpochDay(),
            source = RateSource.ECB_FRANKFURTER,
            resolvedStatus = RateStatus.RESOLVED,
            pendingStatus = RateStatus.PENDING,
            updatedAt = System.currentTimeMillis()
        )
    }
}

class ExchangeRateSnapshotService(
    private val store: ExchangeRateStore,
    private val client: ExchangeRateClient,
    private val scheduler: ExchangeRateRequestScheduler,
    private val zoneId: ZoneId = ZoneId.systemDefault(),
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val currentEpochDay: () -> Long = { LocalDate.now(zoneId).toEpochDay() }
) : ExpenseRateSnapshotPreparer {
    override suspend fun prepare(entity: ExpenseEntity, previous: ExpenseEntity?): ExpenseEntity {
        val currency = entity.currencyCode.uppercase()
        val requestedDay = entity.transactionDate(zoneId).toEpochDay()
        if (currency == "CNY") {
            return entity.copy(
                currencyCode = currency,
                cnyRate = 1.0,
                rateReferenceEpochDay = requestedDay,
                rateSource = RateSource.CNY_SELF,
                rateStatus = RateStatus.RESOLVED
            )
        }
        require(currency in SUPPORTED_FOREIGN_CURRENCIES) { "暂不支持币种：$currency" }

        if (
            (previous == null || previous.currencyCode.equals(currency, ignoreCase = true)) &&
            entity.rateStatus == RateStatus.RESOLVED &&
            entity.cnyRate.isValidRate() &&
            entity.rateSource == RateSource.ECB_FRANKFURTER &&
            entity.rateReferenceEpochDay != null &&
            entity.rateReferenceEpochDay <= requestedDay
        ) {
            return entity.copy(currencyCode = currency)
        }

        val previousDay = previous?.transactionDate(zoneId)?.toEpochDay()
        if (
            previous != null &&
            previous.currencyCode.equals(currency, ignoreCase = true) &&
            previousDay == requestedDay &&
            previous.rateStatus == RateStatus.RESOLVED &&
            previous.cnyRate.isValidRate()
        ) {
            return entity.copy(
                currencyCode = currency,
                cnyRate = previous.cnyRate,
                rateReferenceEpochDay = previous.rateReferenceEpochDay,
                rateSource = previous.rateSource,
                rateStatus = RateStatus.RESOLVED
            )
        }

        val cached = store.find(currency, requestedDay)?.takeIf(::isUsableCache)
        if (cached != null) {
            return entity.copy(
                currencyCode = currency,
                cnyRate = cached.rateToCny,
                rateReferenceEpochDay = cached.referenceEpochDay,
                rateSource = cached.source,
                rateStatus = RateStatus.RESOLVED
            )
        }

        scheduler.enqueue(RateRequest(currency, requestedDay))
        return entity.copy(
            currencyCode = currency,
            cnyRate = null,
            rateReferenceEpochDay = null,
            rateSource = null,
            rateStatus = RateStatus.PENDING
        )
    }

    suspend fun fillPending(request: RateRequest): Int {
        require(request.currencyCode in SUPPORTED_FOREIGN_CURRENCIES)
        return try {
            val quote = client.fetch(request)
            validateQuote(request, quote)
            store.save(
                DailyExchangeRateEntity(
                    currencyCode = request.currencyCode,
                    requestedEpochDay = request.requestedEpochDay,
                    referenceEpochDay = quote.referenceDate.toEpochDay(),
                    rateToCny = quote.rate,
                    source = RateSource.ECB_FRANKFURTER,
                    fetchedAt = nowMillis(),
                    status = RateCacheStatus.RESOLVED
                )
            )
            store.applyToPending(request, quote)
        } catch (error: Exception) {
            store.save(
                DailyExchangeRateEntity(
                    currencyCode = request.currencyCode,
                    requestedEpochDay = request.requestedEpochDay,
                    referenceEpochDay = null,
                    rateToCny = null,
                    source = null,
                    fetchedAt = nowMillis(),
                    status = RateCacheStatus.FAILED,
                    lastError = error.message ?: error.javaClass.simpleName
                )
            )
            throw error
        } finally {
            store.pruneBefore(currentEpochDay() - CACHE_RETENTION_DAYS)
        }
    }

    private fun isUsableCache(rate: DailyExchangeRateEntity): Boolean =
        rate.status == RateCacheStatus.RESOLVED &&
            rate.source == RateSource.ECB_FRANKFURTER &&
            rate.referenceEpochDay != null &&
            rate.referenceEpochDay <= rate.requestedEpochDay &&
            rate.rateToCny.isValidRate()

    private fun validateQuote(request: RateRequest, quote: ExchangeRateQuote) {
        require(quote.base == request.currencyCode) { "汇率基础币种不匹配" }
        require(quote.quote == "CNY") { "汇率目标币种不是人民币" }
        require(quote.rate.isFinite() && quote.rate > 0.0) { "汇率数值无效" }
        require(quote.referenceDate.toEpochDay() <= request.requestedEpochDay) {
            "汇率参考日晚于交易日"
        }
    }

    private fun ExpenseEntity.transactionDate(zoneId: ZoneId): LocalDate =
        Instant.ofEpochMilli(timestamp).atZone(zoneId).toLocalDate()

    private fun Double?.isValidRate(): Boolean = this != null && isFinite() && this > 0.0

    companion object {
        private const val CACHE_RETENTION_DAYS = 400L
        private val SUPPORTED_FOREIGN_CURRENCIES = setOf("USD", "HKD")
    }
}
