package com.nanzhufeng.expensecapture.data.notification

import com.nanzhufeng.expensecapture.data.db.NotificationEvidenceEntity
import com.nanzhufeng.expensecapture.data.backup.LedgerMutationGate
import com.nanzhufeng.expensecapture.data.parser.SourceRuleMatcher
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewCase
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewRepository
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewSourceKind
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewState

class NotificationCaptureCoordinator(
    private val persistence: NotificationCapturePersistence,
    private val mutationGate: LedgerMutationGate = LedgerMutationGate(),
    private val reviewRepository: CaptureReviewRepository? = null
) {
    suspend fun capture(payload: NotificationCapturePayload): NotificationCaptureDecision = mutationGate.withWritePermit {
        val evaluation = NotificationCaptureEvaluator.evaluate(payload)
        val ledgerResult = evaluation.parsedEvent?.let { event ->
            if (evaluation.decision == NotificationCaptureDecision.IMPORTED) {
                persistence.saveParsedEvent(event)
            } else {
                null
            }
        }
        val decision = when {
            evaluation.decision != NotificationCaptureDecision.IMPORTED -> evaluation.decision
            ledgerResult?.inserted == false -> NotificationCaptureDecision.DUPLICATE
            else -> NotificationCaptureDecision.IMPORTED
        }
        val event = evaluation.parsedEvent
        val evidenceId = persistence.insertEvidence(
            NotificationEvidenceEntity(
                packageName = payload.packageName,
                appName = payload.appName,
                title = payload.title,
                text = payload.text,
                rawText = "${payload.title} ${payload.text}".trim(),
                parsedAmount = event?.amount,
                parsedMerchant = event?.merchant,
                detectedSourceType = event?.sourceType
                    ?: SourceRuleMatcher.match(payload.packageName, payload.title, payload.text),
                eventType = event?.eventType ?: EventType.ABNORMAL,
                timestamp = payload.timestamp,
                linkedExpenseId = ledgerResult?.expenseId,
                dedupGroupId = payload.notificationKey,
                confidence = event?.confidence ?: 0.0,
                notificationKey = payload.notificationKey,
                channelId = payload.channelId,
                channelName = payload.channelName,
                decision = decision,
                decisionReason = if (decision == NotificationCaptureDecision.DUPLICATE) {
                    if (ledgerResult?.matchedSubscriptionPlan == true) "已关联订阅计划流水，未重复写入" else "已存在相似流水，未重复写入"
                } else {
                    evaluation.reason
                }
            )
        )
        evaluation.reviewSuggestion?.let { suggestion ->
            reviewRepository?.createPending(
                CaptureReviewCase(
                    taskKey = "notification:$evidenceId",
                    sourceKind = CaptureReviewSourceKind.NOTIFICATION,
                    sourceEvidenceId = evidenceId,
                    state = CaptureReviewState.PENDING,
                    reasonCode = suggestion.issues.first().code,
                    reasonMessage = evaluation.reason,
                    draft = suggestion.draft,
                    issues = suggestion.issues,
                    createdAt = payload.timestamp,
                    updatedAt = payload.timestamp
                )
            )
        }
        return@withWritePermit decision
    }
}
