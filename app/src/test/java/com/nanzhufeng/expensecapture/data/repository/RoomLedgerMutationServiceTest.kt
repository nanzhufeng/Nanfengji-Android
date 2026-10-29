package com.nanzhufeng.expensecapture.data.repository

import androidx.sqlite.db.SupportSQLiteQuery
import com.nanzhufeng.expensecapture.data.db.ExpenseDao
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.db.LedgerAmountFact
import com.nanzhufeng.expensecapture.data.db.LedgerCategoryFact
import com.nanzhufeng.expensecapture.data.db.LedgerSourceStatusRow
import com.nanzhufeng.expensecapture.data.db.LedgerSummaryRow
import com.nanzhufeng.expensecapture.data.db.LedgerLearningDao
import com.nanzhufeng.expensecapture.data.db.LedgerLearningCorrectionEntity
import com.nanzhufeng.expensecapture.data.db.ScreenshotEvidenceEntity
import com.nanzhufeng.expensecapture.data.db.MerchantCategoryWeightEntity
import com.nanzhufeng.expensecapture.data.db.MerchantLearningDao
import com.nanzhufeng.expensecapture.data.db.MerchantProfileEntity
import com.nanzhufeng.expensecapture.data.db.PersonalCategoryRuleEntity
import com.nanzhufeng.expensecapture.data.db.SubscriptionDao
import com.nanzhufeng.expensecapture.data.db.SubscriptionOccurrenceEntity
import com.nanzhufeng.expensecapture.data.db.SubscriptionPlanEntity
import com.nanzhufeng.expensecapture.data.evidence.DetachedEvidenceLinks
import com.nanzhufeng.expensecapture.data.exchangerate.ExpenseRateSnapshotPreparer
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureDecision
import com.nanzhufeng.expensecapture.domain.ledger.mutation.AutomaticEventPolicy
import com.nanzhufeng.expensecapture.domain.ledger.mutation.ExpenseEditorDraft
import com.nanzhufeng.expensecapture.domain.ledger.mutation.ImportedExpenseDraft
import com.nanzhufeng.expensecapture.domain.ledger.mutation.LedgerMutationResult
import com.nanzhufeng.expensecapture.domain.ledger.mutation.SubscriptionOccurrenceDraft
import com.nanzhufeng.expensecapture.domain.ledger.mutation.imageImportMutationEventKey
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.CategoryChoice
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import com.nanzhufeng.expensecapture.data.ai.OpenAiCompatibleScreenshotAiProvider
import com.nanzhufeng.expensecapture.domain.ai.*
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotOrderDecisionCore
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotOrderDecisionInput
import com.nanzhufeng.expensecapture.domain.ledger.LedgerRemarkPolicy
import com.nanzhufeng.expensecapture.test.modelRemarkExamples
import kotlinx.serialization.json.*

class RoomLedgerMutationServiceTest {
    @Test
    fun modelFinalRemarksSurviveProviderDecisionPersistenceAndDisplayWithoutMerchantRejoin() = runTest {
        val actual = modelRemarkExamples.map { sample ->
            val provider = OpenAiCompatibleScreenshotAiProvider(ScreenshotAiProviderId.QWEN) { url ->
                object : java.net.HttpURLConnection(url) {
                    private val output = java.io.ByteArrayOutputStream()
                    override fun getOutputStream() = output
                    override fun getResponseCode() = 200
                    override fun getInputStream() = buildJsonObject {
                        put("choices", buildJsonArray { add(buildJsonObject {
                            put("message", buildJsonObject { put("content", buildJsonObject {
                                put("merchant", sample.merchant); put("productName", sample.product)
                                put("ledgerRemark", sample.expected); put("amount", 27.5)
                                put("categoryHint", "餐饮消费/零食水果"); put("eventType", "EXPENSE")
                            }.toString()) })
                        }) })
                    }.toString().byteInputStream()
                    override fun connect() = Unit
                    override fun disconnect() = Unit
                    override fun usingProxy() = false
                }
            }
            val response = provider.analyze(
                ScreenshotAiProviderConfig(ScreenshotAiProviderId.QWEN, true, "https://fixture.invalid", "fixture"),
                "fixture-key", ScreenshotAiRequest("fixture", "test", "test", "${sample.merchant} ${sample.product}", "餐饮消费/零食水果")
            ) as ScreenshotAiProviderResult.Success
            val decision = ScreenshotOrderDecisionCore.decide(ScreenshotOrderDecisionInput(
                capturedAt = 10_000L, candidates = emptyList(), historicalOrders = emptyList(),
                aiCandidate = response.candidate, modelRequired = true
            ))
            val fixture = Fixture(now = 20_000L)
            val event = decision.eventDecisions.single().event
            assertEquals("Product evidence must remain available for classification", sample.product, event.ledgerNote)
            val saved = fixture.service.recordAutomaticEvent(event, AutomaticEventPolicy.SCREENSHOT_WINDOW)
            assertTrue(saved is LedgerMutationResult.Created)
            LedgerRemarkPolicy.resolve(fixture.expenses.inserted.single())
        }
        assertEquals(modelRemarkExamples.map { it.expected }, actual)
    }

    @Test
    fun newEditorDraftCreatesNormalizedManualExpenseWithBlankRemark() = runTest {
        val fixture = Fixture(now = 2_000L)

        val result = fixture.service.saveEditorDraft(
            ExpenseEditorDraft.newManual(now = 1_000L, l2Category = "外卖聚餐").copy(
                amount = 34.1,
                merchant = "  艾炒酸奶  "
            )
        )

        assertTrue(result is LedgerMutationResult.Created)
        val saved = fixture.expenses.inserted.single()
        assertEquals("艾炒酸奶", saved.merchant)
        assertEquals("艾炒酸奶", saved.normalizedMerchant)
        assertEquals("", saved.userRemark)
        assertEquals("", saved.rawText)
        assertEquals(SourceType.MANUAL, saved.source)
        assertEquals(1_000L, saved.timestamp)
        assertEquals(listOf(null), fixture.ratePreparer.previousIds)
    }

    @Test
    fun editingFetchesPersistedRowAndKeepsRawEvidenceAndCreationTime() = runTest {
        val fixture = Fixture(now = 9_000L)
        fixture.expenses.existing += expense(
            id = 7L,
            rawText = "OCR 原始证据",
            createdAt = 111L,
            userRemark = "旧备注"
        )

        val result = fixture.service.saveEditorDraft(
            ExpenseEditorDraft(
                expenseId = 7L,
                amount = 18.8,
                merchant = "新商户",
                userRemark = " 新备注 ",
                l1Category = L1Category.FOOD,
                l2Category = "正餐",
                region = Region.CN,
                timestamp = 8_000L,
                source = SourceType.MANUAL,
                eventType = EventType.EXPENSE
            )
        )

        assertEquals(LedgerMutationResult.Updated(7L), result)
        val saved = fixture.expenses.inserted.single()
        assertEquals("OCR 原始证据", saved.rawText)
        assertEquals("新备注", saved.userRemark)
        assertEquals(111L, saved.createdAt)
        assertEquals(9_000L, saved.updatedAt)
        assertTrue(saved.userCorrected)
    }

