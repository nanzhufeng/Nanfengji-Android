package com.nanzhufeng.expensecapture.data.backup

import com.nanzhufeng.expensecapture.domain.model.SourceType
import com.nanzhufeng.expensecapture.domain.model.EventType

import com.nanzhufeng.expensecapture.data.db.*
import com.nanzhufeng.expensecapture.data.subscription.SubscriptionEditorDraft
import com.nanzhufeng.expensecapture.data.subscription.SubscriptionEditorDraftStore
import com.nanzhufeng.expensecapture.data.evidence.EvidenceGenerationStore
import com.nanzhufeng.expensecapture.data.maintenance.AppTemporaryFileStore
import com.nanzhufeng.expensecapture.domain.model.L1Category
import java.io.File
import java.lang.reflect.Proxy
import kotlin.io.path.createTempDirectory
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomFullBackupRestoreStoreTest {
    @Test fun learningRuleSourceNamespacesAndOverlappingIdsSurviveRestore() = runTest {
        val cases = listOf("correction-event:1" to "correction-event:901",
            "legacy-correction:1" to "legacy-correction:601", "either-correction:1:1" to "either-correction:601:901")
        for ((source, expected) in cases) {
            val recording = RecordingBundle()
            val input = snapshot().copy(
                ledgerLearningCorrections = listOf(BackupLedgerLearningCorrection("legacy-correction:1", "e", "screenshot:1", "FOOD", "", "SHOPPING", "咖啡", "m", "m", "拿铁", "CATEGORY", "PENDING", 1)),
                personalCategoryRules = listOf(BackupPersonalCategoryRule("personal-rule:1", "m", "咖啡", "SHOPPING", "咖啡", "用户修正", listOf(source), true, "ACTIVE", 1, 0, 0, "", version = 1, createdAt = 1, updatedAt = 1)),
                correctionLearningEvents = listOf(BackupCorrectionLearningEvent("correction-event:1", "e", 1, "MANUAL", "FOOD", "", "SHOPPING", "咖啡", "AI_PERSONAL_RULE", "personal-rule:1", "m", "咖啡", "screenshot:1", "PRESENT", true, true, false, "ANALYZED", createdAt = 1, updatedAt = 1))
            )
            restoreStore(recording).replace(input, RestoreEvidenceGeneration("namespaced-learning"))
            assertEquals(expected, recording.restoredRuleSourceIds)
            assertEquals(701L, recording.restoredLearningEventRuleId)
        }
    }
    @Test fun `retired names merge exactly and custom names remain intact`() {
        val base = snapshot()
        val input = base.copy(expenses = listOf("饮料", "饮料咖啡", "早餐", "正餐", "零食水果", "外卖")
            .map { base.expenses.single().copy(l2Category = it) })
        assertEquals(listOf("烟酒茶", "烟酒茶", "早中晚餐", "早中晚餐", "零食水果", "外卖"),
            input.withCurrentCategoryNames().expenses.map { it.l2Category })
        val custom = BackupManagedCategory("custom-drinks", 2, "l1:FOOD", "FOOD", "饮料", 0, true, false, 1, 1)
        val protected = input.copy(managedCategories = listOf(custom))
        assertEquals("饮料", protected.withCurrentCategoryNames().expenses.first().l2Category)
        assertEquals("烟酒茶", protected.withCurrentCategoryNames().expenses[1].l2Category)
    }

    @Test fun `backup compatibility must preserve all saved categories regardless of directory positions`() {
        val input = snapshot().copy(expenses = listOf("早中晚餐", "烟酒茶", "零食水果", "外卖", "公司午餐")
            .map { snapshot().expenses.single().copy(l2Category = it) })
        assertEquals(input, input.withCurrentCategoryNames())
    }

    @Test
    fun `old backup only normalizes retired takeaway without deriving categories from directory slots`() = runTest {
        val recording = RecordingBundle()
        val root = BackupManagedCategory("l1:FOOD", 1, "", "FOOD", "饮食消费", 0, true, true, 1, 1)
        val leaf = BackupManagedCategory("l2:FOOD:default:4", 2, "l1:FOOD", "FOOD", "配送餐食", 0, true, true, 1, 1)
        val input = snapshot().copy(
            expenses = snapshot().expenses.map { it.copy(l2Category = "外卖聚餐") },
            subscriptionPlans = snapshot().subscriptionPlans.map { it.copy(l1Category = "FOOD", l2Category = "外卖聚餐") },
            managedCategories = listOf(root, leaf)
        )
        restoreStore(recording).replace(input, RestoreEvidenceGeneration("category-upgrade"))
        val expense = recording.expenseDao.listAll().single()
        assertEquals("外卖", expense.l2Category)
        assertEquals(1.0, expense.amount, 0.0)
        assertEquals("外卖", recording.subscriptionDao.allPlans().single().l2Category)
    }

    @Test
    fun `restore preserves deleted expense learning without attaching it to a live row`() = runTest {
        val recording = RecordingBundle()
        val input = snapshot().copy(
            correctionLearningEvents = listOf(BackupCorrectionLearningEvent(
                "correction-event:92", "expense:101", 1, "MANUAL", "FOOD", "", "SHOPPING", "日用品",
                "MANUAL", normalizedMerchant = "shop", safeProductSemantic = "纸巾", evidenceState = "MISSING",
                consentAtCreation = true, localApplied = true, excludedFromAi = false, status = "QUEUED",
                createdAt = 1, updatedAt = 2, expenseDeleted = true)),
            personalCategoryMemories = listOf(BackupPersonalCategoryMemory(
                "personal-memory:12", "correction-event:92", "expense:101", "shop", "纸巾", "SHOPPING", "日用品",
                "MERCHANT_PRODUCT", true, false, 1, 2, expenseDeleted = true))
        )
        restoreStore(recording).replace(input, RestoreEvidenceGeneration("history"))
        assertTrue(recording.restoredLearningEventExpenseId!! < 0L)
        assertEquals(recording.restoredLearningEventExpenseId, recording.restoredMemoryExpenseId)
        assertEquals(101L, recording.notificationExpenseId)
        assertEquals(901L, recording.restoredMemoryEventId)
    }

    @Test
    fun `replace executes nine table clear insert and local id remap inside one transaction`() = runTest {
        val recording = RecordingBundle()
        val store = restoreStore(recording)

        store.replace(snapshot(), RestoreEvidenceGeneration("restore-test"))

        assertEquals(1, recording.transactions)
        assertTrue(recording.calls.containsAll(listOf(
            "notification.deleteAll", "screenshot.deleteAll", "occurrence.deleteAll", "plan.deleteAll",
            "expense.deleteAll", "asset.deleteAll", "learning.deleteProfiles", "learning.deleteWeights", "category.deleteAll",
            "expense.insert", "asset.insert", "notification.insert", "screenshot.insert", "plan.insert", "occurrence.insert",
            "review.deleteAll", "review.insert", "profile.insert", "weight.insert", "category.insert"
        )))
        assertEquals(101L, recording.notificationExpenseId)
        assertEquals(101L, recording.screenshotExpenseId)
        assertEquals("screenshot:1", recording.reviewTaskKey)
        assertEquals(1L, recording.reviewSourceEvidenceId)
        assertEquals(null, recording.screenshotMediaStoreId)
        assertEquals("", recording.screenshotContentUri)
        assertEquals(201L, recording.occurrencePlanId)
        assertEquals(101L, recording.occurrenceExpenseId)
        assertEquals("", recording.restoredExpenseUserRemark)
    }

    @Test
    fun `verification rejects count and foreign key drift after commit`() = runTest {
        val recording = RecordingBundle().apply { omitExpensesFromReadback = true }
        val store = restoreStore(recording)
        val snapshot = snapshot()

        store.replace(snapshot, RestoreEvidenceGeneration("restore-test"))
        assertTrue(store.commitSettings(snapshot))

        val verification = store.verifyRestored(snapshot, RestoreMode.REPLACE, RestoreEvidenceGeneration("restore-test"))

        assertTrue(verification is RestoreVerification.Failed)
        val problems = (verification as RestoreVerification.Failed).problems.joinToString()
        assertTrue(problems.contains("expenses 数量不一致"))
        assertTrue(problems.contains("引用不存在的流水") || problems.contains("关联不完整"))
    }

    @Test
    fun `replace rebuilds learning references against restored local ids`() = runTest {
        val recording = RecordingBundle()
        val snapshot = snapshot().copy(
            ledgerLearningCorrections = listOf(BackupLedgerLearningCorrection("legacy-correction:1", "e", "screenshot:1", "FOOD", "", "SHOPPING", "咖啡", "m", "m", "拿铁", "CATEGORY", "PENDING", 1)),
            personalCategoryRules = listOf(BackupPersonalCategoryRule("personal-rule:1", "m", "拿铁,咖啡", "SHOPPING", "咖啡", "用户修正", listOf("legacy-correction:1"), true, "ACTIVE", 1, 0, 0, "", null, null, 1, 1, 1)),
            learningJobs = listOf(BackupLearningJob("learning-job:1", "event:1", "QUEUED", attempt = 0, createdAt = 1, updatedAt = 1)),
            correctionLearningEvents = listOf(BackupCorrectionLearningEvent("correction-event:1", "e", 1, "MANUAL", "FOOD", "", "SHOPPING", "咖啡", "AI_PERSONAL_RULE", "personal-rule:1", "m", "拿铁", "screenshot:1", "PRESENT", true, true, false, "QUEUED", jobId = "learning-job:1", createdAt = 1, updatedAt = 1, originalEventType = "EXPENSE", correctedEventType = "REFUND", originalSource = "IMAGE", correctedSource = "TAOBAO", originalCurrencyCode = "CNY", correctedCurrencyCode = "USD", originalRemark = "抽纸会员", correctedRemark = "")),
            personalCategoryMemories = listOf(BackupPersonalCategoryMemory("personal-memory:1", "correction-event:1", "e", "m", "拿铁", "SHOPPING", "咖啡", "MERCHANT_PRODUCT", true, false, 1, 1)),
            expenses = snapshot().expenses.map { it.copy(appliedRuleId = 1, appliedMemoryId = 1) }
        )

        restoreStore(recording).replace(snapshot, RestoreEvidenceGeneration("restore-learning"))

        assertEquals(101L, recording.restoredLearningEventExpenseId)
        assertEquals(701L, recording.restoredLearningEventRuleId)
        assertEquals(EventType.REFUND, recording.restoredEventType)
        assertEquals(SourceType.TAOBAO, recording.restoredFields?.correctedSource)
        assertEquals("USD", recording.restoredFields?.correctedCurrencyCode)
        assertEquals("", recording.restoredFields?.correctedRemark)
        assertEquals(801L, recording.restoredLearningEventJobId)
        assertEquals(901L, recording.restoredMemoryEventId)
        assertEquals(101L, recording.restoredMemoryExpenseId)
        assertEquals(701L, recording.restoredExpenseRuleId)
        assertEquals(1001L, recording.restoredExpenseMemoryId)
    }

    @Test
    fun `verification rejects an available asset that cannot be opened from active generation`() = runTest {
        val recording = RecordingBundle()
        val store = restoreStore(recording)
        val snapshot = snapshot().copy(
            assets = listOf(BackupEvidenceAsset("a", "a".repeat(64), "png", "image/png", 1, 1, 1, "BACKUP_RESTORE", "AVAILABLE", "", 1, 1))
        )

        store.replace(snapshot, RestoreEvidenceGeneration("restore-test"))
        assertTrue(store.commitSettings(snapshot))

        val verification = store.verifyRestored(snapshot, RestoreMode.REPLACE, RestoreEvidenceGeneration("restore-test"))

        assertTrue(verification is RestoreVerification.Failed)
        assertTrue((verification as RestoreVerification.Failed).problems.any { it.contains("AVAILABLE 资源不可读") })
    }

    private fun restoreStore(bundle: RoomRestoreDaoBundle) = RoomFullBackupRestoreStore(
        daoBundle = bundle,
        backupRepository = FullBackupRepository(
            roomSource = FullBackupRoomSnapshotSource { FullBackupRoomSnapshot() },
            settingsStore = object : AppSettingsSnapshotStore { override fun read() = AppSettingsSnapshot(false, emptySet()); override fun replace(snapshot: AppSettingsSnapshot) = true },
            draftStore = BackupDraftStore { emptyMap() }, evidenceFileResolver = EvidenceFileResolver { error("unused") },
            appVersion = { "test" }
        ),
        settingsStore = object : AppSettingsSnapshotStore { override fun read() = AppSettingsSnapshot(false, emptySet()); override fun replace(snapshot: AppSettingsSnapshot) = true },
        draftStore = object : SubscriptionEditorDraftStore {
            override fun load(planId: Long) = null
            override fun save(planId: Long, draft: SubscriptionEditorDraft) = Unit
            override fun clear(planId: Long) = Unit
            override fun replaceAll(drafts: Map<String, SubscriptionEditorDraft>) = true
        },
        generations = EvidenceGenerationStore(createTempDirectory("generation").toFile()),
        rollbackDirectory = createTempDirectory("rollback").toFile(),
        tempOperations = AppBackupTemporaryOperations(AppTemporaryFileStore(createTempDirectory("temporary").toFile())),
        pause = {}, resume = {}
    )

    private fun snapshot() = FullBackupSnapshot(
        appVersion = "t", createdAt = 1,
        expenses = listOf(
            BackupExpense("e", 1.0, 0.0, "", null, "m", "m", "", "FOOD", "", "CN", "CNY", "", "i", 1, "MANUAL", 1.0, false, "EXPENSE", true, "d", 1, 1)
                .copy(userRemark = "")
        ),
        notificationEvidence = listOf(BackupNotificationEvidence("n", "p", "a", "t", "x", "r", null, null, "MANUAL", "EXPENSE", 1, "e", null, 1.0, "", "", "", "IMPORTED", "")),
        screenshotEvidence = listOf(BackupScreenshotEvidence("screenshot:1", 1, 1, "", null, null, "e", "IMPORTED", "", null, "AUTO_SCREENSHOT")),
        captureReviews = listOf(BackupCaptureReview("screenshot:1", "SCREENSHOT", 1, "USER_REJECTED", "STATUS_UNCERTAIN", "状态待确认", "{}", "[]", null, 1, 2)),
        subscriptionPlans = listOf(BackupSubscriptionPlan("p", "pk", "p", "m", "m", 1.0, "MEMBERSHIP", "CN", "CNY", "", "", "", "MONTHLY", null, 1, 1, false, null, 1, 1)),
        subscriptionOccurrences = listOf(BackupSubscriptionOccurrence("o", "p", "pk", "2026-01", 1, "e", 1)),
        merchantProfiles = listOf(BackupMerchantProfile("m", "m", "FOOD", 1, 1, 1)),
        merchantCategoryWeights = listOf(BackupMerchantCategoryWeight("m", "FOOD", 1.0, 1)),
        managedCategories = listOf(BackupManagedCategory("k", 1, "", "FOOD", "x", 0, true, false, 1, 1)),
        assets = listOf(BackupEvidenceAsset("a", null, "", "", 0, 0, 0, "BACKUP_RESTORE", "ORIGINAL_MISSING", "missing", 1, 1)),
        settings = AppSettingsSnapshot(false, emptySet())
    )
}

