package com.nanzhufeng.expensecapture.data.backup

import androidx.room.withTransaction
import com.nanzhufeng.expensecapture.data.db.AppDatabase
import com.nanzhufeng.expensecapture.data.db.CategoryDao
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
import com.nanzhufeng.expensecapture.data.db.ManagedCategoryEntity
import com.nanzhufeng.expensecapture.data.db.MerchantCategoryWeightEntity
import com.nanzhufeng.expensecapture.data.db.MerchantProfileEntity
import com.nanzhufeng.expensecapture.data.db.NotificationEvidenceEntity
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
            snapshot.assets.isEmpty() && snapshot.subscriptionDrafts.isEmpty()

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
        daoBundle.runInTransaction { replaceAllTables(snapshot) }
        pendingGeneration = generation
        pendingMode = RestoreMode.REPLACE
        expectedTableCounts = snapshot.tableCounts()
    }

    override suspend fun merge(snapshot: FullBackupSnapshot, generation: RestoreEvidenceGeneration): RestoreConflictReport =
        daoBundle.runInTransaction { mergeTables(snapshot, generation) }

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
        reviewDao.deleteAll(); notificationDao.deleteAll(); screenshotDao.deleteAll(); subscriptionDao.deleteAllOccurrences()
        subscriptionDao.deleteAllPlans(); expenseDao.deleteAll(); assetDao.deleteAll()
        learningDao.deleteProfiles(); learningDao.deleteWeights(); categoryDao.deleteAll()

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
        var addedExpenses = 0; var addedAssets = 0; var addedPlans = 0; var addedOccurrences = 0
        var addedNotifications = 0; var addedScreenshots = 0; var addedProfiles = 0; var addedWeights = 0; var addedCategories = 0
        safeSnapshot.expenses.forEach { row ->
            val evidenceMatch = row.importEvidence.takeIf { it.isNotBlank() }?.let { expenseDao.findByImportEvidence(it) }
            val existing = evidenceMatch ?: row.dedupGroupId.takeIf { it.isNotBlank() }?.let { expenseDao.findByDedupGroupId(it) }
            if (existing == null) { expenseIds[row.id] = expenseDao.insert(row.toEntity()); addedExpenses++ } else expenseIds[row.id] = existing.id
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
        safeSnapshot.screenshotEvidence.forEach { row ->
            val expense = row.linkedExpenseId?.let(expenseIds::get); val asset = row.assetId?.let(assetIds::get)
            if ((row.linkedExpenseId != null && expense == null) || (row.assetId != null && asset == null)) {
                conflicts += RestoreConflict("screenshot_evidence", row.id, "流水或资源关联不存在")
            } else if (daoBundle.screenshotEvidenceDao.insert(row.toEntity(expense, asset)) != -1L) addedScreenshots++
            else conflicts += RestoreConflict("screenshot_evidence", row.id, "截图证据冲突，已跳过")
        }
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
            else -> 0
        } }
        return RestoreConflictReport(conflicts)
    }

    private suspend fun tableCounts(): Map<String, Int> = linkedMapOf(
        "expenses" to daoBundle.expenseDao.listAll().size,
        "notification_evidence" to daoBundle.notificationEvidenceDao.listAll().size,
        "screenshot_evidence" to daoBundle.screenshotEvidenceDao.listAll().size,
        "subscription_plans" to daoBundle.subscriptionDao.allPlans().size,
        "subscription_occurrences" to daoBundle.subscriptionDao.allOccurrences().size,
        "merchant_profiles" to daoBundle.merchantLearningDao.listProfiles().size,
        "merchant_category_weights" to daoBundle.merchantLearningDao.listWeights().size,
        "managed_categories" to daoBundle.categoryDao.listAll().size,
        "evidence_assets" to daoBundle.evidenceAssetDao.listAll().size
    )

    private fun FullBackupSnapshot.tableCounts(): Map<String, Int> = linkedMapOf(
        "expenses" to expenses.size, "notification_evidence" to notificationEvidence.size,
        "screenshot_evidence" to screenshotEvidence.size, "subscription_plans" to subscriptionPlans.size,
        "subscription_occurrences" to subscriptionOccurrences.size, "merchant_profiles" to merchantProfiles.size,
        "merchant_category_weights" to merchantCategoryWeights.size, "managed_categories" to managedCategories.size,
        "evidence_assets" to assets.size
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
        appliedMemoryId = appliedMemoryId, decisionVersion = decisionVersion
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

    private inline fun <reified T : Enum<T>> parseEnum(value: String): T = enumValueOf<T>(value)

    private companion object {
        const val SAFE_SPACE_MARGIN_BYTES = 32L * 1024 * 1024
    }
}
