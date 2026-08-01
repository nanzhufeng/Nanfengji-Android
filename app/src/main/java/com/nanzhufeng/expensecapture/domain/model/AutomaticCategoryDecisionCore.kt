package com.nanzhufeng.expensecapture.domain.model

internal enum class CategoryEvidenceKind {
    EXPLICIT,
    FOOD_DELIVERY_FULFILLMENT,
    PRODUCT,
    MERCHANT_TYPE,
    PERSONAL_PREFERENCE,
    PLATFORM_FALLBACK,
    LEGACY_SEMANTIC
}

internal data class CategoryEvidence(
    val choice: CategoryChoice,
    val kind: CategoryEvidenceKind,
    val snippet: String
)

internal data class AutomaticCategoryDecisionInput(
    val merchant: String,
    val productTexts: List<String>,
    val sourceType: SourceType,
    val explicitChoice: CategoryChoice? = null,
    val personalPreference: CategoryChoice? = null,
    /** 已由订单结构确认是餐饮配送；平台名称本身不能把普通购物标成外卖。 */
    val isFoodDeliveryOrder: Boolean = false,
    val primaryCategory: String = "",
    val secondaryCategory: String = "",
    val amount: Double? = null
)

internal sealed interface AutomaticCategoryDecision {
    data class Resolved(
        val choice: CategoryChoice,
        val acceptedEvidence: List<CategoryEvidence>
    ) : AutomaticCategoryDecision

    data class ReviewRequired(
        val candidates: List<CategoryChoice>,
        val evidence: List<CategoryEvidence>
    ) : AutomaticCategoryDecision
}

/** 自动分类的唯一最终裁决入口。 */
internal object AutomaticCategoryDecisionCore {
    fun decide(input: AutomaticCategoryDecisionInput): AutomaticCategoryDecision {
        input.explicitChoice?.let { choice ->
            return AutomaticCategoryDecision.Resolved(
                choice,
                listOf(CategoryEvidence(choice, CategoryEvidenceKind.EXPLICIT, "明确指定分类"))
            )
        }

        if (
            input.isFoodDeliveryOrder &&
            input.sourceType in setOf(SourceType.MEITUAN_MONTHLY_PAY, SourceType.TAOBAO)
        ) {
            val choice = CategoryChoice(L1Category.FOOD, "外卖聚餐")
            return AutomaticCategoryDecision.Resolved(
                choice,
                listOf(
                    CategoryEvidence(
                        choice,
                        CategoryEvidenceKind.FOOD_DELIVERY_FULFILLMENT,
                        "餐饮配送订单"
                    )
                )
            )
        }

        val semanticEvidence = CategorySemanticCatalog.evidenceFor(input.merchant, input.productTexts)
        val semanticChoices = semanticEvidence.map(CategoryEvidence::choice).distinct()
        if (semanticChoices.size == 1) {
            return AutomaticCategoryDecision.Resolved(semanticChoices.single(), semanticEvidence)
        }
        if (semanticChoices.size > 1) {
            return AutomaticCategoryDecision.ReviewRequired(semanticChoices, semanticEvidence)
        }

        val legacyChoice = CategoryClassifier.legacyClassifyExpense(
            primaryCategory = input.primaryCategory,
            secondaryCategory = input.secondaryCategory,
            merchant = input.merchant,
            note = input.productTexts.joinToString(" "),
            amount = input.amount,
            sourceType = input.sourceType
        )
        if (legacyChoice.l1 != L1Category.OTHER_ABNORMAL) {
            return AutomaticCategoryDecision.Resolved(
                legacyChoice,
                listOf(CategoryEvidence(legacyChoice, CategoryEvidenceKind.LEGACY_SEMANTIC, input.merchant))
            )
        }

        input.personalPreference?.let { choice ->
            return AutomaticCategoryDecision.Resolved(
                choice,
                listOf(CategoryEvidence(choice, CategoryEvidenceKind.PERSONAL_PREFERENCE, input.merchant))
            )
        }

        if (input.sourceType == SourceType.MEITUAN_MONTHLY_PAY) {
            val choice = CategoryChoice(L1Category.FOOD, "零食水果")
            return AutomaticCategoryDecision.Resolved(
                choice,
                listOf(CategoryEvidence(choice, CategoryEvidenceKind.PLATFORM_FALLBACK, "美团订单来源"))
            )
        }

        return AutomaticCategoryDecision.ReviewRequired(emptyList(), emptyList())
    }
}
