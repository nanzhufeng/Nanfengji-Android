package com.nanzhufeng.expensecapture.data.importexport

import android.content.Context
import android.content.SharedPreferences
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import java.time.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** 仅当前设备的图片复核会话；不含原图 URI、系统授权或任何正式流水。 */
data class ImageImportReviewDraftSession(
    val sourceReport: ImportReport,
    val draft: ImageImportReviewDraft,
    val selectedDay: LocalDate?
)

interface ImageImportReviewDraftStore {
    fun load(): ImageImportReviewDraftSession?
    fun save(session: ImageImportReviewDraftSession)
    fun clear()
}

class SharedPreferencesImageImportReviewDraftStore internal constructor(
    private val preferences: SharedPreferences
) : ImageImportReviewDraftStore {
    constructor(context: Context) : this(context.getSharedPreferences(PREFERENCE_NAME, Context.MODE_PRIVATE))

    override fun load(): ImageImportReviewDraftSession? {
        val payload = preferences.getString(KEY_SESSION, null) ?: return null
        return ImageImportReviewDraftCodec.decode(payload)
            ?: run {
                clear()
                null
            }
    }

    override fun save(session: ImageImportReviewDraftSession) {
        preferences.edit().putString(KEY_SESSION, ImageImportReviewDraftCodec.encode(session)).apply()
    }

    override fun clear() {
        preferences.edit().remove(KEY_SESSION).apply()
    }

    private companion object {
        const val PREFERENCE_NAME = "image_import_review_draft_v1"
        const val KEY_SESSION = "session"
    }
}

/** JSON 只用于本机草稿恢复；解码异常或枚举不兼容时返回空而不是猜测数据。 */
object ImageImportReviewDraftCodec {
    private val json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    fun encode(session: ImageImportReviewDraftSession): String =
        json.encodeToString(session.toPersisted())

    fun decode(payload: String): ImageImportReviewDraftSession? = runCatching {
        json.decodeFromString<PersistedSession>(payload).toDomain()
    }.getOrNull()
}

@Serializable
private data class PersistedSession(
    val sourceReport: PersistedReport,
    val draft: PersistedDraft,
    val selectedDay: String? = null
)

@Serializable
private data class PersistedReport(
    val changedCount: Int,
    val parsedCount: Int,
    val unmatchedRefunds: List<PersistedRefund> = emptyList(),
    val message: String = "",
    val recognizedTextPreview: String = "",
    val failedCount: Int = 0,
    val imageDiagnostics: List<PersistedDiagnostic> = emptyList(),
    val pendingImageEvents: List<PersistedEvent> = emptyList(),
    val imageReviewEntries: List<PersistedReviewEntry> = emptyList(),
    val imageDayEvidence: List<PersistedDayEvidence> = emptyList(),
    val imageReconciliationSummary: String = "",
    val imageReconciliationBlockingReason: String = "",
    val validatedImageMonthKeys: Set<String> = emptySet(),
    val validatedImageDayKeys: Set<String> = emptySet(),
    val imageOutcomes: List<PersistedImageOutcome> = emptyList(),
    val tableRejectedRows: List<PersistedRejectedRow> = emptyList()
)

@Serializable
private data class PersistedImageOutcome(
    val imageIndex: Int,
    val kind: String,
    val count: Int = 1,
    val reason: String = "",
    val evidenceId: Long? = null
)

@Serializable
private data class PersistedEvent(
    val amount: Double,
    val merchant: String,
    val normalizedMerchant: String,
    val rawText: String,
    val l1Category: String,
    val l2Category: String,
    val region: String,
    val timestamp: Long,
    val sourceType: String,
    val eventType: String,
    val confidence: Double,
    val ledgerNote: String? = null,
    val modelAuthoritative: Boolean = false
)

@Serializable
private data class PersistedReviewEntry(val id: String, val event: PersistedEvent, val imageIndex: Int? = null)

@Serializable
private data class PersistedDayEvidence(
    val imageIndex: Int,
    val date: String,
    val expectedCents: Long,
    val parsedCents: Long,
    val parsedCount: Int
)

