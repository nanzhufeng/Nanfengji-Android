package com.nanzhufeng.expensecapture.debug.diagnostic

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import com.nanzhufeng.expensecapture.data.diagnostic.OcrDiagnosticMode
import com.nanzhufeng.expensecapture.data.diagnostic.OcrDiagnosticTrace
import com.nanzhufeng.expensecapture.data.diagnostic.OcrDiagnosticTraceFactory
import com.nanzhufeng.expensecapture.data.importexport.ImageTextRecognizer
import com.nanzhufeng.expensecapture.data.importexport.ImageImportAnalyzer
import com.nanzhufeng.expensecapture.data.importexport.OcrTextCandidate
import com.nanzhufeng.expensecapture.data.parser.ImageTextExpenseParser
import com.nanzhufeng.expensecapture.data.parser.ImageTextParseResult
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotEvidenceCoordinator
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotMediaCandidate
import java.io.FileNotFoundException
import java.io.InputStream
import java.security.MessageDigest
import java.util.UUID
import kotlinx.coroutines.CancellationException

/**
 * Debug-only replay runner. It uses the production recognizer and parser, but transaction
 * decisions write exclusively to [DryRunScreenshotCapturePersistence].
 */
class OcrDiagnosticRunner(
    private val context: Context,
    private val nowMillis: () -> Long = System::currentTimeMillis
) {
    suspend fun run(
        uri: Uri,
        sourceName: String,
        mode: OcrDiagnosticMode
    ): OcrDiagnosticTrace {
        val runId = UUID.randomUUID().toString()
        val startedAtMillis = nowMillis()
        var sourceSha256 = ""
        var sourceImageWidth = 0
        var sourceImageHeight = 0
        var candidates: List<OcrTextCandidate> = emptyList()
        var parseResult = ImageTextParseResult(null, "", "")
        var stage = "BOUNDS"

        try {
            val bounds = readBitmapBounds(uri)
            sourceImageWidth = bounds.first
            sourceImageHeight = bounds.second

            stage = "HASH"
            sourceSha256 = sha256(uri)

            stage = "OCR"
            candidates = ImageTextRecognizer.recognizeOcrCandidatesFromUri(
                context = context,
                uri = uri,
                fastScreenshotMode = mode == OcrDiagnosticMode.TRANSACTION_SCREENSHOT
            )

            stage = "PARSE"
            val imageImportTrace = if (mode == OcrDiagnosticMode.IMAGE_IMPORT) {
                ImageImportAnalyzer(importedAt = { startedAtMillis })
                    .analyzeCandidates(index = 1, candidates = candidates)
            } else {
                null
            }
            parseResult = imageImportTrace?.parseResult
                ?: ImageTextExpenseParser.parseRecognizedOcrCandidates(
                    candidates = candidates,
                    importedAt = startedAtMillis
                )
            val replay = if (mode == OcrDiagnosticMode.TRANSACTION_SCREENSHOT) {
                replayTransaction(uri, sourceSha256, startedAtMillis, candidates)
            } else {
                null
            }
            return OcrDiagnosticTraceFactory.completed(
                runId = runId,
                sourceName = sourceName,
                sourceSha256 = sourceSha256,
                sourceImageWidth = sourceImageWidth,
                sourceImageHeight = sourceImageHeight,
                mode = mode,
                startedAtMillis = startedAtMillis,
                completedAtMillis = nowMillis().coerceAtLeast(startedAtMillis),
                candidates = candidates,
                parseResult = parseResult,
                imageImportReport = imageImportTrace?.report,
                imageImportDayReconciliations = imageImportTrace?.dayReconciliations.orEmpty(),
                screenshotDecision = replay?.decision,
                screenshotEvidence = replay?.persistence?.latestEvidence()
            )
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            return OcrDiagnosticTraceFactory.failed(
                runId = runId,
                sourceName = sourceName,
                sourceSha256 = sourceSha256,
                sourceImageWidth = sourceImageWidth,
                sourceImageHeight = sourceImageHeight,
                mode = mode,
                startedAtMillis = startedAtMillis,
                completedAtMillis = nowMillis().coerceAtLeast(startedAtMillis),
                stage = stage,
                reason = error.javaClass.simpleName,
                candidates = candidates,
                parseResult = parseResult
            )
        }
    }

    private suspend fun replayTransaction(
        uri: Uri,
        sha256: String,
        capturedAtMillis: Long,
        candidates: List<OcrTextCandidate>
    ): ReplayResult {
        val persistence = DryRunScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(persistence, nowMillis)
        val candidate = ScreenshotMediaCandidate(
            id = positiveMediaId(sha256),
            contentUri = uri.toString(),
            relativePath = "diagnostic-replay",
            createdAtMillis = capturedAtMillis
        )
        return ReplayResult(
            decision = coordinator.capture(candidate, candidates, assetId = sha256),
            persistence = persistence
        )
    }

    private fun readBitmapBounds(uri: Uri): Pair<Int, Int> = open(uri).use { input ->
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeStream(input, null, options)
        if (options.outWidth <= 0 || options.outHeight <= 0) {
            throw IllegalArgumentException("Unreadable bitmap bounds")
        }
        options.outWidth to options.outHeight
    }

    private fun sha256(uri: Uri): String = open(uri).use { input ->
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            digest.update(buffer, 0, read)
        }
        digest.digest().joinToString("") { byte -> "%02x".format(byte) }
    }

    private fun open(uri: Uri): InputStream =
        context.contentResolver.openInputStream(uri)
            ?: throw FileNotFoundException("Cannot open diagnostic image")

    private fun positiveMediaId(sha256: String): Long =
        sha256.take(MEDIA_ID_HEX_LENGTH).toLong(16).coerceAtLeast(1L)

    private data class ReplayResult(
        val decision: com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureDecision,
        val persistence: DryRunScreenshotCapturePersistence
    )

    private companion object {
        const val MEDIA_ID_HEX_LENGTH = 15
    }
}
