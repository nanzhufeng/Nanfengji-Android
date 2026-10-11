package com.nanzhufeng.expensecapture.domain.ledger

import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.domain.model.CategoryCatalog
import com.nanzhufeng.expensecapture.domain.model.CategoryChoice
import com.nanzhufeng.expensecapture.domain.model.CategoryClassifier
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category

/** 流水列表、编辑器和可回导格式读取用户备注的唯一策略。 */
object LedgerRemarkPolicy {
    fun resolve(
        expense: ExpenseEntity,
        category: CategoryChoice = displayCategoryFor(expense)
    ): String {
        expense.userRemark?.let { return it.trim() }

        val title = title(expense, category)
        val merchant = expense.merchant
            .trim()
            .takeIf { it.isNotBlank() && it != title && it != "未命名消费" }
        val note = expense.rawText
            .trim()
            .replace(Regex("\\s+"), " ")
            .takeIf { it.isNotBlank() && it != title && it != merchant }
        if (merchant != null && note?.startsWith(merchant) == true) return note
        return listOfNotNull(merchant, note).joinToString(" · ")
    }

    fun withUserRemark(expense: ExpenseEntity, input: String): ExpenseEntity =
        expense.copy(userRemark = input.trim())

    fun displayCategoryFor(expense: ExpenseEntity): CategoryChoice {
        if (expense.l1Category != L1Category.OTHER_ABNORMAL) {
            return CategoryChoice(
                l1 = expense.l1Category,
                l2 = expense.l2Category.ifBlank { CategoryCatalog.defaultL2(expense.l1Category) }
            )
        }
        return CategoryClassifier.effectiveExpenseCategory(
            storedL1 = expense.l1Category,
            storedL2 = expense.l2Category,
            merchant = expense.merchant,
            note = expense.rawText,
            amount = expense.amount
        )
    }

    fun title(expense: ExpenseEntity, category: CategoryChoice = displayCategoryFor(expense)): String =
        when (expense.eventType) {
            EventType.TRANSFER -> "储蓄转移"
            EventType.REPAYMENT -> "还款"
            EventType.REFUND -> "退款"
            EventType.INCOME -> "收入"
            EventType.ABNORMAL -> "待核对"
            EventType.EXPENSE -> category.l2.takeIf { it.isNotBlank() } ?: category.l1.label
        }
}
