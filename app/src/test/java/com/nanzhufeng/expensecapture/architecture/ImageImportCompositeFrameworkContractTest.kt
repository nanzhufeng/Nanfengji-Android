package com.nanzhufeng.expensecapture.architecture

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageImportCompositeFrameworkContractTest {
    private val sourceRoot = File("src/main/java/com/nanzhufeng/expensecapture")

    @Test
    fun ordinaryImportStaysIncrementalWhileReviewedDayEvidenceUsesPreciseReplacement() {
        val activity = File(sourceRoot, "MainActivity.kt").readText()
        val transfer = File(sourceRoot, "MainActivityDataTransfer.kt").readText()

        assertTrue(activity.contains("可信明细，问题项将单独保留"))
        assertTrue(activity.contains("dataTransfer.commitImageImport("))
        assertFalse(transfer.contains("replaceReviewedImageMonths"))
        assertTrue(transfer.contains("replaceReviewedImageDays"))
        assertTrue(transfer.contains("sourceReport.canReplaceExistingImageDays"))
        assertFalse(activity.contains("canReplaceExistingImageMonths"))
    }

    @Test
    fun resultUiShowsTieredSummaryInsteadOfWholeBatchRejection() {
        val settings = File(sourceRoot, "ui/settings/SettingsScreen.kt").readText()

        val summary = File(sourceRoot, "ui/settings/SettingsSourceScreen.kt").readText()
        assertTrue(settings.contains("subtitle = compactImportReportSummary(report)"))
        assertTrue(summary.contains("已入账 ${'$'}{report.imageImportedCount}"))
        assertTrue(settings.contains("处理待复核项目"))
        assertFalse(settings.contains("本批次未写入"))
        assertFalse(settings.contains("候选未决或对账未通过"))
        assertFalse(settings.contains("确认替换"))
    }

    @Test
    fun reviewDraftPersistsEvidenceIdentityForProcessRecovery() {
        val outcome = File(sourceRoot, "data/importexport/ImageImportOutcome.kt").readText()
        val transfer = File(sourceRoot, "MainActivityDataTransfer.kt").readText()

        assertTrue(outcome.contains("val evidenceId: Long?"))
        assertTrue(transfer.contains("restorePendingImageEvidence"))
    }
}
