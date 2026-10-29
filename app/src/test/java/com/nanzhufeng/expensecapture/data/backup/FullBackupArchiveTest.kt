package com.nanzhufeng.expensecapture.data.backup

import java.io.File
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FullBackupArchiveTest {
    @Test fun oneShotWindowEvidenceAndOriginalSurviveFullBackupRoundTrip() = runTest {
        val base = FullBackupFixtures.complete(imageFile("one-shot-window"))
        val snapshot = base.copy(
            expenses = base.expenses.map { it.copy(source = "ONE_SHOT_CAPTURE") },
            screenshotEvidence = base.screenshotEvidence.map { it.copy(sourceKind = "ONE_SHOT_WINDOW") },
            assets = base.assets.map { it.copy(source = "ONE_SHOT_WINDOW") }
        )
        val restored = FullBackupArchive.readFromBytes(FullBackupArchive.writeToBytes(snapshot))
        assertEquals(snapshot.expenses, restored.expenses)
        assertEquals(snapshot.screenshotEvidence, restored.screenshotEvidence)
        assertEquals(snapshot.assets.map { it.source }, restored.assets.map { it.source })
        assertTrue(restored.assets.all { it.source == "ONE_SHOT_WINDOW" })
        assertEquals(snapshot.originals.keys, restored.originalBytes.keys)
        snapshot.originals.forEach { (id, file) ->
            org.junit.Assert.assertArrayEquals(file.readBytes(), restored.originalBytes.getValue(id))
        }
    }

    @Test fun customPrimaryAndFinancialCategorySurviveArchiveRoundTrip() = runTest {
        val custom = com.nanzhufeng.expensecapture.domain.model.L1Category.custom("宠物生活")
        val parentKey = "l1:${custom.name}"
        val base = FullBackupFixtures.complete(imageFile("custom-category"))
        val snapshot = base.copy(
            expenses = base.expenses.map { it.copy(l1Category = custom.name, l2Category = "宠物医疗") },
            managedCategories = base.managedCategories + listOf(
                BackupManagedCategory(parentKey, 1, "", custom.name, "宠物开销", 20, true, false, 1, 1),
                BackupManagedCategory("l2:pet", 2, parentKey, custom.name, "宠物医疗", 0, true, false, 1, 1),
                BackupManagedCategory("l1:FINANCE", 1, "", "FINANCE", "金融保险", 12, true, true, 1, 1)
            )
        )
        val restored = FullBackupArchive.readFromBytes(FullBackupArchive.writeToBytes(snapshot))
        assertEquals(snapshot.expenses, restored.expenses)
        assertEquals(snapshot.managedCategories, restored.managedCategories)
    }

    @Test
    fun `v3 round trip preserves correction learning graph with stable archive references`() = runTest {
        val base = FullBackupFixtures.complete(imageFile("learning-graph"))
        val snapshot = base.copy(
            ledgerLearningCorrections = listOf(BackupLedgerLearningCorrection(
                "legacy-correction:1", "expense-1", "screenshot-1", "FOOD", "零食", "SHOPPING", "咖啡",
                "商店", "商店", "拿铁咖啡", "CATEGORY", "PENDING", 10
            )),
            personalCategoryRules = listOf(BackupPersonalCategoryRule(
                "personal-rule:1", "商店", "拿铁,咖啡", "SHOPPING", "咖啡", "用户修正",
                listOf("legacy-correction:1"), true, "ACTIVE", 1, 2, 0, "", null, null, 1, 10, 11
            )),
            learningJobs = listOf(BackupLearningJob(
                "learning-job:1", "correction-event:1:ledger-learning-v3", "QUEUED", attempt = 0,
                createdAt = 10, updatedAt = 11
            )),
            correctionLearningEvents = listOf(BackupCorrectionLearningEvent(
                "correction-event:1", "expense-1", 1, "IMAGE", "FOOD", "零食", "SHOPPING", "咖啡",
                "AI_PERSONAL_RULE", "personal-rule:1", "商店", "拿铁咖啡", "screenshot-1", "PRESENT",
                true, true, false, "QUEUED", jobId = "learning-job:1", createdAt = 10, updatedAt = 11
            )),
            personalCategoryMemories = listOf(BackupPersonalCategoryMemory(
                "personal-memory:1", "correction-event:1", "expense-1", "商店", "拿铁咖啡",
                "SHOPPING", "咖啡", "MERCHANT_PRODUCT", true, false, 10, 11
            ))
        )

        val bytes = FullBackupArchive.writeToBytes(snapshot)
        val restored = FullBackupArchive.readFromBytes(bytes)

        assertEquals(snapshot.correctionLearningEvents, restored.correctionLearningEvents)
        assertEquals(snapshot.personalCategoryMemories, restored.personalCategoryMemories)
        assertEquals(snapshot.learningJobs, restored.learningJobs)
        assertEquals(snapshot.personalCategoryRules, restored.personalCategoryRules)
        assertEquals(snapshot.ledgerLearningCorrections, restored.ledgerLearningCorrections)
        assertTrue(zipEntries(bytes).any { it.first == "data/correction-learning-events.jsonl" })
    }

    @Test
    fun `v2 round trip preserves every layer multiline OCR and explicitly blank remark`() = runTest {
        val original = File.createTempFile("full-backup-source", ".png").apply {
            writeBytes("small-image".toByteArray())
            deleteOnExit()
        }
        val base = FullBackupFixtures.complete(original)
        val snapshot = base.copy(
            expenses = base.expenses.map { it.copy(userRemark = "") }
        )

        val bytes = FullBackupArchive.writeToBytes(snapshot, password = null)
        val restored = FullBackupArchive.readFromBytes(bytes, password = null)

        assertEquals(snapshot.expenses, restored.expenses)
        assertTrue(restored.expenses.all { it.userRemark == "" })
        assertEquals(snapshot.notificationEvidence, restored.notificationEvidence)
        assertEquals(snapshot.expenses, restored.expenses)
        assertEquals(snapshot.screenshotEvidence, restored.screenshotEvidence)
        val screenshotJson = zipEntryText(bytes, "data/screenshot-evidence.jsonl")
        assertFalse(screenshotJson.contains("content://ignored-device-local"))
        assertFalse(screenshotJson.contains("contentUri"))
        assertFalse(screenshotJson.contains("sourceMediaStoreId"))
        assertFalse(screenshotJson.contains("42"))
        assertEquals(snapshot.subscriptionPlans, restored.subscriptionPlans)
        assertEquals(snapshot.subscriptionOccurrences, restored.subscriptionOccurrences)
        assertEquals(snapshot.merchantProfiles, restored.merchantProfiles)
        assertEquals(snapshot.merchantCategoryWeights, restored.merchantCategoryWeights)
        assertEquals(snapshot.managedCategories, restored.managedCategories)
        assertEquals(snapshot.assets, restored.assets)
        assertEquals(snapshot.settings, restored.settings)
        assertEquals(snapshot.subscriptionDrafts, restored.subscriptionDrafts)
        assertEquals(snapshot.missingAssets, restored.missingAssets)
        assertTrue(restored.originalBytes.getValue("asset-1").contentEquals(original.readBytes()))
    }

    @Test
    fun `v2 round trip preserves renamed and disabled built in category`() = runTest {
        val original = imageFile("managed-category-state")
        val base = FullBackupFixtures.complete(original)
        val renamedAndDisabled = BackupManagedCategory(
            key = "l2:FOOD:default:1",
            level = 2,
            parentKey = "l1:FOOD",
            l1Category = "FOOD",
            name = "日常用餐",
            sortOrder = 1,
            enabled = false,
            builtIn = true,
            createdAt = 2025,
            updatedAt = 2026
        )

        val restored = FullBackupArchive.readFromBytes(
            FullBackupArchive.writeToBytes(
                base.copy(managedCategories = base.managedCategories + renamedAndDisabled),
                password = null
            ),
            password = null
        )

        assertEquals(
            renamedAndDisabled,
            restored.managedCategories.single { it.key == renamedAndDisabled.key }
        )
    }

    @Test
    fun `v1 expense json without user remark decodes as legacy null`() {
        val current = FullBackupFixtures.complete(imageFile("legacy-remark"))
            .expenses.first()
            .copy(userRemark = "最终备注")
        val currentJson = Json.encodeToString(current)
        val legacyJson = currentJson.replace(Regex(",\\\"userRemark\\\":\\\"[^\\\"]*\\\""), "")

        val restored = Json.decodeFromString(BackupExpense.serializer(), legacyJson)

        assertNull(restored.userRemark)
    }

    @Test
    fun `multiple evidence rows share one canonical asset and one original entry`() = runTest {
        val original = imageFile("same-content")
        val base = FullBackupFixtures.complete(original)
        val snapshot = base.copy(
            screenshotEvidence = base.screenshotEvidence + base.screenshotEvidence.single().copy(
                id = "screenshot-2",
                linkedExpenseId = "expense-2"
            )
        )

        val entries = zipEntries(FullBackupArchive.writeToBytes(snapshot))
        val manifest = Json.decodeFromString(FullBackupManifest.serializer(), entries.single { it.first == "manifest.json" }.second.toString(Charsets.UTF_8))
        val originals = manifest.entries.filter { it.path.startsWith("evidence/originals/") }

        assertEquals(1, originals.size)
        assertEquals(original.length(), originals.single().size)
        assertEquals(snapshot.assets.single().sha256, originals.single().sha256)
    }

    @Test
    fun `rejects two asset ids that share one non null sha`() = runTest {
        val original = imageFile("duplicate-sha")
        val base = FullBackupFixtures.complete(original)
        val duplicate = base.assets.single().copy(assetId = "asset-2")
        val invalid = base.copy(
            assets = base.assets + duplicate,
            originals = base.originals + ("asset-2" to original)
        )

        assertWriteRejected(invalid)
    }

    @Test
    fun `draft plan target fields are both absent or both match one plan`() = runTest {
        val base = FullBackupFixtures.complete(imageFile("draft-target"))
        val draft = base.subscriptionDrafts.single()

        assertWriteRejected(base.copy(subscriptionDrafts = listOf(draft.copy(targetPlanId = "plan-1"))))
        assertWriteRejected(base.copy(subscriptionDrafts = listOf(draft.copy(targetPlanKey = "stable-plan-key"))))
        assertWriteRejected(base.copy(subscriptionDrafts = listOf(draft.copy(targetPlanId = "plan-1", targetPlanKey = "wrong"))))
        assertTrue(FullBackupArchive.write(
            base.copy(subscriptionDrafts = listOf(draft.copy(targetPlanId = "plan-1", targetPlanKey = "stable-plan-key"))),
            ByteArrayOutputStream()
        ) is FullBackupWriteResult.Success)
    }

    @Test
    fun `missing asset has diagnostics but no fake original`() = runTest {
        val original = imageFile("available")
        val base = FullBackupFixtures.complete(original)
        val missing = BackupEvidenceAsset("asset-missing", null, "", "", 0, 0, 0, "MANUAL_IMPORT", "ORIGINAL_MISSING", "源文件不存在", 100, 101)
        val snapshot = base.copy(
            assets = base.assets + missing,
            missingAssets = listOf(MissingAssetDiagnostic("asset-missing", "ORIGINAL_MISSING", "源文件不存在"))
        )

        val entries = zipEntries(FullBackupArchive.writeToBytes(snapshot)).map { it.first }

        assertEquals(1, entries.count { it.startsWith("evidence/originals/") })
        assertTrue("diagnostics/missing-assets.jsonl" in entries)
    }

    @Test
    fun `rejects traversal backslash duplicate and undeclared entries`() = runTest {
        val valid = FullBackupArchive.writeToBytes(FullBackupFixtures.complete(imageFile("valid")))

        assertRejected(zipOf("../escape" to byteArrayOf(), "manifest.json" to "{}".toByteArray()))
        assertRejected(zipOf("data\\escape" to byteArrayOf(), "manifest.json" to "{}".toByteArray()))
        assertRejected(duplicateNameZip())
        assertRejected(rewrite(valid) { it + ("extra.txt" to "x".toByteArray()) })
    }

    @Test
    fun `rejects declared missing tampered truncated unsupported and oversized archives`() = runTest {
        val valid = FullBackupArchive.writeToBytes(FullBackupFixtures.complete(imageFile("valid-2")))
        val entries = zipEntries(valid)
        val dataPath = "data/expenses.jsonl"

        assertRejected(zipOf(*entries.filterNot { it.first == dataPath }.toTypedArray()))
        assertRejected(zipOf(*entries.map { if (it.first == dataPath) it.first to (it.second + 1) else it }.toTypedArray()))
        assertRejected(valid.copyOf(valid.size / 2))
        assertRejected(rewriteManifest(valid) { it.copy(version = 99) })
        assertRejected(rewriteManifest(valid) { manifest ->
            manifest.copy(entries = manifest.entries.mapIndexed { index, digest ->
                if (index == 0) digest.copy(size = 2) else digest
            })
        }, ArchiveSafetyLimits(maxEntries = 100, maxEntryBytes = 1, maxTotalBytes = 1_024))
    }

    @Test
    fun `rejects dangling local ids and invalid stable enum names`() = runTest {
        val base = FullBackupFixtures.complete(imageFile("invalid-model"))

        val dangling = base.copy(
            screenshotEvidence = base.screenshotEvidence.map { it.copy(linkedExpenseId = "missing-expense") }
        )
        val invalidEnum = base.copy(
            expenses = base.expenses.map { it.copy(eventType = "PAYMENT") }
        )

        assertTrue(FullBackupArchive.write(dangling, ByteArrayOutputStream()) is FullBackupWriteResult.Rejected)
        assertTrue(FullBackupArchive.write(invalidEnum, ByteArrayOutputStream()) is FullBackupWriteResult.Rejected)
    }

    @Test
    fun `password protected v1 write is supported from task 6`() = runTest {
        val result = FullBackupArchive.write(
            FullBackupFixtures.complete(imageFile("plain-only")),
            ByteArrayOutputStream(),
            "password".toCharArray()
        )

        assertTrue(result is FullBackupWriteResult.Success)
    }

    @Test
    fun `rejects database uniqueness and relationship violations before restore`() = runTest {
        val base = FullBackupFixtures.complete(imageFile("constraints"))
        val plan = base.subscriptionPlans.single()
        val occurrence = base.subscriptionOccurrences.single()
        val profile = base.merchantProfiles.single()
        val weight = base.merchantCategoryWeights.single()
        val category = base.managedCategories.single()
        val invalid = listOf(
            base.copy(expenses = base.expenses + base.expenses.first()),
            base.copy(subscriptionPlans = base.subscriptionPlans + plan.copy(id = "plan-2")),
            base.copy(subscriptionOccurrences = base.subscriptionOccurrences + occurrence.copy(id = "occurrence-2")),
            base.copy(merchantProfiles = base.merchantProfiles + profile.copy(merchant = "重复")),
            base.copy(merchantCategoryWeights = base.merchantCategoryWeights + weight.copy(weight = 0.5)),
            base.copy(merchantCategoryWeights = listOf(weight.copy(normalizedMerchant = "orphan"))),
            base.copy(managedCategories = base.managedCategories + category.copy(name = "重复")),
            base.copy(subscriptionDrafts = base.subscriptionDrafts + base.subscriptionDrafts.single().copy(merchant = "重复")),
            base.copy(managedCategories = base.managedCategories + BackupManagedCategory("l2:FOOD:test", 2, "missing-parent", "FOOD", "测试", 0, true, false, 100, 101)),
            base.copy(managedCategories = base.managedCategories + BackupManagedCategory("l2:SHOPPING:test", 2, "l1:FOOD", "SHOPPING", "测试", 0, true, false, 100, 101)),
            base.copy(managedCategories = listOf(category.copy(parentKey = "not-empty")))
        )

        invalid.forEach { assertWriteRejected(it) }
    }

    @Test
    fun `rejects invalid ranges and dates but preserves finite historical negative amounts`() = runTest {
        val base = FullBackupFixtures.complete(imageFile("ranges"))
        val invalid = listOf(
            base.copy(expenses = base.expenses.mapIndexed { i, row -> if (i == 0) row.copy(confidence = 1.1) else row }),
            base.copy(notificationEvidence = base.notificationEvidence.map { it.copy(confidence = -0.1) }),
            base.copy(merchantProfiles = base.merchantProfiles.map { it.copy(totalCorrections = -1) }),
            base.copy(merchantCategoryWeights = base.merchantCategoryWeights.map { it.copy(weight = -0.1) }),
            base.copy(managedCategories = base.managedCategories.map { it.copy(createdAt = -1) }),
            base.copy(subscriptionOccurrences = base.subscriptionOccurrences.map { it.copy(periodKey = "") }),
            base.copy(subscriptionPlans = base.subscriptionPlans.map { it.copy(billingMonth = 13) })
        )
        invalid.forEach { assertWriteRejected(it) }

        val historical = base.copy(expenses = base.expenses.mapIndexed { i, row ->
            if (i == 0) row.copy(amount = -17.5, refundAmount = -1.0) else row
        })
        assertTrue(FullBackupArchive.write(historical, ByteArrayOutputStream()) is FullBackupWriteResult.Success)
    }

    @Test
    fun `non available assets require exactly one matching diagnostic`() = runTest {
        val base = FullBackupFixtures.complete(imageFile("diagnostics"))
        val missing = BackupEvidenceAsset("asset-missing", null, "", "", 0, 0, 0, "MANUAL_IMPORT", "ORIGINAL_MISSING", "lost", 100, 101)
        val withMissing = base.copy(assets = base.assets + missing)

        assertWriteRejected(withMissing)
        assertWriteRejected(withMissing.copy(missingAssets = listOf(
            MissingAssetDiagnostic("asset-missing", "USER_CLEARED", "wrong")
        )))
        assertWriteRejected(withMissing.copy(missingAssets = listOf(
            MissingAssetDiagnostic("asset-missing", "ORIGINAL_MISSING", "one"),
            MissingAssetDiagnostic("asset-missing", "ORIGINAL_MISSING", "two")
        )))
        assertWriteRejected(base.copy(missingAssets = listOf(
            MissingAssetDiagnostic("asset-1", "AVAILABLE", "not missing")
        )))

        val sha = "1".repeat(64)
        val cleared = missing.copy(assetId = "asset-cleared", sha256 = sha, extension = "png", status = "USER_CLEARED")
        val validCleared = base.copy(
            assets = base.assets + cleared,
            missingAssets = listOf(MissingAssetDiagnostic("asset-cleared", "USER_CLEARED", "cleared", sha))
        )
        assertTrue(FullBackupArchive.write(validCleared, ByteArrayOutputStream()) is FullBackupWriteResult.Success)
        assertWriteRejected(validCleared.copy(missingAssets = listOf(
            MissingAssetDiagnostic("asset-cleared", "USER_CLEARED", "wrong", "0".repeat(64))
        )))
    }

    @Test
    fun `staged backup close and helper cleanup temporary directories`() = runTest {
        val bytes = FullBackupArchive.writeToBytes(FullBackupFixtures.complete(imageFile("cleanup")))
        val ready = FullBackupArchive.inspect(ByteArrayInputStream(bytes)) as FullBackupInspection.Ready
        val stage = ready.staged.directory
        assertTrue(stage.exists())
        ready.staged.close()
        assertTrue(!stage.exists())

        val tempRoot = File(requireNotNull(System.getProperty("java.io.tmpdir")))
        val before = stageDirectories(tempRoot)
        val restored = FullBackupArchive.readFromBytes(bytes)
        assertTrue(restored.originalBytes.getValue("asset-1").isNotEmpty())
        assertEquals(before, stageDirectories(tempRoot))

        val beforeRejected = stageDirectories(tempRoot)
        assertRejected(byteArrayOf(1, 2, 3))
        assertEquals(beforeRejected, stageDirectories(tempRoot))
    }

    @Test
    fun `rejects absolute path wrong format entry and total limits`() = runTest {
        val valid = FullBackupArchive.writeToBytes(FullBackupFixtures.complete(imageFile("minor-limits")))
        assertRejected(zipOf("/absolute" to byteArrayOf(), "manifest.json" to "{}".toByteArray()))
        assertRejected(rewriteManifest(valid) { it.copy(format = "other-format") })
        assertRejected(rewriteManifest(valid) { manifest ->
            manifest.copy(counts = manifest.counts + ("expenses" to (manifest.counts.getValue("expenses") + 1)))
        })
        assertRejected(valid, ArchiveSafetyLimits(maxEntries = 2, maxEntryBytes = Long.MAX_VALUE, maxTotalBytes = Long.MAX_VALUE))
        assertRejected(valid, ArchiveSafetyLimits(maxEntries = 100, maxEntryBytes = Long.MAX_VALUE, maxTotalBytes = 1))
    }

    @Test
    fun `empty password rejection does not read input stream`() = runTest {
        val unreadable = object : InputStream() {
            override fun read(): Int = error("must not read")
        }
        val result = FullBackupArchive.inspect(unreadable, charArrayOf())
        assertEquals("备份密码不能为空", (result as FullBackupInspection.Rejected).reason)
    }

    @Test
    fun `rejects blank JSONL records instead of skipping them`() = runTest {
        val valid = FullBackupArchive.writeToBytes(FullBackupFixtures.complete(imageFile("blank-jsonl")))
        val original = zipEntries(valid).single { it.first == "data/expenses.jsonl" }.second
        val firstNewline = original.indexOf('\n'.code.toByte())
        val withBlank = original.copyOfRange(0, firstNewline + 1) + "\n".toByteArray() + original.copyOfRange(firstNewline + 1, original.size)

        assertRejected(replaceDeclaredEntry(valid, "data/expenses.jsonl", withBlank))
    }

    private suspend fun assertWriteRejected(snapshot: FullBackupSnapshot) {
        assertTrue(FullBackupArchive.write(snapshot, ByteArrayOutputStream()) is FullBackupWriteResult.Rejected)
    }

    private suspend fun assertRejected(bytes: ByteArray, limits: ArchiveSafetyLimits = ArchiveSafetyLimits()) {
        assertTrue(FullBackupArchive.inspect(ByteArrayInputStream(bytes), limits = limits) is FullBackupInspection.Rejected)
    }
}

