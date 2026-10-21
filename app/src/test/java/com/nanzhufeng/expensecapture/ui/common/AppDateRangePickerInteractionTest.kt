package com.nanzhufeng.expensecapture.ui.common

import android.app.Application
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.nanzhufeng.expensecapture.data.importexport.ExportDateRange
import com.nanzhufeng.expensecapture.ui.settings.ExportActionsPanel
import com.nanzhufeng.expensecapture.ui.theme.ExpenseCaptureTheme
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Real export panel → calendar clicks → actual export callback; no device or files. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, qualifiers = "w412dp-h915dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppDateRangePickerInteractionTest {
    @get:Rule val compose = createComposeRule()
    private val exported = mutableListOf<ExportDateRange>()
    private val zone = ZoneId.systemDefault()
    private val today = LocalDate.now(zone)

    @Test fun twoClicksRemainDraftUntilExplicitConfirmation() {
        open()
        day(10).performClick()
        assertTrue(exported.isEmpty())
        day(24).performClick()
        compose.onNodeWithText("时间范围：全部").assertExists()
        compose.onNodeWithText("确认").assertIsEnabled()
        (10..24).forEach { day(it).assertIsSelected() }
        day(9).assertIsNotSelected()
        day(25).assertIsNotSelected()
        compose.onNodeWithText("确认").performClick()
        compose.onNodeWithText("时间范围：${today.withDayOfMonth(10)} 至 ${today.withDayOfMonth(24)}").assertExists()
        compose.onNodeWithText("导出", useUnmergedTree = true).performClick()
        assertEquals(listOf(ExportDateRange.custom(today.withDayOfMonth(10), today.withDayOfMonth(24), zone)), exported)
    }

    @Test fun reverseClicksAreSortedAndExportBothFullDays() {
        open()
        day(24).performClick()
        day(10).performClick()
        (10..24).forEach { day(it).assertIsSelected() }
        exportAndAssert(today.withDayOfMonth(10), today.withDayOfMonth(24))
    }

    @Test fun crossYearRangeKeepsSelectionAcrossMonthNavigation() {
        open()
        repeat(12 - today.monthValue) { nextMonth() }
        day(30).performClick()
        nextMonth()
        day(2).performClick()
        day(1).assertIsSelected()
        day(2).assertIsSelected()
        day(3).assertIsNotSelected()
        previousMonth()
        day(29).assertIsNotSelected()
        day(30).assertIsSelected()
        day(31).assertIsSelected()
        exportAndAssert(LocalDate.of(today.year, 12, 30), LocalDate.of(today.year + 1, 1, 2))
    }

    @Test fun reverseCrossMonthClicksHighlightBothMonthEdges() {
        open()
        nextMonth()
        day(2).performClick()
        previousMonth()
        val last = today.lengthOfMonth()
        day(last).performClick()
        day(last).assertIsSelected()
        day(last - 1).assertIsNotSelected()
        nextMonth()
        day(1).assertIsSelected()
        day(2).assertIsSelected()
        day(3).assertIsNotSelected()
        exportAndAssert(today.withDayOfMonth(last), today.plusMonths(1).withDayOfMonth(2))
    }

    @Test fun choosingTheSameDayTwiceCreatesOneDayRange() {
        open()
        day(10).performClick()
        day(10).performClick()
        day(10).assertIsSelected()
        day(9).assertIsNotSelected()
        day(11).assertIsNotSelected()
        compose.onNodeWithText("${today.withDayOfMonth(10)} — ${today.withDayOfMonth(10)}").assertIsDisplayed()
        exportAndAssert(today.withDayOfMonth(10), today.withDayOfMonth(10))
    }

    @Test fun thirdClickStartsNewRangeAndDismissingPartialChoiceKeepsLastAppliedRange() {
        open()
        day(10).performClick()
        day(24).performClick()
        compose.onNodeWithText("确认").performClick()
        compose.onNodeWithText("自定义").performClick()
        day(7).performClick()
        compose.onNodeWithText("确认").assertIsNotEnabled()
        day(7).assertIsSelected()
        day(10).assertIsNotSelected()
        day(24).assertIsNotSelected()
        close()
        compose.onNodeWithText("自定义").performClick()
        (10..24).forEach { day(it).assertIsSelected() }
        exportAndAssert(today.withDayOfMonth(10), today.withDayOfMonth(24))
    }

    @Test fun dismissingFirstClickLeavesAllDatesAndNeverExportsOnSelection() {
        open()
        day(10).performClick()
        close()
        assertTrue(exported.isEmpty())
        compose.onNodeWithText("导出", useUnmergedTree = true).performClick()
        assertEquals(listOf(ExportDateRange.all()), exported)
    }

    @Test fun returningToCurrentMonthDoesNotReplacePendingStart() {
        open()
        day(24).performClick()
        nextMonth()
        compose.onNodeWithContentDescription("回到本月").performClick()
        day(10).performClick()
        exportAndAssert(today.withDayOfMonth(10), today.withDayOfMonth(24))
    }

    @Test fun unfinishedRangeSurvivesSavedStateRestoration() {
        val restoration = androidx.compose.ui.test.junit4.StateRestorationTester(compose)
        restoration.setContent { panel() }
        compose.onNodeWithText("自定义").performClick()
        day(24).performClick()
        nextMonth()
        restoration.emulateSavedInstanceStateRestore()
        day(2).performClick()
        exportAndAssert(today.withDayOfMonth(24), today.plusMonths(1).withDayOfMonth(2))
    }

    @Test fun singleDatePickerStillRequiresItsExistingConfirmation() {
        var result: LocalDate? = null
        compose.setContent {
            ExpenseCaptureTheme {
                val state = rememberAppDatePickerState()
                androidx.compose.runtime.LaunchedEffect(Unit) {
                    state.showAppDatePicker(today) { year, month, day -> result = LocalDate.of(year, month + 1, day) }
                }
                AppDatePickerHost(state)
            }
        }
        day(10).performClick()
        assertEquals(null, result)
        compose.onNodeWithText("确认").performClick()
        assertEquals(today.withDayOfMonth(10), result)
    }

    @Test fun calendarStaysInPlaceWhenChoosingStartEndAndRestarting() {
        open()
        val anchor = compose.onNodeWithContentDescription("上个月").fetchSemanticsNode().boundsInRoot
        day(24).performClick()
        assertEquals(anchor, compose.onNodeWithContentDescription("上个月").fetchSemanticsNode().boundsInRoot)
        day(10).performClick()
        assertEquals(anchor, compose.onNodeWithContentDescription("上个月").fetchSemanticsNode().boundsInRoot)
        day(7).performClick()
        assertEquals(anchor, compose.onNodeWithContentDescription("上个月").fetchSemanticsNode().boundsInRoot)
    }

    @Test fun calendarStaysInPlaceAcrossFourFiveAndSixWeekMonths() {
        compose.setContent {
            ExpenseCaptureTheme {
                AppDateRangePickerDialog(today = LocalDate.of(2021, 2, 1),
                    onRangeSelected = { _, _ -> }, onDismissRequest = {})
            }
        }
        val anchor = compose.onNodeWithContentDescription("上个月").fetchSemanticsNode().boundsInRoot
        repeat(3) {
            nextMonth()
            assertEquals(anchor, compose.onNodeWithContentDescription("上个月").fetchSemanticsNode().boundsInRoot)
        }
    }

    @Test fun initialRangeDefaultsToThisMonthAndCanBeConfirmedWithoutDayClicks() {
        open()
        compose.onNodeWithText("${today.withDayOfMonth(1)} — ${today.withDayOfMonth(today.lengthOfMonth())}").assertIsDisplayed()
        compose.onNodeWithText("先选择开始日期，再选择结束日期").assertDoesNotExist()
        compose.onNodeWithText("支持跨月选择，第二次点击立即应用").assertDoesNotExist()
        exportAndAssert(today.withDayOfMonth(1), today.withDayOfMonth(today.lengthOfMonth()))
    }

    @Test fun jumpToDistantMonthPreservesRangeStartUntilDayAndConfirmation() {
        open()
        day(24).performClick()
        compose.onNodeWithContentDescription("跳转日期").performClick()
        compose.onNodeWithContentDescription("上个月").assertDoesNotExist()
        chooseWheel("年", 2024)
        chooseWheel("月", 2)
        chooseWheel("日", 29)
        compose.onNodeWithText("跳转").performClick()
        compose.onNodeWithText("2024年2月").assertExists()
        compose.onNodeWithText("确认").assertIsNotEnabled()
        day(29).performClick()
        exportAndAssert(LocalDate.of(2024, 2, 29), today.withDayOfMonth(24))
    }

    @Test fun singleDateJumpUsesDateWheelsWithoutCommittingAndKeepsCardSize() {
        var result: LocalDate? = null
        compose.setContent {
            ExpenseCaptureTheme {
                val state = rememberAppDatePickerState()
                androidx.compose.runtime.LaunchedEffect(Unit) {
                    state.showAppDatePicker(LocalDate.of(2021, 2, 1)) { y, m, d -> result = LocalDate.of(y, m + 1, d) }
                }
                AppDatePickerHost(state)
            }
        }
        val card = compose.onNodeWithTag("date-picker-card").fetchSemanticsNode().boundsInRoot
        repeat(3) {
            nextMonth()
            assertEquals(card, compose.onNodeWithTag("date-picker-card").fetchSemanticsNode().boundsInRoot)
        }
        compose.onNodeWithContentDescription("跳转日期").performClick()
        compose.onNodeWithContentDescription("上个月").assertDoesNotExist()
        chooseWheel("年", 2023)
        chooseWheel("月", 2)
        chooseWheel("日", 31)
        wheel("日").assert(SemanticsMatcher.expectValue(
            androidx.compose.ui.semantics.SemanticsProperties.StateDescription, "28日"))
        chooseWheel("年", 2024)
        chooseWheel("日", 29)
        compose.onNodeWithText("跳转").assertIsEnabled().performClick()
        assertEquals(null, result)
        assertEquals(card, compose.onNodeWithTag("date-picker-card").fetchSemanticsNode().boundsInRoot)
        day(29).performClick()
        compose.onNodeWithText("确认").performClick()
        assertEquals(LocalDate.of(2024, 2, 29), result)
    }

    @Test fun jumpDateUsesScrollableWheelsAndClampsMonthAndLeapYear() {
        var jumped: LocalDate? = null
        compose.setContent {
            ExpenseCaptureTheme {
                AppDateJumpDialog(LocalDate.of(2024, 1, 31), appDatePickerColors(),
                    onJump = { jumped = it }, onDismissRequest = {})
            }
        }
        compose.onNode(hasSetTextAction()).assertDoesNotExist()
        wheel("月").performTouchInput { swipe(center, center.copy(y = center.y - height / 3f), durationMillis = 800) }
        compose.waitForIdle()
        wheel("月").assert(SemanticsMatcher.expectValue(
            androidx.compose.ui.semantics.SemanticsProperties.StateDescription, "2月"))
        wheel("日").assert(SemanticsMatcher.expectValue(
            androidx.compose.ui.semantics.SemanticsProperties.StateDescription, "29日"))
        chooseWheel("年", 2023)
        wheel("日").assert(SemanticsMatcher.expectValue(
            androidx.compose.ui.semantics.SemanticsProperties.StateDescription, "28日"))
        assertEquals(null, jumped)
        compose.onNodeWithText("跳转").performClick()
        assertEquals(LocalDate.of(2023, 2, 28), jumped)
    }

    @Test fun wheelJumpDraftSurvivesRestorationAndRespectsDateBoundaries() {
        var jumped: LocalDate? = null
        val restoration = androidx.compose.ui.test.junit4.StateRestorationTester(compose)
        restoration.setContent {
            ExpenseCaptureTheme {
                AppDateJumpDialog(LocalDate.of(2024, 1, 31), appDatePickerColors(),
                    onJump = { jumped = it }, onDismissRequest = {})
            }
        }
        val bounds = wheel("日").fetchSemanticsNode().boundsInRoot
        chooseWheel("年", 9999)
        chooseWheel("月", 12)
        chooseWheel("日", 31)
        restoration.emulateSavedInstanceStateRestore()
        wheel("年").assert(SemanticsMatcher.expectValue(
            androidx.compose.ui.semantics.SemanticsProperties.StateDescription, "9999年"))
        assertEquals(bounds, wheel("日").fetchSemanticsNode().boundsInRoot)
        chooseWheel("年", 0)
        chooseWheel("月", 0)
        chooseWheel("日", 0)
        assertEquals(bounds, wheel("日").fetchSemanticsNode().boundsInRoot)
        assertEquals(null, jumped)
        compose.onNodeWithText("跳转").performClick()
        assertEquals(LocalDate.of(1, 1, 1), jumped)
    }

    @Test fun dismissingWheelJumpReturnsToUnchangedRangeDraft() {
        open()
        day(24).performClick()
        val bounds = compose.onNodeWithTag("date-range-picker-card").fetchSemanticsNode().boundsInRoot
        compose.onNodeWithContentDescription("跳转日期").performClick()
        chooseWheel("年", 1990)
        chooseWheel("月", 2)
        compose.onNodeWithContentDescription("关闭日期跳转").performClick()
        compose.onNodeWithText("${today.year}年${today.monthValue}月").assertExists()
        assertEquals(bounds, compose.onNodeWithTag("date-range-picker-card").fetchSemanticsNode().boundsInRoot)
        day(24).assertIsSelected()
        compose.onNodeWithText("确认").assertIsNotEnabled()
        day(10).performClick()
        exportAndAssert(today.withDayOfMonth(10), today.withDayOfMonth(24))
    }

    private fun wheel(label: String) = compose.onNodeWithContentDescription(label)
    private fun chooseWheel(label: String, value: Int) {
        wheel(label).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetProgress) { it(value.toFloat()) }
        compose.waitForIdle()
    }

    private fun nextMonth() { compose.onNodeWithContentDescription("下个月").performClick() }
    private fun previousMonth() { compose.onNodeWithContentDescription("上个月").performClick() }
    private fun close() { compose.onNodeWithContentDescription("关闭日期选择").performClick() }
    private fun exportAndAssert(start: LocalDate, end: LocalDate) {
        compose.onNodeWithText("确认").performClick()
        compose.onNodeWithText("导出", useUnmergedTree = true).performClick()
        assertEquals(listOf(ExportDateRange.custom(start, end, zone)), exported)
    }

    @androidx.compose.runtime.Composable
    private fun panel() {
        ExpenseCaptureTheme {
            ExportActionsPanel(onExportCsv = { exported += it }, onExportXlsx = {}, onExportImage = {},
                operationProgressMessage = null)
        }
    }

    private fun open() {
        compose.setContent { panel() }
        compose.onNodeWithText("自定义").performClick()
    }

    private fun day(day: Int) = compose.onNodeWithText(day.toString())
}