    @Test
    fun deletingDetachesEvidenceInsideTransactionBeforeDeletingRow() = runTest {
        val fixture = Fixture(now = 9_000L)
        fixture.expenses.existing += expense(id = 55L)
        fixture.detachResult = DetachedEvidenceLinks(screenshotCount = 2, notificationCount = 1)

        val result = fixture.service.delete(55L)

        assertEquals(
            listOf("transaction:start", "detach:55", "delete:55", "transaction:end"),
            fixture.calls
        )
        assertEquals(LedgerMutationResult.Deleted(55L, 2, 1), result)
    }

    @Test
    fun standardAutomaticDuplicateReturnsExistingExpenseId() = runTest {
        val fixture = Fixture(now = 9_000L)
        fixture.expenses.existing += expense(
            id = 13_230L,
            normalizedMerchant = "艾炒酸奶",
            merchant = "艾炒酸奶",
            amount = 34.1,
            timestamp = 10_000L
        )

        val result = fixture.service.recordAutomaticEvent(
            event = parsedEvent(merchant = "艾炒酸奶", amount = 34.1, timestamp = 10_500L),
            policy = AutomaticEventPolicy.STANDARD_WINDOW
        )

        assertEquals(LedgerMutationResult.Duplicate(13_230L), result)
        assertTrue(fixture.expenses.inserted.isEmpty())
    }

    @Test
    fun modelCategoryYieldsToLearnedRuleAtPersistence() = runTest {
        val rules = FakeLedgerLearningDao().apply {
            this.rules += PersonalCategoryRuleEntity(
                normalizedMerchant = "测试外卖",
                requiredKeywords = "牛肉",
                l1Category = L1Category.FOOD,
                l2Category = "正餐",
                rationale = "首次分类修正归纳",
                sourceCorrectionIds = "1",
                createdAt = 1L,
                updatedAt = 1L
            )
            corrections += LedgerLearningCorrectionEntity(id = 1, expenseId = 10, evidenceId = 1,
                originalL1 = L1Category.FOOD, originalL2 = "外卖聚餐", correctedL1 = L1Category.FOOD,
                correctedL2 = "正餐", normalizedMerchant = "测试外卖", merchantSemantic = "测试外卖",
                productSemantic = "午餐牛肉面", changedFields = "CATEGORY", createdAt = 1L)
        }
        val fixture = Fixture(now = 9_000L, ledgerLearningDao = rules)

        val result = fixture.service.recordAutomaticEvent(
            event = ParsedExpenseEvent(
                amount = 28.0,
                merchant = "测试外卖",
                normalizedMerchant = "测试外卖",
                rawText = "午餐牛肉面",
                ledgerNote = "午餐牛肉面",
                l1Category = L1Category.FOOD,
                l2Category = "外卖聚餐",
                region = Region.CN,
                timestamp = 10_000L,
                sourceType = SourceType.IMAGE,
                eventType = EventType.EXPENSE,
                confidence = 0.9, modelAuthoritative = true
            ),
            policy = AutomaticEventPolicy.SCREENSHOT_WINDOW
        )

        assertTrue(result is LedgerMutationResult.Created)
        val saved = fixture.expenses.inserted.single()
        assertEquals(L1Category.FOOD, saved.l1Category)
        assertEquals("早中晚餐", saved.l2Category)
    }

    @Test
    fun learnedRuleIsAppliedByTheActualScreenshotAutomaticEntryPath() = runTest {
        val rules = FakeLedgerLearningDao().apply {
            this.rules += PersonalCategoryRuleEntity(
                normalizedMerchant = "测试外卖",
                requiredKeywords = "牛肉",
                l1Category = L1Category.FOOD,
                l2Category = "正餐",
                rationale = "首次分类修正归纳",
                sourceCorrectionIds = "1",
                createdAt = 1L,
                updatedAt = 1L
            )
            corrections += LedgerLearningCorrectionEntity(id = 1, expenseId = 10, evidenceId = 1,
                originalL1 = L1Category.FOOD, originalL2 = "外卖聚餐", correctedL1 = L1Category.FOOD,
                correctedL2 = "正餐", normalizedMerchant = "测试外卖", merchantSemantic = "测试外卖",
                productSemantic = "午餐牛肉面", changedFields = "CATEGORY", createdAt = 1L)
        }
        val fixture = Fixture(now = 9_000L, ledgerLearningDao = rules)

        val result = fixture.service.recordAutomaticEvent(
            event = ParsedExpenseEvent(
                amount = 28.0,
                merchant = "测试外卖",
                normalizedMerchant = "测试外卖",
                rawText = "午餐牛肉面",
                ledgerNote = "午餐牛肉面",
                l1Category = L1Category.OTHER_ABNORMAL,
                l2Category = "其他消费",
                region = Region.CN,
                timestamp = 10_000L,
                sourceType = SourceType.IMAGE,
                eventType = EventType.EXPENSE,
                confidence = 0.9
            ),
            policy = AutomaticEventPolicy.SCREENSHOT_WINDOW
        )

        assertTrue(result is LedgerMutationResult.Created)
        val saved = fixture.expenses.inserted.single()
        assertEquals(L1Category.FOOD, saved.l1Category)
        assertEquals("早中晚餐", saved.l2Category)
    }

    @Test
    fun firstAutomaticScreenshotCategoryCorrectionReachesTheLearningRecorderAndScheduler() = runTest {
        val recorder = RecordingCorrectionRecorder()
        var scheduled = 0
        val fixture = Fixture(
            now = 9_000L,
            correctionLearningRecorder = recorder,
            onAutomaticCorrectionRecorded = { scheduled += 1 }
        )
        fixture.expenses.existing += expense(
            id = 7L,
            merchant = "测试外卖",
            normalizedMerchant = "测试外卖",
            rawText = "午餐牛肉面"
        ).copy(source = SourceType.IMAGE, userCorrected = false, l1Category = L1Category.OTHER_ABNORMAL, l2Category = "其他消费")

        val result = fixture.service.saveEditorDraft(
            ExpenseEditorDraft(
                expenseId = 7L,
                amount = 20.0,
                merchant = "测试外卖",
                userRemark = "",
                l1Category = L1Category.FOOD,
                l2Category = "正餐",
                region = Region.CN,
                timestamp = 10_000L,
                source = SourceType.IMAGE,
                eventType = EventType.EXPENSE
            )
        )

        assertEquals(LedgerMutationResult.Updated(7L), result)
        assertEquals(1, recorder.calls)
        assertEquals(L1Category.OTHER_ABNORMAL, recorder.before?.l1Category)
        assertEquals(L1Category.FOOD, recorder.after?.l1Category)
        assertEquals(1, scheduled)
    }

