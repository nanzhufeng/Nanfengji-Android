package com.nanzhufeng.expensecapture.data.importexport

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.nanzhufeng.expensecapture.data.parser.ImageTextExpenseParser
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.roundToLong
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FullLedgerSnapshotInstrumentedTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val importedAt = LocalDateTime.of(2026, 7, 10, 12, 0)
        .atZone(zone)
        .toInstant()
        .toEpochMilli()

    private data class SnapshotSpec(
        val monthKey: String,
        val expectedCount: Int,
        val expectedTotal: Double,
        val assets: List<String>,
        val sourceCount: Int = expectedCount,
        val sourceTotal: Double = expectedTotal
    )

    private data class ParsedAssets(
        val report: ImportReport,
        val recognizedDayTotals: Map<LocalDate, Long>,
        val recognizedHeaderLines: List<String>,
        val assetParsedSummaries: List<String>
    )

    @Test
    fun snapshot20260520NovemberMatchesSource() = assertSnapshot(
        SnapshotSpec(
            monthKey = "2025-11",
            expectedCount = 95,
            expectedTotal = 8103.27,
            assets = listOf(
                "snapshot_20260520_Screenshot_2026-05-20-19-26-41-63.jpg",
                "snapshot_20260520_QQ图片20260709220420.jpg"
            ),
            sourceCount = 97,
            sourceTotal = 8263.66
        )
    )

    @Test
    fun snapshot20260520DecemberMatchesSource() = assertSnapshot(
        SnapshotSpec(
            monthKey = "2025-12",
            expectedCount = 96,
            expectedTotal = 21402.15,
            assets = listOf(
                "snapshot_20260520_IMG_20260520_193031.jpg",
                "snapshot_20260520_Screenshot_2026-05-20-19-31-23-31.jpg"
            )
        )
    )

    @Test
    fun snapshot20260520JanuaryMatchesSource() = assertSnapshot(
        SnapshotSpec(
            monthKey = "2026-01",
            expectedCount = 150,
            expectedTotal = 26231.34,
            assets = listOf(
                "snapshot_20260520_Screenshot_2026-05-20-19-32-20-54.jpg",
                "snapshot_20260520_Screenshot_2026-05-20-19-33-46-54.jpg"
            )
        )
    )

    @Test
    fun snapshot20260520FebruaryMatchesSource() = assertSnapshot(
        SnapshotSpec(
            monthKey = "2026-02",
            expectedCount = 72,
            expectedTotal = 9587.08,
            assets = listOf("snapshot_20260520_Screenshot_2026-05-20-19-34-36-74.jpg")
        )
    )

    @Test
    fun snapshot20260520MarchMatchesSourceAcrossOverlappingImages() = assertSnapshot(
        SnapshotSpec(
            monthKey = "2026-03",
            expectedCount = 80,
            expectedTotal = 11317.12,
            assets = listOf(
                "snapshot_20260520_Screenshot_2026-05-20-19-35-41-05.jpg",
                "snapshot_20260520_IMG_20260520_193610.jpg",
                "snapshot_20260520_Screenshot_2026-05-20-19-36-44-35.jpg"
            )
        )
    )

    @Test
    fun snapshot20260520AprilMatchesSource() = assertSnapshot(
        SnapshotSpec(
            monthKey = "2026-04",
            expectedCount = 64,
            expectedTotal = 7357.41,
            assets = listOf("snapshot_20260520_Screenshot_2026-05-20-19-37-42-98.jpg")
        )
    )

    @Test
    fun snapshot20260520MayMatchesSource() = assertSnapshot(
        SnapshotSpec(
            monthKey = "2026-05",
            expectedCount = 54,
            expectedTotal = 13193.68,
            assets = listOf("snapshot_20260520_Screenshot_2026-05-20-19-38-24-46.jpg")
        )
    )

    @Test
    fun snapshot20260708MayMatchesLaterSourceWithoutMixingSnapshots() = assertSnapshot(
        SnapshotSpec(
            monthKey = "2026-05",
            expectedCount = 30,
            expectedTotal = 4325.47,
            assets = listOf("snapshot_20260708_Screenshot_2026-07-08-14-46-55-89.jpg"),
            sourceCount = 78,
            sourceTotal = 17165.48
        )
    )

    @Test
    fun snapshot20260708JuneMatchesSourceAcrossTwoImages() = assertSnapshot(
        SnapshotSpec(
            monthKey = "2026-06",
            expectedCount = 100,
            expectedTotal = 17483.03,
            assets = listOf(
                "snapshot_20260708_Screenshot_2026-07-08-14-42-02-35.jpg",
                "snapshot_20260708_Screenshot_2026-07-08-14-42-47-60.jpg"
            )
        )
    )

    @Test
    fun snapshot20260708JuneSeventhKeepsCodexMembership() = runBlocking {
        val candidates = recognizeImageAsset("snapshot_20260708_Screenshot_2026-07-08-14-42-47-60.jpg")
        val events = ImageTextExpenseParser.parseRecognizedOcrCandidates(candidates, importedAt, zone).events
        val juneSeventh = events.filter { event ->
            Instant.ofEpochMilli(event.timestamp).atZone(zone).toLocalDate() == LocalDate.of(2026, 6, 7)
        }
        val summary = juneSeventh.joinToString("\n") { event ->
            "${Instant.ofEpochMilli(event.timestamp).atZone(zone)} | ${event.amount} | ${event.merchant}"
        }
        assertTrue(
            "June 7 Codex membership was not preserved:\n$summary",
            juneSeventh.any { event ->
                val time = Instant.ofEpochMilli(event.timestamp).atZone(zone).toLocalTime()
                event.amount == 677.0 &&
                    event.merchant.contains("Codex", ignoreCase = true) &&
                    time.hour == 11 && time.minute == 21
            }
        )
    }

    @Test
    fun snapshot20260708JulyVisibleRowsKeepVisibleTotal() = runBlocking {
        val report = parseAssets(
            listOf("snapshot_20260708_Screenshot_2026-07-08-14-41-14-08.jpg")
        ).report
        val summary = report.pendingImageEvents.joinToString("\n") { event ->
            val dateTime = Instant.ofEpochMilli(event.timestamp).atZone(zone).toLocalDateTime()
            "$dateTime ${event.amount} ${event.merchant}"
        }

        assertEquals(summary, 14, report.pendingImageEvents.size)
        assertEquals(summary, 3715.40, report.pendingImageEvents.sumOf { it.amount }, 0.01)
        assertTrue(summary, report.pendingImageEvents.all { event ->
            Instant.ofEpochMilli(event.timestamp).atZone(zone).toLocalDate().let { date ->
                date.year == 2026 && date.monthValue == 7
            }
        })
    }

    private fun assertSnapshot(spec: SnapshotSpec) = runBlocking {
        val parsedAssets = parseAssets(spec.assets)
        val report = parsedAssets.report
        val parsedDayTotals = report.pendingImageEvents
            .groupBy { event -> Instant.ofEpochMilli(event.timestamp).atZone(zone).toLocalDate() }
            .mapValues { (_, events) -> events.sumOf { (it.amount * 100).roundToLong() } }
        val dayDifferences = (parsedAssets.recognizedDayTotals.keys + parsedDayTotals.keys)
            .distinct()
            .sortedDescending()
            .mapNotNull { date ->
                val source = parsedAssets.recognizedDayTotals[date] ?: return@mapNotNull null
                val parsed = parsedDayTotals[date] ?: 0L
                if (source == parsed) null else "$date 原图¥${source / 100.0}/明细¥${parsed / 100.0}"
            }
        val summary = buildString {
            appendLine("${spec.monthKey} expected=${spec.expectedCount}/¥${spec.expectedTotal}")
            appendLine("parsed=${report.pendingImageEvents.size}/¥${report.pendingImageEvents.sumOf { it.amount }}")
            appendLine(
                "明细日计数=" + report.pendingImageEvents
                    .groupBy { event -> Instant.ofEpochMilli(event.timestamp).atZone(zone).toLocalDate() }
                    .entries
                    .sortedByDescending { it.key }
                    .joinToString("；") { (date, events) -> "$date ${events.size}条" }
            )
            appendLine("日差异=" + dayDifferences.joinToString("；"))
            appendLine(
                "日差明细=" + dayDifferences.map { difference -> difference.substringBefore(" 原图") }
                    .mapNotNull { value -> runCatching { LocalDate.parse(value) }.getOrNull() }
                    .joinToString("；") { date ->
                        val events = report.pendingImageEvents.filter { event ->
                            Instant.ofEpochMilli(event.timestamp).atZone(zone).toLocalDate() == date
                        }
                        "$date[" + events.joinToString(",") { event ->
                            val time = Instant.ofEpochMilli(event.timestamp).atZone(zone).toLocalTime()
                            "$time ${event.merchant}=¥${event.amount}"
                        } + "]"
                    }
            )
            appendLine(report.imageReconciliationSummary)
            appendLine(report.imageReconciliationBlockingReason)
            appendLine(
                "图片诊断=" + report.imageDiagnostics.joinToString("；") { diagnostic ->
                    "#${diagnostic.index} 月=${diagnostic.recognizedLedgerMonth} " +
                        "总额=${diagnostic.recognizedLedgerTotal} " +
                        "条数=${diagnostic.recognizedLedgerCount} " +
                        "解析=${diagnostic.parsedCount}"
                }
            )
            appendLine("单图解析=" + parsedAssets.assetParsedSummaries.joinToString("；"))
            appendLine(
                "识别日合计=" + parsedAssets.recognizedDayTotals.entries
                    .sortedByDescending { it.key }
                    .joinToString("；") { (date, cents) -> "$date ¥${cents / 100.0}" }
            )
            appendLine(
                "明细日合计=" + parsedDayTotals.entries
                    .sortedByDescending { it.key }
                    .joinToString("；") { (date, cents) -> "$date ¥${cents / 100.0}" }
            )
            appendLine("顶部候选=" + parsedAssets.recognizedHeaderLines.joinToString(" | "))
            report.pendingImageEvents.take(20).forEach { event ->
                appendLine("${Instant.ofEpochMilli(event.timestamp).atZone(zone)} ${event.amount} ${event.merchant}")
            }
        }

        assertEquals(summary, spec.expectedCount, report.pendingImageEvents.size)
        assertEquals(
            summary,
            (spec.expectedTotal * 100).roundToLong(),
            report.pendingImageEvents.sumOf { (it.amount * 100).roundToLong() }
        )
        val sourceSummary = report.imageDiagnostics.mapNotNull { diagnostic ->
            diagnostic.recognizedLedgerTotal?.let { total ->
                diagnostic.recognizedLedgerCount to (total * 100).roundToLong()
            }
        }
        assertTrue(
            summary,
            sourceSummary.contains(spec.sourceCount to (spec.sourceTotal * 100).roundToLong())
        )
        // Ordinary multi-image imports may surface reconciliation advisories, but they never
        // acquire month-replacement authority. Reliable rows import independently and only
        // unresolved rows enter review.
        assertTrue(summary, report.imageReconciliationBlockingReason.isBlank())
        assertTrue(summary, report.validatedImageMonthKeys.isEmpty())
        assertTrue(summary, !report.canReplaceExistingImageMonths)
    }

    private suspend fun parseAssets(assetNames: List<String>): ParsedAssets {
        val recognizedDayTotals = mutableMapOf<LocalDate, Long>()
        val recognizedHeaderLines = linkedSetOf<String>()
        val assetParsedSummaries = mutableListOf<String>()
        val reports = assetNames.mapIndexed { index, assetName ->
            val candidates = recognizeImageAsset(assetName)
            val recognizedTexts = candidates.flatMap { it.textVariants() }
            val assetDayTotals = ImageTextExpenseParser.recognizedLedgerDayTotalsForDiagnostics(
                candidates = candidates,
                importedAt = importedAt,
                zoneId = zone
            )
            assetDayTotals.forEach { (date, cents) ->
                recognizedDayTotals[date] = maxOf(recognizedDayTotals[date] ?: 0L, cents)
            }
            recognizedTexts.flatMap { it.lines() }
                .map { it.trim() }
                .filter { line ->
                    line.contains("条记账") ||
                        (line.contains("月") && !line.contains("日")) ||
                        ((line.contains("¥") || line.contains("￥")) && line.any(Char::isDigit))
                }
                .take(30)
                .forEach(recognizedHeaderLines::add)
            val parseResult = ImageTextExpenseParser.parseRecognizedOcrCandidates(
                candidates = candidates,
                importedAt = importedAt,
                zoneId = zone
            )
            assetParsedSummaries += "#${index + 1} ${parseResult.events.size}条/¥" +
                parseResult.events.sumOf { event -> event.amount }
            val recognizedSummary = ImportReport.extractRecognizedLedgerSummary(recognizedTexts)
            val diagnostic = ImageImportDiagnostic(
                index = index + 1,
                candidateCount = candidates.size,
                recognizedLineCount = recognizedTexts.flatMap { it.lines() }
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .size,
                parsedCount = parseResult.events.size,
                message = parseResult.message,
                recognizedTextPreview = parseResult.recognizedTextPreview,
                parsedPreview = parseResult.events.take(8)
                    .joinToString("\n") { event -> "${event.merchant} ¥${"%.2f".format(event.amount)}" },
                recognizedLedgerMonth = recognizedSummary?.month,
                recognizedLedgerTotal = recognizedSummary?.totalAmount,
                recognizedLedgerCount = recognizedSummary?.entryCount
            )
            ImportReport(
                changedCount = 0,
                parsedCount = parseResult.events.size,
                imageDiagnostics = listOf(diagnostic),
                pendingImageEvents = parseResult.events,
                imageDayEvidence = assetDayTotals.map { (date, expectedCents) ->
                    val dayEvents = parseResult.events.filter { event ->
                        Instant.ofEpochMilli(event.timestamp).atZone(zone).toLocalDate() == date
                    }
                    ImageImportDayEvidence(
                        imageIndex = index + 1,
                        date = date,
                        expectedCents = expectedCents,
                        parsedCents = dayEvents.sumOf { event -> (event.amount * 100).roundToLong() },
                        parsedCount = dayEvents.size
                    )
                }
            )
        }
        return ParsedAssets(
            report = ImportReport.combineImageReports(reports),
            recognizedDayTotals = recognizedDayTotals,
            recognizedHeaderLines = recognizedHeaderLines.toList(),
            assetParsedSummaries = assetParsedSummaries
        )
    }

    private suspend fun recognizeImageAsset(assetName: String): List<OcrTextCandidate> =
        InstrumentationRegistry.getInstrumentation().let { instrumentation ->
            val context = instrumentation.targetContext
            val imageFile = File(context.cacheDir, assetName)
            instrumentation.context.assets.open(assetName).use { input ->
                imageFile.outputStream().use { output -> input.copyTo(output) }
            }
            try {
                ImageTextRecognizer.recognizeOcrCandidatesFromUri(context, Uri.fromFile(imageFile))
            } finally {
                imageFile.delete()
            }
        }
}
