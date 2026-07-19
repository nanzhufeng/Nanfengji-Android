package com.nanzhufeng.expensecapture.architecture

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModuleDependencyBoundaryContractTest {
    private val projectRoot = File(".").canonicalFile.parentFile
    private val sourceRoot = File("src/main/java/com/nanzhufeng/expensecapture")

    @Test
    fun moduleDecisionIsEvidenceBackedAndDoesNotCreateShellModules() {
        val settings = File(projectRoot, "settings.gradle.kts").readText()
        val evaluation = File(projectRoot, "docs/physical-module-evaluation.md")

        assertEquals(listOf(":app"), Regex("include\\(\"([^\"]+)\"\\)").findAll(settings).map { it.groupValues[1] }.toList())
        assertTrue("missing physical module evaluation", evaluation.isFile)
        val text = evaluation.readText()
        assertTrue(text.contains("本轮决策：暂不拆分 Gradle 模块"))
        assertTrue(text.contains("复评门槛"))
    }

    @Test
    fun dataLayerDoesNotDependOnPresentationOrAndroidCompositionRoot() {
        val offenders = importsUnder("data").filter { (_, imported) ->
            imported.startsWith("com.nanzhufeng.expensecapture.ui.") ||
                imported.startsWith("com.nanzhufeng.expensecapture.viewmodel.") ||
                imported == "com.nanzhufeng.expensecapture.MainActivity"
        }

        assertTrue("data presentation dependencies: $offenders", offenders.isEmpty())
    }

    @Test
    fun domainDependencyDebtCannotGrow() {
        val allowedDataImports = setOf(
            "domain/finance/Money.kt" to "com.nanzhufeng.expensecapture.data.db.ExpenseEntity",
            "domain/ledger/LedgerRemarkPolicy.kt" to "com.nanzhufeng.expensecapture.data.db.ExpenseEntity"
        )
        val imports = importsUnder("domain")
        val forbiddenPresentation = imports.filter { (_, imported) ->
            imported.startsWith("com.nanzhufeng.expensecapture.ui.") ||
                imported.startsWith("com.nanzhufeng.expensecapture.viewmodel.")
        }
        val dataDebt = imports.filter { (_, imported) -> imported.startsWith("com.nanzhufeng.expensecapture.data.") }.toSet()

        assertTrue("domain presentation dependencies: $forbiddenPresentation", forbiddenPresentation.isEmpty())
        assertEquals(allowedDataImports, dataDebt)
    }

    @Test
    fun uiDoesNotReachIntoDaosOrConcreteRoomImplementations() {
        val forbidden = Regex("(?:Dao|Database|Room[A-Z].*|RepositoryImpl)$")
        val offenders = importsUnder("ui").filter { (_, imported) ->
            imported.startsWith("com.nanzhufeng.expensecapture.data.") &&
                forbidden.containsMatchIn(imported.substringAfterLast('.'))
        }

        assertFalse("ui implementation dependencies: $offenders", offenders.isNotEmpty())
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
