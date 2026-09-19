package com.nanzhufeng.expensecapture.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.nanzhufeng.expensecapture.data.repository.LedgerQueryRepository
import com.nanzhufeng.expensecapture.ui.analytics.ReportDrilldown
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/** Keep drilldowns alive below their editor, and cancel every reader when actually popped. */
class ReportDetailSessions(
    private val repository: LedgerQueryRepository,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate
) : ViewModel() {
    private val stores = mutableMapOf<Long, ViewModelStore>()

    fun get(id: Long, detail: ReportDrilldown): ReportDetailViewModel {
        val store = stores.getOrPut(id) { ViewModelStore() }
        return ViewModelProvider(store, object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                ReportDetailViewModel(repository, detail, dispatcher) as T
        })[ReportDetailViewModel::class.java]
    }

    fun retain(ids: Set<Long>) {
        (stores.keys - ids).forEach { stores.remove(it)?.clear() }
    }

    override fun onCleared() { stores.values.forEach(ViewModelStore::clear); stores.clear() }
}
