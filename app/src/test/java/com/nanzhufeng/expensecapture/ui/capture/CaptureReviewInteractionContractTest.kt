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

    @Test
    fun `background prompt centers equal width actions with a deliberate gap`() {
        val presenter = File(
            "src/main/java/com/nanzhufeng/expensecapture/ui/capture/review/CaptureReviewPromptPresenter.kt"
        ).readText()

        assertTrue(presenter.contains("gravity = Gravity.CENTER_HORIZONTAL"))
        assertTrue(presenter.contains("val buttonWidth = context.dp(112)"))
        assertTrue(presenter.contains("marginEnd = gap"))
        assertTrue(presenter.contains("marginStart = gap"))
    }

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
