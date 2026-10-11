package com.nanzhufeng.expensecapture.data.screenshot

import com.nanzhufeng.expensecapture.data.db.ScreenshotEvidenceEntity
import com.nanzhufeng.expensecapture.data.backup.LedgerMutationGate
import com.nanzhufeng.expensecapture.data.importexport.OcrTextCandidate
import com.nanzhufeng.expensecapture.data.importexport.OcrLineBox
import com.nanzhufeng.expensecapture.data.importexport.OcrPreprocessKind
import com.nanzhufeng.expensecapture.data.importexport.OcrRecognizerKind
import com.nanzhufeng.expensecapture.data.importexport.OcrRecognitionEvidence
import com.nanzhufeng.expensecapture.data.notification.NotificationLedgerWriteResult
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewCase
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewRepository
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewState
import com.nanzhufeng.expensecapture.domain.finance.Money
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.CategoryChoice
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class ScreenshotEvidenceCoordinatorTest {
    @Test
    fun `learned valid category resolves earlier model category failure and imports automatically`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val reviews = FakeCaptureReviewRepository()
        val coordinator = ScreenshotEvidenceCoordinator(store, modelRequired = true, reviewRepository = reviews,
            personalPreferenceFor = { CategoryChoice(L1Category.MEMBERSHIP, "Apple") })
        val feedback = coordinator.captureWithFeedback(candidate(9991L), emptyList(),
            modelFailureReason = "DeepSeek 已返回结果，但缺少有效字段：分类；OpenRouter 已拒绝该 Key 的模型访问",
            aiCandidate = com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiFieldCandidate(
                merchant = "Pockyt Shop", amount = 671.38, eventType = "EXPENSE",
                productName = "账户充值", ledgerRemark = "Pockyt Shop 支付 $100（¥671.38）"))
        assertEquals(feedback.toString(), ScreenshotCaptureDecision.IMPORTED, feedback.decision)
        assertTrue(reviews.pending.isEmpty())
        assertEquals("Apple", store.savedEvents.single().l2Category)
        assertEquals(671.38, store.savedEvents.single().amount, 0.001)
    }

    @Test
    fun `resolving category cannot hide another missing model field`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val reviews = FakeCaptureReviewRepository()
        val coordinator = ScreenshotEvidenceCoordinator(store, modelRequired = true, reviewRepository = reviews,
            personalPreferenceFor = { CategoryChoice(L1Category.MEMBERSHIP, "Apple") })
        val feedback = coordinator.captureWithFeedback(candidate(9992L), emptyList(),
            modelFailureReason = "模型未能确认分类和收支类型",
            aiCandidate = com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiFieldCandidate(
                merchant = "Pockyt Shop", amount = 671.38, ledgerRemark = "账户充值"))
        assertEquals(ScreenshotCaptureDecision.REQUIRES_REVIEW, feedback.decision)
        assertTrue(store.savedEvents.isEmpty())
        assertEquals(EventType.ABNORMAL, reviews.pending.single().draft.eventType)
    }

    @Test
    fun `retry private window screenshot needs no media id and updates original evidence`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store, modelRequired = true)
        val evidence = coordinator.beginWindowCapture("private-window-image", 123456L)
        assertEquals(null, evidence.mediaStoreId)
        val result = coordinator.retryCaptureWithFeedback(evidence, emptyList(),
            com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiFieldCandidate(
                merchant = "测试商店", amount = 12.5, eventType = "EXPENSE",
                categoryHint = "饮食消费/零食水果", ledgerRemark = "零食"), null)
        assertEquals(result.toString(), ScreenshotCaptureDecision.IMPORTED, result.decision)
        assertEquals(1, store.evidenceRows.size)
        assertEquals(evidence.id, store.evidenceRows.single().id)
        assertNotNull(store.evidenceRows.single().linkedExpenseId)
        assertEquals(1, store.savedEvents.size)
    }

    @Test
    fun `partial model refund retains direction platform final remark and a usable timestamp`() = runTest {
        val reviews = FakeCaptureReviewRepository()
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store, modelRequired = true, reviewRepository = reviews)
        coordinator.captureWithFeedback(candidate(9990L), emptyList(), assetId = "partial-refund",
            modelFailureReason = "模型未能确认分类",
            aiCandidate = com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiFieldCandidate(
                merchant = "测试商店", amount = 12.5, eventType = "REFUND", platform = "支付宝",
                productName = "退回货款", ledgerRemark = "测试商店退款"))
        val draft = reviews.pending.single().draft
        assertEquals(EventType.REFUND, draft.eventType)
        assertEquals(SourceType.ALIPAY, draft.sourceType)
        assertEquals("测试商店退款", draft.displayRemark)
        assertNotNull(draft.timestamp)
        assertTrue(store.savedEvents.isEmpty())
    }

    @Test
    fun `missing final remark retains known fields in review and never writes a ledger row`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val reviews = FakeCaptureReviewRepository()
        val coordinator = ScreenshotEvidenceCoordinator(persistence = store, modelRequired = true,
            reviewRepository = reviews)
        val result = coordinator.captureWithFeedback(candidate(9987L), emptyList(),
            assetId = "retained-image",
            modelFailureReason = "缺少有效字段：备注",
            aiCandidate = com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiFieldCandidate(
                merchant = "测试商店", amount = 12.5, categoryHint = "餐饮消费/零食水果",
                productName = "零食共10件", eventType = "EXPENSE"))
        assertEquals(ScreenshotCaptureDecision.REQUIRES_REVIEW, result.decision)
        assertTrue(store.savedEvents.isEmpty())
        assertEquals("retained-image", store.evidenceRows.single().assetId)
        val draft = reviews.pending.single().draft
        assertEquals("测试商店", draft.merchant)
        assertEquals(12.5, draft.amount)
        assertEquals("零食共10件", draft.ledgerNote)
    }

    @Test
    fun `model mode admits order payment bank and active delivery screens`() {
        val coordinator = ScreenshotEvidenceCoordinator(FakeScreenshotCapturePersistence(), modelRequired = true)
        listOf(
            "订单已送达\n湘当有饭 >\n共5件\n价格明细\n实付 ￥35.60\n收货地址 示例地址\n下单时间 2026-09-12 12:19\n支付方式 支付宝",
            "账单详情\n商户 测试便利店\n-12.50\n交易时间 2026-09-13 10:00\n交易单号 20260913001",
            "交易明细\n-120.00\n交易日期 2026-09-13\n对方户名 测试商户",
            "支付成功\n￥20.00\n收款方 测试商店\n支付方式 微信支付",
            "行程详情\n付款金额 ￥18.00\n交易时间 2026-09-13 10:00\n订单号 123456",
            "骑士正赶往商家\n距商家707m\n商家已出餐\n送至 示例地址\n联系商家\n取消订单"
        ).forEach { assertTrue(it, coordinator.isLikelyTransaction(listOf(candidateText(it)))) }
    }

    @Test
    fun `model mode filters non billing screens before showing any prompt`() {
        val coordinator = ScreenshotEvidenceCoordinator(FakeScreenshotCapturePersistence(), modelRequired = true)
        val unrelated = listOf(
            "微信\n张三\n实付 35.60\n你看这个订单\n发送",
            "淘宝\n推荐\n实付 35.60\n加入购物车\n立即购买",
            "抖音\n关注 推荐\n优惠后 ￥19.90\n直播中",
            "中国工商银行\n首页\n账户余额 ￥20000.00\n理财推荐",
            "携程\n首页\n酒店 ￥199 起\n限时抢购",
            "高德地图\n附近\n打车优惠 ￥20\n导航",
            "南枫记\n费用与用量\n实付 35.60\n调用失败",
            "微信\n张三\n订单详情\n商户：测试商店\n实付 ￥35.60\n支付方式 微信\n发送",
            ""
        )
        unrelated.forEach { assertTrue(it, !coordinator.isLikelyTransaction(listOf(candidateText(it)))) }
    }

    @Test
    fun `retry reuses pending evidence and links model result instead of insertion conflict`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(persistence = store, modelRequired = true)
        val image = candidate(9983L)
        val ocr = listOf(candidateText("订单信息 湘当有饭 实付 35.60"))
        coordinator.captureWithFeedback(image, ocr, assetId = "retained-image")
        val original = store.evidenceRows.single()
        store.existingByMediaStoreId = original
        store.insertResult = -1L // The real Room unique MediaStore constraint.
        val result = coordinator.captureWithFeedback(image, ocr, assetId = "retained-image",
            retryEvidenceId = original.id,
            aiCandidate = com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiFieldCandidate(
                merchant = "湘当有饭", amount = 35.6, categoryHint = "饮食消费/外卖聚餐",
                platform = "淘宝", transactionTimeText = "2026-09-12 12:19:40", eventType = "EXPENSE"))
        assertEquals(ScreenshotCaptureDecision.IMPORTED, result.decision)
        assertEquals(1, store.evidenceRows.size)
        assertEquals(original.id, store.evidenceRows.single().id)
        assertEquals(1L, store.evidenceRows.single().linkedExpenseId)
        assertEquals(SourceType.TAOBAO, store.savedEvents.single().sourceType)
        store.existingByMediaStoreId = store.evidenceRows.single()
        val repeated = coordinator.captureWithFeedback(image, ocr, assetId = "retained-image",
            retryEvidenceId = original.id,
            aiCandidate = com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiFieldCandidate(
                merchant = "湘当有饭", amount = 35.6, categoryHint = "饮食消费/外卖聚餐", eventType = "EXPENSE"))
        assertEquals(ScreenshotCaptureDecision.REQUIRES_REVIEW, repeated.decision)
        assertEquals(1, store.savedEvents.size)
    }

    @Test
    fun `model required never writes locally parseable order without complete model`() = runTest {
        val inputs = listOf(null,
            com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiFieldCandidate(merchant = "湘当有饭", amount = 35.6),
            com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiFieldCandidate(merchant = "客服", amount = 35.6,
                categoryHint = "饮食消费/外卖聚餐", eventType = "EXPENSE"))
        inputs.forEach { model ->
            val store = FakeScreenshotCapturePersistence()
            val coordinator = ScreenshotEvidenceCoordinator(persistence = store, modelRequired = true,
                personalPreferenceFor = { null })
            val result = coordinator.captureWithFeedback(candidate(9980L),
                listOf(candidateText("订单信息\n湘当有饭>\n实付 ¥35.60\n下单时间 2026-09-12 12:19:40")),
                aiCandidate = model)
            assertEquals(ScreenshotCaptureDecision.REQUIRES_REVIEW, result.decision)
            assertTrue(store.savedEvents.isEmpty())
        }
    }

    @Test
    fun `learned snack category overrides model coffee category and retains model product`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        var lookedUpMerchant = ""
        val coordinator = ScreenshotEvidenceCoordinator(persistence = store, modelRequired = true,
            personalPreferenceFor = { event ->
                lookedUpMerchant = event.normalizedMerchant
                CategoryChoice(L1Category.FOOD, "零食水果")
            })
        val result = coordinator.captureWithFeedback(candidate(9981L),
            listOf(candidateText("订单信息\n客服\n商品 早餐\n实付款 ¥99.00\n去申请")),
            aiCandidate = com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiFieldCandidate(
                merchant = "湘当有饭", amount = 35.6, categoryHint = "饮食消费/饮料咖啡", remark = "海盐薯片",
                platform = "淘宝", transactionTimeText = "2026-09-12 12:19:40", eventType = "EXPENSE"))
        assertEquals(ScreenshotCaptureDecision.IMPORTED, result.decision)
        val event = store.savedEvents.single()
        assertEquals("湘当有饭", event.merchant)
        assertEquals("湘当有饭", lookedUpMerchant)
        assertEquals(35.6, event.amount, 0.001)
        assertEquals(L1Category.FOOD, event.l1Category)
        assertEquals("零食水果", event.l2Category)
        assertEquals("海盐薯片", event.ledgerNote)
        assertTrue(event.modelAuthoritative)
        assertEquals("PERSONAL_LEARNING_APPLIED", result.categoryDecisionOrigin)
    }

    @Test
    fun `late personal learning cannot leave model category in saved screenshot ledger`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        var lookupCount = 0
        val coordinator = ScreenshotEvidenceCoordinator(
            persistence = store,
            modelRequired = true,
            personalPreferenceFor = {
                lookupCount++
                if (lookupCount == 1) null else CategoryChoice(L1Category.FOOD, "零食水果")
            }
        )

        coordinator.captureWithFeedback(
            candidate(9_982L),
            listOf(candidateText("订单信息\\n湘当有饭\\n实付款 ¥35.60")),
            aiCandidate = com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiFieldCandidate(
                merchant = "湘当有饭", amount = 35.6, categoryHint = "饮食消费/饮料咖啡",
                platform = "淘宝", transactionTimeText = "2026-09-12 12:19:40", eventType = "EXPENSE"
            )
        )

        assertEquals("烟酒茶", store.savedEvents.single().l2Category)
        assertEquals(listOf(CategoryChoice(L1Category.FOOD, "零食水果")), store.reconciledCategories)
        assertEquals("已按个人分类学习修正分类", store.updatedEvidence.last().decisionReason)
    }

    @Test
    fun `model non transaction does not write despite payment words in OCR`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(persistence = store, modelRequired = true)
        coordinator.captureWithFeedback(candidate(9982L), listOf(candidateText("支付成功 实付 ¥35.6")),
            aiCandidate = com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiFieldCandidate(eventType = "NOT_TRANSACTION"))
        assertTrue(store.savedEvents.isEmpty())
    }

    @Test
    fun `category-missing first pass still applies learned preference before creating review`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        var lookupMerchant = ""
        val coordinator = ScreenshotEvidenceCoordinator(
            persistence = store,
            personalPreferenceFor = { event ->
                lookupMerchant = event.normalizedMerchant
                CategoryChoice(L1Category.SHOPPING, "日用百货")
            }
        )

        val feedback = coordinator.captureWithFeedback(
            candidate(9_997L),
            listOf(
                candidateText(
                    "订单信息\n" +
                        "示例杂货铺（相城店）>\n" +
                        "家庭补给套装\n" +
                        "实付款 ¥20.00\n" +
                        "淘宝订单"
                )
            )
        )

        assertEquals(ScreenshotCaptureDecision.IMPORTED, feedback.decision)
        assertEquals("示例杂货铺", lookupMerchant)
        assertEquals(CategoryChoice(L1Category.SHOPPING, "日用百货"), store.savedEvents.single().let {
            CategoryChoice(it.l1Category, it.l2Category)
        })
    }

    @Test
    fun `automatic screenshot passes learned preference into the central category decision`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(
            persistence = store,
            personalPreferenceFor = { CategoryChoice(L1Category.MEMBERSHIP, "AI") }
        )
        val aiCandidate = candidateText("支付成功\n商户：杭州深度求索\n实付：¥19.99\n分类建议：数字服务/网络服务")
            .copy(origin = OcrRecognitionEvidence(
                recognizerKind = OcrRecognizerKind.AI,
                preprocessKind = OcrPreprocessKind.AI_STRUCTURED
            ))

        val feedback = coordinator.captureWithFeedback(candidate(9_998L), listOf(aiCandidate))

        assertEquals(ScreenshotCaptureDecision.IMPORTED, feedback.decision)
        assertEquals(L1Category.MEMBERSHIP, store.savedEvents.single().l1Category)
        assertEquals("AI", store.savedEvents.single().l2Category)
    }

    @Test
    fun `repeated grocery screenshot passes learned preference into final category decision`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        var preferenceLookups = 0
        val coordinator = ScreenshotEvidenceCoordinator(
            persistence = store,
            personalPreferenceFor = {
                preferenceLookups += 1
                CategoryChoice(L1Category.FOOD, "零食水果")
            }
        )

        val feedback = coordinator.captureWithFeedback(
            candidate(10_000L),
            listOf(
                candidateText(
                    "订单已完成\n" +
                        "闪购星马快送超市（相城店）>\n" +
                        "新鲜金黄大香蕉等12件商品\n" +
                        "实付款 ¥22.94\n" +
                        "淘宝闪购\n" +
                        "订单信息"
                )
            )
        )

        assertEquals(ScreenshotCaptureDecision.IMPORTED, feedback.decision)
        assertEquals(2, preferenceLookups)
        assertEquals(L1Category.FOOD, store.savedEvents.single().l1Category)
        assertEquals("零食水果", store.savedEvents.single().l2Category)
    }

    @Test
    fun `complete AI draft commits immediately without opening a review task`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val reviews = FakeCaptureReviewRepository()
        val coordinator = ScreenshotEvidenceCoordinator(store, reviewRepository = reviews)
        val aiCandidate = candidateText("支付成功\n商户：杭州深度求索\n实付：¥19.99\n分类建议：数字服务/网络服务")
            .copy(
                origin = OcrRecognitionEvidence(
                    recognizerKind = OcrRecognizerKind.AI,
                    preprocessKind = OcrPreprocessKind.AI_STRUCTURED
                )
            )

        val feedback = coordinator.captureWithFeedback(candidate(9_999L), listOf(aiCandidate))

        assertEquals(ScreenshotCaptureDecision.IMPORTED, feedback.decision)
        assertEquals("杭州深度求索", store.savedEvents.single().merchant)
        assertEquals(19.99, store.savedEvents.single().amount, 0.001)
        assertTrue(reviews.pending.isEmpty())
    }

    @Test
    fun `payment success page chooses actual payment over original amount and discount without ad content`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)

        val paymentCandidate = candidateText("""
                支付成功
                ¥19.99
                杭州深度求索
                ¥20.00
                百次立减 -¥0.01
                交易方式 北京银行信用购
                支付有礼 获得官方补贴
                淘宝闪购 外卖餐补
            """.trimIndent())
        val feedback = coordinator.captureWithFeedback(
            candidate(10_001L),
            listOf(paymentCandidate)
        )

        assertEquals(ScreenshotCaptureDecision.IMPORTED, feedback.decision)
        assertEquals(19.99, store.savedEvents.single().amount, 0.001)
        assertEquals("杭州深度求索", store.savedEvents.single().merchant)
    }

    @Test
    fun `collection success without merchant still gets transaction prompt instead of silent ignore`() = runTest {
        val coordinator = ScreenshotEvidenceCoordinator(FakeScreenshotCapturePersistence())
        val candidates = listOf(candidateText("""
            聚合收款
            付款成功
            ¥20.00
            交易时间：2026-08-04 23:08:43
            支付方式：支付宝
            交易单号：100426080423084396858442
        """.trimIndent()))

        assertTrue(coordinator.isLikelyTransaction(candidates))
        assertEquals(
            ScreenshotCaptureDecision.REQUIRES_REVIEW,
            coordinator.capture(candidate(10_002L), candidates)
        )
    }

    @Test
    fun `bill detail prefers visible bill subject over product reward and payee labels`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)

        val decision = coordinator.capture(
            candidate(10_003L),
            listOf(candidateText("""
                账单详情
                阿里云
                -20.00
                交易成功
                支付时间 2026-08-06 05:38:56
                商品说明 充值：阿里云服务购买
                支付奖励 立即领取9积分
                收款方全称 阿里云计算有限公司
            """.trimIndent()))
        )

        assertEquals(ScreenshotCaptureDecision.IMPORTED, decision)
        val event = store.savedEvents.single()
        assertEquals(20.0, event.amount, 0.001)
        assertEquals("阿里云", event.merchant)
        assertEquals(L1Category.DIGITAL_SERVICE, event.l1Category)
        assertEquals("网络服务", event.l2Category)
        assertEquals("阿里云服务购买", event.ledgerNote)
    }

    @Test
    fun `manual image evidence persists the same screenshot analysis summary as automatic capture`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)
        val candidates = listOf(
            candidateText(
                "尊敬的黑金会员，本单已提前2分钟送达\n满佳喜超市(相城中心店)>\n实付款\n¥27.65\n安心闪购"
            ).copy(
                lines = listOf(
                    com.nanzhufeng.expensecapture.data.importexport.OcrLineBox("尊敬的黑金会员，本单已提前2分钟送达", 40, 100, 800, 150),
                    com.nanzhufeng.expensecapture.data.importexport.OcrLineBox("满佳喜超市(相城中心店)>", 64, 505, 685, 556),
                    com.nanzhufeng.expensecapture.data.importexport.OcrLineBox("实付款", 83, 941, 266, 1003),
                    com.nanzhufeng.expensecapture.data.importexport.OcrLineBox("¥27.65", 1225, 928, 1525, 1003),
                    com.nanzhufeng.expensecapture.data.importexport.OcrLineBox("安心闪购", 70, 1100, 280, 1150)
                )
            )
        )
        val initial = coordinator.beginManualEvidence(assetId = "manual-asset", capturedAt = 2_000L)
        val updated = coordinator.updateManualRecognition(
            evidence = initial,
            recognizedCandidates = candidates
        )

        val summary = ScreenshotAnalysisSummaryCodec.decode(updated.analysisSummary)
        assertEquals(ScreenshotAnalysisDecision.READY_TO_WRITE.name, summary?.decision)
        assertEquals(27.65, summary?.settlementAmount ?: 0.0, 0.001)
    }

    @Test
    fun `automatic evidence preserves replayable OCR candidate topology`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)
        val candidate = OcrTextCandidate(
            text = "订单已完成\n商品费用\n喜茶(苏州北高铁站吾悦店)>\n实付款\n¥17.50",
            spatialText = "订单已完成\n商品费用\n喜茶(苏州北高铁站吾悦店)>\n实付款 | ¥17.50",
            lines = listOf(
                OcrLineBox("实付款", left = 80, top = 120, right = 240, bottom = 168),
                OcrLineBox("¥17.50", left = 860, top = 120, right = 1_000, bottom = 168)
            ),
            origin = OcrRecognitionEvidence(
                recognizerKind = OcrRecognizerKind.CHINESE,
                preprocessKind = OcrPreprocessKind.PAYMENT_TOTAL_CROP,
                segmentIndex = 2,
                segmentCount = 4,
                segmentTop = 120,
                segmentBottom = 480,
                sourceImageWidth = 1_080,
                sourceImageHeight = 2_400
            )
        )

        coordinator.capture(candidate(35L), recognizedCandidates = listOf(candidate))

        val storedSummary = store.evidenceRows.single().analysisSummary
        assertTrue(storedSummary.contains("\"ocrCandidates\""))
        assertTrue(storedSummary.contains("\"PAYMENT_TOTAL_CROP\""))
        assertTrue(storedSummary.contains("\"segmentTop\":120"))
        assertTrue(storedSummary.contains("\"left\":80"))
    }

    @Test
    fun `capture coordinator exposes the same coordinate aware analysis used before persistence`() {
        val coordinator = ScreenshotEvidenceCoordinator(FakeScreenshotCapturePersistence())

        val analysis = coordinator.analyze(
            candidates = listOf(
                candidateText(
                    "尊敬的黑金会员，本单已提前2分钟送达\n满佳喜超市(相城中心店)>\n实付款\n¥27.65\n订单信息\n期望时间 7月12日19:56-20:11"
                ).copy(
                    lines = listOf(
                        com.nanzhufeng.expensecapture.data.importexport.OcrLineBox("尊敬的黑金会员，本单已提前2分钟送达", 40, 100, 800, 150),
                        com.nanzhufeng.expensecapture.data.importexport.OcrLineBox("满佳喜超市(相城中心店)>", 64, 505, 685, 556),
                        com.nanzhufeng.expensecapture.data.importexport.OcrLineBox("实付款", 83, 941, 266, 1003),
                        com.nanzhufeng.expensecapture.data.importexport.OcrLineBox("¥27.65", 1225, 928, 1525, 1003),
                        com.nanzhufeng.expensecapture.data.importexport.OcrLineBox("订单信息", 70, 1200, 280, 1250),
                        com.nanzhufeng.expensecapture.data.importexport.OcrLineBox("期望时间 7月12日19:56-20:11", 70, 1300, 900, 1350)
                    )
                )
            ),
            capturedAt = 2_000L
        )

        assertEquals(ScreenshotAnalysisDecision.READY_TO_WRITE, analysis.decision)
        assertEquals(27.65, analysis.orderEvidence.settlementAmount?.value ?: 0.0, 0.001)
    }

    @Test
    fun `automatic ledger revalidation keeps one write permit from candidate read through evidence update`() = runTest {
        val gate = LedgerMutationGate()
        val persistence = BlockingRevalidationScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(persistence, mutationGate = gate)

        val revalidate = async { coordinator.revalidateAutomaticLedger() }
        persistence.firstCandidateRead.await()
        persistence.repairStarted.await()

        val pause = async { gate.pauseAndAwaitIdle() }
        yield()
        assertTrue("恢复不得在重校验仍可能使用旧 local ID 时取得 lease", !pause.isCompleted)

        persistence.allowRepair.complete(Unit)
        revalidate.await()
        val lease = pause.await()
        assertEquals(1, persistence.repairCalls)
        assertEquals(1, persistence.updateCalls)

        val revalidateWhilePaused = async { coordinator.revalidateAutomaticLedger() }
        yield()
        assertTrue("恢复 lease 期间不得读取旧 evidence", !persistence.secondCandidateRead.isCompleted)
        assertEquals("恢复 lease 期间不得修正旧流水", 1, persistence.repairCalls)
        assertEquals("恢复 lease 期间不得回写旧 evidence", 1, persistence.updateCalls)

        lease.close()
        revalidateWhilePaused.await()
        persistence.secondCandidateRead.await()
    }

    @Test
    fun `automatic ledger revalidation never replaces a credible merchant with worse OCR`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        store.automaticLedgerCandidates += ScreenshotEvidenceEntity(
            id = 227L,
            mediaStoreId = 227L,
            contentUri = "content://media/227",
            capturedAt = 1_784_005_370_935L,
            observedAt = 1_784_005_370_935L,
            rawText = "订单信息\n商品费用\n凉皮大王肉史慎(星河中心店)>\n共7件\n合计¥32.93",
            parsedAmount = 32.93,
            parsedMerchant = "南枫记·示例餐厅(星河中心店)",
            linkedExpenseId = 13_229L,
            decision = ScreenshotCaptureDecision.IMPORTED,
            decisionReason = "历史正确账目"
        )

        ScreenshotEvidenceCoordinator(store).revalidateAutomaticLedger()

        assertEquals(0, store.repairCalls)
    }

    @Test
    fun `model history revalidation changes only category when personal learning now matches`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val evidence = ScreenshotEvidenceEntity(
            id = 228L,
            mediaStoreId = 228L,
            contentUri = "content://media/228",
            capturedAt = 2_000L,
            observedAt = 2_000L,
            rawText = "不可改写的历史原文",
            parsedAmount = 35.6,
            parsedMerchant = "湘当有饭湖南下饭菜",
            linkedExpenseId = 13_230L,
            decision = ScreenshotCaptureDecision.IMPORTED,
            decisionReason = "旧模型分类"
        )
        store.automaticLedgerCandidates += evidence
        val coordinator = ScreenshotEvidenceCoordinator(
            persistence = store,
            modelRequired = true,
            personalPreferenceFor = { CategoryChoice(L1Category.FOOD, "外卖") }
        )

        coordinator.revalidateAutomaticLedger()

        assertEquals(listOf(CategoryChoice(L1Category.FOOD, "外卖")), store.reconciledCategories)
        assertEquals(0, store.repairCalls)
        assertEquals("已按个人分类学习修正分类", store.updatedEvidence.single().decisionReason)
        assertEquals(35.6, store.updatedEvidence.single().parsedAmount ?: 0.0, 0.001)
        assertEquals("湘当有饭湖南下饭菜", store.updatedEvidence.single().parsedMerchant)
    }

    @Test
    fun `automatic capture keeps one write permit from evidence through ledger completion`() = runTest {
        val gate = LedgerMutationGate()
        val persistence = BlockingScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(persistence, mutationGate = gate)

        val capture = async {
            coordinator.capture(
                candidate = candidate(700L),
                recognizedCandidates = listOf(candidateText("交易成功\\n商户：美团外卖\\n实付：¥17.50"))
            )
        }
        persistence.evidenceWritten.await()

        val pause = async { gate.pauseAndAwaitIdle() }
        yield()
        assertTrue("恢复不得在旧截图尚未完成流水与 evidence 更新时取得 lease", !pause.isCompleted)

        persistence.allowLedger.complete(Unit)
        assertEquals(ScreenshotCaptureDecision.IMPORTED, capture.await())
        val lease = pause.await()
        assertEquals(1, persistence.evidenceRows.size)
        assertEquals(1L, persistence.evidenceRows.single().linkedExpenseId)
        lease.close()
    }

    @Test
    fun insertConflictWithoutSameResolvedAssetRequiresReview() = runTest {
        val store = FakeScreenshotCapturePersistence().apply {
            insertResult = -1L
            existingByMediaStoreId = ScreenshotEvidenceEntity(
                id = 99L,
                mediaStoreId = 77L,
                contentUri = "legacy",
                capturedAt = 1L,
                observedAt = 1L,
                rawText = "legacy",
                decision = ScreenshotCaptureDecision.IMPORTED,
                decisionReason = "legacy",
                assetId = null
            )
        }
        val coordinator = ScreenshotEvidenceCoordinator(store)

        val decision = coordinator.capture(
            candidate = candidate(77L),
            recognizedCandidates = listOf(candidateText("交易成功\n商户：美团外卖\n实付：¥17.50")),
            assetId = "new-asset"
        )

        assertEquals(ScreenshotCaptureDecision.REQUIRES_REVIEW, decision)
        assertTrue(store.savedEvents.isEmpty())
    }

    @Test
    fun insertConflictWithSameResolvedAssetIsConfirmedDuplicate() = runTest {
        val store = FakeScreenshotCapturePersistence().apply {
            insertResult = -1L
            existingByMediaStoreId = ScreenshotEvidenceEntity(
                id = 99L,
                mediaStoreId = 78L,
                contentUri = "same",
                capturedAt = 1L,
                observedAt = 1L,
                rawText = "same",
                decision = ScreenshotCaptureDecision.DUPLICATE,
                decisionReason = "same",
                assetId = "same-asset"
            )
        }
        val coordinator = ScreenshotEvidenceCoordinator(store)

        val decision = coordinator.capture(
            candidate = candidate(78L),
            recognizedCandidates = listOf(candidateText("交易成功\n商户：美团外卖\n实付：¥17.50")),
            assetId = "same-asset"
        )

        assertEquals(ScreenshotCaptureDecision.DUPLICATE, decision)
        assertTrue(store.savedEvents.isEmpty())
    }

    @Test
    fun statusTextWithoutOrderFieldsIsIgnored() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)

        val decision = coordinator.capture(
            candidate = candidate(7L),
            recognizedCandidates = listOf(candidateText("交易成功 ¥17.50\n支付方式 美团月付"))
        )

        assertEquals(ScreenshotCaptureDecision.IGNORED, decision)
        assertEquals(0, store.savedEvents.size)
        assertTrue(store.evidenceRows.isEmpty())
    }

    @Test
    fun completeSingleOrderScreenshotCanUseExistingDedupedLedgerWrite() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)

        val decision = coordinator.capture(
            candidate = candidate(8L),
            recognizedCandidates = listOf(candidateText("交易成功\n商户：美团外卖\n实付：¥17.50"))
        )

        assertEquals(ScreenshotCaptureDecision.IMPORTED, decision)
        assertEquals(1, store.savedEvents.size)
        assertEquals("美团外卖", store.savedEvents.single().merchant)
    }

    @Test
    fun corroboratedGaodeRideRolesEnterTransactionAnalysis() {
        val coordinator = ScreenshotEvidenceCoordinator(FakeScreenshotCapturePersistence())

        assertTrue(
            coordinator.isLikelyTransaction(
                listOf(
                    candidateText(
                        """
                        里程+1
                        支付成功
                        风韵-特快车1李师傅·苏EBT6755
                        12.93元动态调价2.59元
                        全程1公里,5分钟实时单
                        """.trimIndent()
                    )
                )
            )
        )
    }

    @Test
    fun isolatedRideStatusOrAmountStillDoesNotEnterTransactionAnalysis() {
        val coordinator = ScreenshotEvidenceCoordinator(FakeScreenshotCapturePersistence())

        listOf(
            "支付成功\n12.93元",
            "全程1公里，5分钟",
            "高德打车\n最高立减200元",
            "实时单\n某师傅·苏A12345"
        ).forEach { rawText ->
            assertTrue(
                rawText,
                !coordinator.isLikelyTransaction(listOf(candidateText(rawText)))
            )
        }
    }

    @Test
    fun orderPageRoleCombinationStartsFeedbackEvenWhenQuickOcrMissesTheAmountDigits() {
        val coordinator = ScreenshotEvidenceCoordinator(FakeScreenshotCapturePersistence())
        val partialPreflight = """
            商家正在备餐
            改订单信息
            联系商家
            取消订单
            价格明细
            实付
            订单号
        """.trimIndent()

        assertTrue(coordinator.isLikelyTransaction(listOf(candidateText(partialPreflight))))
    }

    @Test
    fun commerceOrderRolesStartFeedbackWithoutWaitingForACompletedLifecycleLabel() {
        val coordinator = ScreenshotEvidenceCoordinator(FakeScreenshotCapturePersistence())
        val partialJdPreflight = """
            京东
            订单详情
            星河数码专营店 >
            便携充电器套装
            实际支付 ¥299.00
            付款方式 微信支付
        """.trimIndent()

        assertTrue(coordinator.isLikelyTransaction(listOf(candidateText(partialJdPreflight))))
    }

    @Test
    fun activeDeliveryOrderStartsFeedbackWithoutSettlementAmount() {
        val coordinator = ScreenshotEvidenceCoordinator(FakeScreenshotCapturePersistence())
        val activeDeliveryPage = """
            骑士正赶往商家
            距商家707m｜5分钟
            商家已出餐
            Hi～我是您的订单助手
            预计13:29-13:44
            送至 星河商务中心
            改订单信息
            联系商家
            联系骑士
            催单
            取消订单
        """.trimIndent()

        assertTrue(coordinator.isLikelyTransaction(listOf(candidateText(activeDeliveryPage))))
    }

    @Test
    fun isolatedDeliveryWordsStillDoNotStartFeedback() {
        val coordinator = ScreenshotEvidenceCoordinator(FakeScreenshotCapturePersistence())

        listOf(
            "骑士",
            "预计13:29-13:44",
            "联系骑士",
            "商家已出餐",
            "送至 星河商务中心"
        ).forEach { rawText ->
            assertTrue(rawText, !coordinator.isLikelyTransaction(listOf(candidateText(rawText))))
        }
    }

    @Test
    fun isolatedOrderControlOrServicePromiseDoesNotStartFeedback() {
        val coordinator = ScreenshotEvidenceCoordinator(FakeScreenshotCapturePersistence())

        listOf(
            "联系商家",
            "修改",
            "服务 超20分钟免单 送达赔2元 可叠加红包",
            "价格明细"
        ).forEach { rawText ->
            assertTrue(rawText, !coordinator.isLikelyTransaction(listOf(candidateText(rawText))))
        }
    }

    @Test
    fun refundWithAmbiguousAmountsIsRetainedForReviewWithoutExpense() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)

        val decision = coordinator.capture(
            candidate = candidate(93L),
            recognizedCandidates = listOf(
                candidateText(
                    """
                    退款成功
                    IPASON攀升官方旗舰店
                    微星RTX4090 SUPRIM超龙X 24G
                    订单号:230303-385110568620337
                    ¥45599 实付15598 (免运费)
                    """.trimIndent()
                )
            )
        )

        assertEquals(ScreenshotCaptureDecision.REQUIRES_REVIEW, decision)
        assertTrue(store.savedEvents.isEmpty())
        assertEquals("缺少可确认商户", store.evidenceRows.single().decisionReason)
    }

    @Test
    fun `capture feedback exposes the same specific reason persisted for review`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)

        val feedback = coordinator.captureWithFeedback(
            candidate = candidate(94L),
            recognizedCandidates = listOf(
                candidateText(
                    """
                    退款成功
                    IPASON攀升官方旗舰店
                    微星RTX4090 SUPRIM超龙X 24G
                    订单号:230303-385110568620337
                    ¥45599 实付15598 (免运费)
                    """.trimIndent()
                )
            )
        )

        assertEquals(ScreenshotCaptureDecision.REQUIRES_REVIEW, feedback.decision)
        assertEquals("缺少可确认商户", feedback.userFacingReason)
        assertEquals(feedback.userFacingReason, store.evidenceRows.single().decisionReason)
    }

    @Test
    fun `qualified category conflict persists one review task after its evidence`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val reviews = RecordingCaptureReviewRepository()
        val coordinator = ScreenshotEvidenceCoordinator(store, reviewRepository = reviews)
        val order = "订单信息\n商品费用\n满佳喜超市(相城中心店)>\nQQ糖\n抽纸巾\n实付款 ¥27.25"

        val feedback = coordinator.captureWithFeedback(
            candidate = candidate(251L),
            recognizedCandidates = listOf(candidateText(order))
        )

        assertEquals(ScreenshotCaptureDecision.REQUIRES_REVIEW, feedback.decision)
        assertEquals("screenshot:1", feedback.reviewTaskKey)
        assertEquals(1, store.evidenceRows.size)
        assertEquals(1, reviews.created.size)
        assertEquals(1L, reviews.created.single().sourceEvidenceId)
    }

    @Test
    fun `ambiguous ledger match creates a fully prefilled review instead of an empty form`() = runTest {
        val store = FakeScreenshotCapturePersistence().apply {
            forcedLedgerResult = NotificationLedgerWriteResult(
                expenseId = 0L,
                inserted = false,
                requiresReview = true,
                reviewReason = "同额同时间存在两条候选"
            )
        }
        val reviews = RecordingCaptureReviewRepository()
        val coordinator = ScreenshotEvidenceCoordinator(store, reviewRepository = reviews)
        val rawText = """
            苏州供电公司
            -10.00
            交易成功
            支付时间 2026-07-11 18:10:53
            缴费说明 电费
        """.trimIndent()

        val feedback = coordinator.captureWithFeedback(candidate(253L), listOf(candidateText(rawText)))

        assertEquals(ScreenshotCaptureDecision.REQUIRES_REVIEW, feedback.decision)
        val draft = reviews.created.single().draft
        assertEquals(10.0, draft.amount ?: 0.0, 0.001)
        assertEquals("苏州供电公司", draft.merchant)
        assertNotNull(draft.timestamp)
        assertNotNull(draft.l1Category)
        assertTrue(!draft.l2Category.isNullOrBlank())
    }

    @Test
    fun `ordinary image is ignored without creating a review task`() = runTest {
        val reviews = RecordingCaptureReviewRepository()
        val coordinator = ScreenshotEvidenceCoordinator(
            FakeScreenshotCapturePersistence(),
            reviewRepository = reviews
        )

        val feedback = coordinator.captureWithFeedback(
            candidate = candidate(252L),
            recognizedCandidates = listOf(candidateText("今日天气晴，适合出行"))
        )

        assertEquals(ScreenshotCaptureDecision.IGNORED, feedback.decision)
        assertEquals(null, feedback.reviewTaskKey)
        assertTrue(reviews.created.isEmpty())
    }

    @Test
    fun completedMarketplaceOrderUsesFlagshipMerchantInsteadOfStatusBarAppName() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)
        val order = """
            交易完成
            美团
            龙太姜食官方旗舰店 料音旗直播
            【龙大姜食】轻卤肥肠猪大肠... ¥97.90
            实付款 | 97.90
            订单編号
            6949348199250138872复制
        """.trimIndent()

        val first = coordinator.capture(candidate = candidate(94L), recognizedCandidates = listOf(candidateText(order)))
        val second = coordinator.capture(candidate = candidate(95L), recognizedCandidates = listOf(candidateText(order)))

        assertEquals(ScreenshotCaptureDecision.IMPORTED, first)
        assertEquals(ScreenshotCaptureDecision.DUPLICATE, second)
        assertEquals(1, store.savedEvents.size)
        assertEquals(97.90, store.savedEvents.single().amount, 0.001)
        assertEquals("龙太姜食官方旗舰店", store.savedEvents.single().merchant)
        assertEquals(order, store.savedEvents.single().rawText)
        assertEquals("龙大姜食 轻卤肥肠猪大肠", store.savedEvents.single().ledgerNote)
    }

    @Test
    fun completedJdOrderWithActualPaymentAndOrderNumberImportsExpense() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)
        val jdOrder = """
            完成
            三星京东自营官方旗舰店 >
            三星(SAMSUNG) 45W充电器
            实付款
            共减¥10 合计¥269
            订单编号
            2600875663921
            支付万式
            银行卡支付
        """.trimIndent()

        val decision = coordinator.capture(
            candidate = candidate(91L),
            recognizedCandidates = listOf(candidateText(jdOrder))
        )

        assertEquals(ScreenshotCaptureDecision.IMPORTED, decision)
        assertEquals(269.0, store.savedEvents.single().amount, 0.001)
        assertEquals("三星京东自营官方旗舰店", store.savedEvents.single().merchant)
        assertEquals(jdOrder, store.savedEvents.single().rawText)
        assertEquals("三星(SAMSUNG) 45W充电器", store.savedEvents.single().ledgerNote)

        val duplicate = coordinator.capture(
            candidate = candidate(92L),
            recognizedCandidates = listOf(candidateText(jdOrder))
        )

        assertEquals(ScreenshotCaptureDecision.DUPLICATE, duplicate)
        assertEquals(1, store.savedEvents.size)
    }

    @Test
    fun jdOrderVariantResolvesFieldsIndependentlyWithoutRigidPageTemplate() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)
        val jdOrderVariant = """
            京东
            订单详情
            订单已完成
            星河数码专营店 >
            便携充电器套装
            商品总额 ¥329.00
            优惠 ¥30.00
            实际支付 ¥299.00
            付款方式 微信支付
        """.trimIndent()

        val decision = coordinator.capture(
            candidate = candidate(196L),
            recognizedCandidates = listOf(candidateText(jdOrderVariant))
        )

        assertEquals(ScreenshotCaptureDecision.IMPORTED, decision)
        val event = store.savedEvents.single()
        assertEquals("星河数码专营店", event.merchant)
        assertEquals(299.0, event.amount, 0.001)
        assertEquals(SourceType.JD_BAITIAO, event.sourceType)
        assertEquals(L1Category.SHOPPING, event.l1Category)
        assertEquals("数码硬件", event.l2Category)
    }

    @Test
    fun inProgressMarketplaceOrderUsesSharedRolesAndProductSemanticsWithoutAPlatformTemplate() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)
        val order = """
            正在出库
            订单编号 8642097315486207
            国星河家请纸品自营旗舰店
            进店>
            星河湿厕纸家庭装
            共5件
            实付款
            共减¥27.35 合计¥86.40
            支付方式 白条
            京东快递 您的订单已经进入仓库准备
        """.trimIndent()

        val decision = coordinator.capture(
            candidate = candidate(197L),
            recognizedCandidates = listOf(
                candidateText(
                    order,
                    lines = listOf(
                        OcrLineBox("订单编号 8642097315486207", 64, 700, 1_070, 750),
                        OcrLineBox("国星河家请纸品自营旗舰店", 73, 858, 747, 901),
                        OcrLineBox("进店>", 950, 898, 1_060, 935),
                        OcrLineBox("实付款", 64, 1_599, 188, 1_638),
                        OcrLineBox("共减¥27.35 合计¥86.40", 510, 1_595, 1_073, 1_639),
                        OcrLineBox("星河湿厕纸家庭装", 185, 2_166, 529, 2_200)
                    )
                )
            )
        )

        assertEquals(ScreenshotCaptureDecision.IMPORTED, decision)
        val event = store.savedEvents.single()
        assertEquals("星河家清纸品自营旗舰店", event.merchant)
        assertEquals(86.40, event.amount, 0.001)
        assertEquals(SourceType.JD_BAITIAO, event.sourceType)
        assertEquals(L1Category.SHOPPING, event.l1Category)
        assertEquals("日用百货", event.l2Category)
    }

    @Test
    fun missingMerchantDoesNotEraseIndependentJdAmountAndPlatformEvidence() {
        val coordinator = ScreenshotEvidenceCoordinator(FakeScreenshotCapturePersistence())
        val candidates = listOf(
            candidateText(
                """
                京东
                订单详情
                订单已完成
                便携充电器套装
                商品总额 ¥329.00
                优惠 ¥30.00
                实际支付 ¥299.00
                付款方式 微信支付
                """.trimIndent()
            )
        )

        val analysis = coordinator.analyze(candidates, candidate(197L).createdAtMillis)

        assertEquals(ScreenshotAnalysisDecision.REQUIRES_REVIEW, analysis.decision)
        assertEquals(299.0, analysis.orderDecision.reviewSuggestion?.draft?.amount ?: 0.0, 0.001)
        assertEquals(SourceType.JD_BAITIAO, analysis.orderDecision.reviewSuggestion?.draft?.sourceType)
        assertTrue(analysis.orderDecision.reviewSuggestion?.issues.orEmpty().any {
            it.code == com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewIssueCode.MISSING_MERCHANT
        })
    }

    @Test
    fun completedMeituanOrderPageWithMerchantAndTotalImportsExpense() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)

        val decision = coordinator.capture(
            candidate = candidate(9L),
            recognizedCandidates = listOf(
                candidateText("商品待取件\n订单信息\n商品费用\n喜茶(苏州北高铁站吾悦店) >\n共4件\n合计¥17.5")
            )
        )

        assertEquals(ScreenshotCaptureDecision.IMPORTED, decision)
        assertEquals(17.5, store.savedEvents.single().amount, 0.001)
        assertEquals("喜茶(苏州北高铁站吾悦店)", store.savedEvents.single().merchant)
    }

    @Test
    fun `long Meituan detail uses explicit paid total and expected time when order time is absent`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)
        val capturedAt = LocalDateTime.of(2026, 7, 13, 12, 23)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

        val decision = coordinator.capture(
            candidate = ScreenshotMediaCandidate(
                id = 109L,
                contentUri = "content://media/109",
                relativePath = "Pictures/Screenshots/",
                createdAtMillis = capturedAt
            ),
            recognizedCandidates = listOf(
                candidateText(
                    "尊敬的黑金会员，本单已提前21分钟送达\n" +
                        "星马快送超市（相城店） >\n共15件\n" +
                        "实付款 ¥33.09\n订单信息\n期望时间 6月30日16:21-16:36\n" +
                        "配送服务 美团快送\n配送骑手 李教里"
                )
            )
        )

        assertEquals(ScreenshotCaptureDecision.IMPORTED, decision)
        assertEquals(33.09, store.savedEvents.single().amount, 0.001)
        assertEquals("星马快送超市（相城店）", store.savedEvents.single().merchant)
        assertEquals(SourceType.MEITUAN_MONTHLY_PAY, store.savedEvents.single().sourceType)
        val summary = ScreenshotAnalysisSummaryCodec.decode(store.evidenceRows.single().analysisSummary)
        assertEquals(ScreenshotAnalysisDecision.READY_TO_WRITE.name, summary?.decision)
        assertEquals(33.09, summary?.settlementAmount ?: 0.0, 0.001)
        assertEquals(
            LocalDateTime.of(2026, 6, 30, 16, 21)
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli(),
            store.savedEvents.single().timestamp
        )
    }

    @Test
    fun `real Meituan detail imports when delivery-service line is outside the screenshot`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)
        val capturedAt = LocalDateTime.of(2026, 7, 13, 12, 52)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

        val decision = coordinator.capture(
            candidate = ScreenshotMediaCandidate(
                id = 110L,
                contentUri = "content://media/110",
                relativePath = "Pictures/Screenshots/",
                createdAtMillis = capturedAt
            ),
            recognizedCandidates = listOf(
                candidateText(
                    "尊敬的黑金会员，本单已提前21分钟送达\n" +
                        "星马快送超市（相城店） >\n" +
                        "奇多 妙脆角魔力烧烤味玉米角 40g/袋\n" +
                        "实付款 ¥33.09\n安心闪购\n订单信息\n期望时间 6月30日16:21-16:36\n" +
                        "配送地址 星河商务中心"
                )
            )
        )

        assertEquals("已取得金额和商户", store.evidenceRows.last().decisionReason)
        assertEquals(ScreenshotCaptureDecision.IMPORTED, decision)
        assertEquals(33.09, store.savedEvents.single().amount, 0.001)
        assertEquals("星马快送超市（相城店）", store.savedEvents.single().merchant)
        assertEquals(SourceType.MEITUAN_MONTHLY_PAY, store.savedEvents.single().sourceType)
        assertEquals(
            LocalDateTime.of(2026, 6, 30, 16, 21)
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli(),
            store.savedEvents.single().timestamp
        )
    }

    @Test
    fun `Meituan dairy branch with high speed rail location imports as food`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)

        val decision = coordinator.capture(
            candidate = candidate(111L),
            recognizedCandidates = listOf(
                candidateText(
                    "尊敬的黑金会员，本单已送达\n" +
                        "艾炒酸奶（苏州高铁吾悦店） >\n" +
                        "商品费用\n实付款 ¥24.70\n安心闪购\n订单信息"
                )
            )
        )

        assertEquals(ScreenshotCaptureDecision.IMPORTED, decision)
        assertEquals(SourceType.MEITUAN_MONTHLY_PAY, store.savedEvents.single().sourceType)
        assertEquals(L1Category.FOOD, store.savedEvents.single().l1Category)
        assertEquals("烟酒茶", store.savedEvents.single().l2Category)
    }

    @Test
    fun `Meituan restaurant page does not become ecommerce from product fee label`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)

        val decision = coordinator.capture(
            candidate = candidate(119L),
            recognizedCandidates = listOf(
                candidateText(
                    "订单己完成\n订单信息\n配送服务美团快送\n" +
                        "商品费用\n南枫记·示例餐厅(星河中店) >\n台计¥24.80"
                )
            )
        )

        assertEquals(ScreenshotCaptureDecision.IMPORTED, decision)
        assertEquals(SourceType.MEITUAN_MONTHLY_PAY, store.savedEvents.single().sourceType)
        assertEquals(L1Category.FOOD, store.savedEvents.single().l1Category)
        assertEquals("外卖", store.savedEvents.single().l2Category)
    }

    @Test
    fun `Meituan order with rail words never imports as transport`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)

        val decision = coordinator.capture(
            candidate = candidate(112L),
            recognizedCandidates = listOf(
                candidateText(
                    "尊敬的黑金会员，本单已送达\n" +
                        "闪购测试商户 >\n" +
                        "高铁票 G1234 车次 乘车\n" +
                        "实付款 ¥24.70\n安心闪购\n订单信息"
                )
            )
        )

        assertEquals(ScreenshotCaptureDecision.IMPORTED, decision)
        assertEquals(SourceType.MEITUAN_MONTHLY_PAY, store.savedEvents.single().sourceType)
        assertEquals(L1Category.FOOD, store.savedEvents.single().l1Category)
        assertEquals("零食水果", store.savedEvents.single().l2Category)
    }

    @Test
    fun `real Meituan completed order OCR with order completed header imports expense`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)

        val decision = coordinator.capture(
            candidate = candidate(105L),
            recognizedCandidates = listOf(
                candidateText(
                    "尊敬的黑金会员,订单己完成\n订单信息\n期望时间立即配送\n配送服务美团快送\n" +
                        "订单号码 30220835 1711 1722 60\n下单时间 2026-07-12 13:52:00\n" +
                        "支付万式美团月付(实付¥41.1)\n商品费用\n牛约堡-牛内汉堡(高铁新城店) >\n共4件\n台计¥41.1"
                )
            )
        )

        assertEquals(ScreenshotCaptureDecision.IMPORTED, decision)
        assertEquals(41.1, store.savedEvents.single().amount, 0.001)
        assertEquals("牛约堡-牛内汉堡(高铁新城店)", store.savedEvents.single().merchant)
        assertEquals("外卖", store.savedEvents.single().l2Category)
    }

    @Test
    fun `Meituan screenshot keeps full OCR as evidence and leaves unknown product remark blank`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)
        val rawOcr = """
            尊敬的黑金会员,订单己完成
            订单信息
            配送服务美团快送
            订单号码 30220835 1711 1722 60
            下单时间 2026-07-12 13:52:00
            商品费用
            牛约堡-牛内汉堡(高铁新城店) >
            共4件
            台计¥41.1
        """.trimIndent()

        val decision = coordinator.capture(
            candidate = candidate(226L),
            recognizedCandidates = listOf(candidateText(rawOcr))
        )

        assertEquals(ScreenshotCaptureDecision.IMPORTED, decision)
        assertEquals(rawOcr, store.evidenceRows.single().rawText)
        assertEquals(rawOcr, store.savedEvents.single().rawText)
        assertEquals("", store.savedEvents.single().ledgerNote)
    }

    @Test
    fun `later Meituan order detail deduplicates by capture window and upgrades the recorded time`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)
        val first = coordinator.capture(
            candidate = candidate(101L),
            recognizedCandidates = listOf(
                candidateText("支付成功\n美团外卖\n商户：牛约堡(富铁新城店)\n实付：¥41.1")
            )
        )
        val detail = coordinator.capture(
            candidate = candidate(102L),
            recognizedCandidates = listOf(
                candidateText(
                    "订单已完成\n美团\n订单信息\n商品费用\n牛约堡(富铁新城店) >\n共4件\n合计¥41.1\n" +
                        "订单号码 302208351711172260\n下单时间 2026-07-12 13:52:00"
                )
            )
        )

        assertEquals(ScreenshotCaptureDecision.IMPORTED, first)
        assertEquals(ScreenshotCaptureDecision.DUPLICATE, detail)
        assertEquals(1, store.savedEvents.size)
        assertEquals(
            LocalDateTime.of(2026, 7, 12, 13, 52)
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli(),
            store.savedEvents.single().timestamp
        )
    }

    @Test
    fun `Meituan traditional merchant OCR deduplicates simplified merchant`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)

        val first = coordinator.capture(
            candidate = candidate(106L),
            recognizedCandidates = listOf(
                candidateText("支付成功\n美团外卖\n商户：牛约堡-牛内汉堡(高铁新城店)\n实付：¥41.1")
            )
        )
        val detail = coordinator.capture(
            candidate = candidate(107L),
            recognizedCandidates = listOf(
                candidateText(
                    "订单己完成\n订单信息\n配送服务美团快送\n订单号码 30220835 1711 1722 60\n" +
                        "下单时间 2026-07-12 13:52:00\n商品费用\n牛約堡-牛内汉堡(高铁新城店) >\n共4件\n台计¥41.1"
                )
            )
        )

        assertEquals(ScreenshotCaptureDecision.IMPORTED, first)
        assertEquals(ScreenshotCaptureDecision.DUPLICATE, detail)
        assertEquals(1, store.savedEvents.size)
    }

    @Test
    fun `Meituan screenshot records the platform instead of generic image import`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)

        val decision = coordinator.capture(
            candidate = candidate(108L),
            recognizedCandidates = listOf(
                candidateText(
                    "订单己完成\n订单信息\n配送服务美团快送\n订单号码 30220835 1711 1722 60\n" +
                        "下单时间 2026-07-12 13:52:00\n商品费用\n" +
                        "牛約堡-牛内汉堡(高铁新城店) >\n共4件\n台计¥41.1"
                )
            )
        )

        assertEquals(ScreenshotCaptureDecision.IMPORTED, decision)
        assertEquals(SourceType.MEITUAN_MONTHLY_PAY, store.savedEvents.single().sourceType)
    }

    @Test
    fun completedOrderWithTraditionalOcrLabelsImportsExpense() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)

        val decision = coordinator.capture(
            candidate = candidate(90L),
            recognizedCandidates = listOf(
                candidateText("商品待取件\n订单信息\n商品費用\n喜茶(苏州北高铁站吾悦店) >\n共4件\n台計¥17.5")
            )
        )

        assertEquals(ScreenshotCaptureDecision.IMPORTED, decision)
        assertEquals(17.5, store.savedEvents.single().amount, 0.001)
        assertEquals("喜茶(苏州北高铁站吾悦店)", store.savedEvents.single().merchant)
    }

    @Test
    fun completedOrderUsesDecimalTotalFromDedicatedOcrCropInsteadOfAmbiguousWholeNumber() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)

        val decision = coordinator.capture(
            candidate = candidate(10L),
            recognizedCandidates = listOf(
                candidateText("商品待取件\n商品费用\n喜茶(苏州北高铁站吾悦店) >\n合计¥175"),
                candidateText("Btt5.6 ¥17.5", OcrPreprocessKind.PAYMENT_TOTAL_CROP)
            )
        )

        assertEquals(ScreenshotCaptureDecision.IMPORTED, decision)
        assertEquals(17.5, store.savedEvents.single().amount, 0.001)
        assertEquals("喜茶(苏州北高铁站吾悦店)", store.savedEvents.single().merchant)
    }

    @Test
    fun completedOrderWithOnlyAmbiguousWholeNumberDoesNotCreateWrongExpense() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)

        val decision = coordinator.capture(
            candidate = candidate(11L),
            recognizedCandidates = listOf(
                candidateText("商品待取件\n商品费用\n喜茶(苏州北高铁站吾悦店) >\n合计¥175")
            )
        )

        assertEquals(ScreenshotCaptureDecision.REQUIRES_REVIEW, decision)
        assertEquals(0, store.savedEvents.size)
        assertEquals("缺少唯一结算总额", store.evidenceRows.single().decisionReason)
    }

    @Test
    fun sameCompletedOrderWithMerchantOcrTypoIsRecordedOnlyOnce() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)

        val first = coordinator.capture(
            candidate = candidate(12L),
            recognizedCandidates = listOf(
                candidateText("商品待取件\n订单信息\n商品费用\n泰记(苏州北高铁站吾悦店) >\n共4件\n合计¥17.5")
            )
        )
        val second = coordinator.capture(
            candidate = candidate(13L),
            recognizedCandidates = listOf(
                candidateText("商品待取件\n订单信息\n商品费用\n奏记(苏州北高铁站吾悦店) >\n共4件\n合计¥17.5")
            )
        )

        assertEquals(ScreenshotCaptureDecision.IMPORTED, first)
        assertEquals(ScreenshotCaptureDecision.DUPLICATE, second)
        assertEquals(1, store.savedEvents.size)
        assertEquals(ScreenshotCaptureDecision.DUPLICATE, store.evidenceRows.last().decision)
    }

    @Test
    fun alipayPaymentPageWithoutPlatformNameImportsWhenMerchantAndAmountAreExplicit() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)

        val decision = coordinator.capture(
            candidate = candidate(14L),
            recognizedCandidates = listOf(
                candidateText("付款成功\n收款方：苏州供电公司\n支付金额：¥10.00")
            )
        )

        assertEquals(ScreenshotCaptureDecision.IMPORTED, decision)
        assertEquals(10.0, store.savedEvents.single().amount, 0.001)
        assertEquals("苏州供电公司", store.savedEvents.single().merchant)
    }

    @Test
    fun alipayPaymentDetailsWithoutCurrencySymbolAreNotSilentlyIgnored() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)

        val decision = coordinator.capture(
            candidate = candidate(17L),
            recognizedCandidates = listOf(
                candidateText("付款完成\n收款方：苏州供电公司\n支付金额 10.00")
            )
        )

        assertEquals(ScreenshotCaptureDecision.IMPORTED, decision)
        assertEquals(10.0, store.savedEvents.single().amount, 0.001)
    }

    @Test
    fun alipayBillDetailWithSignedAmountIsRecognizedAsATransactionScreenshot() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)
        val candidates = listOf(
            candidateText("苏州供电公司\n-10.00\n交易成功\n付款方式 花呗\n缴费说明 电费")
        )

        assertEquals(true, coordinator.isLikelyTransaction(candidates))
        assertEquals(
            ScreenshotCaptureDecision.IMPORTED,
            coordinator.capture(candidate = candidate(18L), recognizedCandidates = candidates)
        )
        assertEquals(10.0, store.savedEvents.single().amount, 0.001)
        assertEquals("苏州供电公司", store.savedEvents.single().merchant)
    }

    @Test
    fun fragmentedRealAlipayOcrUsesCombinedPaymentDetailEvidence() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)
        val candidates = listOf(
            candidateText("账单详情\n苏州供电公司\n-10.00\n电费\n付款方式\n花呗"),
            candidateText("交易成功\n支付时间\n2026-07-11 18:10:53\n缴费说明\n电费"),
            candidateText("账单管理\n账单分类\n充值缴费\n计入收支")
        )

        assertEquals(
            ScreenshotCaptureDecision.IMPORTED,
            coordinator.capture(candidate = candidate(21L), recognizedCandidates = candidates)
        )
        assertEquals(10.0, store.savedEvents.single().amount, 0.001)
        assertEquals("苏州供电公司", store.savedEvents.single().merchant)
    }

    @Test
    fun realAlipayQrPaymentUsesChargedAmountMerchantAndPaymentTime() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)
        val candidates = listOf(
            candidateText(
                text = "20:53\nく账单详情\n订单金額\n百次立减\n管理极速付款 极速付款\n" +
                    "支付时间\n付款方式\n商品说明\n支付奖励\n收款方全称\n账单管理\n" +
                    "账单分类\n标签\n计入收支\n备注\n串门迎友阁\n-49.99\n50.00\n" +
                    "-0.01 >\n交易成功\n业:0.42\n2026-07-21 19:23:03\n|收线码收款\n" +
                    "中国银行儲蓄卡(7460) >\nS立即领取12积分\n**相(个人)\nKB/S\n" +
                    "更多v\n开通记账本,自动生成标签统计报告\n99%\n全部账单\n商业服务〉\n靖选擇>\n|添加〉",
                spatialText = "20:53 | 业:0.42 | KB/S | 99%\nく账单详情 | 全部账单\n" +
                    "串门迎友阁\n-49.99\n交易成功\n管理极速付款 极速付款\n" +
                    "订单金額 | 50.00\n百次立减 | -0.01 >\n支付时间 | 2026-07-21 19:23:03\n" +
                    "付款方式 | 中国银行儲蓄卡(7460) >\n商品说明 | |收线码收款\n" +
                    "支付奖励 | S立即领取12积分\n收款方全称 | **相(个人)\n更多v\n账单管理\n" +
                    "账单分类 | 商业服务〉\n标签 | 靖选擇>\n开通记账本,自动生成标签统计报告\n" +
                    "计入收支\n备注 | |添加〉"
            ),
            candidateText("20:53\n-49.99\n50.00\n-0.01 >\n2026-07-21 19:23:03\n0.42\nKB/S\nRGf*(7460) >\nYDAR12AS\n***(^)\n99%")
        )

        assertTrue(coordinator.isLikelyTransaction(candidates))
        val analysis = coordinator.analyze(candidates, candidate(23L).createdAtMillis)
        assertEquals(analysis.reason, ScreenshotAnalysisDecision.REQUIRES_REVIEW, analysis.decision)
        assertEquals(49.99, analysis.orderDecision.reviewSuggestion?.draft?.amount ?: 0.0, 0.001)
        assertEquals("串门迎友阁", analysis.orderDecision.reviewSuggestion?.draft?.merchant)
        assertEquals(
            java.time.LocalDateTime.of(2026, 7, 21, 19, 23, 3)
                .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli(),
            analysis.orderDecision.reviewSuggestion?.draft?.timestamp
        )
    }

    @Test
    fun alipayAppleGiftCardBillIsRecordedAsStoredValueTransfer() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)
        val candidates = listOf(
            candidateText(
                "账单详情\nPockyt Shop\n-681.39\n交易成功\n" +
                    "订单金额 681.39元(100.00美元)\n支付时间 2026-07-08 22:15:31\n" +
                    "付款方式 北京银行信用购\n商品说明 Apple Gift Card US - Pockyt GiftCard"
            )
        )

        assertEquals(
            ScreenshotCaptureDecision.IMPORTED,
            coordinator.capture(candidate = candidate(22L), recognizedCandidates = candidates)
        )
        val event = store.savedEvents.single()
        assertEquals(681.39, event.amount, 0.001)
        assertEquals("Pockyt Shop", event.merchant)
        assertEquals(SourceType.ALIPAY, event.sourceType)
        assertEquals(EventType.TRANSFER, event.eventType)
        assertEquals(false, event.includedInSpending)
        assertEquals(Region.CN, event.region)
        assertEquals("CNY", Money.currencyCode(event.region))
        assertEquals(L1Category.MEMBERSHIP, event.l1Category)
        assertEquals("Apple", event.l2Category)
        assertTrue(event.rawText.contains("Apple Gift Card"))
        assertTrue(event.rawText.contains("100.00美元"))
    }

    @Test
    fun realAlipayForeignCurrencyBillAcceptsGroupedYuanAndOneCharacterHeaderOcrError() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)
        val candidates = listOf(
            candidateText(
                text = "17:38\nく账单详惰\n订单金颜\n超优汇率O\n支付时间\n付款方式\n商品说明\n" +
                    "-1,397.94\n账单己存在\nPockyt Shop\n1397.94(206.04美元)\n交易成功\n" +
                    "2026-07-22 17:38:24\n1美元=6.7848人民币(黄金会员汇率)\n" +
                    "中国银行储蓄卡(7460) >\nApple Gift Card US - Pockyt GiftCard",
                spatialText = "17:38 | 账单己存在\nく账单详惰 | 全部账单\nPockyt Shop\n" +
                    "-1,397.94\n交易成功\n订单金颜 | 1397.94(206.04美元)\n" +
                    "超优汇率O | 1美元=6.7848人民币(黄金会员汇率)\n" +
                    "支付时间 | 2026-07-22 17:38:24\n付款方式 | 中国银行储蓄卡(7460) >\n" +
                    "商品说明 | Apple Gift Card US - Pockyt GiftCard"
            ),
            candidateText(
                text = "Pockyt Shop\n-1,397.94\n1397.947L(206.04TL)\n2026-07-22 17:38:24\n" +
                    "Apple Gift Card US - Pockyt GiftCard"
            )
        )

        assertEquals(
            ScreenshotCaptureDecision.IMPORTED,
            coordinator.capture(candidate = candidate(24L), recognizedCandidates = candidates)
        )
        val event = store.savedEvents.single()
        assertEquals(1397.94, event.amount, 0.001)
        assertEquals("Pockyt Shop", event.merchant)
        assertEquals(SourceType.ALIPAY, event.sourceType)
        assertEquals(EventType.TRANSFER, event.eventType)
        assertEquals(false, event.includedInSpending)
        assertEquals(Region.CN, event.region)
        assertEquals("CNY", Money.currencyCode(event.region))
        assertEquals(L1Category.MEMBERSHIP, event.l1Category)
        assertEquals("Apple", event.l2Category)
        assertEquals(
            java.time.LocalDateTime.of(2026, 7, 22, 17, 38, 24)
                .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli(),
            event.timestamp
        )
    }

    @Test
    fun realMeituanItemizedOrderUsesBottomSettlementInsteadOfProductPaidRows() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)
        val sourceText = """
            20:06-20:21预计送达
            配送服务 美团快送
            订单号码 3022 2308 0600 5249 72
            下单时间 2026-07-22 19:24:27
            支付方式 月付支付
            商品费用
            满佳壹超市（相城中心店）>
            周长江小豆条 12g/袋
            实付¥0.51
            认养一头牛 浓浓牛乳冰淇淋
            实付¥5.81
            中泰牌冰凉酸乌梅 26g/袋
            实付¥0.58
            展开商品（共15件）
            打包费
            配送费
            实付款
            ¥26.05
        """.trimIndent()
        val spatialText = """
            订单号码 3022 2308 0600 5249 72
            下单时间 2026-07-22 19:24:27
            商品费用
            满佳壹超市（相城中心店）>
            周长江小豆条 12g/袋 | 实付¥0.51
            认养一头牛 浓浓牛乳冰淇淋 | 实付¥5.81
            中泰牌冰凉酸乌梅 26g/袋 | 实付¥0.58
            展开商品（共15件）
            打包费
            配送费 | 免配送费
            实付款 | ¥26.05
        """.trimIndent()
        val candidates = listOf(
            OcrTextCandidate(
                text = sourceText,
                spatialText = spatialText,
                lines = emptyList(),
                origin = OcrRecognitionEvidence(
                    recognizerKind = OcrRecognizerKind.CHINESE,
                    preprocessKind = OcrPreprocessKind.SOURCE
                )
            ),
            OcrTextCandidate(
                text = "实付¥0.58\n打包费\n配送费\n实付款\n¥26.05",
                spatialText = "实付¥0.58\n打包费\n配送费\n实付款 | ¥26.05",
                lines = emptyList(),
                origin = OcrRecognitionEvidence(
                    recognizerKind = OcrRecognizerKind.CHINESE,
                    preprocessKind = OcrPreprocessKind.PAYMENT_TOTAL_CROP
                )
            ),
            OcrTextCandidate(
                text = "0.58\n26.05",
                spatialText = "0.58\n26.05",
                lines = emptyList(),
                origin = OcrRecognitionEvidence(
                    recognizerKind = OcrRecognizerKind.LATIN,
                    preprocessKind = OcrPreprocessKind.PAYMENT_TOTAL_CROP
                )
            )
        )

        assertEquals(
            ScreenshotCaptureDecision.IMPORTED,
            coordinator.capture(
                candidate = candidate(25L, createdAtMillis = 1_784_719_467_000L),
                recognizedCandidates = candidates
            )
        )
        val event = store.savedEvents.single()
        assertEquals(26.05, event.amount, 0.001)
        assertEquals("满佳壹超市（相城中心店）", event.merchant)
        assertEquals(SourceType.MEITUAN_MONTHLY_PAY, event.sourceType)
        assertEquals(
            LocalDateTime.of(2026, 7, 22, 19, 24, 27)
                .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
            event.timestamp
        )
    }

    @Test
    fun repeatedAlipayBillUsesNormalLedgerDedupInsteadOfOrderAmbiguity() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)
        val candidates = listOf(
            candidateText("苏州供电公司\n-10.00\n交易成功\n付款方式 花呗\n缴费说明 电费")
        )

        val first = coordinator.capture(candidate = candidate(19L), recognizedCandidates = candidates)
        val second = coordinator.capture(candidate = candidate(20L), recognizedCandidates = candidates)

        assertEquals(ScreenshotCaptureDecision.IMPORTED, first)
        assertEquals(ScreenshotCaptureDecision.DUPLICATE, second)
        assertEquals(1, store.savedEvents.size)
        assertEquals(ScreenshotCaptureDecision.DUPLICATE, store.evidenceRows.last().decision)
    }

    @Test
    fun completedOrdersWithDifferentItemCountsRemainSeparateExpenses() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)

        val first = coordinator.capture(
            candidate = candidate(15L),
            recognizedCandidates = listOf(
                candidateText("商品待取件\n订单信息\n商品费用\n泰记奶茶店 >\n共2件\n合计¥17.5")
            )
        )
        val second = coordinator.capture(
            candidate = candidate(16L),
            recognizedCandidates = listOf(
                candidateText("商品待取件\n订单信息\n商品费用\n泰记奶茶店 >\n共4件\n合计¥17.5")
            )
        )

        assertEquals(ScreenshotCaptureDecision.IMPORTED, first)
        assertEquals(ScreenshotCaptureDecision.IMPORTED, second)
        assertEquals(2, store.savedEvents.size)
    }

    @Test
    fun `Meituan coupon package is written beside its meal instead of being dropped`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)

        val decision = coordinator.capture(
            candidate = candidate(31L),
            recognizedCandidates = listOf(
                candidateText(
                    """
                    尊敬的黑金会员，订单已完成
                    订单信息
                    下单时间2026-07-13 13:15:42
                    支付方式美团月付(实付¥36.8)
                    商品费用
                    南枫记·示例餐厅(星河中心店)>
                    |共6件 | 合计¥24.8
                    随单购买
                    |神券包查看> | 合计¥12
                    """
                )
            )
        )

        assertEquals(ScreenshotCaptureDecision.IMPORTED, decision)
        assertEquals(SourceType.MEITUAN_MONTHLY_PAY, store.savedEvents.first().sourceType)
        assertEquals(listOf(24.8, 12.0), store.savedEvents.map(ParsedExpenseEvent::amount))
        assertEquals("神券包", store.savedEvents.last().merchant)
        assertEquals(L1Category.SHOPPING, store.savedEvents.last().l1Category)
        assertEquals("电商购物", store.savedEvents.last().l2Category)
        assertEquals(null, store.evidenceRows.single().linkedExpenseId)
    }

    @Test
    fun `Meituan coupon package writes a separately recognized coupon total only when it reconciles`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val decision = ScreenshotEvidenceCoordinator(store).capture(
            candidate = candidate(2_071L),
            recognizedCandidates = listOf(
                candidateText(
                    """
                    订单已完成
                    下单时间 2026-07-13 13:15:42
                    支付方式美团月付(实付¥36.8)
                    商品费用
                    南枫记·示例餐厅(星河中心店)>
                    随单购买
                    神券包查看>
                    点击收起
                    台计¥24.8
                    台计¥12
                    """
                )
            )
        )

        assertEquals(ScreenshotCaptureDecision.IMPORTED, decision)
        assertEquals(listOf(24.8, 12.0), store.savedEvents.map(ParsedExpenseEvent::amount))
        assertEquals("神券包", store.savedEvents.last().merchant)
    }

    @Test
    fun `captured Meituan coupon OCR keeps the product-section merchant and its corrupted yuan amount`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)

        val decision = coordinator.capture(
            candidate = candidate(32L),
            recognizedCandidates = listOf(
                candidateText(
                    """
                    尊敬的黑金会员，订单已完成
                    青山基金本次消费将助力商家捐赠青山公益
                    下单时间 2026-07-13 13:15:42
                    支付方式美团月付(实付¥36.8)
                    商品费用
                    南枫记·示例餐厅(星河中心店)>
                    进商家粉丝群
                    已优惠30.6元¥24.8
                    Ai-!
                    随单购买
                    神券包 查看> | *12
                    """
                    ,
                    lines = listOf(
                        OcrLineBox("支付方式美团月付(实付¥36.8)", left = 80, top = 0, right = 800, bottom = 48)
                    )
                )
            )
        )

        assertEquals(ScreenshotCaptureDecision.IMPORTED, decision)
        assertEquals(listOf(24.8, 12.0), store.savedEvents.map(ParsedExpenseEvent::amount))
        assertEquals("南枫记·示例餐厅(星河中心店)", store.savedEvents.first().merchant)
        assertEquals(L1Category.FOOD, store.savedEvents.first().l1Category)
        assertEquals("外卖", store.savedEvents.first().l2Category)
        assertEquals("神券包", store.savedEvents.last().merchant)
    }

    @Test
    fun `captured Meituan coupon OCR keeps its split across text variants`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)

        val decision = coordinator.capture(
            candidate = candidate(33L),
            recognizedCandidates = listOf(
                candidateText(
                    text = """
                    尊敬的黑金会员，订单已完成
                    青山基金本次消费将助力商家捐赠青山公益
                    支付方式美团月付(实付¥36.8)
                    商品费用
                    南枫记·示例餐厅(星河中心店)>
                    随单购买
                    神券包 查看>
                    已优惠30.6元¥24.8
                    *12
                    """,
                    spatialText = """
                    尊敬的黑金会员，订单已完成
                    支付方式美团月付(实付¥36.8)
                    商品费用
                    南枫记·示例餐厅(星河中心店)> | 进商家粉丝群
                    已优惠30.6元¥24.8
                    随单购买
                    神券包 查看> | *12
                    """,
                    lines = listOf(
                        OcrLineBox("支付方式美团月付(实付¥36.8)", left = 80, top = 0, right = 800, bottom = 48)
                    )
                )
            )
        )

        assertEquals(ScreenshotCaptureDecision.IMPORTED, decision)
        assertEquals(listOf(24.8, 12.0), store.savedEvents.map(ParsedExpenseEvent::amount))
    }

    @Test
    fun `captured Meituan tea order imports its merchant and direct total despite OCR label variants`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)

        val decision = coordinator.capture(
            candidate = candidate(34L),
            recognizedCandidates = listOf(
                candidateText(
                    text = """
                    尊敬的黑金会员，订单已完成
                    青山基金本次消费将助力商家捐赠青山公益
                    下单时间 2026-07-11 15:25:27
                    支付方式姜团月付(实付17.5)
                    商品费費用
                    喜茶(苏州北高铁站吾悦店) 〉
                    已用1张美团红包
                    合计
                    已优惠5.6元¥17.5
                    """,
                    spatialText = """
                    尊敬的黑金会员，订单已完成
                    支付方式姜团月付(实付17.5)
                    商品费費用
                    喜茶(苏州北高铁站吾悦店) 〉
                    合计 | 已优惠5.6元¥17.5
                    已用1张美团红包 | -¥5
                    """,
                    lines = listOf(
                        OcrLineBox("合计", left = 80, top = 100, right = 180, bottom = 148),
                        OcrLineBox("已优惠5.6元¥17.5", left = 580, top = 100, right = 1_000, bottom = 148)
                    )
                )
            )
        )

        assertEquals(ScreenshotCaptureDecision.IMPORTED, decision)
        assertEquals(17.5, store.savedEvents.single().amount, 0.0)
        assertEquals("喜茶(苏州北高铁站吾悦店)", store.savedEvents.single().merchant)
        assertEquals(L1Category.FOOD, store.savedEvents.single().l1Category)
    }

    @Test
    fun `Find N5 Fulaiwei candidate topology writes meal and coupon without AI noise`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val decision = ScreenshotEvidenceCoordinator(store).capture(
            candidate = candidate(2_051L),
            recognizedCandidates = ScreenshotFindN5OrderFixtures.fulaiweiCouponCandidates()
        )

        assertEquals(ScreenshotCaptureDecision.IMPORTED, decision)
        assertEquals(listOf(24.8, 12.0), store.savedEvents.map(ParsedExpenseEvent::amount))
        assertEquals(L1Category.FOOD, store.savedEvents.first().l1Category)
        assertEquals("外卖", store.savedEvents.first().l2Category)
    }

    @Test
    fun `Find N5 evidence 208 candidate topology writes the coupon amount`() = runTest {
        val store = FakeScreenshotCapturePersistence()

        val decision = ScreenshotEvidenceCoordinator(store).capture(
            candidate = candidate(2_081L),
            recognizedCandidates = ScreenshotFindN5OrderFixtures.fulaiweiEvidence208Candidates()
        )

        assertEquals(ScreenshotCaptureDecision.IMPORTED, decision)
        assertEquals(listOf(24.8, 12.0), store.savedEvents.map(ParsedExpenseEvent::amount))
        assertEquals("神券包", store.savedEvents.last().merchant)
    }

    @Test
    fun `coupon package keeps the coupon but deduplicates its main order by order number`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)
        val orderId = "302209751577983448"

        assertEquals(
            ScreenshotCaptureDecision.IMPORTED,
            coordinator.capture(
                candidate(2_091L),
                listOf(
                    candidateText(
                        """
                        订单信息
                        订单号码 $orderId
                        支付方式美团月付(实付¥36.8)
                        商品费用
                        南枫记·示例餐庁(星河中心店)>
                        共6件
                        合计¥24.8
                        """.trimIndent()
                    )
                )
            )
        )

        val couponCandidates = ScreenshotFindN5OrderFixtures.fulaiweiEvidence208Candidates().mapIndexed { index, candidate ->
            if (index == 0) {
                candidate.copy(
                    text = "订单号码 $orderId\n${candidate.text}",
                    spatialText = "订单号码 $orderId\n${candidate.spatialText}"
                )
            } else {
                candidate
            }
        }
        val decision = coordinator.capture(candidate(2_092L), couponCandidates)

        assertEquals(ScreenshotCaptureDecision.IMPORTED, decision)
        assertEquals(listOf(24.8, 12.0), store.savedEvents.map(ParsedExpenseEvent::amount))
        assertEquals("神券包", store.savedEvents.last().merchant)
    }

    @Test
    fun `Find N5 evidence 211 writes without an order number or status`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val candidatesWithoutStatus = ScreenshotFindN5OrderFixtures.fulaiweiEvidence211Candidates()
            .map { candidate ->
                candidate.copy(
                    text = candidate.text.replace("尊敬的黑金会员,骑手正在为您送货", "尊敬的黑金会员"),
                    spatialText = candidate.spatialText.replace("骑手正在为您送货", "")
                )
            }

        val decision = ScreenshotEvidenceCoordinator(store).capture(
            candidate = candidate(2_111L),
            recognizedCandidates = candidatesWithoutStatus
        )

        assertEquals(ScreenshotCaptureDecision.IMPORTED, decision)
        assertEquals(32.93, store.savedEvents.single().amount, 0.001)
        assertEquals(SourceType.MEITUAN_MONTHLY_PAY, store.savedEvents.single().sourceType)
    }

    @Test
    fun `same Find N5 delivery order without order number is deduplicated within one hour`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)
        val firstOrder = """
            尊敬的黑金会员，骑手正在为您送货
            11:52-12:07
            订单信息
            配送地址星河商务中心(1号楼一单元914)
            南**(先生)152****7648
            商品费用
            南枫记·示例餐厅(星河中心店)>
            共7件
            美团快送
            合计¥32.93
        """.trimIndent()
        val repeatedOrder = """
            尊敬的黑金会员，订单已完成
            更多 申请售后 联系骑手
            订单信息
            配送地址星河商务中心(1号楼一单元914)
            南**(先生)152****7648
            商品费用
            南枫记·示例餐庁(星河中心店)>
            避风塘堡
            共7件
            费用明细
            合计¥32.93
        """.trimIndent()

        assertEquals(
            ScreenshotCaptureDecision.IMPORTED,
            coordinator.capture(candidate(2_121L, createdAtMillis = 1_000L), listOf(candidateText(firstOrder)))
        )

        val repeatedDecision = coordinator.capture(
                candidate(2_122L, createdAtMillis = 1_000L + 26 * 60_000L),
                listOf(candidateText(repeatedOrder))
            )
        assertEquals(
            "events=${store.savedEvents.map { it.merchant to it.timestamp }}; summary=${store.evidenceRows.last().analysisSummary}",
            ScreenshotCaptureDecision.DUPLICATE,
            repeatedDecision
        )
        assertEquals(1, store.savedEvents.size)
    }

    @Test
    fun `completed order deduplicates an earlier delivery page using the visible order time`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)
        val zone = ZoneId.systemDefault()
        val deliveryCaptureAt = LocalDateTime.of(2026, 7, 14, 11, 55)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val completedCaptureAt = LocalDateTime.of(2026, 7, 14, 13, 2)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val deliveryPageWithoutOrderNumber = """
            骑手正在为您送货
            订单信息
            配送地址星河商务中心(1号楼一单元914)
            商品费用
            南枫记·示例餐厅(星河中心店)>
            共7件
            合计¥32.93
        """.trimIndent()
        val completedPageWithOrderNumber = """
            尊敬的黑金会员，订单已完成
            订单信息
            订单号码 30221107 05364624 93
            下单时间 2026-07-14 11:18:29
            配送迷她址星河商务中心(1号楼一单元914)
            商品费用
            南枫记·示例餐厅(星河中心衔店)>
            共7件
            合计¥32.93
        """.trimIndent()

        assertEquals(
            ScreenshotCaptureDecision.IMPORTED,
            coordinator.capture(
                candidate(2_141L, createdAtMillis = deliveryCaptureAt),
                listOf(candidateText(deliveryPageWithoutOrderNumber))
            )
        )
        assertEquals(
            ScreenshotCaptureDecision.DUPLICATE,
            coordinator.capture(
                candidate(2_142L, createdAtMillis = completedCaptureAt),
                listOf(candidateText(completedPageWithOrderNumber))
            )
        )
        assertEquals(1, store.savedEvents.size)
    }

    @Test
    fun `same order can be imported again after its prior automatic ledger row was deleted`() = runTest {
        val store = FakeScreenshotCapturePersistence().apply {
            includeDetachedEvidenceInDedupHistory = true
        }
        val coordinator = ScreenshotEvidenceCoordinator(store)
        val firstOrder = """
            商品费用
            满住喜超市(相城中心店)>
            展开商品(共18件)
            配送地址星河商务中心(1号楼一单元914)
            期望时间7月12日19:56-20:11
            实付款¥27.65
        """.trimIndent()
        val repeatedOrder = """
            商品费用
            満往喜超市(相城中心心店)>
            展开商品(共18件)
            配送地址星河商务中心(1号楼一单元914)
            期望时间7月12日19:56-20:11
            实付款¥27.65
        """.trimIndent()

        assertEquals(
            ScreenshotCaptureDecision.IMPORTED,
            coordinator.capture(candidate(2_131L, createdAtMillis = 1_000L), listOf(candidateText(firstOrder)))
        )
        // 原始截图证据继续保留用于追溯，但用户删除流水后，它不再代表一条现存账目。
        store.savedEvents.clear()
        store.evidenceRows[0] = store.evidenceRows.single().copy(
            id = 1L,
            linkedExpenseId = null,
            decision = ScreenshotCaptureDecision.REQUIRES_REVIEW,
            decisionReason = "关联流水已删除，需重新核对"
        )

        assertEquals(
            ScreenshotCaptureDecision.IMPORTED,
            coordinator.capture(candidate(2_132L, createdAtMillis = 1_000L + 28_000L), listOf(candidateText(repeatedOrder)))
        )
        assertEquals(1, store.savedEvents.size)
    }

    @Test
    fun `exact Meituan order replay outside capture window is duplicate and refreshes automatic category`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)
        val orderOcr = """
            订单已完成
            美团
            订单信息
            订单号码 30220700 3980 1026 54
            下单时间 2026-07-11 15:25:27
            支付方式 美团月付(实付¥17.5)
            商品费用
            喜茶(苏州北高铁站吾悦店) >
            鸭喜香轻柠茶(超大杯)
            共1件
            合计¥17.5
        """.trimIndent()

        assertEquals(
            ScreenshotCaptureDecision.IMPORTED,
            coordinator.capture(candidate(401L), listOf(candidateText(orderOcr)))
        )
        store.savedEvents[0] = store.savedEvents.single().copy(l2Category = "外卖聚餐")

        val replay = coordinator.capture(
            candidate(402L, createdAtMillis = 2_000L + 20 * 60_000L),
            listOf(candidateText(orderOcr))
        )

        assertEquals(ScreenshotCaptureDecision.DUPLICATE, replay)
        assertEquals(1, store.savedEvents.size)
        assertEquals("烟酒茶", store.savedEvents.single().l2Category)
    }

    @Test
    fun `Find N5 213 then 225 and 226 leaves one ledger event through the decision core`() = runTest {
        val store = FakeScreenshotCapturePersistence()
        val coordinator = ScreenshotEvidenceCoordinator(store)

        assertEquals(
            ScreenshotCaptureDecision.IMPORTED,
            coordinator.capture(
                candidate(3_213L, createdAtMillis = 1_784_001_338_397L),
                ScreenshotFindN5OrderFixtures.fulaiweiDelivery213Candidates()
            )
        )
        assertEquals(
            ScreenshotCaptureDecision.DUPLICATE,
            coordinator.capture(
                candidate(3_225L, createdAtMillis = 1_784_005_370_935L),
                ScreenshotFindN5OrderFixtures.fulaiweiCompleted225Candidates()
            )
        )
        assertEquals(
            ScreenshotCaptureDecision.DUPLICATE,
            coordinator.capture(
                candidate(3_226L, createdAtMillis = 1_784_005_749_152L),
                ScreenshotFindN5OrderFixtures.fulaiweiTruncated226Candidates()
            )
        )
        assertEquals(1, store.savedEvents.size)
        assertEquals(3, store.evidenceRows.size)
    }

    private fun candidate(id: Long, createdAtMillis: Long = 2_000L) = ScreenshotMediaCandidate(
        id = id,
        contentUri = "content://media/$id",
        relativePath = "Pictures/Screenshots/",
        createdAtMillis = createdAtMillis
    )

    private fun candidateText(
        text: String,
        preprocessKind: OcrPreprocessKind = OcrPreprocessKind.UNKNOWN,
        lines: List<OcrLineBox> = emptyList(),
        spatialText: String = text
    ) = OcrTextCandidate(
        text = text,
        spatialText = spatialText,
        lines = lines,
        origin = OcrRecognitionEvidence(preprocessKind = preprocessKind)
    )

    private class FakeScreenshotCapturePersistence : ScreenshotCapturePersistence {
        override suspend fun findEvidenceById(id: Long): ScreenshotEvidenceEntity? = evidenceRows.firstOrNull { it.id == id }
        val evidenceRows = mutableListOf<ScreenshotEvidenceEntity>()
        val savedEvents = mutableListOf<ParsedExpenseEvent>()
        var forcedLedgerResult: NotificationLedgerWriteResult? = null
        val automaticLedgerCandidates = mutableListOf<ScreenshotEvidenceEntity>()
        var repairCalls = 0
        val reconciledCategories = mutableListOf<CategoryChoice>()
        val updatedEvidence = mutableListOf<ScreenshotEvidenceEntity>()
        var insertResult: Long? = null
        var existingByMediaStoreId: ScreenshotEvidenceEntity? = null
        var includeDetachedEvidenceInDedupHistory = false

        override suspend fun insertEvidence(evidence: ScreenshotEvidenceEntity): Long {
            insertResult?.let { return it }
            evidenceRows += evidence.copy(id = evidenceRows.size.toLong() + 1)
            return evidenceRows.size.toLong()
        }

        override suspend fun findEvidenceByMediaStoreId(mediaStoreId: Long): ScreenshotEvidenceEntity? =
            existingByMediaStoreId

        override suspend fun updateEvidence(evidence: ScreenshotEvidenceEntity) {
            val index = evidenceRows.indexOfFirst { it.id == 0L || it.id == evidence.id }
            if (index >= 0) evidenceRows[index] = evidence else evidenceRows += evidence
            updatedEvidence += evidence
        }

        override suspend fun saveParsedEvent(
            event: ParsedExpenseEvent,
            provenDistinctOrder: Boolean,
            hasExplicitOrderTime: Boolean
        ): NotificationLedgerWriteResult {
            forcedLedgerResult?.let { return it }
            if (!provenDistinctOrder) {
                val existingIndex = savedEvents.indexOfFirst { existing ->
                    existing.normalizedMerchant == event.normalizedMerchant &&
                        kotlin.math.abs(existing.amount - event.amount) <= 0.01 &&
                        kotlin.math.abs(existing.timestamp - event.timestamp) <= 600_000 &&
                        existing.eventType == event.eventType
                }
                if (existingIndex >= 0) {
                    return NotificationLedgerWriteResult(
                        expenseId = existingIndex + 1L,
                        inserted = false
                    )
                }
            }
            savedEvents += event
            return NotificationLedgerWriteResult(expenseId = savedEvents.size.toLong(), inserted = true)
        }

        override suspend fun listRecentResolvedEvidence(start: Long, end: Long): List<ScreenshotEvidenceEntity> =
            evidenceRows.filter {
                it.linkedExpenseId != null &&
                    it.decision in setOf(ScreenshotCaptureDecision.IMPORTED, ScreenshotCaptureDecision.DUPLICATE) &&
                    it.capturedAt in start..end
            }

        override suspend fun listDedupHistory(): List<ScreenshotEvidenceEntity> = evidenceRows.filter { evidence ->
            (
                evidence.linkedExpenseId != null &&
                    evidence.decision in setOf(
                        ScreenshotCaptureDecision.IMPORTED,
                        ScreenshotCaptureDecision.DUPLICATE
                    )
                ) || (
                includeDetachedEvidenceInDedupHistory &&
                    evidence.decision == ScreenshotCaptureDecision.REQUIRES_REVIEW &&
                    evidence.decisionReason.contains("关联流水已删除")
                )
        }

        override suspend fun listAutomaticLedgerCandidates(): List<ScreenshotEvidenceEntity> = automaticLedgerCandidates

        override suspend fun repairLinkedAutomaticExpense(
            evidence: ScreenshotEvidenceEntity,
            event: ParsedExpenseEvent
        ): Boolean {
            repairCalls++
            val index = (evidence.linkedExpenseId?.toInt() ?: 0) - 1
            if (index !in savedEvents.indices) return false
            savedEvents[index] = event
            return true
        }

        override suspend fun reconcileLinkedAutomaticCategory(
            evidence: ScreenshotEvidenceEntity,
            category: CategoryChoice
        ): Boolean {
            reconciledCategories += category
            return true
        }
    }

    private class RecordingCaptureReviewRepository : CaptureReviewRepository {
        val created = mutableListOf<CaptureReviewCase>()

        override fun observePending(): Flow<List<CaptureReviewCase>> = flowOf(created)

        override fun observePendingCount(): Flow<Int> = flowOf(created.size)

        override suspend fun get(taskKey: String): CaptureReviewCase? =
            created.firstOrNull { it.taskKey == taskKey }

        override suspend fun createPending(case: CaptureReviewCase): Boolean {
            if (created.any { it.sourceKind == case.sourceKind && it.sourceEvidenceId == case.sourceEvidenceId }) {
                return false
            }
            created += case
            return true
        }

        override suspend fun completeImported(
            taskKey: String,
            edited: Boolean,
            expenseId: Long,
            duplicate: Boolean,
            reason: String,
            now: Long
        ) = Unit

        override suspend fun markUserRejected(taskKey: String, now: Long) = Unit
    }

    private class BlockingScreenshotCapturePersistence : ScreenshotCapturePersistence {
        val evidenceWritten = CompletableDeferred<Unit>()
        val allowLedger = CompletableDeferred<Unit>()
        val evidenceRows = mutableListOf<ScreenshotEvidenceEntity>()

        override suspend fun insertEvidence(evidence: ScreenshotEvidenceEntity): Long {
            evidenceRows += evidence.copy(id = evidenceRows.size + 1L)
            evidenceWritten.complete(Unit)
            return evidenceRows.size.toLong()
        }

        override suspend fun updateEvidence(evidence: ScreenshotEvidenceEntity) {
            evidenceRows[evidenceRows.indexOfFirst { it.id == evidence.id }] = evidence
        }

        override suspend fun saveParsedEvent(
            event: ParsedExpenseEvent,
            provenDistinctOrder: Boolean,
            hasExplicitOrderTime: Boolean
        ): NotificationLedgerWriteResult {
            allowLedger.await()
            return NotificationLedgerWriteResult(expenseId = 1L, inserted = true)
        }
    }

    private class BlockingRevalidationScreenshotCapturePersistence : ScreenshotCapturePersistence {
        val firstCandidateRead = CompletableDeferred<Unit>()
        val secondCandidateRead = CompletableDeferred<Unit>()
        val repairStarted = CompletableDeferred<Unit>()
        val allowRepair = CompletableDeferred<Unit>()
        var listCalls = 0
        var repairCalls = 0
        var updateCalls = 0

        override suspend fun insertEvidence(evidence: ScreenshotEvidenceEntity): Long = 0L

        override suspend fun saveParsedEvent(
            event: ParsedExpenseEvent,
            provenDistinctOrder: Boolean,
            hasExplicitOrderTime: Boolean
        ): NotificationLedgerWriteResult = error("重校验不应创建新流水")

        override suspend fun listAutomaticLedgerCandidates(): List<ScreenshotEvidenceEntity> {
            listCalls++
            return if (listCalls == 1) {
                firstCandidateRead.complete(Unit)
                listOf(
                    ScreenshotEvidenceEntity(
                        id = 41L,
                        mediaStoreId = 41L,
                        contentUri = "content://media/41",
                        capturedAt = 2_000L,
                        observedAt = 2_000L,
                        rawText = "商品待取件\n订单信息\n商品费用\n喜茶(苏州北高铁站吾悦店) >\n共4件\n合计¥17.5",
                        parsedAmount = 9.0,
                        parsedMerchant = "旧商户",
                        linkedExpenseId = 7L,
                        decision = ScreenshotCaptureDecision.IMPORTED,
                        decisionReason = "待重校验"
                    )
                )
            } else {
                secondCandidateRead.complete(Unit)
                emptyList()
            }
        }

        override suspend fun repairLinkedAutomaticExpense(
            evidence: ScreenshotEvidenceEntity,
            event: ParsedExpenseEvent
        ): Boolean {
            repairCalls++
            repairStarted.complete(Unit)
            allowRepair.await()
            return true
        }

        override suspend fun updateEvidence(evidence: ScreenshotEvidenceEntity) {
            updateCalls++
        }
    }

    private class FakeCaptureReviewRepository : CaptureReviewRepository {
        val pending = mutableListOf<CaptureReviewCase>()

        override fun observePending(): Flow<List<CaptureReviewCase>> = flowOf(pending)
        override fun observePendingCount(): Flow<Int> = flowOf(pending.size)
        override suspend fun get(taskKey: String): CaptureReviewCase? = pending.firstOrNull { it.taskKey == taskKey }
        override suspend fun createPending(case: CaptureReviewCase): Boolean {
            if (pending.any { it.taskKey == case.taskKey }) return false
            pending += case
            return true
        }
        override suspend fun completeImported(
            taskKey: String,
            edited: Boolean,
            expenseId: Long,
            duplicate: Boolean,
            reason: String,
            now: Long
        ) = Unit
        override suspend fun markUserRejected(taskKey: String, now: Long) = Unit
    }
}
