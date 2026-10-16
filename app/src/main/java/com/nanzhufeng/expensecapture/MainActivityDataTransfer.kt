package com.nanzhufeng.expensecapture

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.nanzhufeng.expensecapture.data.db.EvidenceAssetSource
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.db.ScreenshotEvidenceEntity
import com.nanzhufeng.expensecapture.data.evidence.EvidenceInput
import com.nanzhufeng.expensecapture.data.evidence.ManualImageBatchCommitter
import com.nanzhufeng.expensecapture.data.evidence.ManualImageCommitResult
import com.nanzhufeng.expensecapture.data.evidence.ManualImageEventCommitOutcome
import com.nanzhufeng.expensecapture.data.evidence.ManualImagePreparationResult
import com.nanzhufeng.expensecapture.data.evidence.PendingManualImageEvidence
import com.nanzhufeng.expensecapture.data.importexport.CsvImporter
import com.nanzhufeng.expensecapture.data.importexport.ImageImportAnalyzer
import com.nanzhufeng.expensecapture.data.importexport.ImageImportDiagnostic
import com.nanzhufeng.expensecapture.data.importexport.ImageCandidateDecisionDiagnostic
import com.nanzhufeng.expensecapture.data.importexport.ImageImportOutcome
import com.nanzhufeng.expensecapture.data.importexport.ImageImportOutcomeKind
import com.nanzhufeng.expensecapture.data.importexport.ImageImportReviewCandidate
import com.nanzhufeng.expensecapture.data.importexport.ImageLedgerExporter
import com.nanzhufeng.expensecapture.data.importexport.ReadableLedgerCsvExporter
import com.nanzhufeng.expensecapture.data.importexport.ImportReport
import com.nanzhufeng.expensecapture.data.importexport.UnmatchedRefundReportItem
import com.nanzhufeng.expensecapture.data.importexport.XlsxExporter
import com.nanzhufeng.expensecapture.data.importexport.XlsxImporter
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotAnalysisSummaryCodec
import com.nanzhufeng.expensecapture.data.screenshot.toOcrTextCandidate
import com.nanzhufeng.expensecapture.domain.ledger.mutation.AutomaticEventPolicy
import com.nanzhufeng.expensecapture.domain.ledger.mutation.ImportedExpenseDraft
import com.nanzhufeng.expensecapture.domain.ledger.mutation.LedgerMutationResult
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import com.nanzhufeng.expensecapture.data.repository.currentRuntimeCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs

/**
 * Activity 的文件数据适配器。
 *
 * Activity 只负责启动系统文件选择器和呈现结果；解析、批量提交与序列化集中在这里。
 */
