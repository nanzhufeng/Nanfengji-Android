package com.nanzhufeng.expensecapture.domain.model

enum class EventType(val includedInSpending: Boolean) {
    EXPENSE(true),
    REPAYMENT(false),
    REFUND(false),
    TRANSFER(false),
    INCOME(false),
    ABNORMAL(false)
}