@Serializable
private data class PersistedCandidate(
    val id: String,
    val event: PersistedEvent,
    val sourceSummary: String,
    val imageIndex: Int? = null,
    val isAggregateFallback: Boolean = false
)

@Serializable
private data class PersistedDecision(
    val groupId: String,
    val status: String,
    val candidateCount: Int,
    val selectedSource: String = "",
    val selectedPosition: String = "",
    val reason: String,
    val candidates: List<PersistedCandidate> = emptyList()
)

@Serializable
private data class PersistedDiagnostic(
    val index: Int,
    val candidateCount: Int,
    val recognizedLineCount: Int,
    val parsedCount: Int,
    val message: String,
    val recognizedTextPreview: String,
    val parsedPreview: String,
    val recognizedLedgerMonth: Int? = null,
    val recognizedLedgerTotal: Double? = null,
    val recognizedLedgerCount: Int? = null,
    val candidateDecisions: List<PersistedDecision> = emptyList()
)

@Serializable
private data class PersistedRefund(
    val timestamp: Long,
    val merchant: String,
    val amount: Double,
    val category: String,
    val note: String
)

@Serializable
private data class PersistedRejectedRow(
    val fileType: String,
    val sheetName: String,
    val rowNumber: Int,
    val reason: String
)

@Serializable
private data class PersistedDraft(
    val excludedEntryIds: Set<String> = emptySet(),
    val entryOverrides: Map<String, PersistedEvent> = emptyMap(),
    val groupResolutions: Map<String, PersistedResolution> = emptyMap(),
    val manualAdditions: List<PersistedManualAddition> = emptyList()
)

@Serializable
private data class PersistedResolution(
    val kind: String,
    val candidateId: String? = null,
    val reviewedEvent: PersistedEvent? = null,
    val reviewedAgainstSource: Boolean,
    val reviewNote: String
)

@Serializable
private data class PersistedManualAddition(
    val id: String,
    val imageIndex: Int,
    val event: PersistedEvent,
    val reviewedAgainstSource: Boolean,
    val reviewNote: String
)

private fun ImageImportReviewDraftSession.toPersisted() = PersistedSession(
    sourceReport = sourceReport.toPersisted(),
    draft = draft.toPersisted(),
    selectedDay = selectedDay?.toString()
)

private fun PersistedSession.toDomain(): ImageImportReviewDraftSession? {
    val report = sourceReport.toDomain() ?: return null
    val draft = draft.toDomain() ?: return null
    val day = selectedDay?.let { runCatching { LocalDate.parse(it) }.getOrNull() ?: return null }
    return ImageImportReviewDraftSession(report, draft, day)
}

private fun ImportReport.toPersisted() = PersistedReport(
    changedCount = changedCount,
    parsedCount = parsedCount,
    unmatchedRefunds = unmatchedRefunds.map { it.toPersisted() },
    message = message,
    recognizedTextPreview = recognizedTextPreview,
    failedCount = failedCount,
    imageDiagnostics = imageDiagnostics.map { it.toPersisted() },
    pendingImageEvents = pendingImageEvents.map { it.toPersisted() },
    imageReviewEntries = imageReviewEntries.map { it.toPersisted() },
    imageDayEvidence = imageDayEvidence.map { it.toPersisted() },
    imageReconciliationSummary = imageReconciliationSummary,
    imageReconciliationBlockingReason = imageReconciliationBlockingReason,
    validatedImageMonthKeys = validatedImageMonthKeys,
    validatedImageDayKeys = validatedImageDayKeys,
    imageOutcomes = imageOutcomes.map { it.toPersisted() },
    tableRejectedRows = tableRejectedRows.map { it.toPersisted() }
)

