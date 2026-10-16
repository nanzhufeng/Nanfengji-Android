package com.nanzhufeng.expensecapture.data.backup

import androidx.room.withTransaction
import com.nanzhufeng.expensecapture.data.db.AppDatabase
import com.nanzhufeng.expensecapture.data.db.CategoryDao
import com.nanzhufeng.expensecapture.data.db.CorrectionLearningDao
import com.nanzhufeng.expensecapture.data.db.CorrectionLearningEventEntity
import com.nanzhufeng.expensecapture.data.db.CaptureReviewDao
import com.nanzhufeng.expensecapture.data.db.CaptureReviewEntity
import com.nanzhufeng.expensecapture.data.db.EvidenceAssetDao
import com.nanzhufeng.expensecapture.data.db.ExpenseDao
import com.nanzhufeng.expensecapture.data.db.MerchantLearningDao
import com.nanzhufeng.expensecapture.data.db.NotificationEvidenceDao
import com.nanzhufeng.expensecapture.data.db.ScreenshotEvidenceDao
import com.nanzhufeng.expensecapture.data.db.SubscriptionDao
import com.nanzhufeng.expensecapture.data.db.EvidenceAssetEntity
import com.nanzhufeng.expensecapture.data.db.EvidenceAssetSource
import com.nanzhufeng.expensecapture.data.db.EvidenceAssetStatus
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.db.LedgerLearningCorrectionEntity
import com.nanzhufeng.expensecapture.data.db.LedgerLearningDao
import com.nanzhufeng.expensecapture.data.db.LearningJobEntity
import com.nanzhufeng.expensecapture.data.db.ManagedCategoryEntity
import com.nanzhufeng.expensecapture.data.db.MerchantCategoryWeightEntity
import com.nanzhufeng.expensecapture.data.db.MerchantProfileEntity
import com.nanzhufeng.expensecapture.data.db.NotificationEvidenceEntity
import com.nanzhufeng.expensecapture.data.db.PersonalCategoryMemoryEntity
import com.nanzhufeng.expensecapture.data.db.PersonalCategoryRuleEntity
import com.nanzhufeng.expensecapture.data.db.RateSource
import com.nanzhufeng.expensecapture.data.db.RateStatus
import com.nanzhufeng.expensecapture.data.db.ScreenshotEvidenceEntity
import com.nanzhufeng.expensecapture.data.db.SubscriptionOccurrenceEntity
import com.nanzhufeng.expensecapture.data.db.SubscriptionPlanEntity
import com.nanzhufeng.expensecapture.data.evidence.EvidenceGenerationStore
import com.nanzhufeng.expensecapture.data.subscription.SubscriptionEditorDraft
import com.nanzhufeng.expensecapture.data.subscription.SubscriptionEditorDraftStore
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import com.nanzhufeng.expensecapture.domain.subscription.SubscriptionCadence
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID

/** 将真实 Room transaction 与九个 DAO 收口，JVM 可用记录型实现验证恢复边界。 */
interface RoomRestoreDaoBundle {
    val expenseDao: ExpenseDao
    val notificationEvidenceDao: NotificationEvidenceDao
    val screenshotEvidenceDao: ScreenshotEvidenceDao
    val evidenceAssetDao: EvidenceAssetDao
    val subscriptionDao: SubscriptionDao
    val merchantLearningDao: MerchantLearningDao
    val categoryDao: CategoryDao
    val correctionLearningDao: CorrectionLearningDao
    val ledgerLearningDao: LedgerLearningDao
    val captureReviewDao: CaptureReviewDao get() = error("复核任务恢复未配置")
    suspend fun <T> runInTransaction(block: suspend () -> T): T
}

class AppDatabaseRoomRestoreDaoBundle(private val database: AppDatabase) : RoomRestoreDaoBundle {
    override val expenseDao get() = database.expenseDao()
    override val notificationEvidenceDao get() = database.notificationEvidenceDao()
    override val screenshotEvidenceDao get() = database.screenshotEvidenceDao()
    override val evidenceAssetDao get() = database.evidenceAssetDao()
    override val subscriptionDao get() = database.subscriptionDao()
    override val merchantLearningDao get() = database.merchantLearningDao()
    override val categoryDao get() = database.categoryDao()
    override val correctionLearningDao get() = database.correctionLearningDao()
    override val ledgerLearningDao get() = database.ledgerLearningDao()
    override val captureReviewDao get() = database.captureReviewDao()
    override suspend fun <T> runInTransaction(block: suspend () -> T): T = database.withTransaction { block() }
}

