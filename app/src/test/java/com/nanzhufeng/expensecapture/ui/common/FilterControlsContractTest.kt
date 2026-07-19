package com.nanzhufeng.expensecapture.ui.common

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FilterControlsContractTest {
    private val filterFile = File(
        "src/main/java/com/nanzhufeng/expensecapture/ui/common/FilterControls.kt"
    )
    private val sectionFile = File(
        "src/main/java/com/nanzhufeng/expensecapture/ui/common/SectionHeader.kt"
    )

    @Test
    fun sharedControlsOwnOnlyPresentationAndCallbacks() {
        assertTrue("必须建立共享筛选表现层", filterFile.isFile)
        val source = filterFile.readText()
        listOf(
            "data class FilterBarItemSpec(",
            "fun FilterBar(",
            "fun FilterBarItem(",
            "fun SelectionSheetOption("
        ).forEach { assertTrue("缺少 $it", source.contains(it)) }
        listOf(
            "ui.capture",
            "ui.analytics",
            "ui.settings",
            "Ledger",
            "ReportRange",
            "ChartMode",
            "SourceType"
        ).forEach { assertFalse("共享层不应依赖 $it", source.contains(it)) }
        assertTrue(source.contains("require(items.size in 1..4)"))
        assertTrue(source.contains("Role.Button"))
        assertTrue(source.contains("TextOverflow.Ellipsis"))
        assertTrue(source.contains("LocalAppSkinTokens.current"))
        assertTrue(source.contains("colors.surface"))
    }

    @Test
    fun sectionHeaderIsAStatelessCommonSurface() {
        assertTrue("必须建立共享分组标题", sectionFile.isFile)
        val source = sectionFile.readText()
        assertTrue(source.contains("fun SectionHeader("))
        assertTrue(source.contains("LocalAppSkinTokens.current"))
        assertFalse(source.contains("remember"))
        assertFalse(source.contains("ViewModel"))
    }
}
