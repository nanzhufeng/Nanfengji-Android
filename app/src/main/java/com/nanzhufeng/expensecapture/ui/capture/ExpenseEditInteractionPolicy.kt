package com.nanzhufeng.expensecapture.ui.capture

import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.CategoryCatalog
import com.nanzhufeng.expensecapture.domain.model.CategoryClassifier
import com.nanzhufeng.expensecapture.domain.model.L1Category

/** 记一笔的省操作与防错规则；只决定展示和能否提交，不修改账本语义。 */
internal object ExpenseEditInteractionPolicy {
    fun canSave(amountText: String): Boolean = ExpenseAmountInputPolicy.evaluate(amountText) > 0.0

    fun description(eventType: EventType): String = when (eventType) {
        EventType.INCOME -> "收入单独统计，不混入支出分类"
        EventType.TRANSFER, EventType.REPAYMENT -> "余额调整单独记录，不计入日常消费"
        EventType.REFUND -> "退款用于抵扣支出，保存后同步统计"
        else -> "支出按当前分类记录，保存后同步统计"
    }

    fun recommendedL2(
        l1: L1Category,
        availableOptions: List<String>,
        merchant: String,
        note: String
    ): String {
        val inferred = CategoryClassifier.classifyExpense(merchant = merchant, note = note)
        return inferred.l2.takeIf { inferred.l1 == l1 && it in availableOptions }
            ?: availableOptions.firstOrNull()
            ?: CategoryCatalog.defaultL2(l1)
    }
}
