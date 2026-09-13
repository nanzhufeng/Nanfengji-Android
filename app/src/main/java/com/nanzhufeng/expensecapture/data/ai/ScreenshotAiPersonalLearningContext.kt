package com.nanzhufeng.expensecapture.data.ai

import com.nanzhufeng.expensecapture.data.db.CorrectionLearningEventEntity
import com.nanzhufeng.expensecapture.data.db.PersonalCategoryRuleEntity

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
                    "用户分类=${rule.l1Category.label}/${rule.l2Category}"
            }
            .toList()
        val examples = correctionEvents.asSequence()
            .filter { event ->
                event.consentAtCreation && !event.excludedFromAi &&
                    event.status !in setOf("SUPERSEDED", "LOCAL_MEMORY_DISABLED") &&
                    (event.originalL1 != event.correctedL1 || event.originalL2 != event.correctedL2)
            }
            .distinctBy { it.expenseId }
            .take(MAX_EXAMPLES)
            .map { event ->
                "修正样本：商户=${event.normalizedMerchant.take(MERCHANT_LIMIT)}；" +
                    "商品=${event.safeProductSemantic.take(SEMANTIC_LIMIT)}；" +
                    "用户分类=${event.correctedL1.label}/${event.correctedL2}"
            }
            .toList()
        return (activeRules + examples).joinToString("\n")
    }

    private const val MAX_RULES = 30
    private const val MAX_EXAMPLES = 30
    private const val MERCHANT_LIMIT = 80
    private const val KEYWORDS_LIMIT = 120
    private const val SEMANTIC_LIMIT = 120
}
