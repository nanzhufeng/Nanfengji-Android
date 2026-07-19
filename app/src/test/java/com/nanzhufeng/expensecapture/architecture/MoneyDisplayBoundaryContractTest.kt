package com.nanzhufeng.expensecapture.architecture

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MoneyDisplayBoundaryContractTest {
    private val uiRoot = File("src/main/java/com/nanzhufeng/expensecapture/ui")

    @Test
    fun userFacingCurrencyDoesNotUsePrivateFormatStrings() {
        val forbidden = Regex("(?:¥|US\\$|HK\\$)%,?\\.2f")
        val offenders = uiFiles()
            .flatMap { file ->
                file.readLines().mapIndexedNotNull { index, line ->
                    if (forbidden.containsMatchIn(line)) "${file.relativePath()}:${index + 1}" else null
                }
            }

        assertTrue("private currency formatting: $offenders", offenders.isEmpty())
    }

    @Test
    fun remainingTwoDecimalFormatStringsAreNotTransactionAmounts() {
        val allowedSnippets = setOf("%.2f%%")
        val offenders = uiFiles()
            .flatMap { file ->
                file.readLines().mapIndexedNotNull { index, line ->
                    if (line.contains("%.2f") && allowedSnippets.none(line::contains)) {
                        "${file.relativePath()}:${index + 1}"
                    } else {
                        null
                    }
                }
            }

        assertTrue("private amount formatting: $offenders", offenders.isEmpty())
    }

    @Test
    fun expenseCardConsumesCanonicalLedgerPresentation() {
        val source = File(uiRoot, "capture/ExpenseCard.kt").readText()

        assertTrue(source.contains("expense.toLedgerItemPresentation()"))
        assertTrue(source.contains("presentation.metaLine"))
        assertTrue(source.contains("presentation.amountText"))
        assertFalse(source.contains("\"%.2f\".format"))
    }

    private fun uiFiles(): List<File> = uiRoot.walkTopDown()
        .filter { it.isFile && it.extension == "kt" }
        .toList()

    private fun File.relativePath(): String = relativeTo(uiRoot).invariantSeparatorsPath
}
