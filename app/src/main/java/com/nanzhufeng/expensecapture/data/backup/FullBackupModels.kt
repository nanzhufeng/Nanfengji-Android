package com.nanzhufeng.expensecapture.data.backup

import java.io.File
import java.io.Closeable
import java.io.IOException
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@Serializable
data class BackupEntryDigest(val path: String, val size: Long, val sha256: String)

@Serializable
data class FullBackupManifest(
    val format: String = FORMAT,
    val version: Int = VERSION,
    val appVersion: String,
    val createdAt: Long,
    val counts: Map<String, Long>,
    val originalAssetCount: Long,
    val originalAssetBytes: Long,
    val complete: Boolean,
    val missingAssetCount: Long,
    val entries: List<BackupEntryDigest>
) {
    val includesOriginalImages: Boolean get() = (counts["evidence_assets"] ?: 0) > 0
    companion object {
        const val FORMAT = "nanfeng-full-backup"
        const val LEGACY_VERSION = 1
        const val PREVIOUS_VERSION = 2
        /** v3 起修正学习的事件、记忆、任务和规则与账本一起恢复。 */
        const val VERSION = 4
        val SUPPORTED_VERSIONS = setOf(LEGACY_VERSION, PREVIOUS_VERSION, 3, VERSION)
    }
}

@Serializable
data class BackupExpense(
    val id: String, val amount: Double, val refundAmount: Double, val refundNote: String,
    val refundUpdatedAt: Long?, val merchant: String, val normalizedMerchant: String,
    val rawText: String, val l1Category: String, val l2Category: String, val region: String,
    val currencyCode: String, val accountName: String, val importEvidence: String,
    val timestamp: Long, val source: String, val confidence: Double, val userCorrected: Boolean,
    val eventType: String, val includedInSpending: Boolean, val dedupGroupId: String,
    val createdAt: Long, val updatedAt: Long, val userRemark: String? = null,
    val cnyRate: Double? = null, val rateReferenceEpochDay: Long? = null,
    val rateSource: String? = null, val rateStatus: String = "PENDING",
    val hiddenFromDefaultViews: Boolean = false,
    val decisionSource: String = "AUTOMATIC", val appliedRuleId: Long? = null,
    val appliedMemoryId: Long? = null, val decisionVersion: Int = 1,
    val correctionLearningPending: Boolean = false,
    val correctionLearningOriginalL1: String? = null,
    val correctionLearningOriginalL2: String = "",
    val correctionLearningOriginalSource: String? = null,
    val correctionLearningOriginalEventType: String? = null,
    val correctionLearningOriginalCurrencyCode: String? = null,
    val correctionLearningOriginalRemark: String? = null
)

@Serializable
data class BackupNotificationEvidence(
    val id: String, val packageName: String, val appName: String, val title: String, val text: String,
    val rawText: String, val parsedAmount: Double?, val parsedMerchant: String?,
    val detectedSourceType: String, val eventType: String, val timestamp: Long,
    val linkedExpenseId: String?, val dedupGroupId: String?, val confidence: Double,
    val notificationKey: String, val channelId: String, val channelName: String,
    val decision: String, val decisionReason: String
)

@Serializable
data class BackupScreenshotEvidence(
    val id: String, val capturedAt: Long, val observedAt: Long,
    val rawText: String, val parsedAmount: Double?, val parsedMerchant: String?,
    val linkedExpenseId: String?, val decision: String, val decisionReason: String,
    val assetId: String?, val sourceKind: String
)

@Serializable
data class BackupCaptureReview(
    val taskKey: String, val sourceKind: String, val sourceEvidenceId: Long, val state: String,
    val reasonCode: String, val reasonMessage: String, val draftJson: String, val issuesJson: String,
    val linkedExpenseId: String?, val createdAt: Long, val updatedAt: Long
)

@Serializable
data class BackupSubscriptionPlan(
    val id: String, val planKey: String, val displayName: String, val merchant: String,
    val normalizedMerchant: String, val amount: Double, val l1Category: String, val region: String,
    val currencyCode: String, val accountName: String, val l2Category: String, val note: String,
    val cadence: String, val billingMonth: Int?, val billingDay: Int,
    val effectiveStartEpochDay: Long, val paused: Boolean, val archivedAt: Long?,
    val createdAt: Long, val updatedAt: Long
)

@Serializable
data class BackupSubscriptionOccurrence(
    val id: String, val planId: String, val planKey: String, val periodKey: String,
    val scheduledAt: Long, val expenseId: String, val createdAt: Long
)

@Serializable
data class BackupMerchantProfile(
    val normalizedMerchant: String, val merchant: String, val preferredCategory: String,
    val lastUpdated: Long, val totalCorrections: Int, val consistentCorrections: Int
)

@Serializable
data class BackupMerchantCategoryWeight(
    val normalizedMerchant: String, val l1Category: String, val weight: Double, val lastUpdated: Long
)

