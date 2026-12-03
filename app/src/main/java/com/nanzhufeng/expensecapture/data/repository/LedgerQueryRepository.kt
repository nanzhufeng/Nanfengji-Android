package com.nanzhufeng.expensecapture.data.repository

import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerCursor
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerPageRequest
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerQuery
import com.nanzhufeng.expensecapture.domain.model.CategoryChoice
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow

interface LedgerQueryRepository {
    fun observePage(query: LedgerQuery, pageRequest: LedgerPageRequest): Flow<LedgerPage>
    fun observeWindow(query: LedgerQuery, request: LedgerWindowRequest): Flow<LedgerPage> =
        error("Live ledger windows are not supported by this repository")
    fun observeExpenseRanking(query: LedgerQuery, request: ExpenseRankingRequest): Flow<ExpenseRankingPage> =
        error("Expense ranking is not supported by this repository")
    fun observeSummary(query: LedgerQuery): Flow<LedgerSummary>
    fun observeBuckets(
        query: LedgerQuery,
        dimension: LedgerBucketDimension,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Flow<List<LedgerBucket>>
    fun observeSourceStatuses(): Flow<List<LedgerSourceStatus>>
    suspend fun findExpense(id: Long): ExpenseEntity?
}

data class LedgerWindowRequest(
    val anchor: LedgerCursor? = null,
    val limit: Int = LedgerPageRequest.DEFAULT_PAGE_SIZE
) {
    init {
        require(limit in 1..MAX_WINDOW_SIZE) {
            "Ledger window limit must be between 1 and $MAX_WINDOW_SIZE"
        }
    }

    companion object {
        const val MAX_WINDOW_SIZE = 300
    }
}

data class LedgerPage(
    val items: List<ExpenseEntity>,
    val newerCursor: LedgerCursor?,
    val olderCursor: LedgerCursor?,
    val requestedEndReached: Boolean
)

data class LedgerSummary(
    val recordCount: Int = 0,
    val spendingCny: Double = 0.0,
    val outflowCny: Double = 0.0,
    val incomeCny: Double = 0.0,
    val balanceCny: Double = 0.0,
    val regionNetTotals: Map<Region, Double> = emptyMap(),
    val pendingForeignRateCount: Int = 0
)

enum class LedgerBucketDimension {
    DAY,
    WEEK,
    MONTH,
    QUARTER,
    YEAR,
    CATEGORY,
    SUBCATEGORY,
    MERCHANT,
    SOURCE,
    CURRENCY
}

data class LedgerBucket(
    val key: String,
    val recordCount: Int,
    val spendingCny: Double,
    val outflowCny: Double,
    val incomeCny: Double,
    val startInclusive: Long? = null,
    val endExclusive: Long? = null,
    val pendingForeignRateCount: Int = 0,
    val subcategory: CategoryChoice? = null
)

data class LedgerSourceStatus(
    val source: SourceType,
    val recordCount: Int,
    val latestTimestamp: Long?
)
