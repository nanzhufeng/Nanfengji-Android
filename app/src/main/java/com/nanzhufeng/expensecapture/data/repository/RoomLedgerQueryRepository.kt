package com.nanzhufeng.expensecapture.data.repository

import com.nanzhufeng.expensecapture.data.db.ExpenseDao
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.db.LedgerAmountFact
import com.nanzhufeng.expensecapture.data.db.LedgerCategoryFact
import com.nanzhufeng.expensecapture.data.db.LedgerSourceStatusRow
import com.nanzhufeng.expensecapture.data.db.LedgerSummaryRow
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerCursor
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerPageDirection
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerPageRequest
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerQuery
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerVisibility
import java.time.ZoneId
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

internal interface LedgerQueryDataSource {
    fun observePage(statement: LedgerSqlStatement): Flow<List<ExpenseEntity>>
    fun observeAmountFacts(statement: LedgerSqlStatement): Flow<List<LedgerAmountFact>>
    fun observeCategoryFacts(statement: LedgerSqlStatement): Flow<List<LedgerCategoryFact>>
    fun observeSummary(statement: LedgerSqlStatement): Flow<List<LedgerSummaryRow>>
    fun observeSourceStatuses(): Flow<List<LedgerSourceStatusRow>>
    fun observeSourceStatuses(statement: LedgerSqlStatement): Flow<List<LedgerSourceStatusRow>> =
        observeSourceStatuses()
    fun observeRowsByIds(ids: List<Long>): Flow<List<ExpenseEntity>>
    fun observeRowsByIds(statement: LedgerSqlStatement): Flow<List<ExpenseEntity>> =
        observeRowsByIds(statement.arguments.filterIsInstance<Long>())
    suspend fun findById(id: Long): ExpenseEntity?
}

private class RoomLedgerQueryDataSource(
    private val dao: ExpenseDao
) : LedgerQueryDataSource {
    override fun observePage(statement: LedgerSqlStatement): Flow<List<ExpenseEntity>> =
        dao.observeLedgerPage(statement.asRoomQuery())

    override fun observeAmountFacts(statement: LedgerSqlStatement): Flow<List<LedgerAmountFact>> =
        dao.observeLedgerAmountFacts(statement.asRoomQuery())

    override fun observeCategoryFacts(statement: LedgerSqlStatement): Flow<List<LedgerCategoryFact>> =
        dao.observeLedgerCategoryFacts(statement.asRoomQuery())

    override fun observeSummary(statement: LedgerSqlStatement): Flow<List<LedgerSummaryRow>> =
        dao.observeLedgerSummary(statement.asRoomQuery())

    override fun observeSourceStatuses(): Flow<List<LedgerSourceStatusRow>> = dao.observeLedgerSourceStatuses()

    override fun observeSourceStatuses(statement: LedgerSqlStatement): Flow<List<LedgerSourceStatusRow>> =
        dao.observeLedgerSourceStatusesQuery(statement.asRoomQuery())

    override fun observeRowsByIds(ids: List<Long>): Flow<List<ExpenseEntity>> =
        dao.observeLedgerPage(LedgerQuerySql.rowsByIds(ids, LedgerVisibility.DEFAULT).asRoomQuery())

    override fun observeRowsByIds(statement: LedgerSqlStatement): Flow<List<ExpenseEntity>> =
        dao.observeLedgerPage(statement.asRoomQuery())

    override suspend fun findById(id: Long): ExpenseEntity? = dao.findById(id)
}

