package com.nanzhufeng.expensecapture.ui.presentation

import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.domain.finance.netAmount
import com.nanzhufeng.expensecapture.domain.ledger.LedgerRemarkPolicy
import com.nanzhufeng.expensecapture.domain.model.CategoryChoice
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.displayLabel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class LedgerItemPresentation(
    val category: CategoryChoice,
    val title: String,
    val metaLine: String,
    val amountText: String,
    val refundSummary: String?
)

fun ExpenseEntity.toLedgerItemPresentation(
    zoneId: ZoneId = ZoneId.systemDefault()
): LedgerItemPresentation {
    val category = LedgerRemarkPolicy.displayCategoryFor(this)
    val remark = LedgerRemarkPolicy.resolve(this, category).ifBlank { null }
    val metaLine = listOfNotNull(
        source.displayLabel(),
        region.currencyCode(),
        Instant.ofEpochMilli(timestamp).atZone(zoneId).format(LEDGER_DATE_FORMATTER),
        remark
    ).joinToString(" · ")
    val hasRefund = refundAmount > 0.0
    return LedgerItemPresentation(
        category = category,
        title = LedgerRemarkPolicy.title(this, category),
        metaLine = metaLine,
        amountText = MoneyText.plain(if (hasRefund) netAmount() else amount),
        refundSummary = if (hasRefund) {
            "原 ${MoneyText.plain(amount)} / 退 ${MoneyText.plain(refundAmount)}"
        } else {
            null
        }
    )
}

private fun Region.currencyCode(): String = when (this) {
    Region.CN -> "CNY"
    Region.US -> "USD"
    Region.HK -> "HKD"
}

private val LEDGER_DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm")
