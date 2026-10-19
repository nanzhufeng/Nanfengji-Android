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

        assertEquals("一键采集", entry.title)
        assertEquals("双指上划 · 上下音量键", entry.supportingText)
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
    fun transferPageKeepsEveryImportActionAndSharedBottomSafety() {
        val page = settingsSource.substringAfter("private fun SettingsExportScreen(")
            .substringBefore("private enum class ExportFormat")
        listOf("从图片导入", "从表格导入", "手动记一笔", "最近导入报告").forEach {
            assertTrue("导入模块遗漏 $it", page.contains(it))
        }
        assertTrue(page.contains("SettingsActionGroup("))
        assertTrue(page.contains("SettingsBottomContentInset"))
        assertTrue(page.contains(".verticalScroll(rememberScrollState())"))
        assertFalse(page.contains("LazyVerticalGrid("))
        assertFalse(sourceSettingsSource.contains("internal fun SourceSettingsScreen("))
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
