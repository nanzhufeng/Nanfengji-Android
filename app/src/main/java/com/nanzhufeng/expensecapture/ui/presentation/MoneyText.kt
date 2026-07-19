package com.nanzhufeng.expensecapture.ui.presentation

import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

/** 只负责用户可见金额；协议、去重键和备份字段不得调用。 */
object MoneyText {
    fun plain(
        amount: Double,
        grouping: Boolean = true,
        zeroAsBlank: Boolean = false
    ): String {
        if (zeroAsBlank && isDisplayZero(amount)) return ""
        return decimal(normalizeDisplayZero(amount), grouping)
    }

    fun cny(amount: Double, grouping: Boolean = true): String =
        currency(amount, currencyCode = "CNY", grouping = grouping)

    fun currency(
        amount: Double,
        currencyCode: String,
        grouping: Boolean = true
    ): String {
        val normalized = normalizeDisplayZero(amount)
        val sign = if (normalized < 0.0) "-" else ""
        val marker = when (currencyCode.trim().uppercase(Locale.ROOT)) {
            "CNY", "RMB" -> "¥"
            "HKD" -> "HK$"
            "USD" -> "US$"
            else -> "${currencyCode.trim().uppercase(Locale.ROOT)} "
        }
        return "$sign$marker${decimal(abs(normalized), grouping)}"
    }

    fun editable(amount: Double): String = plain(amount, grouping = false, zeroAsBlank = true)

    private fun decimal(amount: Double, grouping: Boolean): String =
        DecimalFormat(
            if (grouping) "#,##0.00" else "0.00",
            DecimalFormatSymbols.getInstance(Locale.US)
        ).apply {
            roundingMode = RoundingMode.HALF_UP
            isGroupingUsed = grouping
        }.format(amount)

    private fun normalizeDisplayZero(amount: Double): Double = if (isDisplayZero(amount)) 0.0 else amount

    private fun isDisplayZero(amount: Double): Boolean = abs(amount) < 0.005
}
