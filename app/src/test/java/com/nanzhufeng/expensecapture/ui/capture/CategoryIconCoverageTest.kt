package com.nanzhufeng.expensecapture.ui.capture

import com.nanzhufeng.expensecapture.domain.model.CategoryCatalog
import com.nanzhufeng.expensecapture.domain.model.L1Category
import org.junit.Assert.*
import org.junit.Test

class CategoryIconCoverageTest {
    @Test fun everyFinanceOptionHasItsOwnMeaningfulIcon() {
        val icons = listOf("投资亏损", "赔偿罚款", "缴税", "贷款")
            .map { secondaryCategoryPresentation(L1Category.FINANCE, it).icon }
        assertFalse("Finance must never render an ellipsis placeholder", FlatIconKind.OTHER in icons)
        assertEquals("Each finance action must be visually distinct", 4, icons.toSet().size)
    }

    @Test fun entireExpenseAndIncomeDirectoryHasNoPlaceholderOrRepeatedIcon() {
        val choices = CategoryCatalog.expenseL2Options.flatMap { (l1, names) -> names.map { l1 to it } } +
            CategoryCatalog.incomeGroups.values.flatten().map { L1Category.INCOME to it }
        val rendered = choices.map { (l1, name) -> secondaryCategoryPresentation(l1, name).icon }
        assertFalse("Every named built-in option needs a designed icon", FlatIconKind.OTHER in rendered)
        assertEquals("Different built-in categories must not share a glyph", choices.size, rendered.toSet().size)
    }

    @Test fun primaryAndSecondaryArtworkIsDistinctAtTheActualRendererBoundary() {
        val secondary = CategoryCatalog.expenseL2Options.flatMap { (l1, names) ->
            names.map { secondaryCategoryPresentation(l1, it).icon }
        } + CategoryCatalog.incomeGroups.values.flatten().map { iconKindForIncome(it) }
        val primary = (CategoryCatalog.expenseL1Categories + L1Category.INCOME).map(::primaryCategoryIcon)
        val incomeGroups = CategoryCatalog.incomeGroups.keys.map { iconKindForOption(it) }
        val all = primary + secondary + incomeGroups
        val fingerprints = all.map { kind ->
            when {
                brandIconResource(kind) != null -> "brand:${brandIconResource(kind)}"
                kind == FlatIconKind.FRUIT -> "vector:category_snack_fruit"
                else -> {
                    val vector = requireNotNull(flatIconImage(kind))
                    fun paths(group: androidx.compose.ui.graphics.vector.VectorGroup): String =
                        (0 until group.size).joinToString("|") { i ->
                            when (val node = group[i]) {
                                is androidx.compose.ui.graphics.vector.VectorPath -> node.pathData.toString()
                                is androidx.compose.ui.graphics.vector.VectorGroup -> paths(node)
                            }
                        }
                    paths(vector.root)
                }
            }
        }
        val repeated = fingerprints.withIndex().groupBy { it.value }.values.filter { it.size > 1 }
            .map { matches -> matches.map { all[it.index] } }
        assertEquals("Different enum names must not conceal the same drawn paths: $repeated", emptyList<List<FlatIconKind>>(), repeated)
    }

    @Test fun exactCategoryIdentityWinsOverBroadWordsAndLegacyNamesStayConsistent() {
        assertEquals(FlatIconKind.GROUP_MEAL, iconKindForCategorySummary(L1Category.FOOD, "外卖聚餐"))
        assertEquals(FlatIconKind.MEDICINE, iconKindForCategorySummary(L1Category.HEALTH, "药品"))
        assertEquals(FlatIconKind.ORGANIZATION, iconKindForCategorySummary(L1Category.SOCIAL, "组织会费"))
        assertEquals(FlatIconKind.NETWORK_SERVICE, iconKindForCategorySummary(L1Category.DIGITAL_SERVICE, "网络服务"))
        assertEquals(FlatIconKind.MEMBER_CARD, iconKindForCategorySummary(L1Category.MEMBERSHIP, "其他会员"))
        assertEquals(FlatIconKind.FINANCE, iconKindForCategorySummary(L1Category.FINANCE, "自建项目"))
    }
}
