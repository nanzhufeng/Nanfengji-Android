package com.nanzhufeng.expensecapture.ui.capture

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerSearchInteractionContractTest {
    @Test
    fun independentSearchPageHasPlainSurfaceAndResetsItsOwnScrollOnQueryChange() {
        val source = File(
            "src/main/java/com/nanzhufeng/expensecapture/ui/capture/CapturePanelScreen.kt"
        ).readText().substringAfter("fun LedgerSearchScreen(")
        assertTrue(source.contains("background(colors.entryBackground)"))
        assertTrue(source.contains("LaunchedEffect(state.filters.searchText) { listState.scrollToItem(0) }"))
        assertTrue(source.contains("LedgerSearchField(state.filters.searchText, onQueryChange"))
        assertTrue(!source.contains("AppSkinHeaderArtwork"))
        assertTrue(!source.contains("LedgerHeroHeader"))
        val activity = File("src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt").readText()
        assertTrue(activity.contains("onSearch = navigationViewModel::openLedgerSearch"))
        assertTrue(activity.contains("remember(searchPresent)"))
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
