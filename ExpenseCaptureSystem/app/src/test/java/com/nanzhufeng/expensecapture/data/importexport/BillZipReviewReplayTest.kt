package com.nanzhufeng.expensecapture.data.importexport

import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotAnalysisSummaryCodec
import com.nanzhufeng.expensecapture.data.screenshot.toOcrTextCandidate
import com.nanzhufeng.expensecapture.domain.engine.MerchantNormalizer
import com.nanzhufeng.expensecapture.domain.model.L1Category
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToLong
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Host-side, read-only replay for analysis summaries exported from a real device or emulator. */
class BillZipReviewReplayTest {
    @Test
    fun allRealCandidateGroupsKeepPrefilledFactsAndResolveIndependently() {
        val replayFile = System.getenv(REPLAY_ENV)?.let(::File)
        assumeTrue("Set $REPLAY_ENV to a tab-separated evidence-id/analysis-summary export", replayFile?.isFile == true)
        val rows = checkNotNull(replayFile).readLines()
            .filter(String::isNotBlank)
            .map { line ->
                val separator = line.indexOf('\t')
                require(separator > 0) { "Replay row has no evidence-id separator" }
                line.substring(0, separator).toLong() to line.substring(separator + 1)
            }
            .sortedBy(Pair<Long, String>::first)
        val analyzer = ImageImportAnalyzer()
        val reports = rows.mapIndexed { index, (_, encodedSummary) ->
            val summary = requireNotNull(ScreenshotAnalysisSummaryCodec.decode(encodedSummary)) {
                "Evidence row ${index + 1} has no replayable analysis summary"
            }
            analyzer.analyzeCandidates(index + 1, summary.ocrCandidates.map { it.toOcrTextCandidate() }).report
        }
        val report = ImportReport.combineImageReports(reports)
        val source = ImageImportReviewSourceFactory.fromReport(report)
        val groups = source.unresolvedGroups
        val candidates = groups.flatMap(ImageImportReviewGroup::candidates)
        val november11Candidate = groups.single { it.day.toString() == "2025-11-11" }.candidates.first().event
        val missingCandidateFields = candidates.filterNot { candidate ->
            candidate.imageIndex != null &&
                candidate.sourceSummary.isNotBlank() &&
                candidate.event.amount > 0.0 &&
                candidate.event.merchant.isNotBlank() &&
                candidate.event.normalizedMerchant.isNotBlank() &&
                candidate.event.rawText.isNotBlank() &&
                candidate.event.timestamp > 0L
        }
        val missingSourceMetadata = groups.filter { group ->
            group.imageIndex == null || group.reason.isBlank()
        }
        val multiMerchantGroups = groups.filter { group ->
            group.candidates.map { it.event.normalizedMerchant }.distinct().size > 1
        }
        val emptyCandidateGroups = groups.filter { it.candidates.isEmpty() }
        val repeatedMerchantAmounts = report.pendingImageEvents
            .filter { it.timestamp == REPEATED_MERCHANT_TIMESTAMP }
            .map { it.amount }
            .sorted()
        val trustedDayTotals = report.imageDayEvidence.groupBy(ImageImportDayEvidence::date)
            .mapNotNull { (date, evidence) ->
                evidence.map(ImageImportDayEvidence::expectedCents).distinct().singleOrNull()?.let { date to it }
            }
            .toMap()
        val resolutions = groups.associate { group ->
            val candidate = requireNotNull(group.candidates.firstOrNull()) {
                "真实回放中的待确认订单必须有默认候选：${group.id}"
            }
            val reviewedEvent = if (group.day.toString() == "2025-11-11") {
                candidate.event.copy(
                    merchant = NOVEMBER_11_MERCHANT,
                    normalizedMerchant = MerchantNormalizer.normalize(NOVEMBER_11_MERCHANT),
                    rawText = "${candidate.event.rawText}\n人工对照原图确认商家：$NOVEMBER_11_MERCHANT"
                )
            } else {
                candidate.event
            }
            group.id to
                ImageImportReviewResolution.Adopt(
                    candidateId = candidate.id,
                    reviewedEvent = reviewedEvent,
                    reviewedAgainstSource = true,
                    reviewNote = "只读流程测试：采用已预填候选"
                )
        }
        val reconciled = ImageImportReviewEngine.reconcile(
            source,
            ImageImportReviewDraft(groupResolutions = resolutions)
        )
        val parsedDayTotals = reconciled.report.pendingImageEvents.groupBy { event ->
            Instant.ofEpochMilli(event.timestamp).atZone(ZoneId.systemDefault()).toLocalDate()
        }.mapValues { (_, events) -> events.sumOf { (it.amount * 100).roundToLong() } }
        val trustedDayMismatches = trustedDayTotals.mapNotNull { (date, expectedCents) ->
            val parsedCents = parsedDayTotals[date] ?: 0L
            if (parsedCents == expectedCents) null else "$date:$expectedCents:$parsedCents"
        }
        val audit = buildString {
            appendLine("evidence=${rows.size}")
            appendLine("ready=${report.pendingImageEvents.size}")
            appendLine("groups=${groups.size}")
            appendLine("candidates=${candidates.size}")
            appendLine("candidateSizeDistribution=${groups.groupingBy { it.candidates.size }.eachCount().toSortedMap()}")
            appendLine("multiMerchantGroups=${multiMerchantGroups.size}")
            appendLine("multiMerchantGroupIds=${multiMerchantGroups.map { it.id }}")
            appendLine("missingCandidateFields=${missingCandidateFields.map { it.id }}")
            appendLine("missingSourceMetadata=${missingSourceMetadata.map { it.id }}")
            appendLine("emptyCandidateGroups=${emptyCandidateGroups.size}")
            appendLine("repeatedMerchantAmounts=$repeatedMerchantAmounts")
            appendLine("trustedDayMismatches=$trustedDayMismatches")
            appendLine("validatedMonths=${reconciled.report.validatedImageMonthKeys.sorted()}")
            appendLine("validatedDays=${reconciled.report.validatedImageDayKeys.size}")
            appendLine("eventDays=${parsedDayTotals.size}")
            appendLine("unvalidatedEventDays=${parsedDayTotals.keys.map(LocalDate::toString).toSet() - reconciled.report.validatedImageDayKeys}")
            appendLine("reconcileBlockers=${reconciled.remainingBlockers}")
            reports.forEachIndexed { index, imageReport ->
                appendLine(
                    "image=${index + 1}|ready=${imageReport.pendingImageEvents.size}" +
                        "|sum=${imageReport.pendingImageEvents.sumOf { it.amount }}"
                )
            }
            groups.forEach { group ->
                appendLine(
                    "group=${group.id}|day=${group.day}|image=${group.imageIndex}" +
                        "|candidates=${group.candidates.joinToString(" || ") { candidate ->
                            "${candidate.event.timestamp},${candidate.event.amount},${candidate.event.normalizedMerchant},${candidate.sourceSummary}"
                        }}"
                )
            }
        }
        System.getenv(AUDIT_ENV)?.let { outputPath -> File(outputPath).writeText(audit) }
        System.getenv(EVENTS_ENV)?.let { outputPath ->
            File(outputPath).writeText(
                reconciled.report.pendingImageEvents.joinToString("\n") { event ->
                    "${event.timestamp}\t${event.amount}\t${event.normalizedMerchant}"
                }
            )
        }

        assertEquals(audit, 16, rows.size)
        assertEquals(audit, 761, report.pendingImageEvents.size)
        assertEquals(audit, 2, groups.size)
        assertEquals(audit, 2, report.imageReviewCount)
        assertTrue(audit, emptyCandidateGroups.isEmpty())
        assertEquals(audit, listOf(0.0, 0.3, 2.3, 6.0, 10.5, 18.0), repeatedMerchantAmounts)
        assertEquals(audit, groups.size, groups.map { it.id }.distinct().size)
        assertTrue(audit, multiMerchantGroups.isEmpty())
        assertTrue(audit, missingCandidateFields.isEmpty())
        assertTrue(audit, missingSourceMetadata.isEmpty())
        assertEquals(audit, L1Category.FOOD, november11Candidate.l1Category)
        assertEquals(audit, "正餐", november11Candidate.l2Category)
        assertTrue(audit, trustedDayMismatches.isEmpty())
        assertEquals(audit, 763, reconciled.report.pendingImageEvents.size)
        assertFalse(
            audit,
            reconciled.report.pendingImageEvents.any { event ->
                event.timestamp == PHANTOM_COMPACT_TIMESTAMP &&
                    event.amount == 27.36 &&
                    event.normalizedMerchant.contains("麻辣鸭小腿")
            }
        )
        assertTrue(
            audit,
            reconciled.report.pendingImageEvents.any { event -> event.merchant == NOVEMBER_11_MERCHANT }
        )
        assertTrue(audit, reconciled.canCommit)
        assertTrue(audit, reconciled.report.canReplaceExistingImageDays)
        assertTrue(audit, reconciled.remainingBlockers.isEmpty())
    }

    private companion object {
        const val REPEATED_MERCHANT_TIMESTAMP = 1_763_284_620_000L
        const val PHANTOM_COMPACT_TIMESTAMP = 1_784_333_880_000L
        const val REPLAY_ENV = "NANFENGJI_IMAGE_REPLAY_FILE"
        const val AUDIT_ENV = "NANFENGJI_IMAGE_REPLAY_AUDIT"
        const val EVENTS_ENV = "NANFENGJI_IMAGE_REPLAY_EVENTS"
        const val NOVEMBER_11_MERCHANT = "潮汕爆汁牛肉丸组合装"
    }
}
