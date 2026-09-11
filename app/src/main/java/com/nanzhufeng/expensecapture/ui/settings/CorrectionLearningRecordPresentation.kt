package com.nanzhufeng.expensecapture.ui.settings

import com.nanzhufeng.expensecapture.data.db.CorrectionLearningEventEntity

/**
 * “修正学习记录”只呈现用户实际改过分类的事件。
 * 历史回填没有改变前后分类，只是为既有数据补齐本地记忆，不应混入修正结果列表。
 */
internal object CorrectionLearningRecordPresentation {
    fun visibleItems(events: List<CorrectionLearningEventEntity>): List<Item> = events
        .asSequence()
        .filter { it.originalL1 != it.correctedL1 || it.originalL2 != it.correctedL2 }
        .map(::Item)
        .toList()

    internal class Item(val event: CorrectionLearningEventEntity) {
        val statusLabel: String = event.compactLearningStatusLabel()
        val productText: String = "商品：${event.safeProductSemantic.ifBlank { "未提取到可用备注" }}"
        val categoryText: String = "分类：${event.originalL1.label}/${event.originalL2} → " +
            "${event.correctedL1.label}/${event.correctedL2}"
    }
}

private fun CorrectionLearningEventEntity.compactLearningStatusLabel(): String = when (status) {
    "ANALYZED" -> "规则已生成"
    "QUEUED" -> "等待模型归纳"
    "BLOCKED_LEARNING_OFF" -> "仅本地记忆"
    "BLOCKED_NO_MODEL" -> "等待模型"
    "LOCAL_MEMORY_DISABLED" -> "本地记忆未启用"
    "BACKFILLED_LOCAL" -> "历史记忆已补齐"
    "BACKFILLED_NEEDS_SEMANTIC" -> "商品语义不足"
    "RECOVERED_AFTER_SAVE" -> "修正已补回"
    "RECOVERED_NEEDS_SEMANTIC" -> "商品语义不足"
    "BLOCKED_NEEDS_SEMANTIC" -> "商品语义不足"
    "RETAINED_FOR_MORE_EVIDENCE" -> "未形成规则"
    "SUPERSEDED" -> "已被后续修正替代"
    else -> "修正已保存"
}
