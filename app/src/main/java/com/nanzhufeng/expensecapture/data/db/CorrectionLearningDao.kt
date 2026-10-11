package com.nanzhufeng.expensecapture.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.nanzhufeng.expensecapture.domain.model.L1Category
import kotlinx.coroutines.flow.Flow

@Dao
interface CorrectionLearningDao {
    @Query("SELECT * FROM correction_learning_events ORDER BY id")
    suspend fun listAllEvents(): List<CorrectionLearningEventEntity>

    @Query("SELECT * FROM correction_learning_events WHERE expenseId = :expenseId ORDER BY revision DESC, id DESC")
    suspend fun eventsForExpense(expenseId: Long): List<CorrectionLearningEventEntity>

    @Query("SELECT * FROM correction_learning_events WHERE normalizedMerchant = :merchant AND status NOT IN ('SUPERSEDED', 'LOCAL_MEMORY_DISABLED') ORDER BY createdAt DESC, id DESC")
    suspend fun eventsForMerchant(merchant: String): List<CorrectionLearningEventEntity>

    @Query("SELECT * FROM personal_category_memories ORDER BY id")
    suspend fun listAllMemories(): List<PersonalCategoryMemoryEntity>

    @Query("SELECT * FROM learning_jobs ORDER BY id")
    suspend fun listAllJobs(): List<LearningJobEntity>
    @Query("SELECT * FROM correction_learning_events ORDER BY createdAt DESC, id DESC LIMIT :limit")
    fun observeRecentEvents(limit: Int): Flow<List<CorrectionLearningEventEntity>>
    @Query("SELECT COALESCE(MAX(revision), 0) FROM correction_learning_events WHERE expenseId = :expenseId")
    suspend fun latestRevision(expenseId: Long): Int

    @Query("SELECT EXISTS(SELECT 1 FROM correction_learning_events WHERE expenseId = :expenseId)")
    suspend fun hasEventForExpense(expenseId: Long): Boolean

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertEvent(event: CorrectionLearningEventEntity): Long

    @Query(
        "UPDATE correction_learning_events SET status = 'SUPERSEDED', statusReason = :reason, updatedAt = :now " +
            "WHERE expenseId = :expenseId AND status IN ('LOCAL_APPLIED', 'QUEUED', 'LOCAL_MEMORY_DISABLED', 'BLOCKED_LEARNING_OFF', 'BLOCKED_NO_MODEL', 'BLOCKED_NEEDS_SEMANTIC', 'BLOCKED_PENDING_CONSENT', 'BACKFILLED_LOCAL', 'BACKFILLED_NEEDS_SEMANTIC', 'RECOVERED_AFTER_SAVE', 'RECOVERED_NEEDS_SEMANTIC')"
    )
    suspend fun supersedeUnconsumedEvents(expenseId: Long, reason: String, now: Long): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertMemory(memory: PersonalCategoryMemoryEntity): Long

    @Query("UPDATE personal_category_memories SET enabled = 0, updatedAt = :now WHERE expenseId = :expenseId AND enabled = 1")
    suspend fun disableMemoriesForExpense(expenseId: Long, now: Long): Int

    @Query(
        "SELECT * FROM personal_category_memories WHERE normalizedMerchant = :merchant AND productFingerprint = :fingerprint " +
            "AND enabled = 1 AND specificity = 'MERCHANT_PRODUCT' ORDER BY pinned DESC, updatedAt DESC, id DESC"
    )
    suspend fun activeSpecificMemories(merchant: String, fingerprint: String): List<PersonalCategoryMemoryEntity>

    @Query("UPDATE personal_category_memories SET lastAppliedAt = :now, updatedAt = :now WHERE id = :id")
    suspend fun markMemoryApplied(id: Long, now: Long): Int

    @Query("SELECT COUNT(*) FROM correction_learning_events WHERE status <> 'SUPERSEDED'")
    suspend fun countActiveEvents(): Int

    /** 已被模型评估但未形成规则的样本只保留给本地聚合，不反复占用模型批次和费用。 */
    @Query("SELECT * FROM correction_learning_events WHERE status = 'QUEUED' AND excludedFromAi = 0 ORDER BY createdAt, id LIMIT :limit")
    suspend fun listAiRunnableEvents(limit: Int): List<CorrectionLearningEventEntity>

    /**
     * 本地两条规则查看所有未替代、确实改过分类且语义完整的本地修正。
     * 这不受模型队列、是否允许外发或历史回填状态影响；这些状态只能限制网络请求，
     * 不能阻断用户自己的两条同商户同目标分类规则。
     */
    @Query("SELECT * FROM correction_learning_events WHERE status NOT IN ('ANALYZED', 'SUPERSEDED', 'LOCAL_MEMORY_DISABLED', 'BLOCKED_NEEDS_SEMANTIC', 'BACKFILLED_NEEDS_SEMANTIC', 'RECOVERED_NEEDS_SEMANTIC') AND (originalL1 <> correctedL1 OR originalL2 <> correctedL2 OR originalEventType <> correctedEventType OR originalSource <> correctedSource OR originalCurrencyCode <> correctedCurrencyCode OR originalRemark <> correctedRemark) AND TRIM(safeProductSemantic) <> '' ORDER BY createdAt, id")
    suspend fun listAllAiRuleEvidence(): List<CorrectionLearningEventEntity>