@Serializable
data class BackupManagedCategory(
    val key: String, val level: Int, val parentKey: String, val l1Category: String, val name: String,
    val sortOrder: Int, val enabled: Boolean, val builtIn: Boolean, val createdAt: Long, val updatedAt: Long
)

@Serializable
data class BackupEvidenceAsset(
    val assetId: String, val sha256: String?, val mimeType: String, val extension: String,
    val byteSize: Long, val width: Int, val height: Int, val source: String, val status: String,
    val statusReason: String, val createdAt: Long, val updatedAt: Long,
    val relativePath: String = ""
)

@Serializable
data class MissingAssetDiagnostic(
    val assetId: String, val status: String, val reason: String, val expectedSha256: String? = null
)

@Serializable
data class BackupSubscriptionDraft(
    val key: String, val merchant: String, val amountText: String, val l1Category: String,
    val currencyCode: String, val l2Category: String, val note: String, val cadence: String,
    val billingMonthText: String, val billingDayText: String, val startDateEpochDay: Long,
    val targetPlanId: String? = null,
    val targetPlanKey: String? = null
)

/**
 * 下列 ID 都是归档内的稳定引用键，而不是恢复目标数据库的 RowId。恢复时必须重新映射，
 * 防止“替换恢复后 RowId 复用”把学习结论挂到另一笔流水上。
 */
@Serializable
data class BackupCorrectionLearningEvent(
    val id: String, val expenseId: String, val revision: Int, val sourceType: String,
    val originalL1: String, val originalL2: String, val correctedL1: String, val correctedL2: String,
    val decisionSource: String, val correctedRuleId: String? = null, val normalizedMerchant: String,
    val safeProductSemantic: String, val evidenceId: String? = null, val evidenceState: String,
    val consentAtCreation: Boolean, val localApplied: Boolean, val excludedFromAi: Boolean,
    val status: String, val statusReason: String = "", val jobId: String? = null,
    val createdAt: Long, val updatedAt: Long,
    /** 原流水已删除，expenseId 仅保留历史分组身份，恢复时不得绑定现存流水。 */
    val expenseDeleted: Boolean = false,
    val originalEventType: String? = null,
    val correctedEventType: String? = null,
    val originalSource: String? = null,
    val correctedSource: String? = null,
    val originalCurrencyCode: String? = null,
    val correctedCurrencyCode: String? = null,
    val originalRemark: String? = null,
    val correctedRemark: String? = null
)

@Serializable
data class BackupPersonalCategoryMemory(
    val id: String, val eventId: String, val expenseId: String, val normalizedMerchant: String,
    val productFingerprint: String, val l1Category: String, val l2Category: String, val specificity: String,
    val enabled: Boolean, val pinned: Boolean, val createdAt: Long, val updatedAt: Long,
    val lastAppliedAt: Long? = null,
    /** 原流水已删除，expenseId 仅保留历史分组身份，恢复时不得绑定现存流水。 */
    val expenseDeleted: Boolean = false
)

@Serializable
data class BackupLearningJob(
    val id: String, val idempotencyKey: String, val status: String, val statusReason: String = "",
    val attempt: Int, val nextRunAt: Long? = null, val leaseUntil: Long? = null,
    val errorCategory: String = "", val createdAt: Long, val updatedAt: Long
)

/** 旧版 AI 规则仍可能被截图录入使用，因此同样属于用户数据。 */
@Serializable
data class BackupPersonalCategoryRule(
    val id: String, val normalizedMerchant: String, val requiredKeywords: String,
    val l1Category: String, val l2Category: String, val rationale: String,
    val sourceCorrectionIds: List<String> = emptyList(), val enabled: Boolean, val status: String,
    val evidenceCount: Int, val appliedCount: Int, val overriddenCount: Int, val disabledReason: String,
    val lastAppliedAt: Long? = null, val lastOverriddenAt: Long? = null, val version: Int,
    val createdAt: Long, val updatedAt: Long,
    val originalEventType: String? = null,
    val correctedEventType: String? = null,
    val originalSource: String? = null,
    val correctedSource: String? = null,
    val originalCurrencyCode: String? = null,
    val correctedCurrencyCode: String? = null,
    val originalRemark: String? = null,
    val correctedRemark: String? = null
)

/** 仅用于把旧规则的来源审计一起迁移；不包含原始截图或完整 OCR。 */
@Serializable
data class BackupLedgerLearningCorrection(
    val id: String, val expenseId: String, val evidenceId: String? = null,
    val originalL1: String, val originalL2: String, val correctedL1: String, val correctedL2: String,
    val normalizedMerchant: String, val merchantSemantic: String, val productSemantic: String,
    val changedFields: String, val state: String, val createdAt: Long, val processedAt: Long? = null,
    /** 原流水已删除，expenseId 仅保留历史分组身份，恢复时不得绑定现存流水。 */
    val expenseDeleted: Boolean = false,
    val originalEventType: String? = null,
    val correctedEventType: String? = null,
    val originalSource: String? = null,
    val correctedSource: String? = null,
    val originalCurrencyCode: String? = null,
    val correctedCurrencyCode: String? = null,
    val originalRemark: String? = null,
    val correctedRemark: String? = null
)

