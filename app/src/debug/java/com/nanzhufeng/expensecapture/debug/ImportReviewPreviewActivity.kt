package com.nanzhufeng.expensecapture.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import com.nanzhufeng.expensecapture.ExpenseCaptureApplication
import com.nanzhufeng.expensecapture.data.importexport.*
import com.nanzhufeng.expensecapture.domain.model.*
import com.nanzhufeng.expensecapture.ui.common.AppSurfaceBackground
import com.nanzhufeng.expensecapture.ui.settings.*
import com.nanzhufeng.expensecapture.ui.theme.*
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.ZoneId

/** Synthetic UI/draft-persistence harness. Never invokes a ledger mutation, model, or network. */
class ImportReviewPreviewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = (application as ExpenseCaptureApplication).imageImportReviewDraftStore
        val mode = intent.getStringExtra("mode").orEmpty()
        val skin = AppSkin.fromStoredId(intent.getStringExtra("skin"))
        setContent {
            var state by remember { mutableStateOf(syntheticReviewState(mode == "blank")) }
            var showingReport by remember { mutableStateOf(mode == "complete") }
            var report by remember { mutableStateOf<ImportReport?>(syntheticCompletedReport(2)) }
            var saves by remember { mutableIntStateOf(0) }
            LaunchedEffect(Unit) {
                store.clear()
                if (mode == "staged" || mode == "failure") {
                    state.source.unresolvedGroups.forEach { group ->
                        val resolution = group.candidates.firstOrNull()?.let {
                            ImageImportReviewResolution.Adopt(it.id, it.event, true, "Synthetic review")
                        } ?: ImageImportReviewResolution.Reject(true, "Synthetic review")
                        state = state.withGroupResolution(group.id, resolution)
                    }
                }
            }
            ExpenseCaptureTheme(skin = skin) {
                AppSurfaceBackground {
                    if (showingReport) ImportReportScreen(
                        report = report, onOpenImageReview = { showingReport = false },
                        onBack = { finish() }, onDismissReport = { store.clear(); report = null }
                    ) else ImageImportReviewScreen(
                        state = state, onOpenImageEvidence = {},
                        onSelectDay = { state = state.copy(selectedDay = it) },
                        onUpdateState = { state = it; store.enqueueSave(it.toSession()) },
                        reanalyzeMessage = null,
                        onReanalyze = { state = syntheticReviewState() },
                        onReviewReady = {
                            saves++
                            delay(1500)
                            if (mode == "failure" && saves == 1) error("Synthetic IO failure")
                            store.clear()
                            report = syntheticCompletedReport(it.pendingImageEvents.size)
                            showingReport = true
                        },
                        onBack = { report = state.source.baseReport; showingReport = true },
                        onDismissReport = { store.clear(); report = null; showingReport = true }
                    )
                }
            }
        }
    }
}

private fun syntheticCompletedReport(count: Int) = ImportReport(
    changedCount = count, parsedCount = count,
    message = "图片处理完成：已入账 $count 条，重复 0 条",
    imageOutcomes = listOf(ImageImportOutcome(1, ImageImportOutcomeKind.IMPORTED, count))
)

private fun syntheticReviewState(blankMerchant: Boolean = false): ImageImportReviewUiState {
    val groups = listOf(12, 13).mapIndexed { index, day ->
        val date = LocalDate.of(2025, 11, day)
        val event = ParsedExpenseEvent(
            amount = 20.0 + index, merchant = if (blankMerchant) "" else "合成测试订单 ${index + 1}", normalizedMerchant = if (blankMerchant) "" else "合成测试订单 ${index + 1}",
            rawText = "合成测试原文", l1Category = L1Category.FOOD, l2Category = "外卖", region = Region.CN,
            timestamp = date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
            sourceType = SourceType.IMAGE, eventType = EventType.EXPENSE, confidence = 1.0
        )
        ImageImportReviewGroup("order-$index", date,
            listOf(ImageImportReviewCandidate("candidate-$index", event, "合成来源", imageIndex = index + 1)))
    } + (1..2).map { index ->
        ImageImportReviewGroup("notice-$index", null, emptyList(), imageIndex = index,
            reason = "合成核对提醒 $index：请核对对应原图后处理。", kind = ImageImportReviewGroupKind.RECONCILIATION)
    }
    return ImageImportReviewUiState(ImageImportReviewSource(
        baseReport = ImportReport(0, 0), dayEvidence = emptyList(), parsedEntries = emptyList(), unresolvedGroups = groups
    ))
}
