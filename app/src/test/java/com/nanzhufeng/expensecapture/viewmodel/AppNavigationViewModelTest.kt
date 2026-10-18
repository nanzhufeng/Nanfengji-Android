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
    fun rootSwipesFollowTabOrderAndStopAtEndsWithoutWrapping() {
        val vm = AppNavigationViewModel(SavedStateHandle())
        vm.swipeRootPage(-1)
        assertEquals(MainTab.HOME, vm.state.value.selectedTab)
        vm.swipeRootPage(1)
        assertEquals(MainTab.LEDGER, vm.state.value.selectedTab)
        vm.swipeRootPage(1)
        assertEquals(MainTab.REPORTS, vm.state.value.selectedTab)
        vm.swipeRootPage(1)
        assertEquals(MainTab.SETTINGS, vm.state.value.selectedTab)
        vm.swipeRootPage(1)
        vm.swipeRootPage(0)
        vm.swipeRootPage(2)
        assertEquals(MainTab.SETTINGS, vm.state.value.selectedTab)
        vm.swipeRootPage(-1)
        assertEquals(MainTab.REPORTS, vm.state.value.selectedTab)
    }

    @Test
    fun rootSwipeCannotLeaveOrDismissAnOpenOverlay() {
        val vm = AppNavigationViewModel(SavedStateHandle())
        vm.selectBottomTab(MainTab.REPORTS)
        vm.openEditor(ExpenseEditorDraft.newManual(1_000L, "外卖聚餐"))
        val before = vm.state.value
        vm.swipeRootPage(-1)
        vm.swipeRootPage(1)
        assertEquals(before, vm.state.value)
    }

    @Test
    fun swipedTabAndLedgerRouteRestoreFromSavedState() {
        val handle = SavedStateHandle()
        val vm = AppNavigationViewModel(handle)
        vm.navigateToHomeSpendingLedger(LedgerDateFilter.WEEK)
        vm.swipeRootPage(1)
        val restored = AppNavigationViewModel(handle).state.value
        assertEquals(MainTab.REPORTS, restored.selectedTab)
        assertEquals(LedgerDateFilter.WEEK, restored.ledgerDateFilter)
        assertEquals(LedgerEntryMode.HOME_SPENDING, restored.ledgerEntryMode)
    }

    @Test
    fun rootSwipeVisitsDoNotAddEntriesToTheSecondaryBackStack() {
        val vm = AppNavigationViewModel(SavedStateHandle())
        repeat(3) { vm.swipeRootPage(1) }
        assertTrue(vm.back())
        assertEquals(MainTab.HOME, vm.state.value.selectedTab)
        assertFalse(vm.back())
    }

    @Test
    fun rootSwipeChangesOnlyTabAndPreservesHomeSpendingRouteOnReturn() {
        val vm = AppNavigationViewModel(SavedStateHandle())
        vm.navigateToHomeSpendingLedger(LedgerDateFilter.MONTH)
        vm.swipeRootPage(1)
        assertEquals(MainTab.REPORTS, vm.state.value.selectedTab)
        vm.swipeRootPage(-1)
        assertEquals(MainTab.LEDGER, vm.state.value.selectedTab)
        assertEquals(LedgerDateFilter.MONTH, vm.state.value.ledgerDateFilter)
        assertEquals(LedgerEntryMode.HOME_SPENDING, vm.state.value.ledgerEntryMode)
    }

    @Test
    fun ledgerSearchReturnsThroughEditorToSearchThenOriginalLedgerRange() {
        val vm = AppNavigationViewModel(SavedStateHandle())
        vm.navigateToHomeSpendingLedger(LedgerDateFilter.MONTH)
        vm.openLedgerSearch()
        vm.openLedgerSearch()
        assertEquals(listOf(AppOverlay.LedgerSearch), vm.state.value.overlays)
        assertFalse(vm.state.value.showMainNavigation)
        vm.openEditor(ExpenseEditorDraft.newManual(1_000L, "外卖聚餐"))
        vm.back()
        assertEquals(AppOverlay.LedgerSearch, vm.state.value.topOverlay)
        vm.back()
        assertNull(vm.state.value.topOverlay)
        assertEquals(MainTab.LEDGER, vm.state.value.selectedTab)
        assertEquals(LedgerDateFilter.MONTH, vm.state.value.ledgerDateFilter)
        assertEquals(LedgerEntryMode.HOME_SPENDING, vm.state.value.ledgerEntryMode)
    }

    @Test
    fun onlyHomeShowsMainNavigationAndSecondaryBackPreservesItsRoute() {
        val viewModel = AppNavigationViewModel(SavedStateHandle())
        assertTrue(viewModel.state.value.showMainNavigation)
        for (destination in listOf(MainTab.LEDGER, MainTab.REPORTS, MainTab.SETTINGS)) {
            viewModel.selectBottomTab(destination)
            assertFalse(viewModel.state.value.showMainNavigation)
            viewModel.openCategoryManager()
            assertFalse(viewModel.state.value.showMainNavigation)
            assertTrue(viewModel.back())
            assertEquals(destination, viewModel.state.value.selectedTab)
            assertFalse(viewModel.state.value.showMainNavigation)
            assertTrue(viewModel.back())
            assertEquals(MainTab.HOME, viewModel.state.value.selectedTab)
            assertTrue(viewModel.state.value.showMainNavigation)
        }
        viewModel.openEditor(ExpenseEditorDraft.newManual(1_000L, "外卖聚餐"))
        assertFalse(viewModel.state.value.showMainNavigation)
    }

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