private fun stageDirectories(root: File): Set<String> = root.listFiles().orEmpty()
    .filter { it.isDirectory && it.name.startsWith("nanfeng-full-backup-stage-") }
    .map { it.absolutePath }.toSet()

private val testJson = Json { encodeDefaults = true; explicitNulls = true }

private fun imageFile(content: String): File = File.createTempFile("full-backup-image", ".png").apply {
    writeBytes(content.toByteArray())
    deleteOnExit()
}

private fun zipEntries(bytes: ByteArray): List<Pair<String, ByteArray>> = buildList {
    ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
        while (true) {
            val entry = zip.nextEntry ?: break
            add(entry.name to zip.readBytes())
            zip.closeEntry()
        }
    }
}

private fun zipOf(vararg entries: Pair<String, ByteArray>): ByteArray = ByteArrayOutputStream().use { output ->
    ZipOutputStream(output).use { zip ->
        entries.forEach { (name, bytes) ->
            zip.putNextEntry(ZipEntry(name))
            zip.write(bytes)
            zip.closeEntry()
        }
    }
    output.toByteArray()
}

private fun duplicateNameZip(): ByteArray {
    val bytes = zipOf("dup-a" to byteArrayOf(1), "dup-b" to byteArrayOf(2))
    val from = "dup-b".toByteArray()
    val to = "dup-a".toByteArray()
    for (index in 0..bytes.size - from.size) {
        if (from.indices.all { bytes[index + it] == from[it] }) {
            to.copyInto(bytes, index)
        }
    }
    return bytes
}

