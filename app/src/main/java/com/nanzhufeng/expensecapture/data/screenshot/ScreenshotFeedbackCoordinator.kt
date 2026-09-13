package com.nanzhufeng.expensecapture.data.screenshot

import com.nanzhufeng.expensecapture.data.importexport.OcrTextCandidate
import java.io.InputStream
import java.time.DateTimeException
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

internal enum class ScreenshotFeedbackSource {
    FILE_COMPLETED,
    MEDIA_INSERTED
}

internal enum class ScreenshotFeedbackOutcome {
    PROBING,
    PROMPTED,
    SILENT_IRRELEVANT,
    SILENT_TIMEOUT,
    PRESENTATION_FAILED,
    FINAL
}

/**
 * 允许来源的截图必须由模型最终判断是否交易。
 *
 * 快速 OCR 只负责争取“处理中”提示的时机，不能否决完整 OCR 或模型调用；
 * 否则商户、金额或订单字段漏识别时会在模型之前把真实账单吞掉。
 */
internal object ScreenshotCaptureAdmissionPolicy {
    fun shouldMarkSeenForSource(admission: ScreenshotSourceAdmission): Boolean =
        admission == ScreenshotSourceAdmission.REJECT

    fun mayRunFullPipeline(outcome: ScreenshotFeedbackOutcome): Boolean = when (outcome) {
        ScreenshotFeedbackOutcome.PROBING,
        ScreenshotFeedbackOutcome.PROMPTED,
        ScreenshotFeedbackOutcome.SILENT_IRRELEVANT,
        ScreenshotFeedbackOutcome.SILENT_TIMEOUT,
        ScreenshotFeedbackOutcome.PRESENTATION_FAILED,
        ScreenshotFeedbackOutcome.FINAL -> true
    }
}

internal data class ScreenshotFeedbackSignal(
    val captureKey: String,
    val source: ScreenshotFeedbackSource,
    val capturedAtMillis: Long?,
    val signalAtMillis: Long,
    val open: () -> InputStream,
    val latencyTrace: ScreenshotCaptureLatencyTrace? = null
)

internal enum class ScreenshotCaptureClockSource {
    MEDIA_DATE_TAKEN,
    FILE_NAME,
    SIGNAL_UNKNOWN
}

internal data class ResolvedScreenshotCaptureClock(
    val capturedAtMillis: Long,
    val source: ScreenshotCaptureClockSource
)

internal object ScreenshotCaptureClock {
    private val oppoScreenshotName = Regex(
        "^Screenshot_(\\d{4})-(\\d{2})-(\\d{2})-(\\d{2})-(\\d{2})-(\\d{2})-(\\d{2})(?:\\D|$)",
        RegexOption.IGNORE_CASE
    )

    fun resolve(
        mediaDateTakenMillis: Long?,
        displayName: String?,
        signalAtMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): ResolvedScreenshotCaptureClock {
        val fileTime = displayName?.let { parseOppoScreenshotTime(it, zoneId) }
        if (
            fileTime != null &&
            fileTime > 0L &&
            fileTime <= signalAtMillis + MEDIA_CLOCK_FUTURE_TOLERANCE_MILLIS
        ) {
            return ResolvedScreenshotCaptureClock(
                capturedAtMillis = fileTime,
                source = ScreenshotCaptureClockSource.FILE_NAME
            )
        }

        if (
            mediaDateTakenMillis != null &&
            mediaDateTakenMillis > 0L &&
            mediaDateTakenMillis <= signalAtMillis + MEDIA_CLOCK_FUTURE_TOLERANCE_MILLIS
        ) {
            return ResolvedScreenshotCaptureClock(
                capturedAtMillis = mediaDateTakenMillis,
                source = ScreenshotCaptureClockSource.MEDIA_DATE_TAKEN
            )
        }

        return ResolvedScreenshotCaptureClock(
            capturedAtMillis = signalAtMillis,
            source = ScreenshotCaptureClockSource.SIGNAL_UNKNOWN
        )
    }

