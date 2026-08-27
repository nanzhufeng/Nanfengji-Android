package com.nanzhufeng.expensecapture.data.screenshot

import com.nanzhufeng.expensecapture.data.importexport.OcrTextCandidate
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewCase
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewIssueCode
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewSourceKind
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewState
import com.nanzhufeng.expensecapture.domain.model.AutomaticCategoryDecision
import com.nanzhufeng.expensecapture.domain.model.AutomaticCategoryDecisionCore
import com.nanzhufeng.expensecapture.domain.model.AutomaticCategoryDecisionInput
import com.nanzhufeng.expensecapture.domain.model.CategoryRuntimeCatalog

/**
 * 待核对截图的当前规则读取模型。
 *
 * 数据库继续保留当时的原始裁决，便于审计；尚未完成的截图任务每次读取时重新应用
 * 当前商家角色规则。规则升级后，旧版误收的页面操作、服务承诺等假候选不会永久
 * 留在界面中；两个真实商家仍保持冲突，且这里绝不自动写账或删除任务。
 */
internal object ScreenshotPendingReviewReadPolicy {
    fun apply(
        case: CaptureReviewCase,
        categoryCatalog: CategoryRuntimeCatalog = CategoryRuntimeCatalog.defaults()
    ): CaptureReviewCase {
        if (
            case.sourceKind != CaptureReviewSourceKind.SCREENSHOT ||
            case.state != CaptureReviewState.PENDING
        ) {
            return case
        }

        val replayed = replayMissingFields(case, categoryCatalog)
        return resolveStaleMerchantConflict(replayed, categoryCatalog)
    }

    /**
     * Rules may improve after an evidence row was persisted. Replaying only that row's own raw
     * OCR prevents a stale "missing merchant" draft from becoming permanent without scanning the
     * photo library again. This policy is read-only: it never imports, deletes, or mutates storage.
     */
    private fun replayMissingFields(
        case: CaptureReviewCase,
        categoryCatalog: CategoryRuntimeCatalog
    ): CaptureReviewCase {
        val replayableCodes = setOf(
            CaptureReviewIssueCode.MISSING_MERCHANT,
            CaptureReviewIssueCode.MISSING_AMOUNT,
            CaptureReviewIssueCode.EXTRACTION_DEFECT
        )
        if (case.issues.none { it.code in replayableCodes } || case.draft.rawText.isBlank()) return case

        val replay = ScreenshotOrderDecisionCore.decide(
            ScreenshotOrderDecisionInput(
                capturedAt = case.draft.timestamp ?: case.createdAt,
                candidates = listOf(
                    OcrTextCandidate(
                        text = case.draft.rawText,
                        spatialText = case.draft.rawText,
                        lines = emptyList()
                    )
                ),
                historicalOrders = emptyList(),
                categoryCatalog = categoryCatalog
            )
        )
        val event = replay.eventDecisions.singleOrNull()?.event ?: return case
        val repairedDraft = case.draft.copy(
            amount = case.draft.amount ?: event.amount,
            merchant = case.draft.merchant?.takeIf(String::isNotBlank) ?: event.merchant,
            timestamp = case.draft.timestamp ?: event.timestamp,
            l1Category = case.draft.l1Category ?: event.l1Category,
            l2Category = case.draft.l2Category ?: event.l2Category,
            sourceType = if (case.draft.sourceType == com.nanzhufeng.expensecapture.domain.model.SourceType.UNKNOWN) {
                event.sourceType
            } else {
                case.draft.sourceType
            },
            region = event.region,
            eventType = event.eventType,
            ledgerNote = case.draft.ledgerNote.ifBlank { event.ledgerNote }
        )
        val repairedCodes = buildSet {
            if (!repairedDraft.merchant.isNullOrBlank()) add(CaptureReviewIssueCode.MISSING_MERCHANT)
            if (repairedDraft.amount != null) add(CaptureReviewIssueCode.MISSING_AMOUNT)
            if (repairedDraft.merchant != null && repairedDraft.amount != null) {
                add(CaptureReviewIssueCode.EXTRACTION_DEFECT)
            }
        }
        val remainingIssues = case.issues.filterNot { it.code in repairedCodes }
        val firstRemainingIssue = remainingIssues.firstOrNull()
        return case.copy(
            reasonCode = firstRemainingIssue?.code ?: CaptureReviewIssueCode.STATUS_UNCERTAIN,
            reasonMessage = firstRemainingIssue?.message ?: "已按当前规则恢复订单字段，请确认后录入",
            draft = repairedDraft,
            issues = remainingIssues
        )
    }

    private fun resolveStaleMerchantConflict(
        case: CaptureReviewCase,
        categoryCatalog: CategoryRuntimeCatalog
    ): CaptureReviewCase {
        if (case.issues.none { it.code == CaptureReviewIssueCode.MERCHANT_CONFLICT }) return case

        val merchantCandidates = ScreenshotMerchantTextRoleClassifier.distinctEligibleCandidates(
            buildList {
                case.draft.merchant?.let(::add)
                case.issues
                    .filter { it.code == CaptureReviewIssueCode.MERCHANT_CONFLICT }
                    .flatMapTo(this, com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewIssue::candidateValues)
            }
        )
        if (merchantCandidates.size != 1) return case

        val remainingIssues = case.issues.filterNot {
            it.code == CaptureReviewIssueCode.MERCHANT_CONFLICT
        }.toMutableList()
        val merchant = merchantCandidates.single()
        val inferredCategory = when (val decision = AutomaticCategoryDecisionCore.decide(
            AutomaticCategoryDecisionInput(
                merchant = merchant,
                productTexts = listOf(case.draft.rawText, case.draft.ledgerNote),
                amount = case.draft.amount,
                sourceType = case.draft.sourceType,
                categoryCatalog = categoryCatalog
            )
        )) {
            is AutomaticCategoryDecision.Resolved -> decision.choice
            is AutomaticCategoryDecision.ReviewRequired -> null
        }
        val l1 = case.draft.l1Category
            ?.takeIf { categoryCatalog.l2OptionsFor(it).isNotEmpty() }
            ?: inferredCategory?.l1
        val l2 = case.draft.l2Category
            ?.takeIf { value -> l1 != null && value in categoryCatalog.l2OptionsFor(l1) }
            ?: inferredCategory?.l2?.takeIf { inferredCategory.l1 == l1 }
        if (l1 == null || l2.isNullOrBlank()) {
            remainingIssues += com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewIssue(
                CaptureReviewIssueCode.CATEGORY_CONFLICT,
                "商家已收敛，但消费分类仍需确认"
            )
        }
        val firstRemainingIssue = remainingIssues.firstOrNull()
        return case.copy(
            reasonCode = firstRemainingIssue?.code ?: CaptureReviewIssueCode.STATUS_UNCERTAIN,
            reasonMessage = firstRemainingIssue?.message
                ?: "旧版商家候选已按当前规则收敛，请确认后录入",
            draft = case.draft.copy(
                merchant = merchant,
                l1Category = l1,
                l2Category = l2
            ),
            issues = remainingIssues
        )
    }
}
