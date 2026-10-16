package com.nanzhufeng.expensecapture.data.repository

import com.nanzhufeng.expensecapture.data.db.CorrectionLearningEventEntity
import com.nanzhufeng.expensecapture.domain.model.CategoryChoice
import com.nanzhufeng.expensecapture.domain.model.CategoryRuntimeCatalog
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent

/** 精确备注是分类记忆的主身份；交易对象缺失不应丢掉已确认的同备注分类。 */
internal data class RemarkCategoryEvidenceMatch(val matched: Boolean, val choice: CategoryChoice?)

internal fun resolveRemarkCategoryEvidence(
    incoming: ParsedExpenseEvent,
    events: List<CorrectionLearningEventEntity>,
    catalog: CategoryRuntimeCatalog?
): RemarkCategoryEvidenceMatch {
    val semantic = (incoming.userRemark ?: incoming.ledgerNote).toExternalProductSemantic().toFingerprint()
    if (!semantic.hasEnoughLearningKeywords()) return RemarkCategoryEvidenceMatch(false, null)
    val latest = events.groupBy { it.expenseId }.values.map { it.maxBy { row -> row.revision } }
    val allMatches = latest.filter { row ->
        row.status !in setOf("SUPERSEDED", "LOCAL_MEMORY_DISABLED") &&
            (row.originalL1 != row.correctedL1 || row.originalL2 != row.correctedL2) &&
            (row.correctedEventType == null || row.correctedEventType == incoming.eventType) &&
            row.categoryRemarkContextSemantic() == semantic
    }
    if (allMatches.isEmpty()) return RemarkCategoryEvidenceMatch(false, null)
    // 同备注跨对象有不同目标时，对象仅用于确定窄上下文，绝不按票数选目标。
    val identity = resolveLearningMerchantIdentity(incoming.normalizedMerchant,
        allMatches.map { it.normalizedMerchant }, incoming.merchantAliases)
    val matches = identity?.let { known -> allMatches.filter { it.normalizedMerchant == known } }
        ?.takeIf(List<CorrectionLearningEventEntity>::isNotEmpty) ?: allMatches
    // 不按数量投票：同备注存在冲突或失效目录时，不能回退到交易对象强行选一类。
    val choices = matches.map { row ->
        val choice = CategoryChoice(row.correctedL1, row.correctedL2)
        if (catalog != null && choice.l1 != L1Category.INCOME) catalog.canonicalChoice(choice)
        else com.nanzhufeng.expensecapture.domain.model.CategoryCatalog.normalizeStoredChoice(choice.l1, choice.l2)
    }
    return RemarkCategoryEvidenceMatch(true, choices.distinct().singleOrNull()?.takeUnless { it.l1 == L1Category.OTHER_ABNORMAL })
}

/** 旧事件已确认的备注/分类关系可读，不据此推断用户曾修改备注或重写审计字段。 */
internal fun CorrectionLearningEventEntity.categoryRemarkContextSemantic(): String =
    safeProductSemantic.takeIf(String::isNotBlank)?.toFingerprint()
        ?: correctedRemark.orEmpty().toExternalProductSemantic().toFingerprint()
