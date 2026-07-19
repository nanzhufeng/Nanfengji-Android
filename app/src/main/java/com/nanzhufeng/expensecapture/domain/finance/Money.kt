package com.nanzhufeng.expensecapture.domain.finance

import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.domain.model.Region

object Money {
    fun currencyCode(region: Region): String {
        return when (region) {
            Region.CN -> "CNY"
            Region.HK -> "HKD"
            Region.US -> "USD"
        }
    }

    fun currencyLabel(region: Region): String {
        return when (region) {
            Region.CN -> "人民币"
            Region.HK -> "港币"
            Region.US -> "美元"
        }
    }
}

fun ExpenseEntity.netAmount(): Double = (amount - refundAmount.coerceAtLeast(0.0)).coerceAtLeast(0.0)

fun ExpenseEntity.cnyAmountOrNull(): Double? = resolvedCnyRateOrNull()?.let { netAmount() * it }

fun ExpenseEntity.originalCnyAmountOrNull(): Double? = resolvedCnyRateOrNull()?.let { amount * it }

fun ExpenseEntity.refundCnyAmountOrNull(): Double? =
    resolvedCnyRateOrNull()?.let { refundAmount.coerceAtLeast(0.0) * it }

private fun ExpenseEntity.resolvedCnyRateOrNull(): Double? {
    val rate = cnyRate ?: return null
    return rate.takeIf { it.isFinite() && it > 0.0 }
}
