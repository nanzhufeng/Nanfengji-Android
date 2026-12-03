package com.nanzhufeng.expensecapture.ui.analytics

import android.app.Application
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerQuery
import com.nanzhufeng.expensecapture.domain.model.CategoryChoice
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.ui.theme.ExpenseCaptureTheme
import com.nanzhufeng.expensecapture.viewmodel.AnalyticsReadStatus
import com.nanzhufeng.expensecapture.viewmodel.AnalyticsUiState
import com.nanzhufeng.expensecapture.viewmodel.BarMode
import com.nanzhufeng.expensecapture.viewmodel.ChartMode
import com.nanzhufeng.expensecapture.viewmodel.SubcategorySpending
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, qualifiers = "w412dp-h915dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SubcategoryChartInteractionTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun selectsSecondLevelInTheExistingMenuAndOpensItsBillDetail() {
        val parent = L1Category.FOOD
        val dateQuery = LedgerQuery(startInclusive = 100L, endExclusive = 200L)
        val state = mutableStateOf(
            AnalyticsUiState(
                query = dateQuery,
                status = AnalyticsReadStatus.READY,
                chartMode = ChartMode.BAR,
                totalCny = 80.0,
                categoryDistribution = listOf(parent.label to 80.0),
                subcategoryDistribution = listOf(SubcategorySpending(CategoryChoice(parent, "外卖"), 80.0))
            )
        )
        var detail: ReportDrilldown? = null
        compose.setContent {
            ExpenseCaptureTheme {
                AnalyticsScreen(
                    onBack = {},
                    state = state.value,
                    onRangeChange = { _, _, _ -> },
                    onChartModeChange = {},
                    onBarModeChange = { state.value = state.value.copy(barMode = it) },
                    onOpenDetail = { detail = it },
                    onCreateExpense = {}
                )
            }
        }

        compose.onNodeWithText("一级分类⌄").performClick()
        compose.onNodeWithText("二级分类").assertIsDisplayed().performClick()
        compose.onNodeWithText("二级分类⌄").assertIsDisplayed()
        compose.onNodeWithText("外卖", substring = true).assertIsDisplayed().performClick()
        compose.runOnIdle {
            assertEquals(BarMode.SUBCATEGORY, state.value.barMode)
            assertEquals(dateQuery.copy(effectiveCategory = parent, effectiveSubcategory = "外卖"), detail?.query)
        }
    }
}