    @Test
    fun automaticCategorySaveSurvivesLearningWriterFailureAndQueuesRecovery() = runTest {
        var recoveryScheduled = 0
        val fixture = Fixture(
            now = 9_000L,
            correctionLearningWriter = CorrectionLearningWriter { _, _ ->
                error("学习表暂时不可写")
            },
            onAutomaticCorrectionRecoveryNeeded = { recoveryScheduled += 1 }
        )
        fixture.expenses.existing += expense(
            id = 7L,
            merchant = "测试外卖",
            normalizedMerchant = "测试外卖",
            rawText = "午餐牛肉面"
        ).copy(source = SourceType.IMAGE, l1Category = L1Category.OTHER_ABNORMAL, l2Category = "其他消费")

        val result = fixture.service.saveEditorDraft(
            ExpenseEditorDraft(
                expenseId = 7L, amount = 20.0, merchant = "测试外卖", userRemark = "",
                l1Category = L1Category.FOOD, l2Category = "正餐", region = Region.CN,
                timestamp = 10_000L, source = SourceType.MANUAL, eventType = EventType.EXPENSE
            )
        )

        assertEquals(LedgerMutationResult.Updated(7L), result)
        val saved = fixture.expenses.existing.single { it.id == 7L }
        assertEquals(L1Category.FOOD, saved.l1Category)
        assertEquals("早中晚餐", saved.l2Category)
        assertTrue(saved.correctionLearningPending)
        assertEquals(L1Category.OTHER_ABNORMAL, saved.correctionLearningOriginalL1)
        assertEquals("其他消费", saved.correctionLearningOriginalL2)
        assertEquals(SourceType.IMAGE, saved.correctionLearningOriginalSource)
        assertEquals(1, recoveryScheduled)
    }

    @Test
    fun automaticCategorySaveSurvivesRecoverySchedulerFailure() = runTest {
        val fixture = Fixture(
            now = 9_000L,
            correctionLearningWriter = CorrectionLearningWriter { _, _ -> error("学习表暂时不可写") },
            onAutomaticCorrectionRecoveryNeeded = { error("WorkManager 暂不可用") }
        )
        fixture.expenses.existing += expense(id = 7L, rawText = "午餐牛肉面").copy(
            source = SourceType.IMAGE,
            l1Category = L1Category.OTHER_ABNORMAL,
            l2Category = "其他消费"
        )

        val result = fixture.service.saveEditorDraft(
            ExpenseEditorDraft(
                expenseId = 7L, amount = 20.0, merchant = "测试外卖", userRemark = "",
                l1Category = L1Category.FOOD, l2Category = "正餐", region = Region.CN,
                timestamp = 10_000L, source = SourceType.IMAGE, eventType = EventType.EXPENSE
            )
        )

        assertEquals(LedgerMutationResult.Updated(7L), result)
        val saved = fixture.expenses.existing.single { it.id == 7L }
        assertEquals(L1Category.FOOD, saved.l1Category)
        assertTrue(saved.correctionLearningPending)
    }

    @Test
    fun automaticCategorySaveSurvivesLearningSchedulerFailureAfterEventCommit() = runTest {
        val fixture = Fixture(
            now = 9_000L,
            correctionLearningWriter = CorrectionLearningWriter { _, _ -> true },
            onAutomaticCorrectionRecorded = { error("WorkManager 暂不可用") }
        )
        fixture.expenses.existing += expense(id = 7L, rawText = "午餐牛肉面").copy(
            source = SourceType.IMAGE,
            l1Category = L1Category.OTHER_ABNORMAL,
            l2Category = "其他消费"
        )

        val result = fixture.service.saveEditorDraft(
            ExpenseEditorDraft(
                expenseId = 7L, amount = 20.0, merchant = "测试外卖", userRemark = "",
                l1Category = L1Category.FOOD, l2Category = "正餐", region = Region.CN,
                timestamp = 10_000L, source = SourceType.IMAGE, eventType = EventType.EXPENSE
            )
        )

        assertEquals(LedgerMutationResult.Updated(7L), result)
        assertFalse(fixture.expenses.existing.single { it.id == 7L }.correctionLearningPending)
    }

    @Test
    fun quickCategoryCorrectionSurvivesLegacyMerchantLearningFailure() = runTest {
        val fixture = Fixture(now = 9_000L)
        fixture.learning.failWrites = true
        fixture.expenses.existing += expense(id = 7L, rawText = "午餐牛肉面").copy(
            source = SourceType.IMAGE,
            l1Category = L1Category.OTHER_ABNORMAL,
            l2Category = "其他消费"
        )

        val result = fixture.service.correctCategory(7L, L1Category.FOOD)

        assertEquals(LedgerMutationResult.Updated(7L), result)
        val saved = fixture.expenses.existing.single { it.id == 7L }
        assertEquals(L1Category.FOOD, saved.l1Category)
        assertTrue(saved.correctionLearningPending)
    }

    @Test
    fun successfulLearningWriteClearsRecoverySnapshotAfterCategorySave() = runTest {
        val fixture = Fixture(
            now = 9_000L,
            correctionLearningWriter = CorrectionLearningWriter { _, _ -> true }
        )
        fixture.expenses.existing += expense(id = 7L).copy(
            source = SourceType.IMAGE,
            l1Category = L1Category.OTHER_ABNORMAL,
            l2Category = "其他消费"
        )

        val result = fixture.service.saveEditorDraft(
            ExpenseEditorDraft(
                expenseId = 7L, amount = 20.0, merchant = "测试商户", userRemark = "",
                l1Category = L1Category.FOOD, l2Category = "正餐", region = Region.CN,
                timestamp = 10_000L, source = SourceType.IMAGE, eventType = EventType.EXPENSE
            )
        )

        assertEquals(LedgerMutationResult.Updated(7L), result)
        val saved = fixture.expenses.existing.single { it.id == 7L }
        assertFalse(saved.correctionLearningPending)
        assertEquals(null, saved.correctionLearningOriginalL1)
        assertEquals("", saved.correctionLearningOriginalL2)
    }

