package com.nanzhufeng.expensecapture.architecture

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppNavigationBoundaryContractTest {
    private val sourceRoot = File("src/main/java/com/nanzhufeng/expensecapture")
    private val mainActivity = File(sourceRoot, "MainActivity.kt")

    @Test
    fun mainActivityDoesNotOwnParallelNavigationFlags() {
        val source = mainActivity.readText()
        val forbiddenDeclarations = Regex(
            "var\\s+(selectedTab|ledgerDateFilter|editingExpense|reportDetail|" +
                "categoryManagerOpen|subscriptionManagerOpen|backupRestoreOpen)\\s+by"
        )

        assertFalse("parallel navigation state found", forbiddenDeclarations.containsMatchIn(source))
    }

    @Test
    fun mainActivityRendersFromNavigationStateAndRoutesActionsThroughOwner() {
        val source = mainActivity.readText()
        listOf(
            "when (val topOverlay = navigationState.topOverlay)",
            "navigationStateHolder.SaveableStateProvider",
            "navigationViewModel.selectBottomTab(tab)",
            "navigationViewModel.navigateToLedger",
            "navigationViewModel.openEditor",
            "navigationViewModel::openReportDetail",
            "navigationViewModel.openBackupRestore"
        ).forEach { expected -> assertTrue("missing navigation owner call: $expected", source.contains(expected)) }
    }

    @Test
    fun navigationStateHasOneMutableProductionOwner() {
        val owners = sourceRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .filter { it.readText().contains("MutableStateFlow(") && it.readText().contains("AppNavigationState(") }
            .map { it.relativeTo(sourceRoot).invariantSeparatorsPath }
            .toList()

        assertEquals(listOf("viewmodel/AppNavigationViewModel.kt"), owners)
    }
}
