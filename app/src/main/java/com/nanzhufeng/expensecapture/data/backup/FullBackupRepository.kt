package com.nanzhufeng.expensecapture.data.backup

import androidx.room.withTransaction
import com.nanzhufeng.expensecapture.data.db.*
import com.nanzhufeng.expensecapture.data.evidence.PrivateEvidenceStore
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureDecision
import com.nanzhufeng.expensecapture.data.subscription.SubscriptionEditorDraft
import com.nanzhufeng.expensecapture.data.subscription.SubscriptionEditorDraftStore
import java.io.File
import java.io.FileInputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.concurrent.CancellationException

data class FullBackupRoomSnapshot(
    val expenses: List<ExpenseEntity> = emptyList(),
    val notificationEvidence: List<NotificationEvidenceEntity> = emptyList(),
    val screenshotEvidence: List<ScreenshotEvidenceEntity> = emptyList(),
    val captureReviews: List<CaptureReviewEntity> = emptyList(),
    val subscriptionPlans: List<SubscriptionPlanEntity> = emptyList(),
    val subscriptionOccurrences: List<SubscriptionOccurrenceEntity> = emptyList(),
    val merchantProfiles: List<MerchantProfileEntity> = emptyList(),
    val merchantCategoryWeights: List<MerchantCategoryWeightEntity> = emptyList(),
    val managedCategories: List<ManagedCategoryEntity> = emptyList(),
    val assets: List<EvidenceAssetEntity> = emptyList(),
    val correctionLearningEvents: List<CorrectionLearningEventEntity> = emptyList(),
    val personalCategoryMemories: List<PersonalCategoryMemoryEntity> = emptyList(),
    val learningJobs: List<LearningJobEntity> = emptyList(),
    val personalCategoryRules: List<PersonalCategoryRuleEntity> = emptyList(),
    val ledgerLearningCorrections: List<LedgerLearningCorrectionEntity> = emptyList()
)

fun interface FullBackupRoomSnapshotSource {
    suspend fun capture(): FullBackupRoomSnapshot
}

fun interface BackupDraftStore {
    fun listAll(): Map<String, SubscriptionEditorDraft>
}

fun interface EvidenceFileResolver {
    fun resolve(asset: EvidenceAssetEntity): File
}

interface FullBackupTransactionRunner {
    suspend fun <T> run(block: suspend () -> T): T
}

data class FullBackupRoomReaders(
    val expenses: suspend () -> List<ExpenseEntity>,
    val notificationEvidence: suspend () -> List<NotificationEvidenceEntity>,
    val screenshotEvidence: suspend () -> List<ScreenshotEvidenceEntity>,
    val captureReviews: suspend () -> List<CaptureReviewEntity> = { emptyList() },
    val subscriptionPlans: suspend () -> List<SubscriptionPlanEntity>,
    val subscriptionOccurrences: suspend () -> List<SubscriptionOccurrenceEntity>,
    val merchantProfiles: suspend () -> List<MerchantProfileEntity>,
    val merchantCategoryWeights: suspend () -> List<MerchantCategoryWeightEntity>,
    val managedCategories: suspend () -> List<ManagedCategoryEntity>,
    val assets: suspend () -> List<EvidenceAssetEntity>,
    val correctionLearningEvents: suspend () -> List<CorrectionLearningEventEntity> = { emptyList() },
    val personalCategoryMemories: suspend () -> List<PersonalCategoryMemoryEntity> = { emptyList() },
    val learningJobs: suspend () -> List<LearningJobEntity> = { emptyList() },
    val personalCategoryRules: suspend () -> List<PersonalCategoryRuleEntity> = { emptyList() },
    val ledgerLearningCorrections: suspend () -> List<LedgerLearningCorrectionEntity> = { emptyList() }
)

