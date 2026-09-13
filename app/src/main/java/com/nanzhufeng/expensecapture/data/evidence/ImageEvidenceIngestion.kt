package com.nanzhufeng.expensecapture.data.evidence

import com.nanzhufeng.expensecapture.data.db.EvidenceAssetEntity
import com.nanzhufeng.expensecapture.data.db.ScreenshotEvidenceEntity
import com.nanzhufeng.expensecapture.data.importexport.OcrTextCandidate
import com.nanzhufeng.expensecapture.domain.ledger.mutation.ImageImportMutationResult
import com.nanzhufeng.expensecapture.domain.ledger.mutation.imageImportMutationEventKey
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureDecision
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureStoragePolicy
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import java.io.InputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.roundToLong

interface ImageEvidenceStore {
    suspend fun importOriginal(input: EvidenceInput): EvidenceImportResult
    fun open(asset: EvidenceAssetEntity): InputStream
    suspend fun discardIfUnreferenced(assetId: String): Boolean
}

sealed interface AutomaticImageIngestionResult {
    data class CopyFailed(val reason: String) : AutomaticImageIngestionResult
    data class RecognitionFailed(val asset: EvidenceAssetEntity, val reason: String) : AutomaticImageIngestionResult
    data class Ignored(val assetId: String, val discarded: Boolean) : AutomaticImageIngestionResult
    data class Captured(
        val asset: EvidenceAssetEntity,
        val decision: ScreenshotCaptureDecision,
        val externalDeleted: Boolean
    ) : AutomaticImageIngestionResult
}

sealed interface ManualImagePreparationResult<out T> {
    data class CopyFailed(val reason: String) : ManualImagePreparationResult<Nothing>
    data class RecognitionFailed(
        val asset: EvidenceAssetEntity,
        val evidenceId: Long,
        val reason: String
    ) : ManualImagePreparationResult<Nothing>
    data class Ready<T>(
        val asset: EvidenceAssetEntity,
        val evidenceId: Long,
        val preview: T
    ) : ManualImagePreparationResult<T>
}

data class PendingManualImageEvidence(
    val imageIndex: Int,
    val evidence: ScreenshotEvidenceEntity,
    val events: List<ParsedExpenseEvent>
)

data class ManualImageCommitResult(
    val imageIndex: Int,
    val evidence: ScreenshotEvidenceEntity,
    val writtenCount: Int,
    val duplicateCount: Int,
    val rejectedEvents: List<ParsedExpenseEvent> = emptyList(),
    val rejectionReasons: List<String> = emptyList()
)

sealed interface ManualImageEventCommitOutcome {
    data object Imported : ManualImageEventCommitOutcome
    data object Duplicate : ManualImageEventCommitOutcome
    data class Rejected(val reason: String) : ManualImageEventCommitOutcome
}

data class ManualImageReplacementCommitResult(
    val replacementResult: ImageImportMutationResult,
    val imageResults: List<ManualImageCommitResult>
)