private fun PersistedReport.toDomain(): ImportReport? {
    val diagnostics = imageDiagnostics.mapOrNull { it.toDomain() } ?: return null
    val events = pendingImageEvents.mapOrNull { it.toDomain() } ?: return null
    val entries = imageReviewEntries.mapOrNull { it.toDomain() } ?: return null
    val dayEvidence = imageDayEvidence.mapOrNull { it.toDomain() } ?: return null
    val outcomes = imageOutcomes.mapOrNull { it.toDomain() } ?: return null
    return ImportReport(
        changedCount = changedCount,
        parsedCount = parsedCount,
        unmatchedRefunds = unmatchedRefunds.map { it.toDomain() },
        message = message,
        recognizedTextPreview = recognizedTextPreview,
        failedCount = failedCount,
        imageDiagnostics = diagnostics,
        pendingImageEvents = events,
        imageReviewEntries = entries,
        imageDayEvidence = dayEvidence,
        imageReconciliationSummary = imageReconciliationSummary,
        imageReconciliationBlockingReason = imageReconciliationBlockingReason,
        validatedImageMonthKeys = validatedImageMonthKeys,
        validatedImageDayKeys = validatedImageDayKeys,
        imageOutcomes = outcomes,
        tableRejectedRows = tableRejectedRows.map { it.toDomain() }
    )
}

private fun ImageImportOutcome.toPersisted() = PersistedImageOutcome(imageIndex, kind.name, count, reason, evidenceId)
private fun PersistedImageOutcome.toDomain(): ImageImportOutcome? =
    parseEnum<ImageImportOutcomeKind>(kind)?.let { ImageImportOutcome(imageIndex, it, count, reason, evidenceId) }

private fun ParsedExpenseEvent.toPersisted() = PersistedEvent(
    amount, merchant, normalizedMerchant, rawText, l1Category.name, l2Category, region.name,
    timestamp, sourceType.name, eventType.name, confidence, ledgerNote, modelAuthoritative
)

private fun PersistedEvent.toDomain(): ParsedExpenseEvent? {
    val l1 = parseEnum<L1Category>(l1Category) ?: return null
    val parsedRegion = parseEnum<Region>(region) ?: return null
    val parsedSource = parseEnum<SourceType>(sourceType) ?: return null
    val parsedType = parseEnum<EventType>(eventType) ?: return null
    return ParsedExpenseEvent(
        amount, merchant, normalizedMerchant, rawText, l1, l2Category, parsedRegion,
        timestamp, parsedSource, parsedType, confidence, ledgerNote ?: "", modelAuthoritative
    )
}

private fun ImageImportReviewEntry.toPersisted() = PersistedReviewEntry(id, event.toPersisted(), imageIndex)
private fun PersistedReviewEntry.toDomain(): ImageImportReviewEntry? =
    event.toDomain()?.let { ImageImportReviewEntry(id, it, imageIndex) }

private fun ImageImportDayEvidence.toPersisted() =
    PersistedDayEvidence(imageIndex, date.toString(), expectedCents, parsedCents, parsedCount)
private fun PersistedDayEvidence.toDomain(): ImageImportDayEvidence? =
    runCatching { LocalDate.parse(date) }.getOrNull()?.let { ImageImportDayEvidence(imageIndex, it, expectedCents, parsedCents, parsedCount) }

private fun ImageImportReviewCandidate.toPersisted() =
    PersistedCandidate(id, event.toPersisted(), sourceSummary, imageIndex, isAggregateFallback)
private fun PersistedCandidate.toDomain(): ImageImportReviewCandidate? =
    event.toDomain()?.let { ImageImportReviewCandidate(id, it, sourceSummary, imageIndex, isAggregateFallback) }

private fun ImageCandidateDecisionDiagnostic.toPersisted() = PersistedDecision(
    groupId, status, candidateCount, selectedSource, selectedPosition, reason, candidates.map { it.toPersisted() }
)
private fun PersistedDecision.toDomain(): ImageCandidateDecisionDiagnostic? {
    val restoredCandidates = candidates.mapOrNull { it.toDomain() } ?: return null
    return ImageCandidateDecisionDiagnostic(
        groupId, status, candidateCount, selectedSource, selectedPosition, reason, restoredCandidates
    )
}

