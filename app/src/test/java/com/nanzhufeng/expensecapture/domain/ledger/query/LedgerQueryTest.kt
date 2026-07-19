package com.nanzhufeng.expensecapture.domain.ledger.query

import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerQueryTest {
    @Test
    fun emptyQueryKeepsEveryFilterOpenAndUsesStableNewestFirstOrder() {
        val query = LedgerQuery()

        assertNull(query.startInclusive)
        assertNull(query.endExclusive)
        assertTrue(query.sources.isEmpty())
        assertTrue(query.l1Categories.isEmpty())
        assertTrue(query.eventTypes.isEmpty())
        assertNull(query.includedInSpending)
        assertNull(query.normalizedMerchant)
        assertTrue(query.regions.isEmpty())
        assertNull(query.effectiveCategory)
        assertEquals(LedgerSort.NEWEST_FIRST, query.sort)
    }

    @Test
    fun queryCarriesEverySupportedReadFilterWithoutChangingIt() {
        val query = LedgerQuery(
            startInclusive = 100L,
            endExclusive = 200L,
            sources = setOf(SourceType.ALIPAY, SourceType.WECHAT_PAY),
            l1Categories = setOf(L1Category.FOOD),
            eventTypes = setOf(EventType.EXPENSE, EventType.REFUND),
            includedInSpending = true,
            normalizedMerchant = "测试商户",
            regions = setOf(Region.CN, Region.HK),
            effectiveCategory = L1Category.FOOD
        )

        assertEquals(100L, query.startInclusive)
        assertEquals(200L, query.endExclusive)
        assertEquals(setOf(SourceType.ALIPAY, SourceType.WECHAT_PAY), query.sources)
        assertEquals(setOf(L1Category.FOOD), query.l1Categories)
        assertEquals(setOf(EventType.EXPENSE, EventType.REFUND), query.eventTypes)
        assertEquals(true, query.includedInSpending)
        assertEquals("测试商户", query.normalizedMerchant)
        assertEquals(setOf(Region.CN, Region.HK), query.regions)
        assertEquals(L1Category.FOOD, query.effectiveCategory)
    }

    @Test
    fun pageRequestDefaultsToFiftyOlderRowsFromTheBeginning() {
        val request = LedgerPageRequest()

        assertEquals(50, request.limit)
        assertNull(request.anchor)
        assertEquals(LedgerPageDirection.OLDER, request.direction)
    }

    @Test
    fun pageRequestAcceptsBoundaryLimitsAndBidirectionalCursor() {
        val cursor = LedgerCursor(timestamp = 500L, id = 9L)

        assertEquals(1, LedgerPageRequest(limit = 1).limit)
        assertEquals(
            LedgerPageRequest(limit = 50, anchor = cursor, direction = LedgerPageDirection.NEWER),
            LedgerPageRequest(limit = 50, anchor = cursor, direction = LedgerPageDirection.NEWER)
        )
    }

    @Test
    fun pageRequestRejectsLimitsOutsideOneToFifty() {
        assertThrows(IllegalArgumentException::class.java) { LedgerPageRequest(limit = 0) }
        assertThrows(IllegalArgumentException::class.java) { LedgerPageRequest(limit = 51) }
    }

    @Test
    fun newerPageRequiresAnAnchor() {
        assertThrows(IllegalArgumentException::class.java) {
            LedgerPageRequest(direction = LedgerPageDirection.NEWER)
        }
    }
}