    @Test
    fun actualRecorderPersistsTheFirstScreenshotCategoryCorrectionWithLinkedEvidence() = runTest {
        val learningDao = FakeLedgerLearningDao()
        val recorder = RoomLedgerCorrectionLearningRecorder(
            learningDao = learningDao,
            importedEvidenceForExpense = { expenseId ->
                ScreenshotEvidenceEntity(
                    id = 91L,
                    mediaStoreId = 7L,
                    contentUri = "content://test/$expenseId",
                    capturedAt = 1_000L,
                    observedAt = 1_000L,
                    rawText = "午餐牛肉面",
                    linkedExpenseId = expenseId,
                    decision = ScreenshotCaptureDecision.IMPORTED,
                    decisionReason = "测试"
                )
            },
            nowMillis = { 9_000L }
        )
        val before = expense(
            id = 7L,
            merchant = "测试外卖",
            normalizedMerchant = "测试外卖",
            rawText = "午餐牛肉面"
        ).copy(source = SourceType.IMAGE, userCorrected = false, l1Category = L1Category.OTHER_ABNORMAL, l2Category = "其他消费")
        val after = before.copy(userCorrected = true, l1Category = L1Category.FOOD, l2Category = "正餐")

        assertTrue(recorder.recordFirstAutomaticCorrection(before, after))
        val sample = learningDao.corrections.single()
        assertEquals(7L, sample.expenseId)
        assertEquals(91L, sample.evidenceId)
        assertEquals("CATEGORY", sample.changedFields)
        assertEquals("午餐牛肉面", sample.productSemantic)
    }

    @Test
    fun explicitScreenshotOrderTimeEnrichesOneMatchingImageRowWithoutCreatingADuplicate() = runTest {
        val fixture = Fixture(now = 99_000L)
        fixture.expenses.existing += expense(
            id = 14_622L,
            amount = 113.0,
            merchant = "四季青山,抹茶四季春",
            normalizedMerchant = "四季青山抹茶四季春",
            timestamp = 1_000_000L
        ).copy(
            source = SourceType.IMAGE,
            l1Category = L1Category.FOOD,
            l2Category = "零食水果"
        )
        val exactScreenshot = ParsedExpenseEvent(
            amount = 113.0,
            merchant = "古茗科技集团有限公司",
            normalizedMerchant = "古茗科技集团有限公司",
            rawText = "支付成功",
            ledgerNote = "古茗科技集团有限公司",
            userRemark = "抹茶四季春",
            l1Category = L1Category.FOOD,
            l2Category = "饮料咖啡",
            region = Region.CN,
            timestamp = 1_056_000L,
            sourceType = SourceType.WECHAT_PAY,
            eventType = EventType.EXPENSE,
            confidence = 0.9
        )

        val result = fixture.service.recordAutomaticEvent(
            event = exactScreenshot,
            policy = AutomaticEventPolicy.SCREENSHOT_ORDER_TIME
        )

        assertEquals(LedgerMutationResult.Updated(14_622L), result)
        val saved = fixture.expenses.existing.single { it.id == 14_622L }
        assertEquals("古茗科技集团有限公司", saved.merchant)
        assertEquals("烟酒茶", saved.l2Category)
        assertEquals("抹茶四季春", LedgerRemarkPolicy.resolve(saved))
        assertEquals(1_056_000L, saved.timestamp)
        assertEquals(SourceType.WECHAT_PAY, saved.source)
        assertEquals(1, fixture.expenses.existing.size)
    }

    @Test
    fun explicitScreenshotOrderTimeRefusesToGuessBetweenTwoImageRows() = runTest {
        val fixture = Fixture(now = 99_000L)
        fixture.expenses.existing += expense(
            id = 1L, amount = 10.0, merchant = "旧商户甲", normalizedMerchant = "旧商户甲", timestamp = 1_000_000L
        ).copy(source = SourceType.IMAGE)
        fixture.expenses.existing += expense(
            id = 2L, amount = 10.0, merchant = "旧商户乙", normalizedMerchant = "旧商户乙", timestamp = 1_030_000L
        ).copy(source = SourceType.IMAGE)

        val result = fixture.service.recordAutomaticEvent(
            event = parsedEvent(merchant = "苏州供电公司", amount = 10.0, timestamp = 1_025_000L),
            policy = AutomaticEventPolicy.SCREENSHOT_ORDER_TIME
        )

        assertTrue(result is LedgerMutationResult.Rejected)
        assertEquals(2, fixture.expenses.existing.size)
    }

    @Test
    fun subscriptionOccurrenceAndExpenseAreCommittedInOneTransaction() = runTest {
        val fixture = Fixture(now = 9_000L)

        val first = fixture.service.recordSubscriptionOccurrence(subscriptionDraft("2026-07"))
        val second = fixture.service.recordSubscriptionOccurrence(subscriptionDraft("2026-07"))

        assertEquals(LedgerMutationResult.Created(1L), first)
        assertEquals(LedgerMutationResult.Duplicate(1L), second)
        assertEquals(1, fixture.expenses.inserted.size)
        assertEquals(1, fixture.subscriptions.occurrences.size)
        assertEquals(
            listOf(
                "transaction:start", "occurrence:insert", "expense:insert", "occurrence:link", "transaction:end",
                "transaction:start", "occurrence:duplicate", "transaction:end"
            ),
            fixture.calls
        )
    }

    @Test
    fun duplicateCreatesNewIdentityWithoutChangingOriginal() = runTest {
        val fixture = Fixture(now = 9_000L)
        fixture.expenses.existing += expense(id = 7L, createdAt = 111L)

        val result = fixture.service.duplicate(7L)

        assertEquals(LedgerMutationResult.Created(8L), result)
        val duplicated = fixture.expenses.inserted.single()
        assertEquals(8L, duplicated.id)
        assertEquals(9_000L, duplicated.timestamp)
        assertEquals(9_000L, duplicated.createdAt)
        assertEquals(9_000L, duplicated.updatedAt)
        assertEquals("test:7:copy:9000", duplicated.dedupGroupId)
        assertTrue(fixture.expenses.existing.any { it.id == 7L && it.createdAt == 111L })
    }

    @Test
    fun fullRefundKeepsExpenseAndStoresCorrectionMetadata() = runTest {
        val fixture = Fixture(now = 9_000L)
        fixture.expenses.existing += expense(id = 7L, amount = 88.0)

        val result = fixture.service.markFullRefund(7L)

        assertEquals(LedgerMutationResult.Updated(7L), result)
        val saved = fixture.expenses.inserted.single()
        assertEquals(EventType.EXPENSE, saved.eventType)
        assertTrue(saved.includedInSpending)
        assertEquals(88.0, saved.amount, 0.001)
        assertEquals(88.0, saved.refundAmount, 0.001)
        assertTrue(saved.refundNote.contains("全额退款"))
        assertTrue(saved.userCorrected)
        assertEquals(9_000L, saved.refundUpdatedAt)
    }

    @Test
    fun categoryCorrectionCommitsLedgerBeforeIndependentLearningWrites() = runTest {
        val fixture = Fixture(now = 9_000L)
        fixture.expenses.existing += expense(id = 7L, merchant = "便利店", normalizedMerchant = "便利店")

        val result = fixture.service.correctCategory(7L, L1Category.SHOPPING)

        assertEquals(LedgerMutationResult.Updated(7L), result)
        assertEquals(
            listOf(
                "transaction:start", "expense:update", "transaction:end",
                "transaction:start", "transaction:end"
            ),
            fixture.calls
        )
        assertEquals(L1Category.SHOPPING, fixture.expenses.inserted.single().l1Category)
        assertTrue(fixture.expenses.inserted.single().userCorrected)
        assertEquals(L1Category.SHOPPING, fixture.learning.profiles.single().preferredCategory)
        assertTrue(fixture.learning.weights.any { it.l1Category == L1Category.SHOPPING })
    }

