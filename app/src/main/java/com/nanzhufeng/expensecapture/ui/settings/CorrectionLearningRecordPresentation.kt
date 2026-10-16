package com.nanzhufeng.expensecapture.ui.settings

import com.nanzhufeng.expensecapture.data.db.CorrectionLearningEventEntity
import com.nanzhufeng.expensecapture.domain.model.displayLabel

/**
 * “修正学习记录”呈现用户实际改过分类、收支类型、平台、币种或备注的事件。
 * 历史回填没有改变前后分类，只是为既有数据补齐本地记忆，不应混入修正结果列表。
 */
internal object CorrectionLearningRecordPresentation {
    fun visibleItems(events: List<CorrectionLearningEventEntity>): List<Item> = events
        .asSequence()
        .filter { it.originalL1 != it.correctedL1 || it.originalL2 != it.correctedL2 || it.originalEventType != it.correctedEventType || it.originalSource != it.correctedSource || it.originalCurrencyCode != it.correctedCurrencyCode || it.originalRemark != it.correctedRemark }
        .map(::Item)
        .toList()

    internal class Item(val event: CorrectionLearningEventEntity) {
        val statusLabel: String = event.compactLearningStatusLabel()
        val productText: String = "备注依据：${event.safeProductSemantic.ifBlank {
            event.correctedRemark.orEmpty().ifBlank { "未记录可用备注" }
        }}"
        val eventTypeText: String? = if (event.originalEventType != event.correctedEventType)
            "收支类型：${event.originalEventType.learningLabel()} → ${event.correctedEventType.learningLabel()}" else null
        val platformText: String? = if (event.originalSource != event.correctedSource)
            "平台：${event.originalSource?.displayLabel() ?: "未知"} → ${event.correctedSource?.displayLabel() ?: "未知"}" else null
        val currencyText: String? = if (event.originalCurrencyCode != event.correctedCurrencyCode)
            "币种：${event.originalCurrencyCode ?: "未知"} → ${event.correctedCurrencyCode ?: "未知"}" else null
        val remarkText: String? = when {
            (event.originalL1 != event.correctedL1 || event.originalL2 != event.correctedL2) &&
                !event.correctedRemark.isNullOrBlank() -> "分类依据备注：${event.correctedRemark}"
            event.originalRemark != event.correctedRemark ->
                "备注：${event.originalRemark?.ifEmpty { "（空）" } ?: "未记录"} → ${event.correctedRemark?.ifEmpty { "（空）" } ?: "未记录"}"
            else -> null
        }
        val categoryText: String = "分类：${event.originalL1.label}/${event.originalL2} → " +
            "${event.correctedL1.label}/${event.correctedL2}"
    }
}

private fun CorrectionLearningEventEntity.compactLearningStatusLabel(): String = when (status) {
    "ANALYZED" -> "规则已生成"
    "QUEUED" -> if (localApplied) "本地已记住，待模型归纳" else "等待模型归纳"
    "BLOCKED_LEARNING_OFF" -> "仅本地记忆"
    "BLOCKED_NO_MODEL" -> "等待模型"
    "LOCAL_MEMORY_DISABLED" -> "本地记忆未启用"
    "BACKFILLED_LOCAL" -> "历史记忆已补齐"
    "BACKFILLED_NEEDS_SEMANTIC" -> missingRemarkContextLabel()
    "RECOVERED_AFTER_SAVE" -> "修正已补回"
    "RECOVERED_NEEDS_SEMANTIC" -> missingRemarkContextLabel()
    "BLOCKED_NEEDS_SEMANTIC" -> missingRemarkContextLabel()
    "RETAINED_FOR_MORE_EVIDENCE" -> "未形成规则"
    "SUPERSEDED" -> "已被后续修正替代"
    else -> "修正已保存"
}

private fun com.nanzhufeng.expensecapture.domain.model.EventType?.learningLabel(): String = when (this) {
    com.nanzhufeng.expensecapture.domain.model.EventType.EXPENSE -> "支出"
    com.nanzhufeng.expensecapture.domain.model.EventType.INCOME -> "收入"
    com.nanzhufeng.expensecapture.domain.model.EventType.REFUND -> "退款"
    com.nanzhufeng.expensecapture.domain.model.EventType.TRANSFER -> "余额（储蓄转移）"
    com.nanzhufeng.expensecapture.domain.model.EventType.REPAYMENT -> "余额（还款）"
    else -> "待确认"
}

private fun CorrectionLearningEventEntity.missingRemarkContextLabel(): String =
    if ((originalL1 != correctedL1 || originalL2 != correctedL2) && !correctedRemark.isNullOrBlank())
        "分类依据已保存" else "可用备注不足"
