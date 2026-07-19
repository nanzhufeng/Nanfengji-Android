package com.nanzhufeng.expensecapture.data.importexport

import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import com.nanzhufeng.expensecapture.domain.ledger.mutation.ImportedExpenseDraft
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class UnmatchedRefundReportItem(
    val timestamp: Long,
    val merchant: String,
    val amount: Double,
    val category: String,
    val note: String
)

/** 表格导入被拒绝的原始行，供导入报告解释而不是静默丢弃。 */
data class TableImportRowDiagnostic(
    val fileType: String,
    val sheetName: String,
    val rowNumber: Int,
    val reason: String
)

data class TableImportParseResult(
    val rows: List<ImportedExpenseDraft>,
    val rejectedRows: List<TableImportRowDiagnostic> = emptyList()
)

data class ImageCandidateDecisionDiagnostic(
    val groupId: String,
    val status: String,
    val candidateCount: Int,
    val selectedSource: String = "",
    val selectedPosition: String = "",
    val reason: String,
    /** 可供人工复核的原始 OCR 候选；为空时仍必须保留该未决组。 */
    val candidates: List<ImageImportReviewCandidate> = emptyList()
)

data class ImageImportDiagnostic(
    val index: Int,
    val candidateCount: Int,
    val recognizedLineCount: Int,
    val parsedCount: Int,
    val message: String,
    val recognizedTextPreview: String,
    val parsedPreview: String,
    val recognizedLedgerMonth: Int? = null,
    val recognizedLedgerTotal: Double? = null,
    val recognizedLedgerCount: Int? = null,
    val candidateDecisions: List<ImageCandidateDecisionDiagnostic> = emptyList()
)

