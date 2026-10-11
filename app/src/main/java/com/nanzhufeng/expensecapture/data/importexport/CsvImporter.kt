package com.nanzhufeng.expensecapture.data.importexport

import com.nanzhufeng.expensecapture.domain.ledger.mutation.ImportedExpenseDraft
import com.nanzhufeng.expensecapture.domain.engine.MerchantNormalizer
import com.nanzhufeng.expensecapture.domain.model.CategoryCatalog
import com.nanzhufeng.expensecapture.domain.model.CategoryChoice
import com.nanzhufeng.expensecapture.domain.model.CategoryClassifier
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object CsvImporter {
    private val legacyDateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

    fun parse(csv: String, sourceName: String = "CSV 导入"): List<ImportedExpenseDraft> =
        parseWithDiagnostics(csv, sourceName).rows

    fun parseWithDiagnostics(csv: String, sourceName: String = "CSV 导入"): TableImportParseResult {
        val records = parseCsvRecords(csv)
            .mapIndexed { index, record -> CsvRecord(rowNumber = index + 1, fields = record) }
            .filter { record -> record.fields.any { it.isNotBlank() } }
        if (records.isEmpty()) return TableImportParseResult(emptyList())

        val header = records.first().fields.map(::normalizeHeader)
        val headerMap = header.withIndex().associate { it.value to it.index }

        return when {
            headerMap.containsKey("schemaVersion") -> parsePortableRows(records.drop(1), headerMap)
            headerMap.containsKey("交易类型") && headerMap.containsKey("日期") ->
                parseSuishoujiRows(records.drop(1), headerMap, sourceName)
            else -> parseSimpleRows(records.drop(1), sourceName)
        }
    }

    private fun parsePortableRows(
        rows: List<CsvRecord>,
        headerMap: Map<String, Int>
    ): TableImportParseResult {
        val parsedRows = mutableListOf<ImportedExpenseDraft>()
        val rejectedRows = mutableListOf<TableImportRowDiagnostic>()
        rows.forEach { record ->
            val parts = record.fields
            val schemaVersion = parts.getByHeader(headerMap, "schemaVersion").trim()
            if (!PortableLedgerFormat.supports(schemaVersion)) {
                rejectedRows += csvDiagnostic("CSV", record.rowNumber, "版本无效")
                return@forEach
            }
            val timestamp = parts.getByHeader(headerMap, "timestamp").trim().toLongOrNull()
                ?: run {
                    rejectedRows += csvDiagnostic("CSV", record.rowNumber, "日期无效")
                    return@forEach
                }
            // netAmount 是审计字段，回导必须以原始 amount 为准。
            val amount = parseAmount(parts.getByHeader(headerMap, "amount"))
                ?: run {
                    rejectedRows += csvDiagnostic("CSV", record.rowNumber, "金额无效")
                    return@forEach
                }
            val merchant = parts.getByHeader(headerMap, "merchant")
            val normalizedMerchant = parts.getByHeader(headerMap, "normalizedMerchant")
                .ifBlank { MerchantNormalizer.normalize(merchant) }
            val eventType = enumValueOrNull<EventType>(parts.getByHeader(headerMap, "eventType"))
                ?: run {
                    rejectedRows += csvDiagnostic("CSV", record.rowNumber, "交易类型无效")
                    return@forEach
                }
            val region = enumValueOrNull<Region>(parts.getByHeader(headerMap, "region"))
                ?: mapRegion(parts.getByHeader(headerMap, "currencyCode"))
            val category = CategoryChoice(
                L1Category.fromLabel(parts.getByHeader(headerMap, "l1Category")),
                parts.getByHeader(headerMap, "l2Category")
            )
            val userRemark = when (val decoded = OptionalTextFieldContract.decode(
                setMarker = parts.getByHeader(headerMap, "userRemarkSet")
                    .takeUnless { schemaVersion == PortableLedgerFormat.legacySchemaVersion },
                value = parts.getByHeader(headerMap, "userRemark")
            )) {
                is OptionalTextDecode.Value -> decoded.value
                is OptionalTextDecode.InvalidFlag -> {
                    rejectedRows += csvDiagnostic("CSV", record.rowNumber, "备注状态无效")
                    return@forEach
                }
            }

            parsedRows += ImportedExpenseDraft(
                amount = amount,
                refundAmount = parseAmount(parts.getByHeader(headerMap, "refundAmount")) ?: 0.0,
                refundNote = parts.getByHeader(headerMap, "refundNote"),
                merchant = merchant,
                normalizedMerchant = normalizedMerchant,
                rawText = parts.getByHeader(headerMap, "rawText"),
                userRemark = userRemark,
                l1Category = category.l1,
                l2Category = category.l2,
                region = region,
                currencyCode = parts.getByHeader(headerMap, "currencyCode").ifBlank { currencyCode(region) },
                accountName = parts.getByHeader(headerMap, "accountName"),
                importEvidence = parts.getByHeader(headerMap, "importEvidence"),
                timestamp = timestamp,
                source = enumValueOrNull<SourceType>(parts.getByHeader(headerMap, "source")) ?: SourceType.CSV,
                confidence = 0.95,
                userCorrected = parts.getByHeader(headerMap, "userCorrected").toBooleanStrictOrNull() ?: false,
                eventType = eventType,
                includedInSpending = parts.getByHeader(headerMap, "includedInSpending")
                    .toBooleanStrictOrNull() ?: eventType.includedInSpending,
                dedupGroupId = "portable-csv-${record.rowNumber}-$normalizedMerchant-$timestamp-$amount",
                cnyRate = parts.getByHeader(headerMap, "cnyRate").toDoubleOrNull(),
                rateReferenceEpochDay = parts.getByHeader(headerMap, "rateReferenceEpochDay").toLongOrNull(),
                rateSource = parts.getByHeader(headerMap, "rateSource").takeIf(String::isNotBlank),
                rateStatus = parts.getByHeader(headerMap, "rateStatus").takeIf(String::isNotBlank)
            )
        }
        return TableImportParseResult(parsedRows, rejectedRows)
    }

    private fun parseSimpleRows(rows: List<CsvRecord>, sourceName: String): TableImportParseResult {
        val parsedRows = mutableListOf<ImportedExpenseDraft>()
        val rejectedRows = mutableListOf<TableImportRowDiagnostic>()
        rows.forEach { record ->
            val parts = record.fields
            if (parts.size < 5) {
                rejectedRows += csvDiagnostic("CSV", record.rowNumber, "格式无效")
                return@forEach
            }
            val timestamp = parseTimestamp(parts[0]) ?: run {
                rejectedRows += csvDiagnostic("CSV", record.rowNumber, "日期无效")
                return@forEach
            }
            val amount = parseAmount(parts[1]) ?: run {
                rejectedRows += csvDiagnostic("CSV", record.rowNumber, "金额无效")
                return@forEach
            }
            val merchant = cleanField(parts[2])
            val note = cleanField(parts[4])
            val category = classifySimpleCategory(parts[3], merchant, note, amount)

            parsedRows += buildExpenseDraft(
                amount = amount,
                merchant = merchant,
                rawText = note,
                category = category,
                timestamp = timestamp,
                eventType = EventType.EXPENSE,
                dedupSeed = "simple-$merchant-$timestamp-$amount",
                importEvidence = evidence(sourceName, "CSV", record.rowNumber)
            )
        }
        return TableImportParseResult(parsedRows, rejectedRows)
    }

    private fun parseSuishoujiRows(
        rows: List<CsvRecord>,
        headerMap: Map<String, Int>,
        sourceName: String
    ): TableImportParseResult {
        val parsedRows = mutableListOf<ImportedExpenseDraft>()
        val rejectedRows = mutableListOf<TableImportRowDiagnostic>()
        rows.forEach { record ->
            val parts = record.fields
            val sheetName = firstNotBlank(parts.getByHeader(headerMap, "原始工作表"), "CSV")
            val rowNumber = cleanField(parts.getByHeader(headerMap, "原始行号")).toIntOrNull() ?: record.rowNumber
            val eventType = mapEventType(parts.getByHeader(headerMap, "交易类型"))
            if (eventType == EventType.ABNORMAL) {
                rejectedRows += csvDiagnostic(sheetName, rowNumber, "交易类型无效")
                return@forEach
            }
            val timestamp = parseTimestamp(parts.getByHeader(headerMap, "日期")) ?: run {
                rejectedRows += csvDiagnostic(sheetName, rowNumber, "日期无效")
                return@forEach
            }
            val amount = parseAmount(parts.getByHeader(headerMap, "金额")) ?: run {
                rejectedRows += csvDiagnostic(sheetName, rowNumber, "金额无效")
                return@forEach
            }
            val primaryCategory = cleanField(parts.getByHeader(headerMap, "一级分类"))
            val secondaryCategory = cleanField(parts.getByHeader(headerMap, "二级分类"))
            val originalMerchant = cleanField(parts.getByHeader(headerMap, "商家"))
            val merchant = firstNotBlank(
                originalMerchant,
                secondaryCategory,
                primaryCategory,
                "CSV导入"
            )
            val note = cleanField(parts.getByHeader(headerMap, "备注"))
            val category = when (eventType) {
                EventType.INCOME -> CategoryClassifier.classifyIncome(primaryCategory, secondaryCategory)
                EventType.EXPENSE -> ImportedExpenseCategoryResolver.resolve(
                    legacyL1 = primaryCategory,
                    legacyL2 = secondaryCategory,
                    merchant = originalMerchant,
                    note = note,
                    amount = amount
                )
                else -> CategoryClassifier.classifyExpense(
                    merchant = originalMerchant,
                    note = note,
                    amount = amount
                )
            }
            val currency = cleanField(parts.getByHeader(headerMap, "账户币种")).uppercase()
            val accountName = cleanField(parts.getByHeader(headerMap, "账户1"))

            parsedRows += buildExpenseDraft(
                amount = amount,
                merchant = merchant,
                rawText = note,
                category = category,
                timestamp = timestamp,
                eventType = eventType,
                dedupSeed = "suishouji-$rowNumber-$merchant-$timestamp-$amount",
                region = mapRegion(currency),
                currencyCode = currency.ifBlank { "CNY" },
                accountName = accountName,
                importEvidence = evidence(sourceName, sheetName, rowNumber)
            )
        }
        return TableImportParseResult(parsedRows, rejectedRows)
    }

    private fun buildExpenseDraft(
        amount: Double,
        merchant: String,
        rawText: String,
        category: CategoryChoice,
        timestamp: Long,
        eventType: EventType,
        dedupSeed: String,
        region: Region = Region.CN,
        currencyCode: String = currencyCode(region),
        accountName: String = "",
        importEvidence: String = ""
    ): ImportedExpenseDraft {
        return ImportedExpenseDraft(
            amount = amount,
            merchant = merchant,
            normalizedMerchant = MerchantNormalizer.normalize(merchant),
            rawText = rawText,
            userRemark = rawText.trim(),
            l1Category = category.l1,
            l2Category = category.l2,
            region = region,
            currencyCode = currencyCode,
            accountName = accountName,
            importEvidence = importEvidence,
            timestamp = timestamp,
            source = SourceType.CSV,
            confidence = 0.85,
            eventType = eventType,
            includedInSpending = eventType.includedInSpending,
            dedupGroupId = "csv-$dedupSeed"
        )
    }

    private fun parseCsvRecords(csv: String): List<List<String>> {
        val records = mutableListOf<List<String>>()
        val fields = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var index = 0

        while (index < csv.length) {
            val char = csv[index]
            when {
                char == '"' && inQuotes && csv.getOrNull(index + 1) == '"' -> {
                    current.append('"')
                    index += 1
                }
                char == '"' -> inQuotes = !inQuotes
                char == ',' && !inQuotes -> {
                    fields += current.toString()
                    current.clear()
                }
                (char == '\n' || char == '\r') && !inQuotes -> {
                    fields += current.toString()
                    current.clear()
                    records += fields.toList()
                    fields.clear()
                    if (char == '\r' && csv.getOrNull(index + 1) == '\n') index += 1
                }
                else -> current.append(char)
            }
            index += 1
        }
        if (current.isNotEmpty() || fields.isNotEmpty()) {
            fields += current.toString()
            records += fields.toList()
        }
        return records
    }

    private fun parseTimestamp(value: String): Long? {
        val text = cleanField(value)
        val dateTime = runCatching { LocalDateTime.parse(text, legacyDateTimeFormatter) }.getOrNull()
        if (dateTime != null) {
            return dateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        }

        val date = runCatching { LocalDate.parse(text) }.getOrNull()
            ?: runCatching { LocalDate.parse(text.take(10)) }.getOrNull()
            ?: return null
        return date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    private fun classifySimpleCategory(
        value: String,
        merchant: String,
        note: String,
        amount: Double
    ): CategoryChoice {
        val l1 = when (cleanField(value).lowercase()) {
            "food", "dining" -> L1Category.FOOD
            "transport", "transportation" -> L1Category.TRANSPORT
            "living", "housing" -> L1Category.LIVING
            "shopping" -> L1Category.SHOPPING
            "subscription", "membership" -> L1Category.MEMBERSHIP
            "entertainment" -> L1Category.ENTERTAINMENT
            "education", "learning" -> L1Category.LEARNING
            "social" -> L1Category.SOCIAL
            "health", "medical" -> L1Category.HEALTH
            "digital", "communication" -> L1Category.DIGITAL_SERVICE
            "donation" -> L1Category.DONATION
            else -> null
        }
        return l1?.let { CategoryChoice(it, CategoryCatalog.defaultL2(it)) }
            ?: CategoryClassifier.classifyExpense(
                secondaryCategory = value,
                merchant = merchant,
                note = note,
                amount = amount
            )
    }

    private fun parseAmount(value: String): Double? {
        val text = cleanField(value)
            .replace("¥", "")
            .replace("￥", "")
            .replace(",", "")
        return text.toDoubleOrNull()
    }

    private fun mapEventType(type: String): EventType {
        val text = cleanField(type)
        return when {
            text.contains("支出") -> EventType.EXPENSE
            text.contains("收入") -> EventType.INCOME
            text.contains("还款") -> EventType.REPAYMENT
            text.contains("退款") -> EventType.REFUND
            text.contains("转账") -> EventType.TRANSFER
            else -> EventType.ABNORMAL
        }
    }

    private fun List<String>.getByHeader(headerMap: Map<String, Int>, name: String): String {
        val index = headerMap[name] ?: return ""
        return getOrNull(index).orEmpty()
    }

    private fun firstNotBlank(vararg values: String): String {
        return values.firstOrNull { cleanField(it).isNotBlank() }?.let { cleanField(it) }.orEmpty()
    }

    private fun normalizeHeader(value: String): String {
        return cleanField(value.removePrefix("\uFEFF"))
    }

    private fun mapRegion(currency: String): Region = when (currency.trim().uppercase()) {
        "USD" -> Region.US
        "HKD" -> Region.HK
        else -> Region.CN
    }

    private fun currencyCode(region: Region): String = when (region) {
        Region.US -> "USD"
        Region.HK -> "HKD"
        Region.CN -> "CNY"
    }

    private fun evidence(sourceName: String, sheetName: String, rowNumber: Int): String =
        "$sourceName / $sheetName / 第 $rowNumber 行"

    private inline fun <reified T> enumValueOrNull(value: String): T? =
        runCatching { if (T::class == L1Category::class) L1Category.valueOf(value.trim()) as T
        else T::class.java.enumConstants.first { (it as Enum<*>).name == value.trim() } }.getOrNull()

    private fun cleanField(value: String): String {
        return value.trim().replace(Regex("\\s+"), " ")
    }

    private fun csvDiagnostic(sheetName: String, rowNumber: Int, reason: String): TableImportRowDiagnostic =
        TableImportRowDiagnostic(
            fileType = "CSV",
            sheetName = sheetName,
            rowNumber = rowNumber,
            reason = reason
        )

    private data class CsvRecord(val rowNumber: Int, val fields: List<String>)
}
