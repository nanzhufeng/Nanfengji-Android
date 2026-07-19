package com.nanzhufeng.expensecapture.architecture

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsImportPresentationContractTest {
    @Test
    fun screenshotCaptureStatusStaysCompactAndHidesInternalDecisionCodes() {
        val settings = File("src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt").readText()
        val summary = File("src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotAnalysisSummary.kt").readText()

        assertFalse(settings.contains("检测到新截图后自动读取；普通截图静默跳过，交易截图才显示处理结果。"))
        assertTrue(settings.contains("普通截图静默跳过，交易截图才提示。"))
        assertTrue(settings.contains("查看分析详情"))
        assertTrue(settings.contains("latestAnalysisExpanded"))
        assertTrue(summary.contains("处理结果：\$reason"))
        assertFalse(summary.contains("分析结论：\$decision"))
    }
}
