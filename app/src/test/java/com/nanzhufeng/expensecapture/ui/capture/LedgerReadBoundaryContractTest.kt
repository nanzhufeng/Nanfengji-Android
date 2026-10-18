package com.nanzhufeng.expensecapture.ui.capture

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerReadBoundaryContractTest {
    private val screenSource = File(
        "src/main/java/com/nanzhufeng/expensecapture/ui/capture/CapturePanelScreen.kt"
    ).readText()
    private val activitySource = File(
        "src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt"
    ).readText()

    @Test
    fun ledgerScreenConsumesStructuredBoundedState() {
        assertTrue(screenSource.contains("state: LedgerUiState"))
        assertTrue(screenSource.contains("state.window.items"))
        assertTrue(screenSource.contains("已加载 ${'$'}{state.window.items.size} 笔"))
        assertFalse(screenSource.contains("visible = state.groups.sumOf"))
        assertFalse(screenSource.contains("state.expenses"))
        assertFalse(screenSource.contains("state.nonExpenseEvents"))
        assertFalse(screenSource.contains(".distinctBy { it.id }"))
        assertFalse(screenSource.contains("buildLedgerGroups("))
    }

    @Test
    fun activityUsesTheSingleLedgerQueryOwnerAndKeepsMutationCallbacks() {
        assertTrue(activitySource.contains("LedgerViewModel(app.ledgerQueries,"))
        assertTrue(activitySource.contains("ledgerViewModel.setSummaryActive("))
        assertTrue(activitySource.contains("ledgerViewModel::loadMore"))
        assertTrue(activitySource.contains("viewModel.duplicateExpense"))
        assertTrue(activitySource.contains("viewModel.markRefund"))
        assertTrue(activitySource.contains("viewModel.deleteExpense"))
    }
}