private fun rewrite(bytes: ByteArray, transform: (List<Pair<String, ByteArray>>) -> List<Pair<String, ByteArray>>): ByteArray =
    zipOf(*transform(zipEntries(bytes)).toTypedArray())

private fun rewriteManifest(bytes: ByteArray, transform: (FullBackupManifest) -> FullBackupManifest): ByteArray =
    rewrite(bytes) { entries ->
        entries.map { entry ->
            if (entry.first != "manifest.json") entry else {
                val manifest = testJson.decodeFromString(FullBackupManifest.serializer(), entry.second.toString(Charsets.UTF_8))
                entry.first to testJson.encodeToString(transform(manifest)).toByteArray(Charsets.UTF_8)
            }
        }
    }

private fun replaceDeclaredEntry(bytes: ByteArray, path: String, replacement: ByteArray): ByteArray {
    val digest = MessageDigest.getInstance("SHA-256").digest(replacement).joinToString("") { "%02x".format(it) }
    return rewrite(bytes) { entries ->
        entries.map { entry ->
            when (entry.first) {
                path -> path to replacement
                "manifest.json" -> {
                    val manifest = testJson.decodeFromString(FullBackupManifest.serializer(), entry.second.toString(Charsets.UTF_8))
                    val updated = manifest.copy(entries = manifest.entries.map {
                        if (it.path == path) it.copy(size = replacement.size.toLong(), sha256 = digest) else it
                    })
                    entry.first to testJson.encodeToString(updated).toByteArray(Charsets.UTF_8)
                }
                else -> entry
            }
        }
    }
}