class RoomFullBackupDataSource(
    private val transactionRunner: FullBackupTransactionRunner,
    private val readers: FullBackupRoomReaders
) : FullBackupRoomSnapshotSource {
    override suspend fun capture(): FullBackupRoomSnapshot = transactionRunner.run {
        FullBackupRoomSnapshot(
            expenses = readers.expenses(),
            notificationEvidence = readers.notificationEvidence(),
            screenshotEvidence = readers.screenshotEvidence(),
            captureReviews = readers.captureReviews(),
            subscriptionPlans = readers.subscriptionPlans(),
            subscriptionOccurrences = readers.subscriptionOccurrences(),
            merchantProfiles = readers.merchantProfiles(),
            merchantCategoryWeights = readers.merchantCategoryWeights(),
            managedCategories = readers.managedCategories(),
            assets = readers.assets(),
            correctionLearningEvents = readers.correctionLearningEvents(),
            personalCategoryMemories = readers.personalCategoryMemories(),
            learningJobs = readers.learningJobs(),
            personalCategoryRules = readers.personalCategoryRules(),
            ledgerLearningCorrections = readers.ledgerLearningCorrections()
        )
    }

    companion object {
        fun from(database: AppDatabase) = RoomFullBackupDataSource(
            transactionRunner = object : FullBackupTransactionRunner {
                override suspend fun <T> run(block: suspend () -> T): T = database.withTransaction { block() }
            },
            readers = FullBackupRoomReaders(
                expenses = { database.expenseDao().listAll() },
                notificationEvidence = { database.notificationEvidenceDao().listAll() },
                screenshotEvidence = { database.screenshotEvidenceDao().listAll() },
                captureReviews = { database.captureReviewDao().listAll() },
                subscriptionPlans = { database.subscriptionDao().allPlans() },
                subscriptionOccurrences = { database.subscriptionDao().allOccurrences() },
                merchantProfiles = { database.merchantLearningDao().listProfiles() },
                merchantCategoryWeights = { database.merchantLearningDao().listWeights() },
                managedCategories = { database.categoryDao().listAll() },
                assets = { database.evidenceAssetDao().listAll() },
                correctionLearningEvents = { database.correctionLearningDao().listAllEvents() },
                personalCategoryMemories = { database.correctionLearningDao().listAllMemories() },
                learningJobs = { database.correctionLearningDao().listAllJobs() },
                personalCategoryRules = { database.ledgerLearningDao().listAllRules() },
                ledgerLearningCorrections = { database.ledgerLearningDao().listAllCorrections() }
            )
        )
    }
}

fun interface FullBackupArchiveWriter {
    suspend fun write(
        snapshot: FullBackupSnapshot,
        output: OutputStream,
        password: CharArray?
    ): FullBackupWriteResult
}

