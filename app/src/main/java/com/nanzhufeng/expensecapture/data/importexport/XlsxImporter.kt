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
import java.io.ByteArrayInputStream
import java.net.URI
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.parsers.ParserConfigurationException
import org.w3c.dom.Element
import org.w3c.dom.Node

object XlsxImporter {
    private const val RELATIONSHIP_NAMESPACE =
        "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    private val dateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

    fun parse(bytes: ByteArray, sourceName: String = "XLSX 导入"): List<ImportedExpenseDraft> =
        parseWithDiagnostics(bytes, sourceName).rows

    fun parseWithDiagnostics(bytes: ByteArray, sourceName: String = "XLSX 导入"): TableImportParseResult {
        val entries = unzip(bytes)
        val sharedStrings = entries["xl/sharedStrings.xml"]?.let(::parseSharedStrings).orEmpty()
        val worksheets = workbookWorksheets(entries).ifEmpty {
            entries.keys
                .filter { it.startsWith("xl/worksheets/") && it.endsWith(".xml") }
                .sorted()
                .map { path -> WorksheetRef(name = path.substringAfterLast('/'), path = path) }
        }

        val parsedRows = mutableListOf<ImportedExpenseDraft>()
        val rejectedRows = mutableListOf<TableImportRowDiagnostic>()
        worksheets.forEach { worksheet ->
            val sheetBytes = entries[worksheet.path] ?: return@forEach
            val result = parseWorksheet(worksheet, sheetBytes, sharedStrings, sourceName)
            parsedRows += result.rows
            rejectedRows += result.rejectedRows
        }
        return TableImportParseResult(parsedRows, rejectedRows)
    }

    fun parseSuishouji(bytes: ByteArray): List<ImportedExpenseDraft> = parse(bytes)

    private fun parseWorksheet(
        worksheet: WorksheetRef,
        bytes: ByteArray,
        sharedStrings: List<String>,
        sourceName: String
    ): TableImportParseResult {
        val rows = parseRows(bytes, sharedStrings)
        val headerIndex = rows.indexOfFirst { row ->
            row.cells.values.any { normalizeHeader(it) == "schemaVersion" } ||
                (row.cells.values.any { normalizeHeader(it) == "交易类型" } &&
                    row.cells.values.any { normalizeHeader(it) == "日期" }) ||
                (row.cells.values.any { normalizeHeader(it) == "date" } &&
                    row.cells.values.any { normalizeHeader(it) == "amount" })
        }
        if (headerIndex < 0) return TableImportParseResult(emptyList())

        val headerMap = rows[headerIndex].cells
            .mapValues { normalizeHeader(it.value) }
            .entries
            .associate { it.value to it.key }
        val dataRows = rows.drop(headerIndex + 1)

        return when {
            headerMap.containsKey("schemaVersion") -> parsePortableRows(dataRows, headerMap, worksheet)
            headerMap.containsKey("交易类型") && headerMap.containsKey("日期") ->
                parseSuishoujiRows(dataRows, headerMap, worksheet, sourceName)
            headerMap.containsKey("date") && headerMap.containsKey("amount") ->
                parseSimpleRows(dataRows, headerMap, worksheet, sourceName)
            else -> TableImportParseResult(emptyList())
        }
    }