    @Test
    fun automaticRepairNeverOverwritesUserCorrection() = runTest {
        val fixture = Fixture(now = 9_000L)
        fixture.expenses.existing += expense(id = 7L).copy(userCorrected = true, userRemark = "用户备注")

        val result = fixture.service.repairAutomaticExpense(
            7L,
            parsedEvent(merchant = "新商户", amount = 19.9, timestamp = 12_000L).copy(userRemark = "模型备注")
        )

        assertTrue(result is LedgerMutationResult.Rejected)
        assertTrue(fixture.expenses.inserted.isEmpty())
        assertEquals("测试商户", fixture.expenses.existing.single().merchant)
        assertEquals("用户备注", fixture.expenses.existing.single().userRemark)
    }

    @Test
    fun automaticRepairPropagatesFinalRemarkWithoutErasingItForLegacyEvents() = runTest {
        for (previous in listOf(null, "旧模型备注")) {
            val fixture = Fixture(now = 9_000L)
            fixture.expenses.existing += expense(id = 7L).copy(userRemark = previous)
            val event = parsedEvent(merchant = "测试商店", amount = 19.9, timestamp = 12_000L)
                .copy(ledgerNote = "零食共10件", userRemark = "测试商店(中心店)")
            assertEquals(LedgerMutationResult.Updated(7L), fixture.service.repairAutomaticExpense(7L, event))
            assertEquals("测试商店(中心店)", LedgerRemarkPolicy.resolve(fixture.expenses.existing.single()))
            assertEquals("零食共10件", fixture.expenses.existing.single().rawText)
            fixture.service.repairAutomaticExpense(7L, event.copy(userRemark = null))
            assertEquals("测试商店(中心店)", fixture.expenses.existing.single().userRemark)
        }
    }

    @Test
    fun categoryReconciliationOnlyChangesUncorrectedAutomaticCategory() = runTest {
        val fixture = Fixture(now = 9_000L)
        val original = expense(id = 7L, amount = 35.6, merchant = "湘当有饭", rawText = "原始截图事实")
            .copy(source = SourceType.IMAGE, l2Category = "饮料咖啡", decisionSource = "SCREENSHOT_MODEL")
        fixture.expenses.existing += original

        val result = fixture.service.reconcileAutomaticCategory(
            7L,
            CategoryChoice(L1Category.FOOD, "外卖")
        )

        assertEquals(LedgerMutationResult.Updated(7L), result)
        val saved = fixture.expenses.existing.single()
        assertEquals("外卖", saved.l2Category)
        assertEquals("PERSONAL_LEARNING_RECONCILED", saved.decisionSource)
        assertEquals(original.amount, saved.amount, 0.001)
        assertEquals(original.merchant, saved.merchant)
        assertEquals(original.rawText, saved.rawText)
        assertEquals(original.timestamp, saved.timestamp)
        assertFalse(saved.userCorrected)
    }

    @Test
    fun automaticRepairUpdatesOnlyAutomaticFieldsAndKeepsIdentity() = runTest {
        val fixture = Fixture(now = 9_000L)
        fixture.expenses.existing += expense(id = 7L, rawText = "旧摘要")
        val event = parsedEvent(merchant = "新商户", amount = 19.9, timestamp = 12_000L)

        val result = fixture.service.repairAutomaticExpense(7L, event)

        assertEquals(LedgerMutationResult.Updated(7L), result)
        val saved = fixture.expenses.inserted.single()
        assertEquals(7L, saved.id)
        assertEquals("新商户", saved.merchant)
        assertEquals(19.9, saved.amount, 0.001)
        assertEquals(event.ledgerNote, saved.rawText)
        assertEquals(9_000L, saved.updatedAt)
    }

    @Test
    fun reviewedImportReusesOneCategorySnapshotForTheWholeOperation() = runTest {
        var catalogReads = 0
        val fixture = Fixture(now = 9_000L, categoryCatalogProvider = { catalogReads++; null })
        val rows = (1..20).map { importedDraft(dedupGroupId = "batch-$it", amount = it.toDouble()) }
        val results = fixture.service.importReviewedRows(rows)
        assertEquals(20, results.filterIsInstance<LedgerMutationResult.Created>().size)
        assertEquals("One import must not seed/read the category catalog per row", 1, catalogReads)
        assertEquals(rows.map { it.amount }, fixture.expenses.inserted.map { it.amount })
    }

    @Test
    fun reviewedImportReportsDuplicateAndAppliesRefundToOriginalExpense() = runTest {
        val fixture = Fixture(now = 9_000L)
        fixture.expenses.existing += expense(id = 7L, amount = 120.0).copy(
            l1Category = L1Category.SHOPPING,
            dedupGroupId = "existing-row"
        )
        val duplicate = importedDraft(dedupGroupId = "existing-row", amount = 120.0)
        val refund = importedDraft(
            dedupGroupId = "refund-row",
            amount = -45.0,
            eventType = EventType.REFUND,
            rawText = "退款到账"
        )

        val results = fixture.service.importReviewedRows(listOf(duplicate, refund))

        assertEquals(listOf(LedgerMutationResult.Duplicate(7L), LedgerMutationResult.Updated(7L)), results)
        val saved = fixture.expenses.inserted.single()
        assertEquals(45.0, saved.refundAmount, 0.001)
        assertTrue(saved.refundNote.contains("退款到账"))
        assertTrue(saved.userCorrected)
    }

    @Test
    fun imageMonthReplacementPreservesCorrectedRowsAndReportsInsertedKey() = runTest {
        val fixture = Fixture(now = 9_000L)
        val zone = ZoneId.systemDefault()
        val timestamp = LocalDateTime.of(2026, 2, 23, 15, 40)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        fixture.expenses.existing += expense(id = 1L, amount = 43_121.0, timestamp = timestamp).copy(source = SourceType.IMAGE)
        fixture.expenses.existing += expense(id = 2L, amount = 99.0, timestamp = timestamp + 60_000L).copy(
            source = SourceType.IMAGE,
            userCorrected = true
        )
        val event = parsedEvent(merchant = "房租", amount = 3_121.0, timestamp = timestamp)

        val result = fixture.service.replaceReviewedImageMonths(listOf(event), setOf("2026-02"))

        assertEquals(1, result.removedCount)
        assertEquals(1, result.insertedCount)
        assertEquals(1, result.preservedCorrectedCount)
        assertEquals(listOf(imageImportMutationEventKey(event)), result.insertedEventKeys)
        assertTrue(fixture.expenses.existing.any { it.id == 2L && it.userCorrected })
        assertFalse(fixture.expenses.existing.any { it.amount == 43_121.0 })
        assertTrue(fixture.expenses.existing.any { it.amount == 3_121.0 })
    }

