package com.nanzhufeng.expensecapture.data.importexport

import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.db.RateSource
import com.nanzhufeng.expensecapture.data.db.RateStatus
import com.nanzhufeng.expensecapture.data.db.SubscriptionOccurrenceEntity
import com.nanzhufeng.expensecapture.data.db.SubscriptionPlanEntity
import com.nanzhufeng.expensecapture.data.backup.ArchiveSafetyLimits
import com.nanzhufeng.expensecapture.data.backup.BackupArchiveSafety
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import com.nanzhufeng.expensecapture.domain.subscription.SubscriptionCadence
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import com.nanzhufeng.expensecapture.data.maintenance.AppTemporaryFileStore
import com.nanzhufeng.expensecapture.data.maintenance.TemporaryFileLease
import com.nanzhufeng.expensecapture.data.maintenance.TemporaryPurpose
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.util.Properties
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import net.lingala.zip4j.ZipFile

data class PortableSubscriptionArchiveData(
    val expenses: List<ExpenseEntity>,
    val plans: List<SubscriptionPlanEntity>,
    val occurrences: List<PortableSubscriptionOccurrence>
)

data class PortableSubscriptionOccurrence(
    val planKey: String,
    val periodKey: String,
    val scheduledAt: Long,
    val expenseImportEvidence: String
)

interface PortableArchiveTempOperations {
    fun createTempZip(): File
    fun deleteTempZip(file: File): Boolean
}

private object SystemPortableArchiveTempOperations : PortableArchiveTempOperations {
    override fun createTempZip(): File = File.createTempFile("nanfeng-portable-archive-", ".zip")
    override fun deleteTempZip(file: File): Boolean = !file.exists() || file.delete()
}

/** 旧版便携归档仍保留原有失败语义，临时文件由 App Store 统一管理。 */
class AppPortableArchiveTemporaryOperations(
    private val store: AppTemporaryFileStore
) : PortableArchiveTempOperations {
    private val leases = ConcurrentHashMap<String, TemporaryFileLease>()

    override fun createTempZip(): File = store.createFile(
        purpose = TemporaryPurpose.PORTABLE_ARCHIVE,
        prefix = "nanfeng-portable-archive-",
        suffix = ".zip"
    ).also { lease -> leases[lease.file.canonicalPath] = lease }.file

    override fun deleteTempZip(file: File): Boolean =
        leases.remove(file.canonicalPath)?.close()?.isFullyClean ?: false
}

/** 旧版便携账本；稳定键避免把进程内 Room id 泄漏到恢复流程。 */
object PortableSubscriptionArchive {
    const val mimeType = "application/zip"
    const val TEMP_CLEANUP_FAILURE_REASON = "无法清理旧版便携账本临时文件"
    val legacyArchiveLimits = ArchiveSafetyLimits(
        maxEntries = 4,
        maxEntryBytes = 32L * 1024 * 1024,
        maxTotalBytes = 64L * 1024 * 1024
    )
    private const val format = "nanfeng-portable-ledger"
    private const val version = "5"
    private const val remarkVersion = "4"
    private const val planCategoryVersion = "3"
    private const val legacyVersion = "2"

    private val legacyExpenseHeaders = listOf(
        "amount", "refundAmount", "refundNote", "refundUpdatedAt", "merchant", "normalizedMerchant",
        "rawText", "l1Category", "l2Category", "region", "currencyCode", "accountName", "importEvidence",
        "timestamp", "source", "confidence", "userCorrected", "eventType", "includedInSpending", "dedupGroupId",
        "createdAt", "updatedAt"
    )
    private val remarkExpenseHeaders = legacyExpenseHeaders + listOf("userRemarkSet", "userRemark")
    private val expenseHeaders = remarkExpenseHeaders +
        listOf("cnyRate", "rateReferenceEpochDay", "rateSource", "rateStatus")
    private val planHeaders = listOf(
        "planKey", "displayName", "merchant", "normalizedMerchant", "amount", "l1Category", "region", "currencyCode",
        "accountName", "l2Category", "note", "cadence", "billingMonth", "billingDay", "effectiveStartEpochDay",
        "paused", "archivedAt", "createdAt", "updatedAt"
    )
    private val legacyPlanHeaders = planHeaders.filterNot { it == "l1Category" }
    private val occurrenceHeaders = listOf("planKey", "periodKey", "scheduledAt", "expenseImportEvidence")
    private val REQUIRED_ENTRY_PATHS = setOf(
        "manifest.properties",
        "ledger.csv",
        "subscription-plans.csv",
        "subscription-occurrences.csv"
    )

