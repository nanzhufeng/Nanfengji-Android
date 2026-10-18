package com.nanzhufeng.expensecapture.ui.navigation

import com.nanzhufeng.expensecapture.domain.ledger.mutation.ExpenseEditorDraft
import com.nanzhufeng.expensecapture.ui.analytics.ReportDrilldown
import com.nanzhufeng.expensecapture.ui.capture.LedgerDateFilter

enum class MainTab(val label: String) {
    HOME("首页"),
    LEDGER("流水"),
    REPORTS("图表"),
    SETTINGS("设置");

    val saveableKey: String
        get() = "root:$name"
}

enum class LedgerEntryMode {
    GENERIC,
    HOME_SPENDING
}

sealed interface AppOverlay {
    val saveableKey: String

    data class Editor(
        val draft: ExpenseEditorDraft,
        val instanceId: Long
    ) : AppOverlay {
        override val saveableKey: String = "overlay:editor:$instanceId"
    }

    data class ReportDetail(
        val detail: ReportDrilldown,
        val instanceId: Long
    ) : AppOverlay {
        override val saveableKey: String = "overlay:report:$instanceId"
    }

    data object CategoryManager : AppOverlay {
        override val saveableKey: String = "overlay:category-manager"
    }

    data object SubscriptionManager : AppOverlay {
        override val saveableKey: String = "overlay:subscription-manager"
    }

    data object BackupRestore : AppOverlay {
        override val saveableKey: String = "overlay:backup-restore"
    }

    data object LedgerSearch : AppOverlay {
        override val saveableKey: String = "overlay:ledger-search"
    }

    data object CaptureReviews : AppOverlay {
        override val saveableKey: String = "overlay:capture-reviews"
    }
}

data class AppNavigationState(
    val selectedTab: MainTab = MainTab.HOME,
    val ledgerDateFilter: LedgerDateFilter = LedgerDateFilter.ALL,
    val ledgerEntryMode: LedgerEntryMode = LedgerEntryMode.GENERIC,
    val overlays: List<AppOverlay> = emptyList()
) {
    val topOverlay: AppOverlay?
        get() = overlays.lastOrNull()

    val showMainNavigation: Boolean
        get() = selectedTab == MainTab.HOME && overlays.isEmpty()

    val canGoBack: Boolean
        get() = overlays.isNotEmpty() || selectedTab != MainTab.HOME
}
