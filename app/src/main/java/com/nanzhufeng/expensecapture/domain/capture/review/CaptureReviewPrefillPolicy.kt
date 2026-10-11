package com.nanzhufeng.expensecapture.domain.capture.review

import com.nanzhufeng.expensecapture.domain.model.CategoryChoice
import com.nanzhufeng.expensecapture.domain.model.CategoryRuntimeCatalog
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.SourceType
import com.nanzhufeng.expensecapture.domain.model.AutomaticCategoryDecision
import com.nanzhufeng.expensecapture.domain.model.AutomaticCategoryDecisionCore
import com.nanzhufeng.expensecapture.domain.model.AutomaticCategoryDecisionInput

/** 将裁决候选转成默认填好的复核表单；多候选完整保留，用户只需确认或改选。 */
internal data class CaptureReviewFormSeed(
    val draft: CaptureReviewDraft,
    val merchantCandidates: List<String>,
    val amountCandidates: List<Double>,
    val categoryCandidates: List<CategoryChoice>
)

internal object CaptureReviewPrefillPolicy {
    fun seed(
        case: CaptureReviewCase,
        categoryCatalog: CategoryRuntimeCatalog = CategoryRuntimeCatalog.defaults()
    ): CaptureReviewFormSeed {
        case.draft.l1Category?.let { l1 ->
            case.draft.l2Category?.let { oldName ->
                val currentName = categoryCatalog.canonicalChoice(CategoryChoice(l1, oldName))?.l2 ?: oldName
                if (currentName != oldName) return seed(case.copy(draft = case.draft.copy(l2Category = currentName)), categoryCatalog)
            }
        }
        // 模型失败草稿只显示模型实际返回的字段；禁止用原始 OCR 重猜分类。
        if (case.reasonCode in setOf(CaptureReviewIssueCode.MODEL_FAILURE, CaptureReviewIssueCode.MODEL_NOT_TRANSACTION) ||
            case.issues.any { it.code == CaptureReviewIssueCode.MODEL_FAILURE } ||
            case.reasonMessage.startsWith("模型未返回完整有效结果")) {
            // 旧版不完整模型草稿漏存了时间；沿用自动录入相同的采集时间回退，不重猜交易字段。
            val draft = if (case.sourceKind == CaptureReviewSourceKind.SCREENSHOT && case.draft.timestamp == null) {
                case.draft.copy(timestamp = case.createdAt)
            } else case.draft
            return CaptureReviewFormSeed(draft, emptyList(), emptyList(), emptyList())
        }
        val merchantCandidates = buildList {
            case.draft.merchant?.takeIf(String::isNotBlank)?.let(::add)
            case.issues
                .filter { it.code == CaptureReviewIssueCode.MERCHANT_CONFLICT || it.code == CaptureReviewIssueCode.MISSING_MERCHANT }
                .flatMap(CaptureReviewIssue::candidateValues)
                .mapNotNull { it.toMerchantCandidate() }
                .forEach(::add)
        }.distinct()
        val amountCandidates = buildList {
            case.draft.amount?.takeIf { it > 0.0 }?.let(::add)
            case.issues
                .filter { it.code == CaptureReviewIssueCode.AMOUNT_CONFLICT || it.code == CaptureReviewIssueCode.MISSING_AMOUNT }
                .flatMap(CaptureReviewIssue::candidateValues)
                .mapNotNull { it.toAmountCandidate() }
                .forEach(::add)
        }.distinct()
        val categoryCandidates = buildList {
            case.draft.l1Category?.let { l1 ->
                case.draft.l2Category?.takeIf(String::isNotBlank)?.let { l2 -> add(CategoryChoice(l1, l2)) }
            }
            case.issues
                .filter { it.code == CaptureReviewIssueCode.CATEGORY_CONFLICT }
                .flatMap(CaptureReviewIssue::candidateValues)
                .mapNotNull { categoryCatalog.resolveLabel(it) }
                .forEach(::add)
        }.distinct()

        val selectedMerchant = case.draft.merchant ?: merchantCandidates.singleOrNull()
        val selectedAmount = case.draft.amount ?: amountCandidates.firstOrNull()
        val inferredCategory = when (val decision = AutomaticCategoryDecisionCore.decide(
            AutomaticCategoryDecisionInput(
                merchant = selectedMerchant.orEmpty(),
                productTexts = listOf(case.draft.rawText, case.draft.ledgerNote),
                amount = selectedAmount,
                sourceType = case.draft.sourceType,
                categoryCatalog = categoryCatalog
            )
        )) {
            is AutomaticCategoryDecision.Resolved -> decision.choice
            is AutomaticCategoryDecision.ReviewRequired -> null
        }
        val selectedL1 = case.draft.l1Category
            ?.takeIf { categoryCatalog.l2OptionsFor(it).isNotEmpty() }
            ?: categoryCandidates.firstOrNull()?.l1
            ?: inferredCategory?.l1
        val selectedL2 = case.draft.l2Category
            ?.takeIf { l2 -> selectedL1 != null && l2 in categoryCatalog.l2OptionsFor(selectedL1) }
            ?: categoryCandidates.firstOrNull { it.l1 == selectedL1 }?.l2
            ?: selectedL1?.let { l1 ->
                recommendedL2(
                    l1 = l1,
                    merchant = selectedMerchant.orEmpty(),
                    rawText = case.draft.rawText,
                    ledgerNote = case.draft.ledgerNote,
                    amount = selectedAmount,
                    sourceType = case.draft.sourceType,
                    categoryCatalog = categoryCatalog
                )
            }
        return CaptureReviewFormSeed(
            draft = case.draft.copy(
                merchant = selectedMerchant,
                amount = selectedAmount,
                l1Category = selectedL1,
                l2Category = selectedL2
            ),
            merchantCandidates = merchantCandidates,
            amountCandidates = amountCandidates,
            categoryCandidates = categoryCandidates
        )
    }

