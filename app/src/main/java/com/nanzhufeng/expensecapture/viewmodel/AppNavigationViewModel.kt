package com.nanzhufeng.expensecapture.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.nanzhufeng.expensecapture.domain.ledger.mutation.ExpenseEditorDraft
import com.nanzhufeng.expensecapture.ui.analytics.ReportDrilldown
import com.nanzhufeng.expensecapture.ui.capture.LedgerDateFilter
import com.nanzhufeng.expensecapture.ui.navigation.AppNavigationState
import com.nanzhufeng.expensecapture.ui.navigation.AppOverlay
import com.nanzhufeng.expensecapture.ui.navigation.LedgerEntryMode
import com.nanzhufeng.expensecapture.ui.navigation.MainTab
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AppNavigationViewModel(
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {
    private val mutableState = MutableStateFlow(
        AppNavigationState(
            selectedTab = savedStateHandle.enumValue(TAB_KEY, MainTab.HOME),
            ledgerDateFilter = savedStateHandle.enumValue(LEDGER_FILTER_KEY, LedgerDateFilter.ALL),
            ledgerEntryMode = savedStateHandle.enumValue(LEDGER_ENTRY_MODE_KEY, LedgerEntryMode.GENERIC)
        )
    )
    val state: StateFlow<AppNavigationState> = mutableState.asStateFlow()

    private var nextOverlayInstanceId = 1L

    fun selectBottomTab(tab: MainTab) {
        updateState { current ->
            current.copy(
                selectedTab = tab,
                ledgerDateFilter = if (tab == MainTab.LEDGER) LedgerDateFilter.ALL else current.ledgerDateFilter,
                ledgerEntryMode = if (tab == MainTab.LEDGER) LedgerEntryMode.GENERIC else current.ledgerEntryMode,
                overlays = emptyList()
            )
        }
    }

    /** Swiping is a lateral visit: retain each tab's filters and never dismiss overlays. */
    fun swipeRootPage(direction: Int) {
        if (direction != -1 && direction != 1) return
        updateState { current ->
            val target = MainTab.entries.getOrNull(current.selectedTab.ordinal + direction)
            if (current.overlays.isNotEmpty() || target == null) current
            else current.copy(selectedTab = target)
        }
    }

    fun navigateToLedger(filter: LedgerDateFilter) {
        updateState {
            it.copy(
                selectedTab = MainTab.LEDGER,
                ledgerDateFilter = filter,
                ledgerEntryMode = LedgerEntryMode.GENERIC,
                overlays = emptyList()
            )
        }
    }

    fun updateLedgerDateFilter(filter: LedgerDateFilter) {
        updateState {
            it.copy(
                ledgerDateFilter = filter,
                ledgerEntryMode = LedgerEntryMode.GENERIC
            )
        }
    }

    fun navigateToHomeSpendingLedger(filter: LedgerDateFilter) {
        require(
            filter == LedgerDateFilter.TODAY ||
                filter == LedgerDateFilter.WEEK ||
                filter == LedgerDateFilter.MONTH
        )
        updateState {
            it.copy(
                selectedTab = MainTab.LEDGER,
                ledgerDateFilter = filter,
                ledgerEntryMode = LedgerEntryMode.HOME_SPENDING,
                overlays = emptyList()
            )
        }
    }

    fun openEditor(draft: ExpenseEditorDraft) {
        pushOverlay(AppOverlay.Editor(draft, nextOverlayInstanceId++))
    }

    fun openReportDetail(detail: ReportDrilldown) {
        pushOverlay(AppOverlay.ReportDetail(detail, nextOverlayInstanceId++))
    }

    fun openCategoryManager() = pushSingletonOverlay(AppOverlay.CategoryManager)

    fun openSubscriptionManager() = pushSingletonOverlay(AppOverlay.SubscriptionManager)

    fun openBackupRestore() = pushSingletonOverlay(AppOverlay.BackupRestore)

    fun openLedgerSearch() = pushSingletonOverlay(AppOverlay.LedgerSearch)

    fun openCaptureReviews() = pushSingletonOverlay(AppOverlay.CaptureReviews)

    fun back(): Boolean {
        val current = mutableState.value
        return when {
            current.overlays.isNotEmpty() -> {
                updateState { it.copy(overlays = it.overlays.dropLast(1)) }
                true
            }
            current.selectedTab != MainTab.HOME -> {
                updateState { it.copy(selectedTab = MainTab.HOME) }
                true
            }
            else -> false
        }
    }

    private fun pushSingletonOverlay(overlay: AppOverlay) {
        if (mutableState.value.topOverlay == overlay) return
        pushOverlay(overlay)
    }

    private fun pushOverlay(overlay: AppOverlay) {
        updateState { it.copy(overlays = it.overlays + overlay) }
    }

    private fun updateState(transform: (AppNavigationState) -> AppNavigationState) {
        val next = transform(mutableState.value)
        mutableState.value = next
        savedStateHandle[TAB_KEY] = next.selectedTab.name
        savedStateHandle[LEDGER_FILTER_KEY] = next.ledgerDateFilter.name
        savedStateHandle[LEDGER_ENTRY_MODE_KEY] = next.ledgerEntryMode.name
    }

    private inline fun <reified T : Enum<T>> SavedStateHandle.enumValue(key: String, fallback: T): T {
        val stored = get<String>(key) ?: return fallback
        return enumValues<T>().firstOrNull { it.name == stored } ?: fallback
    }

    private companion object {
        const val TAB_KEY = "app_navigation_tab"
        const val LEDGER_FILTER_KEY = "app_navigation_ledger_filter"
        const val LEDGER_ENTRY_MODE_KEY = "app_navigation_ledger_entry_mode"
    }
}
