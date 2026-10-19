package com.nanzhufeng.expensecapture.architecture

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsImportPresentationContractTest {
    @Test
    fun retiredScreenshotSettingsStayAbsentAndImportResultsRemainAvailable() {
        val settings = File("src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsSourceScreen.kt").readText()
        val summary = File("src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotAnalysisSummary.kt").readText()

        assertFalse(settings.contains("检测到新截图后自动读取；普通截图静默跳过，交易截图才显示处理结果。"))
        assertFalse(settings.contains("旧相册自动收录"))
        assertFalse(settings.contains("latestScreenshotDialogVisible"))
        assertFalse(settings.contains("旧原图清理"))
        val transfer = File("src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt").readText()
        assertTrue(transfer.contains("onOpenImportReport"))
        assertTrue(transfer.contains("onOpenCaptureSettings = { page = SettingsPage.ONE_SHOT_CAPTURE }"))
        assertTrue(transfer.contains("title = \"最近结果\""))
        assertFalse(settings.contains("latestAnalysisExpanded"))
        assertFalse(settings.contains("查看分析详情"))
        assertTrue(summary.contains("处理结果：\$reason"))
        assertFalse(summary.contains("分析结论：\$decision"))
    }
}
