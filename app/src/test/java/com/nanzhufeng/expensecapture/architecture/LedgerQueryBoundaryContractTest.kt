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
        assertTrue(application.contains("RoomLedgerQueryRepository(database.expenseDao())"))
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
    fun governanceRegistersTheReadOwnerAndMigrationState() {
        val governance = File(projectRoot, "docs/architecture-governance.md").readText()

        assertTrue(governance.contains("流水只读查询、汇总和分桶"))
        assertTrue(governance.contains("LedgerQueryRepository"))
        assertTrue(governance.contains("B4 已统一"))
        assertTrue(governance.contains("实体窗口上限为 300"))
        assertFalse(governance.contains("B0 已建立，页面迁移中"))
        assertFalse(governance.contains("页面直接访问 `ExpenseDao`"))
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