internal class MainActivityDataTransfer(
    private val app: ExpenseCaptureApplication,
    private val contentResolver: ContentResolver,
    private val imageImportAnalyzer: ImageImportAnalyzer = ImageImportAnalyzer()
) {
    suspend fun importData(uri: Uri): ImportReport = withContext(Dispatchers.IO) {
        val sourceName = displayName(uri)
        val parseResult = if (isXlsx(uri)) {
            val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext ImportReport(0, 0)
            XlsxImporter.parseWithDiagnostics(bytes, sourceName)
        } else {
            val csv = contentResolver.openInputStream(uri)
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                .orEmpty()
            CsvImporter.parseWithDiagnostics(csv, sourceName)
        }
        val rows = parseResult.rows
        val mutationResults = app.ledgerMutations.importReviewedRows(rows)
        val unmatchedRefunds = rows.zip(mutationResults)
            .filter { (row, result) -> row.eventType == EventType.REFUND && result is LedgerMutationResult.Rejected }
            .map { (row, _) -> row.toUnmatchedRefundReportItem() }
        val changedCount = mutationResults.count { result ->
            result is LedgerMutationResult.Created || result is LedgerMutationResult.Updated
        }
        ImportReport(
            changedCount = changedCount,
            parsedCount = rows.size,
            unmatchedRefunds = unmatchedRefunds,
            tableRejectedRows = parseResult.rejectedRows
        )
    }

    suspend fun previewImageImports(
        uris: List<Uri>,
        startingIndex: Int = 1,
        onProgress: (current: Int, total: Int) -> Unit = { _, _ -> }
    ): ImageImportPreviewBatch {
        val results = uris.mapIndexed { index, uri ->
            onProgress(index + 1, uris.size)
            val imageIndex = startingIndex + index
            runCatching { previewImageImport(uri, imageIndex) }
                .getOrElse { error ->
                    ImportReport(
                        changedCount = 0,
                        parsedCount = 0,
                        message = "第 $imageIndex 张图片识别失败：${error.message.orEmpty()}",
                        imageDiagnostics = listOf(failedImageDiagnostic(imageIndex, "图片识别失败：${error.message.orEmpty()}")),
                        imageOutcomes = listOf(
                            ImageImportOutcome(
                                imageIndex,
                                ImageImportOutcomeKind.RETRYABLE_FAILURE,
                                reason = error.message.orEmpty()
                            )
                        )
                    ) to null
                }
        }
        return ImageImportPreviewBatch(
            report = ImportReport.combineImageReports(results.map { it.first }),
            pendingImages = results.mapNotNull { it.second }
        )
    }

    suspend fun commitImageImport(
        sourceReport: ImportReport,
        pendingImages: List<PendingManualImageEvidence>,
        finalizingReview: Boolean = false
    ): Pair<ImportReport, List<ManualImageCommitResult>> = withContext(Dispatchers.IO) {
        val events = sourceReport.pendingImageEvents
        val zone = ZoneId.systemDefault()
        val isValidatedDay: (ParsedExpenseEvent) -> Boolean = { event ->
            Instant.ofEpochMilli(event.timestamp).atZone(zone).toLocalDate().toString() in
                sourceReport.validatedImageDayKeys
        }
        val replacementEvents = events.filter(isValidatedDay)
        val standardEvents = events.filterNot(isValidatedDay)
        val replacementImages = pendingImages.map { pending ->
            pending.copy(events = pending.events.filter(isValidatedDay))
        }.filter { pending -> pending.events.isNotEmpty() }
        val standardImages = pendingImages.map { pending ->
            pending.copy(events = pending.events.filterNot(isValidatedDay))
        }.filter { pending -> pending.events.isNotEmpty() }
        val committer = ManualImageBatchCommitter { event ->
            when (val result = app.ledgerMutations.recordAutomaticEvent(
                event = event,
                policy = AutomaticEventPolicy.STANDARD_WINDOW
            )) {
                is LedgerMutationResult.Created,
                is LedgerMutationResult.Updated -> ManualImageEventCommitOutcome.Imported
                is LedgerMutationResult.Duplicate -> ManualImageEventCommitOutcome.Duplicate
                is LedgerMutationResult.Rejected -> ManualImageEventCommitOutcome.Rejected(result.reason)
                else -> ManualImageEventCommitOutcome.Rejected("图片流水写入返回了不支持的结果：$result")
            }
        }
        val replacement = if (sourceReport.canReplaceExistingImageDays) {
            committer.commitReplacement(replacementImages, replacementEvents) { reviewedEvents ->
                app.ledgerMutations.replaceReviewedImageDays(
                    events = reviewedEvents,
                    dayKeys = sourceReport.validatedImageDayKeys
                )
            }
        } else {
            null
        }
        val standardResults = committer.commit(
            if (replacement == null) pendingImages.filter { it.events.isNotEmpty() } else standardImages,
            if (replacement == null) events else standardEvents
        )
        val imageResults = mergeManualImageCommitResults(
            replacement?.imageResults.orEmpty(),
            standardResults
        )
        val changedCount = imageResults.sumOf(ManualImageCommitResult::writtenCount)
        val removedCount = replacement?.replacementResult?.removedCount ?: 0
        val duplicateCount = imageResults.sumOf(ManualImageCommitResult::duplicateCount)
        val rejectedOutcomes = imageResults.flatMap { result ->
            result.rejectionReasons.map { reason ->
                ImageImportOutcome(
                    imageIndex = result.imageIndex,
                    kind = ImageImportOutcomeKind.REQUIRES_REVIEW,
                    reason = reason,
                    evidenceId = result.evidence.id
                )
            }
        }
        val finalOutcomes = sourceReport.imageOutcomes
            .filterNot {
                it.kind == ImageImportOutcomeKind.READY_TO_IMPORT ||
                    (finalizingReview && it.kind in setOf(
                        ImageImportOutcomeKind.REQUIRES_REVIEW,
                        ImageImportOutcomeKind.RETRYABLE_FAILURE
                    ))
            } +
            imageResults.flatMap { result ->
                buildList {
                    if (result.writtenCount > 0) add(
                        ImageImportOutcome(
                            result.imageIndex,
                            ImageImportOutcomeKind.IMPORTED,
                            result.writtenCount,
                            evidenceId = result.evidence.id
                        )
                    )
                    if (result.duplicateCount > 0) add(
                        ImageImportOutcome(
                            result.imageIndex,
                            ImageImportOutcomeKind.DUPLICATE,
                            result.duplicateCount,
                            evidenceId = result.evidence.id
                        )
                    )
                }
            } + rejectedOutcomes
        val reviewedDiagnostics = if (finalizingReview) {
            sourceReport.imageDiagnostics.markReviewDecisionsResolved()
        } else {
            sourceReport.imageDiagnostics
        }
        val diagnostics = reviewedDiagnostics.addRejectedWriteDiagnostics(imageResults)
        val finalReport = sourceReport.copy(
            changedCount = sourceReport.changedCount + changedCount,
            parsedCount = sourceReport.parsedCount,
            failedCount = sourceReport.imageRetryableFailureCount,
            message = buildString {
                if (replacement == null) {
                    append("图片处理完成：已入账 $changedCount 条，重复 $duplicateCount 条")
                } else {
                    append("图片对账修复完成：写入 $changedCount 条，移除旧图片误差 $removedCount 条")
                    val preserved = replacement.replacementResult.preservedCorrectedCount
                    if (preserved > 0) append("，保留人工修正 $preserved 条")
                }
                val reviewCount = finalOutcomes.filter { it.kind == ImageImportOutcomeKind.REQUIRES_REVIEW }.sumOf { it.count }
                val failureCount = finalOutcomes.filter { it.kind == ImageImportOutcomeKind.RETRYABLE_FAILURE }.sumOf { it.count }
                val ignoredCount = finalOutcomes.filter { it.kind == ImageImportOutcomeKind.IGNORED }.sumOf { it.count }
                append("，待复核 $reviewCount 项，识别失败 $failureCount 张，已忽略 $ignoredCount 张")
            },
            imageDiagnostics = diagnostics,
            pendingImageEvents = emptyList(),
            imageReviewEntries = emptyList(),
            imageReconciliationBlockingReason = "",
            validatedImageMonthKeys = emptySet(),
            validatedImageDayKeys = emptySet(),
            imageOutcomes = finalOutcomes
        )
        finalReport to imageResults
    }

    suspend fun reanalyzeStoredImageImport(sourceReport: ImportReport): ImageImportPreviewBatch =
        withContext(Dispatchers.IO) {
            val indexedEvidence = sourceReport.imageOutcomes
                .mapNotNull { outcome -> outcome.evidenceId?.let { outcome.imageIndex to it } }
                .distinctBy(Pair<Int, Long>::first)
                .sortedBy(Pair<Int, Long>::first)
            require(indexedEvidence.isNotEmpty()) { "当前复核任务没有可重新分析的原图证据" }
            val replayInputs = indexedEvidence.map { (imageIndex, evidenceId) ->
                val evidence = app.database.screenshotEvidenceDao().findById(evidenceId)
                    ?: error("找不到第 $imageIndex 张图片的证据")
                val summary = ScreenshotAnalysisSummaryCodec.decode(evidence.analysisSummary)
                    ?: error("第 $imageIndex 张图片没有可重放的识别证据")
                Triple(imageIndex, evidence, summary.ocrCandidates.map { it.toOcrTextCandidate() })
            }
            val semaphore = Semaphore(2)
            val results = coroutineScope {
                replayInputs.map { (imageIndex, evidence, candidates) ->
                    async(Dispatchers.Default) {
                        semaphore.withPermit {
                            val analyzedReport = analyzeImageWithModel(imageIndex, evidence, candidates)
                            val report = analyzedReport.copy(
                                imageOutcomes = analyzedReport.imageOutcomes.map { outcome ->
                                    outcome.copy(evidenceId = evidence.id)
                                }
                            )
                            report to PendingManualImageEvidence(imageIndex, evidence, report.pendingImageEvents)
                        }
                    }
                }.awaitAll()
            }
            ImageImportPreviewBatch(
                report = ImportReport.combineImageReports(results.map(Pair<ImportReport, PendingManualImageEvidence>::first)),
                pendingImages = results.map(Pair<ImportReport, PendingManualImageEvidence>::second)
            )
        }

    suspend fun exportCsv(
        uri: Uri,
        rows: List<ExpenseEntity>,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ) = withContext(Dispatchers.IO) {
        val output = contentResolver.openOutputStream(uri) ?: error("无法写入所选位置")
        output.bufferedWriter(Charsets.UTF_8).use { writer ->
            ReadableLedgerCsvExporter.write(writer, rows, onProgress = onProgress)
        }
    }

    suspend fun exportXlsx(
        uri: Uri,
        rows: List<ExpenseEntity>,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ) = withContext(Dispatchers.IO) {
        val output = contentResolver.openOutputStream(uri) ?: error("无法写入所选位置")
        // XlsxExporter 会完成 ZIP 中央目录并关闭底层流；这里不得再次 close，
        // 部分文档提供方的重复 close 会长期阻塞，导致界面停在 100% 而没有完成提示。
        XlsxExporter.write(output, rows, onProgress)
    }

    suspend fun exportImage(uri: Uri, rows: List<ExpenseEntity>) = withContext(Dispatchers.IO) {
        val output = contentResolver.openOutputStream(uri) ?: error("无法写入所选位置")
        output.use { ImageLedgerExporter.writePng(it, rows) }
    }

    suspend fun exportImageBundle(
        uri: Uri,
        rows: List<ExpenseEntity>,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ) = withContext(Dispatchers.IO) {
        val output = contentResolver.openOutputStream(uri) ?: error("无法写入所选位置")
        // writeZip owns the ZIP stream and closes its document-provider output exactly once.
        ImageLedgerExporter.writeZip(output, rows, onProgress = onProgress)
    }

    private suspend fun analyzeImageWithModel(
        index: Int,
        evidence: ScreenshotEvidenceEntity,
        candidates: List<com.nanzhufeng.expensecapture.data.importexport.OcrTextCandidate>
    ): ImportReport {
        val asset = evidence.assetId?.let { app.database.evidenceAssetDao().findById(it) }
        val result = app.screenshotAiEnrichment.enrichScreenshot(
            captureKey = "manual-image:${evidence.id}", assetId = evidence.assetId, candidates = candidates,
            openImage = asset?.let { stored -> { app.privateEvidenceStore.open(stored) } }
        )
        return imageImportAnalyzer.analyzeCandidates(index, result.candidates, result.modelCandidate,
            modelRequired = true, modelFailureReason = result.failureReason, categoryCatalog = app.categoryRepository.currentRuntimeCatalog()).report
    }

    private suspend fun previewImageImport(
        uri: Uri,
        index: Int
    ): Pair<ImportReport, PendingManualImageEvidence?> {
        var initialEvidence: ScreenshotEvidenceEntity? = null
        val capturedAt = System.currentTimeMillis()
        val preparation = app.imageEvidenceIngestion.prepareManual(
            input = EvidenceInput(
                open = { contentResolver.openInputStream(uri) ?: error("无法读取第 $index 张图片") },
                mimeType = contentResolver.getType(uri) ?: "image/png",
                source = EvidenceAssetSource.MANUAL_IMPORT,
                capturedAt = capturedAt
            ),
            beginEvidence = { asset ->
                app.screenshotEvidenceCoordinator.beginManualEvidence(
                    assetId = asset.assetId,
                    capturedAt = capturedAt
                ).also { initialEvidence = it }.id
            },
            buildPreview = { _, _, ocrCandidates ->
                val report = analyzeImageWithModel(index, checkNotNull(initialEvidence), ocrCandidates)
                val updatedEvidence = app.screenshotEvidenceCoordinator.updateManualRecognition(
                    evidence = checkNotNull(initialEvidence),
                    recognizedCandidates = ocrCandidates
                )
                report to PendingManualImageEvidence(index, updatedEvidence, report.pendingImageEvents)
            }
        )
        return when (preparation) {
            is ManualImagePreparationResult.CopyFailed -> ImportReport(
                changedCount = 0,
                parsedCount = 0,
                message = "第 $index 张图片私有复制失败：${preparation.reason}",
                imageDiagnostics = listOf(failedImageDiagnostic(index, "私有复制失败：${preparation.reason}")),
                imageOutcomes = listOf(
                    ImageImportOutcome(index, ImageImportOutcomeKind.RETRYABLE_FAILURE, reason = preparation.reason)
                )
            ) to null
            is ManualImagePreparationResult.RecognitionFailed -> {
                val evidence = app.screenshotEvidenceCoordinator.updateManualRecognition(
                    evidence = checkNotNull(initialEvidence),
                    recognizedCandidates = emptyList(),
                    failureReason = preparation.reason
                )
                ImportReport(
                    changedCount = 0,
                    parsedCount = 0,
                    message = "第 $index 张图片识别失败：${preparation.reason}",
                    imageDiagnostics = listOf(failedImageDiagnostic(index, "图片识别失败：${preparation.reason}")),
                    imageOutcomes = listOf(
                        ImageImportOutcome(
                            index,
                            ImageImportOutcomeKind.RETRYABLE_FAILURE,
                            reason = preparation.reason,
                            evidenceId = evidence.id
                        )
                    )
                ) to PendingManualImageEvidence(index, evidence, emptyList())
            }
            is ManualImagePreparationResult.Ready -> {
                val (report, pending) = preparation.preview
                report.copy(
                    imageOutcomes = report.imageOutcomes.map { outcome ->
                        outcome.copy(evidenceId = pending?.evidence?.id ?: preparation.evidenceId)
                    }
                ) to pending
            }
        }
    }

    suspend fun restorePendingImageEvidence(report: ImportReport): List<PendingManualImageEvidence> =
        withContext(Dispatchers.IO) {
            report.imageOutcomes
                .filter {
                    report.canReplaceExistingImageDays ||
                        it.kind in setOf(ImageImportOutcomeKind.REQUIRES_REVIEW, ImageImportOutcomeKind.RETRYABLE_FAILURE)
                }
                .distinctBy(ImageImportOutcome::imageIndex)
                .mapNotNull { outcome ->
                    val evidenceId = outcome.evidenceId ?: return@mapNotNull null
                    app.database.screenshotEvidenceDao().findById(evidenceId)?.let { evidence ->
                        PendingManualImageEvidence(outcome.imageIndex, evidence, emptyList())
                    }
                }
        }

    suspend fun originalImageViewIntent(evidenceId: Long): Intent = withContext(Dispatchers.IO) {
        val evidence = app.database.screenshotEvidenceDao().findById(evidenceId)
            ?: error("找不到图片证据 $evidenceId")
        val assetId = evidence.assetId ?: error("该图片没有可用的私有原图")
        val asset = app.database.evidenceAssetDao().findById(assetId)
            ?: error("找不到图片原图索引")
        val file = app.privateEvidenceStore.fileForExternalRead(asset)
        val uri = FileProvider.getUriForFile(
            app,
            "${app.packageName}.evidence-file-provider",
            file
        )
        Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, asset.mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun failedImageDiagnostic(index: Int, message: String) = ImageImportDiagnostic(
        index = index,
        candidateCount = 0,
        recognizedLineCount = 0,
        parsedCount = 0,
        message = message,
        recognizedTextPreview = "",
        parsedPreview = "",
        candidateDecisions = listOf(
            ImageCandidateDecisionDiagnostic(
                groupId = "image:$index:recognition-failure",
                status = "UNRESOLVED",
                candidateCount = 0,
                reason = message
            )
        )
    )

    private fun List<ImageImportDiagnostic>.addRejectedWriteDiagnostics(
        results: List<ManualImageCommitResult>
    ): List<ImageImportDiagnostic> = map { diagnostic ->
        val result = results.firstOrNull { it.imageIndex == diagnostic.index } ?: return@map diagnostic
        if (result.rejectedEvents.isEmpty()) return@map diagnostic
        val extra = result.rejectedEvents.mapIndexed { index, event ->
            ImageCandidateDecisionDiagnostic(
                groupId = "image:${diagnostic.index}:write-rejected:$index",
                status = "UNRESOLVED",
                candidateCount = 1,
                reason = result.rejectionReasons.getOrElse(index) { "账本写入拒绝" },
                candidates = listOf(
                    ImageImportReviewCandidate(
                        id = "image:${diagnostic.index}:write-rejected:$index:candidate",
                        event = event,
                        sourceSummary = "统一账本写入拒绝，需人工核对",
                        imageIndex = diagnostic.index
                    )
                )
            )
        }
        diagnostic.copy(candidateDecisions = diagnostic.candidateDecisions + extra)
    }

    private fun List<ImageImportDiagnostic>.markReviewDecisionsResolved(): List<ImageImportDiagnostic> =
        map { diagnostic ->
            diagnostic.copy(
                candidateDecisions = diagnostic.candidateDecisions.map { decision ->
                    if (decision.status == "UNRESOLVED") {
                        decision.copy(
                            status = "RESOLVED",
                            reason = "${decision.reason}；已完成原图复核与逐日对账"
                        )
                    } else {
                        decision
                    }
                }
            )
        }

    private fun ImportedExpenseDraft.toUnmatchedRefundReportItem() = UnmatchedRefundReportItem(
        timestamp = timestamp,
        merchant = merchant.ifBlank { "未命名退款" },
        amount = abs(amount),
        category = l1Category.label,
        note = rawText
    )

    private fun isXlsx(uri: Uri): Boolean {
        val type = contentResolver.getType(uri).orEmpty()
        val path = uri.lastPathSegment.orEmpty().lowercase()
        return type == "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" ||
            path.endsWith(".xlsx") || path.contains(".xlsx")
    }

    private fun displayName(uri: Uri): String {
        val queriedName = contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            val nameColumn = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (nameColumn >= 0 && cursor.moveToFirst()) cursor.getString(nameColumn) else null
        }
        return queriedName?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: "表格导入"
    }
}

private fun mergeManualImageCommitResults(
    first: List<ManualImageCommitResult>,
    second: List<ManualImageCommitResult>
): List<ManualImageCommitResult> = (first + second)
    .groupBy(ManualImageCommitResult::imageIndex)
    .toSortedMap()
    .map { (_, results) ->
        val base = results.first()
        base.copy(
            writtenCount = results.sumOf(ManualImageCommitResult::writtenCount),
            duplicateCount = results.sumOf(ManualImageCommitResult::duplicateCount),
            rejectedEvents = results.flatMap(ManualImageCommitResult::rejectedEvents),
            rejectionReasons = results.flatMap(ManualImageCommitResult::rejectionReasons)
        )
    }

internal data class ImageImportPreviewBatch(
    val report: ImportReport,
    val pendingImages: List<PendingManualImageEvidence>
)
