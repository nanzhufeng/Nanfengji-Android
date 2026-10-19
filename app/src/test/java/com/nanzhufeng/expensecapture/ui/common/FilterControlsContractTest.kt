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
        assertTrue(source.contains("colors.controlSurface"))
        val bar = source.substringAfter("fun FilterBar(").substringBefore("@Composable\nfun FilterBarItem(")
        assertTrue("流水与图表应共享紧凑灰色筛选承托板", bar.contains("filterBarPlate(colors.background, colors.textPrimary)"))
        assertFalse("承托板不得用实线边界撞向中央圆球", bar.contains(".border("))
        assertFalse("承托板不得用透明渐隐掩盖中央圆球缺陷", source.contains("background.copy(alpha = 0f)"))
        assertFalse("承托板必须保留清晰实体边界", source.contains("Color.Transparent"))
        assertTrue("承托板底缘必须保持不透明灰色", source.contains("1f to lerp(base, textPrimary, 0.009f)"))
        assertFalse("筛选按钮后方不得恢复高不透明白底", bar.contains("colors.surface.copy(alpha = 0.98f)"))
        assertFalse("筛选承托板不得恢复旧版宽大胶囊", bar.contains("RoundedCornerShape(22.dp)"))
        assertTrue("流水与图表筛选栏必须拥有完全相同的显式高度", source.contains("internal val FilterBarHeight = 41.dp"))
        assertTrue("承托板底部必须为中央按钮保留独立覆盖区域", source.contains("internal val FilterBarPlateBottomPadding = 7.dp"))
        assertTrue("共享筛选栏必须消费统一高度", bar.contains(".height(FilterBarHeight)"))
        assertTrue("按钮与承托板底缘必须保持安全距离", bar.contains("bottom = FilterBarPlateBottomPadding"))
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
