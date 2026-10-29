package com.nanzhufeng.expensecapture.data.repository

import android.app.Application
import androidx.room.Room
import androidx.room.withTransaction
import com.nanzhufeng.expensecapture.data.db.*
import com.nanzhufeng.expensecapture.data.evidence.DetachedEvidenceLinks
import com.nanzhufeng.expensecapture.data.exchangerate.ExpenseRateSnapshotPreparer
import com.nanzhufeng.expensecapture.domain.ledger.mutation.*
import com.nanzhufeng.expensecapture.domain.model.*
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class PersonalFieldLearningTest {
    @Test fun categoryOnlySavePreservesLegacyRemarkStorageAndDoesNotInventRemarkEdit() = runTest {
        fixture { db, service, id ->
            db.expenseDao().update(db.expenseDao().findById(id)!!.copy(userRemark = null))
            service.saveEditorDraft(draft(id).copy(l2Category = "外卖", userRemark = "测试咖啡店 · 咖啡月卡会员"))
            assertNull(db.expenseDao().findById(id)!!.userRemark)
            val learned = db.correctionLearningDao().listAllEvents().single()
            assertEquals("测试咖啡店 · 咖啡月卡会员", learned.originalRemark)
            assertEquals(learned.originalRemark, learned.correctedRemark)
            assertEquals("咖啡月卡会员", learned.safeProductSemantic)
            assertEquals("外卖", learned.correctedL2)
        }
    }

    @Test fun platformOnlyCorrectionAppliesToNextMatchingAutomaticEntry() = runTest {
        fixture { db, service, id ->
            service.saveEditorDraft(draft(id).copy(source = SourceType.TAOBAO))
            assertEquals(1, db.correctionLearningDao().listAllEvents().size)
            service.recordAutomaticEvent(incoming(), AutomaticEventPolicy.PROVEN_DISTINCT_ORDER)
            val rows = db.expenseDao().listAll()
            assertEquals(SourceType.TAOBAO, rows.single { it.id != id }.source)
        }
    }
    @Test fun genericInputChannelCorrectionDoesNotRewriteNextManualImageSource() = runTest {
        fixture { db, service, id ->
            service.saveEditorDraft(draft(id).copy(source = SourceType.ONE_SHOT_CAPTURE))
            service.recordAutomaticEvent(incoming(), AutomaticEventPolicy.PROVEN_DISTINCT_ORDER)
            assertEquals(SourceType.IMAGE, db.expenseDao().listAll().single { it.id != id }.source)
        }
    }

    @Test fun specificPlatformLearningFromNewCaptureSourceStillAppliesToNextCapture() = runTest {
        fixture { db, service, id ->
            val original = requireNotNull(db.expenseDao().findById(id))
            db.expenseDao().update(original.copy(source = SourceType.ONE_SHOT_CAPTURE))
            service.saveEditorDraft(draft(id).copy(source = SourceType.TAOBAO))
            service.recordAutomaticEvent(incoming().copy(sourceType = SourceType.ONE_SHOT_CAPTURE),
                AutomaticEventPolicy.PROVEN_DISTINCT_ORDER)
            assertEquals(SourceType.TAOBAO, db.expenseDao().listAll().single { it.id != id }.source)
        }
    }

    @Test fun currencyOnlyCorrectionAppliesWithoutChangingNominalAmount() = runTest {
        fixture { db, service, id ->
            service.saveEditorDraft(draft(id).copy(region = Region.US))
            assertEquals(1, db.correctionLearningDao().listAllEvents().size)
            service.recordAutomaticEvent(incoming(), AutomaticEventPolicy.PROVEN_DISTINCT_ORDER)
            val saved = db.expenseDao().listAll().single { it.id != id }
            assertEquals("USD", saved.currencyCode)
            assertEquals(20.0, saved.amount, 0.0)
        }
    }
    @Test fun laterManualRemarkCorrectionReplacesEarlierLearning() = runTest {
        fixture { db, service, id ->
            service.saveEditorDraft(draft(id).copy(userRemark = "咖啡月度会员"))
            service.saveEditorDraft(draft(id).copy(userRemark = "咖啡订阅"))
            assertEquals(2, db.correctionLearningDao().listAllEvents().size)
            service.recordAutomaticEvent(incoming(), AutomaticEventPolicy.PROVEN_DISTINCT_ORDER)
            assertEquals("咖啡订阅", db.expenseDao().listAll().single { it.id != id }.userRemark)
        }
    }
    @Test fun combinedFieldsReachScreenshotDecisionAndRealLedgerWithoutReview() = runTest {
        fixture { db, service, id ->
            service.saveEditorDraft(draft(id).copy(source = SourceType.TAOBAO, region = Region.US, userRemark = "咖啡订阅"))
            val coordinator = com.nanzhufeng.expensecapture.data.screenshot.ScreenshotEvidenceCoordinator(
                com.nanzhufeng.expensecapture.data.screenshot.RoomScreenshotCapturePersistence(db.screenshotEvidenceDao(), service),
                reviewRepository = com.nanzhufeng.expensecapture.data.review.RoomCaptureReviewRepository(db.captureReviewDao()),
                modelRequired = true,
                learnedFieldsFor = { event ->
                    val learned = resolvePersonalFieldPreference(event, db.correctionLearningDao())
                    com.nanzhufeng.expensecapture.data.screenshot.LearnedCaptureFields(fields = learned)
                })
            val evidence = coordinator.beginWindowCapture("fields-fixture", 1_789_819_200_000)
            val candidate = com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiFieldCandidate(
                merchant = "测试咖啡店", amount = 20.0, eventType = "EXPENSE", productName = "咖啡月卡会员",
                ledgerRemark = "咖啡月卡会员", categoryHint = "饮食消费/饮料咖啡")
            val result = coordinator.finishWindowCapture(evidence, emptyList(), candidate, null)
            assertEquals(com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureDecision.IMPORTED, result.decision)
            val saved = db.expenseDao().listAll().single { it.id != id }
            assertEquals(SourceType.TAOBAO, saved.source)
            assertEquals("USD", saved.currencyCode)
            assertEquals(Region.US, saved.region)
            assertEquals("咖啡订阅", saved.userRemark)
            assertEquals(20.0, saved.amount, 0.0)
            assertTrue(db.captureReviewDao().listAll().isEmpty())
        }
    }
    @Test fun differentPlatformProductOrOriginalRemarkDoesNotInheritUnrelatedFields() = runTest {
        fixture { db, service, id ->
            service.saveEditorDraft(draft(id).copy(source = SourceType.TAOBAO, region = Region.US, userRemark = "咖啡订阅"))
            val dao = db.correctionLearningDao()
            assertTrue(resolvePersonalFieldPreference(incoming().copy(sourceType = SourceType.ALIPAY), dao).isEmpty)
            assertTrue(resolvePersonalFieldPreference(incoming().copy(ledgerNote = "红茶蛋糕甜品", userRemark = "红茶蛋糕甜品"), dao).isEmpty)
            assertNull(resolvePersonalFieldPreference(incoming().copy(userRemark = "咖啡月卡会员20元"), dao).remark)
            dao.deleteEvents(); dao.deleteMemories()
            assertTrue(resolvePersonalFieldPreference(incoming(), dao).isEmpty)
        }
    }
    @Test fun reEditingAllFieldsUsesLatestTargetsAndDisablesDerivedRule() = runTest {
        fixture { db, service, id ->
            service.saveEditorDraft(draft(id).copy(source = SourceType.TAOBAO, region = Region.US, userRemark = "咖啡订阅"))
            val old = db.correctionLearningDao().listAllEvents().single()
            db.ledgerLearningDao().insertRule(PersonalCategoryRuleEntity(normalizedMerchant = "测试咖啡店", requiredKeywords = "咖啡\u001F月卡",
                l1Category = L1Category.FOOD, l2Category = "饮料咖啡", rationale = "旧规则", sourceCorrectionIds = old.id.toString(),
                createdAt = 1, updatedAt = 1, originalSource = SourceType.IMAGE, correctedSource = SourceType.TAOBAO))
            service.saveEditorDraft(draft(id).copy(source = SourceType.WECHAT_PAY, region = Region.HK, userRemark = "咖啡会员"))
            assertFalse(db.ledgerLearningDao().listAllRules().single().enabled)
            service.recordAutomaticEvent(incoming(), AutomaticEventPolicy.PROVEN_DISTINCT_ORDER)
            val saved = db.expenseDao().listAll().single { it.id != id }
            assertEquals(SourceType.WECHAT_PAY, saved.source)
            assertEquals("HKD", saved.currencyCode)
            assertEquals("咖啡会员", saved.userRemark)
        }
    }
    @Test fun clearingRemarkIsRememberedAndDoesNotBecomeMissingLearning() = runTest {
        fixture { db, service, id ->
            service.saveEditorDraft(draft(id).copy(userRemark = ""))
            service.recordAutomaticEvent(incoming(), AutomaticEventPolicy.PROVEN_DISTINCT_ORDER)
            assertEquals("", db.expenseDao().listAll().single { it.id != id }.userRemark)
        }
    }
    @Test fun revertingManualChangesStopsApplyingPreviousTargets() = runTest {
        fixture { db, service, id ->
            service.saveEditorDraft(draft(id).copy(source = SourceType.TAOBAO, region = Region.US, userRemark = "咖啡订阅"))
            service.saveEditorDraft(draft(id))
            service.recordAutomaticEvent(incoming(), AutomaticEventPolicy.PROVEN_DISTINCT_ORDER)
            val saved = db.expenseDao().listAll().single { it.id != id }
            assertEquals(SourceType.IMAGE, saved.source)
            assertEquals("CNY", saved.currencyCode)
            assertEquals("咖啡月卡会员", saved.userRemark)
        }
    }
    @Test fun numericDetailInCorrectedRemarkIsNotCopiedToAnotherAmount() = runTest {
        fixture { db, service, id ->
            service.saveEditorDraft(draft(id).copy(userRemark = "咖啡会员12元"))
            service.recordAutomaticEvent(incoming(), AutomaticEventPolicy.PROVEN_DISTINCT_ORDER)
            assertEquals("咖啡月卡会员", db.expenseDao().listAll().single { it.id != id }.userRemark)
        }
    }
    private suspend fun fixture(block: suspend (AppDatabase, RoomLedgerMutationService, Long) -> Unit) {
        val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java).allowMainThreadQueries().build()
        try {
            val service = RoomLedgerMutationService(db.expenseDao(), db.merchantLearningDao(), db.subscriptionDao(),
                transactionRunner = object : LedgerTransactionRunner { override suspend fun <T> run(block: suspend () -> T): T = db.withTransaction { block() } },
                detachDeletedEvidence = { DetachedEvidenceLinks(0, 0) },
                rateSnapshots = object : ExpenseRateSnapshotPreparer { override suspend fun prepare(entity: ExpenseEntity, previous: ExpenseEntity?) = entity },
                ledgerLearningDao = db.ledgerLearningDao(), correctionLearningDao = db.correctionLearningDao(),
                correctionLearningWriter = RoomCorrectionLearningWriter(db.correctionLearningDao(), { null }, { false }, ruleDao = db.ledgerLearningDao()))
            val id = db.expenseDao().insert(ExpenseEntity(amount = 12.0, merchant = "测试咖啡店", normalizedMerchant = "测试咖啡店",
                rawText = "咖啡月卡会员", userRemark = "咖啡月卡会员", l1Category = L1Category.FOOD, l2Category = "饮料咖啡",
                region = Region.CN, timestamp = 1000, source = SourceType.IMAGE, confidence = .9,
                eventType = EventType.EXPENSE, includedInSpending = true, dedupGroupId = "learning-fields"))
            block(db, service, id)
        } finally { db.close() }
    }
    private fun draft(id: Long) = ExpenseEditorDraft(id, 12.0, "测试咖啡店", "咖啡月卡会员", L1Category.FOOD,
        "饮料咖啡", Region.CN, 1000, SourceType.IMAGE, EventType.EXPENSE)
    private fun incoming() = ParsedExpenseEvent(20.0, "测试咖啡店", "测试咖啡店", "咖啡月卡会员", L1Category.FOOD,
        "饮料咖啡", Region.CN, 2000, SourceType.IMAGE, EventType.EXPENSE, .9,
        ledgerNote = "咖啡月卡会员", userRemark = "咖啡月卡会员")
}
