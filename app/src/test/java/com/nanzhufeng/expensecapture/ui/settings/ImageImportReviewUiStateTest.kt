package com.nanzhufeng.expensecapture.ui.settings

import com.nanzhufeng.expensecapture.data.importexport.ImageImportDayEvidence
import com.nanzhufeng.expensecapture.data.importexport.ImageImportReviewManualAddition
import com.nanzhufeng.expensecapture.data.importexport.ImageImportReviewSource
import com.nanzhufeng.expensecapture.data.importexport.ImportReport
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class ImageImportReviewUiStateTest {
    private val day = LocalDate.of(2025, 11, 12)

    @Test
    fun removingOneStagedManualRowKeepsTheOtherRow() {
        val first = addition(amount = 22.0, merchant = "滴滴出租车服务", hour = 10, minute = 34)
        val second = addition(amount = 26.2, merchant = "精瘦肉火烧", hour = 9, minute = 9)
        val state = ImageImportReviewUiState(
            source = ImageImportReviewSource(
                baseReport = ImportReport(changedCount = 0, parsedCount = 0),
                dayEvidence = listOf(ImageImportDayEvidence(1, day, 4_820L, 0L, 0)),
                parsedEntries = emptyList(),
                unresolvedGroups = emptyList()
            )
        )

        val result = state.withManualAddition(first)
            .withManualAddition(second)
            .withoutManualAddition(first.id)

        assertEquals(listOf(second), result.draft.manualAdditions)
    }

    @Test
    fun sessionRestoresSelectedDayAndStagedManualRows() {
        val addition = addition(amount = 22.0, merchant = "滴滴出租车服务", hour = 10, minute = 34)
        val state = ImageImportReviewUiState(
            source = ImageImportReviewSource(
                baseReport = ImportReport(changedCount = 0, parsedCount = 0),
                dayEvidence = listOf(ImageImportDayEvidence(1, day, 2_200L, 0L, 0)),
                parsedEntries = emptyList(),
                unresolvedGroups = emptyList()
            ),
            selectedDay = day
        ).withManualAddition(addition)

        val restored = ImageImportReviewUiState.fromSession(state.toSession())

        assertEquals(day, restored.selectedDay)
        assertEquals(listOf(addition), restored.draft.manualAdditions)
    }

    @Test fun differentImportNeverInheritsThePreviousDraft() {
        val original = ImageImportReviewUiState.from(ImportReport(0, 0, message = "batch-A"))
            .withManualAddition(addition(22.0, "合成订单", 9, 0))
        val different = ImportReport(0, 0, message = "batch-B")
        val restored = checkNotNull(restoreImageImportReviewState(different, original.toSession()))
        assertEquals(different, restored.source.baseReport)
        assertEquals(emptyList<ImageImportReviewManualAddition>(), restored.draft.manualAdditions)
    }

    @Test fun sameImportRestoresTheDraftWhenOpeningItsReconciledReport() {
        val original = ImageImportReviewUiState.from(ImportReport(0, 0, message = "batch-A"))
            .withManualAddition(addition(22.0, "合成订单", 9, 0))
        val restored = checkNotNull(restoreImageImportReviewState(original.reviewResult.report, original.toSession()))
        assertEquals(original.draft, restored.draft)
    }

    @Test fun completedReportNeverRestoresAnOldPendingDraft() {
        val original = ImageImportReviewUiState.from(ImportReport(0, 0, message = "batch-A"))
            .withManualAddition(addition(22.0, "合成订单", 9, 0))
        val completed = ImportReport(1, 1, message = "图片处理完成：已入账 1 条")
        val restored = checkNotNull(restoreImageImportReviewState(completed, original.toSession()))
        assertEquals(completed, restored.source.baseReport)
        assertEquals(emptyList<ImageImportReviewManualAddition>(), restored.draft.manualAdditions)
        assertEquals(emptyList<com.nanzhufeng.expensecapture.data.importexport.ImageImportReviewGroup>(), restored.source.unresolvedGroups)
    }

    private fun addition(amount: Double, merchant: String, hour: Int, minute: Int): ImageImportReviewManualAddition {
        val event = ParsedExpenseEvent(
            amount = amount,
            merchant = merchant,
            normalizedMerchant = merchant,
            rawText = "原图人工补录",
            l1Category = L1Category.OTHER_ABNORMAL,
            region = Region.CN,
            timestamp = day.atTime(hour, minute).atZone(ZoneId.of("Asia/Shanghai")).toInstant().toEpochMilli(),
            sourceType = SourceType.IMAGE,
            eventType = EventType.EXPENSE,
            confidence = 1.0
        )
        return ImageImportReviewManualAddition(
            id = ImageImportReviewManualAddition.idFor(1, day, event),
            imageIndex = 1,
            event = event,
            reviewedAgainstSource = true,
            reviewNote = "原图订单行清晰可见"
        )
    }
}