    private fun parsePortableRows(
        rows: List<SpreadsheetRow>,
        headerMap: Map<String, Int>,
        worksheet: WorksheetRef
    ): TableImportParseResult {
        val parsedRows = mutableListOf<ImportedExpenseDraft>()
        val rejectedRows = mutableListOf<TableImportRowDiagnostic>()
        rows.forEach { row ->
            val schemaVersion = row.raw(headerMap, "schemaVersion").trim()
            if (!PortableLedgerFormat.supports(schemaVersion)) {
                rejectedRows += xlsxDiagnostic(worksheet.name, row.rowNumber, "版本无效")
                return@forEach
            }
            val timestamp = row.raw(headerMap, "timestamp").trim().toLongOrNull() ?: run {
                rejectedRows += xlsxDiagnostic(worksheet.name, row.rowNumber, "日期无效")
                return@forEach
            }
            // netAmount 只用于导出审计，恢复主金额时不得覆盖 amount。
            val amount = parseAmount(row.raw(headerMap, "amount")) ?: run {
                rejectedRows += xlsxDiagnostic(worksheet.name, row.rowNumber, "金额无效")
                return@forEach
            }
            val merchant = row.raw(headerMap, "merchant")
            val normalizedMerchant = row.raw(headerMap, "normalizedMerchant")
                .ifBlank { MerchantNormalizer.normalize(merchant) }
            val eventType = enumValueOrNull<EventType>(row.raw(headerMap, "eventType"))
                ?: run {
                    rejectedRows += xlsxDiagnostic(worksheet.name, row.rowNumber, "交易类型无效")
                    return@forEach
                }
            val region = enumValueOrNull<Region>(row.raw(headerMap, "region"))
                ?: mapRegion(row.raw(headerMap, "currencyCode"))
            val category = CategoryChoice(
                L1Category.fromLabel(row.raw(headerMap, "l1Category")),
                row.raw(headerMap, "l2Category")
            )
            val userRemark = when (val decoded = OptionalTextFieldContract.decode(
                setMarker = row.raw(headerMap, "userRemarkSet")
                    .takeUnless { schemaVersion == PortableLedgerFormat.legacySchemaVersion },
                value = row.raw(headerMap, "userRemark")
            )) {
                is OptionalTextDecode.Value -> decoded.value
                is OptionalTextDecode.InvalidFlag -> {
                    rejectedRows += xlsxDiagnostic(worksheet.name, row.rowNumber, "备注状态无效")
                    return@forEach
                }
            }

            parsedRows += ImportedExpenseDraft(
                amount = amount,
                refundAmount = parseAmount(row.raw(headerMap, "refundAmount")) ?: 0.0,
                refundNote = row.raw(headerMap, "refundNote"),
                merchant = merchant,
                normalizedMerchant = normalizedMerchant,
                rawText = row.raw(headerMap, "rawText"),
                userRemark = userRemark,
                l1Category = category.l1,
                l2Category = category.l2,
                region = region,
                currencyCode = row.raw(headerMap, "currencyCode").ifBlank { currencyCode(region) },
                accountName = row.raw(headerMap, "accountName"),
                importEvidence = row.raw(headerMap, "importEvidence"),
                timestamp = timestamp,
                source = enumValueOrNull<SourceType>(row.raw(headerMap, "source")) ?: SourceType.XLSX,
                confidence = 0.95,
                userCorrected = row.raw(headerMap, "userCorrected").toBooleanStrictOrNull() ?: false,
                eventType = eventType,
                includedInSpending = row.raw(headerMap, "includedInSpending")
                    .toBooleanStrictOrNull() ?: eventType.includedInSpending,
                dedupGroupId = "portable-xlsx:${worksheet.path}:${row.rowNumber}:$normalizedMerchant:$timestamp:$amount",
                cnyRate = row.raw(headerMap, "cnyRate").toDoubleOrNull(),
                rateReferenceEpochDay = row.raw(headerMap, "rateReferenceEpochDay").toLongOrNull(),
                rateSource = row.raw(headerMap, "rateSource").takeIf(String::isNotBlank),
                rateStatus = row.raw(headerMap, "rateStatus").takeIf(String::isNotBlank)
            )
        }
        return TableImportParseResult(parsedRows, rejectedRows)
    }

