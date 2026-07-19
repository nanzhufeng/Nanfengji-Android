package com.nanzhufeng.expensecapture.data.importexport

import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.db.RateSource
import com.nanzhufeng.expensecapture.data.db.RateStatus
import com.nanzhufeng.expensecapture.data.db.SubscriptionOccurrenceEntity
import com.nanzhufeng.expensecapture.data.db.SubscriptionPlanEntity
import com.nanzhufeng.expensecapture.data.backup.ArchiveSafetyLimits
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import com.nanzhufeng.expensecapture.domain.subscription.SubscriptionCadence
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class PortableSubscriptionArchiveTest {
    @Test
    fun roundTripKeepsLedgerPlansOccurrencesAndQuotedText() {
        val plan = SubscriptionPlanEntity(
            id = 7,
            planKey = "plan-ai-001",
            displayName = "ChatGPT Plus",
            merchant = "OpenAI, Inc.",
            normalizedMerchant = "openaiinc",
            amount = 20.0,
            l1Category = L1Category.DIGITAL_SERVICE,
            region = Region.US,
            currencyCode = "USD",
            accountName = "Apple ID",
            l2Category = "AI",
            note = "ChatGPT\nPlus",
            cadence = SubscriptionCadence.MONTHLY,
            billingMonth = null,
            billingDay = 31,
            effectiveStartEpochDay = 20_000
        )
        val expense = ExpenseEntity(
            id = 11,
            amount = 20.0,
            merchant = plan.merchant,
            normalizedMerchant = plan.normalizedMerchant,
            rawText = "订阅扣款, \"ChatGPT Plus\"",
            userRemark = "最终备注",
            l1Category = L1Category.MEMBERSHIP,
            l2Category = plan.l2Category,
            region = Region.US,
            currencyCode = "USD",
            accountName = "Apple ID",
            importEvidence = "subscription:${plan.planKey}:2026-07",
            timestamp = 1_783_468_800_000L,
            source = SourceType.SUBSCRIPTION_PLAN,
            confidence = 1.0,
            eventType = EventType.EXPENSE,
            includedInSpending = true,
            dedupGroupId = "subscription:${plan.planKey}:2026-07",
            cnyRate = 6.7745,
            rateReferenceEpochDay = 20_914,
            rateSource = RateSource.ECB_FRANKFURTER,
            rateStatus = RateStatus.RESOLVED
        )
        val occurrence = SubscriptionOccurrenceEntity(
            planId = plan.id,
            periodKey = "2026-07",
            scheduledAt = expense.timestamp,
            expenseId = expense.id
        )

        val parsed = PortableSubscriptionArchive.parse(
            PortableSubscriptionArchive.export(
                expenses = listOf(expense),
                plans = listOf(plan),
                occurrences = listOf(occurrence)
            )
        )

        assertEquals(listOf(expense.copy(id = 0)), parsed.expenses)
        assertEquals(listOf(plan.copy(id = 0)), parsed.plans)
        assertEquals(
            listOf(
                PortableSubscriptionOccurrence(
                    planKey = plan.planKey,
                    periodKey = occurrence.periodKey,
                    scheduledAt = occurrence.scheduledAt,
                    expenseImportEvidence = expense.importEvidence
                )
            ),
            parsed.occurrences
        )
    }

    @Test
    fun v4RoundTripKeepsLegacyNullExplicitBlankAndLatestRemark() {
        val base = ExpenseEntity(
            id = 11,
            amount = 12.0,
            merchant = "订阅商户",
            normalizedMerchant = "订阅商户",
            rawText = "历史原文",
            l1Category = L1Category.MEMBERSHIP,
            l2Category = "其他会员",
            region = Region.CN,
            timestamp = 1_000L,
            source = SourceType.SUBSCRIPTION_PLAN,
            confidence = 1.0,
            eventType = EventType.EXPENSE,
            includedInSpending = true,
            dedupGroupId = "subscription-remark"
        )
        val expenses = listOf(
            base.copy(id = 11, importEvidence = "subscription:null", userRemark = null),
            base.copy(id = 12, importEvidence = "subscription:blank", userRemark = ""),
            base.copy(id = 13, importEvidence = "subscription:latest", userRemark = "最终备注"),
            base.copy(id = 14, importEvidence = "subscription:exact", userRemark = "  保留空格  ")
        )

        val parsed = PortableSubscriptionArchive.parse(
            PortableSubscriptionArchive.export(expenses, emptyList(), emptyList())
        )

        assertEquals(listOf(null, "", "最终备注", "  保留空格  "), parsed.expenses.map { it.userRemark })
    }

    @Test
    fun legacyParseAppliesArchiveLimitsDuringItsOwnRead() {
        val archive = PortableSubscriptionArchive.export(emptyList(), emptyList(), emptyList())
        val oversized = appendEntry(archive, "ignored.bin", ByteArray(64))

        try {
            PortableSubscriptionArchive.parse(
                ByteArrayInputStream(oversized),
                ArchiveSafetyLimits(maxEntries = 10, maxEntryBytes = 1024, maxTotalBytes = 32)
            )
            fail("旧版解析必须在自身读取阶段拒绝超过总大小上限的 ZIP")
        } catch (_: IllegalArgumentException) {
            // Expected: parser cannot bypass the safe ZIP reader after format detection.
        }
    }

    @Test
    fun legacyParserUsesStrictDefaultSingleEntryAndTotalBudgets() {
        assertEquals(4, PortableSubscriptionArchive.legacyArchiveLimits.maxEntries)
        assertEquals(32L * 1024 * 1024, PortableSubscriptionArchive.legacyArchiveLimits.maxEntryBytes)
        assertEquals(64L * 1024 * 1024, PortableSubscriptionArchive.legacyArchiveLimits.maxTotalBytes)

        val oversizedEntry = legacyZipWithSizedPayloads(32 * 1024 * 1024 + 1, 0, 0)
        val oversizedTotal = legacyZipWithSizedPayloads(22 * 1024 * 1024, 22 * 1024 * 1024, 22 * 1024 * 1024)

        assertRejectedByDefaultBudget(oversizedEntry)
        assertRejectedByDefaultBudget(oversizedTotal)
    }

    @Test
    fun portableV2V3AndV4AcceptManifestAfterDataEntries() {
        val v4 = reorderedArchive(PortableSubscriptionArchive.export(emptyList(), emptyList(), emptyList()), version = "4")
        val v3 = reorderedArchive(PortableSubscriptionArchive.export(emptyList(), emptyList(), emptyList()), version = "3")
        val v2 = reorderedArchive(PortableSubscriptionArchive.export(emptyList(), emptyList(), emptyList()), version = "2")

        listOf(v2, v3, v4).forEach { archive ->
            val parsed = PortableSubscriptionArchive.parse(ByteArrayInputStream(archive))
            assertEquals(emptyList<ExpenseEntity>(), parsed.expenses)
            assertEquals(emptyList<SubscriptionPlanEntity>(), parsed.plans)
            assertEquals(emptyList<PortableSubscriptionOccurrence>(), parsed.occurrences)
        }
    }

    @Test
    fun portableTempCleanupFailureDoesNotReturnParsedArchive() {
        val operations = FailingDeletePortableTempOperations()
        try {
            PortableSubscriptionArchive.parse(
                ByteArrayInputStream(PortableSubscriptionArchive.export(emptyList(), emptyList(), emptyList())),
                tempOperations = operations
            )
            fail("临时 ZIP 删除失败时不能返回已解析归档")
        } catch (error: IllegalStateException) {
            assertEquals(PortableSubscriptionArchive.TEMP_CLEANUP_FAILURE_REASON, error.message)
            assertEquals(false, error.message.orEmpty().contains(operations.file.absolutePath))
        } finally {
            operations.file.delete()
        }
    }

    private fun appendEntry(bytes: ByteArray, name: String, content: ByteArray): ByteArray = ByteArrayOutputStream().use { output ->
        ZipOutputStream(output).use { zip ->
            ZipInputStream(ByteArrayInputStream(bytes)).use { source ->
                while (true) {
                    val entry = source.nextEntry ?: break
                    zip.putNextEntry(ZipEntry(entry.name))
                    source.copyTo(zip)
                    zip.closeEntry()
                    source.closeEntry()
                }
            }
            zip.putNextEntry(ZipEntry(name))
            zip.write(content)
            zip.closeEntry()
        }
        output.toByteArray()
    }

    private fun appendZeros(bytes: ByteArray, name: String, size: Int): ByteArray = ByteArrayOutputStream().use { output ->
        ZipOutputStream(output).use { zip ->
            ZipInputStream(ByteArrayInputStream(bytes)).use { source ->
                while (true) {
                    val entry = source.nextEntry ?: break
                    zip.putNextEntry(ZipEntry(entry.name))
                    source.copyTo(zip)
                    zip.closeEntry()
                    source.closeEntry()
                }
            }
            zip.putNextEntry(ZipEntry(name))
            val buffer = ByteArray(64 * 1024)
            var remaining = size
            while (remaining > 0) {
                val count = minOf(buffer.size, remaining)
                zip.write(buffer, 0, count)
                remaining -= count
            }
            zip.closeEntry()
        }
        output.toByteArray()
    }

    private fun legacyZipWithSizedPayloads(ledgerSize: Int, plansSize: Int, occurrencesSize: Int): ByteArray =
        ByteArrayOutputStream().use { output ->
            ZipOutputStream(output).use { zip ->
                writeEntry(zip, "manifest.properties", "format=nanfeng-portable-ledger\nversion=3\n".toByteArray())
                writeZeroEntry(zip, "ledger.csv", ledgerSize)
                writeZeroEntry(zip, "subscription-plans.csv", plansSize)
                writeZeroEntry(zip, "subscription-occurrences.csv", occurrencesSize)
            }
            output.toByteArray()
        }

    private fun writeEntry(zip: ZipOutputStream, name: String, bytes: ByteArray) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(bytes)
        zip.closeEntry()
    }

    private fun writeZeroEntry(zip: ZipOutputStream, name: String, size: Int) {
        zip.putNextEntry(ZipEntry(name))
        val buffer = ByteArray(64 * 1024)
        var remaining = size
        while (remaining > 0) {
            val count = minOf(buffer.size, remaining)
            zip.write(buffer, 0, count)
            remaining -= count
        }
        zip.closeEntry()
    }

    private fun assertRejectedByDefaultBudget(bytes: ByteArray) {
        try {
            PortableSubscriptionArchive.parse(bytes)
            fail("旧版 portable 默认安全预算必须在分配大文本前拒绝超限条目")
        } catch (_: IllegalArgumentException) {
            // Expected.
        }
    }

    private fun reorderedArchive(bytes: ByteArray, version: String): ByteArray {
        val entries = linkedMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { source ->
            while (true) {
                val entry = source.nextEntry ?: break
                entries[entry.name] = source.readBytes()
                source.closeEntry()
            }
        }
        val plans = entries.getValue("subscription-plans.csv").toString(Charsets.UTF_8)
        val ledger = entries.getValue("ledger.csv").toString(Charsets.UTF_8)
        entries["manifest.properties"] = "format=nanfeng-portable-ledger\nversion=$version\n".toByteArray()
        if (version == "2") entries["subscription-plans.csv"] = plans.replace("\"l1Category\",", "").toByteArray()
        val withoutRateSnapshot = ledger.replace(
            ",\"cnyRate\",\"rateReferenceEpochDay\",\"rateSource\",\"rateStatus\"",
            ""
        )
        entries["ledger.csv"] = if (version == "2" || version == "3") {
            withoutRateSnapshot
                .replace(",\"userRemarkSet\",\"userRemark\"", "")
                .toByteArray()
        } else if (version == "4") withoutRateSnapshot.toByteArray() else ledger.toByteArray()
        return ByteArrayOutputStream().use { output ->
            ZipOutputStream(output).use { zip ->
                listOf("subscription-plans.csv", "ledger.csv", "subscription-occurrences.csv", "manifest.properties").forEach { path ->
                    zip.putNextEntry(ZipEntry(path))
                    zip.write(entries.getValue(path))
                    zip.closeEntry()
                }
            }
            output.toByteArray()
        }
    }

    private class FailingDeletePortableTempOperations : PortableArchiveTempOperations {
        val file: File = File.createTempFile("portable-archive-test-", ".zip")

        override fun createTempZip(): File = file

        override fun deleteTempZip(file: File): Boolean = false
    }
}