/** Android/Room 实现：每次替换在一个 Room transaction 中清空并重建九张表。 */
class RoomFullBackupRestoreStore(
    private val daoBundle: RoomRestoreDaoBundle,
    private val backupRepository: FullBackupRepository,
    private val settingsStore: AppSettingsSnapshotStore,
    private val draftStore: SubscriptionEditorDraftStore,
    private val generations: EvidenceGenerationStore,
    private val rollbackDirectory: File,
    private val tempOperations: BackupTempOperations,
    private val pause: suspend () -> Unit,
    private val resume: suspend () -> Unit
) : FullBackupRestoreStore {
    private var pendingGeneration: RestoreEvidenceGeneration? = null
    private var pendingDrafts: Map<String, SubscriptionEditorDraft> = emptyMap()
    private var pendingMode: RestoreMode = RestoreMode.REPLACE
    private var expectedTableCounts: Map<String, Int>? = null

    override suspend fun captureCurrent(): FullBackupSnapshot = when (val captured = backupRepository.captureSnapshot()) {
        is FullBackupCaptureResult.Ready -> captured.snapshot
        is FullBackupCaptureResult.Rejected -> error("无法创建当前账本恢复快照: ${captured.reason}")
    }

    override suspend fun isEmpty(snapshot: FullBackupSnapshot): Boolean =
        snapshot.expenses.isEmpty() && snapshot.notificationEvidence.isEmpty() &&
            snapshot.screenshotEvidence.isEmpty() && snapshot.subscriptionPlans.isEmpty() &&
            snapshot.subscriptionOccurrences.isEmpty() && snapshot.merchantProfiles.isEmpty() &&
            snapshot.merchantCategoryWeights.isEmpty() && snapshot.managedCategories.none { !it.builtIn } &&
            snapshot.assets.isEmpty() && snapshot.subscriptionDrafts.isEmpty() &&
            snapshot.correctionLearningEvents.isEmpty() && snapshot.personalCategoryMemories.isEmpty() &&
            snapshot.learningJobs.isEmpty() && snapshot.personalCategoryRules.isEmpty() &&
            snapshot.ledgerLearningCorrections.isEmpty()

    override suspend fun createRollbackSnapshot(): RestoreRollbackSnapshot {
        val snapshot = captureCurrent()
        if (!rollbackDirectory.exists() && !rollbackDirectory.mkdirs()) error("无法创建回滚目录")
        val id = "rollback-${UUID.randomUUID()}"
        val file = rollbackDirectory.resolve("$id.zip")
        FileOutputStream(file).use { output ->
            when (val result = FullBackupArchive.write(snapshot, output, password = null, tempOperations = tempOperations)) {
                is FullBackupWriteResult.Success -> Unit
                is FullBackupWriteResult.Rejected -> error("写入回滚快照失败: ${result.reason}")
            }
        }
        return RestoreRollbackSnapshot(id, generations.activeGeneration())
    }

    override suspend fun verifyRollbackSnapshot(snapshot: RestoreRollbackSnapshot): Boolean {
        val file = rollbackDirectory.resolve("${snapshot.id}.zip")
        return when (val inspection = FullBackupArchive.inspect(file, password = null, limits = ArchiveSafetyLimits(), tempOperations = tempOperations)) {
            is FullBackupInspection.Ready -> runCatching { inspection.staged.close() }.isSuccess
            else -> false
        }
    }

    override suspend fun requiredRestoreBytes(staged: StagedFullBackup, mode: RestoreMode): Long {
        val archiveBytes = staged.snapshot.assets.filter { it.status == EvidenceAssetStatus.AVAILABLE.name }.sumOf { it.byteSize }
        val currentBytes = if (mode == RestoreMode.MERGE) {
            captureCurrent().assets.filter { it.status == EvidenceAssetStatus.AVAILABLE.name }.sumOf { it.byteSize }
        } else 0L
        // 回滚 ZIP 至少需容纳现有原图；额外预留元数据、ZIP 和文件系统安全边际。
        val rollbackBytes = captureCurrent().assets.filter { it.status == EvidenceAssetStatus.AVAILABLE.name }.sumOf { it.byteSize }
        return archiveBytes + currentBytes + rollbackBytes + SAFE_SPACE_MARGIN_BYTES
    }

    override suspend fun prepareEvidenceGeneration(staged: StagedFullBackup, mode: RestoreMode): RestoreEvidenceGeneration {
        val id = "restore-${UUID.randomUUID()}"
        val generationRoot = generations.generationDirectory(id)
        if (mode == RestoreMode.MERGE) {
            val current = captureCurrent()
            current.assets.filter { it.status == EvidenceAssetStatus.AVAILABLE.name }.forEach { asset ->
                val sha = requireNotNull(asset.sha256) { "当前可用资源缺少 SHA-256" }
                val source = requireNotNull(current.originals[asset.assetId]) { "当前可用原图不可读: ${asset.assetId}" }
                val target = generationRoot.resolve("originals/$sha.${asset.extension}")
                target.parentFile?.mkdirs()
                materialize(source, target, sha, asset.byteSize)
            }
        }
        staged.snapshot.assets.filter { it.status == EvidenceAssetStatus.AVAILABLE.name }.forEach { asset ->
            val sha = requireNotNull(asset.sha256) { "AVAILABLE 资源缺少 SHA-256" }
            val source = staged.snapshot.originals[asset.assetId]
                ?: staged.directory.resolve("evidence/originals/$sha.${asset.extension}")
            val target = generationRoot.resolve("originals/$sha.${asset.extension}")
            target.parentFile?.mkdirs()
            if (target.exists()) {
                require(target.length() == asset.byteSize && target.sha256() == sha) {
                    "已物化原图与归档哈希不一致: ${target.name}"
                }
            } else {
                copyAndVerify(source, target, sha, asset.byteSize)
            }
        }
        pendingGeneration = RestoreEvidenceGeneration(id)
        return pendingGeneration!!
    }

    override suspend fun replace(snapshot: FullBackupSnapshot, generation: RestoreEvidenceGeneration) {
        daoBundle.runInTransaction { replaceAllTables(snapshot.withCurrentCategoryNames()) }
        pendingGeneration = generation
        pendingMode = RestoreMode.REPLACE
        expectedTableCounts = snapshot.tableCounts()
    }

    override suspend fun merge(snapshot: FullBackupSnapshot, generation: RestoreEvidenceGeneration): RestoreConflictReport =
        daoBundle.runInTransaction { mergeTables(snapshot.withCurrentCategoryNames(daoBundle.categoryDao.listAll()), generation) }

    override suspend fun commitSettings(snapshot: FullBackupSnapshot): Boolean {
        val settingsCommitted = if (pendingMode == RestoreMode.REPLACE) {
            settingsStore.replace(snapshot.settings)
        } else {
            val current = settingsStore.read()
            settingsStore.replace(
                current.copy(
                    screenshotCaptureDesiredEnabled = current.screenshotCaptureDesiredEnabled,
                    guidedPlatformIds = current.guidedPlatformIds + snapshot.settings.guidedPlatformIds
                )
            )
        }
        if (!settingsCommitted) return false
        val draftsCommitted = if (pendingMode == RestoreMode.REPLACE) {
            draftStore.replaceAll(pendingDrafts)
        } else {
            draftStore.mergeAll(pendingDrafts)
        }
        if (!draftsCommitted) return false
        val generation = requireNotNull(pendingGeneration) { "没有待切换的证据 generation" }
        return generations.activate(generation.id)
    }

    override suspend fun verifyRestored(
        snapshot: FullBackupSnapshot,
        mode: RestoreMode,
        generation: RestoreEvidenceGeneration
    ): RestoreVerification {
        val problems = mutableListOf<String>()
        val expected = expectedTableCounts ?: snapshot.tableCounts()
        val actual = tableCounts()
        expected.forEach { (table, expectedCount) ->
            if (actual[table] != expectedCount) problems += "$table 数量不一致: 期望 $expectedCount，实际 ${actual[table]}"
        }
        val expenses = daoBundle.expenseDao.listAll()
        val expenseIds = expenses.mapTo(mutableSetOf()) { it.id }
        val assets = daoBundle.evidenceAssetDao.listAll()
        val assetIds = assets.mapTo(mutableSetOf()) { it.assetId }
        daoBundle.notificationEvidenceDao.listAll().forEach { row ->
            if (row.linkedExpenseId != null && row.linkedExpenseId !in expenseIds) problems += "notification_evidence ${row.id} 引用不存在的流水"
        }
        daoBundle.screenshotEvidenceDao.listAll().forEach { row ->
            if (row.linkedExpenseId != null && row.linkedExpenseId !in expenseIds) problems += "screenshot_evidence ${row.id} 引用不存在的流水"
            if (row.assetId != null && row.assetId !in assetIds) problems += "screenshot_evidence ${row.id} 引用不存在的资源"
        }
        val planIds = daoBundle.subscriptionDao.allPlans().mapTo(mutableSetOf()) { it.id }
        daoBundle.subscriptionDao.allOccurrences().forEach { row ->
            if (row.planId !in planIds || row.expenseId !in expenseIds) problems += "subscription_occurrences ${row.id} 关联不完整"
        }
        if (generations.activeGeneration() != generation.id) problems += "活动 evidence generation 未切换到 ${generation.id}"
        assets.filter { it.status == EvidenceAssetStatus.AVAILABLE }.forEach { asset ->
            val file = runCatching { generations.resolve(asset.relativePath) }.getOrNull()
            if (file == null || !file.isFile || !file.canRead()) {
                problems += "AVAILABLE 资源不可读: ${asset.assetId}"
            } else if (file.length() != asset.byteSize || file.sha256() != asset.sha256) {
                problems += "AVAILABLE 资源校验失败: ${asset.assetId}"
            } else {
                runCatching { FileInputStream(file).use { it.read() } }.onFailure {
                    problems += "AVAILABLE 资源无法打开: ${asset.assetId}"
                }
            }
        }
        return if (problems.isEmpty()) RestoreVerification.Passed else RestoreVerification.Failed(problems)
    }

    override suspend fun rollback(snapshot: RestoreRollbackSnapshot?, preparedGeneration: RestoreEvidenceGeneration?) {
        val rollback = requireNotNull(snapshot) { "恢复日志缺少回滚快照" }
        val file = rollbackDirectory.resolve("${rollback.id}.zip")
        val inspection = FullBackupArchive.inspect(file, password = null, limits = ArchiveSafetyLimits(), tempOperations = tempOperations)
        val staged = (inspection as? FullBackupInspection.Ready)?.staged
            ?: error("无法读取回滚快照")
        try {
            val rollbackDrafts = daoBundle.runInTransaction { replaceAllTables(staged.snapshot) }
            check(settingsStore.replace(staged.snapshot.settings)) { "恢复回滚设置失败" }
            check(draftStore.replaceAll(rollbackDrafts)) { "恢复回滚草稿失败" }
            check(generations.activate(rollback.previousEvidenceGeneration)) { "恢复旧证据 generation 失败" }
            preparedGeneration?.let { generations.removeGeneration(it.id) }
        } finally {
            staged.close()
        }
    }

    override suspend fun pauseSchedulers() = pause()
    override suspend fun resumeSchedulers() = resume()

    private suspend fun replaceAllTables(snapshot: FullBackupSnapshot): Map<String, SubscriptionEditorDraft> {
        val expenseDao = daoBundle.expenseDao
        val notificationDao = daoBundle.notificationEvidenceDao
        val screenshotDao = daoBundle.screenshotEvidenceDao
        val assetDao = daoBundle.evidenceAssetDao
        val subscriptionDao = daoBundle.subscriptionDao
        val learningDao = daoBundle.merchantLearningDao
        val categoryDao = daoBundle.categoryDao
        val reviewDao = daoBundle.captureReviewDao
        val correctionDao = daoBundle.correctionLearningDao
        val legacyLearningDao = daoBundle.ledgerLearningDao
        reviewDao.deleteAll(); notificationDao.deleteAll(); screenshotDao.deleteAll(); subscriptionDao.deleteAllOccurrences()
        subscriptionDao.deleteAllPlans(); expenseDao.deleteAll(); assetDao.deleteAll()
        learningDao.deleteProfiles(); learningDao.deleteWeights(); categoryDao.deleteAll()
        correctionDao.deleteMemories(); correctionDao.deleteEvents(); correctionDao.deleteJobs()
        legacyLearningDao.deleteCorrections(); legacyLearningDao.deleteRules()

        val expenseIds = snapshot.expenses.associate { row -> row.id to expenseDao.insert(row.toEntity()) }
        val assetIds = mutableMapOf<String, String>()
        snapshot.assets.forEach { row ->
            val asset = row.toEntity()
            check(assetDao.insertIgnore(asset) != -1L) { "恢复资源 ID 冲突: ${asset.assetId}" }
            assetIds[row.assetId] = asset.assetId
        }
        val notificationIds = snapshot.notificationEvidence.associate { row -> row.id to notificationDao.insert(row.toEntity(row.linkedExpenseId?.let(expenseIds::get))) }
        val screenshotIds = snapshot.screenshotEvidence.associate { row -> row.id to screenshotDao.insert(row.toEntity(row.linkedExpenseId?.let(expenseIds::get), row.assetId?.let(assetIds::get))) }
        snapshot.captureReviews.forEach { row ->
            val sourceId = when (row.sourceKind) { "NOTIFICATION" -> notificationIds["notification:${row.sourceEvidenceId}"]; "SCREENSHOT" -> screenshotIds["screenshot:${row.sourceEvidenceId}"]; else -> row.sourceEvidenceId }
            requireNotNull(sourceId) { "复核任务缺少来源证据: ${row.taskKey}" }
            check(reviewDao.insertIgnore(row.toEntity(sourceId, row.linkedExpenseId?.let(expenseIds::get))) != -1L) { "恢复复核任务冲突: ${row.taskKey}" }
        }
        val planIds = snapshot.subscriptionPlans.associate { row -> row.id to subscriptionDao.insertPlan(row.toEntity()) }
        snapshot.subscriptionOccurrences.forEach { row ->
            check(subscriptionDao.insertOccurrenceIgnore(
                SubscriptionOccurrenceEntity(
                    planId = requireNotNull(planIds[row.planId]) { "执行记录缺少计划: ${row.planId}" },
                    periodKey = row.periodKey, scheduledAt = row.scheduledAt,
                    expenseId = requireNotNull(expenseIds[row.expenseId]) { "执行记录缺少流水: ${row.expenseId}" },
                    createdAt = row.createdAt
                )
            ) != -1L) { "恢复执行记录冲突: ${row.id}" }
        }
        snapshot.merchantProfiles.forEach { learningDao.upsertProfile(it.toEntity()) }
        learningDao.upsertWeights(snapshot.merchantCategoryWeights.map { it.toEntity() })
        categoryDao.upsertAll(snapshot.managedCategories.map { it.toEntity() })
        restoreLearningTables(snapshot, expenseIds, screenshotIds)
        val drafts = snapshot.subscriptionDrafts.toDrafts(planIds)
        pendingDrafts = drafts
        return drafts
    }

    private suspend fun mergeTables(snapshot: FullBackupSnapshot, generation: RestoreEvidenceGeneration): RestoreConflictReport {
        val beforeCounts = tableCounts()
        val validated = validateMergeSnapshot(snapshot)
        val safeSnapshot = validated.first
        val conflicts = validated.second.toMutableList()
        val expenseDao = daoBundle.expenseDao
        val subscriptionDao = daoBundle.subscriptionDao
        val assetDao = daoBundle.evidenceAssetDao
        val categoryDao = daoBundle.categoryDao
        val learningDao = daoBundle.merchantLearningDao
        val expenseIds = mutableMapOf<String, Long>()
        val addedExpenseIds = mutableSetOf<String>()
        var addedExpenses = 0; var addedAssets = 0; var addedPlans = 0; var addedOccurrences = 0
        var addedNotifications = 0; var addedScreenshots = 0; var addedProfiles = 0; var addedWeights = 0; var addedCategories = 0
        safeSnapshot.expenses.forEach { row ->
            val evidenceMatch = row.importEvidence.takeIf { it.isNotBlank() }?.let { expenseDao.findByImportEvidence(it) }
            val existing = evidenceMatch ?: row.dedupGroupId.takeIf { it.isNotBlank() }?.let { expenseDao.findByDedupGroupId(it) }
            if (existing == null) { expenseIds[row.id] = expenseDao.insert(row.toEntity()); addedExpenses++; addedExpenseIds += row.id } else expenseIds[row.id] = existing.id
        }
        val assetIds = mutableMapOf<String, String>()
        safeSnapshot.assets.forEach { row ->
            val existing = row.sha256?.let { assetDao.findByHash(it) }
            if (existing == null) {
                val restored = row.toEntity().copy(source = EvidenceAssetSource.BACKUP_RESTORE)
                check(assetDao.insertIgnore(restored) != -1L) { "合并资源 ID 冲突: ${restored.assetId}" }
                assetIds[row.assetId] = restored.assetId
                addedAssets++
            } else assetIds[row.assetId] = existing.assetId
        }
        safeSnapshot.managedCategories.forEach { row ->
            val existing = categoryDao.findByKey(row.key)
            if (existing == null) { categoryDao.upsert(row.toEntity()); addedCategories++ }
            else if (existing != row.toEntity()) conflicts += RestoreConflict("managed_categories", row.key, "同键分类内容不同")
        }
        safeSnapshot.merchantProfiles.forEach { row ->
            val existing = learningDao.profileForMerchant(row.normalizedMerchant)
            if (existing == null) { learningDao.upsertProfile(row.toEntity()); addedProfiles++ }
            else if (existing != row.toEntity()) conflicts += RestoreConflict("merchant_profiles", row.normalizedMerchant, "商户画像冲突")
        }
        safeSnapshot.merchantCategoryWeights.forEach { row ->
            val existing = learningDao.weightsForMerchant(row.normalizedMerchant).firstOrNull { it.l1Category.name == row.l1Category }
            if (existing == null) { learningDao.upsertWeights(listOf(row.toEntity())); addedWeights++ }
            else if (existing != row.toEntity()) conflicts += RestoreConflict("merchant_category_weights", "${row.normalizedMerchant}:${row.l1Category}", "分类权重冲突")
        }
        val planIds = mutableMapOf<String, Long>()
        safeSnapshot.subscriptionPlans.forEach { row ->
            val existing = subscriptionDao.findPlanByKey(row.planKey)
            planIds[row.id] = existing?.id ?: subscriptionDao.insertPlan(row.toEntity()).also { addedPlans++ }
        }
        safeSnapshot.subscriptionOccurrences.forEach { row ->
            val plan = planIds[row.planId]
            val expense = expenseIds[row.expenseId]
            if (plan == null || expense == null) conflicts += RestoreConflict("subscription_occurrences", row.id, "关联目标不存在")
            else if (subscriptionDao.insertOccurrenceIgnore(SubscriptionOccurrenceEntity(planId = plan, periodKey = row.periodKey, scheduledAt = row.scheduledAt, expenseId = expense, createdAt = row.createdAt)) != -1L) addedOccurrences++
            else conflicts += RestoreConflict("subscription_occurrences", row.id, "同计划周期已存在，已跳过")
        }
        safeSnapshot.notificationEvidence.forEach { row ->
            val expense = row.linkedExpenseId?.let(expenseIds::get)
            if (row.linkedExpenseId != null && expense == null) conflicts += RestoreConflict("notification_evidence", row.id, "流水关联不存在")
            else { daoBundle.notificationEvidenceDao.insert(row.toEntity(expense)); addedNotifications++ }
        }
        val screenshotIds = mutableMapOf<String, Long>()
        safeSnapshot.screenshotEvidence.forEach { row ->
            val expense = row.linkedExpenseId?.let(expenseIds::get); val asset = row.assetId?.let(assetIds::get)
            if ((row.linkedExpenseId != null && expense == null) || (row.assetId != null && asset == null)) {
                conflicts += RestoreConflict("screenshot_evidence", row.id, "流水或资源关联不存在")
            } else {
                val inserted = daoBundle.screenshotEvidenceDao.insert(row.toEntity(expense, asset))
                if (inserted != -1L) { screenshotIds[row.id] = inserted; addedScreenshots++ }
                else conflicts += RestoreConflict("screenshot_evidence", row.id, "截图证据冲突，已跳过")
            }
        }
        val learningAdded = mergeLearningTables(safeSnapshot, expenseIds, screenshotIds, addedExpenseIds, conflicts)
        val incomingDrafts = safeSnapshot.subscriptionDrafts.toDrafts(planIds)
        val currentDrafts = draftStore.listAll()
        incomingDrafts.forEach { (key, draft) ->
            currentDrafts[key]?.takeIf { it != draft }?.let {
                conflicts += RestoreConflict("subscription_drafts", key, "草稿冲突，保留目标设备草稿", draft.toString())
            }
        }
        pendingDrafts = incomingDrafts.filterKeys { it !in currentDrafts }
        pendingGeneration = generation
        pendingMode = RestoreMode.MERGE
        expectedTableCounts = beforeCounts.mapValues { (table, count) -> count + when (table) {
            "expenses" -> addedExpenses; "notification_evidence" -> addedNotifications; "screenshot_evidence" -> addedScreenshots
            "subscription_plans" -> addedPlans; "subscription_occurrences" -> addedOccurrences; "merchant_profiles" -> addedProfiles
            "merchant_category_weights" -> addedWeights; "managed_categories" -> addedCategories; "evidence_assets" -> addedAssets
            "correction_learning_events" -> learningAdded.events; "personal_category_memories" -> learningAdded.memories
            "learning_jobs" -> learningAdded.jobs; "personal_category_rules" -> learningAdded.rules
            "ledger_learning_corrections" -> learningAdded.legacyCorrections
            else -> 0
        } }
        return RestoreConflictReport(conflicts)
    }

    /**
     * 替换恢复必须只使用本次恢复生成的 ID 映射。绝不能把归档中的 RowId 直接写回引用字段，
     * 否则 SQLite 在清表后的 ID 复用会把一条旧规则错误挂到另一笔账单。
     */
    private suspend fun learningExpenseIds(snapshot: FullBackupSnapshot, liveIds: Map<String, Long>): Map<String, Long> {
        val deletedKeys = (snapshot.correctionLearningEvents.filter { it.expenseDeleted }.map { it.expenseId } +
            snapshot.personalCategoryMemories.filter { it.expenseDeleted }.map { it.expenseId } +
            snapshot.ledgerLearningCorrections.filter { it.expenseDeleted }.map { it.expenseId }).toSet()
        if (deletedKeys.isEmpty()) return liveIds
        require(deletedKeys.none { it in liveIds }) { "历史流水不能同时指向现存流水" }
        val events = daoBundle.correctionLearningDao.listAllEvents()
        val legacy = daoBundle.ledgerLearningDao.listAllCorrections()
        val memories = daoBundle.correctionLearningDao.listAllMemories()
        val live = daoBundle.expenseDao.listAll().map { it.id }.toSet()
        val occupied = live + events.map { it.expenseId } + legacy.map { it.expenseId } + memories.map { it.expenseId }
        var next = minOf(0L, occupied.minOrNull() ?: 0L)
        return liveIds.toMutableMap().apply {
            for (key in deletedKeys.sorted()) {
                // 重复合并按不可变的修正事实找回历史分组，不复用归档的旧 RowId。
                val candidate = snapshot.correctionLearningEvents.filter { it.expenseId == key }.firstNotNullOfOrNull { row ->
                    events.firstOrNull { it.expenseId !in live && it.expenseId !in values && it.revision == row.revision &&
                        it.createdAt == row.createdAt && it.sourceType.name == row.sourceType &&
                        it.normalizedMerchant == row.normalizedMerchant && it.safeProductSemantic == row.safeProductSemantic &&
                        it.originalL1.name == row.originalL1 && it.originalL2 == row.originalL2 &&
                        it.correctedL1.name == row.correctedL1 && it.correctedL2 == row.correctedL2 }?.expenseId
                } ?: snapshot.ledgerLearningCorrections.filter { it.expenseId == key }.firstNotNullOfOrNull { row ->
                    legacy.firstOrNull { it.expenseId !in live && it.expenseId !in values && it.createdAt == row.createdAt &&
                        it.normalizedMerchant == row.normalizedMerchant && it.productSemantic == row.productSemantic &&
                        it.correctedL1.name == row.correctedL1 && it.correctedL2 == row.correctedL2 }?.expenseId
                }
                put(key, candidate ?: run {
                    check(next > Long.MIN_VALUE) { "历史流水标识空间已耗尽" }
                    --next
                })
            }
        }
    }

    private suspend fun restoreLearningTables(
        snapshot: FullBackupSnapshot,
        expenseIds: Map<String, Long>,
        screenshotIds: Map<String, Long>
    ) {
        val learningExpenseIds = learningExpenseIds(snapshot, expenseIds)
        val correctionDao = daoBundle.correctionLearningDao
        val legacyDao = daoBundle.ledgerLearningDao
        val legacyIds = mutableMapOf<String, Long>()
        snapshot.ledgerLearningCorrections.forEach { row ->
            val expenseId = requireNotNull(learningExpenseIds[row.expenseId]) { "旧修正学习缺少流水: ${row.id}" }
            val evidenceId = row.evidenceId?.let { requireNotNull(screenshotIds[it]) { "旧修正学习缺少截图映射: ${row.id}" } } ?: -1L
            legacyIds[row.id] = legacyDao.insertCorrection(row.toEntity(expenseId, evidenceId))
        }
        val ruleIds = mutableMapOf<String, Long>()
        snapshot.personalCategoryRules.forEach { row ->
            // Events may cite these rules, so create identities before resolving the cyclic graph.
            ruleIds[row.id] = legacyDao.insertRule(row.toEntity(emptyList()))
        }
        val jobIds = mutableMapOf<String, Long>()
        snapshot.learningJobs.forEach { row ->
            val restored = correctionDao.insertJob(row.toEntity())
            check(restored > 0L) { "恢复学习任务冲突: ${row.id}" }
            jobIds[row.id] = restored
        }
        val eventIds = mutableMapOf<String, Long>()
        snapshot.correctionLearningEvents.forEach { row ->
            val expenseId = requireNotNull(learningExpenseIds[row.expenseId]) { "修正学习事件缺少流水: ${row.id}" }
            val eventId = correctionDao.insertEvent(
                row.toEntity(
                    expenseId = expenseId,
                    correctedRuleId = row.correctedRuleId?.let(ruleIds::get),
                    evidenceId = row.evidenceId?.let(screenshotIds::get),
                    jobId = row.jobId?.let(jobIds::get)
                )
            )
            eventIds[row.id] = eventId
        }
        snapshot.personalCategoryRules.forEach { row ->
            val sources = row.sourceCorrectionIds.map { restoreRuleSource(it, legacyIds, eventIds) }
            legacyDao.insertRule(row.toEntity(sources).copy(id = requireNotNull(ruleIds[row.id])))
        }
        val memoryIds = mutableMapOf<String, Long>()
        snapshot.personalCategoryMemories.forEach { row ->
            val eventId = requireNotNull(eventIds[row.eventId]) { "个人记忆缺少修正事件: ${row.id}" }
            val expenseId = requireNotNull(learningExpenseIds[row.expenseId]) { "个人记忆缺少流水: ${row.id}" }
            memoryIds[row.id] = correctionDao.insertMemory(row.toEntity(eventId, expenseId))
        }
        snapshot.expenses.forEach { row ->
            val expenseId = requireNotNull(expenseIds[row.id])
            daoBundle.expenseDao.updateAppliedLearningReferences(
                expenseId,
                row.appliedRuleId?.let { ruleIds[FullBackupEntityMapper.ruleId(it)] },
                row.appliedMemoryId?.let { memoryIds[FullBackupEntityMapper.memoryId(it)] }
            )
        }
    }

    /** 合并只追加不存在的学习事实；同一账单修订已存在时，目标设备的最新状态优先。 */
    private suspend fun mergeLearningTables(
        snapshot: FullBackupSnapshot,
        expenseIds: Map<String, Long>,
        screenshotIds: Map<String, Long>,
        addedExpenseIds: Set<String>,
        conflicts: MutableList<RestoreConflict>
    ): LearningMergeCounts {
        val learningExpenseIds = learningExpenseIds(snapshot, expenseIds)
        val correctionDao = daoBundle.correctionLearningDao
        val legacyDao = daoBundle.ledgerLearningDao
        var addedLegacy = 0; var addedRules = 0; var addedJobs = 0; var addedEvents = 0; var addedMemories = 0
        val existingLegacy = legacyDao.listAllCorrections().toMutableList()
        val legacyIds = mutableMapOf<String, Long>()
        snapshot.ledgerLearningCorrections.forEach { row ->
            val expenseId = learningExpenseIds[row.expenseId]
            val evidenceId = if (row.evidenceId == null) -1L else screenshotIds[row.evidenceId]
            if (expenseId == null || evidenceId == null) {
                conflicts += RestoreConflict("ledger_learning_corrections", row.id, "流水或截图证据未合并，已跳过")
            } else {
                val existing = existingLegacy.firstOrNull {
                    it.expenseId == expenseId && it.createdAt == row.createdAt &&
                        it.correctedL1.name == row.correctedL1 && it.correctedL2 == row.correctedL2
                }
                if (existing != null) legacyIds[row.id] = existing.id
                else {
                    val id = legacyDao.insertCorrection(row.toEntity(expenseId, evidenceId))
                    legacyIds[row.id] = id
                    existingLegacy += row.toEntity(expenseId, evidenceId).copy(id = id)
                    addedLegacy++
                }
            }
        }
        val existingRules = legacyDao.listAllRules().toMutableList()
        val ruleIds = mutableMapOf<String, Long>()
        val addedRuleRows = mutableListOf<Pair<BackupPersonalCategoryRule, Long>>()
        snapshot.personalCategoryRules.forEach { row ->
            val existing = existingRules.firstOrNull {
                it.normalizedMerchant == row.normalizedMerchant && it.requiredKeywords == row.requiredKeywords &&
                    it.l1Category.name == row.l1Category && it.l2Category == row.l2Category
            }
            if (existing != null) ruleIds[row.id] = existing.id
            else {
                val id = legacyDao.insertRule(row.toEntity(emptyList()))
                ruleIds[row.id] = id
                addedRuleRows += row to id
                existingRules += row.toEntity(emptyList()).copy(id = id)
                addedRules++
            }
        }
        val existingJobs = correctionDao.listAllJobs().toMutableList()
        val jobIds = mutableMapOf<String, Long>()
        snapshot.learningJobs.forEach { row ->
            val existing = existingJobs.firstOrNull { it.idempotencyKey == row.idempotencyKey }
            if (existing != null) jobIds[row.id] = existing.id
            else {
                val id = correctionDao.insertJob(row.toEntity())
                if (id > 0L) {
                    jobIds[row.id] = id
                    existingJobs += row.toEntity().copy(id = id)
                    addedJobs++
                } else conflicts += RestoreConflict("learning_jobs", row.id, "学习任务幂等冲突，已跳过")
            }
        }
        val eventIds = mutableMapOf<String, Long>()
        snapshot.correctionLearningEvents.forEach { row ->
            val expenseId = learningExpenseIds[row.expenseId]
            if (expenseId == null) {
                conflicts += RestoreConflict("correction_learning_events", row.id, "关联流水未合并，已跳过")
            } else {
                val existing = correctionDao.eventByExpenseAndRevision(expenseId, row.revision)
                if (existing != null) eventIds[row.id] = existing.id
                else {
                    val id = correctionDao.insertEvent(row.toEntity(
                        expenseId = expenseId,
                        correctedRuleId = row.correctedRuleId?.let(ruleIds::get),
                        evidenceId = row.evidenceId?.let(screenshotIds::get),
                        jobId = row.jobId?.let(jobIds::get)
                    ))
                    eventIds[row.id] = id
                    addedEvents++
                }
            }
        }
        addedRuleRows.forEach { (row, id) ->
            val sources = row.sourceCorrectionIds.mapNotNull { source ->
                runCatching { restoreRuleSource(source, legacyIds, eventIds) }.getOrNull()
            }
            if (sources.size != row.sourceCorrectionIds.size) {
                conflicts += RestoreConflict("personal_category_rules", row.id, "规则来源修正未完整合并，保留规则但清除失效来源")
            }
            legacyDao.insertRule(row.toEntity(sources).copy(id = id))
        }
        snapshot.personalCategoryMemories.forEach { row ->
            val eventId = eventIds[row.eventId]
            val expenseId = learningExpenseIds[row.expenseId]
            if (eventId == null || expenseId == null) {
                conflicts += RestoreConflict("personal_category_memories", row.id, "关联修正事件或流水未合并，已跳过")
            } else if (correctionDao.memoryByEventId(eventId) == null) {
                correctionDao.insertMemory(row.toEntity(eventId, expenseId))
                addedMemories++
            }
        }
        snapshot.expenses.filter { it.id in addedExpenseIds }.forEach { row ->
            expenseIds[row.id]?.let { expenseId ->
                daoBundle.expenseDao.updateAppliedLearningReferences(
                    expenseId,
                    row.appliedRuleId?.let { ruleIds[FullBackupEntityMapper.ruleId(it)] },
                    row.appliedMemoryId?.let { memoryId ->
                        snapshot.personalCategoryMemories.firstOrNull { FullBackupEntityMapper.memoryId(memoryId) == it.id }
                            ?.let { memory -> correctionDao.memoryByEventId(eventIds[memory.eventId] ?: -1L)?.id }
                    }
                )
            }
        }
        return LearningMergeCounts(addedEvents, addedMemories, addedJobs, addedRules, addedLegacy)
    }

    private data class LearningMergeCounts(
        val events: Int, val memories: Int, val jobs: Int, val rules: Int, val legacyCorrections: Int
    )

    private suspend fun tableCounts(): Map<String, Int> = linkedMapOf(
        "expenses" to daoBundle.expenseDao.listAll().size,
        "notification_evidence" to daoBundle.notificationEvidenceDao.listAll().size,
        "screenshot_evidence" to daoBundle.screenshotEvidenceDao.listAll().size,
        "subscription_plans" to daoBundle.subscriptionDao.allPlans().size,
        "subscription_occurrences" to daoBundle.subscriptionDao.allOccurrences().size,
        "merchant_profiles" to daoBundle.merchantLearningDao.listProfiles().size,
        "merchant_category_weights" to daoBundle.merchantLearningDao.listWeights().size,
        "managed_categories" to daoBundle.categoryDao.listAll().size,
        "evidence_assets" to daoBundle.evidenceAssetDao.listAll().size,
        "correction_learning_events" to daoBundle.correctionLearningDao.listAllEvents().size,
        "personal_category_memories" to daoBundle.correctionLearningDao.listAllMemories().size,
        "learning_jobs" to daoBundle.correctionLearningDao.listAllJobs().size,
        "personal_category_rules" to daoBundle.ledgerLearningDao.listAllRules().size,
        "ledger_learning_corrections" to daoBundle.ledgerLearningDao.listAllCorrections().size
    )

    private fun FullBackupSnapshot.tableCounts(): Map<String, Int> = linkedMapOf(
        "expenses" to expenses.size, "notification_evidence" to notificationEvidence.size,
        "screenshot_evidence" to screenshotEvidence.size, "subscription_plans" to subscriptionPlans.size,
        "subscription_occurrences" to subscriptionOccurrences.size, "merchant_profiles" to merchantProfiles.size,
        "merchant_category_weights" to merchantCategoryWeights.size, "managed_categories" to managedCategories.size,
        "evidence_assets" to assets.size,
        "correction_learning_events" to correctionLearningEvents.size,
        "personal_category_memories" to personalCategoryMemories.size,
        "learning_jobs" to learningJobs.size,
        "personal_category_rules" to personalCategoryRules.size,
        "ledger_learning_corrections" to ledgerLearningCorrections.size
    )

    private fun List<BackupSubscriptionDraft>.toDrafts(planIds: Map<String, Long>): Map<String, SubscriptionEditorDraft> = associate { row ->
        val target = row.targetPlanId?.let(planIds::get)
        val key = target?.let(SubscriptionEditorDraftStore::keyFor) ?: row.key
        key to SubscriptionEditorDraft(
            merchant = row.merchant, amountText = row.amountText, l1Category = parseEnum(row.l1Category),
            currencyCode = row.currencyCode, l2Category = row.l2Category, note = row.note,
            cadence = parseEnum(row.cadence), billingMonthText = row.billingMonthText,
            billingDayText = row.billingDayText, startDateEpochDay = row.startDateEpochDay
        )
    }

    /** 对 direct staged/fake 输入逐行筛掉不可安全解释的数据；完整替换仍由 mapper 抛错触发整体回滚。 */
    private fun validateMergeSnapshot(snapshot: FullBackupSnapshot): Pair<FullBackupSnapshot, List<RestoreConflict>> {
        val conflicts = mutableListOf<RestoreConflict>()
        fun valid(type: String, id: String, raw: Any, check: () -> Unit): Boolean = try {
            check(); true
        } catch (error: Exception) {
            conflicts += RestoreConflict(type, id, error.message ?: "字段非法", raw.toString()); false
        }
        val expenses = snapshot.expenses.filter { row -> valid("expenses", row.id, row) {
            require(row.amount.isFinite() && row.timestamp >= 0) { "金额或日期非法" }
            parseEnum<L1Category>(row.l1Category); parseEnum<Region>(row.region)
            parseEnum<SourceType>(row.source); parseEnum<EventType>(row.eventType)
            val rateStatus = parseEnum<RateStatus>(row.rateStatus)
            if (row.currencyCode != "CNY" && rateStatus == RateStatus.RESOLVED) {
                require(row.cnyRate?.let { it.isFinite() && it > 0.0 } == true) { "锁定汇率非法" }
                require(row.rateReferenceEpochDay != null) { "汇率参考日缺失" }
                parseEnum<RateSource>(requireNotNull(row.rateSource) { "汇率来源缺失" })
            }
        } }
        val assets = snapshot.assets.filter { row -> valid("evidence_assets", row.assetId, row) {
            parseEnum<EvidenceAssetSource>(row.source); parseEnum<EvidenceAssetStatus>(row.status)
            if (row.status == EvidenceAssetStatus.AVAILABLE.name) require(row.sha256?.matches(Regex("[0-9a-f]{64}")) == true) { "AVAILABLE 资源 SHA 非法" }
        } }
        val plans = snapshot.subscriptionPlans.filter { row -> valid("subscription_plans", row.id, row) {
            require(row.amount.isFinite() && row.billingDay in 1..31 && row.effectiveStartEpochDay >= 0) { "金额或日期非法" }
            parseEnum<L1Category>(row.l1Category); parseEnum<Region>(row.region); parseEnum<SubscriptionCadence>(row.cadence)
        } }
        val expenseIds = expenses.map { it.id }.toSet(); val assetIds = assets.map { it.assetId }.toSet(); val planIds = plans.map { it.id }.toSet()
        val notifications = snapshot.notificationEvidence.filter { row -> valid("notification_evidence", row.id, row) {
            parseEnum<SourceType>(row.detectedSourceType); parseEnum<EventType>(row.eventType)
            require(row.linkedExpenseId == null || row.linkedExpenseId in expenseIds) { "流水关联不存在" }
        } }
        val screenshots = snapshot.screenshotEvidence.filter { row -> valid("screenshot_evidence", row.id, row) {
            parseEnum<com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureDecision>(row.decision)
            parseEnum<EvidenceAssetSource>(row.sourceKind)
            require(row.linkedExpenseId == null || row.linkedExpenseId in expenseIds) { "流水关联不存在" }
            require(row.assetId == null || row.assetId in assetIds) { "资源关联不存在" }
        } }
        val occurrences = snapshot.subscriptionOccurrences.filter { row -> valid("subscription_occurrences", row.id, row) {
            require(row.planId in planIds && row.expenseId in expenseIds && row.periodKey.isNotBlank()) { "计划、流水关联或周期非法" }
        } }
        val categories = snapshot.managedCategories.filter { row -> valid("managed_categories", row.key, row) { parseEnum<L1Category>(row.l1Category) } }
        val profiles = snapshot.merchantProfiles.filter { row -> valid("merchant_profiles", row.normalizedMerchant, row) { parseEnum<L1Category>(row.preferredCategory) } }
        val weights = snapshot.merchantCategoryWeights.filter { row -> valid("merchant_category_weights", row.normalizedMerchant, row) {
            require(row.weight.isFinite()) { "权重非法" }; parseEnum<L1Category>(row.l1Category)
        } }
        return snapshot.copy(expenses = expenses, assets = assets, subscriptionPlans = plans,
            notificationEvidence = notifications, screenshotEvidence = screenshots, subscriptionOccurrences = occurrences,
            managedCategories = categories, merchantProfiles = profiles, merchantCategoryWeights = weights) to conflicts
    }

    private fun BackupExpense.toEntity() = ExpenseEntity(
        amount = amount, refundAmount = refundAmount, refundNote = refundNote, refundUpdatedAt = refundUpdatedAt,
        merchant = merchant, normalizedMerchant = normalizedMerchant, rawText = rawText, l1Category = parseEnum(l1Category),
        l2Category = l2Category, region = parseEnum(region), currencyCode = currencyCode, accountName = accountName,
        importEvidence = importEvidence, timestamp = timestamp, source = parseEnum(source), confidence = confidence,
        userCorrected = userCorrected, eventType = parseEnum(eventType), includedInSpending = includedInSpending,
        dedupGroupId = dedupGroupId, createdAt = createdAt, updatedAt = updatedAt, userRemark = userRemark,
        hiddenFromDefaultViews = hiddenFromDefaultViews,
        cnyRate = cnyRate ?: if (currencyCode == "CNY") 1.0 else null,
        rateReferenceEpochDay = rateReferenceEpochDay ?: if (currencyCode == "CNY") {
            java.time.Instant.ofEpochMilli(timestamp).atZone(java.time.ZoneId.systemDefault())
                .toLocalDate().toEpochDay()
        } else null,
        rateSource = rateSource?.let { parseEnum<RateSource>(it) }
            ?: if (currencyCode == "CNY") RateSource.CNY_SELF else null,
        rateStatus = if (currencyCode == "CNY") RateStatus.RESOLVED else parseEnum(rateStatus),
        decisionSource = decisionSource, appliedRuleId = appliedRuleId,
        appliedMemoryId = appliedMemoryId, decisionVersion = decisionVersion,
        correctionLearningPending = correctionLearningPending,
        correctionLearningOriginalL1 = correctionLearningOriginalL1?.let { parseEnum<L1Category>(it) },
        correctionLearningOriginalL2 = correctionLearningOriginalL2,
        correctionLearningOriginalSource = correctionLearningOriginalSource?.let { parseEnum<SourceType>(it) },
        correctionLearningOriginalEventType = correctionLearningOriginalEventType?.let { parseEnum<EventType>(it) },
        correctionLearningOriginalCurrencyCode = correctionLearningOriginalCurrencyCode,
        correctionLearningOriginalRemark = correctionLearningOriginalRemark
    )

    private fun BackupCorrectionLearningEvent.toEntity(
        expenseId: Long,
        correctedRuleId: Long?,
        evidenceId: Long?,
        jobId: Long?
    ) = CorrectionLearningEventEntity(
        originalEventType = originalEventType?.let { parseEnum<EventType>(it) },
        correctedEventType = correctedEventType?.let { parseEnum<EventType>(it) },
        originalSource = originalSource?.let { parseEnum<SourceType>(it) },
        correctedSource = correctedSource?.let { parseEnum<SourceType>(it) },
        originalCurrencyCode = originalCurrencyCode, correctedCurrencyCode = correctedCurrencyCode,
        originalRemark = originalRemark, correctedRemark = correctedRemark,
        expenseId = expenseId, revision = revision, sourceType = parseEnum(sourceType),
        originalL1 = parseEnum(originalL1), originalL2 = originalL2,
        correctedL1 = parseEnum(correctedL1), correctedL2 = correctedL2,
        decisionSource = decisionSource, correctedRuleId = correctedRuleId,
        normalizedMerchant = normalizedMerchant, safeProductSemantic = safeProductSemantic,
        evidenceId = evidenceId, evidenceState = evidenceState, consentAtCreation = consentAtCreation,
        localApplied = localApplied, excludedFromAi = excludedFromAi, status = status,
        statusReason = statusReason, jobId = jobId, usageId = null, createdAt = createdAt, updatedAt = updatedAt
    )

    private fun BackupPersonalCategoryMemory.toEntity(eventId: Long, expenseId: Long) = PersonalCategoryMemoryEntity(
        eventId = eventId, expenseId = expenseId, normalizedMerchant = normalizedMerchant,
        productFingerprint = productFingerprint, l1Category = parseEnum(l1Category), l2Category = l2Category,
        specificity = specificity, enabled = enabled, pinned = pinned, createdAt = createdAt,
        updatedAt = updatedAt, lastAppliedAt = lastAppliedAt
    )

    /** RUNNING 租约属于旧进程，恢复后必须重新排队，不能把死租约同步到新设备。 */
    private fun BackupLearningJob.toEntity() = LearningJobEntity(
        idempotencyKey = idempotencyKey,
        status = if (status == "RUNNING") "QUEUED" else status,
        statusReason = if (status == "RUNNING") "恢复后等待重新执行" else statusReason,
        attempt = attempt, nextRunAt = nextRunAt, leaseUntil = null, usageId = null,
        errorCategory = errorCategory, createdAt = createdAt, updatedAt = updatedAt
    )

    private fun restoreRuleSource(source: String, legacyIds: Map<String, Long>, eventIds: Map<String, Long>): String {
        val reference = when {
            source in legacyIds -> com.nanzhufeng.expensecapture.domain.ledger.RuleCorrectionReference(legacyId = legacyIds.getValue(source))
            source in eventIds -> com.nanzhufeng.expensecapture.domain.ledger.RuleCorrectionReference(eventId = eventIds.getValue(source))
            else -> {
                val either = requireNotNull(com.nanzhufeng.expensecapture.domain.ledger.RuleCorrectionSources.parseToken(source)) { "个人规则来源格式非法" }
                require(either.legacyId != null && either.eventId != null) { "个人规则缺少来源修正" }
                com.nanzhufeng.expensecapture.domain.ledger.RuleCorrectionReference(
                    legacyId = requireNotNull(legacyIds["legacy-correction:${either.legacyId}"]) { "个人规则缺少旧修正来源" },
                    eventId = requireNotNull(eventIds["correction-event:${either.eventId}"]) { "个人规则缺少修正事件来源" })
            }
        }
        return reference.token()
    }

    private fun BackupPersonalCategoryRule.toEntity(sourceIds: List<String>) = PersonalCategoryRuleEntity(
        originalEventType = originalEventType?.let { parseEnum<EventType>(it) },
        correctedEventType = correctedEventType?.let { parseEnum<EventType>(it) },
        originalSource = originalSource?.let { parseEnum<SourceType>(it) },
        correctedSource = correctedSource?.let { parseEnum<SourceType>(it) },
        originalCurrencyCode = originalCurrencyCode, correctedCurrencyCode = correctedCurrencyCode,
        originalRemark = originalRemark, correctedRemark = correctedRemark,
        normalizedMerchant = normalizedMerchant, requiredKeywords = requiredKeywords,
        l1Category = parseEnum(l1Category), l2Category = l2Category, rationale = rationale,
        sourceCorrectionIds = sourceIds.joinToString(","), enabled = enabled, status = status,
        evidenceCount = evidenceCount, appliedCount = appliedCount, overriddenCount = overriddenCount,
        disabledReason = disabledReason, lastAppliedAt = lastAppliedAt, lastOverriddenAt = lastOverriddenAt,
        version = version, createdAt = createdAt, updatedAt = updatedAt
    )

    private fun BackupLedgerLearningCorrection.toEntity(expenseId: Long, evidenceId: Long) = LedgerLearningCorrectionEntity(
        originalEventType = originalEventType?.let { parseEnum<EventType>(it) },
        correctedEventType = correctedEventType?.let { parseEnum<EventType>(it) },
        originalSource = originalSource?.let { parseEnum<SourceType>(it) },
        correctedSource = correctedSource?.let { parseEnum<SourceType>(it) },
        originalCurrencyCode = originalCurrencyCode, correctedCurrencyCode = correctedCurrencyCode,
        originalRemark = originalRemark, correctedRemark = correctedRemark,
        expenseId = expenseId, evidenceId = evidenceId, originalL1 = parseEnum(originalL1), originalL2 = originalL2,
        correctedL1 = parseEnum(correctedL1), correctedL2 = correctedL2, normalizedMerchant = normalizedMerchant,
        merchantSemantic = merchantSemantic, productSemantic = productSemantic, changedFields = changedFields,
        state = state, createdAt = createdAt, processedAt = processedAt
    )

    private fun BackupNotificationEvidence.toEntity(expenseId: Long?) = NotificationEvidenceEntity(
        packageName = packageName, appName = appName, title = title, text = text, rawText = rawText,
        parsedAmount = parsedAmount, parsedMerchant = parsedMerchant, detectedSourceType = parseEnum(detectedSourceType),
        eventType = parseEnum(eventType), timestamp = timestamp, linkedExpenseId = expenseId, dedupGroupId = dedupGroupId,
        confidence = confidence, notificationKey = notificationKey, channelId = channelId, channelName = channelName,
        decision = parseEnum(decision), decisionReason = decisionReason
    )

    private fun BackupScreenshotEvidence.toEntity(expenseId: Long?, resolvedAssetId: String?) = ScreenshotEvidenceEntity(
        mediaStoreId = null, contentUri = "", capturedAt = capturedAt, observedAt = observedAt, rawText = rawText,
        parsedAmount = parsedAmount, parsedMerchant = parsedMerchant, linkedExpenseId = expenseId,
        decision = parseEnum(decision), decisionReason = decisionReason, assetId = resolvedAssetId, sourceKind = parseEnum(sourceKind)
    )

    private fun BackupCaptureReview.toEntity(sourceEvidenceId: Long, expenseId: Long?) = CaptureReviewEntity(
        taskKey = taskKey, sourceKind = parseEnum(sourceKind), sourceEvidenceId = sourceEvidenceId,
        state = parseEnum(state), reasonCode = parseEnum(reasonCode), reasonMessage = reasonMessage,
        draftJson = draftJson, issuesJson = issuesJson, linkedExpenseId = expenseId, createdAt = createdAt, updatedAt = updatedAt
    )

    private fun BackupSubscriptionPlan.toEntity() = SubscriptionPlanEntity(
        planKey = planKey, displayName = displayName, merchant = merchant, normalizedMerchant = normalizedMerchant,
        amount = amount, l1Category = parseEnum(l1Category), region = parseEnum(region), currencyCode = currencyCode,
        accountName = accountName, l2Category = l2Category, note = note, cadence = parseEnum(cadence),
        billingMonth = billingMonth, billingDay = billingDay, effectiveStartEpochDay = effectiveStartEpochDay,
        paused = paused, archivedAt = archivedAt, createdAt = createdAt, updatedAt = updatedAt
    )

    private fun BackupEvidenceAsset.toEntity() = EvidenceAssetEntity(
        assetId = assetId, sha256 = sha256, relativePath = sha256?.let { "originals/$it.$extension" }.orEmpty(),
        mimeType = mimeType, extension = extension, byteSize = byteSize, width = width, height = height,
        source = parseEnum(source), status = parseEnum(status), statusReason = statusReason, createdAt = createdAt, updatedAt = updatedAt
    )

    private fun BackupMerchantProfile.toEntity() = MerchantProfileEntity(normalizedMerchant, merchant, parseEnum(preferredCategory), lastUpdated, totalCorrections, consistentCorrections)
    private fun BackupMerchantCategoryWeight.toEntity() = MerchantCategoryWeightEntity(normalizedMerchant, parseEnum(l1Category), weight, lastUpdated)
    private fun BackupManagedCategory.toEntity() = ManagedCategoryEntity(key, level, parentKey, parseEnum(l1Category), name, sortOrder, enabled, builtIn, createdAt, updatedAt)

    private fun copyAndVerify(source: File, target: File, expectedHash: String, expectedSize: Long) {
        require(source.isFile && source.canRead()) { "恢复暂存原图不可读: ${source.absolutePath}" }
        FileInputStream(source).use { input -> FileOutputStream(target).use { output -> input.copyTo(output, 64 * 1024) } }
        require(target.length() == expectedSize) { "恢复原图大小不匹配: ${target.name}" }
        require(target.sha256() == expectedHash) { "恢复原图哈希不匹配: ${target.name}" }
    }

    private fun materialize(source: File, target: File, expectedHash: String, expectedSize: Long) {
        if (!target.exists()) {
            runCatching { java.nio.file.Files.createLink(target.toPath(), source.toPath()) }
                .getOrElse { copyAndVerify(source, target, expectedHash, expectedSize) }
        }
        require(target.length() == expectedSize && target.sha256() == expectedHash) { "物化当前原图校验失败: ${target.name}" }
    }

    private fun File.sha256(): String = FileInputStream(this).use { input ->
        val digest = MessageDigest.getInstance("SHA-256"); val buffer = ByteArray(64 * 1024)
        while (true) { val read = input.read(buffer); if (read < 0) break; if (read > 0) digest.update(buffer, 0, read) }
        digest.digest().joinToString("") { "%02x".format(it) }
    }

    private inline fun <reified T> parseEnum(value: String): T =
        if (T::class == L1Category::class) L1Category.valueOf(value.trim()) as T
        else T::class.java.enumConstants.first { (it as Enum<*>).name == value.trim() }

    private companion object {
        const val SAFE_SPACE_MARGIN_BYTES = 32L * 1024 * 1024
    }
}
