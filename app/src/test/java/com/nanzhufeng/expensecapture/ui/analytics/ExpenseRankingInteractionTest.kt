package com.nanzhufeng.expensecapture.ui.analytics

import android.app.Application
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.repository.*
import com.nanzhufeng.expensecapture.domain.model.*
import com.nanzhufeng.expensecapture.ui.theme.ExpenseCaptureTheme
import com.nanzhufeng.expensecapture.viewmodel.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, qualifiers = "w412dp-h915dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ExpenseRankingInteractionTest {
    @get:Rule val compose = createComposeRule()

    @Test fun displayMenuSwitchesToRankingAndExposesSortPagingAndExpenseAction() {
        val state = mutableStateOf(AnalyticsUiState(
            status = AnalyticsReadStatus.READY, totalCny = 100.0,
            rankingPage = ExpenseRankingPage(listOf(expense(1)), true)
        ))
        var opened: Long? = null
        var next = 0
        compose.setContent {
            ExpenseCaptureTheme {
                AnalyticsScreen(onBack = {}, state = state.value, onRangeChange = { _,_,_ -> },
                    onChartModeChange = { state.value = state.value.copy(chartMode = it) },
                    onBarModeChange = {}, onOpenDetail = {}, onCreateExpense = {},
                    onRankingSortChange = { state.value = state.value.copy(rankingRequest = ExpenseRankingRequest(sort = it)) },
                    onNextRankingPage = { next++ }, onOpenExpense = { opened = it.id })
            }
        }
        compose.onNodeWithText("饼图").assertIsDisplayed()
        compose.onNodeWithText("支出").assertDoesNotExist()
        compose.onNodeWithText("饼图⌄").performClick()
        compose.onNodeWithText("展示方式").assertIsDisplayed()
        compose.onNodeWithText("单笔排行").performClick()
        compose.mainClock.advanceTimeBy(600); compose.waitForIdle()
        compose.onNodeWithText("单笔排行").assertIsDisplayed()
        compose.onNodeWithText("¥100.00").assertDoesNotExist()
        compose.onNodeWithTag("expense-ranking-1").performClick()
        assertEquals(1L, opened)
        compose.onNodeWithText("高到低", substring = true).performClick()
        compose.onNodeWithText("金额排序").assertIsDisplayed()
        compose.onNodeWithText("低到高").performClick()
        compose.mainClock.advanceTimeBy(600); compose.waitForIdle()
        assertEquals(ExpenseRankingSort.LOWEST_FIRST, state.value.rankingRequest.sort)
        compose.onNodeWithText("下一页").performScrollTo().performClick()
        assertEquals(1, next)
        compose.onNodeWithText("上一页").assertIsNotEnabled()
    }

    @Test fun restoringTheRankingPagePreservesItsScrolledPosition() {
        val restoration = StateRestorationTester(compose)
        val state = AnalyticsUiState(status = AnalyticsReadStatus.READY, chartMode = ChartMode.RANKING,
            rankingPage = ExpenseRankingPage((1L..50L).map(::expense), true))
        restoration.setContent {
            ExpenseCaptureTheme {
                AnalyticsScreen(onBack = {}, state = state, onRangeChange = {_,_,_ ->},
                    onChartModeChange = {}, onBarModeChange = {}, onOpenDetail = {}, onCreateExpense = {})
            }
        }
        compose.onNodeWithTag("expense-ranking-40").performScrollTo().assertIsDisplayed()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("expense-ranking-40").assertIsDisplayed()
    }

    private fun expense(id: Long) = ExpenseEntity(id = id, amount = id.toDouble(), timestamp = 1792627200000,
        merchant = "合成$id", normalizedMerchant = "合成$id", rawText = "演示$id", l1Category = L1Category.FOOD,
        l2Category = "外卖", region = Region.CN, source = SourceType.MANUAL, confidence = 1.0,
        eventType = EventType.EXPENSE, includedInSpending = true, dedupGroupId = "ranking-ui:$id")
}
