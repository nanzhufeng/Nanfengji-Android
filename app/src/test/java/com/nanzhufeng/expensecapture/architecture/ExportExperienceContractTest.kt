package com.nanzhufeng.expensecapture.architecture

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportExperienceContractTest {
    private fun source(path: String) = File(path).readText()

    @Test
    fun `large xlsx and image exports stream instead of buffering the whole document`() {
        val xlsx = source("src/main/java/com/nanzhufeng/expensecapture/data/importexport/XlsxExporter.kt")
        val image = source("src/main/java/com/nanzhufeng/expensecapture/data/importexport/ImageLedgerExporter.kt")
        val transfer = source("src/main/java/com/nanzhufeng/expensecapture/MainActivityDataTransfer.kt")

        assertTrue(xlsx.contains("fun write("))
        assertTrue(xlsx.contains("sorted.forEachIndexed"))
        assertTrue(xlsx.contains("ReadableLedgerCsvExporter.readableRow"))
        assertTrue(image.contains("fun writeZip("))
        assertTrue(image.contains("chunks.forEachIndexed"))
        assertTrue(transfer.contains("XlsxExporter.write"))
        assertFalse(transfer.contains("output.use { XlsxExporter.write"))
        assertTrue(transfer.contains("ImageLedgerExporter.writeZip"))
        assertFalse(transfer.contains("output.write(XlsxExporter.export"))
        assertFalse(transfer.contains("output.write(ImageLedgerExporter.exportZip"))
    }

    @Test
    fun `export failures are caught and progress is visible`() {
        val activity = source("src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt")
        val settings = source("src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt")
        val presentation = source("src/main/java/com/nanzhufeng/expensecapture/data/importexport/LedgerExportPresentation.kt")
        val feedback = source("src/main/java/com/nanzhufeng/expensecapture/ui/common/FileOperationFeedback.kt")
        val xlsx = source("src/main/java/com/nanzhufeng/expensecapture/data/importexport/XlsxExporter.kt")

        assertTrue(activity.contains("runExportOperation("))
        assertTrue(activity.contains("FileOperationUiState.failure"))
        assertTrue(activity.contains("FileOperationUiState.success"))
        assertTrue(activity.contains("updateExportProgress"))
        assertTrue(activity.contains("exportOperationUiGate.complete(operationId)"))
        assertTrue(activity.contains("exportOperationUiGate.acceptsProgress(operationId)"))
        assertTrue(activity.contains("LedgerExportFileName.create"))
        assertTrue(activity.contains("FileOperationDialog("))
        assertFalse(activity.contains("正在准备导出"))
        assertFalse(activity.contains("导出已取消"))
        assertTrue(settings.contains("val busy = operationProgressMessage != null"))
        assertTrue(settings.contains("enabled = !busy"))
        assertTrue(presentation.contains("_南枫记_"))
        assertTrue(presentation.contains("NanfengjiFileName"))
        assertTrue(presentation.contains("onProgress"))
        assertTrue(xlsx.contains("ReadableLedgerCsvExporter.headers"))
        assertTrue(xlsx.contains("horizontal=\"center\""))
        assertTrue(xlsx.contains("wrapText=\"1\""))
        assertTrue(feedback.contains("ModalWindowBlurBehindEffect(progress = 0f)"))
        assertTrue(feedback.contains("DynamicIslandView"))
        assertTrue(feedback.contains("progress = state.fraction"))
        assertTrue(feedback.contains("dismissOnBackPress = state.dismissible"))
        assertTrue(feedback.contains("ModalBackdropHost"))
        assertTrue(feedback.contains("LocalModalBackdropProgressSink"))
        assertTrue(feedback.contains("MODAL_EXIT_DURATION_MILLIS = 140"))
        assertTrue(feedback.contains("nativeView?.exit("))
    }
}