private class RecordingBundle : RoomRestoreDaoBundle {
    var restoredRuleSourceIds: String? = null
    val calls = mutableListOf<String>(); var transactions = 0
    var notificationExpenseId: Long? = null; var screenshotExpenseId: Long? = null
    var reviewTaskKey: String? = null; var reviewSourceEvidenceId: Long? = null
    var screenshotMediaStoreId: Long? = -1; var screenshotContentUri = "x"
    var occurrencePlanId: Long? = null; var occurrenceExpenseId: Long? = null
    var restoredExpenseUserRemark: String? = null
    var restoredFields: CorrectionLearningEventEntity? = null
    var restoredEventType: EventType? = null
    var restoredLearningEventExpenseId: Long? = null; var restoredLearningEventRuleId: Long? = null; var restoredLearningEventJobId: Long? = null
    var restoredMemoryEventId: Long? = null; var restoredMemoryExpenseId: Long? = null
    var restoredExpenseRuleId: Long? = null; var restoredExpenseMemoryId: Long? = null
    var omitExpensesFromReadback = false
    private val expenses = mutableListOf<ExpenseEntity>(); private val notifications = mutableListOf<NotificationEvidenceEntity>(); private val screenshots = mutableListOf<ScreenshotEvidenceEntity>(); private val reviews = mutableListOf<com.nanzhufeng.expensecapture.data.db.CaptureReviewEntity>(); private val assets = mutableListOf<EvidenceAssetEntity>(); private val plans = mutableListOf<SubscriptionPlanEntity>(); private val occurrences = mutableListOf<SubscriptionOccurrenceEntity>(); private val profiles = mutableListOf<MerchantProfileEntity>(); private val weights = mutableListOf<MerchantCategoryWeightEntity>(); private val categories = mutableListOf<ManagedCategoryEntity>()
    override val expenseDao = proxy<ExpenseDao> { name, args -> when (name) { "deleteAll" -> { calls += "expense.deleteAll"; expenses.clear(); 1 }; "insert" -> { calls += "expense.insert"; val row = args!![0] as ExpenseEntity; restoredExpenseUserRemark = row.userRemark; expenses += row.copy(id = 101L); 101L }; "updateAppliedLearningReferences" -> { restoredExpenseRuleId = args!![1] as Long?; restoredExpenseMemoryId = args[2] as Long?; 1 }; "listAll" -> if (omitExpensesFromReadback) emptyList<ExpenseEntity>() else expenses.toList(); else -> unexpected(name) } }
    override val notificationEvidenceDao = proxy<NotificationEvidenceDao> { name, args -> when (name) { "deleteAll" -> { calls += "notification.deleteAll"; notifications.clear(); 1 }; "insert" -> { calls += "notification.insert"; val row = args!![0] as NotificationEvidenceEntity; notificationExpenseId = row.linkedExpenseId; notifications += row; 1L }; "listAll" -> notifications.toList(); else -> unexpected(name) } }
    override val screenshotEvidenceDao = proxy<ScreenshotEvidenceDao> { name, args -> when (name) { "deleteAll" -> { calls += "screenshot.deleteAll"; screenshots.clear(); 1 }; "insert" -> { calls += "screenshot.insert"; val row=args!![0] as ScreenshotEvidenceEntity; screenshotExpenseId=row.linkedExpenseId; screenshotMediaStoreId=row.mediaStoreId; screenshotContentUri=row.contentUri; screenshots += row; 1L }; "listAll" -> screenshots.toList(); else -> unexpected(name) } }
    override val evidenceAssetDao = proxy<EvidenceAssetDao> { name, args -> when (name) { "deleteAll" -> { calls += "asset.deleteAll"; assets.clear(); 1 }; "insertIgnore" -> { calls += "asset.insert"; assets += args!![0] as EvidenceAssetEntity; 1L }; "listAll" -> assets.toList(); else -> unexpected(name) } }
    override val subscriptionDao = proxy<SubscriptionDao> { name, args -> when (name) { "deleteAllOccurrences" -> { calls += "occurrence.deleteAll"; occurrences.clear(); 1 }; "deleteAllPlans" -> { calls += "plan.deleteAll"; plans.clear(); 1 }; "insertPlan" -> { calls += "plan.insert"; plans += (args!![0] as SubscriptionPlanEntity).copy(id = 201L); 201L }; "insertOccurrenceIgnore" -> { calls += "occurrence.insert"; val row=args!![0] as SubscriptionOccurrenceEntity; occurrencePlanId=row.planId; occurrenceExpenseId=row.expenseId; occurrences += row.copy(id = 301L); 1L }; "allPlans" -> plans.toList(); "allOccurrences" -> occurrences.toList(); else -> unexpected(name) } }
    override val merchantLearningDao = proxy<MerchantLearningDao> { name, args -> when (name) { "deleteProfiles" -> { calls += "learning.deleteProfiles"; profiles.clear(); 1 }; "deleteWeights" -> { calls += "learning.deleteWeights"; weights.clear(); 1 }; "upsertProfile" -> { calls += "profile.insert"; profiles += args!![0] as MerchantProfileEntity; Unit }; "upsertWeights" -> { calls += "weight.insert"; weights += (args!![0] as? List<*>)?.filterIsInstance<MerchantCategoryWeightEntity>().orEmpty(); Unit }; "listProfiles" -> profiles.toList(); "listWeights" -> weights.toList(); else -> unexpected(name) } }
    override val categoryDao = proxy<CategoryDao> { name, args -> when (name) { "deleteAll" -> { calls += "category.deleteAll"; categories.clear(); 1 }; "upsertAll" -> { calls += "category.insert"; categories += (args!![0] as? List<*>)?.filterIsInstance<ManagedCategoryEntity>().orEmpty(); Unit }; "listAll" -> categories.toList(); else -> unexpected(name) } }
    override val captureReviewDao = proxy<com.nanzhufeng.expensecapture.data.db.CaptureReviewDao> { name, args -> when (name) { "deleteAll" -> { calls += "review.deleteAll"; reviews.clear(); 1 }; "insertIgnore" -> { calls += "review.insert"; val row=args!![0] as com.nanzhufeng.expensecapture.data.db.CaptureReviewEntity; reviewTaskKey=row.taskKey; reviewSourceEvidenceId=row.sourceEvidenceId; reviews += row; 1L }; "listAll" -> reviews.toList(); else -> unexpected(name) } }
    override val correctionLearningDao = proxy<com.nanzhufeng.expensecapture.data.db.CorrectionLearningDao> { name, args -> when (name) { "deleteMemories", "deleteEvents", "deleteJobs" -> 0; "insertJob" -> 801L; "insertEvent" -> { val row=args!![0] as CorrectionLearningEventEntity; restoredLearningEventExpenseId=row.expenseId; restoredFields=row; restoredEventType=row.correctedEventType; restoredLearningEventRuleId=row.correctedRuleId; restoredLearningEventJobId=row.jobId; 901L }; "insertMemory" -> { val row=args!![0] as PersonalCategoryMemoryEntity; restoredMemoryEventId=row.eventId; restoredMemoryExpenseId=row.expenseId; 1001L }; "listAllEvents", "listAllMemories", "listAllJobs" -> emptyList<Any>(); else -> unexpected(name) } }
    override val ledgerLearningDao = proxy<com.nanzhufeng.expensecapture.data.db.LedgerLearningDao> { name, args -> when (name) { "deleteCorrections", "deleteRules" -> 0; "insertCorrection" -> 601L; "insertRule" -> { restoredRuleSourceIds=(args!![0] as PersonalCategoryRuleEntity).sourceCorrectionIds; 701L }; "listAllCorrections", "listAllRules" -> emptyList<Any>(); else -> unexpected(name) } }
    override suspend fun <T> runInTransaction(block: suspend () -> T): T { transactions++; return block() }
}

private inline fun <reified T> proxy(crossinline handler: (String, Array<Any?>?) -> Any?): T = Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, args -> handler(method.name, args) } as T
private fun unexpected(name: String): Nothing = error("unexpected DAO call: $name")