    fun export(
        expenses: List<ExpenseEntity>,
        plans: List<SubscriptionPlanEntity>,
        occurrences: List<SubscriptionOccurrenceEntity>
    ): ByteArray {
        val plansById = plans.associateBy { it.id }
        val expensesById = expenses.associateBy { it.id }
        val occurrenceRows = occurrences.mapNotNull { occurrence ->
            val plan = plansById[occurrence.planId] ?: return@mapNotNull null
            val expense = expensesById[occurrence.expenseId] ?: return@mapNotNull null
            listOf(plan.planKey, occurrence.periodKey, occurrence.scheduledAt.toString(), expense.importEvidence)
        }
        return ByteArrayOutputStream().use { bytes ->
            ZipOutputStream(bytes).use { zip ->
                writeEntry(zip, "manifest.properties", "format=$format\nversion=$version\n")
                writeEntry(zip, "ledger.csv", csv(expenseHeaders, expenses.map(::expenseRow)))
                writeEntry(zip, "subscription-plans.csv", csv(planHeaders, plans.map(::planRow)))
                writeEntry(zip, "subscription-occurrences.csv", csv(occurrenceHeaders, occurrenceRows))
            }
            bytes.toByteArray()
        }
    }

    fun parse(bytes: ByteArray): PortableSubscriptionArchiveData = parse(ByteArrayInputStream(bytes), legacyArchiveLimits)

    fun parse(
        input: java.io.InputStream,
        limits: ArchiveSafetyLimits = legacyArchiveLimits,
        tempOperations: PortableArchiveTempOperations = SystemPortableArchiveTempOperations
    ): PortableSubscriptionArchiveData {
        val temporary = tempOperations.createTempZip()
        val result = runCatching {
            stageInput(input, temporary, limits)
            parseStaged(temporary, limits)
        }
        val cleaned = runCatching { tempOperations.deleteTempZip(temporary) && !temporary.exists() }.getOrDefault(false)
        if (!cleaned) throw IllegalStateException(TEMP_CLEANUP_FAILURE_REASON)
        return result.getOrThrow()
    }

