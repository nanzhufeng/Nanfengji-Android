package com.nanzhufeng.expensecapture.data.backup

import com.nanzhufeng.expensecapture.data.db.EvidenceAssetEntity
import com.nanzhufeng.expensecapture.data.db.EvidenceAssetSource
import com.nanzhufeng.expensecapture.data.db.EvidenceAssetStatus
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.db.ManagedCategoryEntity
import com.nanzhufeng.expensecapture.data.db.MerchantCategoryWeightEntity
import com.nanzhufeng.expensecapture.data.db.MerchantProfileEntity
import com.nanzhufeng.expensecapture.data.db.NotificationEvidenceEntity
import com.nanzhufeng.expensecapture.data.db.RateSource
import com.nanzhufeng.expensecapture.data.db.RateStatus
import com.nanzhufeng.expensecapture.data.db.ScreenshotEvidenceEntity
import com.nanzhufeng.expensecapture.data.db.SubscriptionOccurrenceEntity
import com.nanzhufeng.expensecapture.data.db.SubscriptionPlanEntity
import com.nanzhufeng.expensecapture.data.subscription.SubscriptionEditorDraft
import com.nanzhufeng.expensecapture.data.notification.NotificationCaptureDecision
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureDecision
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import com.nanzhufeng.expensecapture.domain.subscription.SubscriptionCadence
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FullBackupRepositoryTest {
    @Test fun userBackupExcludesOriginalBytesWithoutReadingOrChangingSourceEvidence() = runTest {
        val original = kotlin.io.path.createTempFile("backup-excluded-original", ".png").toFile().apply {
            writeBytes(byteArrayOf(1, 2, 3, 4)); deleteOnExit()
        }
        val sha = original.sha256()
        val screenshot = ScreenshotEvidenceEntity(
            id = 61, mediaStoreId = 999, contentUri = "content://source", capturedAt = 14,
            observedAt = 15, rawText = "凭证文字", parsedAmount = 12.5, parsedMerchant = "M",
            linkedExpenseId = 41, decision = ScreenshotCaptureDecision.IMPORTED, decisionReason = "ok",
            assetId = "asset-stable", sourceKind = EvidenceAssetSource.ONE_SHOT_WINDOW
        )
        val room = FullBackupRoomSnapshot(expenses = listOf(expense(41)), screenshotEvidence = listOf(screenshot),
            assets = listOf(asset("asset-stable", sha, original.length())))
        var reads = 0
        val repository = repository(FakeSnapshotSource(room), file = { reads++; original })
        val snapshot = (repository.captureSnapshot(includeOriginalImages = false) as FullBackupCaptureResult.Ready).snapshot
        assertEquals(0, reads)
        assertFalse(snapshot.includesOriginalImages)
        assertTrue(snapshot.assets.isEmpty() && snapshot.originals.isEmpty() && snapshot.missingAssets.isEmpty())
        assertEquals("凭证文字", snapshot.screenshotEvidence.single().rawText)
        assertNull(snapshot.screenshotEvidence.single().assetId)
        assertEquals("asset-stable", room.screenshotEvidence.single().assetId)
        val output = java.io.ByteArrayOutputStream()
        val written = repository.export(output, null, includeOriginalImages = false) as FullBackupWriteResult.Success
        assertFalse(written.manifest.includesOriginalImages)
        assertEquals(0L, written.manifest.originalAssetCount)
        assertTrue(written.manifest.entries.none { it.path.startsWith("evidence/originals/") })
        val restored = FullBackupArchive.readFromBytes(output.toByteArray())
        assertFalse(restored.includesOriginalImages)
        assertEquals(snapshot.expenses, restored.expenses)
        assertEquals(snapshot.screenshotEvidence, restored.screenshotEvidence)
        val rollback = (repository.captureSnapshot() as FullBackupCaptureResult.Ready).snapshot
        assertTrue(rollback.includesOriginalImages)
        assertEquals(original, rollback.originals["asset-stable"])
        assertEquals(sha, original.sha256())
    }

    @Test fun durableRuleSourceMustReferenceCurrentEventAndSurviveArchive() = runTest {
        val event = com.nanzhufeng.expensecapture.data.db.CorrectionLearningEventEntity(
            id = 92, expenseId = 777, revision = 1, sourceType = SourceType.MANUAL,
            originalL1 = L1Category.FOOD, originalL2 = "", correctedL1 = L1Category.SHOPPING,
            correctedL2 = "日用品", decisionSource = "MANUAL", normalizedMerchant = "shop",
            safeProductSemantic = "纸巾", evidenceState = "MISSING", consentAtCreation = true,
            localApplied = true, status = "ANALYZED", createdAt = 1, updatedAt = 2
        )
        val rule = com.nanzhufeng.expensecapture.data.db.PersonalCategoryRuleEntity(
            id = 2, normalizedMerchant = "shop", requiredKeywords = "纸巾", l1Category = L1Category.SHOPPING,
            l2Category = "日用品", rationale = "保留来源", sourceCorrectionIds = "92", evidenceCount = 1,
            createdAt = 3, updatedAt = 3
        )
        val repository = repository(FullBackupRoomSnapshotSource { FullBackupRoomSnapshot(
            correctionLearningEvents = listOf(event), personalCategoryRules = listOf(rule)
        ) })
        val snapshot = (repository.captureSnapshot() as FullBackupCaptureResult.Ready).snapshot
        assertEquals(listOf("correction-event:92"), snapshot.personalCategoryRules.single().sourceCorrectionIds)
        val bytes = FullBackupArchive.writeToBytes(snapshot)
        val restored = FullBackupArchive.readFromBytes(bytes)
        assertEquals(snapshot.personalCategoryRules, restored.personalCategoryRules)
        assertEquals(snapshot.correctionLearningEvents, restored.correctionLearningEvents)
        val legacy = com.nanzhufeng.expensecapture.data.db.LedgerLearningCorrectionEntity(
            id = 92, expenseId = 777, evidenceId = -1, originalL1 = L1Category.FOOD, originalL2 = "",
            correctedL1 = L1Category.FOOD, correctedL2 = "外卖", normalizedMerchant = "shop",
            merchantSemantic = "shop", productSemantic = "纸巾", changedFields = "CATEGORY", createdAt = 1
        )
        val collision = repository(FullBackupRoomSnapshotSource { FullBackupRoomSnapshot(
            correctionLearningEvents = listOf(event), ledgerLearningCorrections = listOf(legacy), personalCategoryRules = listOf(rule)
        ) })
        val ambiguous = (collision.captureSnapshot() as FullBackupCaptureResult.Ready).snapshot
        assertEquals(listOf("either-correction:92:92"), ambiguous.personalCategoryRules.single().sourceCorrectionIds)
        val roundTrip = FullBackupArchive.readFromBytes(FullBackupArchive.writeToBytes(ambiguous))
        assertEquals(ambiguous.personalCategoryRules, roundTrip.personalCategoryRules)
        assertEquals(ambiguous.ledgerLearningCorrections, roundTrip.ledgerLearningCorrections)
        assertEquals(ambiguous.correctionLearningEvents, roundTrip.correctionLearningEvents)
    }

    @Test
    fun `deleted expense does not discard learning history or block cloud and archive`() = runTest {
        val event = com.nanzhufeng.expensecapture.data.db.CorrectionLearningEventEntity(
            id = 92, expenseId = 777, revision = 1, sourceType = SourceType.MANUAL,
            originalL1 = L1Category.FOOD, originalL2 = "", correctedL1 = L1Category.SHOPPING,
            correctedL2 = "日用品", decisionSource = "MANUAL", normalizedMerchant = "shop",
            safeProductSemantic = "纸巾", evidenceState = "MISSING", consentAtCreation = true,
            localApplied = true, status = "QUEUED", createdAt = 1, updatedAt = 2,
            originalEventType = EventType.EXPENSE, correctedEventType = EventType.REFUND,
            originalSource = SourceType.IMAGE, correctedSource = SourceType.TAOBAO,
            originalCurrencyCode = "CNY", correctedCurrencyCode = "USD",
            originalRemark = "抽纸会员", correctedRemark = ""
        )
        val memory = com.nanzhufeng.expensecapture.data.db.PersonalCategoryMemoryEntity(
            id = 12, eventId = 92, expenseId = 777, normalizedMerchant = "shop",
            productFingerprint = "纸巾", l1Category = L1Category.SHOPPING, l2Category = "日用品",
            specificity = "MERCHANT_PRODUCT", createdAt = 1, updatedAt = 2
        )
        val source = FullBackupRoomSnapshot(correctionLearningEvents = listOf(event), personalCategoryMemories = listOf(memory))
        val repo = repository(FakeSnapshotSource(source))
        val result = repo.captureSnapshot()
        assertTrue("$result", result is FullBackupCaptureResult.Ready)
        val snapshot = (result as FullBackupCaptureResult.Ready).snapshot
        assertEquals(1, snapshot.correctionLearningEvents.size)
        assertEquals("REFUND", snapshot.correctionLearningEvents.single().correctedEventType)
        assertEquals("TAOBAO", snapshot.correctionLearningEvents.single().correctedSource)
        assertEquals("USD", snapshot.correctionLearningEvents.single().correctedCurrencyCode)
        assertEquals("", snapshot.correctionLearningEvents.single().correctedRemark)
        assertEquals(1, snapshot.personalCategoryMemories.size)
        assertTrue(snapshot.expenses.isEmpty())
        val cloud = com.nanzhufeng.expensecapture.data.cloud.NanfengCloudSnapshotCodec
        val decoded = cloud.decode(cloud.encode(snapshot).payload)
        assertEquals(snapshot.correctionLearningEvents, decoded.correctionLearningEvents)
        val output = ByteArrayOutputStream()
        assertTrue(repo.export(output, null) is FullBackupWriteResult.Success)
        val restored = FullBackupArchive.readFromBytes(output.toByteArray())
        assertEquals(snapshot.correctionLearningEvents, restored.correctionLearningEvents)
        assertEquals(snapshot.personalCategoryMemories, restored.personalCategoryMemories)
    }

    @Test
    fun `room data source reads all nine tables inside one transaction callback`() = runTest {
        var transactionCount = 0
        var insideTransaction = false
        val calls = mutableListOf<String>()
        fun <T> read(name: String, value: T): T {
            assertTrue("$name must run inside transaction", insideTransaction)
            calls += name
            return value
        }
        val source = RoomFullBackupDataSource(
            transactionRunner = object : FullBackupTransactionRunner {
                override suspend fun <T> run(block: suspend () -> T): T {
                    transactionCount++
                    insideTransaction = true
                    return try { block() } finally { insideTransaction = false }
                }
            },
            readers = FullBackupRoomReaders(
                expenses = { read("expenses", emptyList()) },
                notificationEvidence = { read("notification", emptyList()) },
                screenshotEvidence = { read("screenshot", emptyList()) },
                subscriptionPlans = { read("plans", emptyList()) },
                subscriptionOccurrences = { read("occurrences", emptyList()) },
                merchantProfiles = { read("profiles", emptyList()) },
                merchantCategoryWeights = { read("weights", emptyList()) },
                managedCategories = { read("categories", emptyList()) },
                assets = { read("assets", emptyList()) }
            )
        )

        source.capture()

        assertEquals(1, transactionCount)
        assertEquals(
            listOf("expenses", "notification", "screenshot", "plans", "occurrences", "profiles", "weights", "categories", "assets"),
            calls
        )
    }

    @Test
    fun `room data source fails whole snapshot when any table read throws`() = runTest {
        var laterRead = false
        val source = RoomFullBackupDataSource(
            transactionRunner = object : FullBackupTransactionRunner {
                override suspend fun <T> run(block: suspend () -> T): T = block()
            },
            readers = FullBackupRoomReaders(
                expenses = { emptyList() }, notificationEvidence = { error("db broken") },
                screenshotEvidence = { laterRead = true; emptyList() }, subscriptionPlans = { emptyList() },
                subscriptionOccurrences = { emptyList() }, merchantProfiles = { emptyList() },
                merchantCategoryWeights = { emptyList() }, managedCategories = { emptyList() }, assets = { emptyList() }
            )
        )

        val failure = runCatching { source.capture() }.exceptionOrNull()

        assertTrue(failure?.message?.contains("db broken") == true)
        assertFalse(laterRead)
    }

    @Test
    fun `capture maps local ids and stable keys without leaking room ids`() = runTest {
        val original = kotlin.io.path.createTempFile("backup-original", ".png").toFile().apply {
            writeBytes(byteArrayOf(1, 2, 3, 4))
            deleteOnExit()
        }
        val sha = original.sha256()
        val expense = expense(id = 41)
        val plan = plan(id = 72)
        val notification = NotificationEvidenceEntity(
            id = 51, packageName = "pkg", appName = "App", title = "title", text = "text", rawText = "raw-n",
            parsedAmount = 12.5, parsedMerchant = "M", detectedSourceType = SourceType.WECHAT_PAY,
            eventType = EventType.EXPENSE, timestamp = 13, linkedExpenseId = 41, dedupGroupId = "nd",
            confidence = .8, notificationKey = "nk", channelId = "ci", channelName = "cn",
            decision = NotificationCaptureDecision.IMPORTED, decisionReason = "ok"
        )
        val screenshot = ScreenshotEvidenceEntity(
            id = 61, mediaStoreId = 999, contentUri = "content://must-not-migrate", capturedAt = 14,
            observedAt = 15, rawText = "raw-s", parsedAmount = 12.5, parsedMerchant = "M",
            linkedExpenseId = 41, decision = ScreenshotCaptureDecision.IMPORTED, decisionReason = "ok",
            assetId = "asset-stable", sourceKind = EvidenceAssetSource.AUTO_SCREENSHOT
        )
        val profile = MerchantProfileEntity("m", "M", L1Category.FOOD, 16, 3, 2)
        val weight = MerchantCategoryWeightEntity("m", L1Category.FOOD, 2.5, 17)
        val category = ManagedCategoryEntity("l1:FOOD", 1, "", L1Category.FOOD, "餐饮", 0, true, true, 18, 19)
        val source = FakeSnapshotSource(
            FullBackupRoomSnapshot(
                expenses = listOf(expense),
                notificationEvidence = listOf(notification),
                screenshotEvidence = listOf(screenshot),
                subscriptionPlans = listOf(plan),
                subscriptionOccurrences = listOf(
                    SubscriptionOccurrenceEntity(id = 91, planId = 72, periodKey = "2026-07", scheduledAt = 20, expenseId = 41, createdAt = 21)
                ),
                merchantProfiles = listOf(profile), merchantCategoryWeights = listOf(weight),
                managedCategories = listOf(category), assets = listOf(asset("asset-stable", sha, original.length()))
            )
        )
        val draft = draft()
        val repository = repository(source, mapOf("plan-72" to draft), file = { original })

        val result = repository.captureSnapshot()

        assertTrue(result is FullBackupCaptureResult.Ready)
        val snapshot = (result as FullBackupCaptureResult.Ready).snapshot
        assertEquals("最终备注", snapshot.expenses.single().userRemark)
        assertEquals(
            BackupExpense("expense:41", 12.5, 0.0, "", null, "M", "m", "raw", "FOOD", "", "CN",
                "CNY", "", "", 10, "MANUAL", 1.0, false, "EXPENSE", true, "dedup", 11, 12, "最终备注",
                1.0, 0, "CNY_SELF", "RESOLVED"),
            snapshot.expenses.single()
        )
        assertEquals(
            BackupNotificationEvidence("notification:51", "pkg", "App", "title", "text", "raw-n", 12.5, "M",
                "WECHAT_PAY", "EXPENSE", 13, "expense:41", "nd", .8, "nk", "ci", "cn", "IMPORTED", "ok"),
            snapshot.notificationEvidence.single()
        )
        assertEquals(
            BackupScreenshotEvidence("screenshot:61", 14, 15, "raw-s", 12.5, "M", "expense:41",
                "IMPORTED", "ok", "asset-stable", "AUTO_SCREENSHOT"),
            snapshot.screenshotEvidence.single()
        )
        assertEquals(
            BackupSubscriptionPlan("plan:72", "stable-plan", "Plan", "M", "m", 6.0, "MEMBERSHIP", "CN",
                "CNY", "", "其他会员", "", "MONTHLY", null, 1, 1, false, null, 2, 3),
            snapshot.subscriptionPlans.single()
        )
        assertEquals(BackupSubscriptionOccurrence("occurrence:91", "plan:72", "stable-plan", "2026-07", 20,
            "expense:41", 21), snapshot.subscriptionOccurrences.single())
        assertEquals(BackupMerchantProfile("m", "M", "FOOD", 16, 3, 2), snapshot.merchantProfiles.single())
        assertEquals(BackupMerchantCategoryWeight("m", "FOOD", 2.5, 17), snapshot.merchantCategoryWeights.single())
        assertEquals(BackupManagedCategory("l1:FOOD", 1, "", "FOOD", "餐饮", 0, true, true, 18, 19),
            snapshot.managedCategories.single())
        assertEquals(BackupEvidenceAsset("asset-stable", sha, "image/png", "png", 4, 1, 1,
            "AUTO_SCREENSHOT", "AVAILABLE", "", 1, 2), snapshot.assets.single())
        assertEquals("plan:72", snapshot.subscriptionDrafts.single().targetPlanId)
        assertEquals("stable-plan", snapshot.subscriptionDrafts.single().targetPlanKey)
        assertEquals(original, snapshot.originals["asset-stable"])
        assertFalse(snapshot.toString().contains("watermark"))
        assertFalse(snapshot.toString().contains("seen_ids"))
    }

    @Test
    fun `capture rejects dangling occurrence instead of dropping it`() = runTest {
        val source = FakeSnapshotSource(
            FullBackupRoomSnapshot(
                subscriptionOccurrences = listOf(
                    SubscriptionOccurrenceEntity(id = 1, planId = 999, periodKey = "2026-07", scheduledAt = 1, expenseId = 888)
                )
            )
        )

        val result = repository(source).captureSnapshot()

        assertTrue(result is FullBackupCaptureResult.Rejected)
        assertTrue((result as FullBackupCaptureResult.Rejected).reason.contains("悬空"))
    }

    @Test
    fun `capture preserves dangling screenshot evidence as reviewable evidence`() = runTest {
        val danglingScreenshot = ScreenshotEvidenceEntity(
            id = 8, mediaStoreId = 1000152707L, contentUri = "content://legacy-screenshot",
            capturedAt = 10, observedAt = 11, rawText = "payment evidence", parsedAmount = 175.0,
            parsedMerchant = "merchant", linkedExpenseId = 13185L,
            decision = ScreenshotCaptureDecision.IMPORTED, decisionReason = "captured"
        )

        val result = repository(
            FakeSnapshotSource(FullBackupRoomSnapshot(screenshotEvidence = listOf(danglingScreenshot)))
        ).captureSnapshot()

        assertTrue(result is FullBackupCaptureResult.Ready)
        val snapshot = (result as FullBackupCaptureResult.Ready).snapshot
        val preserved = snapshot.screenshotEvidence.single()
        assertNull(preserved.linkedExpenseId)
        assertEquals(ScreenshotCaptureDecision.REQUIRES_REVIEW.name, preserved.decision)
        assertTrue(preserved.decisionReason.contains("关联流水已删除"))
    }

    @Test
    fun `non available asset has exactly one diagnostic and no fake original`() = runTest {
        val missing = EvidenceAssetEntity(
            assetId = "missing", sha256 = null, relativePath = "", mimeType = "", extension = "",
            byteSize = 0, width = 0, height = 0, source = EvidenceAssetSource.AUTO_SCREENSHOT,
            status = EvidenceAssetStatus.ORIGINAL_MISSING, statusReason = "历史记录无原图", createdAt = 1, updatedAt = 2
        )

        val result = repository(FakeSnapshotSource(FullBackupRoomSnapshot(assets = listOf(missing)))).captureSnapshot()

        val snapshot = (result as FullBackupCaptureResult.Ready).snapshot
        assertEquals(1, snapshot.missingAssets.size)
        assertEquals("missing", snapshot.missingAssets.single().assetId)
        assertTrue(snapshot.originals.isEmpty())
    }

    @Test
    fun `real archive export supports plain and encrypted and fails if original disappears`() = runTest {
        val original = kotlin.io.path.createTempFile("backup-race", ".png").toFile().apply { writeBytes(byteArrayOf(9, 8, 7)) }
        val sha = original.sha256()
        val repository = repository(
            FakeSnapshotSource(FullBackupRoomSnapshot(assets = listOf(asset("asset-race", sha, original.length())))),
            file = { original }
        )

        assertTrue(repository.export(ByteArrayOutputStream(), null) is FullBackupWriteResult.Success)
        assertTrue(repository.export(ByteArrayOutputStream(), "secret".toCharArray()) is FullBackupWriteResult.Success)
        original.delete()
        val raced = repository.export(ByteArrayOutputStream(), null)
        assertTrue(raced is FullBackupWriteResult.Rejected)
        assertTrue((raced as FullBackupWriteResult.Rejected).reason.contains("原图") || raced.reason.contains("资源"))
    }

    @Test
    fun `export rejects when original is deleted after capture before archive opens it`() = runTest {
        val original = kotlin.io.path.createTempFile("backup-delete-race", ".png").toFile().apply {
            writeBytes(byteArrayOf(1, 3, 5))
        }
        val sha = original.sha256()
        val writer = FullBackupArchiveWriter { snapshot, output, password ->
            original.delete()
            FullBackupArchive.write(snapshot, output, password)
        }
        val repository = repository(
            FakeSnapshotSource(FullBackupRoomSnapshot(assets = listOf(asset("asset-delete", sha, original.length())))),
            file = { original }, archiveWriter = writer
        )

        val result = repository.export(ByteArrayOutputStream(), null)

        assertTrue(result is FullBackupWriteResult.Rejected)
    }

    @Test
    fun `export rejects when original is tampered after capture before archive opens it`() = runTest {
        val original = kotlin.io.path.createTempFile("backup-tamper-race", ".png").toFile().apply {
            writeBytes(byteArrayOf(2, 4, 6))
        }
        val sha = original.sha256()
        val writer = FullBackupArchiveWriter { snapshot, output, password ->
            original.writeBytes(byteArrayOf(9, 9, 9))
            FullBackupArchive.write(snapshot, output, password)
        }
        val repository = repository(
            FakeSnapshotSource(FullBackupRoomSnapshot(assets = listOf(asset("asset-tamper", sha, original.length())))),
            file = { original }, archiveWriter = writer
        )

        val result = repository.export(ByteArrayOutputStream(), null)

        assertTrue(result is FullBackupWriteResult.Rejected)
    }

    private fun repository(
        source: FullBackupRoomSnapshotSource,
        drafts: Map<String, SubscriptionEditorDraft> = emptyMap(),
        file: (EvidenceAssetEntity) -> File = { error("unexpected") },
        archiveWriter: FullBackupArchiveWriter = FullBackupArchiveWriter { snapshot, output, password ->
            FullBackupArchive.write(snapshot, output, password)
        }
    ) = FullBackupRepository(
        roomSource = source,
        settingsStore = object : AppSettingsSnapshotStore {
            override fun read() = AppSettingsSnapshot(true, setOf("wechat"))
            override fun replace(snapshot: AppSettingsSnapshot) = true
        },
        draftStore = object : BackupDraftStore {
            override fun listAll() = drafts
        },
        evidenceFileResolver = EvidenceFileResolver(file),
        appVersion = { "test" },
        now = { 100L },
        archiveWriter = archiveWriter
    )

    private class FakeSnapshotSource(private val snapshot: FullBackupRoomSnapshot) : FullBackupRoomSnapshotSource {
        override suspend fun capture() = snapshot
    }

    private fun expense(id: Long) = ExpenseEntity(
        id = id, amount = 12.5, merchant = "M", normalizedMerchant = "m", rawText = "raw",
        userRemark = "最终备注",
        l1Category = L1Category.FOOD, region = Region.CN, timestamp = 10, source = SourceType.MANUAL,
        confidence = 1.0, eventType = EventType.EXPENSE, includedInSpending = true, dedupGroupId = "dedup",
        createdAt = 11, updatedAt = 12,
        cnyRate = 1.0, rateReferenceEpochDay = 0,
        rateSource = RateSource.CNY_SELF, rateStatus = RateStatus.RESOLVED
    )

    private fun plan(id: Long) = SubscriptionPlanEntity(
        id = id, planKey = "stable-plan", displayName = "Plan", merchant = "M", normalizedMerchant = "m",
        amount = 6.0, region = Region.CN, currencyCode = "CNY", accountName = "", l2Category = "其他会员",
        note = "", cadence = SubscriptionCadence.MONTHLY, billingMonth = null, billingDay = 1,
        effectiveStartEpochDay = 1, createdAt = 2, updatedAt = 3
    )

    private fun draft() = SubscriptionEditorDraft(
        merchant = "draft", amountText = "3", l1Category = L1Category.MEMBERSHIP, currencyCode = "CNY",
        l2Category = "其他会员", note = "", cadence = SubscriptionCadence.MONTHLY,
        billingMonthText = "", billingDayText = "1", startDateEpochDay = 1
    )

    private fun asset(id: String, sha: String, size: Long) = EvidenceAssetEntity(
        assetId = id, sha256 = sha, relativePath = "originals/$sha.png", mimeType = "image/png", extension = "png",
        byteSize = size, width = 1, height = 1, source = EvidenceAssetSource.AUTO_SCREENSHOT,
        status = EvidenceAssetStatus.AVAILABLE, createdAt = 1, updatedAt = 2
    )

    private fun File.sha256(): String = MessageDigest.getInstance("SHA-256").digest(readBytes()).joinToString("") { "%02x".format(it) }
}