data class ArchiveSafetyLimits(
    val maxEntries: Int = 100_000,
    val maxEntryBytes: Long = 256L * 1024 * 1024,
    val maxTotalBytes: Long = 64L * 1024 * 1024 * 1024
) {
    init {
        require(maxEntries > 0 && maxEntryBytes > 0 && maxTotalBytes > 0) { "归档安全上限必须为正数" }
    }
}

@Serializable
data class AppSettingsSnapshot(
    val screenshotCaptureDesiredEnabled: Boolean,
    val guidedPlatformIds: Set<String>
)

sealed interface FullBackupCaptureResult {
    data class Ready(val snapshot: FullBackupSnapshot) : FullBackupCaptureResult
    data class Rejected(val reason: String) : FullBackupCaptureResult
}

sealed interface FullBackupExportPreview {
    data class Ready(val preview: FullBackupPreview) : FullBackupExportPreview
    data class Rejected(val reason: String) : FullBackupExportPreview
}

@Serializable
data class FullBackupSnapshot(
    val appVersion: String,
    val createdAt: Long,
    val expenses: List<BackupExpense> = emptyList(),
    val notificationEvidence: List<BackupNotificationEvidence> = emptyList(),
    val screenshotEvidence: List<BackupScreenshotEvidence> = emptyList(),
    val captureReviews: List<BackupCaptureReview> = emptyList(),
    val subscriptionPlans: List<BackupSubscriptionPlan> = emptyList(),
    val subscriptionOccurrences: List<BackupSubscriptionOccurrence> = emptyList(),
    val merchantProfiles: List<BackupMerchantProfile> = emptyList(),
    val merchantCategoryWeights: List<BackupMerchantCategoryWeight> = emptyList(),
    val managedCategories: List<BackupManagedCategory> = emptyList(),
    val assets: List<BackupEvidenceAsset> = emptyList(),
    val correctionLearningEvents: List<BackupCorrectionLearningEvent> = emptyList(),
    val personalCategoryMemories: List<BackupPersonalCategoryMemory> = emptyList(),
    val learningJobs: List<BackupLearningJob> = emptyList(),
    val personalCategoryRules: List<BackupPersonalCategoryRule> = emptyList(),
    val ledgerLearningCorrections: List<BackupLedgerLearningCorrection> = emptyList(),
    val settings: AppSettingsSnapshot,
    val subscriptionDrafts: List<BackupSubscriptionDraft> = emptyList(),
    val missingAssets: List<MissingAssetDiagnostic> = emptyList(),
    @Transient val originals: Map<String, File> = emptyMap(),
    /** 只供小型测试 helper 使用；生产快照必须使用 originals 文件流。 */
    @Transient val originalBytes: Map<String, ByteArray> = emptyMap()
) {
    val includesOriginalImages: Boolean get() = assets.isNotEmpty()
}

/** Export/cloud content policy; the source snapshot and local evidence files stay untouched. */
internal fun FullBackupSnapshot.withoutOriginalImages(): FullBackupSnapshot = copy(
    screenshotEvidence = screenshotEvidence.map { it.copy(assetId = null) },
    assets = emptyList(), missingAssets = emptyList(), originals = emptyMap(), originalBytes = emptyMap()
)

data class FullBackupPreview(
    val appVersion: String,
    val createdAt: Long,
    val counts: Map<String, Long>,
    val originalAssetCount: Long,
    val originalAssetBytes: Long,
    val missingAssetCount: Long,
    val encrypted: Boolean,
    val includesOriginalImages: Boolean = true
)

/** inspect Ready 的拥有者必须 use/close，关闭会递归删除完整暂存目录。 */
class StagedFullBackup(val snapshot: FullBackupSnapshot, val directory: File) : Closeable {
    private var cleanupDirectory: (File) -> Boolean = { target ->
        !target.exists() || target.deleteRecursively()
    }

    internal constructor(
        snapshot: FullBackupSnapshot,
        directory: File,
        cleanupDirectory: (File) -> Boolean
    ) : this(snapshot, directory) {
        this.cleanupDirectory = cleanupDirectory
    }

    override fun close() {
        val cleaned = !directory.exists() || runCatching {
            cleanupDirectory(directory) && !directory.exists()
        }.getOrDefault(false)
        if (!cleaned) {
            throw IOException(BackupPasswordProtection.TEMP_CLEANUP_FAILURE_REASON)
        }
    }
}

sealed interface FullBackupInspection {
    data class Ready(val preview: FullBackupPreview, val staged: StagedFullBackup) : FullBackupInspection
    data class Rejected(val reason: String) : FullBackupInspection
    data object PasswordRequired : FullBackupInspection
}

sealed interface FullBackupWriteResult {
    data class Success(
        val manifest: FullBackupManifest,
        val cleanupWarning: String? = null
    ) : FullBackupWriteResult
    data class Rejected(val reason: String) : FullBackupWriteResult
}