    private fun stageInput(input: java.io.InputStream, target: File, limits: ArchiveSafetyLimits) {
        FileOutputStream(target).use { output ->
            val buffer = ByteArray(BackupArchiveSafety.BUFFER_SIZE)
            var total = 0L
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total = Math.addExact(total, count.toLong())
                require(total <= limits.maxTotalBytes) { "旧版便携账本压缩文件大小超过上限" }
                output.write(buffer, 0, count)
            }
        }
    }

    private fun parseStaged(file: File, limits: ArchiveSafetyLimits): PortableSubscriptionArchiveData = ZipFile(file).use { zip ->
        val headers = zip.fileHeaders
        require(headers.size <= limits.maxEntries) { "ZIP 条目数超过上限" }
        val names = mutableSetOf<String>()
        var total = 0L
        headers.forEach { header ->
            require(!header.isDirectory && !header.isEncrypted) { "旧版便携账本不支持目录或加密条目" }
            BackupArchiveSafety.requireSafePath(header.fileName)
            require(names.add(header.fileName)) { "ZIP 存在重复条目：${header.fileName}" }
            require(header.uncompressedSize in 0..limits.maxEntryBytes) { "ZIP 单项大小超过上限：${header.fileName}" }
            total = Math.addExact(total, header.uncompressedSize)
            require(total <= limits.maxTotalBytes) { "ZIP 总解压大小超过上限" }
        }
        require(names == REQUIRED_ENTRY_PATHS) { "旧版便携账本条目不完整或包含未知条目" }
        val manifest = Properties().apply {
            load(ByteArrayInputStream(readEntry(zip, "manifest.properties", BackupArchiveSafety.MAX_LEGACY_MANIFEST_BYTES)))
        }
        val archiveVersion = manifest.getProperty("version")
        require(
            manifest.getProperty("format") == format &&
                archiveVersion in setOf(version, remarkVersion, planCategoryVersion, legacyVersion)
        ) {
            "不是受支持的南枫记便携账本"
        }
        val expenses = readEntry(zip, "ledger.csv", limits.maxEntryBytes).toString(StandardCharsets.UTF_8)
            .let { content ->
                val headers = when (archiveVersion) {
                    version -> expenseHeaders
                    remarkVersion -> remarkExpenseHeaders
                    else -> legacyExpenseHeaders
                }
                readCsv(content, headers).map(::expenseFromRow)
            }
        val plans = readEntry(zip, "subscription-plans.csv", limits.maxEntryBytes).toString(StandardCharsets.UTF_8)
            .let { readCsv(it, if (archiveVersion == legacyVersion) legacyPlanHeaders else planHeaders).map(::planFromRow) }
        val occurrences = readEntry(zip, "subscription-occurrences.csv", limits.maxEntryBytes).toString(StandardCharsets.UTF_8)
            .let { content -> readCsv(content, occurrenceHeaders).map { row ->
                PortableSubscriptionOccurrence(
                    planKey = row.required("planKey"),
                    periodKey = row.required("periodKey"),
                    scheduledAt = row.required("scheduledAt").toLong(),
                    expenseImportEvidence = row.required("expenseImportEvidence")
                )
            } }
        PortableSubscriptionArchiveData(expenses, plans, occurrences)
    }

    private fun readEntry(zip: ZipFile, path: String, limit: Long): ByteArray {
        val header = requireNotNull(zip.getFileHeader(path)) { "便携账本缺少 $path" }
        return zip.getInputStream(header).use { source ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(BackupArchiveSafety.BUFFER_SIZE)
            var total = 0L
            while (true) {
                val count = source.read(buffer)
                if (count < 0) break
                total = Math.addExact(total, count.toLong())
                require(total <= limit) { "ZIP 单项大小超过上限：$path" }
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        }
    }

    private fun expenseRow(expense: ExpenseEntity): List<String> {
        val userRemark = OptionalTextFieldContract.encode(expense.userRemark)
        return listOf(
            expense.amount, expense.refundAmount, expense.refundNote, expense.refundUpdatedAt,
            expense.merchant, expense.normalizedMerchant, expense.rawText, expense.l1Category.name,
            expense.l2Category, expense.region.name, expense.currencyCode, expense.accountName, expense.importEvidence,
            expense.timestamp, expense.source.name, expense.confidence, expense.userCorrected, expense.eventType.name,
            expense.includedInSpending, expense.dedupGroupId, expense.createdAt, expense.updatedAt,
            userRemark.isSet, userRemark.value, expense.cnyRate, expense.rateReferenceEpochDay,
            expense.rateSource?.name, expense.rateStatus.name
        ).map { it?.toString().orEmpty() }
    }

    private fun expenseFromRow(row: Map<String, String>): ExpenseEntity {
        val userRemark = when (val decoded = OptionalTextFieldContract.decode(
            setMarker = row["userRemarkSet"],
            value = row["userRemark"].orEmpty()
        )) {
            is OptionalTextDecode.Value -> decoded.value
            is OptionalTextDecode.InvalidFlag -> error("备注状态无效：${decoded.marker}")
        }
        return ExpenseEntity(
        amount = row.required("amount").toDouble(),
        refundAmount = row.required("refundAmount").toDouble(),
        refundNote = row.required("refundNote"),
        refundUpdatedAt = row["refundUpdatedAt"].orEmpty().takeIf { it.isNotBlank() }?.toLong(),
        merchant = row.required("merchant"),
        normalizedMerchant = row.required("normalizedMerchant"),
        rawText = row.required("rawText"),
        l1Category = L1Category.valueOf(row.required("l1Category")),
        l2Category = row.required("l2Category"),
        region = Region.valueOf(row.required("region")),
        currencyCode = row.required("currencyCode"),
        accountName = row.required("accountName"),
        importEvidence = row.required("importEvidence"),
        timestamp = row.required("timestamp").toLong(),
        source = SourceType.valueOf(row.required("source")),
        confidence = row.required("confidence").toDouble(),
        userCorrected = row.required("userCorrected").toBooleanStrict(),
        eventType = EventType.valueOf(row.required("eventType")),
        includedInSpending = row.required("includedInSpending").toBooleanStrict(),
        dedupGroupId = row.required("dedupGroupId"),
        createdAt = row.required("createdAt").toLong(),
        updatedAt = row.required("updatedAt").toLong(),
            userRemark = userRemark,
            cnyRate = row["cnyRate"].orEmpty().takeIf { it.isNotBlank() }?.toDouble()
                ?: if (row.required("currencyCode") == "CNY") 1.0 else null,
            rateReferenceEpochDay = row["rateReferenceEpochDay"].orEmpty().takeIf { it.isNotBlank() }?.toLong()
                ?: if (row.required("currencyCode") == "CNY") {
                    java.time.Instant.ofEpochMilli(row.required("timestamp").toLong())
                        .atZone(java.time.ZoneId.systemDefault()).toLocalDate().toEpochDay()
                } else null,
            rateSource = row["rateSource"].orEmpty().takeIf { it.isNotBlank() }?.let(RateSource::valueOf)
                ?: if (row.required("currencyCode") == "CNY") RateSource.CNY_SELF else null,
            rateStatus = row["rateStatus"].orEmpty().takeIf { it.isNotBlank() }?.let(RateStatus::valueOf)
                ?: if (row.required("currencyCode") == "CNY") RateStatus.RESOLVED else RateStatus.PENDING
        )
    }

    private fun planRow(plan: SubscriptionPlanEntity) = listOf(
        plan.planKey, plan.displayName, plan.merchant, plan.normalizedMerchant, plan.amount, plan.l1Category.name, plan.region.name,
        plan.currencyCode, plan.accountName, plan.l2Category, plan.note, plan.cadence.name, plan.billingMonth,
        plan.billingDay, plan.effectiveStartEpochDay, plan.paused, plan.archivedAt, plan.createdAt, plan.updatedAt
    ).map { it?.toString().orEmpty() }

    private fun planFromRow(row: Map<String, String>) = SubscriptionPlanEntity(
        planKey = row.required("planKey"),
        displayName = row.required("displayName"),
        merchant = row.required("merchant"),
        normalizedMerchant = row.required("normalizedMerchant"),
        amount = row.required("amount").toDouble(),
        l1Category = row["l1Category"]?.takeIf { it.isNotBlank() }?.let(L1Category::valueOf) ?: L1Category.MEMBERSHIP,
        region = Region.valueOf(row.required("region")),
        currencyCode = row.required("currencyCode"),
        accountName = row.required("accountName"),
        l2Category = row.required("l2Category"),
        note = row.required("note"),
        cadence = SubscriptionCadence.valueOf(row.required("cadence")),
        billingMonth = row["billingMonth"].orEmpty().takeIf { it.isNotBlank() }?.toInt(),
        billingDay = row.required("billingDay").toInt(),
        effectiveStartEpochDay = row.required("effectiveStartEpochDay").toLong(),
        paused = row.required("paused").toBooleanStrict(),
        archivedAt = row["archivedAt"].orEmpty().takeIf { it.isNotBlank() }?.toLong(),
        createdAt = row.required("createdAt").toLong(),
        updatedAt = row.required("updatedAt").toLong()
    )

    private fun writeEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(StandardCharsets.UTF_8))
        zip.closeEntry()
    }

    private fun csv(headers: List<String>, rows: List<List<String>>): String = buildString {
        append(headers.joinToString(",", transform = ::quote)).append('\n')
        rows.forEach { append(it.joinToString(",", transform = ::quote)).append('\n') }
    }

    private fun quote(value: String): String = "\"${value.replace("\"", "\"\"")}\""

    private fun readCsv(content: String, expectedHeaders: List<String>): List<Map<String, String>> {
        val records = parseCsv(content)
        require(records.isNotEmpty()) { "便携账本缺少表头" }
        require(records.first() == expectedHeaders) { "便携账本字段不匹配" }
        return records.drop(1).filter { it.any(String::isNotBlank) }.map { values ->
            require(values.size == expectedHeaders.size) { "便携账本存在不完整行" }
            expectedHeaders.zip(values).toMap()
        }
    }

    private fun parseCsv(content: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val row = mutableListOf<String>()
        val field = StringBuilder()
        var quoted = false
        var index = 0
        while (index < content.length) {
            when (val char = content[index]) {
                '\"' -> if (quoted && content.getOrNull(index + 1) == '\"') {
                    field.append(char)
                    index++
                } else quoted = !quoted
                ',' -> if (quoted) field.append(char) else {
                    row += field.toString(); field.clear()
                }
                '\n' -> if (quoted) field.append(char) else {
                    row += field.toString(); field.clear(); rows += row.toList(); row.clear()
                }
                '\r' -> Unit
                else -> field.append(char)
            }
            index++
        }
        if (field.isNotEmpty() || row.isNotEmpty()) {
            row += field.toString()
            rows += row.toList()
        }
        require(!quoted) { "便携账本 CSV 引号未闭合" }
        return rows
    }

    private fun Map<String, String>.required(key: String): String = this[key] ?: error("便携账本缺少字段：$key")
}
