package com.nanzhufeng.expensecapture.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nanzhufeng.expensecapture.data.repository.CategoryRepository
import com.nanzhufeng.expensecapture.data.repository.ManagedCategoryGroup
import com.nanzhufeng.expensecapture.domain.model.CategoryCatalog
import com.nanzhufeng.expensecapture.domain.model.L1Category
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CategoryManagerUiState(
    val groups: List<ManagedCategoryGroup> = emptyList(),
    val enabledGroups: List<ManagedCategoryGroup> = emptyList(),
    val selectedL1: L1Category = L1Category.FOOD,
    val message: String? = null
) {
    val selectedGroup: ManagedCategoryGroup?
        get() = groups.firstOrNull { it.l1 == selectedL1 }
}

class CategoryManagerViewModel(
    private val repository: CategoryRepository
) : ViewModel() {
    private val selectedL1 = MutableStateFlow(L1Category.FOOD)
    private val message = MutableStateFlow<String?>(null)

    val uiState = combine(
        repository.observeAllGroups(),
        repository.observeEnabledGroups(),
        selectedL1,
        message
    ) { groups, enabledGroups, selected, currentMessage ->
        CategoryManagerUiState(
            groups = groups,
            enabledGroups = enabledGroups.ifEmpty { defaultGroups() },
            selectedL1 = selected,
            message = currentMessage
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CategoryManagerUiState())

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
        }
    }

    fun selectL1(l1: L1Category) {
        selectedL1.value = l1
    }

    fun addL2(l1: L1Category, name: String) {
        launchAction("已新增分类") {
            repository.addL2(l1, name)
        }
    }

    fun addL1(name: String) {
        launchAction("已新增一级分类") { selectedL1.value = repository.addL1(name) }
    }

    fun renameL1(l1: L1Category, name: String) {
        launchAction("已修改一级分类") { repository.renameL1(l1, name) }
    }

    fun renameL2(key: String, name: String) {
        launchAction("已修改分类") {
            repository.renameL2(key, name)
        }
    }

    fun disableL2(key: String) {
        launchAction("已删除分类") {
            repository.disableL2(key)
        }
    }

    fun restoreDefaults() {
        launchAction("已恢复默认分类") {
            repository.restoreDefaults()
        }
    }

    fun clearMessage() {
        message.value = null
    }

    private fun launchAction(successMessage: String, action: suspend () -> Unit) {
        viewModelScope.launch {
            message.value = runCatching {
                action()
                successMessage
            }.getOrElse { error ->
                error.message ?: "操作失败"
            }
        }
    }

    private fun defaultGroups(): List<ManagedCategoryGroup> =
        CategoryCatalog.expenseL1Categories.map { l1 ->
            ManagedCategoryGroup(
                l1 = l1,
                label = l1.label,
                l2Options = CategoryCatalog.l2OptionsFor(l1).mapIndexed { index, name ->
                    com.nanzhufeng.expensecapture.data.repository.ManagedL2Category(
                        key = "default:$index",
                        name = name,
                        builtIn = true,
                        enabled = true
                    )
                }
            )
        }
}
