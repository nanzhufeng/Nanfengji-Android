package com.nanzhufeng.expensecapture.ui.settings

import com.nanzhufeng.expensecapture.data.importexport.ImportReport
import com.nanzhufeng.expensecapture.data.importexport.ImageImportDayEvidence
import com.nanzhufeng.expensecapture.data.maintenance.TemporaryStorageSummary
import java.time.LocalDate
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsScreenLayoutTest {
    private val settingsSource = File(
        "src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt"
    ).readText()
    private val sourceSettingsSource = File(
        "src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsSourceScreen.kt"
    ).readText()

    @Test
    fun recordSourceEntryPlacesScreenshotAsThePrimaryPath() {
        val entry = recordSourceEntrySpec()

        assertEquals("授权与导入", entry.title)
        assertEquals("一键采集、图片与表格", entry.supportingText)
    }

    @Test
    fun temporaryStorageUsesOneCompactStateInsteadOfInstructionCopy() {
        assertEquals(
            "0 B",
            temporaryStorageLabel(TemporaryStorageSummary(0, 0L, null))
        )
        assertEquals(
            "3 项 · 2.0 KB",
            temporaryStorageLabel(TemporaryStorageSummary(3, 2_048L, null))
        )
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
    fun authorizationAndImportUsesCompactGroupsAndSharedBottomSafety() {
        val sourceScreen = sourceSettingsSource

        assertTrue(sourceScreen.contains("LazyColumn("))
        assertTrue(sourceScreen.contains("SettingsActionGroup("))
        assertTrue(sourceScreen.contains("SettingsBottomContentInset"))
        assertTrue(sourceScreen.contains("title = \"一键采集\""))
        assertTrue(sourceScreen.contains("title = \"导入方式\""))
        assertTrue(sourceScreen.contains("title = \"最近结果\""))
        assertFalse("授权与导入不应继续使用旧卡片网格", sourceScreen.contains("LazyVerticalGrid("))
        assertFalse("子页不能只留 7dp 后让主导航遮挡内容", sourceScreen.contains("bottom = 7.dp"))
    }

    @Test
    fun recentImportReportLivesOnAnOnDemandDetailPage() {
        assertTrue(settingsSource.contains("SettingsPage.IMPORT_REPORT"))
        assertTrue(sourceSettingsSource.contains("internal fun ImportReportScreen("))
        assertTrue(sourceSettingsSource.contains("contentPadding = PaddingValues(bottom = SettingsBottomContentInset)"))
    }

    @Test
    fun importReportKeepsTechnicalEvidenceCollapsedUntilRequested() {
        val reportCard = settingsSource
            .substringAfter("internal fun ImportReportCard(")
            .substringBefore("private fun UnmatchedRefundRow(")

        assertTrue(reportCard.contains("technicalDetailsExpanded"))
        assertTrue(reportCard.contains("查看技术详情"))
        assertTrue(reportCard.contains("technicalDetailsExpanded && report.imageDiagnostics.isNotEmpty()"))
        assertFalse(reportCard.contains("没有未匹配退款。"))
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
