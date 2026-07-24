package com.nanzhufeng.expensecapture.data.diagnostic

import com.nanzhufeng.expensecapture.data.importexport.ImportReport
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@Serializable
enum class OcrDiagnosticMode { IMAGE_IMPORT, TRANSACTION_SCREENSHOT }

@Serializable
data class OcrDiagnosticLineTrace(
    val text: String,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
)

@Serializable
data class OcrDiagnosticCandidateTrace(
    val recognizer: String,
    val preprocess: String,
    val segmentIndex: Int,
    val segmentCount: Int,
    val segmentTop: Int,
    val segmentBottom: Int,
    val sourceImageWidth: Int,
    val sourceImageHeight: Int,
    val sourceCropLeft: Int = 0,
    val sourceCropTop: Int = 0,
    val sourceCropRight: Int = sourceImageWidth,
    val sourceCropBottom: Int = sourceImageHeight,
    val inputImageWidth: Int = sourceImageWidth,
    val inputImageHeight: Int = sourceImageHeight,
    val text: String,
    val spatialText: String,
    val lines: List<OcrDiagnosticLineTrace>
)

@Serializable
data class OcrDiagnosticEventTrace(
    val amount: Double,
    val merchant: String,
    val normalizedMerchant: String,
    val timestamp: Long,
    val l1Category: String,
    val l2Category: String,
    val region: String,
    val sourceType: String,
    val eventType: String,
    val includedInSpending: Boolean,
    val confidence: Double,
    val rawText: String
)

@Serializable
data class OcrDiagnosticDecisionTrace(
    val groupId: String,
    val status: String,
    val candidateCount: Int,
    val selectedSource: String,
    val selectedPosition: String,
    val reason: String
)

@Serializable
data class OcrDiagnosticParseTrace(
    val message: String,
    val recognizedTextPreview: String,
    val events: List<OcrDiagnosticEventTrace>,
    val decisions: List<OcrDiagnosticDecisionTrace>,
    val screenshotDecision: String? = null,
    val screenshotReason: String? = null,
    val screenshotMerchant: String? = null,
    val screenshotAmount: Double? = null
)

@Serializable
data class OcrDiagnosticFailure(val stage: String, val reason: String)

@Serializable
data class OcrDiagnosticImageImportSummary(
    val parsedCount: Int,
    val failedCount: Int,
    val pendingCount: Int,
    val reconciliationSummary: String,
    val blockingReason: String,
    val validatedMonthKeys: List<String>
)

@Serializable
data class OcrDiagnosticImageImportDayReconciliation(
    val date: String,
    val expectedCents: Long,
    val parsedCents: Long,
    val differenceCents: Long,
    val parsedCount: Int
)

@Serializable
data class OcrDiagnosticBatchTrace(
    val runId: String,
    val mode: OcrDiagnosticMode,
    val startedAtMillis: Long,
    val completedAtMillis: Long,
    val traces: List<OcrDiagnosticTrace>,
    val imageImportSummary: OcrDiagnosticImageImportSummary? = null
)

@Serializable
data class OcrDiagnosticTrace(
    val runId: String,
    val sourceName: String,
    val sourceSha256: String,
    val sourceImageWidth: Int,
    val sourceImageHeight: Int,
    val mode: OcrDiagnosticMode,
    val startedAtMillis: Long,
    val completedAtMillis: Long,
    val candidates: List<OcrDiagnosticCandidateTrace>,
    val parse: OcrDiagnosticParseTrace,
    val imageImportSummary: OcrDiagnosticImageImportSummary? = null,
    val imageImportDayReconciliations: List<OcrDiagnosticImageImportDayReconciliation> = emptyList(),
    @Transient val imageImportReport: ImportReport? = null,
    val failure: OcrDiagnosticFailure? = null
)
