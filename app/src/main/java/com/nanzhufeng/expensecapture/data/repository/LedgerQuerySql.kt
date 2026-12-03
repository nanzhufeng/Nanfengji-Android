package com.nanzhufeng.expensecapture.data.repository

import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteQuery
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerPageDirection
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerPageRequest
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerQuery
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerVisibility

internal data class LedgerSqlStatement(
    val sql: String,
    val arguments: List<Any?>
) {
    fun asRoomQuery(): SupportSQLiteQuery = SimpleSQLiteQuery(sql, arguments.toTypedArray())
}

internal object LedgerQuerySql {
    fun page(query: LedgerQuery, request: LedgerPageRequest): LedgerSqlStatement {
        val builder = WhereBuilder("SELECT * FROM expenses WHERE 1 = 1")
        builder.appendQuery(query)
        request.anchor?.let { cursor ->
            when (request.direction) {
                LedgerPageDirection.OLDER -> builder.append(
                    "(timestamp < ? OR (timestamp = ? AND id < ?))",
                    cursor.timestamp,
                    cursor.timestamp,
                    cursor.id
                )
                LedgerPageDirection.NEWER -> builder.append(
                    "(timestamp > ? OR (timestamp = ? AND id > ?))",
                    cursor.timestamp,
                    cursor.timestamp,
                    cursor.id
                )
            }
        }
        val order = when (request.direction) {
            LedgerPageDirection.OLDER -> "timestamp DESC, id DESC"
            LedgerPageDirection.NEWER -> "timestamp ASC, id ASC"
        }
        return builder.finish("ORDER BY $order LIMIT ?", request.limit + 1)
    }

    fun window(query: LedgerQuery, request: LedgerWindowRequest): LedgerSqlStatement {
        val builder = WhereBuilder("SELECT * FROM expenses WHERE 1 = 1")
        builder.appendQuery(query)
        request.anchor?.let { cursor ->
            builder.append(
                "(timestamp < ? OR (timestamp = ? AND id <= ?))",
                cursor.timestamp,
                cursor.timestamp,
                cursor.id
            )
        }
        return builder.finish("ORDER BY timestamp DESC, id DESC LIMIT ?", request.limit + 1)
    }

    /** Sort the full filtered ledger before LIMIT; never sort a chronological page in memory. */
    fun expenseRanking(query: LedgerQuery, request: ExpenseRankingRequest): LedgerSqlStatement {
        require(query.effectiveCategory == null) { "Expense ranking has no effective-category filter" }
        val builder = WhereBuilder("SELECT * FROM expenses WHERE 1 = 1")
        builder.appendQuery(query.copy(
            eventTypes = setOf(com.nanzhufeng.expensecapture.domain.model.EventType.EXPENSE),
            includedInSpending = true
        ))
        // Same locked-rate and net-spending semantics as LedgerQueryAggregation.
        builder.append("rateStatus = 'RESOLVED' AND cnyRate > 0 AND cnyRate <= 1.7976931348623157E308")
        builder.append("MAX(amount - MAX(refundAmount, 0), 0) > 0")
        val direction = if (request.sort == ExpenseRankingSort.HIGHEST_FIRST) "DESC" else "ASC"
        return builder.finish(
            "ORDER BY (MAX(amount - MAX(refundAmount, 0), 0) * cnyRate) $direction, timestamp DESC, id DESC LIMIT ? OFFSET ?",
            request.limit + 1, request.offset
        )
    }

    fun amountFacts(query: LedgerQuery): LedgerSqlStatement {
        val builder = WhereBuilder(
            "SELECT id, amount, refundAmount, timestamp, region, eventType, " +
                "includedInSpending, source, l1Category, currencyCode, cnyRate, rateStatus " +
                "FROM expenses WHERE 1 = 1"
        )
        builder.appendQuery(query)
        return builder.finish("ORDER BY timestamp DESC, id DESC")
    }

    fun categoryFacts(query: LedgerQuery): LedgerSqlStatement {
        val builder = WhereBuilder(
            "SELECT id, amount, refundAmount, timestamp, region, eventType, " +
                "includedInSpending, source, l1Category, l2Category, merchant, " +
                "normalizedMerchant, rawText, currencyCode, cnyRate, rateStatus " +
                "FROM expenses WHERE 1 = 1"
        )
        builder.appendQuery(query)
        return builder.finish("ORDER BY timestamp DESC, id DESC")
    }

