package com.nanzhufeng.expensecapture.domain.engine

import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import kotlin.math.abs

object DedupEngine {
    private const val TIME_WINDOW_MS = 10 * 60 * 1000L
    private const val AMOUNT_TOLERANCE = 0.01

    fun isDuplicate(a: ParsedExpenseEvent, b: ParsedExpenseEvent): Boolean {
        if (a.eventType != EventType.EXPENSE || b.eventType != EventType.EXPENSE) return false
        if (abs(a.amount - b.amount) > AMOUNT_TOLERANCE) return false
        if (abs(a.timestamp - b.timestamp) > TIME_WINDOW_MS) return false

        val left = a.normalizedMerchant.trim()
        val right = b.normalizedMerchant.trim()
        if (left.isBlank() || right.isBlank()) return false
        if (left == right) return true
        if (left.length < 2 || right.length < 2) return false
        return left.contains(right) || right.contains(left)
    }
}
