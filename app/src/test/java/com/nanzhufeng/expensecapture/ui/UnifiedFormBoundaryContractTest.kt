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
        assertTrue(editor.contains("text = if (isNew) \"记一笔\" else \"编辑流水\""))
        assertTrue(editor.contains("if (amountPadVisible)"))
        assertTrue(editor.contains("onSave("))
    }

    @Test
    fun imageReviewKeepsItsSourceEvidenceGate() {
        assertFalse(review.contains("ExpenseEditScreen("))
        assertTrue(review.contains("if (result.canCommit)"))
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
        assertTrue(review.contains("label = \"商户\""))
        assertTrue(review.contains("placeholder = \"识别到的商户或商品\""))
    }

    @Test
    fun primaryCategorySelectionClosesTheFullscreenPickerBeforeSave() {
        assertTrue(editor.contains("一级分类已拥有可保存的默认二级分类"))
        assertTrue(editor.contains("closeSheet()\n                        },\n                        onL2"))
    }
}
