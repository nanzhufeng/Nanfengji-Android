package com.nanzhufeng.expensecapture.ui.capture

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptureReviewInteractionContractTest {
    @Test
    fun `review uses direct secondary choices and never asks user to type category text`() {
        val screen = File(
            "src/main/java/com/nanzhufeng/expensecapture/ui/capture/review/CaptureReviewScreen.kt"
        ).readText()

        assertTrue(screen.contains("categoryCatalog::l2OptionsFor"))
        assertTrue(screen.contains("categoryCatalog.enabledL1Categories"))
        assertTrue(screen.contains("CaptureReviewPrefillPolicy.recommendedL2"))
        assertFalse(screen.contains("OutlinedTextField(l2"))
    }

    // The retired two-button overlay is covered by the compact island's real window and
    // cutout geometry tests in DynamicIslandWindowTest and DynamicIslandCutoutTest.

    @Test
    fun `review cards own three simple semantic actions`() {
        val screen = File(
            "src/main/java/com/nanzhufeng/expensecapture/ui/capture/review/CaptureReviewScreen.kt"
        ).readText()

        assertFalse(screen.contains("取消修改"))
        assertFalse(screen.contains("修改后录入"))
        assertFalse(screen.contains("editing = !editing"))
        assertTrue(screen.contains("ReviewActionTone.CONFIRM"))
        assertTrue(screen.contains("ReviewActionTone.LATER"))
        assertTrue(screen.contains("ReviewActionTone.REJECT"))
        assertTrue(screen.contains("ReviewActionTone.CONFIRM -> colors.success"))
        assertTrue(screen.contains("ReviewActionTone.LATER -> colors.warning"))
        assertTrue(screen.contains("ReviewActionTone.REJECT -> colors.error"))
        assertFalse(screen.contains("item { OutlinedButton(onClick = onBack"))
    }
}
