package com.nanzhufeng.expensecapture.architecture

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerQueryBoundaryContractTest {
    private val projectRoot = File(".").canonicalFile.parentFile
    private val sourceRoot = File("src/main/java/com/nanzhufeng/expensecapture")

    @Test
    fun applicationRegistersOneLedgerQueryRepositoryOwner() {
        val application = File(sourceRoot, "ExpenseCaptureApplication.kt").readText()

        assertTrue(application.contains("lateinit var ledgerQueries: LedgerQueryRepository"))
        assertEquals(
            1,
            Regex(Regex.escape("RoomLedgerQueryRepository(")).findAll(application).count()
        )
        assertTrue(application.contains("expenseDao = database.expenseDao()"))
    }

    @Test
    fun uiAndViewModelsDoNotImportDaosOrTheDatabase() {
        val forbiddenImports = listOf("ui", "viewmodel").flatMap { layer -> importsUnder(layer) }
            .filter { (_, imported) ->
                imported.endsWith("Dao") || imported.endsWith("AppDatabase") ||
                    imported.contains(".data.db.AppDatabase")
            }

        assertTrue("read UI reaches persistence: $forbiddenImports", forbiddenImports.isEmpty())
    }

    @Test
    fun unboundedExpenseStreamIsAbsentFromProductionSources() {
        val users = sourceRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .filter { it.readText().contains("observeExpenses()") }
            .map { it.relativeTo(sourceRoot).invariantSeparatorsPath }
            .toSet()

        assertTrue("unbounded expense stream remains in: $users", users.isEmpty())
        assertFalse(
            File(sourceRoot, "data/db/ExpenseDao.kt").readText()
                .contains("fun observeAll(): Flow<List<ExpenseEntity>>")
        )
        val captureSource = File(sourceRoot, "viewmodel/CapturePanelViewModel.kt").readText()
        assertFalse(captureSource.contains("val expenses: List<ExpenseEntity>"))
        assertFalse(captureSource.contains("val nonExpenseEvents: List<ExpenseEntity>"))
    }

    @Test
    fun governanceRegistersTheReadOwnerAndBoundedQueryContract() {
        val governance = File(projectRoot, "docs/architecture-governance.md").readText()
        val readOwners = governance.lineSequence()
            .filter { it.startsWith("| 统一读取 |") }
            .toList()

        assertEquals("governance must register exactly one read owner", 1, readOwners.size)
        val readOwner = readOwners.single()
        assertTrue(readOwner.contains("[LedgerQueryRepository]"))
        assertTrue(readOwner.contains("data/repository/LedgerQueryRepository.kt"))
        assertTrue("the public read contract must remain bounded", readOwner.contains("有界"))
    }

    private fun importsUnder(layer: String): List<Pair<String, String>> {
        val layerRoot = File(sourceRoot, layer)
        return layerRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .flatMap { file ->
                file.readLines().asSequence()
                    .mapNotNull { line -> Regex("^import\\s+([^\\s]+)").find(line)?.groupValues?.get(1) }
                    .map { imported -> file.relativeTo(sourceRoot).invariantSeparatorsPath to imported }
            }
            .toList()
    }
}