    fun summary(query: LedgerQuery): LedgerSqlStatement {
        require(query.effectiveCategory == null) {
            "Effective-category summaries require category facts"
        }
        val builder = WhereBuilder(
            "SELECT region, currencyCode, cnyRate, rateStatus, eventType, includedInSpending, " +
                "SUM(MAX(amount - MAX(refundAmount, 0), 0)) AS netAmount, " +
                "COUNT(*) AS recordCount FROM expenses WHERE 1 = 1"
        )
        builder.appendQuery(query)
        return builder.finish(
            "GROUP BY region, currencyCode, cnyRate, rateStatus, eventType, includedInSpending"
        )
    }

    fun sourceStatuses(visibility: LedgerVisibility): LedgerSqlStatement = LedgerSqlStatement(
        sql = "SELECT source, COUNT(*) AS recordCount, MAX(timestamp) AS latestTimestamp " +
            "FROM expenses" + visibilityClause(visibility) + " GROUP BY source",
        arguments = emptyList()
    )

    fun rowsByIds(ids: List<Long>, visibility: LedgerVisibility): LedgerSqlStatement {
        require(ids.isNotEmpty()) { "At least one ledger id is required" }
        require(ids.size <= LedgerWindowRequest.MAX_WINDOW_SIZE) {
            "A ledger window cannot materialize more than ${LedgerWindowRequest.MAX_WINDOW_SIZE} rows"
        }
        return LedgerSqlStatement(
            sql = "SELECT * FROM expenses WHERE id IN (${ids.joinToString(", ") { "?" }})" +
                visibilityClause(visibility, prefix = " AND") + " " +
                "ORDER BY timestamp DESC, id DESC",
            arguments = ids
        )
    }

    private class WhereBuilder(initialSql: String) {
        private val sql = StringBuilder(initialSql)
        private val arguments = mutableListOf<Any?>()

        fun appendQuery(query: LedgerQuery) {
            if (query.visibility == LedgerVisibility.DEFAULT) {
                append("hiddenFromDefaultViews = 0")
            }
            query.startInclusive?.let { append("timestamp >= ?", it) }
            query.endExclusive?.let { append("timestamp < ?", it) }
            appendEnumSet("source", query.sources.map { it.name })
            appendEnumSet("l1Category", query.l1Categories.map { it.name })
            appendEnumSet("eventType", query.eventTypes.map { it.name })
            query.includedInSpending?.let { append("includedInSpending = ?", if (it) 1 else 0) }
            query.normalizedMerchant?.let { append("normalizedMerchant = ?", it) }
            query.searchText
                ?.trim()
                ?.takeIf(String::isNotEmpty)
                ?.let { searchText ->
                    val pattern = "%${escapeLike(searchText)}%"
                    append(
                        "(merchant LIKE ? ESCAPE '\\' OR normalizedMerchant LIKE ? ESCAPE '\\' " +
                            "OR COALESCE(userRemark, rawText, '') LIKE ? ESCAPE '\\' " +
                            "OR l2Category LIKE ? ESCAPE '\\' OR accountName LIKE ? ESCAPE '\\')",
                        pattern,
                        pattern,
                        pattern,
                        pattern,
                        pattern
                    )
                }
            appendEnumSet("region", query.regions.map { it.name })
            query.effectiveCategory?.let { category ->
                when (val child = query.effectiveSubcategory) {
                    null -> append(
                        "(l1Category = ? OR l1Category = 'OTHER_ABNORMAL' OR l2Category = '')",
                        category.name
                    )
                    // Unspecified children may belong to a parent inferred from a historical record.
                    "" -> Unit
                    else -> append("l1Category = ? AND l2Category = ?", category.name, child)
                }
            }
        }

        fun append(clause: String, vararg values: Any?) {
            sql.append(" AND ").append(clause)
            arguments.addAll(values)
        }

        fun finish(suffix: String, vararg values: Any?): LedgerSqlStatement {
            sql.append(' ').append(suffix)
            arguments.addAll(values)
            return LedgerSqlStatement(sql.toString(), arguments.toList())
        }

        private fun appendEnumSet(column: String, names: List<String>) {
            if (names.isEmpty()) return
            val stableNames = names.sorted()
            append("$column IN (${stableNames.joinToString(", ") { "?" }})", *stableNames.toTypedArray())
        }

        private fun escapeLike(value: String): String = value
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_")
    }

    private fun visibilityClause(visibility: LedgerVisibility, prefix: String = " WHERE"): String =
        if (visibility == LedgerVisibility.DEFAULT) "$prefix hiddenFromDefaultViews = 0" else ""
}