    private fun parseOppoScreenshotTime(displayName: String, zoneId: ZoneId): Long? {
        val normalizedName = ScreenshotCaptureKey.fromDisplayName(displayName)
        val match = oppoScreenshotName.find(normalizedName) ?: return null
        return try {
            val groups = match.groupValues
            LocalDateTime.of(
                groups[1].toInt(),
                groups[2].toInt(),
                groups[3].toInt(),
                groups[4].toInt(),
                groups[5].toInt(),
                groups[6].toInt(),
                groups[7].toInt() * 10_000_000
            ).atZone(zoneId).toInstant().toEpochMilli()
        } catch (_: DateTimeException) {
            null
        } catch (_: NumberFormatException) {
            null
        }
    }

    private const val MEDIA_CLOCK_FUTURE_TOLERANCE_MILLIS = 2_000L
}

/**
 * 截图反馈的唯一状态机：合并文件与媒体库信号，并保证完整 OCR 不与快速预判争抢资源。
 */
internal class ScreenshotFeedbackCoordinator(
    private val probe: suspend (ScreenshotFeedbackSignal) -> List<OcrTextCandidate>,
    private val isLikelyTransaction: (List<OcrTextCandidate>) -> Boolean,
    private val showProcessing: suspend (ScreenshotFeedbackSignal, Long, Long) -> Boolean,
    private val onProbeFailure: (ScreenshotFeedbackSignal, Exception) -> Unit = { _, _ -> },
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val sourceAllowed: (ScreenshotFeedbackSignal) -> Boolean = { true }
) {
    private data class Entry(
        val source: ScreenshotFeedbackSource,
        val completion: CompletableDeferred<ScreenshotFeedbackOutcome> = CompletableDeferred(),
        var outcome: ScreenshotFeedbackOutcome = ScreenshotFeedbackOutcome.PROBING,
        var finalized: Boolean = false
    )

    private val stateLock = Any()
    private val entries = LinkedHashMap<String, Entry>()

    suspend fun submit(signal: ScreenshotFeedbackSignal): ScreenshotFeedbackOutcome {
        // Application scope precedes opening the image, OCR, prompts and reuse of earlier signals.
        if (!sourceAllowed(signal)) return ScreenshotFeedbackOutcome.SILENT_IRRELEVANT
        val (entry, ownsProbe) = synchronized(stateLock) {
            entries[signal.captureKey]?.let { existing ->
                if (existing.canRetryWith(signal.source)) {
                    Entry(source = signal.source).also { replacement ->
                        entries[signal.captureKey] = replacement
                    } to true
                } else {
                    existing to false
                }
            } ?: Entry(source = signal.source).also { created ->
                entries[signal.captureKey] = created
                trimEntriesLocked()
            }.let { created -> created to true }
        }

        if (!ownsProbe) {
            val outcome = entry.completion.await()
            // 文件写入信号可能先于 MediaStore 正式发布，第一次 OCR 若读到过渡帧，
            // 后到的完整媒体行必须拥有一次重新预判机会，不能永久复用静默结果。
            return if (signal.source == ScreenshotFeedbackSource.MEDIA_INSERTED) {
                val shouldRetry = synchronized(stateLock) {
                    entries[signal.captureKey] === entry && entry.canRetryWith(signal.source)
                }
                if (shouldRetry) submit(signal) else outcome
            } else {
                outcome
            }
        }

        val outcome = try {
            runProbe(signal, entry)
        } catch (cancelled: CancellationException) {
            entry.completion.complete(ScreenshotFeedbackOutcome.SILENT_TIMEOUT)
            throw cancelled
        } catch (error: Exception) {
            runCatching { onProbeFailure(signal, error) }
            ScreenshotFeedbackOutcome.SILENT_TIMEOUT
        }

        synchronized(stateLock) {
            entry.outcome = outcome
        }
        return if (entry.completion.complete(outcome)) {
            outcome
        } else {
            entry.completion.await()
        }
    }

    suspend fun awaitBeforeFullOcr(captureKey: String): ScreenshotFeedbackOutcome? {
        val completion = synchronized(stateLock) { entries[captureKey]?.completion }
        return completion?.await()
    }

    fun finish(captureKey: String) {
        val entry = synchronized(stateLock) {
            entries[captureKey]?.also { it.finalized = true }
        }
        entry?.completion?.complete(ScreenshotFeedbackOutcome.FINAL)
    }

    fun clear() {
        val pending = synchronized(stateLock) {
            entries.values.toList().also { entries.clear() }
        }
        pending.forEach { entry ->
            entry.completion.complete(ScreenshotFeedbackOutcome.SILENT_TIMEOUT)
        }
    }

    private suspend fun runProbe(
        signal: ScreenshotFeedbackSignal,
        entry: Entry
    ): ScreenshotFeedbackOutcome {
        signal.latencyTrace?.mark(ScreenshotCaptureLatencyStage.PREFLIGHT_QUEUED)
        val capturedAt = signal.capturedAtMillis ?: signal.signalAtMillis
        val window = ScreenshotProcessingFeedbackWindow(
            capturedAtMillis = capturedAt,
            signalAtMillis = signal.signalAtMillis
        )
        val budgetMillis = minOf(
            window.remainingProbeMillis(nowMillis()),
            ScreenshotCaptureLatencyPolicy.MAX_PREFLIGHT_OCR_MILLIS
        )
        if (budgetMillis <= 0L) return ScreenshotFeedbackOutcome.SILENT_TIMEOUT

        val candidates = withTimeoutOrNull(budgetMillis) {
            val firstRead = probe(signal)
            if (firstRead.isNotEmpty()) {
                firstRead
            } else {
                delay(EMPTY_READ_RETRY_DELAY_MILLIS)
                probe(signal)
            }
        }
        signal.latencyTrace?.mark(ScreenshotCaptureLatencyStage.PREFLIGHT_COMPLETED)
        if (candidates == null) return ScreenshotFeedbackOutcome.SILENT_TIMEOUT
        if (isFinalized(entry)) return ScreenshotFeedbackOutcome.FINAL
        if (!isLikelyTransaction(candidates)) {
            return ScreenshotFeedbackOutcome.SILENT_IRRELEVANT
        }

        val presentationAt = window.reserveProcessingPresentationAtIfEligible(
            nowMillis = nowMillis(),
            isLikelyTransaction = true
        ) ?: return ScreenshotFeedbackOutcome.SILENT_TIMEOUT
        signal.latencyTrace?.mark(ScreenshotCaptureLatencyStage.PROMPT_ELIGIBLE)
        if (isFinalized(entry)) return ScreenshotFeedbackOutcome.FINAL

        val mountBudgetMillis = window.remainingProbeMillis(nowMillis())
        if (mountBudgetMillis <= 0L) return ScreenshotFeedbackOutcome.PRESENTATION_FAILED
        val attached = withTimeoutOrNull(mountBudgetMillis) {
            showProcessing(signal, presentationAt, window.deadlineMillis)
        } ?: false
        return if (attached) {
            ScreenshotFeedbackOutcome.PROMPTED
        } else {
            ScreenshotFeedbackOutcome.PRESENTATION_FAILED
        }
    }

    private fun isFinalized(entry: Entry): Boolean = synchronized(stateLock) {
        entry.finalized
    }

    private fun Entry.canRetryWith(nextSource: ScreenshotFeedbackSource): Boolean =
        !finalized &&
            source == ScreenshotFeedbackSource.FILE_COMPLETED &&
            nextSource == ScreenshotFeedbackSource.MEDIA_INSERTED &&
            completion.isCompleted &&
            outcome in retryableFileOutcomes

    private fun trimEntriesLocked() {
        while (entries.size > MAX_TRACKED_SCREENSHOTS) {
            val iterator = entries.entries.iterator()
            if (!iterator.hasNext()) return
            val evicted = iterator.next().value
            iterator.remove()
            evicted.completion.complete(ScreenshotFeedbackOutcome.SILENT_TIMEOUT)
        }
    }

    private companion object {
        const val MAX_TRACKED_SCREENSHOTS = 64
        const val EMPTY_READ_RETRY_DELAY_MILLIS = 80L
        val retryableFileOutcomes = setOf(
            ScreenshotFeedbackOutcome.SILENT_IRRELEVANT,
            ScreenshotFeedbackOutcome.SILENT_TIMEOUT,
            ScreenshotFeedbackOutcome.PRESENTATION_FAILED
        )
    }
}