@OptIn(ExperimentalCoroutinesApi::class)
class RoomLedgerQueryRepository internal constructor(
    private val dataSource: LedgerQueryDataSource,
    private val computationDispatcher: CoroutineDispatcher,
    private val visibility: StateFlow<LedgerVisibility> = MutableStateFlow(LedgerVisibility.DEFAULT)
) : LedgerQueryRepository {
    constructor(
        expenseDao: ExpenseDao,
        computationDispatcher: CoroutineDispatcher = Dispatchers.Default,
        visibility: StateFlow<LedgerVisibility> = MutableStateFlow(LedgerVisibility.DEFAULT)
    ) : this(
        dataSource = RoomLedgerQueryDataSource(expenseDao),
        computationDispatcher = computationDispatcher,
        visibility = visibility
    )

    override fun observePage(
        query: LedgerQuery,
        pageRequest: LedgerPageRequest
    ): Flow<LedgerPage> = observeWithVisibility(query) { scopedQuery ->
        observePageFor(scopedQuery, pageRequest)
    }

    private fun observePageFor(query: LedgerQuery, pageRequest: LedgerPageRequest): Flow<LedgerPage> = if (query.effectiveCategory == null) {
        dataSource.observePage(LedgerQuerySql.page(query, pageRequest)).map { rows ->
            buildPage(rows, pageRequest)
        }
    } else {
        observeEffectiveCategoryPage(query, pageRequest)
    }

    override fun observeWindow(
        query: LedgerQuery,
        request: LedgerWindowRequest
    ): Flow<LedgerPage> = observeWithVisibility(query) { scopedQuery ->
        observeWindowFor(scopedQuery, request)
    }

    private fun observeWindowFor(query: LedgerQuery, request: LedgerWindowRequest): Flow<LedgerPage> = if (query.effectiveCategory == null) {
        dataSource.observePage(LedgerQuerySql.window(query, request)).map { rows ->
            buildWindow(rows, request)
        }
    } else {
        observeEffectiveCategoryWindow(query, request)
    }

    override fun observeExpenseRanking(
        query: LedgerQuery,
        request: ExpenseRankingRequest
    ): Flow<ExpenseRankingPage> = observeWithVisibility(query) { scopedQuery ->
        dataSource.observePage(LedgerQuerySql.expenseRanking(scopedQuery, request)).map { rows ->
            ExpenseRankingPage(items = rows.take(request.limit), hasNext = rows.size > request.limit)
        }
    }

    override fun observeSummary(query: LedgerQuery): Flow<LedgerSummary> = observeWithVisibility(query) { scopedQuery ->
        observeSummaryFor(scopedQuery)
    }

    private fun observeSummaryFor(query: LedgerQuery): Flow<LedgerSummary> =
        if (query.effectiveCategory == null) {
            dataSource.observeSummary(LedgerQuerySql.summary(query)).map { rows ->
                withContext(computationDispatcher) { LedgerQueryAggregation.summary(rows) }
            }
        } else {
            dataSource.observeCategoryFacts(LedgerQuerySql.categoryFacts(query)).map { facts ->
                withContext(computationDispatcher) {
                    LedgerQueryAggregation.summaryFromCategoryFacts(
                        LedgerQueryAggregation.filterEffectiveCategory(
                            facts,
                            requireNotNull(query.effectiveCategory),
                            query.effectiveSubcategory
                        )
                    )
                }
            }
        }

    override fun observeBuckets(
        query: LedgerQuery,
        dimension: LedgerBucketDimension,
        zoneId: ZoneId
    ): Flow<List<LedgerBucket>> = observeWithVisibility(query) { scopedQuery ->
        observeBucketsFor(scopedQuery, dimension, zoneId)
    }

    private fun observeBucketsFor(
        query: LedgerQuery,
        dimension: LedgerBucketDimension,
        zoneId: ZoneId
    ): Flow<List<LedgerBucket>> {
        val needsCategoryFacts = dimension == LedgerBucketDimension.CATEGORY ||
            dimension == LedgerBucketDimension.SUBCATEGORY ||
            dimension == LedgerBucketDimension.MERCHANT || query.effectiveCategory != null
        return if (needsCategoryFacts) {
            dataSource.observeCategoryFacts(LedgerQuerySql.categoryFacts(query)).map { rawFacts ->
                withContext(computationDispatcher) {
                    val facts = query.effectiveCategory?.let { category ->
                        LedgerQueryAggregation.filterEffectiveCategory(rawFacts, category, query.effectiveSubcategory)
                    } ?: rawFacts
                    LedgerQueryAggregation.buckets(facts, dimension, zoneId)
                }
            }
        } else {
            dataSource.observeAmountFacts(LedgerQuerySql.amountFacts(query)).map { facts ->
                withContext(computationDispatcher) {
                    LedgerQueryAggregation.amountBuckets(facts, dimension, zoneId)
                }
            }
        }
    }

    override fun observeSourceStatuses(): Flow<List<LedgerSourceStatus>> =
        visibility.flatMapLatest { activeVisibility ->
            dataSource.observeSourceStatuses(LedgerQuerySql.sourceStatuses(activeVisibility))
        }.map { rows ->
            rows.map { row -> LedgerSourceStatus(row.source, row.recordCount, row.latestTimestamp) }
        }

    override suspend fun findExpense(id: Long): ExpenseEntity? = dataSource.findById(id)?.takeIf {
        visibility.value == LedgerVisibility.FULL || !it.hiddenFromDefaultViews
    }

    private fun observeEffectiveCategoryPage(
        query: LedgerQuery,
        request: LedgerPageRequest
    ): Flow<LedgerPage> = dataSource
        .observeCategoryFacts(LedgerQuerySql.categoryFacts(query))
        .map { facts ->
            withContext(computationDispatcher) {
                selectEffectivePage(
                    facts = LedgerQueryAggregation.filterEffectiveCategory(
                        facts,
                        requireNotNull(query.effectiveCategory),
                        query.effectiveSubcategory
                    ),
                    request = request
                )
            }
        }
        .flatMapLatest { selection -> materializeSelection(selection, query.visibility) }

    private fun observeEffectiveCategoryWindow(
        query: LedgerQuery,
        request: LedgerWindowRequest
    ): Flow<LedgerPage> = dataSource
        .observeCategoryFacts(LedgerQuerySql.categoryFacts(query))
        .map { facts ->
            withContext(computationDispatcher) {
                val scoped = request.anchor?.let { anchor ->
                    facts.filter { fact ->
                        fact.timestamp < anchor.timestamp ||
                            (fact.timestamp == anchor.timestamp && fact.id <= anchor.id)
                    }
                } ?: facts
                val selected = LedgerQueryAggregation.filterEffectiveCategory(
                    scoped,
                    requireNotNull(query.effectiveCategory),
                    query.effectiveSubcategory
                ).take(request.limit + 1)
                PageSelection(
                    ids = selected.take(request.limit).map(LedgerCategoryFact::id),
                    endReached = selected.size <= request.limit
                )
            }
        }
        .flatMapLatest { selection -> materializeSelection(selection, query.visibility) }

    private fun selectEffectivePage(
        facts: List<LedgerCategoryFact>,
        request: LedgerPageRequest
    ): PageSelection {
        val scoped = request.anchor?.let { anchor ->
            facts.filter { fact ->
                when (request.direction) {
                    LedgerPageDirection.OLDER ->
                        fact.timestamp < anchor.timestamp ||
                            (fact.timestamp == anchor.timestamp && fact.id < anchor.id)
                    LedgerPageDirection.NEWER ->
                        fact.timestamp > anchor.timestamp ||
                            (fact.timestamp == anchor.timestamp && fact.id > anchor.id)
                }
            }
        } ?: facts
        val scanOrder = when (request.direction) {
            LedgerPageDirection.OLDER -> scoped
            LedgerPageDirection.NEWER -> scoped.asReversed()
        }
        val selected = scanOrder.take(request.limit + 1)
        val visible = selected.take(request.limit).let { page ->
            if (request.direction == LedgerPageDirection.NEWER) page.asReversed() else page
        }
        return PageSelection(
            ids = visible.map(LedgerCategoryFact::id),
            endReached = selected.size <= request.limit
        )
    }

    private fun buildPage(rows: List<ExpenseEntity>, request: LedgerPageRequest): LedgerPage {
        val visible = rows.take(request.limit).let { page ->
            if (request.direction == LedgerPageDirection.NEWER) page.asReversed() else page
        }
        return buildPageFromVisible(visible, rows.size <= request.limit)
    }

    private fun buildWindow(rows: List<ExpenseEntity>, request: LedgerWindowRequest): LedgerPage =
        buildPageFromVisible(rows.take(request.limit), rows.size <= request.limit)

    private fun materializeSelection(
        selection: PageSelection,
        visibility: LedgerVisibility
    ): Flow<LedgerPage> =
        if (selection.ids.isEmpty()) {
            flowOf(LedgerPage(emptyList(), null, null, selection.endReached))
        } else {
            dataSource.observeRowsByIds(LedgerQuerySql.rowsByIds(selection.ids, visibility)).map { rows ->
                val byId = rows.associateBy(ExpenseEntity::id)
                check(selection.ids.all(byId::containsKey)) {
                    "Ledger query materialization lost one or more selected rows"
                }
                buildPageFromVisible(
                    visible = selection.ids.map(byId::getValue),
                    endReached = selection.endReached
                )
            }
        }

    private fun buildPageFromVisible(
        visible: List<ExpenseEntity>,
        endReached: Boolean
    ): LedgerPage = LedgerPage(
        items = visible,
        newerCursor = visible.firstOrNull()?.toCursor(),
        olderCursor = visible.lastOrNull()?.toCursor(),
        requestedEndReached = endReached
    )

    private fun ExpenseEntity.toCursor(): LedgerCursor = LedgerCursor(timestamp, id)

    private data class PageSelection(
        val ids: List<Long>,
        val endReached: Boolean
    )

    private fun <T> observeWithVisibility(
        query: LedgerQuery,
        block: (LedgerQuery) -> Flow<T>
    ): Flow<T> = visibility.flatMapLatest { activeVisibility ->
        block(query.copy(visibility = activeVisibility))
    }
}
