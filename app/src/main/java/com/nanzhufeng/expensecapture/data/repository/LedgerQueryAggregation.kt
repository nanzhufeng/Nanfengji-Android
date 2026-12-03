package com.nanzhufeng.expensecapture.data.repository

import com.nanzhufeng.expensecapture.data.db.LedgerAmountFact
import com.nanzhufeng.expensecapture.data.db.LedgerCategoryFact
import com.nanzhufeng.expensecapture.data.db.LedgerSummaryRow
import com.nanzhufeng.expensecapture.data.db.RateStatus
import com.nanzhufeng.expensecapture.domain.model.CategoryChoice
import com.nanzhufeng.expensecapture.domain.model.CategoryClassifier
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.IsoFields
import java.time.temporal.TemporalAdjusters

internal object LedgerQueryAggregation {
    fun summary(rows: List<LedgerSummaryRow>): LedgerSummary {
        val facts = rows.map { row ->
            AggregateFact(
                region = row.region,
                currencyCode = row.currencyCode,
                cnyRate = row.cnyRate,
                rateStatus = row.rateStatus,
                eventType = row.eventType,
                includedInSpending = row.includedInSpending,
                netAmount = row.netAmount,
                recordCount = row.recordCount
            )
        }
        return summarize(facts)
    }

    fun summaryFromCategoryFacts(facts: List<LedgerCategoryFact>): LedgerSummary = summarize(
        facts.map { fact ->
            AggregateFact(
                region = fact.region,
                currencyCode = fact.currencyCode,
                cnyRate = fact.cnyRate,
                rateStatus = fact.rateStatus,
                eventType = fact.eventType,
                includedInSpending = fact.includedInSpending,
                netAmount = fact.netAmount(),
                recordCount = 1
            )
        }
    )

    fun filterEffectiveCategory(
        facts: List<LedgerCategoryFact>,
        category: L1Category,
        subcategory: String? = null
    ): List<LedgerCategoryFact> = facts.filter { fact ->
        val parent = fact.effectiveCategory()
        parent == category && (subcategory == null || fact.subcategoryWithin(parent) == subcategory)
    }

    fun categoryBuckets(facts: List<LedgerCategoryFact>): List<LedgerBucket> =
        aggregateBuckets(facts) { fact -> BucketIdentity(fact.effectiveCategory().name) }

    fun merchantBuckets(facts: List<LedgerCategoryFact>): List<LedgerBucket> =
        aggregateBuckets(facts) { fact ->
            BucketIdentity(fact.normalizedMerchant.ifBlank { fact.merchant })
        }

    fun buckets(
        facts: List<LedgerCategoryFact>,
        dimension: LedgerBucketDimension,
        zoneId: ZoneId
    ): List<LedgerBucket> = when (dimension) {
        LedgerBucketDimension.CATEGORY -> categoryBuckets(facts)
        LedgerBucketDimension.MERCHANT -> merchantBuckets(facts)
        else -> aggregateBuckets(facts) { fact -> fact.bucketIdentity(dimension, zoneId) }
    }

    fun amountBuckets(
        facts: List<LedgerAmountFact>,
        dimension: LedgerBucketDimension,
        zoneId: ZoneId
    ): List<LedgerBucket> = aggregateBuckets(facts) { fact -> fact.bucketIdentity(dimension, zoneId) }

    private fun summarize(facts: List<AggregateFact>): LedgerSummary {
        val regionTotals = facts.groupBy(AggregateFact::region).mapValues { (_, regionFacts) ->
            regionFacts.sumAggregateCny()
        }
        val spending = facts.filter { it.eventType == EventType.EXPENSE && it.includedInSpending }
            .sumAggregateCny()
        val outflow = facts.filter { it.eventType != EventType.INCOME && it.includedInSpending }
            .sumAggregateCny()
        val income = facts.filter { it.eventType == EventType.INCOME }
            .sumAggregateCny()
        return LedgerSummary(
            recordCount = facts.sumOf(AggregateFact::recordCount),
            spendingCny = spending,
            outflowCny = outflow,
            incomeCny = income,
            balanceCny = income - outflow,
            regionNetTotals = regionTotals,
            pendingForeignRateCount = facts.filter(AggregateFact::isPendingForeignRate)
                .sumOf(AggregateFact::recordCount)
        )
    }

