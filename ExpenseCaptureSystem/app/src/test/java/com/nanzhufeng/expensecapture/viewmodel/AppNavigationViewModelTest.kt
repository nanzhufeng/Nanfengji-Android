package com.nanzhufeng.expensecapture.viewmodel

import androidx.lifecycle.SavedStateHandle
import com.nanzhufeng.expensecapture.domain.ledger.mutation.ExpenseEditorDraft
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerQuery
import com.nanzhufeng.expensecapture.ui.analytics.ReportDrilldown
import com.nanzhufeng.expensecapture.ui.capture.LedgerDateFilter
import com.nanzhufeng.expensecapture.ui.navigation.AppOverlay
import com.nanzhufeng.expensecapture.ui.navigation.LedgerEntryMode
import com.nanzhufeng.expensecapture.ui.navigation.MainTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppNavigationViewModelTest {
    @Test
    fun homeSpendingNavigationKeepsRequestedRangeAndMarksDedicatedEntry() {
        val viewModel = AppNavigationViewModel(SavedStateHandle())

        viewModel.navigateToHomeSpendingLedger(LedgerDateFilter.WEEK)

        assertEquals(MainTab.LEDGER, viewModel.state.value.selectedTab)
        assertEquals(LedgerDateFilter.WEEK, viewModel.state.value.ledgerDateFilter)
        assertEquals(LedgerEntryMode.HOME_SPENDING, viewModel.state.value.ledgerEntryMode)
    }

    @Test
    fun homeSpendingNavigationSupportsTheCurrentMonthDetailEntry() {
        val viewModel = AppNavigationViewModel(SavedStateHandle()).apply {
            navigateToHomeSpendingLedger(LedgerDateFilter.MONTH)
        }

        assertEquals(MainTab.LEDGER, viewModel.state.value.selectedTab)
        assertEquals(LedgerDateFilter.MONTH, viewModel.state.value.ledgerDateFilter)
        assertEquals(LedgerEntryMode.HOME_SPENDING, viewModel.state.value.ledgerEntryMode)
    }

    @Test(expected = IllegalArgumentException::class)
    fun homeSpendingNavigationRejectsTheYearSummaryRange() {
        AppNavigationViewModel(SavedStateHandle())
            .navigateToHomeSpendingLedger(LedgerDateFilter.YEAR)
    }

    @Test
    fun savedStateRestoresHomeSpendingEntryIntent() {
        val handle = SavedStateHandle()
        AppNavigationViewModel(handle).navigateToHomeSpendingLedger(LedgerDateFilter.TODAY)

        val restored = AppNavigationViewModel(handle)

        assertEquals(LedgerEntryMode.HOME_SPENDING, restored.state.value.ledgerEntryMode)
        assertEquals(LedgerDateFilter.TODAY, restored.state.value.ledgerDateFilter)
    }

    @Test
    fun stackedOverlaysReturnInLastInFirstOutOrder() {
        val viewModel = AppNavigationViewModel(SavedStateHandle())
        val editorDraft = ExpenseEditorDraft.newManual(now = 1_000L, l2Category = "外卖聚餐")
        viewModel.openReportDetail(ReportDrilldown("饮食", LedgerQuery()))
        viewModel.openEditor(editorDraft)
        viewModel.openCategoryManager()

        assertEquals(AppOverlay.CategoryManager, viewModel.state.value.topOverlay)
        assertTrue(viewModel.back())
        assertTrue(viewModel.state.value.topOverlay is AppOverlay.Editor)
        assertTrue(viewModel.back())
        assertTrue(viewModel.state.value.topOverlay is AppOverlay.ReportDetail)
        assertTrue(viewModel.back())
        assertNull(viewModel.state.value.topOverlay)
    }

    @Test
    fun systemBackFromRootTabReturnsHomeWithoutResettingSourceParameters() {
        val viewModel = AppNavigationViewModel(SavedStateHandle())
        viewModel.navigateToLedger(LedgerDateFilter.CUSTOM)

        assertTrue(viewModel.back())

        assertEquals(MainTab.HOME, viewModel.state.value.selectedTab)
        assertEquals(LedgerDateFilter.CUSTOM, viewModel.state.value.ledgerDateFilter)
        assertFalse(viewModel.back())
    }

    @Test
    fun bottomLedgerSelectionClearsOverlaysAndResetsLedgerDateFilter() {
        val viewModel = AppNavigationViewModel(SavedStateHandle())
        viewModel.navigateToLedger(LedgerDateFilter.CUSTOM)
        viewModel.openEditor(ExpenseEditorDraft.newManual(1_000L, "外卖聚餐"))

        viewModel.selectBottomTab(MainTab.LEDGER)

        assertEquals(MainTab.LEDGER, viewModel.state.value.selectedTab)
        assertEquals(LedgerDateFilter.ALL, viewModel.state.value.ledgerDateFilter)
        assertTrue(viewModel.state.value.overlays.isEmpty())
    }

    @Test
    fun businessNavigationToLedgerKeepsRequestedFilterAndClosesOverlayStack() {
        val viewModel = AppNavigationViewModel(SavedStateHandle())
        viewModel.openSubscriptionManager()

        viewModel.navigateToLedger(LedgerDateFilter.MONTH)

        assertEquals(MainTab.LEDGER, viewModel.state.value.selectedTab)
        assertEquals(LedgerDateFilter.MONTH, viewModel.state.value.ledgerDateFilter)
        assertTrue(viewModel.state.value.overlays.isEmpty())
    }

    @Test
    fun savedStateRestoresRootTabAndLedgerFilterButNotTransientOverlays() {
        val handle = SavedStateHandle()
        val first = AppNavigationViewModel(handle)
        first.navigateToLedger(LedgerDateFilter.YEAR)
        first.openBackupRestore()

        val restored = AppNavigationViewModel(handle)

        assertEquals(MainTab.LEDGER, restored.state.value.selectedTab)
        assertEquals(LedgerDateFilter.YEAR, restored.state.value.ledgerDateFilter)
        assertTrue(restored.state.value.overlays.isEmpty())
    }

    @Test
    fun captureReviewOverlayIsSingletonAndBackOnlyClosesIt() {
        val viewModel = AppNavigationViewModel(SavedStateHandle())
        viewModel.openCaptureReviews()
        viewModel.openCaptureReviews()

        assertEquals(AppOverlay.CaptureReviews, viewModel.state.value.topOverlay)
        assertEquals(1, viewModel.state.value.overlays.size)
        assertTrue(viewModel.back())
        assertNull(viewModel.state.value.topOverlay)
    }
}
