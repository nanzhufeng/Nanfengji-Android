package com.nanzhufeng.expensecapture.ui.common

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModalBackdropArchitectureContractTest {

    @Test
    fun modalBackdropSeparatesPageBlurChromeDimmingAndDialogForeground() {
        val feedback = File(
            "src/main/java/com/nanzhufeng/expensecapture/ui/common/FileOperationFeedback.kt"
        ).readText()
        val activity = File(
            "src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt"
        ).readText()
        val host = feedback
            .substringAfter("fun ModalBackdropHost")
            .substringBefore("@Composable\nprivate fun OperationStatusMark")
        val windowEffect = feedback
            .substringAfter("fun ModalWindowBlurBehindEffect")
            .substringBefore("private val MODAL_EASING")

        assertTrue(feedback.contains("fun Modifier.modalBackdropContentLayer()"))
        assertTrue(feedback.contains("LocalModalBackdropProgress"))
        assertTrue(host.contains("ModalBackdropScrim"))
        assertFalse(host.contains(".blur("))

        assertTrue(activity.contains("rootModifier.modalBackdropContentLayer()"))
        val mainBottomBar = activity
            .substringAfter("MainBottomBar(")
            .substringBefore("fileOperationState?.let")
        assertFalse(mainBottomBar.contains("modalBackdropContentLayer"))

        assertFalse(windowEffect.contains("addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)"))
        assertFalse(windowEffect.contains("addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)"))
        assertTrue(windowEffect.contains("clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)"))
        assertTrue(windowEffect.contains("clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)"))
    }

    @Test
    fun everyAppAlertUsesTheSharedModalBackdropOwner() {
        val feedback = File(
            "src/main/java/com/nanzhufeng/expensecapture/ui/common/FileOperationFeedback.kt"
        ).readText()
        val productionFiles = File("src/main/java")
            .walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .toList()

        assertTrue(feedback.contains("fun AppAlertDialog("))
        val sharedAlert = feedback
            .substringAfter("fun AppAlertDialog(")
            .substringBefore("@Composable\nprivate fun OperationStatusMark")
        assertTrue(sharedAlert.contains("ModalWindowBlurBehindEffect()"))

        val bypasses = productionFiles
            .filterNot { it.name == "FileOperationFeedback.kt" }
            .filter { Regex("(?<!App)AlertDialog\\(").containsMatchIn(it.readText()) }
        assertTrue("仍有页面绕过共享确认窗：${bypasses.joinToString { it.name }}", bypasses.isEmpty())

        val directDialogBypasses = productionFiles
            .filter { Regex("\\bDialog\\(").containsMatchIn(it.readText()) }
            .filterNot { it.readText().contains("ModalWindowBlurBehindEffect(") }
        assertTrue(
            "仍有 Dialog 绕过共享背景协议：${directDialogBypasses.joinToString { it.name }}",
            directDialogBypasses.isEmpty()
        )
    }
}
