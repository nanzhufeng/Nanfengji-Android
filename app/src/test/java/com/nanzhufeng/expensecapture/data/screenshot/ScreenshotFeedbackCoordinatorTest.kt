package com.nanzhufeng.expensecapture.data.screenshot

import com.nanzhufeng.expensecapture.data.importexport.OcrTextCandidate
import java.io.ByteArrayInputStream
import java.time.ZoneId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotFeedbackCoordinatorTest {
    @Test
    fun `excluded application never opens screenshot probes or prompts on either signal`() = runTest {
        var probes = 0
        var prompts = 0
        val coordinator = ScreenshotFeedbackCoordinator(
            probe = { probes++; meituanCandidates() }, isLikelyTransaction = { true },
            showProcessing = { _, _, _ -> prompts++; true }, nowMillis = { 1100L },
            sourceAllowed = { false }
        )
        for (source in ScreenshotFeedbackSource.entries) {
            val result = coordinator.submit(signal(source.name, source, 1000L, 1100L))
            assertEquals(ScreenshotFeedbackOutcome.SILENT_IRRELEVANT, result)
        }
        assertEquals(0, probes)
        assertEquals(0, prompts)
    }

    @Test
    fun `media item signal starts one probe without a file observer`() = runTest {
        val probes = mutableListOf<String>()
        val prompts = mutableListOf<String>()
        val coordinator = coordinator(
            probe = { signal ->
                probes += signal.captureKey
                meituanCandidates()
            },
            show = { signal, _, _ -> prompts += signal.captureKey; true }
        )

        val outcome = coordinator.submit(
            signal(
                key = "Screenshot_2026-07-14-16-31-14-08.jpg",
                source = ScreenshotFeedbackSource.MEDIA_INSERTED,
                capturedAt = 1_000L,
                signalAt = 1_120L
            )
        )

        assertEquals(ScreenshotFeedbackOutcome.PROMPTED, outcome)
        assertEquals(listOf("Screenshot_2026-07-14-16-31-14-08.jpg"), probes)
        assertEquals(listOf("Screenshot_2026-07-14-16-31-14-08.jpg"), prompts)
    }

    @Test
    fun `eligible transaction requests the prompt at the current time`() = runTest {
        val presentationTimes = mutableListOf<Long>()
        val coordinator = coordinator(
            now = { 1_300L },
            show = { _, presentationAt, _ ->
                presentationTimes += presentationAt
                true
            }
        )

        val outcome = coordinator.submit(
            signal("immediate.jpg", ScreenshotFeedbackSource.MEDIA_INSERTED, 1_000L, 1_100L)
        )

        assertEquals(ScreenshotFeedbackOutcome.PROMPTED, outcome)
        assertEquals(listOf(1_300L), presentationTimes)
    }

    @Test
    fun `file and media signals for the same display name probe only once`() = runTest {
        var probeCount = 0
        val coordinator = coordinator(
            probe = {
                probeCount += 1
                meituanCandidates()
            }
        )

        coordinator.submit(signal("same.jpg", ScreenshotFeedbackSource.FILE_COMPLETED, 1_000L, 1_020L))
        coordinator.submit(signal("same.jpg", ScreenshotFeedbackSource.MEDIA_INSERTED, 1_000L, 1_080L))

        assertEquals(1, probeCount)
    }

    @Test
    fun `published media retries a transient irrelevant file probe`() = runTest {
        var probeCount = 0
        val promptedSources = mutableListOf<ScreenshotFeedbackSource>()
        val coordinator = coordinator(
            probe = {
                probeCount += 1
                if (probeCount == 1) ordinaryCandidates() else meituanCandidates()
            },
            show = { signal, _, _ ->
                promptedSources += signal.source
                true
            }
        )

        assertEquals(
            ScreenshotFeedbackOutcome.SILENT_IRRELEVANT,
            coordinator.submit(
                signal("same.jpg", ScreenshotFeedbackSource.FILE_COMPLETED, 1_000L, 1_020L)
            )
        )
        assertEquals(
            ScreenshotFeedbackOutcome.PROMPTED,
            coordinator.submit(
                signal("same.jpg", ScreenshotFeedbackSource.MEDIA_INSERTED, 1_000L, 1_080L)
            )
        )

        assertEquals(2, probeCount)
        assertEquals(listOf(ScreenshotFeedbackSource.MEDIA_INSERTED), promptedSources)
    }

    @Test
    fun `probe at the hard deadline stays silent`() = runTest {
        val prompts = mutableListOf<String>()
        val coordinator = coordinator(
            now = { 6_000L },
            show = { signal, _, _ -> prompts += signal.captureKey; true }
        )

        val outcome = coordinator.submit(
            signal("late.jpg", ScreenshotFeedbackSource.MEDIA_INSERTED, 1_000L, 1_100L)
        )

        assertTrue(prompts.isEmpty())
        assertEquals(ScreenshotFeedbackOutcome.SILENT_TIMEOUT, outcome)
    }

    @Test
    fun `ordinary screenshot stays silent after a completed probe`() = runTest {
        val prompts = mutableListOf<String>()
        val coordinator = coordinator(
            probe = { ordinaryCandidates() },
            show = { signal, _, _ -> prompts += signal.captureKey; true }
        )

        val outcome = coordinator.submit(
            signal("ordinary.jpg", ScreenshotFeedbackSource.MEDIA_INSERTED, 1_000L, 1_080L)
        )

        assertEquals(ScreenshotFeedbackOutcome.SILENT_IRRELEVANT, outcome)
        assertTrue(prompts.isEmpty())
    }

    @Test
    fun `ordinary preflight stays silent but still reaches model for an allowed source`() {
        assertTrue(
            ScreenshotCaptureAdmissionPolicy.mayRunFullPipeline(
                ScreenshotFeedbackOutcome.SILENT_IRRELEVANT
            )
        )
        assertTrue(
            ScreenshotCaptureAdmissionPolicy.mayRunFullPipeline(
                ScreenshotFeedbackOutcome.SILENT_TIMEOUT
            )
        )
    }

    @Test
    fun `verified transaction continues when the overlay cannot attach`() {
        assertTrue(
            ScreenshotCaptureAdmissionPolicy.mayRunFullPipeline(
                ScreenshotFeedbackOutcome.PROMPTED
            )
        )
        assertTrue(
            ScreenshotCaptureAdmissionPolicy.mayRunFullPipeline(
                ScreenshotFeedbackOutcome.PRESENTATION_FAILED
            )
        )
    }

    @Test
    fun `empty first read is retried once before the screenshot is declared irrelevant`() = runTest {
        var probeCount = 0
        val coordinator = coordinator(
            probe = {
                probeCount += 1
                if (probeCount == 1) emptyList() else meituanCandidates()
            }
        )

        val outcome = coordinator.submit(
            signal("pending.jpg", ScreenshotFeedbackSource.FILE_COMPLETED, 1_000L, 1_050L)
        )

        assertEquals(2, probeCount)
        assertEquals(ScreenshotFeedbackOutcome.PROMPTED, outcome)
    }

    @Test
    fun `probe exception is reported and does not leave full OCR waiting`() = runTest {
        val failures = mutableListOf<String>()
        val coordinator = coordinator(
            probe = { error("media_not_ready") },
            onProbeFailure = { signal, error ->
                failures += "${signal.captureKey}:${error::class.java.simpleName}:${error.message}"
            }
        )

        val outcome = coordinator.submit(
            signal("broken.jpg", ScreenshotFeedbackSource.MEDIA_INSERTED, 1_000L, 1_050L)
        )
        assertEquals(ScreenshotFeedbackOutcome.SILENT_TIMEOUT, coordinator.awaitBeforeFullOcr("broken.jpg"))

        assertEquals(ScreenshotFeedbackOutcome.SILENT_TIMEOUT, outcome)
        assertEquals(listOf("broken.jpg:IllegalStateException:media_not_ready"), failures)
    }

    @Test
    fun `full OCR waits until the probe finishes`() = runTest {
        val probeGate = CompletableDeferred<Unit>()
        val events = mutableListOf<String>()
        val coordinator = coordinator(
            probe = {
                events += "probe-start"
                probeGate.await()
                events += "probe-finish"
                meituanCandidates()
            }
        )
        val submit = async {
            coordinator.submit(signal("wait.jpg", ScreenshotFeedbackSource.MEDIA_INSERTED, 1_000L, 1_050L))
        }
        val fullOcr = async {
            coordinator.awaitBeforeFullOcr("wait.jpg")
            events += "full-ocr-start"
            "full"
        }

        runCurrent()
        assertFalse(fullOcr.isCompleted)
        probeGate.complete(Unit)

        assertEquals(ScreenshotFeedbackOutcome.PROMPTED, submit.await())
        assertEquals("full", fullOcr.await())
        assertEquals(listOf("probe-start", "probe-finish", "full-ocr-start"), events)
    }

    @Test
    fun `full OCR waits until the processing prompt is actually attached`() = runTest {
        val promptAttached = CompletableDeferred<Unit>()
        val events = mutableListOf<String>()
        val coordinator = coordinator(
            show = { _, _, _ ->
                events += "prompt-attach-start"
                promptAttached.await()
                events += "prompt-attached"
                true
            }
        )
        val submit = async {
            coordinator.submit(
                signal("attach-wait.jpg", ScreenshotFeedbackSource.MEDIA_INSERTED, 1_000L, 1_050L)
            )
        }
        val fullOcr = async {
            coordinator.awaitBeforeFullOcr("attach-wait.jpg")
            events += "full-ocr-start"
        }

        runCurrent()
        assertEquals(listOf("prompt-attach-start"), events)
        assertFalse(submit.isCompleted)
        assertFalse(fullOcr.isCompleted)

        promptAttached.complete(Unit)

        assertEquals(ScreenshotFeedbackOutcome.PROMPTED, submit.await())
        fullOcr.await()
        assertEquals(
            listOf("prompt-attach-start", "prompt-attached", "full-ocr-start"),
            events
        )
    }

    @Test
    fun `failed prompt attachment is explicit and still releases full OCR`() = runTest {
        val coordinator = coordinator(show = { _, _, _ -> false })

        val outcome = coordinator.submit(
            signal("attach-failed.jpg", ScreenshotFeedbackSource.MEDIA_INSERTED, 1_000L, 1_050L)
        )
        coordinator.awaitBeforeFullOcr("attach-failed.jpg")

        assertEquals(ScreenshotFeedbackOutcome.PRESENTATION_FAILED, outcome)
    }

    @Test
    fun `stalled prompt attachment stops at the feedback deadline`() = runTest {
        val coordinator = coordinator(
            now = { testScheduler.currentTime },
            show = { _, _, _ -> awaitCancellation() }
        )
        val submit = async {
            coordinator.submit(
                signal("mount-timeout.jpg", ScreenshotFeedbackSource.MEDIA_INSERTED, 0L, 0L)
            )
        }

        runCurrent()
        assertFalse(submit.isCompleted)
        advanceTimeBy(5_000L)
        runCurrent()

        assertEquals(ScreenshotFeedbackOutcome.PRESENTATION_FAILED, submit.await())
    }

    @Test
    fun `full OCR proceeds only after the probe hard timeout`() = runTest {
        val events = mutableListOf<String>()
        val coordinator = coordinator(
            now = { testScheduler.currentTime },
            probe = {
                events += "probe-start"
                try {
                    awaitCancellation()
                } finally {
                    events += "probe-timeout"
                }
            }
        )
        val submit = async {
            coordinator.submit(
                signal("timeout.jpg", ScreenshotFeedbackSource.MEDIA_INSERTED, 0L, 0L)
            )
        }
        val fullOcr = async {
            coordinator.awaitBeforeFullOcr("timeout.jpg")
            events += "full-ocr-start"
        }

        runCurrent()
        assertEquals(listOf("probe-start"), events)
        assertFalse(fullOcr.isCompleted)
        advanceTimeBy(ScreenshotCaptureLatencyPolicy.MAX_PREFLIGHT_OCR_MILLIS)
        runCurrent()

        assertEquals(ScreenshotFeedbackOutcome.SILENT_TIMEOUT, submit.await())
        fullOcr.await()
        assertEquals(listOf("probe-start", "probe-timeout", "full-ocr-start"), events)
    }

    @Test
    fun `capture clock falls back to OPPO file name when media time is invalid`() {
        val resolved = ScreenshotCaptureClock.resolve(
            mediaDateTakenMillis = 1_784_017_877_180L,
            displayName = "Screenshot_2026-07-14-16-31-14-08_meituan.jpg",
            signalAtMillis = 1_784_017_874_180L,
            zoneId = ZoneId.of("Asia/Shanghai")
        )

        assertEquals(1_784_017_874_080L, resolved.capturedAtMillis)
        assertEquals(ScreenshotCaptureClockSource.FILE_NAME, resolved.source)
    }

    @Test
    fun `capture clock parses the screenshot time inside an OPPO pending name`() {
        val resolved = ScreenshotCaptureClock.resolve(
            mediaDateTakenMillis = null,
            displayName = ".pending-1784626552-Screenshot_2026-07-14-16-31-14-08_meituan.jpg",
            signalAtMillis = 1_784_017_874_180L,
            zoneId = ZoneId.of("Asia/Shanghai")
        )

        assertEquals(1_784_017_874_080L, resolved.capturedAtMillis)
        assertEquals(ScreenshotCaptureClockSource.FILE_NAME, resolved.source)
    }

    @Test
    fun `capture clock prefers OPPO file hundredths over MediaStore whole seconds`() {
        val resolved = ScreenshotCaptureClock.resolve(
            mediaDateTakenMillis = 1_784_017_874_000L,
            displayName = "Screenshot_2026-07-14-16-31-14-08_meituan.jpg",
            signalAtMillis = 1_784_017_874_180L,
            zoneId = ZoneId.of("Asia/Shanghai")
        )

        assertEquals(1_784_017_874_080L, resolved.capturedAtMillis)
        assertEquals(ScreenshotCaptureClockSource.FILE_NAME, resolved.source)
    }

    private fun coordinator(
        now: () -> Long = { 1_100L },
        probe: suspend (ScreenshotFeedbackSignal) -> List<OcrTextCandidate> = { meituanCandidates() },
        show: suspend (ScreenshotFeedbackSignal, Long, Long) -> Boolean = { _, _, _ -> true },
        onProbeFailure: (ScreenshotFeedbackSignal, Exception) -> Unit = { _, _ -> }
    ) = ScreenshotFeedbackCoordinator(
        probe = probe,
        isLikelyTransaction = { candidates ->
            candidates.any { candidate -> "实付" in candidate.text && "订单" in candidate.text }
        },
        showProcessing = show,
        onProbeFailure = onProbeFailure,
        nowMillis = now
    )

    private fun signal(
        key: String,
        source: ScreenshotFeedbackSource,
        capturedAt: Long,
        signalAt: Long
    ) = ScreenshotFeedbackSignal(
        captureKey = key,
        source = source,
        capturedAtMillis = capturedAt,
        signalAtMillis = signalAt,
        open = { ByteArrayInputStream(byteArrayOf(1)) }
    )

    private fun meituanCandidates() = listOf(
        OcrTextCandidate(
            text = "美团订单\n实付¥32.93",
            spatialText = "美团订单\n实付¥32.93",
            lines = emptyList()
        )
    )

    private fun ordinaryCandidates() = listOf(
        OcrTextCandidate(
            text = "天气晴朗\n今日资讯",
            spatialText = "天气晴朗\n今日资讯",
            lines = emptyList()
        )
    )
}