class FullBackupRepository(
    private val roomSource: FullBackupRoomSnapshotSource,
    private val settingsStore: AppSettingsSnapshotStore,
    private val draftStore: BackupDraftStore,
    private val evidenceFileResolver: EvidenceFileResolver,
    private val appVersion: () -> String,
    private val now: () -> Long = System::currentTimeMillis,
    private val archiveWriter: FullBackupArchiveWriter = FullBackupArchiveWriter { snapshot, output, password ->
        FullBackupArchive.write(snapshot, output, password)
    }
) {
    constructor(
        database: AppDatabase,
        settingsStore: AppSettingsSnapshotStore,
        draftStore: SubscriptionEditorDraftStore,
        privateEvidenceStore: PrivateEvidenceStore,
        appVersion: () -> String,
        now: () -> Long = System::currentTimeMillis,
        archiveWriter: FullBackupArchiveWriter = FullBackupArchiveWriter { snapshot, output, password ->
            FullBackupArchive.write(snapshot, output, password)
        }
    ) : this(
        roomSource = RoomFullBackupDataSource.from(database),
        settingsStore = settingsStore,
        draftStore = BackupDraftStore(draftStore::listAll),
        evidenceFileResolver = EvidenceFileResolver(privateEvidenceStore::fileForBackup),
        appVersion = appVersion,
        now = now,
        archiveWriter = archiveWriter
    )

    suspend fun captureSnapshot(includeOriginalImages: Boolean = true): FullBackupCaptureResult = try {
        val room = roomSource.capture()
        val expenseIds = room.expenses.map { it.id }.toSet()
        val screenshotIds = room.screenshotEvidence.map { it.id }.toSet()
        val plansById = room.subscriptionPlans.associateBy { it.id }
        val assetIds = room.assets.map { it.assetId }.toSet()
        val screenshotEvidence = room.screenshotEvidence.map { evidence ->
            val linkedExpenseId = evidence.linkedExpenseId
            if (linkedExpenseId != null && linkedExpenseId !in expenseIds) {
                evidence.copy(
                    linkedExpenseId = null,
                    decision = ScreenshotCaptureDecision.REQUIRES_REVIEW,
                    decisionReason = evidence.decisionReason
                        .takeIf(String::isNotBlank)
                        ?.plus("；关联流水已删除，需重新核对")
                        ?: "关联流水已删除，需重新核对"
                )
            } else {
                evidence
            }
        }

        room.notificationEvidence.forEach { evidence ->
            evidence.linkedExpenseId?.let { require(it in expenseIds) { "通知存在悬空流水关联: $it" } }
        }
        screenshotEvidence.forEach { evidence ->
            evidence.linkedExpenseId?.let { require(it in expenseIds) { "截图存在悬空流水关联: $it" } }
            evidence.assetId?.let { require(it in assetIds) { "截图存在悬空资源关联: $it" } }
        }
        room.subscriptionOccurrences.forEach { occurrence ->
            require(occurrence.planId in plansById) { "执行记录存在悬空计划关联: ${occurrence.planId}" }
            require(occurrence.expenseId in expenseIds) { "执行记录存在悬空流水关联: ${occurrence.expenseId}" }
        }
        room.personalCategoryMemories.forEach { memory ->
            require(room.correctionLearningEvents.any { it.id == memory.eventId }) { "个人分类记忆存在悬空事件关联: ${memory.id}" }
        }

        val drafts = draftStore.listAll().map { (key, draft) ->
            val plan = if (key == "new") null else {
                val id = key.removePrefix("plan-").toLongOrNull()
                require(id != null && id in plansById) { "草稿存在悬空计划关联: $key" }
                plansById.getValue(id)
            }
            FullBackupEntityMapper.draft(key, draft, plan)
        }

        val originals = linkedMapOf<String, File>()
        val missing = mutableListOf<MissingAssetDiagnostic>()
        if (includeOriginalImages) room.assets.forEach { asset ->
            if (asset.status == EvidenceAssetStatus.AVAILABLE) {
                val file = evidenceFileResolver.resolve(asset)
                require(file.isFile && file.canRead()) { "AVAILABLE 证据原图不可读: ${asset.assetId}" }
                require(file.length() == asset.byteSize) { "AVAILABLE 证据原图大小不匹配: ${asset.assetId}" }
                require(file.sha256() == asset.sha256) { "AVAILABLE 证据原图哈希不匹配: ${asset.assetId}" }
                originals[asset.assetId] = file
            } else {
                missing += MissingAssetDiagnostic(
                    assetId = asset.assetId,
                    status = asset.status.name,
                    reason = asset.statusReason.ifBlank { "原图不可用" },
                    expectedSha256 = asset.sha256
                )
            }
        }

        val legacySourceIds = room.ledgerLearningCorrections.map { it.id }.toSet()
        val eventSourceIds = room.correctionLearningEvents.map { it.id }.toSet()
        FullBackupCaptureResult.Ready(
            FullBackupSnapshot(
                appVersion = appVersion(), createdAt = now(),
                expenses = room.expenses.map(FullBackupEntityMapper::expense),
                notificationEvidence = room.notificationEvidence.map(FullBackupEntityMapper::notification),
                screenshotEvidence = screenshotEvidence.map(FullBackupEntityMapper::screenshot),
                captureReviews = room.captureReviews.map(FullBackupEntityMapper::review),
                subscriptionPlans = room.subscriptionPlans.map(FullBackupEntityMapper::plan),
                subscriptionOccurrences = room.subscriptionOccurrences.map {
                    FullBackupEntityMapper.occurrence(it, plansById.getValue(it.planId).planKey)
                },
                merchantProfiles = room.merchantProfiles.map(FullBackupEntityMapper::profile),
                merchantCategoryWeights = room.merchantCategoryWeights.map(FullBackupEntityMapper::weight),
                managedCategories = room.managedCategories.map(FullBackupEntityMapper::category),
                assets = room.assets.map(FullBackupEntityMapper::asset),
                settings = settingsStore.read(),
                correctionLearningEvents = room.correctionLearningEvents.map {
                    val evidenceMissing = it.evidenceId != null && it.evidenceId !in screenshotIds
                    FullBackupEntityMapper.correctionEvent(it).copy(
                        expenseDeleted = it.expenseId !in expenseIds,
                        evidenceId = it.evidenceId?.takeIf(screenshotIds::contains)?.let(FullBackupEntityMapper::screenshotId),
                        evidenceState = if (evidenceMissing) "MISSING" else it.evidenceState
                    )
                },
                personalCategoryMemories = room.personalCategoryMemories.map { FullBackupEntityMapper.memory(it).copy(expenseDeleted = it.expenseId !in expenseIds) },
                learningJobs = room.learningJobs.map(FullBackupEntityMapper::job),
                personalCategoryRules = room.personalCategoryRules.map { rule ->
                    FullBackupEntityMapper.rule(rule, com.nanzhufeng.expensecapture.domain.ledger.RuleCorrectionSources.resolveForBackup(
                        rule.sourceCorrectionIds, legacySourceIds, eventSourceIds))
                },
                ledgerLearningCorrections = room.ledgerLearningCorrections.map {
                    FullBackupEntityMapper.legacyCorrection(it).copy(
                        expenseDeleted = it.expenseId !in expenseIds,
                        evidenceId = it.evidenceId.takeIf(screenshotIds::contains)?.let(FullBackupEntityMapper::screenshotId)
                    )
                },
                subscriptionDrafts = drafts, missingAssets = missing, originals = originals
            ).let { if (includeOriginalImages) it else it.withoutOriginalImages() }
        )
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        FullBackupCaptureResult.Rejected(error.message ?: error.javaClass.simpleName)
    }

    suspend fun previewExport(includeOriginalImages: Boolean = true): FullBackupExportPreview = when (val capture = captureSnapshot(includeOriginalImages)) {
        is FullBackupCaptureResult.Rejected -> FullBackupExportPreview.Rejected(capture.reason)
        is FullBackupCaptureResult.Ready -> FullBackupExportPreview.Ready(capture.snapshot.preview())
    }

    suspend fun export(output: OutputStream, password: CharArray?, includeOriginalImages: Boolean = true): FullBackupWriteResult =
        when (val capture = captureSnapshot(includeOriginalImages)) {
            is FullBackupCaptureResult.Rejected -> FullBackupWriteResult.Rejected(capture.reason)
            is FullBackupCaptureResult.Ready -> archiveWriter.write(capture.snapshot, output, password)
        }

    private fun FullBackupSnapshot.preview() = FullBackupPreview(
        appVersion = appVersion, createdAt = createdAt,
        counts = linkedMapOf(
            "expenses" to expenses.size.toLong(), "notification_evidence" to notificationEvidence.size.toLong(),
            "screenshot_evidence" to screenshotEvidence.size.toLong(), "subscription_plans" to subscriptionPlans.size.toLong(),
            "subscription_occurrences" to subscriptionOccurrences.size.toLong(), "merchant_profiles" to merchantProfiles.size.toLong(),
            "merchant_category_weights" to merchantCategoryWeights.size.toLong(), "managed_categories" to managedCategories.size.toLong(),
            "evidence_assets" to assets.size.toLong(), "subscription_drafts" to subscriptionDrafts.size.toLong(),
            "correction_learning_events" to correctionLearningEvents.size.toLong(),
            "personal_category_memories" to personalCategoryMemories.size.toLong(), "learning_jobs" to learningJobs.size.toLong(),
            "personal_category_rules" to personalCategoryRules.size.toLong(),
            "ledger_learning_corrections" to ledgerLearningCorrections.size.toLong()
        ),
        originalAssetCount = originals.size.toLong(), originalAssetBytes = originals.values.sumOf(File::length),
        missingAssetCount = missingAssets.size.toLong(), encrypted = false, includesOriginalImages = includesOriginalImages
    )

    private fun File.sha256(): String = FileInputStream(this).use { input ->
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