    @Query("SELECT COUNT(*) FROM correction_learning_events WHERE status = 'QUEUED' AND excludedFromAi = 0")
    suspend fun countQueuedAiEvents(): Int

    @Query("UPDATE correction_learning_events SET status = :status, statusReason = :reason, usageId = :usageId, updatedAt = :now WHERE id IN (:ids)")
    suspend fun updateEventsForRun(ids: List<Long>, status: String, reason: String, usageId: Long?, now: Long): Int

    @Query("UPDATE correction_learning_events SET status = 'QUEUED', statusReason = '模型已恢复可用，等待归纳', updatedAt = :now WHERE status = 'BLOCKED_NO_MODEL' AND consentAtCreation = 1 AND excludedFromAi = 0")
    suspend fun requeueModelBlockedEvents(now: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertJob(job: LearningJobEntity): Long

    /** 崩溃或进程被杀后，过期租约可重新领取；不依赖 WorkManager 的内存状态。 */
    @Query("UPDATE learning_jobs SET status = 'QUEUED', statusReason = '上次运行未完成，已恢复重试', leaseUntil = NULL, updatedAt = :now WHERE status = 'RUNNING' AND leaseUntil IS NOT NULL AND leaseUntil <= :now")
    suspend fun recoverExpiredJobLeases(now: Long): Int

    @Query(
        "UPDATE learning_jobs SET status = 'RUNNING', statusReason = '', attempt = attempt + 1, leaseUntil = :leaseUntil, updatedAt = :now " +
            "WHERE id = :jobId AND (status IN ('QUEUED', 'RETRY', 'WAITING_FOR_MODEL') AND (nextRunAt IS NULL OR nextRunAt <= :now))"
    )
    suspend fun claimJob(jobId: Long, now: Long, leaseUntil: Long): Int

    @Query("UPDATE learning_jobs SET status = :status, statusReason = :reason, nextRunAt = :nextRunAt, leaseUntil = NULL, usageId = :usageId, errorCategory = :errorCategory, updatedAt = :now WHERE id IN (:ids)")
    suspend fun finishJobs(ids: List<Long>, status: String, reason: String, nextRunAt: Long?, usageId: Long?, errorCategory: String, now: Long): Int

    @Query("UPDATE correction_learning_events SET jobId = :jobId, updatedAt = :now WHERE id = :eventId")
    suspend fun linkEventJob(eventId: Long, jobId: Long, now: Long): Int

    @Query("SELECT * FROM correction_learning_events WHERE id = :id LIMIT 1")
    suspend fun eventById(id: Long): CorrectionLearningEventEntity?

    @Query("SELECT * FROM correction_learning_events WHERE expenseId = :expenseId AND revision = :revision LIMIT 1")
    suspend fun eventByExpenseAndRevision(expenseId: Long, revision: Int): CorrectionLearningEventEntity?

    @Query("UPDATE correction_learning_events SET status = :status, statusReason = :reason, updatedAt = :now WHERE id = :id")
    suspend fun updateEventStatus(id: Long, status: String, reason: String, now: Long): Int

    @Query("SELECT * FROM personal_category_memories WHERE id = :id LIMIT 1")
    suspend fun memoryById(id: Long): PersonalCategoryMemoryEntity?

    @Query("SELECT * FROM personal_category_memories WHERE eventId = :eventId LIMIT 1")
    suspend fun memoryByEventId(eventId: Long): PersonalCategoryMemoryEntity?

    @Query("SELECT COUNT(DISTINCT l1Category || '\u001F' || l2Category) FROM personal_category_memories WHERE normalizedMerchant = :merchant AND enabled = 1")
    suspend fun activeCategoryCountForMerchant(merchant: String): Int

    @Query("SELECT * FROM personal_category_memories WHERE normalizedMerchant = :merchant AND enabled = 1")
    suspend fun activeMemoriesForMerchant(merchant: String): List<PersonalCategoryMemoryEntity>

    @Query("UPDATE correction_learning_events SET correctedL1 = :l1, correctedL2 = :l2 WHERE id = :id")
    suspend fun updateEventCategory(id: Long, l1: L1Category, l2: String): Int

    @Query("DELETE FROM correction_learning_events")
    suspend fun deleteEvents(): Int

    @Query("DELETE FROM personal_category_memories")
    suspend fun deleteMemories(): Int

    @Query("DELETE FROM learning_jobs")
    suspend fun deleteJobs(): Int
}
