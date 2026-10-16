package com.nanzhufeng.expensecapture.data.backup

import java.io.File
import java.security.MessageDigest

enum class RestoreMode { REPLACE, MERGE }

enum class RestorePermission {
    SCREENSHOT_MEDIA_ACCESS,
    SCREENSHOT_OVERLAY,
    NOTIFICATION_ACCESS,
    ALL_FILES_ACCESS
}

data class RestorePreview(
    val targetIsEmpty: Boolean,
    val counts: Map<String, Long>,
    val missingAssets: List<MissingAssetDiagnostic>,
    val permissionsToRegrant: Set<RestorePermission>,
    val availableModes: Set<RestoreMode>,
    val includesOriginalImages: Boolean = true
)

data class RestoreSummary(
    val restoredCounts: Map<String, Long>,
    val conflicts: RestoreConflictReport = RestoreConflictReport()
)

data class RestoreConflict(
    val table: String,
    val stableKey: String,
    val reason: String,
    val originalValue: String = ""
)

data class RestoreConflictReport(val conflicts: List<RestoreConflict> = emptyList())

sealed interface RestoreResult {
    data class Success(
        val summary: RestoreSummary,
        val permissionsToRegrant: Set<RestorePermission>,
        val runtimeWarning: String? = null
    ) : RestoreResult
    data class Rejected(val reason: String) : RestoreResult
    data class RolledBack(val reason: String, val runtimeWarning: String? = null) : RestoreResult
}

sealed interface RestoreVerification {
    data object Passed : RestoreVerification
    data class Failed(val problems: List<String>) : RestoreVerification
}

data class RestoreRollbackSnapshot(val id: String, val previousEvidenceGeneration: String?)
data class RestoreEvidenceGeneration(val id: String)

/** 恢复窗口写入闸门：只暂停观察/任务，不改变用户的 desired 配置。 */
interface RestoreRuntimeController {
    suspend fun pauseWrites(): LedgerMutationLease
}

/**
 * 为 JVM fake 和 Room 实现划出的恢复边界。所有 replace 必须由实现放进一个 Room transaction；
 * store 同时负责私有 rollback archive 与 evidence generation 的真实切换。
 */
interface FullBackupRestoreStore {
    suspend fun captureCurrent(): FullBackupSnapshot
    suspend fun isEmpty(snapshot: FullBackupSnapshot): Boolean
    suspend fun createRollbackSnapshot(): RestoreRollbackSnapshot
    suspend fun verifyRollbackSnapshot(snapshot: RestoreRollbackSnapshot): Boolean
    suspend fun requiredRestoreBytes(staged: StagedFullBackup, mode: RestoreMode): Long
    suspend fun prepareEvidenceGeneration(staged: StagedFullBackup, mode: RestoreMode): RestoreEvidenceGeneration
    suspend fun replace(snapshot: FullBackupSnapshot, generation: RestoreEvidenceGeneration)
    suspend fun merge(snapshot: FullBackupSnapshot, generation: RestoreEvidenceGeneration): RestoreConflictReport
    suspend fun commitSettings(snapshot: FullBackupSnapshot): Boolean
    suspend fun verifyRestored(
        snapshot: FullBackupSnapshot,
        mode: RestoreMode,
        generation: RestoreEvidenceGeneration
    ): RestoreVerification = RestoreVerification.Passed
    suspend fun rollback(snapshot: RestoreRollbackSnapshot?, preparedGeneration: RestoreEvidenceGeneration?)
    suspend fun pauseSchedulers()
    suspend fun resumeSchedulers()
}