    @Test
    fun imageDayReplacementRemovesOnlyThatDaysUncorrectedImageRows() = runTest {
        val fixture = Fixture(now = 9_000L)
        val zone = ZoneId.systemDefault()
        val targetTimestamp = LocalDateTime.of(2026, 2, 23, 15, 40)
            .atZone(zone).toInstant().toEpochMilli()
        val nextDayTimestamp = LocalDateTime.of(2026, 2, 24, 10, 0)
            .atZone(zone).toInstant().toEpochMilli()
        fixture.expenses.existing += expense(id = 1L, amount = 431.0, timestamp = targetTimestamp)
            .copy(source = SourceType.IMAGE)
        fixture.expenses.existing += expense(id = 2L, amount = 88.0, timestamp = nextDayTimestamp)
            .copy(source = SourceType.IMAGE)
        val event = parsedEvent(merchant = "原账确认订单", amount = 31.0, timestamp = targetTimestamp)

        val result = fixture.service.replaceReviewedImageDays(listOf(event), setOf("2026-02-23"))

        assertEquals(1, result.removedCount)
        assertEquals(1, result.insertedCount)
        assertTrue(fixture.expenses.existing.any { it.timestamp == nextDayTimestamp && it.amount == 88.0 })
        assertTrue(fixture.expenses.existing.any { it.timestamp == targetTimestamp && it.amount == 31.0 })
        assertFalse(fixture.expenses.existing.any { it.timestamp == targetTimestamp && it.amount == 431.0 })
    }

    @Test
    fun automaticRemarkUpdateIsRejectedAfterUserCorrection() = runTest {
        val fixture = Fixture(now = 9_000L)
        fixture.expenses.existing += expense(id = 7L, rawText = "用户保留内容").copy(userCorrected = true)

        val result = fixture.service.updateAutomaticRemarkIfUncorrected(7L, "自动摘要")

        assertTrue(result is LedgerMutationResult.Rejected)
        assertEquals("用户保留内容", fixture.expenses.existing.single().rawText)
        assertTrue(fixture.expenses.inserted.isEmpty())
    }

    private class Fixture(
        now: Long,
        ledgerLearningDao: LedgerLearningDao? = null,
        correctionLearningWriter: CorrectionLearningWriter = NoopCorrectionLearningWriter,
        correctionLearningRecorder: LedgerCorrectionLearningRecorder = NoopLedgerCorrectionLearningRecorder,
        onAutomaticCorrectionRecorded: () -> Unit = {},
        onAutomaticCorrectionRecoveryNeeded: () -> Unit = {},
        categoryCatalogProvider: suspend () -> com.nanzhufeng.expensecapture.domain.model.CategoryRuntimeCatalog? = { null }
    ) {
        val calls = mutableListOf<String>()
        val expenses = FakeExpenseDao(calls)
        val subscriptions = FakeSubscriptionDao(calls)
        val learning = FakeMerchantLearningDao()
        val ratePreparer = RecordingRatePreparer()
        var detachResult = DetachedEvidenceLinks(0, 0)
        val service = RoomLedgerMutationService(
            expenseDao = expenses,
            merchantLearningDao = learning,
            subscriptionDao = subscriptions,
            transactionRunner = object : LedgerTransactionRunner {
                override suspend fun <T> run(block: suspend () -> T): T {
                    calls += "transaction:start"
                    return try {
                        block()
                    } finally {
                        calls += "transaction:end"
                    }
                }
            },
            detachDeletedEvidence = { expenseId ->
                calls += "detach:$expenseId"
                detachResult
            },
            rateSnapshots = ratePreparer,
            ledgerLearningDao = ledgerLearningDao,
            correctionLearningWriter = correctionLearningWriter,
            correctionLearningRecorder = correctionLearningRecorder,
            onAutomaticCorrectionRecorded = onAutomaticCorrectionRecorded,
            onAutomaticCorrectionRecoveryNeeded = onAutomaticCorrectionRecoveryNeeded,
            categoryCatalogProvider = categoryCatalogProvider,
            nowMillis = { now }
        )
    }

    private class RecordingRatePreparer : ExpenseRateSnapshotPreparer {
        val previousIds = mutableListOf<Long?>()

        override suspend fun prepare(entity: ExpenseEntity, previous: ExpenseEntity?): ExpenseEntity {
            previousIds += previous?.id
            return entity
        }
    }