private fun ImageImportDiagnostic.toPersisted() = PersistedDiagnostic(
    index, candidateCount, recognizedLineCount, parsedCount, message, recognizedTextPreview, parsedPreview,
    recognizedLedgerMonth, recognizedLedgerTotal, recognizedLedgerCount, candidateDecisions.map { it.toPersisted() }
)
private fun PersistedDiagnostic.toDomain(): ImageImportDiagnostic? {
    val decisions = candidateDecisions.mapOrNull { it.toDomain() } ?: return null
    return ImageImportDiagnostic(
        index, candidateCount, recognizedLineCount, parsedCount, message, recognizedTextPreview, parsedPreview,
        recognizedLedgerMonth, recognizedLedgerTotal, recognizedLedgerCount, decisions
    )
}

private fun UnmatchedRefundReportItem.toPersisted() = PersistedRefund(timestamp, merchant, amount, category, note)
private fun PersistedRefund.toDomain() = UnmatchedRefundReportItem(timestamp, merchant, amount, category, note)
private fun TableImportRowDiagnostic.toPersisted() = PersistedRejectedRow(fileType, sheetName, rowNumber, reason)
private fun PersistedRejectedRow.toDomain() = TableImportRowDiagnostic(fileType, sheetName, rowNumber, reason)

private fun ImageImportReviewDraft.toPersisted() = PersistedDraft(
    excludedEntryIds = excludedEntryIds,
    entryOverrides = entryOverrides.mapValues { (_, event) -> event.toPersisted() },
    groupResolutions = groupResolutions.mapValues { (_, resolution) -> resolution.toPersisted() },
    manualAdditions = manualAdditions.map { it.toPersisted() }
)

private fun PersistedDraft.toDomain(): ImageImportReviewDraft? {
    val overrides = entryOverrides.mapValuesOrNull { (_, event) -> event.toDomain() } ?: return null
    val resolutions = groupResolutions.mapValuesOrNull { (_, resolution) -> resolution.toDomain() } ?: return null
    val additions = manualAdditions.mapOrNull { it.toDomain() } ?: return null
    return ImageImportReviewDraft(excludedEntryIds, overrides, resolutions, additions)
}

private fun ImageImportReviewResolution.toPersisted(): PersistedResolution = when (this) {
    is ImageImportReviewResolution.Adopt -> PersistedResolution("ADOPT", candidateId, reviewedEvent.toPersisted(), reviewedAgainstSource, reviewNote)
    is ImageImportReviewResolution.Reject -> PersistedResolution("REJECT", reviewedAgainstSource = reviewedAgainstSource, reviewNote = reviewNote)
}

private fun PersistedResolution.toDomain(): ImageImportReviewResolution? {
    return when (kind) {
        "ADOPT" -> {
            val id = candidateId ?: return null
            val event = reviewedEvent?.toDomain() ?: return null
            ImageImportReviewResolution.Adopt(id, event, reviewedAgainstSource, reviewNote)
        }
        "REJECT" -> ImageImportReviewResolution.Reject(reviewedAgainstSource, reviewNote)
        else -> null
    }
}

private fun ImageImportReviewManualAddition.toPersisted() =
    PersistedManualAddition(id, imageIndex, event.toPersisted(), reviewedAgainstSource, reviewNote)
private fun PersistedManualAddition.toDomain(): ImageImportReviewManualAddition? =
    event.toDomain()?.let { ImageImportReviewManualAddition(id, imageIndex, it, reviewedAgainstSource, reviewNote) }

private inline fun <reified T> parseEnum(value: String): T? =
        runCatching { if (T::class == L1Category::class) L1Category.valueOf(value.trim()) as T
        else T::class.java.enumConstants.first { (it as Enum<*>).name == value.trim() } }.getOrNull()

private inline fun <T, R> List<T>.mapOrNull(transform: (T) -> R?): List<R>? {
    val mapped = ArrayList<R>(size)
    for (item in this) mapped += transform(item) ?: return null
    return mapped
}

private inline fun <K, V, R> Map<K, V>.mapValuesOrNull(transform: (Map.Entry<K, V>) -> R?): Map<K, R>? {
    val mapped = LinkedHashMap<K, R>(size)
    for (entry in entries) mapped[entry.key] = transform(entry) ?: return null
    return mapped
}
