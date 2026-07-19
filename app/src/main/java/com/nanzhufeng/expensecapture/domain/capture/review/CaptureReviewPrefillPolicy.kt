package com.nanzhufeng.expensecapture.domain.capture.review

import com.nanzhufeng.expensecapture.domain.model.CategoryCatalog
import com.nanzhufeng.expensecapture.domain.model.CategoryClassifier
import com.nanzhufeng.expensecapture.domain.model.CategoryChoice
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.SourceType

/** 将裁决候选转成默认填好的复核表单；多候选完整保留，用户只需确认或改选。 */
internal data class CaptureReviewFormSeed(
    val draft: CaptureReviewDraft,
    val merchantCandidates: List<String>,
    val amountCandidates: List<Double>,
    val categoryCandidates: List<CategoryChoice>
)

internal object CaptureReviewPrefillPolicy {
    fun seed(case: CaptureReviewCase): CaptureReviewFormSeed {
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
                .mapNotNull { it.toCategoryCandidate() }
                .forEach(::add)
        }.distinct()

        val selectedMerchant = case.draft.merchant ?: merchantCandidates.firstOrNull()
        val selectedAmount = case.draft.amount ?: amountCandidates.firstOrNull()
        val inferredCategory = CategoryClassifier.classifyExpense(
            merchant = selectedMerchant.orEmpty(),
            note = case.draft.rawText,
            amount = selectedAmount,
            sourceType = case.draft.sourceType
        )
        val selectedL1 = case.draft.l1Category
            ?: categoryCandidates.firstOrNull()?.l1
            ?: inferredCategory.l1
        val selectedL2 = case.draft.l2Category
            ?: categoryCandidates.firstOrNull { it.l1 == selectedL1 }?.l2
            ?: recommendedL2(
                l1 = selectedL1,
                merchant = selectedMerchant.orEmpty(),
                rawText = case.draft.rawText,
                amount = selectedAmount,
                sourceType = case.draft.sourceType
            )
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
        amount: Double?,
        sourceType: SourceType
    ): String {
        val inferred = CategoryClassifier.classifyExpense(
            merchant = merchant,
            note = rawText,
            amount = amount,
            sourceType = sourceType
        )
        return inferred.l2.takeIf { inferred.l1 == l1 && it in CategoryCatalog.l2OptionsFor(l1) }
            ?: CategoryCatalog.defaultL2(l1)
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

    private fun String.toCategoryCandidate(): CategoryChoice? {
        val candidate = trim()
        return CategoryCatalog.expenseL2Options.entries
            .firstOrNull { (_, options) -> candidate in options }
            ?.let { (l1, _) -> CategoryChoice(l1, candidate) }
    }

    private val merchantLabelPrefix = Regex("^(?:商户全称|商家|收款方|商户)\\s*[:：]?\\s*")
    private val merchantNavigationLabels = listOf(
        "用户专享推荐", "查看全部", "猜你喜欢", "好物推荐", "为你推荐"
    )
    private val amountPattern = Regex("(?:[¥￥]\\s*)?(\\d+(?:[.．,，]\\d{1,2})?)")
}
