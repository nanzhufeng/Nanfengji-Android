package com.nanzhufeng.expensecapture.domain.model

internal enum class CategoryEvidenceKind {
    EXPLICIT,
    FOOD_DELIVERY_FULFILLMENT,
    PRODUCT,
    MERCHANT_TYPE,
    MODEL_SUGGESTION,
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
    /** 模型只可补足本地未形成的商品语义，不能覆盖明确商品、履约或用户选择。 */
    val modelSuggestion: CategoryChoice? = null,
    /** 模型备注单独形成的语义候选；与模型分类冲突时必须核对，不能伪装成本地商品证据。 */
    val modelSemanticSuggestion: CategoryChoice? = null,
    val personalPreference: CategoryChoice? = null,
    /** 已由订单结构确认是餐饮配送；平台名称本身不能把普通购物标成外卖。 */
    val isFoodDeliveryOrder: Boolean = false,
    val primaryCategory: String = "",
    val secondaryCategory: String = "",
    val amount: Double? = null,
    val categoryCatalog: CategoryRuntimeCatalog = CategoryRuntimeCatalog.defaults()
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
        input.categoryCatalog.canonicalAutomaticChoice(input.explicitChoice)?.let { choice ->
            return AutomaticCategoryDecision.Resolved(
                choice,
                listOf(CategoryEvidence(choice, CategoryEvidenceKind.EXPLICIT, "明确指定分类"))
            )
        }

        if (
            input.isFoodDeliveryOrder &&
            input.sourceType in setOf(SourceType.MEITUAN_MONTHLY_PAY, SourceType.TAOBAO)
        ) {
            val choice = input.categoryCatalog.canonicalAutomaticChoice(
                CategoryChoice(L1Category.FOOD, "外卖聚餐")
            ) ?: return AutomaticCategoryDecision.ReviewRequired(emptyList(), emptyList())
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
            .mapNotNull { evidence ->
                input.categoryCatalog.canonicalAutomaticChoice(evidence.choice)
                    ?.let { currentChoice -> evidence.copy(choice = currentChoice) }
            }
        val semanticChoices = semanticEvidence.map(CategoryEvidence::choice).distinct()
        if (semanticChoices.size == 1) {
            return AutomaticCategoryDecision.Resolved(semanticChoices.single(), semanticEvidence)
        }
        if (semanticChoices.size > 1) {
            return AutomaticCategoryDecision.ReviewRequired(semanticChoices, semanticEvidence)
        }

        // 这里的 preference 只可能来自已经与商户和商品语义匹配的个人规则；它优先于模型建议。
        input.categoryCatalog.canonicalAutomaticChoice(input.personalPreference)?.let { choice ->
            return AutomaticCategoryDecision.Resolved(
                choice,
                listOf(CategoryEvidence(choice, CategoryEvidenceKind.PERSONAL_PREFERENCE, input.merchant))
            )
        }

        val modelChoices = listOfNotNull(
            input.categoryCatalog.canonicalAutomaticChoice(input.modelSuggestion),
            input.categoryCatalog.canonicalAutomaticChoice(input.modelSemanticSuggestion)
        ).distinct()
        if (modelChoices.size > 1) {
            return AutomaticCategoryDecision.ReviewRequired(
                candidates = modelChoices,
                evidence = modelChoices.map { choice ->
                    CategoryEvidence(choice, CategoryEvidenceKind.MODEL_SUGGESTION, "模型字段内部不一致")
                }
            )
        }
        modelChoices.singleOrNull()?.let { choice ->
            return AutomaticCategoryDecision.Resolved(
                choice,
                listOf(CategoryEvidence(choice, CategoryEvidenceKind.MODEL_SUGGESTION, "模型补充分类"))
            )
        }

        val legacyChoice = CategoryClassifier.legacyClassifyExpense(
            primaryCategory = input.primaryCategory,
            secondaryCategory = input.secondaryCategory,
            merchant = input.merchant,
            note = input.productTexts.joinToString(" "),
            amount = input.amount,
            sourceType = input.sourceType
        )
        input.categoryCatalog.canonicalAutomaticChoice(legacyChoice)?.let { currentChoice ->
            return AutomaticCategoryDecision.Resolved(
                currentChoice,
                listOf(CategoryEvidence(currentChoice, CategoryEvidenceKind.LEGACY_SEMANTIC, input.merchant))
            )
        }

        // 没有更具体的事实时，商户是超市这一条就足以自动归入日常食品；不把商品 OCR、
        // 平台或模型字段叠加为门槛。
        CategorySemanticCatalog.fallbackEvidenceForMerchant(input.merchant)
            ?.let { evidence -> input.categoryCatalog.canonicalAutomaticChoice(evidence.choice)?.let { choice ->
                return AutomaticCategoryDecision.Resolved(
                    choice,
                    listOf(evidence.copy(choice = choice))
                )
            } }

        if (input.sourceType == SourceType.MEITUAN_MONTHLY_PAY) {
            val choice = input.categoryCatalog.canonicalAutomaticChoice(
                CategoryChoice(L1Category.FOOD, "零食水果")
            ) ?: return AutomaticCategoryDecision.ReviewRequired(emptyList(), emptyList())
            return AutomaticCategoryDecision.Resolved(
                choice,
                listOf(CategoryEvidence(choice, CategoryEvidenceKind.PLATFORM_FALLBACK, "美团订单来源"))
            )
        }

        return AutomaticCategoryDecision.ReviewRequired(emptyList(), emptyList())
    }
}