data class ImportReport(
    val changedCount: Int,
    val parsedCount: Int,
    val unmatchedRefunds: List<UnmatchedRefundReportItem> = emptyList(),
    val message: String = "",
    val recognizedTextPreview: String = "",
    val failedCount: Int = 0,
    val imageDiagnostics: List<ImageImportDiagnostic> = emptyList(),
    val pendingImageEvents: List<ParsedExpenseEvent> = emptyList(),
    /** 每图保留的解析行，用于逐图日对账；不等同于最终待写入的去重事件集。 */
    val imageReviewEntries: List<ImageImportReviewEntry> = emptyList(),
    val imageDayEvidence: List<ImageImportDayEvidence> = emptyList(),
    val imageReconciliationSummary: String = "",
    val imageReconciliationBlockingReason: String = "",
    val validatedImageMonthKeys: Set<String> = emptySet(),
    val validatedImageDayKeys: Set<String> = emptySet(),
    val imageOutcomes: List<ImageImportOutcome> = emptyList(),
    val tableRejectedRows: List<TableImportRowDiagnostic> = emptyList()
) {
    val unmatchedRefundCount: Int = unmatchedRefunds.size
    val tableRejectedCount: Int = tableRejectedRows.size
    val unresolvedImageCandidateCount: Int
        get() = imageDiagnostics.sumOf { diagnostic ->
            diagnostic.candidateDecisions.count { it.status == "UNRESOLVED" }
        }
    val imageImportedCount: Int
        get() = imageOutcomes.countFor(ImageImportOutcomeKind.IMPORTED)
    val imageDuplicateCount: Int
        get() = imageOutcomes.countFor(ImageImportOutcomeKind.DUPLICATE)
    val imageReviewCount: Int
        get() = ImageImportReviewSourceFactory.actionableReviewCount(this)
    val imageRetryableFailureCount: Int
        get() = imageOutcomes.countFor(ImageImportOutcomeKind.RETRYABLE_FAILURE)
    val imageIgnoredCount: Int
        get() = imageOutcomes.countFor(ImageImportOutcomeKind.IGNORED)
    val isCompletedImageReviewReport: Boolean
        get() = pendingImageEvents.isEmpty() &&
            imageReviewEntries.isEmpty() &&
            imageOutcomes.none {
                it.kind == ImageImportOutcomeKind.REQUIRES_REVIEW ||
                    it.kind == ImageImportOutcomeKind.RETRYABLE_FAILURE
            } &&
            (message.startsWith("图片处理完成：") || message.startsWith("图片对账修复完成："))
    val hasImageReviewWork: Boolean
        get() = imageReviewCount > 0 || imageRetryableFailureCount > 0
    /** 仅供人工复核完成后的剩余事件提交；普通图片导入不再使用整批确认门禁。 */
    val canConfirmImageImport: Boolean = pendingImageEvents.isNotEmpty()
    val canReplaceExistingImageMonths: Boolean
        get() {
            if (pendingImageEvents.isEmpty() || validatedImageMonthKeys.isEmpty()) return false
            val zone = ZoneId.systemDefault()
            val eventMonthKeys = pendingImageEvents.map { event ->
                val date = Instant.ofEpochMilli(event.timestamp).atZone(zone).toLocalDate()
                "%04d-%02d".format(date.year, date.monthValue)
            }.toSet()
            return eventMonthKeys == validatedImageMonthKeys
        }
    val canReplaceExistingImageDays: Boolean
        get() {
            if (pendingImageEvents.isEmpty() || validatedImageDayKeys.isEmpty()) return false
            val zone = ZoneId.systemDefault()
            val eventDayKeys = pendingImageEvents.map { event ->
                Instant.ofEpochMilli(event.timestamp).atZone(zone).toLocalDate().toString()
            }.toSet()
            return validatedImageDayKeys.all(eventDayKeys::contains)
        }

    fun toastMessage(): String {
        if (message.isNotBlank()) return message
        return if (unmatchedRefundCount > 0) {
            "已导入/更新 $changedCount 条，未匹配退款 $unmatchedRefundCount 条"
        } else {
            "已导入/更新 $changedCount 条记录"
        }
    }

    companion object {
        fun mergeImageImportResults(reports: List<ImportReport>): ImportReport {
            val nonEmpty = reports.filter { it.imageOutcomes.isNotEmpty() || it.imageDiagnostics.isNotEmpty() }
            if (nonEmpty.isEmpty()) return reports.lastOrNull() ?: ImportReport(0, 0)
            val outcomes = nonEmpty.flatMap(ImportReport::imageOutcomes)
            val imported = outcomes.countFor(ImageImportOutcomeKind.IMPORTED)
            val duplicates = outcomes.countFor(ImageImportOutcomeKind.DUPLICATE)
            val reviews = outcomes.countFor(ImageImportOutcomeKind.REQUIRES_REVIEW)
            val failures = outcomes.countFor(ImageImportOutcomeKind.RETRYABLE_FAILURE)
            val ignored = outcomes.countFor(ImageImportOutcomeKind.IGNORED)
            return ImportReport(
                changedCount = nonEmpty.sumOf { it.changedCount },
                parsedCount = nonEmpty.sumOf { it.parsedCount },
                message = "图片处理汇总：已入账 $imported 条，重复 $duplicates 条，待复核 $reviews 项，识别失败 $failures 张，已忽略 $ignored 张",
                recognizedTextPreview = nonEmpty.lastOrNull { it.recognizedTextPreview.isNotBlank() }
                    ?.recognizedTextPreview.orEmpty(),
                failedCount = failures,
                imageDiagnostics = nonEmpty.flatMap(ImportReport::imageDiagnostics),
                pendingImageEvents = emptyList(),
                imageReviewEntries = nonEmpty.flatMap(ImportReport::imageReviewEntries),
                imageDayEvidence = nonEmpty.flatMap(ImportReport::imageDayEvidence),
                imageReconciliationSummary = nonEmpty.map(ImportReport::imageReconciliationSummary)
                    .filter(String::isNotBlank)
                    .distinct()
                    .joinToString("\n\n"),
                imageReconciliationBlockingReason = "",
                validatedImageMonthKeys = emptySet(),
                validatedImageDayKeys = emptySet(),
                imageOutcomes = outcomes
            )
        }

        fun combineImageReports(reports: List<ImportReport>): ImportReport {
            if (reports.isEmpty()) {
                return ImportReport(
                    changedCount = 0,
                    parsedCount = 0,
                    message = "未选择图片"
                )
            }
            val successCount = reports.count { it.parsedCount > 0 }
            val failedCount = reports.sumOf { report ->
                report.imageOutcomes
                    .filter { it.kind == ImageImportOutcomeKind.RETRYABLE_FAILURE }
                    .sumOf { it.count }
                    .coerceAtLeast(report.failedCount)
            }
            val changedCount = reports.sumOf { it.changedCount }
            val rawParsedCount = reports.sumOf { it.parsedCount }
            val baseImageDiagnostics = reports.flatMap { it.imageDiagnostics }
            val imageReviewEntries = reports.flatMap { it.imageReviewEntries }
            val imageDayEvidence = reports.flatMap { it.imageDayEvidence }
                .distinctBy { evidence ->
                    listOf(
                        evidence.imageIndex,
                        evidence.date,
                        evidence.expectedCents,
                        evidence.parsedCents,
                        evidence.parsedCount
                    ).joinToString(":")
                }
            val mergedImageEvents = reports.mergeOverlappingLedgerReports()
            val recognizedMonthTotals = baseImageDiagnostics.mapNotNull { diagnostic ->
                val month = diagnostic.recognizedLedgerMonth ?: return@mapNotNull null
                val total = diagnostic.recognizedLedgerTotal ?: return@mapNotNull null
                month to amountCents(total)
            }.groupBy(Pair<Int, Long>::first)
                .mapValues { (_, totals) -> totals.maxOf { it.second } }
            val pendingImageEvents = mergedImageEvents
                .filterNot { candidate ->
                    val month = Instant.ofEpochMilli(candidate.timestamp).atZone(ZoneId.systemDefault()).monthValue
                    val recognizedTotal = recognizedMonthTotals[month] ?: return@filterNot false
                    amountCents(candidate.amount) > recognizedTotal &&
                        mergedImageEvents.any { other ->
                            candidate !== other &&
                                candidate.timestamp / 60_000L == other.timestamp / 60_000L &&
                                candidate.isLikelyOcrPrefixedAmountOf(other) &&
                                candidate.hasLikelySameOcrMerchantAs(other)
                        }
                }
                .dedupePendingImageEvents()
                .reconcileWithTrustedDayEvidence(imageDayEvidence)
            val parsedCount = if (pendingImageEvents.isNotEmpty()) pendingImageEvents.size else rawParsedCount
            val reconciliationAdvisory = buildImageReconciliationBlockingReason(pendingImageEvents, baseImageDiagnostics)
            val reconciliationReviewReasons = reconciliationAdvisory.lineSequence()
                .map(String::trim)
                .filter(String::isNotBlank)
                .filterNot { it.startsWith("候选证据不足或冲突未决") }
                .toList()
            val baseOutcomes = reports.flatMap(ImportReport::imageOutcomes)
            val reconciliationTargets = reconciliationReviewReasons.mapIndexedNotNull { reasonIndex, reason ->
                val month = Regex("^(\\d{1,2})月").find(reason)?.groupValues?.get(1)?.toIntOrNull()
                val diagnostic = baseImageDiagnostics.firstOrNull { it.recognizedLedgerMonth == month }
                    ?: baseImageDiagnostics.firstOrNull()
                    ?: return@mapIndexedNotNull null
                val evidenceId = baseOutcomes.firstOrNull { it.imageIndex == diagnostic.index }?.evidenceId
                Triple(diagnostic.index, reasonIndex, ImageImportOutcome(
                    imageIndex = diagnostic.index,
                    kind = ImageImportOutcomeKind.REQUIRES_REVIEW,
                    reason = reason,
                    evidenceId = evidenceId
                ))
            }
            val imageDiagnostics = baseImageDiagnostics.map { diagnostic ->
                val extra = reconciliationTargets
                    .filter { it.first == diagnostic.index }
                    .map { (_, reasonIndex, outcome) ->
                        ImageCandidateDecisionDiagnostic(
                            groupId = "image:${diagnostic.index}:reconciliation:$reasonIndex",
                            status = "UNRESOLVED",
                            candidateCount = 0,
                            reason = outcome.reason
                        )
                    }
                diagnostic.copy(candidateDecisions = diagnostic.candidateDecisions + extra)
            }
            val outcomes = baseOutcomes + reconciliationTargets.map { it.third }
            val failurePreview = reports.firstOrNull { it.parsedCount == 0 && it.recognizedTextPreview.isNotBlank() }
                ?.recognizedTextPreview
                ?: reports.lastOrNull { it.recognizedTextPreview.isNotBlank() }?.recognizedTextPreview.orEmpty()
            val reviewCount = outcomes.filter { it.kind == ImageImportOutcomeKind.REQUIRES_REVIEW }.sumOf { it.count }
                .coerceAtLeast(imageDiagnostics.sumOf { it.candidateDecisions.count { decision -> decision.status == "UNRESOLVED" } })
            val message = if (pendingImageEvents.isNotEmpty()) {
                "批量图片解析完成：可直接处理 ${pendingImageEvents.size} 条，待复核 $reviewCount 项，识别失败 $failedCount 张"
            } else {
                "批量图片处理完成：识别成功 $successCount 张，待复核 $reviewCount 项，识别失败 $failedCount 张"
            }
            val summary = buildImageReconciliationSummary(pendingImageEvents, imageDiagnostics)
                .appendAdvisory(reconciliationAdvisory)
            return ImportReport(
                changedCount = changedCount,
                parsedCount = parsedCount,
                failedCount = failedCount,
                message = message,
                recognizedTextPreview = failurePreview,
                imageDiagnostics = imageDiagnostics,
                pendingImageEvents = pendingImageEvents,
                imageReviewEntries = imageReviewEntries,
                imageDayEvidence = imageDayEvidence,
                imageReconciliationSummary = summary,
                imageReconciliationBlockingReason = "",
                validatedImageMonthKeys = emptySet(),
                validatedImageDayKeys = emptySet(),
                imageOutcomes = outcomes
            )
        }

        fun buildValidatedImageMonthKeys(
            events: List<ParsedExpenseEvent>,
            diagnostics: List<ImageImportDiagnostic>
        ): Set<String> {
            if (events.isEmpty()) return emptySet()
            val summariesByMonth = diagnostics.recognizedLedgerSummaries()
                .filter { it.month != null }
                .groupBy { it.month!! }
            if (summariesByMonth.isEmpty()) return emptySet()
            val zone = ZoneId.systemDefault()
            val eventsByYearMonth = events.groupBy { event ->
                val date = Instant.ofEpochMilli(event.timestamp).atZone(zone).toLocalDate()
                "%04d-%02d".format(date.year, date.monthValue)
            }
            return summariesByMonth.mapNotNull { (month, summaries) ->
                val distinctSources = summaries.distinctBy { amountCents(it.totalAmount) to it.entryCount }
                if (distinctSources.size != 1) return@mapNotNull null
                val matchingGroups = eventsByYearMonth.filterKeys { it.endsWith("-%02d".format(month)) }
                if (matchingGroups.size != 1) return@mapNotNull null
                val (monthKey, monthEvents) = matchingGroups.entries.single()
                val source = distinctSources.single()
                val amountMatches = kotlin.math.abs(
                    amountCents(source.totalAmount) - monthEvents.sumOf { amountCents(it.amount) }
                ) <= 1L
                val countMatches = source.entryCount?.let { it == monthEvents.size } ?: true
                monthKey.takeIf { amountMatches && countMatches }
            }.toSet()
        }

        fun buildImageReconciliationBlockingReason(
            events: List<ParsedExpenseEvent>,
            diagnostics: List<ImageImportDiagnostic>
        ): String {
            val reasons = mutableListOf<String>()
            val unresolvedCount = diagnostics.sumOf { diagnostic ->
                diagnostic.candidateDecisions.count { it.status == "UNRESOLVED" }
            }
            if (unresolvedCount > 0) reasons += "候选证据不足或冲突未决：$unresolvedCount 组"
            if (events.isEmpty()) return reasons.joinToString("\n")
            val summaries = diagnostics.recognizedLedgerSummaries()
            if (summaries.isEmpty()) return reasons.joinToString("\n")
            val zone = ZoneId.systemDefault()
            val eventsByMonth = events.groupBy { event ->
                Instant.ofEpochMilli(event.timestamp).atZone(zone).monthValue
            }
            summaries.filter { it.month != null }
                .groupBy { it.month!! }
                .toSortedMap()
                .forEach { (month, monthSummaries) ->
                    val distinctSourceValues = monthSummaries.distinctBy {
                        amountCents(it.totalAmount) to it.entryCount
                    }
                    if (distinctSourceValues.size > 1) {
                        reasons += "${month}月原图汇总识别不一致，请重新识别该月顶部"
                        return@forEach
                    }
                    val source = distinctSourceValues.single()
                    val parsedEvents = eventsByMonth[month].orEmpty()
                    val parsedTotal = parsedEvents.sumOf { amountCents(it.amount) }
                    val sourceTotal = amountCents(source.totalAmount)
                    val countMismatch = source.entryCount?.let { it != parsedEvents.size } ?: false
                    val amountMismatch = kotlin.math.abs(sourceTotal - parsedTotal) > 1L
                    if (countMismatch || amountMismatch) {
                        reasons += buildString {
                            append("${month}月对账未通过：原图")
                            source.entryCount?.let { append("$it 条/") }
                            append("¥${formatAmount(source.totalAmount)}，解析${parsedEvents.size} 条/¥${formatAmount(parsedTotal / 100.0)}")
                            append("，差额¥${formatAmount(kotlin.math.abs(sourceTotal - parsedTotal) / 100.0)}")
                        }
                    }
                }

            val monthless = summaries.filter { it.month == null }.distinctBy {
                amountCents(it.totalAmount) to it.entryCount
            }
            if (summaries.none { it.month != null } && monthless.size == 1) {
                val source = monthless.single()
                val parsedTotal = events.sumOf { amountCents(it.amount) }
                val countMismatch = source.entryCount?.let { it != events.size } ?: false
                val amountMismatch = kotlin.math.abs(amountCents(source.totalAmount) - parsedTotal) > 1L
                if (countMismatch || amountMismatch) {
                    reasons += "整批对账未通过：原图¥${formatAmount(source.totalAmount)}，解析${events.size} 条/¥${formatAmount(parsedTotal / 100.0)}"
                }
            }
            return reasons.joinToString("\n")
        }

        fun buildImageReconciliationSummary(
            events: List<ParsedExpenseEvent>,
            diagnostics: List<ImageImportDiagnostic> = emptyList()
        ): String {
            if (events.isEmpty()) return ""
            val zone = ZoneId.systemDefault()
            val monthFormatter = DateTimeFormatter.ofPattern("yyyy-MM")
            val dayFormatter = DateTimeFormatter.ofPattern("MM-dd")
            val parsedTotal = events.sumOf { it.amount }
            val sourceSummaries = diagnostics.recognizedLedgerSummaries()
            val monthLines = events
                .groupBy { event -> Instant.ofEpochMilli(event.timestamp).atZone(zone).toLocalDate().withDayOfMonth(1) }
                .toSortedMap(compareByDescending { it })
                .map { (month, monthEvents) ->
                    val total = monthEvents.sumOf { it.amount }
                    "${month.format(monthFormatter)}：${monthEvents.size} 条，¥${formatAmount(total)}"
                }
            val dayLines = events
                .groupBy { event -> Instant.ofEpochMilli(event.timestamp).atZone(zone).toLocalDate() }
                .toSortedMap(compareByDescending { it })
                .entries
                .take(8)
                .map { (date, dayEvents) ->
                    val total = dayEvents.sumOf { it.amount }
                    "${date.format(dayFormatter)}：${dayEvents.size} 条，¥${formatAmount(total)}"
                }
            val dirtyNoteCount = events.count { it.rawText.hasImageRemarkNoise() || it.merchant.hasImageRemarkNoise() }
            return buildString {
                appendLine("对账诊断")
                appendLine("按月合计：${monthLines.joinToString("；")}")
                appendLine("按日合计：${dayLines.joinToString("；")}")
                appendSourceSummary(sourceSummaries, events, parsedTotal)
                append("疑似备注污染 $dirtyNoteCount 条")
            }
        }

        fun extractRecognizedLedgerSummary(texts: List<String>): RecognizedLedgerSummary? {
            val summaries = texts
                .mapNotNull(::extractRecognizedLedgerSummary)
            if (summaries.isEmpty()) return null

            return summaries
                .groupingBy { summary ->
                    Triple(
                        summary.month,
                        amountCents(summary.totalAmount),
                        summary.entryCount
                    )
                }
                .eachCount()
                .maxWithOrNull(
                    compareBy<Map.Entry<Triple<Int?, Long, Int?>, Int>> { it.value }
                        .thenBy { it.key.third != null }
                        .thenBy { it.key.first != null }
                )
                ?.key
                ?.let { (month, totalCents, entryCount) ->
                    RecognizedLedgerSummary(
                        month = month,
                        totalAmount = totalCents / 100.0,
                        entryCount = entryCount
                    )
                }
        }

        fun extractRecognizedLedgerSummary(text: String): RecognizedLedgerSummary? {
            val lines = text.lines()
                .map { it.trim().normalizeLedgerSummaryDigits() }
                .filter { it.isNotBlank() }
            if (lines.isEmpty()) return null
            val countMatch = lines.withIndex()
                .firstNotNullOfOrNull { (index, line) ->
                    ledgerCountRegex.find(line)?.let { match ->
                        index to match.groupValues[1].toIntOrNull()
                    }
                }
            val countIndex = countMatch?.first ?: return null
            val monthMatch = lines.withIndex()
                .filter { (index, _) -> index < countIndex }
                .firstNotNullOfOrNull { (index, line) ->
                    ledgerMonthHeaderRegex.matchEntire(line)?.groupValues?.get(1)?.toIntOrNull()?.let { month ->
                        index to month
                    }
                }
                ?: return null
            val monthIndex = monthMatch.first
            val month = monthMatch.second
            val amountBeforeCount = lines.withIndex()
                .filter { (index, line) ->
                    index in (monthIndex + 1)..countIndex && line.containsLedgerCurrencyAmount()
                }
                .flatMap { (index, line) -> line.extractLedgerAmounts().map { index to it } }
                .filter { (_, amount) -> amount > 0.0 }
                .maxByOrNull { (index, _) -> index }
            val amount = amountBeforeCount?.second ?: return null
            return RecognizedLedgerSummary(
                month = month,
                totalAmount = amount,
                entryCount = countMatch?.second
            )
        }

        private fun formatAmount(amount: Double): String =
            "%,.2f".format(Locale.CHINA, amount)

        private fun String.appendAdvisory(advisory: String): String = when {
            advisory.isBlank() -> this
            isBlank() -> "对账提醒（不影响可信明细入账）\n$advisory"
            else -> "$this\n对账提醒（不影响可信明细入账）\n$advisory"
        }

        private fun StringBuilder.appendSourceSummary(
            sourceSummaries: List<RecognizedLedgerSummary>,
            events: List<ParsedExpenseEvent>,
            parsedTotal: Double
        ) {
            if (sourceSummaries.isEmpty()) return
            if (sourceSummaries.size == 1) {
                val source = sourceSummaries.first()
                appendLine(
                    "原图合计：¥${formatAmount(source.totalAmount)}" +
                        source.entryCount.textOrBlank { "，$it 条" } +
                        source.month.textOrBlank { "（${it}月）" }
                )
                appendLine("解析合计：¥${formatAmount(parsedTotal)}，${events.size} 条")
                source.entryCount?.let { sourceCount ->
                    if (sourceCount != events.size) {
                        appendLine("条数差异：原图 $sourceCount 条，解析 ${events.size} 条")
                    }
                }
                appendLine("差额：¥${formatAmount(kotlin.math.abs(source.totalAmount - parsedTotal))}")
                return
            }
            appendLine(
                "原图合计：" + sourceSummaries.joinToString("；") { source ->
                    source.month.textOrBlank { "${it}月 " } +
                        "¥${formatAmount(source.totalAmount)}" +
                        source.entryCount.textOrBlank { "，$it 条" }
                }
            )
            appendLine("解析合计：¥${formatAmount(parsedTotal)}，${events.size} 条")
            val zone = ZoneId.systemDefault()
            val eventsByMonth = events.groupBy { event ->
                Instant.ofEpochMilli(event.timestamp).atZone(zone).monthValue
            }
            appendLine(
                "月份差额：" + sourceSummaries.joinToString("；") { source ->
                    val parsedEvents = source.month?.let { eventsByMonth[it].orEmpty() } ?: events
                    val sourceLabel = source.month.textOrBlank { "${it}月 " }
                    val parsedMonthTotal = parsedEvents.sumOf { it.amount }
                    sourceLabel +
                        "原图¥${formatAmount(source.totalAmount)}，" +
                        "解析¥${formatAmount(parsedMonthTotal)}，" +
                        "差额¥${formatAmount(kotlin.math.abs(source.totalAmount - parsedMonthTotal))}"
                }
            )
            appendLine(
                "月份条数：" + sourceSummaries.joinToString("；") { source ->
                    val parsedEvents = source.month?.let { eventsByMonth[it].orEmpty() } ?: events
                    val sourceLabel = source.month.textOrBlank { "${it}月 " }
                    sourceLabel +
                        source.entryCount.textOrBlank { "原图 $it 条，" } +
                        "解析 ${parsedEvents.size} 条"
                }
            )
        }

        private fun ImageImportDiagnostic.toRecognizedLedgerSummary(): RecognizedLedgerSummary? {
            val total = recognizedLedgerTotal ?: return null
            return RecognizedLedgerSummary(
                month = recognizedLedgerMonth,
                totalAmount = total,
                entryCount = recognizedLedgerCount
            )
        }

        private fun List<ImageImportDiagnostic>.recognizedLedgerSummaries(): List<RecognizedLedgerSummary> =
            mapNotNull { diagnostic ->
                diagnostic.toRecognizedLedgerSummary()
                    ?: extractRecognizedLedgerSummary(diagnostic.recognizedTextPreview)
            }.distinctBy { summary ->
                listOf(
                    summary.month?.toString().orEmpty(),
                    amountCents(summary.totalAmount).toString(),
                    summary.entryCount?.toString().orEmpty()
                ).joinToString("|")
            }

        private fun List<ImportReport>.mergeOverlappingLedgerReports(): List<ParsedExpenseEvent> {
            data class IndexedReport(val index: Int, val report: ImportReport)
            fun ImportReport.signature(): Pair<Int, Long>? =
                imageDiagnostics.mapNotNull { diagnostic ->
                    val month = diagnostic.recognizedLedgerMonth ?: return@mapNotNull null
                    val total = diagnostic.recognizedLedgerTotal ?: return@mapNotNull null
                    month to amountCents(total)
                }.distinct().singleOrNull()

            fun ParsedExpenseEvent.overlapKey(): String =
                listOf(timestamp / 60_000L, amountCents(amount)).joinToString(":")

            val indexedReports = withIndex().map { IndexedReport(it.index, it.value) }
            val signaturesByIndex = indexedReports.associate { indexed ->
                indexed.index to indexed.report.signature()
            }
            val signedEvents = signaturesByIndex.values.filterNotNull().distinct().associateWith { signature ->
                indexedReports
                    .filter { indexed -> signaturesByIndex[indexed.index] == signature }
                    .flatMap { indexed -> indexed.report.pendingImageEvents }
            }
            val grouped = indexedReports.groupBy { indexed ->
                val direct = signaturesByIndex[indexed.index]
                if (direct != null) return@groupBy "ledger:${direct.first}:${direct.second}"

                val events = indexed.report.pendingImageEvents
                val eventMonths = events.map { event ->
                    Instant.ofEpochMilli(event.timestamp).atZone(ZoneId.systemDefault()).monthValue
                }.toSet()
                val eventKeys = events.map { it.overlapKey() }
                val inferred = signedEvents.entries
                    .filter { (signature, _) -> signature.first in eventMonths }
                    .map { (signature, candidates) ->
                        val candidateKeys = candidates.map { it.overlapKey() }.toSet()
                        signature to eventKeys.count { it in candidateKeys }
                    }
                    .filter { (_, overlapCount) -> overlapCount >= 3 }
                    .maxByOrNull { (_, overlapCount) -> overlapCount }
                    ?.first
                inferred?.let { "ledger:${it.first}:${it.second}" }
                    ?: "report:${indexed.index}"
            }
            return grouped.values.flatMap { sameLedgerReports ->
                if (sameLedgerReports.size == 1) {
                    return@flatMap sameLedgerReports.single().report.pendingImageEvents
                }
                val eventLists = sameLedgerReports.map { it.report.pendingImageEvents }
                val keys = eventLists.flatten().map { it.overlapKey() }.distinct()
                keys.flatMap { key ->
                    val occurrencesByReport = eventLists.map { events ->
                        events.filter { event -> event.overlapKey() == key }
                    }
                    val maximumCount = occurrencesByReport.maxOfOrNull { it.size } ?: 0
                    occurrencesByReport
                        .filter { it.size == maximumCount }
                        .maxWithOrNull(
                            compareBy<List<ParsedExpenseEvent>> { events -> events.sumOf { it.confidence } }
                                .thenBy { events ->
                                    events.sumOf { event -> event.merchant.count(Char::isLetterOrDigit) }
                                }
                        )
                        .orEmpty()
                }
            }
        }

        /**
         * Reconciliation keeps every source image separate; confirmation receives only this
         * canonical list. The identity rule is deliberately not amount-only.
         */
        fun canonicalizeReviewedImageEvents(events: List<ParsedExpenseEvent>): List<ParsedExpenseEvent> =
            events.dedupePendingImageEvents()

        private fun List<ParsedExpenseEvent>.dedupePendingImageEvents(): List<ParsedExpenseEvent> =
            groupBy { event ->
                listOf(
                    event.timestamp / 60_000L,
                    amountCents(event.amount)
                ).joinToString(":")
            }
                .values
                .flatMap { sameMinuteAmountEvents ->
                    val merchantClusters = mutableListOf<MutableList<ParsedExpenseEvent>>()
                    sameMinuteAmountEvents.forEach { event ->
                        val cluster = merchantClusters.firstOrNull { variants ->
                            variants.any { variant -> event.hasLikelySameOcrMerchantAs(variant) }
                        }
                        if (cluster != null) cluster += event else merchantClusters += mutableListOf(event)
                    }
                    merchantClusters.map { variants ->
                        variants.maxWith(
                            compareBy<ParsedExpenseEvent> { it.confidence }
                                .thenBy { it.merchant.count { char -> char.isLetterOrDigit() } }
                                .thenBy { it.rawText.count { char -> char.isLetterOrDigit() } }
                        )
                    }
                }
                .sortedByDescending { it.timestamp }

        private fun List<ParsedExpenseEvent>.reconcileWithTrustedDayEvidence(
            evidence: List<ImageImportDayEvidence>
        ): List<ParsedExpenseEvent> {
            if (isEmpty() || evidence.isEmpty()) return this
            val trustedTotals = evidence.groupBy(ImageImportDayEvidence::date)
                .mapNotNull { (date, dayEvidence) ->
                    dayEvidence.map(ImageImportDayEvidence::expectedCents)
                        .distinct()
                        .singleOrNull()
                        ?.let { date to it }
                }
                .toMap()
            if (trustedTotals.isEmpty()) return this
            val zoneId = ZoneId.systemDefault()
            return groupBy { event ->
                Instant.ofEpochMilli(event.timestamp).atZone(zoneId).toLocalDate()
            }.flatMap { (date, dayEvents) ->
                val target = trustedTotals[date] ?: return@flatMap dayEvents
                val actual = dayEvents.sumOf { amountCents(it.amount) }
                if (actual <= target) return@flatMap dayEvents
                chooseBestEventsForDayTotal(dayEvents, target) ?: dayEvents
            }.sortedByDescending(ParsedExpenseEvent::timestamp)
        }

        private fun chooseBestEventsForDayTotal(
            events: List<ParsedExpenseEvent>,
            target: Long
        ): List<ParsedExpenseEvent>? {
            if (events.isEmpty() || events.size > 40 || target <= 0L) return null
            data class Choice(val indexes: List<Int>, val score: Int)
            val bestBySum = mutableMapOf<Long, Choice>(0L to Choice(emptyList(), 0))
            events.forEachIndexed { index, event ->
                val amount = amountCents(event.amount)
                if (amount <= 0L || amount > target) return@forEachIndexed
                val additions = bestBySum.mapNotNull { (sum, choice) ->
                    val next = sum + amount
                    if (next > target) return@mapNotNull null
                    next to Choice(
                        indexes = choice.indexes + index,
                        score = choice.score + event.dayReconciliationQualityScore()
                    )
                }
                additions.forEach { (sum, choice) ->
                    val existing = bestBySum[sum]
                    if (existing == null || choice.score > existing.score) bestBySum[sum] = choice
                }
            }
            val choice = bestBySum[target]?.takeIf { it.indexes.isNotEmpty() } ?: return null
            return choice.indexes.map(events::get)
        }

        private fun ParsedExpenseEvent.dayReconciliationQualityScore(): Int {
            val readableChars = merchant.count(Char::isLetterOrDigit).coerceAtMost(24)
            val automaticPenalty = if (merchant.contains("自动记账") || merchant.contains("识别残片")) 180 else 0
            val genericPenalty = if (normalizedMerchant.isBlank() || merchant == "图片识别消费") 240 else 0
            return (confidence * 1_000).toInt() + readableChars * 3 - automaticPenalty - genericPenalty
        }

        private fun ParsedExpenseEvent.isLikelyOcrPrefixedAmountOf(other: ParsedExpenseEvent): Boolean {
            val candidateCents = amountCents(amount)
            val otherCents = amountCents(other.amount)
            if (candidateCents <= otherCents || otherCents <= 0L) return false
            if (candidateCents < otherCents * 5L) return false
            val candidateDigits = candidateCents.toString()
            val otherDigits = otherCents.toString()
            return candidateDigits.length == otherDigits.length + 1 && candidateDigits.endsWith(otherDigits)
        }

        private fun ParsedExpenseEvent.hasLikelySameOcrMerchantAs(other: ParsedExpenseEvent): Boolean {
            val first = normalizedMerchant.ifBlank { merchant }.filter { it.isLetterOrDigit() }
            val second = other.normalizedMerchant.ifBlank { other.merchant }.filter { it.isLetterOrDigit() }
            if (first == second) return true
            if (minOf(first.length, second.length) < 4) return false
            if (first.contains(second) || second.contains(first)) return true
            return first.isAtMostOneEditFrom(second)
        }

        private fun String.isAtMostOneEditFrom(other: String): Boolean {
            if (kotlin.math.abs(length - other.length) > 1) return false
            val shorter = if (length <= other.length) this else other
            val longer = if (length <= other.length) other else this
            var shortIndex = 0
            var longIndex = 0
            var edits = 0
            while (shortIndex < shorter.length && longIndex < longer.length) {
                if (shorter[shortIndex] == longer[longIndex]) {
                    shortIndex++
                    longIndex++
                } else {
                    edits++
                    if (edits > 1) return false
                    if (shorter.length == longer.length) shortIndex++
                    longIndex++
                }
            }
            if (longIndex < longer.length) edits++
            return edits <= 1
        }

        private inline fun Int?.textOrBlank(block: (Int) -> String): String =
            this?.let(block).orEmpty()

        private fun amountCents(amount: Double): Long =
            kotlin.math.round(amount * 100).toLong()

        private fun String.extractLedgerAmounts(): List<Double> =
            ledgerAmountRegex.findAll(replace('Y', '¥'))
                .mapNotNull { match ->
                    match.value
                        .replace("¥", "")
                        .replace("￥", "")
                        .replace(",", "")
                        .trim()
                        .toDoubleOrNull()
                        ?.let { kotlin.math.abs(it) }
                }
                .toList()

        private fun String.containsLedgerCurrencyAmount(): Boolean =
            contains('¥') || contains('￥') || Regex("""(?i)(?:^|\\s)Y\\s*\\d""").containsMatchIn(this)

        private fun String.normalizeLedgerSummaryDigits(): String {
            val chars = toCharArray()
            for (index in chars.indices) {
                if (chars[index] == 'O' || chars[index] == 'o') {
                    val previous = chars.getOrNull(index - 1)
                    val next = chars.getOrNull(index + 1)
                    if (previous.isLedgerNumberNeighbor() || next.isLedgerNumberNeighbor()) {
                        chars[index] = '0'
                    }
                }
            }
            return String(chars)
        }

        private fun Char?.isLedgerNumberNeighbor(): Boolean =
            this != null && (isDigit() || this == '.' || this == ',' || this == '¥' || this == '￥')

        private fun String.hasImageRemarkNoise(): Boolean {
            val categoryHints = listOf("购物", "交通", "正餐", "零食", "参食", "日用", "服饰", "通讯")
            return categoryHints.any { category ->
                this == category || contains(" $category") || contains("|$category") || contains("｜$category")
            }
        }

        private val ledgerMonthHeaderRegex = Regex("""\D*(\d{1,2})\s*月(?!\s*\d{1,2}\s*日)\D*""")
        private val ledgerCountRegex = Regex("""(\d{1,4})\s*条\s*记账""")
        private val ledgerAmountRegex = Regex("""[¥￥]?\s*\d{1,3}(?:,\d{3})*(?:\.\d{1,2})|[¥￥]?\s*\d+(?:\.\d{1,2})""")
    }
}

private fun List<ImageImportOutcome>.countFor(kind: ImageImportOutcomeKind): Int =
    filter { it.kind == kind }.sumOf(ImageImportOutcome::count)

data class RecognizedLedgerSummary(
    val month: Int?,
    val totalAmount: Double,
    val entryCount: Int?
)