    private fun parseSimpleRows(
        rows: List<SpreadsheetRow>,
        headerMap: Map<String, Int>,
        worksheet: WorksheetRef,
        sourceName: String
    ): TableImportParseResult {
        val parsedRows = mutableListOf<ImportedExpenseDraft>()
        val rejectedRows = mutableListOf<TableImportRowDiagnostic>()
        rows.forEach { row ->
            val timestamp = parseTimestamp(row.value(headerMap, "date")) ?: run {
                rejectedRows += xlsxDiagnostic(worksheet.name, row.rowNumber, "日期无效")
                return@forEach
            }
            val amount = parseAmount(row.value(headerMap, "amount")) ?: run {
                rejectedRows += xlsxDiagnostic(worksheet.name, row.rowNumber, "金额无效")
                return@forEach
            }
            val merchant = row.value(headerMap, "merchant")
            val note = row.value(headerMap, "note")
            val category = classifySimpleCategory(
                value = row.value(headerMap, "category"),
                merchant = merchant,
                note = note,
                amount = amount
            )
            val normalizedMerchant = MerchantNormalizer.normalize(merchant)

            parsedRows += ImportedExpenseDraft(
                amount = amount,
                merchant = merchant,
                normalizedMerchant = normalizedMerchant,
                rawText = note,
                userRemark = note.trim(),
                l1Category = category.l1,
                l2Category = category.l2,
                region = Region.CN,
                currencyCode = currencyCode(Region.CN),
                accountName = "",
                importEvidence = evidence(sourceName, worksheet.name, row.rowNumber),
                timestamp = timestamp,
                source = SourceType.XLSX,
                confidence = 0.85,
                eventType = EventType.EXPENSE,
                includedInSpending = true,
                dedupGroupId = "xlsx-simple:${worksheet.path}:${row.rowNumber}:$normalizedMerchant:$timestamp:$amount"
            )
        }
        return TableImportParseResult(parsedRows, rejectedRows)
    }

    private fun parseSuishoujiRows(
        rows: List<SpreadsheetRow>,
        headerMap: Map<String, Int>,
        worksheet: WorksheetRef,
        sourceName: String
    ): TableImportParseResult {
        val parsedRows = mutableListOf<ImportedExpenseDraft>()
        val rejectedRows = mutableListOf<TableImportRowDiagnostic>()
        rows.forEach { row ->
            val eventType = mapEventType(row.value(headerMap, "交易类型"))
            if (eventType == EventType.ABNORMAL) {
                rejectedRows += xlsxDiagnostic(worksheet.name, row.rowNumber, "交易类型无效")
                return@forEach
            }

            val timestamp = parseTimestamp(row.value(headerMap, "日期")) ?: run {
                rejectedRows += xlsxDiagnostic(worksheet.name, row.rowNumber, "日期无效")
                return@forEach
            }
            val amount = parseAmount(row.value(headerMap, "金额")) ?: run {
                rejectedRows += xlsxDiagnostic(worksheet.name, row.rowNumber, "金额无效")
                return@forEach
            }
            val primaryCategory = row.value(headerMap, "一级分类")
            val secondaryCategory = row.value(headerMap, "二级分类")
            val originalMerchant = row.value(headerMap, "商家")
            val merchant = firstNotBlank(
                originalMerchant,
                secondaryCategory,
                primaryCategory,
                "表格导入"
            )
            val note = row.value(headerMap, "备注")
            val currency = row.value(headerMap, "账户币种").uppercase()
            val region = mapRegion(currency)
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
            val normalizedMerchant = MerchantNormalizer.normalize(merchant)

            parsedRows += ImportedExpenseDraft(
                amount = amount,
                merchant = merchant,
                normalizedMerchant = normalizedMerchant,
                rawText = note,
                userRemark = note.trim(),
                l1Category = category.l1,
                l2Category = category.l2,
                region = region,
                currencyCode = currency.ifBlank { currencyCode(region) },
                accountName = row.value(headerMap, "账户1"),
                importEvidence = evidence(sourceName, worksheet.name, row.rowNumber),
                timestamp = timestamp,
                source = SourceType.XLSX,
                confidence = 0.85,
                eventType = eventType,
                includedInSpending = eventType.includedInSpending,
                dedupGroupId = "xlsx:${worksheet.path}:${row.rowNumber}:$normalizedMerchant:$timestamp:$amount"
            )
        }
        return TableImportParseResult(parsedRows, rejectedRows)
    }

