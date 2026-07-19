package com.nanzhufeng.expensecapture.ui.settings

import com.nanzhufeng.expensecapture.data.importexport.ImportReport
import com.nanzhufeng.expensecapture.data.importexport.ImageImportDayEvidence
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SettingsScreenLayoutTest {
    @Test
    fun recordSourceEntryPlacesScreenshotAsThePrimaryPath() {
        val entry = recordSourceEntrySpec()

        assertEquals("授权与导入", entry.title)
        assertEquals("截图+OCR 自动收录（主路径）、图片导入与最近报告。", entry.subtitle)
        assertEquals("截图主路径", entry.screenshotMetricLabel)
    }

    @Test
    fun recordSourceContainsScreenshotImageImportAndRecentReportButNotNotificationAssistance() {
        val sections = recordSourceSections(
            latestImportReport = ImportReport(changedCount = 0, parsedCount = 1)
        )

        assertEquals(
            listOf(
                RecordSourceSection.SCREENSHOT_CAPTURE,
                RecordSourceSection.IMAGE_IMPORT,
                RecordSourceSection.RECENT_IMPORT_REPORT
            ),
            sections
        )
        assertFalse(RecordSourceSection.NOTIFICATION_ASSISTANCE in sections)
    }

    @Test
    fun cancelledImageBatchDoesNotOfferToReopenDayReview() {
        val cancelledReport = ImportReport(
            changedCount = 0,
            parsedCount = 81,
            message = "已取消图片导入，未写入 81 条待确认明细",
            imageReconciliationBlockingReason = "11月对账未通过",
            imageDayEvidence = listOf(
                ImageImportDayEvidence(
                    imageIndex = 0,
                    date = LocalDate.of(2025, 11, 12),
                    expectedCents = 6_815L,
                    parsedCents = 1_995L,
                    parsedCount = 1
                )
            ),
            pendingImageEvents = emptyList()
        )

        assertFalse(shouldOfferImageImportReview(cancelledReport))
    }

}
