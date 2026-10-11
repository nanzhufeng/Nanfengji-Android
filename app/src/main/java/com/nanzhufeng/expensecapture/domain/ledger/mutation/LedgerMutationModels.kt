package com.nanzhufeng.expensecapture.domain.ledger.mutation

import com.nanzhufeng.expensecapture.domain.finance.Money
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import java.util.Locale

fun imageImportMutationEventKey(event: ParsedExpenseEvent): String {
    val minute = event.timestamp / 60_000L
    val amount = String.format(Locale.US, "%.2f", event.amount)
    return "$minute:${event.normalizedMerchant.length}:${event.normalizedMerchant}:$amount:${event.currencyCode}:${event.eventType.name}"
}

sealed interface LedgerMutationResult {
    val expenseId: Long?

    data class Created(override val expenseId: Long) : LedgerMutationResult
    data class Updated(override val expenseId: Long) : LedgerMutationResult
    data class Deleted(
        override val expenseId: Long,
        val detachedScreenshotCount: Int,
        val detachedNotificationCount: Int
    ) : LedgerMutationResult
    data class Duplicate(override val expenseId: Long) : LedgerMutationResult
    data class Rejected(val reason: String) : LedgerMutationResult {
        override val expenseId: Long? = null

        init {
            require(reason.isNotBlank()) { "流水变更拒绝原因不能为空" }
        }
    }
}

enum class AutomaticEventPolicy {
    STANDARD_WINDOW,
    SCREENSHOT_WINDOW,
    SCREENSHOT_ORDER_TIME,
    PROVEN_DISTINCT_ORDER
}

data class ExpenseEditorDraft(
    val expenseId: Long?,
    val amount: Double,
    val merchant: String,
    val userRemark: String,
    val l1Category: L1Category,
    val l2Category: String,
    val region: Region,
    val timestamp: Long,
    val source: SourceType,
    val eventType: EventType,
    val hiddenFromDefaultViews: Boolean = false
) {
    companion object {
        fun newManual(now: Long, l2Category: String): ExpenseEditorDraft = ExpenseEditorDraft(
            expenseId = null,
            amount = 0.0,
            merchant = "手动消费",
            userRemark = "",
            l1Category = L1Category.FOOD,
            l2Category = l2Category,
            region = Region.CN,
            timestamp = now,
            source = SourceType.MANUAL,
            eventType = EventType.EXPENSE,
            hiddenFromDefaultViews = false
        )
    }
}

/** CSV/XLSX 已解析且通过行级校验的标准写入草稿，不携带 Room 主键。 */
data class ImportedExpenseDraft(
    val amount: Double,
    val refundAmount: Double = 0.0,
    val refundNote: String = "",
    val refundUpdatedAt: Long? = null,
    val merchant: String,
    val normalizedMerchant: String,
    val rawText: String,
    val userRemark: String? = null,
    val l1Category: L1Category,
    val l2Category: String,
    val region: Region,
    val currencyCode: String = Money.currencyCode(region),
    val accountName: String = "",
    val importEvidence: String = "",
    val timestamp: Long,
    val source: SourceType,
    val confidence: Double,
    val userCorrected: Boolean = false,
    val eventType: EventType,
    val includedInSpending: Boolean = eventType.includedInSpending,
    val dedupGroupId: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt,
    val cnyRate: Double? = null,
    val rateReferenceEpochDay: Long? = null,
    val rateSource: String? = null,
    val rateStatus: String? = null
)

data class ImageImportMutationResult(
    val insertedCount: Int,
    val removedCount: Int,
    val preservedCorrectedCount: Int,
    val insertedEventKeys: List<String> = emptyList()
)

data class SubscriptionOccurrenceDraft(
    val planId: Long,
    val periodKey: String,
    val scheduledAt: Long,
    val amount: Double,
    val merchant: String,
    val normalizedMerchant: String,
    val rawText: String,
    val userRemark: String,
    val l1Category: L1Category,
    val l2Category: String,
    val region: Region,
    val currencyCode: String,
    val accountName: String,
    val planKey: String
)
