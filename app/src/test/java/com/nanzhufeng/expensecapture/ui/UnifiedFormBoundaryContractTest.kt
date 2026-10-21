package com.nanzhufeng.expensecapture.ui

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UnifiedFormBoundaryContractTest {
    private val sourceRoot = File("src/main/java/com/nanzhufeng/expensecapture")
    private val editor = File(sourceRoot, "ui/capture/ExpenseEditScreen.kt").readText()
    private val review = File(sourceRoot, "ui/settings/ImageImportReviewScreen.kt").readText()

    @Test
    fun manualAndExistingLedgerUseOneEditorImplementation() {
        val declarations = sourceRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .sumOf { Regex("fun ExpenseEditScreen\\(").findAll(it.readText()).count() }

        assertEquals(1, declarations)
        assertTrue(editor.contains("title = if (isNew) \"记一笔\" else \"编辑流水\""))
        assertTrue(editor.contains("if (amountPadVisible)"))
        assertTrue(editor.contains("onSave("))
    }

    @Test
    fun imageReviewKeepsItsSourceEvidenceGate() {
        assertFalse(review.contains("ExpenseEditScreen("))
        // Eligibility is now represented by a persistent disabled footer action.
        // ImageImportReviewInteractionTest exercises the actual touch guard for invalid decisions.
        assertTrue(review.contains("result.canCommit"))
        assertTrue(review.contains("onReviewReady(result.report)"))
        assertTrue(review.contains("打开对应原图"))
        assertTrue(review.contains("确认这笔订单"))
        assertTrue(review.contains("reviewedAgainstSource = true"))
    }

    @Test
    fun ordinaryEditorUsesOneRemarkFieldInsteadOfDuplicateMerchantInput() {
        assertFalse(editor.contains("label = \"商户 / 项目\""))
        assertTrue(editor.contains("merchant = savedMerchant"))
        assertTrue(editor.contains("value = note"))
        assertFalse(review.contains("label = \"商户\""))
        assertFalse(review.contains("placeholder = \"识别到的商户或商品\""))
    }

    // Picker lifetime and saving the current selection are exercised through the
    // real Compose editor + Room in ExpenseEditCategoryInteractionTest. Source-text
    // checks previously passed even when a stale key silently undid the selection.
}