    private fun workbookWorksheets(entries: Map<String, ByteArray>): List<WorksheetRef> {
        val workbookBytes = entries["xl/workbook.xml"] ?: return emptyList()
        val relationshipBytes = entries["xl/_rels/workbook.xml.rels"] ?: return emptyList()
        val targetsById = parseXml(relationshipBytes)
            .getElementsByTagNameNS("*", "Relationship")
            .asElements()
            .associate { relationship ->
                relationship.getAttribute("Id") to normalizeWorkbookTarget(relationship.getAttribute("Target"))
            }

        return parseXml(workbookBytes)
            .getElementsByTagNameNS("*", "sheet")
            .asElements()
            .mapNotNull { sheet ->
                val relationshipId = sheet.getAttributeNS(RELATIONSHIP_NAMESPACE, "id")
                    .ifBlank { sheet.getAttribute("r:id") }
                val path = targetsById[relationshipId] ?: return@mapNotNull null
                WorksheetRef(name = sheet.getAttribute("name").ifBlank { path.substringAfterLast('/') }, path = path)
            }
    }

    private fun normalizeWorkbookTarget(target: String): String {
        val normalizedTarget = target.replace('\\', '/')
        if (normalizedTarget.startsWith('/')) return normalizedTarget.removePrefix("/")
        return URI("xl/workbook.xml").resolve(normalizedTarget).normalize().path.removePrefix("/")
    }

    private fun parseRows(bytes: ByteArray, sharedStrings: List<String>): List<SpreadsheetRow> {
        val document = parseXml(bytes)
        return document.getElementsByTagNameNS("*", "row").asElements().mapIndexed { rowIndex, row ->
            val cells = row.getElementsByTagNameNS("*", "c").asElements().mapIndexedNotNull { cellIndex, cell ->
                val index = columnIndex(cell.getAttribute("r")).takeIf { it >= 0 } ?: cellIndex
                index to readCellValue(cell, sharedStrings)
            }.toMap()
            SpreadsheetRow(rowNumber = row.getAttribute("r").toIntOrNull() ?: rowIndex + 1, cells = cells)
        }
    }

