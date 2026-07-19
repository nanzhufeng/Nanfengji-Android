package com.nanzhufeng.expensecapture.ui.settings

import com.nanzhufeng.expensecapture.data.importexport.ImageImportReviewCandidate
import com.nanzhufeng.expensecapture.data.importexport.ImageImportReviewDraft
import com.nanzhufeng.expensecapture.data.importexport.ImageImportReviewGroup
import com.nanzhufeng.expensecapture.data.importexport.ImageImportReviewGroupKind
import com.nanzhufeng.expensecapture.data.importexport.ImageImportReviewResolution
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageImportReviewPresentationTest {
    private val day = LocalDate.of(2025, 11, 12)
    private val first = candidate("first", "零食水果", 17.5, 16, 30)
    private val second = candidate("second", "鸭掌香轻拌", 30.1, 20, 27)

    @Test
    fun candidateGroupBecomesPrefilledOrderUsingRecommendedFirstCandidate() {
        val group = group(candidates = listOf(first, second))

        val card = ImageImportReviewPresentationPolicy.cardFor(group, ImageImportReviewDraft())

        assertEquals(ImageImportReviewCardKind.ORDER, card.kind)
        assertSame(first, card.selectedCandidate)
        assertSame(first.event, card.prefilledEvent)
    }

    @Test
    fun restoredAdoptionKeepsTheEditedEventAndSelectedAlternative() {
        val group = group(candidates = listOf(first, second))
        val edited = second.event.copy(merchant = "鸭掌香轻拌（已核对）")
        val resolution = ImageImportReviewResolution.Adopt(
            candidateId = second.id,
            reviewedEvent = edited,
            reviewedAgainstSource = true,
            reviewNote = ""
        )

        val card = ImageImportReviewPresentationPolicy.cardFor(
            group,
            ImageImportReviewDraft(groupResolutions = mapOf(group.id to resolution))
        )

        assertSame(second, card.selectedCandidate)
        assertEquals(edited, card.prefilledEvent)
        assertTrue(card.isResolved)
    }

    @Test
    fun candidateLessReconciliationBecomesNoticeAndNeverFabricatesOrderData() {
        val group = group(
            candidates = emptyList(),
            kind = ImageImportReviewGroupKind.RECONCILIATION
        )

        val card = ImageImportReviewPresentationPolicy.cardFor(group, ImageImportReviewDraft())

        assertEquals(ImageImportReviewCardKind.NOTICE, card.kind)
        assertNull(card.selectedCandidate)
        assertNull(card.prefilledEvent)
    }

    @Test
    fun summarySeparatesOrdersNoticesAndDistinctSourceImages() {
        val orderOnImage14 = group(candidates = listOf(first)).copy(id = "order-14", imageIndex = 14)
        val secondOrderOnImage14 = group(candidates = listOf(second)).copy(id = "order-14-b", imageIndex = 14)
        val noticeOnImage1 = group(
            candidates = emptyList(),
            kind = ImageImportReviewGroupKind.RECONCILIATION
        ).copy(id = "notice-1", imageIndex = 1)

        val summary = ImageImportReviewPresentationPolicy.summary(
            listOf(orderOnImage14, secondOrderOnImage14, noticeOnImage1)
        )

        assertEquals(2, summary.orderCount)
        assertEquals(1, summary.noticeCount)
        assertEquals(2, summary.imageCount)
    }

    @Test
    fun screenUsesDirectConfirmationInsteadOfBlankManualAdditionForm() {
        val source = File("src/main/java/com/nanzhufeng/expensecapture/ui/settings/ImageImportReviewScreen.kt").readText()

        assertTrue("screen should present pending orders", "待确认订单" in source)
        assertTrue("screen should keep source image comparison", "打开对应原图" in source)
        assertTrue("screen should offer direct confirmation", "确认这笔订单" in source)
        assertTrue("screen should offer second-pass editing", "修改信息" in source)
        assertTrue("screen should compact candidate-less items", "已核对，忽略提醒" in source)
        assertTrue("blank manual addition form must leave the main flow", "ManualAdditionEditor(" !in source)
    }

    @Test
    fun reportCardUsesLiveOrderAndNoticeCountsInsteadOfPersistedStaleMessage() {
        val source = File("src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt").readText()

        assertTrue("!report.hasImageReviewWork && report.message.isNotBlank()" in source)
        assertTrue("待确认 \$liveOrderCount 笔订单 · 核对提醒 \$liveNoticeCount" in source)
    }

    private fun group(
        candidates: List<ImageImportReviewCandidate>,
        kind: ImageImportReviewGroupKind = ImageImportReviewGroupKind.CANDIDATE
    ) = ImageImportReviewGroup(
        id = "group-1",
        day = day,
        candidates = candidates,
        imageIndex = 14,
        reason = "存在多个可用候选",
        kind = kind
    )

    private fun candidate(id: String, merchant: String, amount: Double, hour: Int, minute: Int): ImageImportReviewCandidate {
        val event = ParsedExpenseEvent(
            amount = amount,
            merchant = merchant,
            normalizedMerchant = merchant,
            rawText = "$merchant $amount",
            l1Category = L1Category.FOOD,
            l2Category = "零食水果",
            region = Region.CN,
            timestamp = day.atTime(hour, minute).atZone(ZoneId.of("Asia/Shanghai")).toInstant().toEpochMilli(),
            sourceType = SourceType.IMAGE,
            eventType = EventType.EXPENSE,
            confidence = 0.8
        )
        return ImageImportReviewCandidate(id, event, "OCR 候选", imageIndex = 14)
    }
}
