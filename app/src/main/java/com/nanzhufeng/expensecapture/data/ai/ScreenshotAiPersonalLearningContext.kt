package com.nanzhufeng.expensecapture.data.ai

import com.nanzhufeng.expensecapture.data.db.CorrectionLearningEventEntity
import com.nanzhufeng.expensecapture.data.db.PersonalCategoryRuleEntity
import com.nanzhufeng.expensecapture.data.repository.toExternalProductSemantic

/**
 * 给截图模型的最小个人分类上下文。
 * 已生效的用户规则先列出；修正样本随后提供相近新截图的分类思路。两者均只发送已同意外发的修正数据。
 */
internal object ScreenshotAiPersonalLearningContext {
    fun build(
        correctionEvents: List<CorrectionLearningEventEntity>,
        rules: List<PersonalCategoryRuleEntity>
    ): String {
        val activeRules = rules.asSequence()
            .filter { it.enabled && it.status == "ACTIVE" }
            .sortedWith(compareByDescending<PersonalCategoryRuleEntity> { it.evidenceCount }.thenByDescending { it.updatedAt })
            .take(MAX_RULES)
            .map { rule ->
                "强制规则：商户=${rule.normalizedMerchant.take(MERCHANT_LIMIT)}；" +
                    "商品关键词=${rule.requiredKeywords.take(KEYWORDS_LIMIT)}；" +
                    "用户分类=${rule.l1Category.label}/${rule.l2Category}" +
                    (if (rule.correctedEventType != null) "；仅同商品语义和原收支类型${rule.originalEventType?.name}时，采用${rule.correctedEventType.name}" else "") +
                    "；适用原平台=${rule.originalSource?.name ?: "未限定"}、原币种=${rule.originalCurrencyCode ?: "未限定"}" +
                    (if (rule.originalSource != rule.correctedSource) "；平台修正=${rule.correctedSource?.name}" else "") +
                    (if (rule.originalCurrencyCode != rule.correctedCurrencyCode) "；币种修正=${rule.correctedCurrencyCode}（不修改原币数额）" else "") +
                    (if (rule.originalRemark != rule.correctedRemark) "；仅原备注语义=${rule.originalRemark?.toExternalProductSemantic().orEmpty()}时，人工备注=${rule.correctedRemark?.toExternalProductSemantic().orEmpty()}" else "")
            }
            .toList()
        val examples = correctionEvents.groupBy { it.expenseId }.values
            .map { revisions -> revisions.maxBy { it.revision } }.asSequence()
            .filter { event ->
                event.consentAtCreation && !event.excludedFromAi &&
                    event.status !in setOf("SUPERSEDED", "LOCAL_MEMORY_DISABLED") &&
                    (event.originalL1 != event.correctedL1 || event.originalL2 != event.correctedL2 || event.originalEventType != event.correctedEventType || event.originalSource != event.correctedSource || event.originalCurrencyCode != event.correctedCurrencyCode || event.originalRemark != event.correctedRemark)
            }
            .take(MAX_EXAMPLES)
            .map { event ->
                "修正样本：商户=${event.normalizedMerchant.take(MERCHANT_LIMIT)}；" +
                    "商品=${event.safeProductSemantic.take(SEMANTIC_LIMIT)}；" +
                    "用户分类=${event.correctedL1.label}/${event.correctedL2}" +
                    (if (event.originalEventType != event.correctedEventType) "；收支修正=${event.originalEventType?.name}→${event.correctedEventType?.name}（仅限同类交易语义）" else "") +
                    "；原平台=${event.originalSource?.name ?: "未知"}、原币种=${event.originalCurrencyCode ?: "未知"}" +
                    (if (event.originalSource != event.correctedSource) "；平台修正=${event.correctedSource?.name}" else "") +
                    (if (event.originalCurrencyCode != event.correctedCurrencyCode) "；币种修正=${event.correctedCurrencyCode}（保持数额）" else "") +
                    (if (event.originalRemark != event.correctedRemark) "；原备注语义=${event.originalRemark?.toExternalProductSemantic().orEmpty()}；人工备注=${event.correctedRemark?.toExternalProductSemantic().orEmpty()}（仅同商品及原备注）" else "")
            }
            .toList()
        // Keep every distinct constraint; repeated identical hints add no new facts.
        return (activeRules + examples).distinct().joinToString("\n")
    }

    private const val MAX_RULES = 30
    private const val MAX_EXAMPLES = 30
    private const val MERCHANT_LIMIT = 80
    private const val KEYWORDS_LIMIT = 120
    private const val SEMANTIC_LIMIT = 120
}
