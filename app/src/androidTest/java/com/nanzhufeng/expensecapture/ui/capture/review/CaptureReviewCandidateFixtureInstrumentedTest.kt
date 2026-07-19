package com.nanzhufeng.expensecapture.ui.capture.review

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nanzhufeng.expensecapture.ExpenseCaptureApplication
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewCase
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewDraft
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewIssue
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewIssueCode
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewSourceKind
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewState
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** 只向隔离模拟器写入一条视觉验收任务；不得在真实设备运行。 */
@RunWith(AndroidJUnit4::class)
class CaptureReviewCandidateFixtureInstrumentedTest {
    @Test
    fun seedReviewWithMerchantAmountAndCategoryCandidates() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<ExpenseCaptureApplication>()
        val zone = ZoneId.systemDefault()
        app.database.expenseDao().deleteAll()
        listOf(
            Triple(LocalDate.of(2026, 7, 17), "周五轻食", 28.0),
            Triple(LocalDate.of(2026, 7, 15), "周三咖啡", 16.0),
            Triple(LocalDate.of(2026, 7, 13), "周一正餐", 42.0)
        ).forEachIndexed { index, (date, merchant, amount) ->
            app.database.expenseDao().insert(
                ExpenseEntity(
                    amount = amount,
                    merchant = merchant,
                    normalizedMerchant = merchant,
                    rawText = "模拟器视觉验收样本",
                    l1Category = L1Category.FOOD,
                    l2Category = "正餐",
                    region = Region.CN,
                    timestamp = date.atTime(12, 0).atZone(zone).toInstant().toEpochMilli(),
                    source = SourceType.IMAGE,
                    confidence = 1.0,
                    eventType = EventType.EXPENSE,
                    includedInSpending = true,
                    dedupGroupId = "visual-week-$index"
                )
            )
        }
        val created = app.captureReviewRepository.createPending(
            CaptureReviewCase(
                taskKey = "visual:candidate-fixture",
                sourceKind = CaptureReviewSourceKind.TABLE_ROW,
                sourceEvidenceId = 9_999_991L,
                state = CaptureReviewState.PENDING,
                reasonCode = CaptureReviewIssueCode.MERCHANT_CONFLICT,
                reasonMessage = "检测到多个可信字段，请选择实际订单信息",
                draft = CaptureReviewDraft(
                    timestamp = 1_784_224_800_000L,
                    rawText = "复核候选视觉测试"
                ),
                issues = listOf(
                    CaptureReviewIssue(
                        CaptureReviewIssueCode.MERCHANT_CONFLICT,
                        "识别到两个可信商家，请选择实际店铺",
                        listOf("山野小馆(中心店)", "城市网络科技有限公司")
                    ),
                    CaptureReviewIssue(
                        CaptureReviewIssueCode.AMOUNT_CONFLICT,
                        "识别到两个结算金额，请选择实际支付金额",
                        listOf("32.93", "29.90")
                    ),
                    CaptureReviewIssue(
                        CaptureReviewIssueCode.CATEGORY_CONFLICT,
                        "商品语义对应两个分类，请选择消费分类",
                        listOf("外卖聚餐", "正餐")
                    )
                ),
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
        )
        assertTrue(created || app.captureReviewRepository.get("visual:candidate-fixture") != null)
    }
}
