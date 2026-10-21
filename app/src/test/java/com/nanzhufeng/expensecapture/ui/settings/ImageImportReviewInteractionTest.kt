package com.nanzhufeng.expensecapture.ui.settings

import android.app.Application
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.nanzhufeng.expensecapture.data.importexport.*
import com.nanzhufeng.expensecapture.ui.theme.ExpenseCaptureTheme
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
class ImageImportReviewInteractionTest {
    @get:Rule val compose = createComposeRule()
    private val state = mutableStateOf(noticeState())

    @Test fun acknowledgingNoticeRemovesItFromPendingAndOffersUndoAndVisibleSave() {
        show()
        compose.onNodeWithText("已核对，忽略提醒").performClick()
        compose.onNodeWithText("对账提醒").assertDoesNotExist()
        compose.onNodeWithText("保存并完成").assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithText("撤销上次处理").performClick()
        compose.onNodeWithText("对账提醒").assertIsDisplayed()
        assertEquals(emptyMap<String, ImageImportReviewResolution>(), state.value.draft.groupResolutions)
    }

    @Test fun saveWaitsForResultAndPreventsDuplicateSubmission() {
        val finish = kotlinx.coroutines.CompletableDeferred<Unit>()
        var calls = 0
        show(onSave = { calls++; finish.await() })
        compose.onNodeWithText("已核对，忽略提醒").performClick()
        compose.onNodeWithText("保存并完成").performClick()
        compose.onNodeWithText("正在处理…").assertIsNotEnabled()
        compose.runOnIdle { assertEquals(1, calls); finish.complete(Unit) }
        compose.onNodeWithText("保存并完成").assertIsEnabled()
        assertEquals(1, calls)
    }

    @Test fun failedSaveKeepsDecisionsAndCanRetry() {
        var calls = 0
        show(onSave = { if (++calls == 1) error("Synthetic save failure") })
        compose.onNodeWithText("已核对，忽略提醒").performClick()
        compose.onNodeWithText("保存并完成").performClick()
        compose.onNodeWithText("保存失败，复核选择已保留，请重试").assertIsDisplayed()
        assertEquals(1, state.value.draft.groupResolutions.size)
        compose.onNodeWithText("保存并完成").assertIsEnabled().performClick()
        assertEquals(2, calls)
    }

    @Test fun invalidRestoredDecisionStaysPendingInsteadOfDisappearing() {
        state.value = state.value.withGroupResolution("notice", ImageImportReviewResolution.Reject(false, "not reviewed"))
        var saves = 0
        show(onSave = { saves++ })
        compose.onNodeWithText("对账提醒").assertIsDisplayed()
        compose.onNodeWithText("保存并完成").assertIsNotEnabled().performTouchInput { click() }
        assertEquals(0, saves)
    }

    @Test fun saveActionRemainsVisibleWithManyPendingItems() {
        val source = state.value.source
        state.value = state.value.copy(source = source.copy(unresolvedGroups = (1..120).map {
            source.unresolvedGroups.single().copy(id = "notice-$it", imageIndex = it)
        }))
        show()
        compose.onNodeWithText("保存并完成").assertIsDisplayed().assertIsNotEnabled()
    }

    @Test fun endingReviewRequiresConfirmationAndCancelPreservesDraft() {
        var removed = 0
        show(onDiscard = { removed++ })
        compose.onNodeWithContentDescription("复核更多操作").performClick()
        compose.onNodeWithText("结束并移除本次报告").performClick()
        compose.onNodeWithText("继续复核").performClick()
        assertEquals(0, removed)
        compose.onNodeWithText("对账提醒").assertIsDisplayed()
        compose.onNodeWithContentDescription("复核更多操作").performClick()
        compose.onNodeWithText("结束并移除本次报告").performClick()
        compose.onNodeWithText("结束并移除").performClick()
        assertEquals(1, removed)
    }

    @Test fun completedReviewNeverOffersToSaveTheSameReportAgain() {
        state.value = ImageImportReviewUiState.from(completedReport())
        show()
        compose.onNodeWithText("保存并完成").assertDoesNotExist()
        compose.onNodeWithText("返回导入与导出").assertIsDisplayed()
    }

    @Test fun completedReportIsRemovedInOneTapAndClearsRealPersistedDraft() {
        val store = SharedPreferencesImageImportReviewDraftStore(org.robolectric.RuntimeEnvironment.getApplication())
        val report = mutableStateOf<ImportReport?>(completedReport())
        store.save(ImageImportReviewUiState.from(checkNotNull(report.value)).toSession())
        org.junit.Assert.assertNotNull(store.load())
        compose.setContent {
            ExpenseCaptureTheme {
                ImportReportScreen(report.value, {}, {}, onDismissReport = { store.clear(); report.value = null })
            }
        }
        compose.onNodeWithContentDescription("移除本次报告").performClick()
        compose.onNodeWithText("暂无导入报告").assertIsDisplayed()
        org.junit.Assert.assertNull(store.load())
    }

    @Test fun failedReportRemovalKeepsReportVisibleAndOffersRetry() {
        var attempts = 0
        compose.setContent {
            ExpenseCaptureTheme {
                ImportReportScreen(completedReport(), {}, {}, onDismissReport = { attempts++; error("Synthetic IO failure") })
            }
        }
        compose.onNodeWithContentDescription("移除本次报告").performClick()
        compose.onNodeWithText("移除报告失败，请重试").assertIsDisplayed()
        compose.onNodeWithContentDescription("移除本次报告").assertIsEnabled().performClick()
        assertEquals(2, attempts)
    }