    private class FakeExpenseDao(
        private val calls: MutableList<String>
    ) : ExpenseDao {
        override suspend fun pendingOneShotSourceReconciliationCount(): Int = 0
        override suspend fun reconcileOneShotCaptureSources(updatedAt: Long): Int =
            error("来源修正由真实 Room 回归覆盖")

        val inserted = mutableListOf<ExpenseEntity>()
        val existing = mutableListOf<ExpenseEntity>()

        override suspend fun countAll(): Int = existing.size
        override suspend fun deleteAll(): Int = existing.size.also { existing.clear() }
        override suspend fun insert(expense: ExpenseEntity): Long {
            calls += "expense:insert"
            val id = expense.id.takeIf { it > 0L }
                ?: ((existing + inserted).maxOfOrNull(ExpenseEntity::id)?.plus(1L) ?: 1L)
            val saved = expense.copy(id = id)
            existing.removeAll { it.id == id }
            inserted.removeAll { it.id == id }
            existing += saved
            inserted += saved
            return id
        }
        override suspend fun update(expense: ExpenseEntity): Int {
            calls += "expense:update"
            val index = existing.indexOfFirst { it.id == expense.id }
            if (index < 0) return 0
            existing[index] = expense
            inserted.removeAll { it.id == expense.id }
            inserted += expense
            return 1
        }
        override suspend fun findById(id: Long): ExpenseEntity? = existing.firstOrNull { it.id == id }
        override suspend fun updateRawTextIfUncorrected(id: Long, rawText: String, updatedAt: Long): Int {
            val index = existing.indexOfFirst { it.id == id && !it.userCorrected }
            if (index < 0) return 0
            val saved = existing[index].copy(rawText = rawText, updatedAt = updatedAt)
            existing[index] = saved
            inserted.removeAll { it.id == id }
            inserted += saved
            return 1
        }
        override suspend fun findByImportEvidence(importEvidence: String): ExpenseEntity? =
            existing.firstOrNull { it.importEvidence == importEvidence }
        override suspend fun delete(expense: ExpenseEntity) {
            calls += "delete:${expense.id}"
            existing.removeAll { it.id == expense.id }
            inserted.removeAll { it.id == expense.id }
        }
        override suspend fun resolvePendingRate(
            currencyCode: String,
            startInclusive: Long,
            endExclusive: Long,
            cnyRate: Double,
            referenceEpochDay: Long,
            source: com.nanzhufeng.expensecapture.data.db.RateSource,
            resolvedStatus: com.nanzhufeng.expensecapture.data.db.RateStatus,
            pendingStatus: com.nanzhufeng.expensecapture.data.db.RateStatus,
            updatedAt: Long
        ): Int = 0
        override suspend fun listIncludedExpenses(start: Long, end: Long): List<ExpenseEntity> = emptyList()
        override suspend fun listBySourceAndPeriod(source: SourceType, start: Long, end: Long): List<ExpenseEntity> =
            existing.filter { it.source == source && it.timestamp >= start && it.timestamp < end }
        override suspend fun deleteUncorrectedBySourceAndPeriod(source: SourceType, start: Long, end: Long): Int {
            val removed = existing.filter { it.source == source && !it.userCorrected && it.timestamp >= start && it.timestamp < end }
            existing.removeAll(removed.toSet())
            inserted.removeAll(removed.toSet())
            return removed.size
        }
        override fun observeRecent(limit: Int): Flow<List<ExpenseEntity>> = flowOf(existing.take(limit))
        override fun observeLedgerPage(query: SupportSQLiteQuery): Flow<List<ExpenseEntity>> = flowOf(emptyList())
        override fun observeLedgerAmountFacts(query: SupportSQLiteQuery): Flow<List<LedgerAmountFact>> = flowOf(emptyList())
        override fun observeLedgerCategoryFacts(query: SupportSQLiteQuery): Flow<List<LedgerCategoryFact>> = flowOf(emptyList())
        override fun observeLedgerSummary(query: SupportSQLiteQuery): Flow<List<LedgerSummaryRow>> = flowOf(emptyList())
        override fun observeLedgerSourceStatusesQuery(query: SupportSQLiteQuery): Flow<List<LedgerSourceStatusRow>> = flowOf(emptyList())
        override fun observeLedgerSourceStatuses(): Flow<List<LedgerSourceStatusRow>> = flowOf(emptyList())
        override suspend fun listAll(): List<ExpenseEntity> = existing
        override suspend fun listHistoricalAutomaticCorrectionsWithoutLearning(limit: Int): List<ExpenseEntity> = emptyList()
        override suspend fun clearCorrectionLearningRecovery(expenseId: Long): Int {
            val index = existing.indexOfFirst { it.id == expenseId }
            if (index < 0) return 0
            val saved = existing[index].copy(
                correctionLearningPending = false,
                correctionLearningOriginalL1 = null,
                correctionLearningOriginalL2 = "",
                correctionLearningOriginalSource = null
            )
            existing[index] = saved
            inserted.removeAll { it.id == expenseId }
            inserted += saved
            return 1
        }
        override suspend fun updateAppliedLearningReferences(expenseId: Long, ruleId: Long?, memoryId: Long?): Int = 0
        override suspend fun findByDedupGroupId(dedupGroupId: String): ExpenseEntity? =
            existing.firstOrNull { it.dedupGroupId == dedupGroupId }
        override suspend fun findSimilar(
            normalizedMerchant: String,
            minAmount: Double,
            maxAmount: Double,
            start: Long,
            end: Long,
            eventType: EventType,
            currencyCode: String
        ): ExpenseEntity? = existing.firstOrNull {
            it.normalizedMerchant == normalizedMerchant &&
                it.currencyCode == currencyCode &&
                it.amount in minAmount..maxAmount &&
                it.timestamp in start..end &&
                it.eventType == eventType
        }
        override suspend fun findUncorrectedAmountTimeCandidates(
            minAmount: Double,
            maxAmount: Double,
            start: Long,
            end: Long,
            targetTimestamp: Long,
            currencyCode: String,
            eventType: EventType
        ): List<ExpenseEntity> = existing
            .filter {
                !it.userCorrected && it.source == SourceType.IMAGE &&
                    it.currencyCode == currencyCode && it.eventType == eventType &&
                    it.amount in minAmount..maxAmount && it.timestamp in start..end
            }
            .sortedBy { kotlin.math.abs(it.timestamp - targetTimestamp) }
            .take(2)
        override suspend fun findAutomaticImageCandidatesByMerchantEvidence(
            source: SourceType,
            merchant: String,
            start: Long,
            end: Long
        ): List<ExpenseEntity> = emptyList()
        override suspend fun findRefundTarget(
            l1Category: L1Category,
            region: Region,
            normalizedMerchant: String,
            minAmount: Double,
            start: Long,
            end: Long,
            eventType: EventType
        ): ExpenseEntity? = existing.firstOrNull {
            it.l1Category == l1Category && it.region == region && it.eventType == eventType &&
                it.timestamp in start..end && it.amount >= minAmount &&
                (normalizedMerchant.isBlank() || it.normalizedMerchant == normalizedMerchant)
        }
    }

    private class FakeSubscriptionDao(
        private val calls: MutableList<String>
    ) : SubscriptionDao {
        val occurrences = mutableListOf<SubscriptionOccurrenceEntity>()

        override fun observePlans(): Flow<List<SubscriptionPlanEntity>> = flowOf(emptyList())
        override suspend fun listRunnablePlans(): List<SubscriptionPlanEntity> = emptyList()
        override suspend fun allPlans(): List<SubscriptionPlanEntity> = emptyList()
        override suspend fun findPlanById(id: Long): SubscriptionPlanEntity? = null
        override suspend fun findPlanByKey(planKey: String): SubscriptionPlanEntity? = null
        override suspend fun insertPlan(plan: SubscriptionPlanEntity): Long = plan.id
        override suspend fun updatePlan(plan: SubscriptionPlanEntity) = Unit
        override suspend fun updatePauseState(id: Long, paused: Boolean, effectiveStartEpochDay: Long, updatedAt: Long) = Unit
        override suspend fun archivePlan(id: Long, archivedAt: Long) = Unit
        override suspend fun insertOccurrenceIgnore(occurrence: SubscriptionOccurrenceEntity): Long {
            if (occurrences.any { it.planId == occurrence.planId && it.periodKey == occurrence.periodKey }) {
                calls += "occurrence:duplicate"
                return -1L
            }
            calls += "occurrence:insert"
            val saved = occurrence.copy(id = occurrences.size + 1L)
            occurrences += saved
            return saved.id
        }
        override suspend fun updateOccurrenceExpenseId(occurrenceId: Long, expenseId: Long) {
            calls += "occurrence:link"
            val index = occurrences.indexOfFirst { it.id == occurrenceId }
            occurrences[index] = occurrences[index].copy(expenseId = expenseId)
        }
        override suspend fun occurrencesForPlan(planId: Long): List<SubscriptionOccurrenceEntity> =
            occurrences.filter { it.planId == planId }
        override suspend fun allOccurrences(): List<SubscriptionOccurrenceEntity> = occurrences
        override suspend fun findOccurrenceByExpenseId(expenseId: Long): SubscriptionOccurrenceEntity? =
            occurrences.firstOrNull { it.expenseId == expenseId }
        override suspend fun deleteAllOccurrences(): Int = occurrences.size.also { occurrences.clear() }
        override suspend fun deleteAllPlans(): Int = 0
    }

