package com.nanzhufeng.expensecapture.data.screenshot

import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewCase
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewDraft
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewIssue
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewIssueCode
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewSourceKind
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewState
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.SourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ScreenshotPendingReviewReadPolicyTest {
    @Test
    fun `stale false merchant conflict is reclassified without changing stored evidence`() {
        val original = pendingCase(
            "服务超20分钟免单12:27后送达赔2.1元可叠加红包",
            "闪购南枫牛肉汤(星河中心店)"
        )

        val current = ScreenshotPendingReviewReadPolicy.apply(original)

        assertEquals("闪购南枫牛肉汤(星河中心店)", current.draft.merchant)
        assertEquals(CaptureReviewIssueCode.STATUS_UNCERTAIN, current.reasonCode)
        assertFalse(current.issues.any { it.code == CaptureReviewIssueCode.MERCHANT_CONFLICT })
        assertEquals(true, current.draft.canConfirmDirectly)
        assertEquals(original.createdAt, current.createdAt)
        assertEquals(original.updatedAt, current.updatedAt)
    }

    @Test
    fun `two real merchant entities remain a conflict`() {
        val original = pendingCase("甲餐厅", "乙餐厅")

        val current = ScreenshotPendingReviewReadPolicy.apply(original)

        assertEquals(original, current)
    }

    @Test
    fun `pending screenshot that lost a merged merchant is replayed with current rules without writing`() {
        val rawText = """
            商家正在备餐
            改订单信息
            闪购 暖野牛肉汤(中心店)> 蜂鸟准时达
            价格明细
            实付 ¥38.90
            订单号 8000000000000000001
        """.trimIndent()
        val original = CaptureReviewCase(
            taskKey = "screenshot:merged-merchant",
            sourceKind = CaptureReviewSourceKind.SCREENSHOT,
            sourceEvidenceId = 252L,
            state = CaptureReviewState.PENDING,
            reasonCode = CaptureReviewIssueCode.MISSING_MERCHANT,
            reasonMessage = "未能确认商户",
            draft = CaptureReviewDraft(
                amount = 38.90,
                timestamp = 1_785_124_367_216L,
                rawText = rawText
            ),
            issues = listOf(
                CaptureReviewIssue(CaptureReviewIssueCode.MISSING_MERCHANT, "未能确认商户")
            ),
            createdAt = 1_000L,
            updatedAt = 1_000L
        )

        val current = ScreenshotPendingReviewReadPolicy.apply(original)

        assertEquals("闪购 暖野牛肉汤(中心店)", current.draft.merchant)
        assertEquals(38.90, current.draft.amount!!, 0.001)
        assertEquals(SourceType.TAOBAO, current.draft.sourceType)
        assertEquals(L1Category.FOOD, current.draft.l1Category)
        assertEquals("外卖聚餐", current.draft.l2Category)
        assertEquals(true, current.draft.canConfirmDirectly)
        assertFalse(current.issues.any { it.code == CaptureReviewIssueCode.MISSING_MERCHANT })
        assertEquals(original.createdAt, current.createdAt)
        assertEquals(original.updatedAt, current.updatedAt)
    }

    @Test
    fun `pending alipay payment success page ignores advertisement when replaying missing merchant`() {
        val rawText = """
            支付成功
            ¥4.80
            中国共产党南枫市委员会组织部 | Y5.00
            百次立减 | -¥0.20
            交易方式 | 北京银行信用购
            账单贴纸+1 | 学分+50
            广告
            淘宝 | 淘宝闪购
        """.trimIndent()
        val original = CaptureReviewCase(
            taskKey = "screenshot:alipay-missing-merchant",
            sourceKind = CaptureReviewSourceKind.SCREENSHOT,
            sourceEvidenceId = 253L,
            state = CaptureReviewState.PENDING,
            reasonCode = CaptureReviewIssueCode.MISSING_MERCHANT,
            reasonMessage = "未能确认商户",
            draft = CaptureReviewDraft(
                amount = 4.80,
                timestamp = 1_785_124_367_216L,
                rawText = rawText
            ),
            issues = listOf(
                CaptureReviewIssue(CaptureReviewIssueCode.MISSING_MERCHANT, "未能确认商户")
            ),
            createdAt = 2_000L,
            updatedAt = 2_000L
        )

        val current = ScreenshotPendingReviewReadPolicy.apply(original)

        assertEquals("中国共产党南枫市委员会组织部", current.draft.merchant)
        assertEquals(4.80, current.draft.amount!!, 0.001)
        assertEquals(SourceType.ALIPAY, current.draft.sourceType)
        assertEquals(true, current.draft.canConfirmDirectly)
        assertFalse(current.issues.any { it.code == CaptureReviewIssueCode.MISSING_MERCHANT })
        assertEquals(original.createdAt, current.createdAt)
        assertEquals(original.updatedAt, current.updatedAt)
    }

    private fun pendingCase(vararg merchants: String) = CaptureReviewCase(
        taskKey = "screenshot:251",
        sourceKind = CaptureReviewSourceKind.SCREENSHOT,
        sourceEvidenceId = 251L,
        state = CaptureReviewState.PENDING,
        reasonCode = CaptureReviewIssueCode.MERCHANT_CONFLICT,
        reasonMessage = "识别到多个商户，无法确认实际收款方",
        draft = CaptureReviewDraft(
            amount = 41.9,
            timestamp = 1_785_124_367_216L,
            rawText = "订单页原始 OCR"
        ),
        issues = listOf(
            CaptureReviewIssue(
                code = CaptureReviewIssueCode.MERCHANT_CONFLICT,
                message = "识别到多个商户，无法确认实际收款方",
                candidateValues = merchants.toList()
            )
        ),
        createdAt = 1_000L,
        updatedAt = 1_000L
    )
}
