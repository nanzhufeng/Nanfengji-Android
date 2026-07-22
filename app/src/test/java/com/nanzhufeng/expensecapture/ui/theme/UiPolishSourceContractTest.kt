package com.nanzhufeng.expensecapture.ui.theme

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UiPolishSourceContractTest {
    private fun source(path: String) = File(path).readText()

    @Test
    fun lightThemeExplicitlyUsesDarkStatusBarIcons() {
        val theme = source("src/main/res/values/themes.xml")
        assertTrue(theme.contains("<item name=\"android:windowLightStatusBar\">true</item>"))
        assertTrue(theme.contains("<item name=\"android:statusBarColor\">@android:color/transparent</item>"))
    }

    @Test
    fun dateSheetWrapsItsContentInsteadOfFillingTheScreen() {
        val editor = source("src/main/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseEditScreen.kt")
        val dateSheet = editor.substringAfter("private fun DatePickerSheet(").substringBefore("enum class FlatIconKind")
        assertFalse(dateSheet.contains(".fillMaxHeight()"))
        assertTrue(editor.contains("if (sheet == EditSheet.DATE)"))
    }

    @Test
    fun dateSheetUsesPrefilledHourMinuteSecondWheelsInsteadOfManualTyping() {
        val editor = source("src/main/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseEditScreen.kt")
        val dateSheet = editor.substringAfter("private fun DatePickerSheet(").substringBefore("enum class FlatIconKind")

        assertTrue(dateSheet.contains("TimeWheelPicker("))
        assertTrue(dateSheet.contains("LazyColumn("))
        assertTrue(dateSheet.contains("rememberSnapFlingBehavior("))
        assertTrue(dateSheet.contains("TimeWheelSelectionBand("))
        assertTrue(dateSheet.contains("Brush.verticalGradient("))
        assertTrue(dateSheet.contains("listState.isScrollInProgress"))
        assertFalse(dateSheet.contains("NumberPicker"))
        assertFalse(dateSheet.contains("上下滑动选择时、分、秒"))
        assertFalse(dateSheet.contains("OutlinedTextField("))
        assertFalse(dateSheet.contains("时间（HH:mm:ss）"))
    }

    @Test
    fun emptyLedgerAndChartsOfferTheCreateEntryAction() {
        val ledger = source("src/main/java/com/nanzhufeng/expensecapture/ui/capture/CapturePanelScreen.kt")
        val charts = source("src/main/java/com/nanzhufeng/expensecapture/ui/analytics/SimpleCharts.kt")
        assertTrue(ledger.contains("onCreateExpense"))
        assertTrue(charts.contains("onCreateExpense"))
        assertTrue(ledger.contains("记一笔"))
        assertTrue(charts.contains("记一笔"))
    }

    @Test
    fun ledgerUsesSpendingAsThePrimaryMetricAndUniformBrightGroupCards() {
        val ledger = source("src/main/java/com/nanzhufeng/expensecapture/ui/capture/CapturePanelScreen.kt")
        val expenseCard = source("src/main/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseCard.kt")
        val summary = ledger.substringAfter("private fun LedgerSummaryHeader(").substringBefore("private fun LedgerGroupCard(")
        val groupCard = ledger.substringAfter("private fun LedgerGroupCard(").substringBefore("private fun DaySectionHeader(")

        assertTrue(summary.contains("折算支出"))
        assertTrue(summary.contains("MoneyText.cny(expense)"))
        assertTrue(groupCard.contains("支出 ${'$'}{MoneyText.plain(group.expense)}"))
        assertTrue(groupCard.contains("val timeAccent = colors.primaryAccent"))
        assertTrue(groupCard.contains("val expenseAccent = colors.secondaryAccent"))
        assertTrue(groupCard.contains("Brush.verticalGradient"))
        assertTrue(groupCard.contains("softLayerShadow"))
        assertTrue(expenseCard.contains("expense.eventType == EventType.INCOME"))
        assertTrue(expenseCard.contains("colors.secondaryAccent"))
        assertTrue(expenseCard.contains("useIntrinsicPalette = false"))
        assertFalse(expenseCard.contains("categoryAccent(presentation.category.l1)"))
        assertFalse(groupCard.contains("结余 ${'$'}{MoneyText.plain(group.income - group.expense)}"))
    }

    @Test
    fun imageReviewUsesPrefilledDateAndWheelTimeInsteadOfFormattedTyping() {
        val review = source("src/main/java/com/nanzhufeng/expensecapture/ui/settings/ImageImportReviewScreen.kt")
        assertTrue(review.contains("AppDatePickerHost("))
        assertTrue(review.contains("showAppDatePicker("))
        assertTrue(review.contains("TimeWheelPicker("))
        assertTrue(review.contains("selectedDateEpochDay"))
        assertFalse(review.contains("placeholder = \"HH:mm\""))
    }

    @Test
    fun skinPickerBringsTheCurrentSkinIntoViewAndUsesReadableStatusColor() {
        val picker = source("src/main/java/com/nanzhufeng/expensecapture/ui/settings/AppSkinPicker.kt")
        assertTrue(picker.contains("rememberPagerState(initialPage = initialPage)"))
        assertTrue(picker.contains("VerticalPager("))
        assertTrue(picker.contains("accessiblePreferredColor("))
    }

    @Test
    fun expenseCategoryPickerUsesReadableHierarchyAndDistinctOptionColors() {
        val editor = source("src/main/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseEditScreen.kt")
        val picker = editor.substringAfter("private fun ExpenseCategoryPicker(")
            .substringBefore("private data class IconTileSpec")
        val rail = editor.substringAfter("private fun <T> CategoryRail(")
            .substringBefore("@OptIn(ExperimentalLayoutApi::class)", "")

        assertTrue(picker.contains("CategoryOptionGrid("))
        assertFalse(picker.contains("if (category == L1Category.MEMBERSHIP)"))
        assertFalse(editor.contains("selectedQuickLabel"))
        assertFalse(editor.contains("onQuickMembership"))
        assertTrue(editor.contains("items.chunked(columns)"))
        assertTrue(editor.contains("categoryGridColumnsFor(LocalDensity.current.fontScale)"))
        assertTrue(editor.contains("horizontalArrangement = Arrangement.spacedBy(12.dp)"))
        assertTrue(editor.contains("Box(\n                        modifier = Modifier.weight(1f)"))
        assertTrue(editor.contains("repeat(columns - rowItems.size) { Spacer(Modifier.weight(1f)) }"))
        assertTrue(editor.contains(".size(82.dp)"))
        assertTrue(editor.contains("elevation = if (item.selected) 5.dp else 2.dp"))
        assertFalse(editor.contains("CategoryOptionTile(item = item, modifier = Modifier.weight(1f))"))
        assertTrue(picker.contains("CategorySelectionHeader"))
        assertTrue(editor.contains(".height(38.dp)"))
        assertTrue(picker.contains("iconPrimaryColor"))
        assertTrue(rail.contains(".width(58.dp)"))
        assertTrue(rail.contains("bottom = 16.dp"))
        assertTrue(rail.contains("softLayerShadow"))
        assertTrue(editor.contains("softWrap = false"))
        assertTrue(editor.contains("maxLines = 1"))
        assertTrue(editor.contains("Brush.verticalGradient"))
        assertFalse(editor.contains("已智能选择 ·"))
    }

    @Test
    fun pieChartUsesAThreeDimensionalRingInsteadOfAFlatFilledPie() {
        val charts = source("src/main/java/com/nanzhufeng/expensecapture/ui/analytics/SimpleCharts.kt")
        val donut = charts.substringAfter("fun DonutChart(").substringBefore("private data class PieSegment")

        assertTrue(donut.contains("Brush.radialGradient"))
        assertTrue(donut.contains("Brush.sweepGradient"))
        assertTrue(donut.contains("val outerHighlightWidth"))
        assertTrue(donut.contains("沿完整外圆周添加一圈细长高光"))
        assertTrue(donut.contains("val contactShadowY"))
        assertTrue(donut.contains("val centerDiskBase"))
        assertTrue(donut.contains("val centerDiskCore"))
        assertTrue(donut.contains("val centerDiskGlow"))
        assertTrue(donut.contains("val centerDiskTransition"))
        assertTrue(donut.contains("val centerDiskEdgeSoft"))
        assertTrue(donut.contains("val centerDiskEdgeMid"))
        assertTrue(donut.contains("val centerDiskEdgeDeep"))
        assertTrue(donut.contains("lerp(colors.surface, colors.surfaceRaised, 0.38f)"))
        assertTrue(donut.contains("lerp(centerDiskBase, Color.White, 0.34f)"))
        assertTrue(donut.contains("lerp(centerDiskBase, colors.textPrimary, 0.118f)"))
        assertTrue(donut.contains("0.18f to lerp(centerDiskCore, centerDiskGlow, 0.44f)"))
        assertTrue(donut.contains("0.36f to centerDiskGlow"))
        assertTrue(donut.contains("0.54f to centerDiskTransition"))
        assertTrue(donut.contains("0.68f to centerDiskBase"))
        assertTrue(donut.contains("0.87f to centerDiskEdgeSoft"))
        assertTrue(donut.contains("0.94f to centerDiskEdgeMid"))
        assertFalse(donut.contains("val centerDiskCore = Color.White"))
        assertFalse(donut.contains("centerDiskBase = selectedColor"))
        assertTrue(donut.contains("innerRadius + 1.5.dp.toPx()"))
        assertFalse(donut.contains("sphereShadowCenter"))
        assertTrue(donut.contains("rows = rows.take(9)"))
        assertTrue(donut.contains("val selectionEmphasis"))
        assertTrue(donut.contains("targetValue = 0.32f"))
        assertTrue(donut.contains("outerRadius - 5.dp.toPx()"))
        assertTrue(donut.contains("Spring.DampingRatioMediumBouncy"))
        assertTrue(donut.contains("val selectedExpansion"))
        assertTrue(donut.contains("segmentRingWidth"))
        assertFalse(donut.contains("drawOval"))
        assertFalse(donut.contains("diskRadius * 0.34f"))
        assertFalse(donut.contains("diskRadius * 0.38f"))
        assertTrue(donut.contains("useCenter = false"))
        assertTrue(donut.contains("val ringWidth"))
        assertTrue(donut.contains("size(136.dp)"))
        assertFalse(donut.contains("Brush.verticalGradient"))
        assertFalse(donut.contains("Brush.linearGradient"))
        assertFalse(donut.contains("Stroke(width = 1.5.dp.toPx())"))
        assertFalse(donut.contains("useCenter = true"))
        assertFalse(donut.contains("val depthLayers = 9"))
        assertFalse(donut.contains("clipRect"))
        assertFalse(donut.contains("bodyLayers"))
        assertFalse(donut.contains("glassDepth"))
    }

    @Test
    fun modalScrimsAreNeutralAndEntrySheetBlursTheBackground() {
        val skin = source("src/main/java/com/nanzhufeng/expensecapture/ui/theme/AppSkin.kt")
        val editor = source("src/main/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseEditScreen.kt")
        val fileFeedback = source("src/main/java/com/nanzhufeng/expensecapture/ui/common/FileOperationFeedback.kt")

        assertTrue(skin.contains("scrim = Color(0xFF303236).copy(alpha = 0.42f)"))
        assertFalse(skin.contains("scrim = heavySurface"))
        assertTrue(editor.contains("colors.scrim.copy(alpha = 0.38f * sheetBackdropProgress)"))
        assertFalse(editor.contains("Color(0xFF303236).copy(alpha = 0.38f * sheetBackdropProgress)"))
        assertTrue(editor.contains("animateFloatAsState"))
        assertTrue(editor.contains("radius = sheetBackdropBlur"))
        assertTrue(editor.contains("fadeOut(animationSpec = tween(140"))
        assertTrue(editor.contains("delay(140)"))
        assertTrue(editor.contains("val sheetBackdropBlur = 1.dp * sheetBackdropProgress"))
        assertTrue(fileFeedback.contains("return blur(radius = 1.dp * progress)"))
        assertTrue(fileFeedback.contains("MODAL_SCRIM_MAX_ALPHA = 0.38f"))
        assertTrue(fileFeedback.contains("ModalBackdropScrim(backdropProgress)"))
        assertFalse(fileFeedback.contains("addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)"))
        assertFalse(fileFeedback.contains("radius = 9.dp * backdropProgress"))
    }

    @Test
    fun zeroAmountKeepsSaveDisabledWithoutRedundantInstruction() {
        val editor = source("src/main/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseEditScreen.kt")
        assertTrue(editor.contains("enabled = canSave"))
        assertFalse(editor.contains("输入大于 0 的金额后即可保存"))
    }

    @Test
    fun chartsAndSettingsDoNotRepeatHelperCopyUnderOutsideHeadings() {
        val analytics = source("src/main/java/com/nanzhufeng/expensecapture/ui/analytics/AnalyticsScreen.kt")
        val settings = source("src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt")
        val analyticsHeader = analytics.substringAfter("Text(\"图表\"").substringBefore("when (state.status)")
        val settingsRoot = settings.substringAfter("private fun SettingsRootScreen(").substringBefore("private fun SettingsLedgerAndCategorySection(")

        assertFalse(analyticsHeader.contains("外币按消费当天汇率"))
        assertFalse(settingsRoot.contains("description ="))
        assertFalse(settingsRoot.contains("权限、采集、导出和记账配置"))
    }
}