    private fun <T> aggregateBuckets(
        facts: List<T>,
        identity: (T) -> BucketIdentity
    ): List<LedgerBucket> where T : Any {
        val normalized = facts.map { fact ->
            val amountFact = when (fact) {
                is LedgerAmountFact -> fact.toBucketFact()
                is LedgerCategoryFact -> fact.toBucketFact()
                else -> error("Unsupported ledger aggregation fact: ${fact::class}")
            }
            identity(fact) to amountFact
        }
        return normalized.groupBy({ it.first }, { it.second })
            .map { (bucket, rows) ->
                LedgerBucket(
                    key = bucket.key,
                    recordCount = rows.size,
                    spendingCny = rows.filter { it.eventType == EventType.EXPENSE && it.includedInSpending }
                        .sumBucketCny(),
                    outflowCny = rows.filter { it.eventType != EventType.INCOME && it.includedInSpending }
                        .sumBucketCny(),
                    incomeCny = rows.filter { it.eventType == EventType.INCOME }
                        .sumBucketCny(),
                    startInclusive = bucket.startInclusive,
                    endExclusive = bucket.endExclusive,
                    pendingForeignRateCount = rows.count(BucketFact::pendingForeignRate),
                    subcategory = bucket.subcategory
                )
            }
            .sortedWith(
                compareByDescending<LedgerBucket> { bucket ->
                    if (bucket.startInclusive != null) bucket.startInclusive.toDouble() else bucket.spendingCny
                }.thenBy(LedgerBucket::key).thenBy { it.subcategory?.l2 }
            )
    }

    private fun LedgerCategoryFact.effectiveCategory(): L1Category =
        CategoryClassifier.effectiveExpenseCategory(
            storedL1 = l1Category,
            storedL2 = l2Category,
            merchant = merchant,
            note = rawText
        ).l1

    private fun LedgerCategoryFact.subcategoryWithin(parent: L1Category): String =
        l2Category.takeIf { l1Category == parent && it.isNotBlank() }.orEmpty()

    private fun LedgerCategoryFact.netAmount(): Double =
        (amount - refundAmount.coerceAtLeast(0.0)).coerceAtLeast(0.0)

    private fun LedgerAmountFact.toBucketFact(): BucketFact = BucketFact(
        eventType,
        includedInSpending,
        resolvedCnyAmount(
            (amount - refundAmount.coerceAtLeast(0.0)).coerceAtLeast(0.0),
            cnyRate,
            rateStatus
        ),
        currencyCode != "CNY" && resolvedRate(cnyRate, rateStatus) == null
    )

    private fun LedgerCategoryFact.toBucketFact(): BucketFact = BucketFact(
        eventType,
        includedInSpending,
        resolvedCnyAmount(netAmount(), cnyRate, rateStatus),
        currencyCode != "CNY" && resolvedRate(cnyRate, rateStatus) == null
    )

    private fun LedgerAmountFact.bucketIdentity(
        dimension: LedgerBucketDimension,
        zoneId: ZoneId
    ): BucketIdentity = when (dimension) {
        LedgerBucketDimension.SOURCE -> BucketIdentity(source.name)
        LedgerBucketDimension.CURRENCY -> BucketIdentity(region.name)
        LedgerBucketDimension.CATEGORY -> BucketIdentity(l1Category.name)
        LedgerBucketDimension.MERCHANT, LedgerBucketDimension.SUBCATEGORY -> error("$dimension requires category facts")
        else -> timeBucketIdentity(timestamp, dimension, zoneId)
    }