    private class FakeMerchantLearningDao : MerchantLearningDao {
        val profiles = mutableListOf<MerchantProfileEntity>()
        val weights = mutableListOf<MerchantCategoryWeightEntity>()
        var failWrites = false

        override suspend fun listProfiles(): List<MerchantProfileEntity> = profiles
        override suspend fun listWeights(): List<MerchantCategoryWeightEntity> = weights
        override suspend fun profileCount(): Int = profiles.size
        override suspend fun weightCount(): Int = weights.size
        override suspend fun deleteProfiles(): Int = profiles.size.also { profiles.clear() }
        override suspend fun deleteWeights(): Int = weights.size.also { weights.clear() }
        override suspend fun upsertProfile(profile: MerchantProfileEntity) {
            check(!failWrites) { "商户学习表暂时不可写" }
            profiles.removeAll { it.normalizedMerchant == profile.normalizedMerchant }
            profiles += profile
        }
        override suspend fun profileForMerchant(normalizedMerchant: String): MerchantProfileEntity? =
            profiles.firstOrNull { it.normalizedMerchant == normalizedMerchant }
        override suspend fun upsertWeights(weights: List<MerchantCategoryWeightEntity>) {
            check(!failWrites) { "商户学习表暂时不可写" }
            weights.forEach { incoming ->
                this.weights.removeAll {
                    it.normalizedMerchant == incoming.normalizedMerchant && it.l1Category == incoming.l1Category
                }
                this.weights += incoming
            }
        }
        override suspend fun weightsForMerchant(normalizedMerchant: String): List<MerchantCategoryWeightEntity> =
            weights.filter { it.normalizedMerchant == normalizedMerchant }
    }

    private class FakeLedgerLearningDao : LedgerLearningDao {
        val rules = mutableListOf<PersonalCategoryRuleEntity>()
        val corrections = mutableListOf<LedgerLearningCorrectionEntity>()

        override suspend fun listAllCorrections(): List<LedgerLearningCorrectionEntity> = corrections
        override suspend fun listAllRules(): List<PersonalCategoryRuleEntity> = rules
        override suspend fun insertCorrection(correction: LedgerLearningCorrectionEntity): Long {
            corrections += correction.copy(id = corrections.size + 1L)
            return corrections.size.toLong()
        }
        override suspend fun listPendingSince(consentSince: Long, limit: Int): List<LedgerLearningCorrectionEntity> = emptyList()
        override suspend fun excludePendingBefore(consentSince: Long, processedAt: Long): Int = 0
        override suspend fun markProcessed(ids: List<Long>, state: String, processedAt: Long): Int = 0
        override suspend fun deleteCorrections(): Int = 0
        override suspend fun enabledRulesForMerchant(normalizedMerchant: String): List<PersonalCategoryRuleEntity> =
            rules.filter { it.normalizedMerchant == normalizedMerchant && it.enabled }
        override suspend fun insertRule(rule: PersonalCategoryRuleEntity): Long = 0L
        override suspend fun markRuleApplied(ruleId: Long, now: Long): Int = 0
        override suspend fun registerUserOverride(ruleId: Long, now: Long): Int = 0
        override suspend fun deleteRules(): Int = 0
    }

    private class RecordingCorrectionRecorder : LedgerCorrectionLearningRecorder {
        var calls = 0
        var before: ExpenseEntity? = null
        var after: ExpenseEntity? = null

        override suspend fun recordFirstAutomaticCorrection(before: ExpenseEntity, after: ExpenseEntity): Boolean {
            calls += 1
            this.before = before
            this.after = after
            return true
        }
    }

    private companion object {
        fun expense(
            id: Long,
            amount: Double = 20.0,
            merchant: String = "测试商户",
            normalizedMerchant: String = "测试商户",
            rawText: String = "原始证据",
            userRemark: String? = null,
            timestamp: Long = 10_000L,
            createdAt: Long = 100L
        ): ExpenseEntity = ExpenseEntity(
            id = id,
            amount = amount,
            merchant = merchant,
            normalizedMerchant = normalizedMerchant,
            rawText = rawText,
            userRemark = userRemark,
            l1Category = L1Category.FOOD,
            l2Category = "正餐",
            region = Region.CN,
            timestamp = timestamp,
            source = SourceType.MANUAL,
            confidence = 1.0,
            eventType = EventType.EXPENSE,
            includedInSpending = true,
            dedupGroupId = "test:$id",
            createdAt = createdAt,
            updatedAt = createdAt
        )

        fun parsedEvent(merchant: String, amount: Double, timestamp: Long): ParsedExpenseEvent = ParsedExpenseEvent(
            amount = amount,
            merchant = merchant,
            normalizedMerchant = merchant,
            rawText = "$merchant ¥$amount",
            ledgerNote = merchant,
            l1Category = L1Category.FOOD,
            l2Category = "外卖聚餐",
            region = Region.CN,
            timestamp = timestamp,
            sourceType = SourceType.IMAGE,
            eventType = EventType.EXPENSE,
            confidence = 0.9
        )

        fun importedDraft(
            dedupGroupId: String,
            amount: Double,
            eventType: EventType = EventType.EXPENSE,
            rawText: String = "导入明细"
        ): ImportedExpenseDraft = ImportedExpenseDraft(
            amount = amount,
            merchant = "测试商户",
            normalizedMerchant = "测试商户",
            rawText = rawText,
            l1Category = L1Category.SHOPPING,
            l2Category = "日用百货",
            region = Region.CN,
            timestamp = 10_000L,
            source = SourceType.CSV,
            confidence = 0.9,
            eventType = eventType,
            dedupGroupId = dedupGroupId,
            createdAt = 100L,
            updatedAt = 100L
        )

        fun subscriptionDraft(periodKey: String): SubscriptionOccurrenceDraft = SubscriptionOccurrenceDraft(
            planId = 7L,
            periodKey = periodKey,
            scheduledAt = 1_700_000_000_000L,
            amount = 20.0,
            merchant = "OpenAI",
            normalizedMerchant = "openai",
            rawText = "OpenAI · ChatGPT Plus",
            userRemark = "OpenAI · ChatGPT Plus",
            l1Category = L1Category.DIGITAL_SERVICE,
            l2Category = "AI",
            region = Region.CN,
            currencyCode = "CNY",
            accountName = "",
            planKey = "plan-chatgpt"
        )
    }
}
