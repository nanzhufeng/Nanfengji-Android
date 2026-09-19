package com.nanzhufeng.expensecapture.domain.capture.review

import com.nanzhufeng.expensecapture.domain.engine.MerchantNormalizer
import com.nanzhufeng.expensecapture.domain.ledger.mutation.AutomaticEventPolicy
import com.nanzhufeng.expensecapture.domain.ledger.mutation.LedgerMutationResult
import com.nanzhufeng.expensecapture.domain.ledger.mutation.LedgerMutationService
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent

sealed interface CaptureReviewActionResult {
    data class Imported(val expenseId: Long) : CaptureReviewActionResult
    data class Duplicate(val expenseId: Long) : CaptureReviewActionResult
    data class NeedsFields(val fields: Set<String>) : CaptureReviewActionResult
    data object RejectedByUser : CaptureReviewActionResult
    data class SystemFailure(val reason: String) : CaptureReviewActionResult
}

fun interface CaptureReviewWriteGate {
    suspend fun run(block: suspend () -> CaptureReviewActionResult): CaptureReviewActionResult
}

class CaptureReviewCoordinator(
    private val repository: CaptureReviewRepository,
    private val mutations: LedgerMutationService,
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val writeGate: CaptureReviewWriteGate = CaptureReviewWriteGate { it() }
) {
    suspend fun confirm(taskKey: String, editedDraft: CaptureReviewDraft? = null): CaptureReviewActionResult =
        writeGate.run {
            val case = repository.get(taskKey)
                ?: return@run CaptureReviewActionResult.SystemFailure("待核对记录不存在")
            if (case.state != CaptureReviewState.PENDING) {
                return@run case.completedResult()
            }
            val draft = editedDraft ?: case.draft
            val missing = draft.missingRequiredFields()
            if (missing.isNotEmpty()) return@run CaptureReviewActionResult.NeedsFields(missing)
            when (val result = mutations.recordAutomaticEvent(draft.toParsedExpenseEvent(), case.automaticPolicy())) {
                is LedgerMutationResult.Created -> complete(case, result.expenseId, editedDraft != null, false)
                is LedgerMutationResult.Duplicate -> complete(case, result.expenseId, editedDraft != null, true)
                is LedgerMutationResult.Rejected -> CaptureReviewActionResult.SystemFailure(result.reason)
                else -> CaptureReviewActionResult.SystemFailure("复核写入返回了不支持的结果")
            }
        }

    suspend fun reject(taskKey: String): CaptureReviewActionResult = writeGate.run {
        val case = repository.get(taskKey)
            ?: return@run CaptureReviewActionResult.SystemFailure("待核对记录不存在")
        if (case.state == CaptureReviewState.USER_REJECTED) return@run CaptureReviewActionResult.RejectedByUser
        if (case.state != CaptureReviewState.PENDING) return@run case.completedResult()
        repository.markUserRejected(taskKey, nowMillis())
        CaptureReviewActionResult.RejectedByUser
    }

    /** 关闭只代表稍后处理，任务状态保持 PENDING。 */
    fun dismiss(taskKey: String) = Unit

    private suspend fun complete(
        case: CaptureReviewCase,
        expenseId: Long,
        edited: Boolean,
        duplicate: Boolean
    ): CaptureReviewActionResult {
        repository.completeImported(
            taskKey = case.taskKey,
            edited = edited,
            expenseId = expenseId,
            duplicate = duplicate,
            reason = if (duplicate) "确认时发现该流水已存在，未重复录入" else "已按确认信息录入",
            now = nowMillis()
        )
        return if (duplicate) CaptureReviewActionResult.Duplicate(expenseId) else CaptureReviewActionResult.Imported(expenseId)
    }
}

private fun CaptureReviewDraft.missingRequiredFields(): Set<String> = buildSet {
    if (amount == null || amount <= 0.0) add("amount")
    if (merchant.isNullOrBlank()) add("merchant")
    if (timestamp == null) add("timestamp")
    if (l1Category == null || l2Category.isNullOrBlank()) add("category")
}

private fun CaptureReviewDraft.toParsedExpenseEvent(): ParsedExpenseEvent = ParsedExpenseEvent(
    amount = requireNotNull(amount), merchant = requireNotNull(merchant),
    normalizedMerchant = MerchantNormalizer.normalize(requireNotNull(merchant)), rawText = rawText,
    l1Category = requireNotNull(l1Category), l2Category = requireNotNull(l2Category), region = region,
    timestamp = requireNotNull(timestamp), sourceType = sourceType, eventType = eventType,
    confidence = 1.0, ledgerNote = ledgerNote, userRemark = userRemark
)

private fun CaptureReviewCase.automaticPolicy(): AutomaticEventPolicy = when (sourceKind) {
    CaptureReviewSourceKind.SCREENSHOT -> AutomaticEventPolicy.SCREENSHOT_WINDOW
    CaptureReviewSourceKind.NOTIFICATION, CaptureReviewSourceKind.MANUAL_IMAGE, CaptureReviewSourceKind.TABLE_ROW ->
        AutomaticEventPolicy.STANDARD_WINDOW
}

private fun CaptureReviewCase.completedResult(): CaptureReviewActionResult = when (state) {
    CaptureReviewState.USER_REJECTED -> CaptureReviewActionResult.RejectedByUser
    CaptureReviewState.IMPORTED_CONFIRMED, CaptureReviewState.IMPORTED_EDITED -> linkedExpenseId
        ?.let(CaptureReviewActionResult::Imported)
        ?: CaptureReviewActionResult.SystemFailure("已完成复核缺少关联流水")
    CaptureReviewState.PENDING -> error("unreachable")
}