class ManualImageBatchCommitter(
    private val commitEvent: suspend (ParsedExpenseEvent) -> ManualImageEventCommitOutcome
) {
    suspend fun commitReplacement(
        pendingImages: List<PendingManualImageEvidence>,
        finalEvents: List<ParsedExpenseEvent>,
        replace: suspend (List<ParsedExpenseEvent>) -> ImageImportMutationResult
    ): ManualImageReplacementCommitResult {
        val pendingKeys = pendingImages.associate { pending ->
            pending.imageIndex to pending.events
                .map(::imageImportMutationEventKey)
                .distinct()
        }
        val allPendingKeys = pendingKeys.values.flatten().toSet()
        val finalKeys = finalEvents.map(::imageImportMutationEventKey).distinct()
        require(finalKeys.all(allPendingKeys::contains)) {
            "月份替换事件无法映射到手动图片证据"
        }

        val replacement = replace(finalEvents)
        require(replacement.insertedEventKeys.size == replacement.insertedCount) {
            "月份替换插入数量与稳定事件身份数量不一致"
        }
        require(replacement.insertedEventKeys.all(finalKeys::contains)) {
            "月份替换返回了不属于本次确认的事件身份"
        }

        val insertedKeys = replacement.insertedEventKeys.toSet()
        val allocated = mutableSetOf<String>()
        val imageResults = pendingImages.map { pending ->
            var written = 0
            var duplicate = 0
            pendingKeys.getValue(pending.imageIndex).forEach { key ->
                if (key in insertedKeys && allocated.add(key)) {
                    written++
                } else {
                    duplicate++
                }
            }
            ManualImageCommitResult(pending.imageIndex, pending.evidence, written, duplicate)
        }
        require(imageResults.sumOf(ManualImageCommitResult::writtenCount) == replacement.insertedCount) {
            "逐图写入归因总数与月份替换实际插入数不一致"
        }
        return ManualImageReplacementCommitResult(replacement, imageResults)
    }

    suspend fun commit(
        pendingImages: List<PendingManualImageEvidence>,
        finalEvents: List<ParsedExpenseEvent>
    ): List<ManualImageCommitResult> {
        val pendingKeys = pendingImages.associate { pending ->
            pending.imageIndex to pending.events.map(ParsedExpenseEvent::manualCommitKey).distinct()
        }
        val finalByKey = finalEvents.distinctBy(ParsedExpenseEvent::manualCommitKey)
            .associateBy(ParsedExpenseEvent::manualCommitKey)
        val ownerByKey = finalByKey.keys.associateWith { key ->
            pendingImages.firstOrNull { pending -> key in pendingKeys.getValue(pending.imageIndex) }?.imageIndex
        }
        val outcomesByKey = linkedMapOf<ManualCommitEventKey, ManualImageEventCommitOutcome>()
        finalByKey.forEach { (key, event) ->
            outcomesByKey[key] = try {
                commitEvent(event)
            } catch (error: Exception) {
                ManualImageEventCommitOutcome.Rejected(
                    error.message?.takeIf(String::isNotBlank) ?: error::class.java.simpleName
                )
            }
        }

        return pendingImages.map { pending ->
            var written = 0
            var duplicate = 0
            val rejectedEvents = mutableListOf<ParsedExpenseEvent>()
            val rejectionReasons = mutableListOf<String>()
            pendingKeys.getValue(pending.imageIndex).forEach { key ->
                if (ownerByKey[key] != pending.imageIndex) {
                    duplicate++
                    return@forEach
                }
                when (val outcome = outcomesByKey[key]) {
                    ManualImageEventCommitOutcome.Imported -> written++
                    ManualImageEventCommitOutcome.Duplicate -> duplicate++
                    is ManualImageEventCommitOutcome.Rejected -> {
                        finalByKey[key]?.let(rejectedEvents::add)
                        rejectionReasons += outcome.reason
                    }
                    null -> Unit
                }
            }
            ManualImageCommitResult(
                pending.imageIndex,
                pending.evidence,
                written,
                duplicate,
                rejectedEvents,
                rejectionReasons
            )
        }
    }
}

private data class ManualCommitEventKey(
    val minute: Long,
    val normalizedMerchant: String,
    val amountCents: Long,
    val eventType: EventType
)

private fun ParsedExpenseEvent.manualCommitKey() = ManualCommitEventKey(
    minute = timestamp / 60_000L,
    normalizedMerchant = normalizedMerchant,
    amountCents = (amount * 100.0).roundToLong(),
    eventType = eventType
)

private typealias ImageRecognizer = suspend (
    openPrivateCopy: () -> InputStream,
    fastScreenshotMode: Boolean
) -> List<OcrTextCandidate>

private typealias PreliminaryImageRecognizer = suspend (
    openPrivateCopy: () -> InputStream,
    fastScreenshotMode: Boolean,
    onPreliminaryCandidates: (List<OcrTextCandidate>) -> Unit
) -> List<OcrTextCandidate>