private object FullBackupFixtures {
    fun complete(original: File): FullBackupSnapshot {
        val sha = sha256(original)
        return FullBackupSnapshot(
            appVersion = "0.1.0",
            createdAt = 1_700_000_000_000,
            expenses = listOf(
                BackupExpense("expense-1", 17.5, 0.0, "", null, "商店", "商店", "商品待取件\n商品費用\n合計 ¥17.5", "FOOD", "零食", "CN", "CNY", "现金", "import-1", 100, "IMAGE", 0.8, false, "EXPENSE", true, "dedup-1", 101, 102),
                BackupExpense("expense-2", 1.25, 0.0, "", null, "Store", "store", "USD $1.25", "SHOPPING", "", "US", "USD", "", "import-2", 200, "MANUAL", 1.0, true, "EXPENSE", true, "dedup-2", 201, 202)
            ),
            notificationEvidence = listOf(
                BackupNotificationEvidence("notification-1", "pkg", "应用", "标题", "正文", "原文", 17.5, null, "WECHAT_PAY", "EXPENSE", 100, "expense-1", "dedup-1", 0.9, "key", "channel", "渠道", "IMPORTED", "")
            ),
            screenshotEvidence = listOf(
                BackupScreenshotEvidence("screenshot-1", 100, 101, "繁體\n简体", 17.5, "商店", "expense-1", "IMPORTED", "", "asset-1", "AUTO_SCREENSHOT")
            ),
            subscriptionPlans = listOf(
                BackupSubscriptionPlan("plan-1", "stable-plan-key", "会员", "商店", "商店", 17.5, "MEMBERSHIP", "CN", "CNY", "卡", "视频", "备注", "MONTHLY", null, 1, 20_000, false, null, 100, 101)
            ),
            subscriptionOccurrences = listOf(
                BackupSubscriptionOccurrence("occurrence-1", "plan-1", "stable-plan-key", "2026-07", 100, "expense-1", 101)
            ),
            merchantProfiles = listOf(BackupMerchantProfile("商店", "商店", "FOOD", 100, 2, 2)),
            merchantCategoryWeights = listOf(BackupMerchantCategoryWeight("商店", "FOOD", 2.0, 100)),
            managedCategories = listOf(BackupManagedCategory("l1:FOOD", 1, "", "FOOD", "餐饮", 0, true, true, 100, 101)),
            assets = listOf(BackupEvidenceAsset("asset-1", sha, "image/png", "png", original.length(), 10, 10, "AUTO_SCREENSHOT", "AVAILABLE", "", 100, 101)),
            settings = AppSettingsSnapshot(true, setOf("wechat", "alipay")),
            subscriptionDrafts = listOf(BackupSubscriptionDraft("new", "草稿商户", "18.00", "MEMBERSHIP", "CNY", "视频", "多行\n备注", "MONTHLY", "", "1", 20_000)),
            missingAssets = emptyList(),
            originals = mapOf("asset-1" to original)
        )
    }

    private fun sha256(file: File): String = java.security.MessageDigest.getInstance("SHA-256")
        .digest(file.readBytes()).joinToString("") { "%02x".format(it) }
}

private fun zipEntryText(bytes: ByteArray, path: String): String = ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
    while (true) {
        val entry = zip.nextEntry ?: error("缺少 ZIP 条目: $path")
        if (entry.name == path) return@use zip.readBytes().toString(Charsets.UTF_8)
    }
    error("缺少 ZIP 条目: $path")
}
