package com.nanzhufeng.expensecapture.data.repository

import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerCursor
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerPageDirection
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerPageRequest
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerQuery
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerVisibility
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerQuerySqlTest {
    @Test
    fun pageBindsEveryFilterInsteadOfEmbeddingValuesInSql() {
        val statement = LedgerQuerySql.page(
            query = LedgerQuery(
                startInclusive = 100L,
                endExclusive = 900L,
                sources = setOf(SourceType.WECHAT_PAY, SourceType.ALIPAY),
                l1Categories = setOf(L1Category.TRANSPORT, L1Category.FOOD),
                eventTypes = setOf(EventType.INCOME, EventType.EXPENSE),
                includedInSpending = true,
                normalizedMerchant = "危险'商户?",
                searchText = "牛肉丸%_",
                regions = setOf(Region.HK, Region.CN)
            ),
            request = LedgerPageRequest(limit = 12)
        )

        assertTrue(statement.sql.startsWith("SELECT * FROM expenses WHERE 1 = 1"))
        assertTrue(statement.sql.contains("timestamp >= ?"))
        assertTrue(statement.sql.contains("timestamp < ?"))
        assertTrue(statement.sql.contains("source IN (?, ?)"))
        assertTrue(statement.sql.contains("l1Category IN (?, ?)"))
        assertTrue(statement.sql.contains("eventType IN (?, ?)"))
        assertTrue(statement.sql.contains("includedInSpending = ?"))
        assertTrue(statement.sql.contains("normalizedMerchant = ?"))
        assertTrue(statement.sql.contains("merchant LIKE ? ESCAPE '\\'"))
        assertTrue(statement.sql.contains("normalizedMerchant LIKE ? ESCAPE '\\'"))
        assertTrue(
            "搜索必须与列表备注展示一致：新版备注为空缺时回退历史 rawText",
            statement.sql.contains("COALESCE(userRemark, rawText, '') LIKE ? ESCAPE '\\'")
        )
        assertFalse(statement.sql.contains("牛肉丸"))
        assertTrue(statement.sql.contains("region IN (?, ?)"))
        assertFalse(statement.sql.contains("危险"))
        assertEquals(
            listOf(
                100L,
                900L,
                "ALIPAY",
                "WECHAT_PAY",
                "FOOD",
                "TRANSPORT",
                "EXPENSE",
                "INCOME",
                1,
                "危险'商户?",
                "%牛肉丸\\%\\_%",
                "%牛肉丸\\%\\_%",
                "%牛肉丸\\%\\_%",
                "%牛肉丸\\%\\_%",
                "%牛肉丸\\%\\_%",
                "CN",
                "HK",
                13
            ),
            statement.arguments
        )
    }

    @Test
    fun firstPageUsesStableNewestFirstOrderAndOneLookaheadRow() {
        val statement = LedgerQuerySql.page(LedgerQuery(), LedgerPageRequest(limit = 50))

        assertTrue(statement.sql.endsWith("ORDER BY timestamp DESC, id DESC LIMIT ?"))
        assertEquals(listOf(51), statement.arguments)
    }

    @Test
    fun olderPageUsesStrictTimestampAndIdCursor() {
        val statement = LedgerQuerySql.page(
            LedgerQuery(),
            LedgerPageRequest(
                limit = 20,
                anchor = LedgerCursor(timestamp = 500L, id = 9L),
                direction = LedgerPageDirection.OLDER
            )
        )

        assertTrue(statement.sql.contains("(timestamp < ? OR (timestamp = ? AND id < ?))"))
        assertTrue(statement.sql.endsWith("ORDER BY timestamp DESC, id DESC LIMIT ?"))
        assertEquals(
            listOf("Long", "Long", "Long", "Integer"),
            statement.arguments.map { it?.javaClass?.simpleName }
        )
        assertEquals(listOf<Any>(500L, 500L, 9L, 21), statement.arguments)
    }

    @Test
    fun liveWindowIncludesItsStableAnchorAndKeepsDescendingOrder() {
        val statement = LedgerQuerySql.window(
            LedgerQuery(),
            LedgerWindowRequest(
                anchor = LedgerCursor(timestamp = 200L, id = 9L),
                limit = 50
            )
        )

        assertTrue(statement.sql.contains("(timestamp < ? OR (timestamp = ? AND id <= ?))"))
        assertTrue(statement.sql.endsWith("ORDER BY timestamp DESC, id DESC LIMIT ?"))
        assertEquals(listOf<Any>(200L, 200L, 9L, 51), statement.arguments)
    }

    @Test
    fun newerPageScansAscendingSoRepositoryCanRestoreNewestFirst() {
        val statement = LedgerQuerySql.page(
            LedgerQuery(),
            LedgerPageRequest(
                limit = 20,
                anchor = LedgerCursor(timestamp = 500L, id = 9L),
                direction = LedgerPageDirection.NEWER
            )
        )

        assertTrue(statement.sql.contains("(timestamp > ? OR (timestamp = ? AND id > ?))"))
        assertTrue(statement.sql.endsWith("ORDER BY timestamp ASC, id ASC LIMIT ?"))
        assertEquals(
            listOf("Long", "Long", "Long", "Integer"),
            statement.arguments.map { it?.javaClass?.simpleName }
        )
        assertEquals(listOf<Any>(500L, 500L, 9L, 21), statement.arguments)
    }

    @Test
    fun effectiveCategoryOnlyNarrowsCandidatesAndDoesNotCopyClassifierKeywords() {
        val statement = LedgerQuerySql.categoryFacts(
            LedgerQuery(effectiveCategory = L1Category.FOOD)
        )

        assertTrue(
            statement.sql.contains(
                "(l1Category = ? OR l1Category = 'OTHER_ABNORMAL' OR l2Category = '')"
            )
        )
        assertEquals(listOf("FOOD"), statement.arguments)
        assertFalse(statement.sql.contains("奶茶"))
        assertFalse(statement.sql.contains("外卖"))
        assertTrue(statement.sql.startsWith("SELECT id, amount, refundAmount"))
    }

    @Test
    fun summaryGroupsRawNetAmountsByRateSnapshotAndLedgerSemantics() {
        val statement = LedgerQuerySql.summary(
            LedgerQuery(startInclusive = 10L, endExclusive = 20L)
        )

        assertTrue(
            statement.sql.contains(
                "GROUP BY region, currencyCode, cnyRate, rateStatus, eventType, includedInSpending"
            )
        )
        assertTrue(statement.sql.contains("SUM(MAX(amount - MAX(refundAmount, 0), 0))"))
        assertEquals(listOf(10L, 20L), statement.arguments)
    }

    @Test
    fun rowsByIdsBindsOnlyTheRequestedStablePage() {
        val statement = LedgerQuerySql.rowsByIds(listOf(8L, 5L, 3L), LedgerVisibility.DEFAULT)

        assertEquals(
            "SELECT * FROM expenses WHERE id IN (?, ?, ?) AND hiddenFromDefaultViews = 0 ORDER BY timestamp DESC, id DESC",
            statement.sql
        )
        assertEquals(listOf(8L, 5L, 3L), statement.arguments)
    }

    @Test
    fun fullViewIntentionallyOmitsTheHiddenPredicate() {
        val statement = LedgerQuerySql.summary(LedgerQuery(visibility = LedgerVisibility.FULL))

        assertFalse(statement.sql.contains("hiddenFromDefaultViews"))
    }
}