class ImageEvidenceIngestion private constructor(
    private val store: ImageEvidenceStore,
    private val workDispatcher: CoroutineDispatcher,
    private val recognize: ImageRecognizer,
    private val recognizeWithPreliminary: PreliminaryImageRecognizer?,
    @Suppress("UNUSED_PARAMETER") private val internalConstructorMarker: Unit
) {
    constructor(
        store: ImageEvidenceStore,
        workDispatcher: CoroutineDispatcher = Dispatchers.IO,
        recognize: ImageRecognizer
    ) : this(store, workDispatcher, recognize, null, Unit)

    constructor(
        store: ImageEvidenceStore,
        workDispatcher: CoroutineDispatcher = Dispatchers.IO,
        recognize: ImageRecognizer,
        recognizeWithPreliminary: PreliminaryImageRecognizer
    ) : this(store, workDispatcher, recognize, recognizeWithPreliminary, Unit)

    private val ingestionMutex = Mutex()

    suspend fun runAutomatic(
        input: EvidenceInput,
        autoDeleteEnabled: Boolean = true,
        hasAllFilesAccess: Boolean,
        onProcessingStarted: () -> Unit = {},
        isLikelyTransaction: (List<OcrTextCandidate>) -> Boolean,
        /** 自动截图模型优先时不打开本地 OCR；模型直接读取已保存的原图。 */
        modelFirst: Boolean = false,
        capture: suspend (EvidenceAssetEntity, List<OcrTextCandidate>) -> ScreenshotCaptureDecision,
        deleteExternal: suspend () -> Boolean
    ): AutomaticImageIngestionResult = withContext(workDispatcher) {
        ingestionMutex.withLock {
            val stored = when (val imported = store.importOriginal(input)) {
                is EvidenceImportResult.Failed ->
                    return@withLock AutomaticImageIngestionResult.CopyFailed(imported.reason)
                is EvidenceImportResult.Stored -> imported.asset
            }
            var preliminaryTransactionReported = false
            val candidates = if (modelFirst) {
                emptyList()
            } else try {
                val openPrivateCopy = { store.open(stored) }
                recognizeWithPreliminary?.invoke(openPrivateCopy, true) { preliminaryCandidates ->
                    if (!preliminaryTransactionReported && isLikelyTransaction(preliminaryCandidates)) {
                        preliminaryTransactionReported = true
                        onProcessingStarted()
                    }
                } ?: recognize(openPrivateCopy, true)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                return@withLock AutomaticImageIngestionResult.RecognitionFailed(
                    stored,
                    error.message ?: error::class.java.simpleName
                )
            }
            if (!modelFirst && !isLikelyTransaction(candidates)) {
                return@withLock AutomaticImageIngestionResult.Ignored(
                    assetId = stored.assetId,
                    discarded = store.discardIfUnreferenced(stored.assetId)
                )
            }
            if (!modelFirst && !preliminaryTransactionReported) onProcessingStarted()

            val decision = capture(stored, candidates)
            val reopenVerified = runCatching { store.open(stored).use { } }.isSuccess
            val shouldDelete = reopenVerified && ScreenshotCaptureStoragePolicy.shouldDelete(
                decision = decision,
                autoDeleteEnabled = autoDeleteEnabled,
                hasAllFilesAccess = hasAllFilesAccess
            )
            val deleted = shouldDelete && deleteExternal()
            if (decision == ScreenshotCaptureDecision.REQUIRES_REVIEW) {
                try {
                    // 正常待核对证据已有 assetId 引用，DAO 会拒绝删除；插入冲突留下的无引用副本才会被清理。
                    store.discardIfUnreferenced(stored.assetId)
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    // 清理失败时保留私有原图，绝不因此放宽外部图片删除条件。
                }
            }
            AutomaticImageIngestionResult.Captured(stored, decision, deleted)
        }
    }

    suspend fun <T> prepareManual(
        input: EvidenceInput,
        beginEvidence: suspend (EvidenceAssetEntity) -> Long,
        buildPreview: suspend (
            evidenceId: Long,
            asset: EvidenceAssetEntity,
            candidates: List<OcrTextCandidate>
        ) -> T
    ): ManualImagePreparationResult<T> = withContext(workDispatcher) {
        ingestionMutex.withLock {
            val stored = when (val imported = store.importOriginal(input)) {
                is EvidenceImportResult.Failed ->
                    return@withLock ManualImagePreparationResult.CopyFailed(imported.reason)
                is EvidenceImportResult.Stored -> imported.asset
            }
            val evidenceId = beginEvidence(stored)
            val candidates = try {
                recognize({ store.open(stored) }, false)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                return@withLock ManualImagePreparationResult.RecognitionFailed(
                    asset = stored,
                    evidenceId = evidenceId,
                    reason = error.message ?: error::class.java.simpleName
                )
            }
            ManualImagePreparationResult.Ready(
                asset = stored,
                evidenceId = evidenceId,
                preview = buildPreview(evidenceId, stored, candidates)
            )
        }
    }
}