    private fun LedgerCategoryFact.bucketIdentity(
        dimension: LedgerBucketDimension,
        zoneId: ZoneId
    ): BucketIdentity = when (dimension) {
        LedgerBucketDimension.CATEGORY -> BucketIdentity(effectiveCategory().name)
        LedgerBucketDimension.SUBCATEGORY -> {
            val parent = effectiveCategory()
            BucketIdentity(parent.name, subcategory = CategoryChoice(parent, subcategoryWithin(parent)))
        }
        LedgerBucketDimension.MERCHANT -> BucketIdentity(normalizedMerchant.ifBlank { merchant })
        LedgerBucketDimension.SOURCE -> BucketIdentity(source.name)
        LedgerBucketDimension.CURRENCY -> BucketIdentity(region.name)
        else -> timeBucketIdentity(timestamp, dimension, zoneId)
    }

    private fun timeBucketIdentity(
        timestamp: Long,
        dimension: LedgerBucketDimension,
        zoneId: ZoneId
    ): BucketIdentity {
        val date = Instant.ofEpochMilli(timestamp).atZone(zoneId).toLocalDate()
        val (key, start, end) = when (dimension) {
            LedgerBucketDimension.DAY -> Triple(date.toString(), date, date.plusDays(1))
            LedgerBucketDimension.WEEK -> {
                val monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                Triple(
                    "%04d-W%02d".format(date.year, date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)),
                    monday,
                    monday.plusWeeks(1)
                )
            }
            LedgerBucketDimension.MONTH -> {
                val first = date.withDayOfMonth(1)
                Triple("%04d-%02d".format(date.year, date.monthValue), first, first.plusMonths(1))
            }
            LedgerBucketDimension.QUARTER -> {
                val firstMonth = ((date.monthValue - 1) / 3) * 3 + 1
                val first = LocalDate.of(date.year, firstMonth, 1)
                Triple("%04d-Q%d".format(date.year, date.get(IsoFields.QUARTER_OF_YEAR)), first, first.plusMonths(3))
            }
            LedgerBucketDimension.YEAR -> {
                val first = date.withDayOfYear(1)
                Triple("%04d".format(date.year), first, first.plusYears(1))
            }
            else -> error("$dimension is not a time bucket")
        }
        return BucketIdentity(
            key = key,
            startInclusive = start.atStartOfDay(zoneId).toInstant().toEpochMilli(),
            endExclusive = end.atStartOfDay(zoneId).toInstant().toEpochMilli()
        )
    }

    private data class AggregateFact(
        val region: com.nanzhufeng.expensecapture.domain.model.Region,
        val currencyCode: String,
        val cnyRate: Double?,
        val rateStatus: RateStatus,
        val eventType: EventType,
        val includedInSpending: Boolean,
        val netAmount: Double,
        val recordCount: Int
    ) {
        fun amountCnyOrNull(): Double? = resolvedCnyAmount(netAmount, cnyRate, rateStatus)
        fun isPendingForeignRate(): Boolean = currencyCode != "CNY" && amountCnyOrNull() == null
    }

    private data class BucketFact(
        val eventType: EventType,
        val includedInSpending: Boolean,
        val amountCny: Double?,
        val pendingForeignRate: Boolean
    )

    private data class BucketIdentity(
        val key: String,
        val startInclusive: Long? = null,
        val endExclusive: Long? = null,
        val subcategory: CategoryChoice? = null
    )

    private fun List<AggregateFact>.sumAggregateCny(): Double = sumOf { it.amountCnyOrNull() ?: 0.0 }

    private fun List<BucketFact>.sumBucketCny(): Double = sumOf { it.amountCny ?: 0.0 }

    private fun resolvedCnyAmount(amount: Double, rate: Double?, status: RateStatus): Double? =
        resolvedRate(rate, status)?.let(amount::times)

    private fun resolvedRate(rate: Double?, status: RateStatus): Double? =
        rate?.takeIf { status == RateStatus.RESOLVED && it.isFinite() && it > 0.0 }
}
