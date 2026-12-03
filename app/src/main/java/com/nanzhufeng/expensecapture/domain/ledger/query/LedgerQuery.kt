package com.nanzhufeng.expensecapture.domain.ledger.query

import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType

data class LedgerQuery(
    val startInclusive: Long? = null,
    val endExclusive: Long? = null,
    val sources: Set<SourceType> = emptySet(),
    val l1Categories: Set<L1Category> = emptySet(),
    val eventTypes: Set<EventType> = emptySet(),
    val includedInSpending: Boolean? = null,
    val normalizedMerchant: String? = null,
    val searchText: String? = null,
    val regions: Set<Region> = emptySet(),
    val effectiveCategory: L1Category? = null,
    /** 仅由 [PrivateLedgerAccessController] 注入，界面筛选不得自行绕过。 */
    val visibility: LedgerVisibility = LedgerVisibility.DEFAULT,
    val sort: LedgerSort = LedgerSort.NEWEST_FIRST,
    /** Exact subcategory within [effectiveCategory]. Empty means this record has no reliable subcategory. */
    val effectiveSubcategory: String? = null
) {
    init {
        require(effectiveSubcategory == null || effectiveCategory != null)
    }
}

enum class LedgerVisibility {
    /** 默认应用视图：排除用户从列表移除的流水。 */
    DEFAULT,
    /** 已完成私密账单验证后的临时完整视图。 */
    FULL
}

enum class LedgerSort {
    NEWEST_FIRST
}

data class LedgerCursor(
    val timestamp: Long,
    val id: Long
)

enum class LedgerPageDirection {
    OLDER,
    NEWER
}

data class LedgerPageRequest(
    val limit: Int = DEFAULT_PAGE_SIZE,
    val anchor: LedgerCursor? = null,
    val direction: LedgerPageDirection = LedgerPageDirection.OLDER
) {
    init {
        require(limit in 1..MAX_PAGE_SIZE) {
            "Ledger page limit must be between 1 and $MAX_PAGE_SIZE"
        }
        require(direction != LedgerPageDirection.NEWER || anchor != null) {
            "A newer-page request requires an anchor cursor"
        }
    }

    companion object {
        const val DEFAULT_PAGE_SIZE = 50
        const val MAX_PAGE_SIZE = 50
    }
}