    private fun readCellValue(cell: Element, sharedStrings: List<String>): String {
        val type = cell.getAttribute("t")
        val rawValue = cell.getElementsByTagNameNS("*", "v").item(0)?.textContent.orEmpty()
        return when (type) {
            "s" -> sharedStrings.getOrNull(rawValue.toIntOrNull() ?: -1).orEmpty()
            "inlineStr" -> cell.getElementsByTagNameNS("*", "t").asElements().joinToString("") { it.textContent }
            else -> rawValue
        }
    }

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val document = parseXml(bytes)
        return document.getElementsByTagNameNS("*", "si").asElements().map { si ->
            si.getElementsByTagNameNS("*", "t").asElements().joinToString("") { it.textContent }
        }
    }

    private fun unzip(bytes: ByteArray): Map<String, ByteArray> {
        val entries = linkedMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (!entry.isDirectory) entries[entry.name] = zip.readBytes()
                zip.closeEntry()
            }
        }
        return entries
    }

    private fun parseXml(bytes: ByteArray) = bytes.toString(Charsets.UTF_8)
        .removePrefix("\uFEFF")
        .trimStart()
        .let { xml ->
            DocumentBuilderFactory.newInstance().apply {
            require(!xml.contains("<!DOCTYPE", ignoreCase = true)) {
                "XLSX XML 不能包含 DOCTYPE"
            }
            isNamespaceAware = true
            isExpandEntityReferences = false
            setFeatureWhenSupported("http://apache.org/xml/features/disallow-doctype-decl", true)
            setFeatureWhenSupported("http://xml.org/sax/features/external-general-entities", false)
            setFeatureWhenSupported("http://xml.org/sax/features/external-parameter-entities", false)
            }.newDocumentBuilder().parse(ByteArrayInputStream(xml.toByteArray(Charsets.UTF_8)))
        }

    private fun DocumentBuilderFactory.setFeatureWhenSupported(name: String, value: Boolean) {
        try {
            setFeature(name, value)
        } catch (_: ParserConfigurationException) {
            // Android 的 XML 实现不统一支持这些特性；DOCTYPE 已在解析前显式拒绝。
        }
    }

    private fun columnIndex(cellReference: String): Int {
        val letters = cellReference.takeWhile { it.isLetter() }
        if (letters.isBlank()) return -1
        return letters.fold(0) { acc, char -> acc * 26 + (char.uppercaseChar() - 'A' + 1) } - 1
    }

    private fun parseTimestamp(value: String): Long? {
        val text = clean(value)
        val dateTime = runCatching { LocalDateTime.parse(text, dateTimeFormatter) }.getOrNull()
        if (dateTime != null) return dateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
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
        val l1 = when (clean(value).lowercase()) {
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

    private fun parseAmount(value: String): Double? =
        clean(value).replace("¥", "").replace("￥", "").replace(",", "").toDoubleOrNull()

    private fun mapEventType(value: String): EventType {
        val text = clean(value)
        return when {
            text.contains("支出") -> EventType.EXPENSE
            text.contains("收入") -> EventType.INCOME
            text.contains("退款") -> EventType.REFUND
            text.contains("还款") -> EventType.REPAYMENT
            text.contains("转账") || text.contains("余额变更") -> EventType.TRANSFER
            else -> EventType.ABNORMAL
        }
    }

    private fun mapRegion(currency: String): Region = when (clean(currency).uppercase()) {
        "USD", "美元" -> Region.US
        "HKD", "港币" -> Region.HK
        else -> Region.CN
    }

    private fun currencyCode(region: Region): String = when (region) {
        Region.US -> "USD"
        Region.HK -> "HKD"
        Region.CN -> "CNY"
    }

    private fun SpreadsheetRow.raw(headerMap: Map<String, Int>, header: String): String =
        cells[headerMap[header] ?: -1].orEmpty()

    private fun SpreadsheetRow.value(headerMap: Map<String, Int>, header: String): String =
        clean(raw(headerMap, header))

    private fun firstNotBlank(vararg values: String): String =
        values.firstOrNull { clean(it).isNotBlank() }?.let(::clean).orEmpty()

    private fun normalizeHeader(value: String): String = clean(value.removePrefix("\uFEFF"))

    private fun evidence(sourceName: String, sheetName: String, rowNumber: Int): String =
        "$sourceName / $sheetName / 第 $rowNumber 行"

    private inline fun <reified T> enumValueOrNull(value: String): T? =
        runCatching { if (T::class == L1Category::class) L1Category.valueOf(value.trim()) as T
        else T::class.java.enumConstants.first { (it as Enum<*>).name == value.trim() } }.getOrNull()

    private fun clean(value: String): String = value.trim().replace(Regex("\\s+"), " ")

    private fun xlsxDiagnostic(sheetName: String, rowNumber: Int, reason: String): TableImportRowDiagnostic =
        TableImportRowDiagnostic(
            fileType = "XLSX",
            sheetName = sheetName,
            rowNumber = rowNumber,
            reason = reason
        )

    private fun org.w3c.dom.NodeList.asElements(): List<Element> =
        (0 until length).mapNotNull { item(it).takeIf { node -> node.nodeType == Node.ELEMENT_NODE } as? Element }

    private data class WorksheetRef(val name: String, val path: String)

    private data class SpreadsheetRow(val rowNumber: Int, val cells: Map<Int, String>)
}
