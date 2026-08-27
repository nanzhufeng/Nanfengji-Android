package com.nanzhufeng.expensecapture.ui.capture

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerSearchInteractionContractTest {
    @Test
    fun searchResetsTheOldExpansionBeforeApplyingTheNewQuery() {
        val source = File(
            "src/main/java/com/nanzhufeng/expensecapture/ui/capture/CapturePanelScreen.kt"
        ).readText()
        val searchBinding = source.substringAfter("LedgerSearchField(")
            .substringBefore("LazyColumn(")

        assertTrue(searchBinding.contains("resetExpansion()"))
        assertTrue(searchBinding.indexOf("resetExpansion()") < searchBinding.indexOf("onSearchQueryChange(query)"))
        assertTrue(searchBinding.contains("listState.scrollToItem(0)"))
        assertTrue(searchBinding.indexOf("listState.scrollToItem(0)") < searchBinding.indexOf("onSearchQueryChange(query)"))
    }

    @Test
    fun searchUsesOneCrossGroupPaginatedResultListWithTruthfulCounts() {
        val source = File(
            "src/main/java/com/nanzhufeng/expensecapture/ui/capture/CapturePanelScreen.kt"
        ).readText()

        assertTrue(source.contains("val isSearchResults ="))
        assertTrue(source.contains("searchResultContent("))
        assertTrue(source.contains("找到 \${state.summary.recordCount} 笔"))
        assertTrue(source.contains("继续下滑查看更多"))
        assertTrue(source.contains("key = \"search-page-state\""))
    }
}
