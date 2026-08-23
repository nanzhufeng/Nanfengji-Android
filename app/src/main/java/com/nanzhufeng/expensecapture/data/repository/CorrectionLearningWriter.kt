package com.nanzhufeng.expensecapture.data.repository

import com.nanzhufeng.expensecapture.data.db.CorrectionLearningDao
import com.nanzhufeng.expensecapture.data.db.CorrectionLearningEventEntity
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.db.LearningJobEntity
import com.nanzhufeng.expensecapture.data.db.LedgerLearningDao
import com.nanzhufeng.expensecapture.data.db.PersonalCategoryMemoryEntity
import com.nanzhufeng.expensecapture.data.db.ScreenshotEvidenceEntity
import com.nanzhufeng.expensecapture.domain.model.SourceType

fun interface CorrectionLearningWriter {
    /** 成功写入本地事件即返回 true；它不等同于已发起 AI 请求。 */
    suspend fun recordSavedAutomaticCorrection(before: ExpenseEntity, after: ExpenseEntity): Boolean
}

object NoopCorrectionLearningWriter : CorrectionLearningWriter {
    override suspend fun recordSavedAutomaticCorrection(before: ExpenseEntity, after: ExpenseEntity): Boolean = false
}

/**
 * 修正学习的唯一写入器。调用方必须已处于账本事务中：流水更新、事件、旧事件折叠和本地记忆
 * 共同提交，任何不可外发条件只影响 event 状态，不得阻断用户的本地修正事实。
 */
class RoomCorrectionLearningWriter(
    private val dao: CorrectionLearningDao,
    private val importedEvidenceForExpense: suspend (Long) -> ScreenshotEvidenceEntity?,
    private val aiLearningEnabled: () -> Boolean,
    private val personalMemoryEnabled: () -> Boolean = { true },
    private val ruleDao: LedgerLearningDao? = null,
    private val nowMillis: () -> Long = System::currentTimeMillis
) : CorrectionLearningWriter {
    override suspend fun recordSavedAutomaticCorrection(before: ExpenseEntity, after: ExpenseEntity): Boolean {
        if (before.id <= 0 || !before.source.isAutomaticLearningSource()) return false
        if (before.l1Category == after.l1Category && before.l2Category == after.l2Category) return false

        val now = nowMillis()
        val semantic = before.rawText.toExternalProductSemantic().toFingerprint()
        val evidence = importedEvidenceForExpense(before.id)
        val canApplyLocally = personalMemoryEnabled() && semantic.isNotBlank() && !before.normalizedMerchant.isAggregateMerchant()
        val aiEnabled = aiLearningEnabled()
        dao.supersedeUnconsumedEvents(before.id, "NEWER_REVISION", now)
        dao.disableMemoriesForExpense(before.id, now)
        val eventId = dao.insertEvent(
            CorrectionLearningEventEntity(
                expenseId = before.id,
                revision = dao.latestRevision(before.id) + 1,
                sourceType = before.source,
                originalL1 = before.l1Category,
                originalL2 = before.l2Category,
                correctedL1 = after.l1Category,
                correctedL2 = after.l2Category,
                decisionSource = before.decisionSource,
                correctedRuleId = before.appliedRuleId,
                normalizedMerchant = before.normalizedMerchant,
                safeProductSemantic = semantic,
                evidenceId = evidence?.id,
                evidenceState = if (evidence == null) "MISSING" else "PRESENT",
                consentAtCreation = aiEnabled,
                localApplied = canApplyLocally,
                status = when {
                    aiEnabled && semantic.isNotBlank() && !before.normalizedMerchant.isAggregateMerchant() -> "QUEUED"
                    !personalMemoryEnabled() -> "LOCAL_MEMORY_DISABLED"
                    !canApplyLocally -> "BLOCKED_NEEDS_SEMANTIC"
                    else -> "BLOCKED_LEARNING_OFF"
                },
                statusReason = when {
                    aiEnabled && semantic.isNotBlank() && !before.normalizedMerchant.isAggregateMerchant() && !personalMemoryEnabled() -> "个人分类记忆已关闭；仅等待 AI 归纳，不会自动应用本地记忆"
                    aiEnabled && semantic.isNotBlank() && !before.normalizedMerchant.isAggregateMerchant() -> "已本地记住，等待 AI 归纳"
                    !personalMemoryEnabled() -> "个人分类记忆已关闭；已保存修正，不会自动应用"
                    !canApplyLocally -> "商品语义不足或属于聚合商户；已保存修正，不做自动改写或外发"
                    else -> "AI 归纳未开启；已本地记住，不会外发"
                },
                createdAt = now,
                updatedAt = now
            )
        )
        before.appliedRuleId?.let { ruleId -> ruleDao?.registerUserOverride(ruleId, now) }
        if (canApplyLocally) {
            dao.insertMemory(
                PersonalCategoryMemoryEntity(
                    eventId = eventId,
                    expenseId = before.id,
                    normalizedMerchant = before.normalizedMerchant,
                    productFingerprint = semantic,
                    l1Category = after.l1Category,
                    l2Category = after.l2Category,
                    specificity = "MERCHANT_PRODUCT",
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
        if (aiEnabled && semantic.isNotBlank() && !before.normalizedMerchant.isAggregateMerchant()) {
            val jobId = dao.insertJob(
                LearningJobEntity(
                    idempotencyKey = "correction-event:$eventId:ledger-learning-v3",
                    status = "QUEUED",
                    createdAt = now,
                    updatedAt = now
                )
            )
            if (jobId > 0L) dao.linkEventJob(eventId, jobId, now)
        }
        return true
    }
}

internal fun SourceType.isAutomaticLearningSource(): Boolean = this !in setOf(
    SourceType.MANUAL,
    SourceType.CSV,
    SourceType.XLSX,
    SourceType.SUBSCRIPTION_PLAN,
    SourceType.UNKNOWN
)

internal fun String.toFingerprint(): String = lowercase()
    .replace(Regex("\\s+"), " ")
    .trim()
    .takeIf { it.length >= 2 }
    .orEmpty()

internal fun String.isAggregateMerchant(): Boolean = listOf(
    "微信支付", "微信", "支付宝", "美团", "淘宝", "京东", "拼多多", "银行", "信用卡"
).any { aggregate -> contains(aggregate, ignoreCase = true) }
