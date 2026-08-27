package com.nanzhufeng.expensecapture.data.repository

import com.nanzhufeng.expensecapture.data.db.CorrectionLearningDao
import com.nanzhufeng.expensecapture.data.db.CorrectionLearningEventEntity
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.db.LearningJobEntity
import com.nanzhufeng.expensecapture.data.db.LedgerLearningDao
import com.nanzhufeng.expensecapture.data.db.PersonalCategoryMemoryEntity
import com.nanzhufeng.expensecapture.data.db.ScreenshotEvidenceEntity
import com.nanzhufeng.expensecapture.domain.model.CategoryCatalog
import com.nanzhufeng.expensecapture.domain.model.CategoryChoice
import com.nanzhufeng.expensecapture.domain.model.SourceType

fun interface CorrectionLearningWriter {
    /** 成功写入本地事件即返回 true；它不等同于已发起 AI 请求。 */
    suspend fun recordSavedAutomaticCorrection(before: ExpenseEntity, after: ExpenseEntity): Boolean
}

object NoopCorrectionLearningWriter : CorrectionLearningWriter {
    override suspend fun recordSavedAutomaticCorrection(before: ExpenseEntity, after: ExpenseEntity): Boolean = false
}

/**
 * 修正学习的唯一写入器。调用方在账单事实提交后，以独立事务原子写入事件、旧事件折叠和本地
 * 记忆；任何异常都会留下账单上的恢复快照并由 Worker 补齐，绝不能阻断用户的本地修正事实。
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
        // 用户备注是编辑页唯一可修改的项目语义；为空时才退回自动原始文字。
        val semantic = after.userRemark.orEmpty().trim()
            .ifBlank { before.rawText }
            .toExternalProductSemantic()
            .toFingerprint()
        val evidence = importedEvidenceForExpense(before.id)
        val canApplyLocally = personalMemoryEnabled() && semantic.hasEnoughLearningKeywords()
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
                    aiEnabled && semantic.hasEnoughLearningKeywords() -> "QUEUED"
                    !personalMemoryEnabled() -> "LOCAL_MEMORY_DISABLED"
                    !canApplyLocally -> "BLOCKED_NEEDS_SEMANTIC"
                    else -> "BLOCKED_LEARNING_OFF"
                },
                statusReason = when {
                    aiEnabled && semantic.hasEnoughLearningKeywords() && !personalMemoryEnabled() -> "个人分类记忆已关闭；仅等待 AI 归纳，不会自动应用本地记忆"
                    aiEnabled && semantic.hasEnoughLearningKeywords() -> "已本地记住，等待 AI 归纳"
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
        if (aiEnabled && semantic.hasEnoughLearningKeywords()) {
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

/**
 * 本地学习不再要求整段 OCR 完全一致。中文连续文本拆为二字词片段，英文/数字保留完整词，
 * 这样“冰拿铁咖啡”和“热拿铁咖啡”会共享“拿铁、铁咖、咖啡”等可解释关键词。
 */
internal fun String.toLearningKeywords(): Set<String> = buildSet {
    Regex("[\\p{IsHan}]{2,}|[A-Za-z]{2,}|\\d{2,}")
        .findAll(lowercase())
        .map { it.value }
        .forEach { segment ->
            if (segment.all { it.isHanScript() }) {
                segment.windowed(size = 2, step = 1, partialWindows = false)
                    .filterNot(::isGenericLearningKeyword)
                    .forEach(::add)
            } else if (!isGenericLearningKeyword(segment)) {
                add(segment)
            }
        }
}

private fun Char.isHanScript(): Boolean = Character.UnicodeScript.of(this.code) == Character.UnicodeScript.HAN

private fun isGenericLearningKeyword(keyword: String): Boolean = keyword in setOf(
    "支付", "付款", "收款", "订单", "交易", "账单", "金额", "实付", "商户", "商品", "服务", "成功", "时间",
    "the", "and", "for", "from", "with", "order", "payment", "transaction"
)

internal fun String.hasEnoughLearningKeywords(): Boolean = toLearningKeywords().size >= 2

internal data class PersonalCategoryMemoryMatch(
    val choice: CategoryChoice,
    val memory: PersonalCategoryMemoryEntity,
    val matchedKeywords: Set<String>
)

/**
 * 同一商户下至少两个关键词重合即可成为候选；只有分类唯一胜出时才自动应用。
 * 这是“先宽松命中、再处理明显冲突”，而非旧的商户+全文 OCR 精确等值比较。
 */
internal fun resolvePersonalCategoryMemory(
    semantic: String,
    memories: List<PersonalCategoryMemoryEntity>
): PersonalCategoryMemoryMatch? {
    val incomingKeywords = semantic.toLearningKeywords()
    if (incomingKeywords.size < 2) return null
    val candidates = memories.mapNotNull { memory ->
        val overlap = incomingKeywords.intersect(memory.productFingerprint.toLearningKeywords())
        if (overlap.size < 2) return@mapNotNull null
        val choice = CategoryCatalog.normalizeStoredChoice(memory.l1Category, memory.l2Category)
        PersonalCategoryMemoryMatch(choice, memory, overlap)
    }
    if (candidates.isEmpty()) return null
    val grouped = candidates.groupBy(PersonalCategoryMemoryMatch::choice)
    val ranked = grouped.entries.sortedWith(
        compareByDescending<Map.Entry<CategoryChoice, List<PersonalCategoryMemoryMatch>>> { entry -> entry.value.size }
            .thenByDescending { entry -> entry.value.maxOf { it.matchedKeywords.size } }
    )
    val winner = ranked.first()
    val runnerUp = ranked.getOrNull(1)
    if (runnerUp != null && runnerUp.value.size == winner.value.size &&
        runnerUp.value.maxOf { it.matchedKeywords.size } == winner.value.maxOf { it.matchedKeywords.size }
    ) return null
    return winner.value.maxWithOrNull(
        compareBy<PersonalCategoryMemoryMatch> { it.memory.pinned }
            .thenBy { it.matchedKeywords.size }
            .thenBy { it.memory.updatedAt }
    )
}
