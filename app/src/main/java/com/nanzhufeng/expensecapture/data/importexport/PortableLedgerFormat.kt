package com.nanzhufeng.expensecapture.data.importexport

import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.domain.finance.netAmount
import com.nanzhufeng.expensecapture.domain.model.CategoryChoice
import java.util.Locale

object PortableLedgerFormat {
    const val legacySchemaVersion = "1"
    const val remarkSchemaVersion = "2"
    const val schemaVersion = "3"

    val legacyHeaders = listOf(
        "schemaVersion", "timestamp", "amount", "refundAmount", "netAmount",
        "currencyCode", "accountName", "merchant", "normalizedMerchant", "rawText",
        "l1Category", "l2Category", "region", "source", "eventType",
        "includedInSpending", "refundNote", "userCorrected", "importEvidence"
    )
    val remarkHeaders = legacyHeaders + listOf("userRemarkSet", "userRemark")
    val headers = remarkHeaders + listOf("cnyRate", "rateReferenceEpochDay", "rateSource", "rateStatus")

    fun supports(version: String): Boolean = version in setOf(legacySchemaVersion, remarkSchemaVersion, schemaVersion)

    fun row(expense: ExpenseEntity): List<String> {
        val category = CategoryChoice(expense.l1Category, expense.l2Category)
        val userRemark = OptionalTextFieldContract.encode(expense.userRemark)
        return listOf(
            schemaVersion,
            expense.timestamp.toString(),
            amount(expense.amount),
            amount(expense.refundAmount),
        // 净额仅用于审计展示；回导时主金额仍以 amount 为准。
        amount(expense.netAmount()),
        expense.currencyCode,
        expense.accountName,
        expense.merchant,
        expense.normalizedMerchant,
        expense.rawText,
        if (category.l1.label != category.l1.defaultLabel || category.l1.name.startsWith("CUSTOM:")) category.l1.name else category.l1.label,
        category.l2,
        expense.region.name,
        expense.source.name,
        expense.eventType.name,
        expense.includedInSpending.toString(),
        expense.refundNote,
        expense.userCorrected.toString(),
            expense.importEvidence,
            userRemark.isSet.toString(),
            userRemark.value,
            expense.cnyRate?.toString().orEmpty(),
            expense.rateReferenceEpochDay?.toString().orEmpty(),
            expense.rateSource?.name.orEmpty(),
            expense.rateStatus.name
        )
    }

    private fun amount(value: Double): String = "%.2f".format(Locale.US, value)
}