    fun recommendedL2(
        l1: L1Category,
        merchant: String,
        rawText: String,
        ledgerNote: String = "",
        amount: Double?,
        sourceType: SourceType,
        categoryCatalog: CategoryRuntimeCatalog = CategoryRuntimeCatalog.defaults()
    ): String {
        val inferred = when (val decision = AutomaticCategoryDecisionCore.decide(
            AutomaticCategoryDecisionInput(
                merchant = merchant,
                productTexts = listOf(rawText, ledgerNote),
                amount = amount,
                sourceType = sourceType,
                categoryCatalog = categoryCatalog
            )
        )) {
            is AutomaticCategoryDecision.Resolved -> decision.choice
            is AutomaticCategoryDecision.ReviewRequired -> null
        }
        return inferred?.l2?.takeIf { inferred.l1 == l1 && it in categoryCatalog.l2OptionsFor(l1) }
            ?: categoryCatalog.defaultL2(l1)
    }

    private fun String.toMerchantCandidate(): String? = trim()
        .replace(merchantLabelPrefix, "")
        .trim()
        .takeIf(String::isNotBlank)
        ?.takeUnless { value -> merchantNavigationLabels.any(value::contains) }

    private fun String.toAmountCandidate(): Double? = amountPattern.find(trim())
        ?.groupValues
        ?.getOrNull(1)
        ?.replace(',', '.')
        ?.replace('，', '.')
        ?.toDoubleOrNull()
        ?.takeIf { it > 0.0 }

    private val merchantLabelPrefix = Regex("^(?:商户全称|商家|收款方|商户)\\s*[:：]?\\s*")
    private val merchantNavigationLabels = listOf(
        "用户专享推荐", "查看全部", "猜你喜欢", "好物推荐", "为你推荐"
    )
    private val amountPattern = Regex("(?:[¥￥]\\s*)?(\\d+(?:[.．,，]\\d{1,2})?)")
}
