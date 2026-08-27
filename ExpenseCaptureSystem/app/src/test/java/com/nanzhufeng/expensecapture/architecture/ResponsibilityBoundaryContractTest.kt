package com.nanzhufeng.expensecapture.architecture

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResponsibilityBoundaryContractTest {
    private val sourceRoot = File("src/main/java/com/nanzhufeng/expensecapture")

    @Test
    fun mainActivityDoesNotOwnDataTransformationOrBottomBarRendering() {
        val source = File(sourceRoot, "MainActivity.kt").readText()

        listOf(
            "CsvImporter.",
            "XlsxImporter.",
            "CsvExporter.",
            "XlsxExporter.",
            "ImageImportAnalyzer()",
            "private fun MainBottomBar("
        ).forEach { forbidden -> assertFalse("MainActivity owns $forbidden", source.contains(forbidden)) }
        assertTrue(File(sourceRoot, "MainActivityDataTransfer.kt").isFile)
        assertTrue(File(sourceRoot, "ui/navigation/MainBottomBar.kt").isFile)
    }

    @Test
    fun editorDelegatesAmountRulesToPurePolicy() {
        val source = File(sourceRoot, "ui/capture/ExpenseEditScreen.kt").readText()

        assertTrue(source.contains("ExpenseAmountInputPolicy"))
        assertFalse(source.contains("private fun appendAmountKey("))
        assertFalse(source.contains("private fun evaluateAmountExpression("))
        assertTrue(File(sourceRoot, "ui/capture/ExpenseAmountInputPolicy.kt").isFile)
    }

    @Test
    fun imageParserIsAThinFacadeAndEngineIsNotUsedOutsideFacade() {
        val facade = File(sourceRoot, "data/parser/ImageTextExpenseParser.kt")
        val engineName = "ImageTextExpenseParsingEngine"

        assertTrue(facade.readLines().size <= 80)
        assertTrue(facade.readText().contains(engineName))
        val bypasses = sourceRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" && it != facade }
            .filter { it.readText().contains(engineName) }
            .map { it.relativeTo(sourceRoot).invariantSeparatorsPath }
            .filterNot { it == "data/parser/ImageTextExpenseParsingEngine.kt" }
            .toList()
        assertTrue("parser engine bypasses: $bypasses", bypasses.isEmpty())
    }
}
