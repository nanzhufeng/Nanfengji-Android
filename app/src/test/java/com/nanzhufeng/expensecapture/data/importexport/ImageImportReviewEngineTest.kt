package com.nanzhufeng.expensecapture.data.importexport

import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageImportReviewEngineTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val day = LocalDate.of(2025, 11, 30)

    @Test fun reviewedCandidateDoesNotRequireAnInventedMerchant() {
        val source = sourceWithUnresolvedTwentyThreeYuanCandidate()
        val candidate = source.unresolvedGroups.single().candidates.single()
        val event = candidate.event.copy(merchant = "", normalizedMerchant = "", rawText = "原图可核对：23.00元")
        val draft = ImageImportReviewDraft(groupResolutions = mapOf(
            source.unresolvedGroups.single().id to ImageImportReviewResolution.Adopt(candidate.id, event, true, "")
        ))
        val result = ImageImportReviewEngine.reconcile(source, draft)
        assertTrue(result.canCommit)
        assertEquals("", result.report.pendingImageEvents.single().merchant)
        assertEquals("", result.report.pendingImageEvents.single().normalizedMerchant)
    }

    @Test
    fun doesNotInferTheExactCandidateFromTheDayDifference() {
        val source = sourceWithUnresolvedTwentyThreeYuanCandidate()

        val result = ImageImportReviewEngine.reconcile(source, ImageImportReviewDraft())

        assertFalse(result.canCommit)
        assertTrue(result.remainingBlockers.any { it.contains("未决") })
        assertEquals(0, result.report.pendingImageEvents.size)
    }

    @Test
    fun allowsAReviewedCandidateWithoutNoteToResolveItsExactDayWithoutWritingAnything() {
        val source = sourceWithUnresolvedTwentyThreeYuanCandidate()
        val selected = source.unresolvedGroups.single().candidates.single().event.copy(
            merchant = "原图核对商户",
            normalizedMerchant = "原图核对商户",
            rawText = "图片复核：原图核对商户"
        )
        val draft = ImageImportReviewDraft(
            groupResolutions = mapOf(
                "group-11-30" to ImageImportReviewResolution.Adopt(
                    candidateId = "candidate-23",
                    reviewedEvent = selected,
                    reviewedAgainstSource = true,
                    reviewNote = ""
                )
            )
        )

        val result = ImageImportReviewEngine.reconcile(source, draft)

        assertTrue(result.canCommit)
        assertTrue(result.remainingBlockers.isEmpty())
        assertEquals(listOf(23.0), result.report.pendingImageEvents.map { it.amount })
    }

    @Test
    fun allowsAReviewedRejectionWithoutNote() {
        val source = sourceWithUnresolvedTwentyThreeYuanCandidate()
        val draft = ImageImportReviewDraft(
            groupResolutions = mapOf("group-11-30" to ImageImportReviewResolution.Reject(true, ""))
        )

        val result = ImageImportReviewEngine.reconcile(source, draft)

        assertTrue(result.canCommit)
        assertTrue(result.report.pendingImageEvents.isEmpty())
        assertTrue(result.remainingBlockers.none { it.contains("拒绝") })
    }

    @Test
    fun sourceFactoryKeepsUnresolvedCandidateEvidenceFromTheFormalReport() {
        val original = sourceWithUnresolvedTwentyThreeYuanCandidate()
        val candidate = original.unresolvedGroups.single().candidates.single()
        val report = ImportReport(
            changedCount = 0,
            parsedCount = 0,
            imageDayEvidence = original.dayEvidence,
            imageDiagnostics = listOf(
                ImageImportDiagnostic(
                    index = 1,
                    candidateCount = 1,
                    recognizedLineCount = 1,
                    parsedCount = 0,
                    message = "候选未决",
                    recognizedTextPreview = "OCR 原文",
                    parsedPreview = "",
                    candidateDecisions = listOf(
                        ImageCandidateDecisionDiagnostic(
                            groupId = "group-11-30",
                            status = "UNRESOLVED",
                            candidateCount = 1,
                            reason = "候选证据不足",
                            candidates = listOf(candidate)
                        )
                    )
                )
            )
        )

        val source = ImageImportReviewSourceFactory.fromReport(report)

        assertEquals("group-11-30", source.unresolvedGroups.single().id)
        assertEquals(1, source.unresolvedGroups.single().imageIndex)
        assertEquals("候选证据不足", source.unresolvedGroups.single().reason)
        assertEquals("candidate-23", source.unresolvedGroups.single().candidates.single().id)
        assertEquals("OCR 行 17", source.unresolvedGroups.single().candidates.single().sourceSummary)
    }

    @Test
    fun sourceFactoryNeverReintroducesPerImageEvidenceRemovedFromCanonicalEvents() {
        val canonical = event(amount = 23.0, merchant = "原图商户")
        val removedDuplicate = event(amount = 41.0, merchant = "跨图重复行")
        val report = ImportReport(
            changedCount = 0,
            parsedCount = 1,
            pendingImageEvents = listOf(canonical),
            imageReviewEntries = listOf(
                ImageImportReviewEntry("image:1:canonical", canonical, imageIndex = 1),
                ImageImportReviewEntry("image:2:removed", removedDuplicate, imageIndex = 2)
            )
        )

        val source = ImageImportReviewSourceFactory.fromReport(report)
        val reconciled = ImageImportReviewEngine.reconcile(source, ImageImportReviewDraft())

        assertEquals(listOf("image:1:canonical"), source.parsedEntries.map { it.id })
        assertEquals(listOf(canonical), reconciled.report.pendingImageEvents)
    }

    @Test
    fun sourceFactoryKeepsAggregateFallbackDiagnosticButDoesNotBlockAnAlreadyBalancedDay() {
        val aggregateFallback = ImageImportReviewCandidate(
            id = "fallback-23",
            event = event(amount = 23.0, merchant = "研合"),
            sourceSummary = "未知/未知/分块 0/1 [0-0]；TEXT_AGGREGATE",
            imageIndex = 1,
            isAggregateFallback = true
        )
        val report = ImportReport(
            changedCount = 0,
            parsedCount = 1,
            imageDayEvidence = listOf(ImageImportDayEvidence(1, day, 2_300L, 2_300L, 1)),
            imageDiagnostics = listOf(
                ImageImportDiagnostic(
                    index = 1,
                    candidateCount = 1,
                    recognizedLineCount = 1,
                    parsedCount = 1,
                    message = "已解析",
                    recognizedTextPreview = "OCR 原文",
                    parsedPreview = "",
                    candidateDecisions = listOf(
                        ImageCandidateDecisionDiagnostic(
                            groupId = "aggregate-fallback",
                            status = "UNRESOLVED",
                            candidateCount = 1,
                            reason = "候选证据不足或冲突未决",
                            candidates = listOf(aggregateFallback)
                        )
                    )
                )
            )
        )

        val source = ImageImportReviewSourceFactory.fromReport(report)

        assertTrue(source.unresolvedGroups.isEmpty())
        assertEquals(0, report.imageReviewCount)
    }

    @Test
    fun sourceFactorySuppressesCategoryFallbackWhenCanonicalEventsAlreadyBalanceTheDay() {
        val categoryFallback = ImageImportReviewCandidate(
            id = "category-fallback",
            event = event(amount = 23.0, merchant = "购物"),
            sourceSummary = "中文/深色账本裁剪；SPATIAL_ROW",
            imageIndex = 1
        )
        val report = ImportReport(
            changedCount = 0,
            parsedCount = 1,
            pendingImageEvents = listOf(event(amount = 23.0, merchant = "原图商户")),
            imageDayEvidence = listOf(ImageImportDayEvidence(1, day, 2_300L, 0L, 0)),
            imageDiagnostics = listOf(
                ImageImportDiagnostic(
                    index = 1,
                    candidateCount = 1,
                    recognizedLineCount = 1,
                    parsedCount = 1,
                    message = "已解析",
                    recognizedTextPreview = "OCR 原文",
                    parsedPreview = "",
                    candidateDecisions = listOf(
                        ImageCandidateDecisionDiagnostic(
                            groupId = "category-fallback",
                            status = "UNRESOLVED",
                            candidateCount = 1,
                            reason = "已用分类预填",
                            candidates = listOf(categoryFallback)
                        )
                    )
                )
            )
        )

        assertTrue(ImageImportReviewSourceFactory.fromReport(report).unresolvedGroups.isEmpty())
    }

    @Test
    fun sourceFactoryDropsCandidateLessReconciliationWhenEveryDayGapHasAPrefilledCandidate() {
        val candidate = ImageImportReviewCandidate(
            id = "category-fallback",
            event = event(amount = 23.0, merchant = "购物"),
            sourceSummary = "中文/深色账本裁剪；SPATIAL_ROW",
            imageIndex = 1
        )
        val report = ImportReport(
            changedCount = 0,
            parsedCount = 0,
            imageDayEvidence = listOf(ImageImportDayEvidence(1, day, 2_300L, 0L, 0)),
            imageDiagnostics = listOf(
                ImageImportDiagnostic(
                    index = 1,
                    candidateCount = 1,
                    recognizedLineCount = 2,
                    parsedCount = 0,
                    message = "待复核",
                    recognizedTextPreview = "OCR 原文",
                    parsedPreview = "",
                    candidateDecisions = listOf(
                        ImageCandidateDecisionDiagnostic(
                            groupId = "category-fallback",
                            status = "UNRESOLVED",
                            candidateCount = 1,
                            reason = "已用分类预填",
                            candidates = listOf(candidate)
                        ),
                        ImageCandidateDecisionDiagnostic(
                            groupId = "image:1:reconciliation:0",
                            status = "UNRESOLVED",
                            candidateCount = 0,
                            reason = "整账差额待复核"
                        )
                    )
                )
            )
        )

        val source = ImageImportReviewSourceFactory.fromReport(report)

        assertEquals(listOf("category-fallback"), source.unresolvedGroups.map { it.id })
    }

    @Test
    fun sourceFactoryKeepsTheOriginalImageAndReasonForCandidateLessReconciliation() {
        val report = ImportReport(
            changedCount = 0,
            parsedCount = 0,
            imageDiagnostics = listOf(
                ImageImportDiagnostic(
                    index = 7,
                    candidateCount = 0,
                    recognizedLineCount = 10,
                    parsedCount = 0,
                    message = "逐日差异",
                    recognizedTextPreview = "OCR 原文",
                    parsedPreview = "",
                    candidateDecisions = listOf(
                        ImageCandidateDecisionDiagnostic(
                            groupId = "image:7:reconciliation:0",
                            status = "UNRESOLVED",
                            candidateCount = 0,
                            reason = "原图日合计与已解析明细不一致"
                        )
                    )
                )
            )
        )

        val group = ImageImportReviewSourceFactory.fromReport(report).unresolvedGroups.single()

        assertEquals(7, group.imageIndex)
        assertEquals("原图日合计与已解析明细不一致", group.reason)
        assertEquals(ImageImportReviewGroupKind.RECONCILIATION, group.kind)
        assertEquals(1, report.imageReviewCount)
    }

    @Test
    fun keepsSameDayEvidenceSeparatedBySourceImage() {
        val first = event(amount = 10.0, merchant = "图一")
        val second = event(amount = 20.0, merchant = "图二")
        val source = ImageImportReviewSource(
            baseReport = ImportReport(changedCount = 0, parsedCount = 2),
            dayEvidence = listOf(
                ImageImportDayEvidence(1, day, 1_000L, 1_000L, 1),
                ImageImportDayEvidence(2, day, 2_000L, 2_000L, 1)
            ),
            parsedEntries = listOf(
                ImageImportReviewEntry("image-1", first, imageIndex = 1),
                ImageImportReviewEntry("image-2", second, imageIndex = 2)
            ),
            unresolvedGroups = emptyList()
        )

        val result = ImageImportReviewEngine.reconcile(source, ImageImportReviewDraft())

        assertTrue(result.canCommit)
        assertEquals(listOf(10.0, 20.0), result.report.pendingImageEvents.map { it.amount }.sorted())
    }

    @Test
    fun manualAdditionWithoutOriginalImageReviewRemainsBlocked() {
        val source = sourceWithMissingDayTotal(expectedCents = 4_628L)
        val draft = ImageImportReviewDraft(
            manualAdditions = listOf(
                ImageImportReviewManualAddition(
                    id = "manual-11-30",
                    imageIndex = 1,
                    event = event(amount = 46.28, merchant = "原图补录"),
                    reviewedAgainstSource = false,
                    reviewNote = ""
                )
            )
        )

        val result = ImageImportReviewEngine.reconcile(source, draft)

        assertFalse(result.canCommit)
        assertTrue(result.remainingBlockers.any { it.contains("人工补录尚未确认已核对原图") })
    }

    @Test
    fun reviewedManualAdditionWithoutNoteResolvesOnlyItsOwnSourceDay() {
        val source = sourceWithMissingDayTotal(expectedCents = 4_628L)
        val draft = ImageImportReviewDraft(
            manualAdditions = listOf(
                ImageImportReviewManualAddition(
                    id = "manual-11-30",
                    imageIndex = 1,
                    event = event(amount = 46.28, merchant = "原图补录"),
                    reviewedAgainstSource = true,
                    reviewNote = ""
                )
            )
        )

        val result = ImageImportReviewEngine.reconcile(source, draft)

        assertTrue(result.canCommit)
        assertEquals(listOf(46.28), result.report.pendingImageEvents.map { it.amount })
    }

    @Test
    fun manualAdditionIdentityKeepsDifferentRowsOnTheSameImageAndDay() {
        val first = event(amount = 22.0, merchant = "滴滴出租车服务", hour = 10, minute = 34)
        val second = event(amount = 26.2, merchant = "精瘦肉火烧", hour = 9, minute = 9)

        assertNotEquals(
            ImageImportReviewManualAddition.idFor(imageIndex = 1, date = day, event = first),
            ImageImportReviewManualAddition.idFor(imageIndex = 1, date = day, event = second)
        )
    }

    private fun sourceWithUnresolvedTwentyThreeYuanCandidate(): ImageImportReviewSource {
        val event = event(amount = 23.0, merchant = "研合")
        return ImageImportReviewSource(
            baseReport = ImportReport(changedCount = 0, parsedCount = 0),
            dayEvidence = listOf(
                ImageImportDayEvidence(
                    imageIndex = 1,
                    date = day,
                    expectedCents = 2_300L,
                    parsedCents = 0L,
                    parsedCount = 0
                )
            ),
            parsedEntries = emptyList(),
            unresolvedGroups = listOf(
                ImageImportReviewGroup(
                    id = "group-11-30",
                    day = day,
                    candidates = listOf(ImageImportReviewCandidate("candidate-23", event, "OCR 行 17"))
                )
            )
        )
    }

    private fun sourceWithMissingDayTotal(expectedCents: Long): ImageImportReviewSource =
        ImageImportReviewSource(
            baseReport = ImportReport(changedCount = 0, parsedCount = 0),
            dayEvidence = listOf(ImageImportDayEvidence(1, day, expectedCents, 0L, 0)),
            parsedEntries = emptyList(),
            unresolvedGroups = emptyList()
        )

    private fun event(amount: Double, merchant: String, hour: Int = 10, minute: Int = 0): ParsedExpenseEvent = ParsedExpenseEvent(
            amount = amount,
            merchant = merchant,
            normalizedMerchant = merchant,
            rawText = "OCR 候选",
            l1Category = L1Category.OTHER_ABNORMAL,
            region = Region.CN,
            timestamp = day.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli(),
            sourceType = SourceType.IMAGE,
            eventType = EventType.EXPENSE,
            confidence = 0.31
        )
}