    @Test fun confirmingOrderMovesToNextPendingDateAndKeepsSaveVisible() {
        val day = java.time.LocalDate.of(2025, 11, 12)
        fun order(id: String, date: java.time.LocalDate): ImageImportReviewGroup {
            val event = com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent(
                amount = 20.0, merchant = "合成测试订单", normalizedMerchant = "合成测试订单", rawText = "合成测试",
                l1Category = com.nanzhufeng.expensecapture.domain.model.L1Category.FOOD,
                l2Category = "外卖", region = com.nanzhufeng.expensecapture.domain.model.Region.CN,
                timestamp = date.atTime(12, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli(),
                sourceType = com.nanzhufeng.expensecapture.domain.model.SourceType.IMAGE,
                eventType = com.nanzhufeng.expensecapture.domain.model.EventType.EXPENSE, confidence = 1.0
            )
            return ImageImportReviewGroup(id, date, listOf(ImageImportReviewCandidate("candidate-$id", event, "合成来源", imageIndex = 1)))
        }
        state.value = state.value.copy(source = state.value.source.copy(unresolvedGroups = listOf(order("first", day), order("second", day.plusDays(1)))))
        show()
        compose.onNodeWithText("确认这笔订单").performScrollTo().performClick()
        compose.onNodeWithText("11-12").assertDoesNotExist()
        compose.onNodeWithText("${day.plusDays(1)} · 待确认订单").assertIsDisplayed()
        compose.onNodeWithText("保存并完成").assertIsDisplayed().assertIsNotEnabled()
        assertEquals(setOf("first"), state.value.reviewResult.resolvedGroupIds)
    }

    @Test fun missingMerchantDoesNotMakeConfirmationSilentlyFail() {
        state.value = sourceOrderState("", "原图订单 20.00")
        show()
        compose.onNodeWithText("确认这笔订单").performScrollTo().performClick()
        compose.onNodeWithText("待处理项已全部完成").assertIsDisplayed()
        compose.onNodeWithText("保存并完成").assertIsEnabled()
        assertEquals("", state.value.reviewResult.report.pendingImageEvents.single().merchant)
        assertEquals("", state.value.reviewResult.report.pendingImageEvents.single().normalizedMerchant)
    }

    @Test fun missingSourceEvidenceShowsActionableErrorAndStaysPending() {
        state.value = sourceOrderState("合成订单", "")
        show()
        compose.onNodeWithText("确认这笔订单").performScrollTo().performClick()
        compose.onNodeWithText("该项尚未确认：缺少有效金额或原图识别依据，请核对后修改或忽略").assertIsDisplayed()
        compose.onNodeWithText("保存并完成").assertIsNotEnabled()
        assertEquals(emptySet<String>(), state.value.reviewResult.resolvedGroupIds)
    }

    private fun sourceOrderState(merchant: String, raw: String): ImageImportReviewUiState {
        val date = java.time.LocalDate.of(2025, 11, 12)
        val event = com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent(
            amount = 20.0, merchant = merchant, normalizedMerchant = merchant, rawText = raw,
            l1Category = com.nanzhufeng.expensecapture.domain.model.L1Category.FOOD, l2Category = "外卖",
            region = com.nanzhufeng.expensecapture.domain.model.Region.CN,
            timestamp = date.atTime(12, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli(),
            sourceType = com.nanzhufeng.expensecapture.domain.model.SourceType.IMAGE,
            eventType = com.nanzhufeng.expensecapture.domain.model.EventType.EXPENSE, confidence = 1.0
        )
        val group = ImageImportReviewGroup("blank-test", date,
            listOf(ImageImportReviewCandidate("blank-candidate", event, "合成原图", imageIndex = 1)))
        return ImageImportReviewUiState(ImageImportReviewSource(ImportReport(0, 0), emptyList(), emptyList(), listOf(group)))
    }

    private fun completedReport() = ImportReport(changedCount = 1, parsedCount = 1,
        message = "图片处理完成：已入账 1 条，重复 0 条")

    private fun show(
        onSave: suspend (ImportReport) -> Unit = {},
        onDiscard: (suspend () -> Unit)? = null
    ) {
        compose.setContent {
            ExpenseCaptureTheme {
                ImageImportReviewScreen(
                    state = state.value, onOpenImageEvidence = {},
                    onSelectDay = { state.value = state.value.copy(selectedDay = it) },
                    onUpdateState = { state.value = it }, reanalyzeMessage = null,
                    onReanalyze = {}, onReviewReady = onSave, onBack = {}, onDismissReport = onDiscard
                )
            }
        }
    }

    private fun noticeState() = ImageImportReviewUiState(
        source = ImageImportReviewSource(
            baseReport = ImportReport(changedCount = 0, parsedCount = 0), dayEvidence = emptyList(),
            parsedEntries = emptyList(), unresolvedGroups = listOf(
                ImageImportReviewGroup("notice", null, emptyList(), imageIndex = 1,
                    reason = "请对照原图核对这条样本提醒", kind = ImageImportReviewGroupKind.RECONCILIATION)
            )
        )
    )
}
