package com.nanzhufeng.expensecapture.data.capture

import com.nanzhufeng.expensecapture.data.ai.ScreenshotAiEnrichmentResult
import com.nanzhufeng.expensecapture.data.db.EvidenceAssetEntity
import com.nanzhufeng.expensecapture.data.db.EvidenceAssetSource
import com.nanzhufeng.expensecapture.data.db.ScreenshotEvidenceEntity
import com.nanzhufeng.expensecapture.data.evidence.*
import com.nanzhufeng.expensecapture.data.screenshot.*
import kotlinx.coroutines.*

interface OneShotCaptureOwner {
    val oneShotCaptureProcessor: OneShotCaptureProcessor
    fun presentOneShotReview(taskKey: String, issue: String? = null)
}

enum class CaptureProcessingStage { SAVING_EVIDENCE, RECOGNIZING, RECORDING }

/** Active input adapter. No album permissions, local OCR, source deletion or second ledger writer. */
class OneShotCaptureProcessor(
    private val store: ImageEvidenceStore,
    private val evidence: ScreenshotEvidenceCoordinator,
    private val enrich: suspend (EvidenceAssetEntity) -> ScreenshotAiEnrichmentResult,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val timeoutMillis: Long = 90_000,
    private val beforeCapture: suspend () -> Unit = {},
    private val onTiming: (String, Long) -> Unit = { _, _ -> }
) {
    suspend fun process(image: ByteArray, capturedAt: Long,
        onStage: suspend (CaptureProcessingStage) -> Unit = {}, canCommit: () -> Boolean): ScreenshotCaptureFeedback =
        withContext(dispatcher) {
            var mark = System.nanoTime()
            fun timed(stage: String) {
                val current = System.nanoTime()
                runCatching { onTiming(stage, (current - mark) / 1_000_000) }
                mark = current
            }
            beforeCapture()
            timed("recovery_wait")
            check(canCommit()) { "采集已取消" }
            var pending: ScreenshotEvidenceEntity? = null
            try {
                runCatching { onStage(CaptureProcessingStage.SAVING_EVIDENCE) }
                val asset = withContext(NonCancellable) {
                    val stored = when (val imported = store.importOriginal(EvidenceInput(
                    open = { image.inputStream() }, mimeType = "image/png",
                    source = EvidenceAssetSource.ONE_SHOT_WINDOW, capturedAt = capturedAt))) {
                    is EvidenceImportResult.Stored -> imported.asset
                    is EvidenceImportResult.Failed -> error("无法保存采集图像")
                }
                // Store the pending identity before model I/O; process death recovers it for review.
                    pending = evidence.beginWindowCapture(stored.assetId, capturedAt)
                    stored
                }
                timed("evidence_save")
                currentCoroutineContext().ensureActive()
                check(canCommit()) { "采集已取消" }
                runCatching { onStage(CaptureProcessingStage.RECOGNIZING) }
                val model = try {
                    withTimeout(timeoutMillis) { enrich(asset) }
                } catch (_: TimeoutCancellationException) {
                    ScreenshotAiEnrichmentResult(emptyList(), failureReason = "模型识别超时")
                } catch (cancelled: CancellationException) { throw cancelled
                } catch (_: Exception) {
                    ScreenshotAiEnrichmentResult(emptyList(), failureReason = "模型识别失败")
                }
                currentCoroutineContext().ensureActive()
                timed("recognition")
                runCatching { onStage(CaptureProcessingStage.RECORDING) }
                val result = evidence.finishWindowCapture(checkNotNull(pending), model.candidates,
                    model.modelCandidate, model.failureReason, canCommit)
                timed("reconcile_and_persist")
                if (result.decision == ScreenshotCaptureDecision.REQUIRES_REVIEW && result.reviewTaskKey == null) {
                    result.copy(reviewTaskKey = evidence.retainWindowReview(checkNotNull(pending).id, "识别不完整，原图已保留"))
                } else result
            } catch (cancelled: CancellationException) {
                pending?.let { retained -> withContext(NonCancellable) {
                    withTimeoutOrNull(5_000) { evidence.retainWindowReview(retained.id, "采集已中断，原图已保留") }
                } }
                throw cancelled
            } catch (failure: Exception) {
                val task = pending?.let { evidence.retainWindowReview(it.id, "采集未完成，原图已保留") }
                if (task != null) ScreenshotCaptureFeedback(ScreenshotCaptureDecision.REQUIRES_REVIEW, "人工核对", task)
                else throw failure
            }
        }
}