class FullBackupRestoreCoordinator(
    private val store: FullBackupRestoreStore,
    private val journalStore: RestoreJournalStore,
    private val availableBytes: () -> Long,
    private val runtimeController: RestoreRuntimeController = object : RestoreRuntimeController {
        override suspend fun pauseWrites(): LedgerMutationLease {
            store.pauseSchedulers()
            return object : LedgerMutationLease { override suspend fun close() = store.resumeSchedulers() }
        }
    },
    private val archiveInspector: suspend (File, CharArray?) -> FullBackupInspection = { file, password ->
        FullBackupArchive.inspect(file, password)
    }
) {
    suspend fun inspectAndStage(inputFile: File, password: CharArray? = null): FullBackupInspection =
        archiveInspector(inputFile, password)

    suspend fun preview(staged: StagedFullBackup): RestorePreview {
        validateStaged(staged)
        val current = store.captureCurrent()
        val empty = store.isEmpty(current)
        return RestorePreview(
            targetIsEmpty = empty,
            counts = staged.snapshot.counts(),
            missingAssets = staged.snapshot.missingAssets,
            includesOriginalImages = staged.snapshot.includesOriginalImages,
            permissionsToRegrant = permissionsFor(staged.snapshot),
            availableModes = if (empty) setOf(RestoreMode.REPLACE) else setOf(RestoreMode.REPLACE, RestoreMode.MERGE)
        )
    }

    suspend fun restore(staged: StagedFullBackup, mode: RestoreMode): RestoreResult {
        var rollback: RestoreRollbackSnapshot? = null
        var generation: RestoreEvidenceGeneration? = null
        var runtimeLease: LedgerMutationLease? = null
        try {
            validateStaged(staged)
            val requiredBytes = store.requiredRestoreBytes(staged, mode)
            if (requiredBytes > availableBytes()) return RestoreResult.Rejected("可用空间不足：恢复至少需要 $requiredBytes 字节")
            writeJournal(RestorePhase.STAGED, null, null)
            val current = store.captureCurrent()
            val empty = store.isEmpty(current)
            if (empty && mode != RestoreMode.REPLACE) return reject("空账本只能执行完整替换")
            runtimeLease = runtimeController.pauseWrites()
            rollback = store.createRollbackSnapshot()
            if (!store.verifyRollbackSnapshot(rollback)) return reject("当前账本回滚快照校验失败")
            writeJournal(RestorePhase.SNAPSHOT_READY, rollback.id, rollback.previousEvidenceGeneration)
            generation = store.prepareEvidenceGeneration(staged, mode)
            writeJournal(RestorePhase.FILES_READY, rollback?.id, rollback?.previousEvidenceGeneration, generation.id)
            val conflicts = when (mode) {
                RestoreMode.REPLACE -> {
                    store.replace(staged.snapshot, generation)
                    RestoreConflictReport()
                }
                RestoreMode.MERGE -> store.merge(staged.snapshot, generation)
            }
            writeJournal(RestorePhase.DB_COMMITTED, rollback?.id, rollback?.previousEvidenceGeneration, generation.id)
            if (!store.commitSettings(staged.snapshot)) error("可迁移设置同步提交失败")
            when (val verification = store.verifyRestored(staged.snapshot, mode, generation)) {
                RestoreVerification.Passed -> Unit
                is RestoreVerification.Failed -> error("恢复提交校验失败: ${verification.problems.joinToString("；")}")
            }
            writeJournal(RestorePhase.SETTINGS_COMMITTED, rollback?.id, rollback?.previousEvidenceGeneration, generation.id)
            writeJournal(RestorePhase.COMPLETE_PENDING_RESUME, rollback?.id, rollback?.previousEvidenceGeneration, generation.id)
            val resumeFailure = runCatching { runtimeLease?.close() }.exceptionOrNull()
            runtimeLease = null
            if (resumeFailure != null) {
                val warning = runtimeFailureMessage(resumeFailure)
                persistPendingResumeFailure(rollback, generation, warning)
                return RestoreResult.Success(
                    RestoreSummary(staged.snapshot.counts(), conflicts),
                    permissionsFor(staged.snapshot),
                    warning
                )
            }
            writeJournal(RestorePhase.COMPLETE, rollback?.id, rollback?.previousEvidenceGeneration, generation.id)
            if (!journalStore.clear()) error("恢复完成后无法清理日志")
            return RestoreResult.Success(
                RestoreSummary(staged.snapshot.counts(), conflicts),
                permissionsFor(staged.snapshot)
            )
        } catch (failure: Throwable) {
            val reason = failure.message ?: failure.javaClass.simpleName
            val outcome = rollbackAfterFailure(rollback, generation, reason)
            val resumeFailure = runCatching { runtimeLease?.close() }.exceptionOrNull()
            runtimeLease = null
            if (outcome.completed) {
                if (resumeFailure != null) {
                    val warning = runtimeFailureMessage(resumeFailure)
                    persistRollbackPendingResume(rollback, generation, warning)
                    return outcome.result.copy(runtimeWarning = warning)
                }
                if (!journalStore.clear()) return RestoreResult.RolledBack("$reason；回滚后无法清理恢复日志")
            }
            return outcome.result
        } finally {
            runtimeLease?.close()
        }
    }

    /** Application onCreate 在任何截图/订阅任务启动前调用；非 COMPLETE 日志一律回滚。 */
    suspend fun recoverIfNeeded(): Boolean {
        val journal = journalStore.read() ?: return false
        if (journal.phase == RestorePhase.COMPLETE) {
            if (!journalStore.clear()) error("无法清理已完成的恢复日志")
            return false
        }
        if (journal.phase in setOf(RestorePhase.COMPLETE_PENDING_RESUME, RestorePhase.ROLLBACK_PENDING_RESUME)) {
            val lease = runCatching { runtimeController.pauseWrites() }.getOrElse { failure ->
                persistPendingResumeFailure(journal, runtimeFailureMessage(failure))
                return false
            }
            val resumeFailure = runCatching { lease.close() }.exceptionOrNull()
            if (resumeFailure != null) {
                persistPendingResumeFailure(journal, runtimeFailureMessage(resumeFailure))
                return false
            }
            if (journal.phase == RestorePhase.COMPLETE_PENDING_RESUME) {
                writeJournal(RestorePhase.COMPLETE, journal.rollbackSnapshotId, journal.previousEvidenceGeneration, journal.preparedEvidenceGeneration)
            }
            if (!journalStore.clear()) error("无法清理已完成的恢复日志")
            return true
        }
        if (journal.rollbackSnapshotId == null && journal.phase == RestorePhase.STAGED) {
            // 快照尚未创建时尚未触碰 DB、设置或活动证据目录，只需清除启动前日志。
            if (!journalStore.clear()) error("无法清理未提交的恢复日志")
            return true
        }
        val runtimeLease = runtimeController.pauseWrites()
        writeJournal(RestorePhase.ROLLING_BACK, journal.rollbackSnapshotId, journal.previousEvidenceGeneration, journal.preparedEvidenceGeneration)
        try {
            store.rollback(
                journal.rollbackSnapshotId?.let { RestoreRollbackSnapshot(it, journal.previousEvidenceGeneration) },
                journal.preparedEvidenceGeneration?.let(::RestoreEvidenceGeneration)
            )
            if (!journalStore.clear()) error("回滚后无法清理恢复日志")
            return true
        } finally {
            runtimeLease.close()
        }
    }

    private data class RollbackOutcome(val result: RestoreResult.RolledBack, val completed: Boolean)

    private suspend fun rollbackAfterFailure(
        rollback: RestoreRollbackSnapshot?,
        generation: RestoreEvidenceGeneration?,
        reason: String
    ): RollbackOutcome {
        if (rollback == null) {
            return if (journalStore.clear()) {
                RollbackOutcome(RestoreResult.RolledBack(reason), completed = false)
            } else {
                RollbackOutcome(RestoreResult.RolledBack("$reason；无法清理未提交的恢复日志"), completed = false)
            }
        }
        return try {
            writeJournal(RestorePhase.ROLLING_BACK, rollback?.id, rollback?.previousEvidenceGeneration, generation?.id)
            store.rollback(rollback, generation)
            RollbackOutcome(RestoreResult.RolledBack(reason), completed = true)
        } catch (rollbackFailure: Throwable) {
            RollbackOutcome(
                RestoreResult.RolledBack("$reason；回滚失败: ${rollbackFailure.message ?: rollbackFailure.javaClass.simpleName}"),
                completed = false
            )
        }
    }

    private fun reject(reason: String): RestoreResult.Rejected {
        journalStore.clear()
        return RestoreResult.Rejected(reason)
    }

    private fun writeJournal(
        phase: RestorePhase,
        rollbackId: String?,
        previousGeneration: String?,
        preparedGeneration: String? = null,
        runtimeResumeError: String? = null
    ) {
        check(journalStore.write(RestoreJournal(phase, rollbackId, previousGeneration, preparedGeneration, runtimeResumeError))) {
            "恢复日志同步写入失败: $phase"
        }
    }

    private fun persistPendingResumeFailure(
        rollback: RestoreRollbackSnapshot?,
        generation: RestoreEvidenceGeneration?,
        warning: String
    ) {
        journalStore.write(
            RestoreJournal(
                RestorePhase.COMPLETE_PENDING_RESUME,
                rollback?.id,
                rollback?.previousEvidenceGeneration,
                generation?.id,
                warning
            )
        )
    }

    private fun persistPendingResumeFailure(journal: RestoreJournal, warning: String) {
        journalStore.write(journal.copy(runtimeResumeError = warning))
    }

    private fun persistRollbackPendingResume(
        rollback: RestoreRollbackSnapshot?,
        generation: RestoreEvidenceGeneration?,
        warning: String
    ) {
        journalStore.write(
            RestoreJournal(
                RestorePhase.ROLLBACK_PENDING_RESUME,
                rollback?.id,
                rollback?.previousEvidenceGeneration,
                generation?.id,
                warning
            )
        )
    }

    private fun runtimeFailureMessage(failure: Throwable): String =
        "恢复后调度重启失败: ${failure.message ?: failure.javaClass.simpleName}"

    private fun validateStaged(staged: StagedFullBackup) {
        val requiredBytes = staged.snapshot.assets.filter { it.status == "AVAILABLE" }.sumOf { it.byteSize }
        require(requiredBytes <= availableBytes()) { "可用空间不足：需要 $requiredBytes 字节" }
        staged.snapshot.assets.filter { it.status == "AVAILABLE" }.forEach { asset ->
            val sha = requireNotNull(asset.sha256) { "可用原图缺少 SHA-256: ${asset.assetId}" }
            val file = staged.snapshot.originals[asset.assetId]
                ?: staged.directory.resolve("evidence/originals/$sha.${asset.extension}")
            require(file.isFile && file.canRead()) { "暂存原图不可读: ${asset.assetId}" }
            require(file.length() == asset.byteSize) { "暂存原图大小不匹配: ${asset.assetId}" }
            require(file.sha256() == sha) { "暂存原图哈希不匹配: ${asset.assetId}" }
        }
    }

    // Old backup flags are retained for decoding only; retired capture permissions are not restored.
    @Suppress("UNUSED_PARAMETER")
    private fun permissionsFor(snapshot: FullBackupSnapshot): Set<RestorePermission> = emptySet()

    private fun FullBackupSnapshot.counts(): Map<String, Long> = linkedMapOf(
        "expenses" to expenses.size.toLong(), "notification_evidence" to notificationEvidence.size.toLong(),
        "screenshot_evidence" to screenshotEvidence.size.toLong(), "subscription_plans" to subscriptionPlans.size.toLong(),
        "subscription_occurrences" to subscriptionOccurrences.size.toLong(), "merchant_profiles" to merchantProfiles.size.toLong(),
        "merchant_category_weights" to merchantCategoryWeights.size.toLong(), "managed_categories" to managedCategories.size.toLong(),
        "evidence_assets" to assets.size.toLong(), "subscription_drafts" to subscriptionDrafts.size.toLong(),
        "correction_learning_events" to correctionLearningEvents.size.toLong(),
        "personal_category_memories" to personalCategoryMemories.size.toLong(), "learning_jobs" to learningJobs.size.toLong(),
        "personal_category_rules" to personalCategoryRules.size.toLong(),
        "ledger_learning_corrections" to ledgerLearningCorrections.size.toLong()
    )

    private fun File.sha256(): String = inputStream().use { input ->
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (count > 0) digest.update(buffer, 0, count)
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }
}
