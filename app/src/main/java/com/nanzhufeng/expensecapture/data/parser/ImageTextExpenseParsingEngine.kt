package com.nanzhufeng.expensecapture.data.parser

import com.nanzhufeng.expensecapture.data.importexport.OcrLineBox
import com.nanzhufeng.expensecapture.data.importexport.OcrRecognitionEvidence
import com.nanzhufeng.expensecapture.data.importexport.OcrTextCandidate
import com.nanzhufeng.expensecapture.domain.engine.MerchantNormalizer
import com.nanzhufeng.expensecapture.domain.engine.LedgerRemarkComposer
import com.nanzhufeng.expensecapture.domain.model.CategoryCatalog
import com.nanzhufeng.expensecapture.domain.model.CategoryClassifier
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

data class ImageTextParseResult(
    val event: ParsedExpenseEvent?,
    val message: String,
    val recognizedTextPreview: String,
    val events: List<ParsedExpenseEvent> = event?.let(::listOf).orEmpty(),
    val candidateDecisions: List<ImageCandidateDecision> = emptyList()
)

internal object ImageTextExpenseParsingEngine {
    private val amountPatterns = listOf(
        Regex("""[¥￥]\s*(-?\s*\d[\d\s,]*(?:[.．]\s*\d{1,2})?)"""),
        Regex("""(?:^|[^\p{L}\p{N}])Y\s*(-?\s*\d[\d\s,]*[.．]\s*\d{1,2})""", RegexOption.IGNORE_CASE),
        Regex("""(?:^|[^\p{L}\p{N}])Y\s*(-?\s*\d{1,3}(?:,\d{3})+)""", RegexOption.IGNORE_CASE),
        Regex("""(?:人民币|RMB|CNY)\s*(-?\s*\d[\d\s,]*(?:[.．]\s*\d{1,2})?)""", RegexOption.IGNORE_CASE),
        Regex("""(?:金额|实付|付款金额|支付金额|消费|扣款|合计|总计|支付)\s*[:：]?\s*-?\s*(?:[¥￥]|人民币|RMB|CNY)?\s*(\d[\d\s,]*(?:[.．]\s*\d{1,2})?)""", RegexOption.IGNORE_CASE),
        Regex("""(\d[\d\s,]*(?:[.．]\s*\d{1,2})?)\s*(?:元|CNY|RMB)""", RegexOption.IGNORE_CASE)
    )
    private val fullDateTimePatterns = listOf(
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
        DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss"),
        DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm")
    )
    private val timePattern = Regex("""(?<![\p{L}\p{N},.])(?:时间|交易时间|付款时间)?\s*[:：]?\s*(\d{1,2}:\d{2})(?::\d{2})?(?!\d)""")
    private val datePattern = Regex("""(\d{4}[-/]\d{1,2}[-/]\d{1,2})""")
    private val chineseDateTimePattern = Regex("""(\d{4})年\s*(\d{1,2})月\s*(\d{1,2})日\s*(\d{1,2}:\d{2})(?::\d{2})?""")
    private val ledgerDetailAmountPattern = Regex("""(?i)(?:^|[^\p{L}\p{N}])[-–—]\s*(?:[¥￥YM]|\\)?\s*(\d{1,3}(?:,\d{3})*(?:[.．]\d{1,2})|\d+(?:[.．]\d{1,2})|\d{1,3},\d{2})""")
    private val ledgerDayTotalPattern = Regex("""(?:[支文立][出比]|[EeHhTt]{1,3})\s*[:：]?\s*[¥￥YVv?？]?\s*(\d[\d,]*(?:[,.．]\d{1,6})?)""")
    private const val ocrMonthToken = "(?:[O0]?[1-9]|1[0-2])"
    private const val ocrDayToken = "(?:[O0]?[1-9]|[12]\\d|3[01])"
    private val compactLedgerLinePattern = Regex("""^($ocrMonthToken)/($ocrDayToken)\s*(\d{1,2}:\d{2})\s*\|?\s*(.*)$""")
    private val spatialLedgerLinePattern = Regex("""($ocrMonthToken)/($ocrDayToken)\s*(\d{1,2}:\d{2})\s*(.*)$""")

    private data class LedgerDetailAmount(
        val amount: Double,
        val lineIndex: Int,
        val rawLine: String
    )

    private data class LedgerDetailLine(
        val merchant: String,
        val categoryHint: String?,
        val timestamp: Long,
        val rawLine: String
    )

    private data class LedgerDetailRow(
        val amount: Double,
        val merchant: String,
        val categoryHint: String?,
        val timestamp: Long,
        val rawLine: String,
        val rowIndex: Int,
        val detailBoxes: List<OcrLineBox> = emptyList(),
        val amountBox: OcrLineBox? = null,
        val merchantIsCategoryFallback: Boolean = false
    )

    private data class SpatialVisualRow(
        val rowIndex: Int,
        val boxes: List<OcrLineBox>
    ) {
        val top: Int = boxes.minOf { it.top }
        val bottom: Int = boxes.maxOf { it.bottom }
        val height: Int = (bottom - top).coerceAtLeast(1)
        val centerY: Int = (top + bottom) / 2
        val text: String = boxes.sortedBy { it.left }.joinToString(" ") { it.text.trim() }.trim()
    }

    private data class SpatialDetailLine(
        val rowIndex: Int,
        val centerY: Int,
        val merchant: String,
        val categoryHint: String?,
        val timestamp: Long,
        val rawLine: String,
        val boxes: List<OcrLineBox>,
        val merchantIsCategoryFallback: Boolean
    )

    private data class SpatialAmountLine(
        val rowIndex: Int,
        val centerY: Int,
        val amount: Double,
        val rawLine: String,
        val box: OcrLineBox? = null
    )

    fun parseRecognizedText(
        text: String,
        importedAt: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): ParsedExpenseEvent? {
        val normalizedText = normalizeText(text)
        if (normalizedText.isBlank()) return null
        if (isNonExpense(normalizedText)) return null
        if (isOwnAppUiScreenshot(normalizedText)) return null
        parseBankTransactionDetail(normalizedText, importedAt, zoneId)?.let { return it }
        if (!hasExpenseContext(normalizedText) && !hasLedgerHistoryContext(normalizedText)) return null
        val ledgerRows = extractLedgerDetailRows(normalizedText, importedAt, zoneId)
        if (
            looksLikeLedgerListFragment(normalizedText) &&
            ledgerRows.isEmpty() &&
            normalizedText.compactLedgerLineCount() > 0
        ) {
            return null
        }

        val amount = extractCompletedRidePaymentAmount(normalizedText)
            ?: extractAmount(normalizedText)
            ?: return null
        val merchant = extractMerchant(normalizedText)
            .takeUnless { normalizedText.hasLedgerHistoryNoise() && it.isLikelyDamagedMerchant() }
            ?.toReadableMerchant()
            ?: return null
        val category = CategoryClassifier.classifyExpense(merchant = merchant, note = normalizedText, amount = amount)
        val timestamp = extractTimestamp(normalizedText, importedAt, zoneId)
        val normalizedMerchant = MerchantNormalizer.normalize(merchant)

        return ParsedExpenseEvent(
            amount = amount,
            merchant = merchant,
            normalizedMerchant = normalizedMerchant,
            rawText = normalizedText,
            l1Category = category.l1,
            l2Category = category.l2,
            region = Region.CN,
            timestamp = timestamp,
            sourceType = SourceType.IMAGE,
            eventType = EventType.EXPENSE,
            confidence = 0.68
        ).withImageLedgerNote()
    }

    fun parseRecognizedTextCandidates(
        texts: List<String>,
        importedAt: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): ImageTextParseResult {
        val candidates = texts
            .map(::normalizeText)
            .filter { it.isNotBlank() }
            .distinct()

        if (candidates.isEmpty()) {
            return ImageTextParseResult(
                event = null,
                message = "图片未识别到文字，请换清晰账单截图",
                recognizedTextPreview = ""
            )
        }

        parseLedgerDetailEventsFromCandidates(candidates, importedAt, zoneId)
            .dropLikelyAmountBleedEvents(zoneId)
            .takeIf { it.isNotEmpty() }
            ?.let { events ->
            val ledgerEvents = events.map { it.withImageLedgerNote() }
            return ImageTextParseResult(
                event = ledgerEvents.firstOrNull(),
                message = "",
                recognizedTextPreview = ledgerEvents.toDetailPreview(),
                events = ledgerEvents
            )
        }

        candidates.filter(::hasExpenseContext).forEach { candidate ->
            val event = parseRecognizedText(candidate, importedAt, zoneId)
            if (event != null) {
                return ImageTextParseResult(
                    event = event,
                    message = "",
                    recognizedTextPreview = candidate.toImportPreview()
                )
            }
        }

        val amount = candidates.mapNotNull(::extractAmount).maxOrNull()
        if (candidates.any(::isOwnAppUiScreenshot)) {
            return ImageTextParseResult(
                event = null,
                message = "识别到的是本 App 页面或导入报告，未作为消费导入",
                recognizedTextPreview = candidates.bestDiagnosticPreview(amount)
            )
        }

        if (amount != null) {
            return ImageTextParseResult(
                event = null,
                message = "识别到金额，但缺少可确认的单条消费明细，未导入",
                recognizedTextPreview = candidates.bestDiagnosticPreview(amount)
            )
        }

        return ImageTextParseResult(
            event = null,
            message = "图片已识别文字，但不像消费账单，未导入",
            recognizedTextPreview = candidates.bestDiagnosticPreview(amount = null)
        )
    }

    fun parseRecognizedOcrCandidates(
        candidates: List<OcrTextCandidate>,
        importedAt: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): ImageTextParseResult {
        val textCandidates = candidates
            .flatMap { it.textVariants() }
            .map(::normalizeText)
            .filter { it.isNotBlank() }
            .distinct()

        val dayTotals = mergeTrustedLedgerDayTotals(
            selectTrustedLedgerDayTotals(textCandidates, importedAt, zoneId),
            selectTrustedSpatialLedgerDayTotals(candidates, importedAt, zoneId)
        )
        val spatialCandidates = parseSpatialLedgerCandidates(candidates, importedAt, zoneId)
        val fallbackResult = parseRecognizedTextCandidates(textCandidates, importedAt, zoneId)
        val fallbackCandidates = fallbackResult.events.map { event -> event.toTextImageCandidate() }
        val arbitration = ImageCandidateArbitrator.arbitrate(spatialCandidates + fallbackCandidates)
        val mergedEvents = arbitration.acceptedEvents
            .dropImportedAtFallbackNoise(importedAt)
            .keepDominantYearMonthWhenLedgerLike(zoneId)
            .dropLikelyAmountBleedEvents(zoneId)
            .reconcileWithParsedDayTotals(dayTotals, zoneId)
            .map { it.withImageLedgerNote() }
        if (mergedEvents.isNotEmpty()) {
            return ImageTextParseResult(
                event = mergedEvents.firstOrNull(),
                message = "",
                recognizedTextPreview = mergedEvents.toDetailPreview(),
                events = mergedEvents,
                candidateDecisions = arbitration.decisions
            )
        }

        if (arbitration.decisions.any { it.status == ImageCandidateDecisionStatus.UNRESOLVED }) {
            return ImageTextParseResult(
                event = null,
                message = "候选证据不足或冲突未决，未导入",
                recognizedTextPreview = fallbackResult.recognizedTextPreview,
                candidateDecisions = arbitration.decisions
            )
        }
        return fallbackResult
    }

    fun recognizedLedgerDayTotalsForDiagnostics(
        candidates: List<OcrTextCandidate>,
        importedAt: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Map<LocalDate, Long> {
        val textCandidates = candidates
            .flatMap { it.textVariants() }
            .map(::normalizeText)
            .filter { it.isNotBlank() }
            .distinct()
        return mergeTrustedLedgerDayTotals(
            selectTrustedLedgerDayTotals(textCandidates, importedAt, zoneId),
            selectTrustedSpatialLedgerDayTotals(candidates, importedAt, zoneId)
        )
    }

    private fun parseSpatialLedgerCandidates(
        candidates: List<OcrTextCandidate>,
        importedAt: Long,
        zoneId: ZoneId
    ): List<ImageExpenseCandidate> = candidates
        .filterNot { candidate -> candidate.textVariants().any(::isOwnAppUiScreenshot) }
        .flatMap { candidate ->
            extractSpatialLedgerRows(candidate.lines, importedAt, zoneId).map { row ->
            val rawText = row.toCleanLedgerNote()
            val category = classifyLedgerDetailExpense(row.merchant, rawText, row.categoryHint, row.amount)
            val event = ParsedExpenseEvent(
                amount = row.amount,
                merchant = row.merchant,
                normalizedMerchant = MerchantNormalizer.normalize(row.merchant),
                rawText = rawText,
                l1Category = category.l1,
                l2Category = category.l2,
                region = Region.CN,
                timestamp = row.timestamp,
                sourceType = SourceType.IMAGE,
                eventType = EventType.EXPENSE,
                confidence = 0.72
            ).withImageLedgerNote()
            val merchantBox = row.detailBoxes.firstOrNull { it.text.contains(row.merchant.take(2)) }
                ?: row.detailBoxes.firstOrNull()
            val merchantQuality = when {
                row.merchantIsCategoryFallback -> ImageMerchantQuality.CATEGORY_ONLY
                row.merchant.isLikelyDamagedMerchant() -> ImageMerchantQuality.DAMAGED
                else -> ImageMerchantQuality.READABLE
            }
            ImageExpenseCandidate(
                event = event,
                origin = candidate.origin,
                parsePath = ImageCandidateParsePath.SPATIAL_ROW,
                dateTimeEvidence = ImageCandidateFieldEvidence(row.rawLine, row.rowIndex, row.detailBoxes.firstOrNull()),
                merchantEvidence = ImageCandidateFieldEvidence(row.merchant, row.rowIndex, merchantBox),
                amountEvidence = ImageCandidateFieldEvidence(row.amount.toString(), row.rowIndex, row.amountBox),
                merchantQuality = merchantQuality,
                hasDayTotalSupport = false
            )
            }
        }

    private fun ParsedExpenseEvent.toTextImageCandidate(): ImageExpenseCandidate = ImageExpenseCandidate(
        event = this,
        origin = OcrRecognitionEvidence(),
        parsePath = ImageCandidateParsePath.TEXT_AGGREGATE,
        dateTimeEvidence = ImageCandidateFieldEvidence("", null, null, usedImportedAtFallback = true),
        merchantEvidence = ImageCandidateFieldEvidence(merchant, null, null),
        amountEvidence = ImageCandidateFieldEvidence(amount.toString(), null, null),
        merchantQuality = if (merchant.isLikelyDamagedMerchant()) ImageMerchantQuality.DAMAGED else ImageMerchantQuality.READABLE,
        hasDayTotalSupport = false
    )

    private fun List<ParsedExpenseEvent>.selectBestImageEvents(): List<ParsedExpenseEvent> =
        groupBy { event ->
            listOf(
                event.timestamp / 60_000L,
                event.amount.toAmountKey()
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
                            .thenBy { it.merchant.ledgerMerchantQualityScore() }
                    )
                }
            }
            .sortedWith(compareByDescending<ParsedExpenseEvent> { it.timestamp }.thenBy { it.merchant })

    private fun ParsedExpenseEvent.hasLikelySameOcrMerchantAs(other: ParsedExpenseEvent): Boolean {
        val first = normalizedMerchant.ifBlank { merchant }.filter { it.isLetterOrDigit() }
        val second = other.normalizedMerchant.ifBlank { other.merchant }.filter { it.isLetterOrDigit() }
        if (first == second) return true
        if (min(first.length, second.length) < 4) return false
        if (first.contains(second) || second.contains(first)) return true
        return first.isAtMostOneEditFrom(second)
    }

    private fun String.isAtMostOneEditFrom(other: String): Boolean {
        if (abs(length - other.length) > 1) return false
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

    private fun List<ParsedExpenseEvent>.dropImportedAtFallbackNoise(importedAt: Long): List<ParsedExpenseEvent> {
        if (none { it.timestamp != importedAt }) return this
        return filterNot { it.timestamp == importedAt }
    }

    private fun List<ParsedExpenseEvent>.keepDominantYearMonthWhenLedgerLike(zoneId: ZoneId): List<ParsedExpenseEvent> {
        if (size < 6) return this
        val grouped = groupBy { event ->
            val date = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(event.timestamp), zoneId).toLocalDate()
            date.year to date.monthValue
        }
        val dominant = grouped.maxByOrNull { it.value.size } ?: return this
        if (dominant.value.size < max(4, size / 2)) return this
        return dominant.value
    }

    private fun List<ParsedExpenseEvent>.dropLikelyAmountBleedEvents(zoneId: ZoneId): List<ParsedExpenseEvent> =
        groupBy { event ->
            LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(event.timestamp), zoneId).toLocalDate()
        }
            .flatMap { (_, dayEvents) ->
                val indexed = dayEvents.withIndex().toList()
                val bleedIndexes = mutableSetOf<Int>()
                indexed
                    .groupBy { (_, event) ->
                        listOf(event.timestamp / 60_000L, event.normalizedMerchant).joinToString(":")
                    }
                    .values
                    .filter { sameMinuteMerchant -> sameMinuteMerchant.map { it.value.amount.toAmountKey() }.distinct().size > 1 }
                    .forEach { sameMinuteMerchant ->
                        sameMinuteMerchant.forEach { candidate ->
                            val amountKey = candidate.value.amount.toAmountKey()
                            val hasNearbyOriginalAmount = indexed.any { other ->
                                other.index != candidate.index &&
                                    other.value.amount.toAmountKey() == amountKey &&
                                    abs(other.value.timestamp - candidate.value.timestamp) <= 10 * 60_000L &&
                                    (other.value.timestamp / 60_000L != candidate.value.timestamp / 60_000L ||
                                        other.value.normalizedMerchant != candidate.value.normalizedMerchant)
                            }
                            if (hasNearbyOriginalAmount) bleedIndexes += candidate.index
                        }
                    }
                indexed
                    .filterNot { it.index in bleedIndexes }
                    .map { it.value }
            }
            .sortedWith(compareByDescending<ParsedExpenseEvent> { it.timestamp }.thenBy { it.merchant })

    private fun List<ParsedExpenseEvent>.reconcileWithParsedDayTotals(
        dayTotals: Map<LocalDate, Long>,
        zoneId: ZoneId
    ): List<ParsedExpenseEvent> {
        if (dayTotals.isEmpty()) return this
        return groupBy { event ->
            LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(event.timestamp), zoneId).toLocalDate()
        }
            .flatMap { (date, events) ->
                val target = dayTotals[date] ?: return@flatMap events
                val current = events.sumOf { it.amount.toAmountKey() }
                if (current == target) return@flatMap events
                val selected = chooseEventsForDayTotal(events, target) ?: return@flatMap events
                (selected + events.filter { it.amount.toAmountKey() == 0L })
                    .distinctBy { event ->
                        listOf(
                            event.timestamp / 60_000L,
                            event.amount.toAmountKey(),
                            event.normalizedMerchant
                        ).joinToString(":")
                    }
            }
            .sortedWith(compareByDescending<ParsedExpenseEvent> { it.timestamp }.thenBy { it.merchant })
    }

    private fun chooseEventsForDayTotal(events: List<ParsedExpenseEvent>, target: Long): List<ParsedExpenseEvent>? {
        if (events.isEmpty() || events.size > 120) return null
        data class Choice(val indexes: List<Int>, val score: Int)
        val bestBySum = mutableMapOf<Long, Choice>(0L to Choice(emptyList(), 0))
        events.forEachIndexed { index, event ->
            val amount = event.amount.toAmountKey()
            val additions = bestBySum.mapNotNull { (sum, choice) ->
                val next = sum + amount
                if (next > target) return@mapNotNull null
                val score = choice.score +
                    event.merchant.ledgerMerchantQualityScore() +
                    (event.confidence * 10).toInt() -
                    event.sameMerchantDifferentAmountPenalty(events, index)
                next to Choice(choice.indexes + index, score)
            }
            additions.forEach { (sum, choice) ->
                val existing = bestBySum[sum]
                if (existing == null || choice.score > existing.score) {
                    bestBySum[sum] = choice
                }
            }
        }
        val exact = bestBySum.entries
            .filter { it.key == target && it.value.indexes.isNotEmpty() }
            .maxByOrNull { entry -> entry.value.score }
            ?: return null
        return exact.value.indexes.map(events::get)
    }

    private fun ParsedExpenseEvent.sameMerchantDifferentAmountPenalty(
        events: List<ParsedExpenseEvent>,
        index: Int
    ): Int {
        val merchantKey = normalizedMerchant.ifBlank { MerchantNormalizer.normalize(merchant) }
        if (merchantKey.isBlank()) return 0
        val minute = timestamp / 60_000L
        val amountKey = amount.toAmountKey()
        val hasSameMinuteMerchantWithDifferentAmount = events.withIndex().any { (otherIndex, other) ->
            if (otherIndex == index) return@any false
            val otherMerchantKey = other.normalizedMerchant.ifBlank { MerchantNormalizer.normalize(other.merchant) }
            other.timestamp / 60_000L == minute &&
                otherMerchantKey == merchantKey &&
                other.amount.toAmountKey() != amountKey
        }
        return if (hasSameMinuteMerchantWithDifferentAmount) 80 else 0
    }

    private fun extractSpatialLedgerRows(
        lines: List<OcrLineBox>,
        importedAt: Long,
        zoneId: ZoneId
    ): List<LedgerDetailRow> {
        val visualRows = lines.toSpatialVisualRows()
        if (visualRows.size < 2) return emptyList()
        val dominantMonth = visualRows.map { it.text }.dominantLedgerMonth()
        val details = visualRows.mapNotNull { row ->
            row.toSpatialDetailLine(visualRows, importedAt, zoneId, dominantMonth)
        }
        if (details.isEmpty()) return emptyList()
        val amounts = visualRows.flatMap { row -> row.toSpatialAmountLines() }
        if (amounts.isEmpty()) return emptyList()

        val usedAmounts = mutableSetOf<Int>()
        return details.mapNotNull { detail ->
            val indexedAmount = amounts
                .withIndex()
                .filterNot { (index, _) -> index in usedAmounts }
                .mapNotNull { indexed ->
                    val rowDistance = abs(indexed.value.rowIndex - detail.rowIndex)
                    val yDistance = abs(indexed.value.centerY - detail.centerY)
                    if (rowDistance > 1 && yDistance > 80) return@mapNotNull null
                    val score = yDistance + rowDistance * 48
                    indexed to score
                }
                .minByOrNull { (_, score) -> score }
                ?.first
                ?: return@mapNotNull null
            usedAmounts += indexedAmount.index
            LedgerDetailRow(
                amount = indexedAmount.value.amount,
                merchant = detail.merchant,
                categoryHint = detail.categoryHint,
                timestamp = detail.timestamp,
                rawLine = detail.rawLine,
                rowIndex = detail.rowIndex,
                detailBoxes = visualRows.getOrNull(detail.rowIndex)?.boxes.orEmpty(),
                amountBox = indexedAmount.value.box,
                merchantIsCategoryFallback = detail.merchantIsCategoryFallback
            )
        }
    }

    private fun parseLedgerDetailEventsFromCandidates(
        candidates: List<String>,
        importedAt: Long,
        zoneId: ZoneId
    ): List<ParsedExpenseEvent> {
        val rows = candidates
            .filterNot(::isOwnAppUiScreenshot)
            .flatMap {
                extractLedgerDetailRows(it, importedAt, zoneId) +
                    extractAmountFirstLedgerDetailRows(it, importedAt, zoneId) +
                    extractLooseLedgerDetailRows(it, importedAt, zoneId)
            }
            .selectBestLedgerRows()
            .reconcileWithLedgerDayTotals(selectTrustedLedgerDayTotals(candidates, importedAt, zoneId), zoneId)
        if (rows.isNotEmpty()) {
            return rows.map { row ->
                val rawText = row.toCleanLedgerNote()
                val category = classifyLedgerDetailExpense(row.merchant, rawText, row.categoryHint, row.amount)
                ParsedExpenseEvent(
                    amount = row.amount,
                    merchant = row.merchant,
                    normalizedMerchant = MerchantNormalizer.normalize(row.merchant),
                    rawText = rawText,
                    l1Category = category.l1,
                    l2Category = category.l2,
                    region = Region.CN,
                    timestamp = row.timestamp,
                    sourceType = SourceType.IMAGE,
                    eventType = EventType.EXPENSE,
                    confidence = 0.6
                )
            }
        }

        val looseRows = candidates
            .filterNot(::isOwnAppUiScreenshot)
            .flatMap { extractLooseLedgerDetailRows(it, importedAt, zoneId) }
            .selectBestLedgerRows()
        if (looseRows.isNotEmpty()) {
            return looseRows.map { row ->
                val rawText = row.toCleanLedgerNote()
                val category = classifyLedgerDetailExpense(row.merchant, rawText, row.categoryHint, row.amount)
                ParsedExpenseEvent(
                    amount = row.amount,
                    merchant = row.merchant,
                    normalizedMerchant = MerchantNormalizer.normalize(row.merchant),
                    rawText = rawText,
                    l1Category = category.l1,
                    l2Category = category.l2,
                    region = Region.CN,
                    timestamp = row.timestamp,
                    sourceType = SourceType.IMAGE,
                    eventType = EventType.EXPENSE,
                    confidence = 0.52
                )
            }
        }

        val selected = candidates
            .filterNot(::isOwnAppUiScreenshot)
            .map { text ->
                val amounts = extractLedgerDetailAmounts(text)
                val details = extractLedgerDetailLines(text, importedAt, zoneId)
                Triple(text, amounts, details)
            }
            .filter { (_, amounts, _) -> amounts.size >= 2 }
            .maxByOrNull { (_, amounts, details) -> amounts.size * 10 + details.size }
            ?: return emptyList()

        val text = selected.first
        val amounts = selected.second.collapseRepeatedAmountSequence()
        if (amounts.size < 2) return emptyList()
        val detailLines = selected.third
        val categoryHints = extractCategoryHintsBeforeAmounts(text, amounts.first().lineIndex)

        return amounts.mapIndexed { index, detailAmount ->
            val detailLine = detailLines.getOrNull(index)
            val categoryHint = detailLine?.categoryHint ?: categoryHints.getOrNull(index)
            val merchant = detailLine?.merchant?.toReadableMerchant()
                ?: return@mapIndexed null
            val rawText = merchant
            val category = classifyLedgerDetailExpense(merchant, rawText, categoryHint, detailAmount.amount)
            val timestamp = detailLine?.timestamp ?: importedAt + index * 60_000L

            ParsedExpenseEvent(
                amount = detailAmount.amount,
                merchant = merchant,
                normalizedMerchant = MerchantNormalizer.normalize(merchant),
                rawText = rawText,
                l1Category = category.l1,
                l2Category = category.l2,
                region = Region.CN,
                timestamp = timestamp,
                sourceType = SourceType.IMAGE,
                eventType = EventType.EXPENSE,
                confidence = 0.54
            )
        }.filterNotNull()
    }

    private fun extractAmountFirstLedgerDetailRows(
        text: String,
        importedAt: Long,
        zoneId: ZoneId
    ): List<LedgerDetailRow> {
        val lines = text.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.size < 2) return emptyList()
        val dominantMonth = lines.dominantLedgerMonth()
        return lines.mapIndexedNotNull { index, line ->
            if (line.hasUnsettledLedgerStatus() || line.isLooseSummaryLine()) return@mapIndexedNotNull null
            if (compactLedgerLinePattern.find(line) != null) return@mapIndexedNotNull null
            val amount = ledgerDetailAmountPattern.find(line)
                ?.parseLedgerDetailAmount()
                ?.takeIf { it > 0.0 }
                ?: return@mapIndexedNotNull null
            val detail = ((index + 1)..(index + 4).coerceAtMost(lines.lastIndex))
                .mapNotNull { detailIndex ->
                    compactLedgerLinePattern.find(lines[detailIndex])?.let { detailIndex to it }
                }
                .firstOrNull()
                ?: return@mapIndexedNotNull null
            val detailIndex = detail.first
            val match = detail.second
            val month = match.groupValues[1].toOcrIntOrNull()
                ?.let { correctLedgerMonth(it, null, dominantMonth) }
                ?: return@mapIndexedNotNull null
            val day = match.groupValues[2].toOcrIntOrNull() ?: return@mapIndexedNotNull null
            val time = runCatching {
                LocalTime.parse(match.groupValues[3], DateTimeFormatter.ofPattern("H:mm"))
            }.getOrNull() ?: return@mapIndexedNotNull null
            val payload = match.groupValues[4]
            val merchant = payload.split("|", "｜")
                .asSequence()
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .filterNot { it.containsAmountLike() || normalizeCategoryHint(it) != null }
                .mapNotNull { it.toReadableMerchant() }
                .firstOrNull()
                ?: return@mapIndexedNotNull null
            val categoryHint = lines
                .subList((index - 2).coerceAtLeast(0), (detailIndex + 1).coerceAtMost(lines.size))
                .firstNotNullOfOrNull(::normalizeCategoryHint)
            LedgerDetailRow(
                amount = amount,
                merchant = merchant,
                categoryHint = categoryHint,
                timestamp = resolveMonthDayTimestamp(month, day, time, importedAt, zoneId),
                rawLine = listOf(line, lines[detailIndex]).joinToString("\n"),
                rowIndex = index
            )
        }
    }

    private fun extractLedgerDayTotals(
        text: String,
        importedAt: Long,
        zoneId: ZoneId
    ): List<Pair<LocalDate, Long>> {
        val importedDate = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(importedAt), zoneId).toLocalDate()
        val lines = text.lines().map { it.trim() }.filter { it.isNotBlank() }
        val dominantMonth = lines.dominantLedgerMonth()
        val totals = mutableListOf<Pair<LocalDate, Long>>()
        lines.forEach { line ->
            val currentYear = parseLooseYear(line, importedDate.year) ?: importedDate.year
            val (parsedMonth, day) = parseLooseMonthDay(line) ?: return@forEach
            val month = correctLedgerMonth(parsedMonth, null, dominantMonth)
            val amount = ledgerDayTotalPattern.find(line)
                ?.groupValues
                ?.getOrNull(1)
                ?.parseLedgerDayTotalAmount()
                ?.takeIf { it > 0.0 }
                ?: return@forEach
            val date = resolveValidLedgerDayTotalDate(month, day, importedAt, zoneId, currentYear) ?: return@forEach
            totals += date to amount.toAmountKey()
        }
        return totals
            .groupBy({ it.first }, { it.second })
            .mapNotNull { (date, values) -> selectConservativeTrustedDayTotal(values)?.let { date to it } }
    }

    private fun selectTrustedLedgerDayTotals(
        candidates: List<String>,
        importedAt: Long,
        zoneId: ZoneId
    ): Map<LocalDate, Long> =
        candidates
            .flatMap { extractLedgerDayTotals(it, importedAt, zoneId) }
            .groupBy { it.first }
            .mapValues { (_, totals) ->
                selectConservativeTrustedDayTotal(totals.map { it.second })
            }
            .filterValues { it != null }
            .mapValues { it.value!! }

    private fun selectTrustedSpatialLedgerDayTotals(
        candidates: List<OcrTextCandidate>,
        importedAt: Long,
        zoneId: ZoneId
    ): Map<LocalDate, Long> =
        candidates
            .flatMap { candidate -> extractSpatialLedgerDayTotals(candidate.lines, importedAt, zoneId) }
            .groupBy { it.first }
            .mapValues { (_, totals) ->
                selectConservativeTrustedDayTotal(totals.map { it.second })
            }
            .filterValues { it != null }
            .mapValues { it.value!! }

    private fun mergeTrustedLedgerDayTotals(vararg maps: Map<LocalDate, Long>): Map<LocalDate, Long> =
        maps
            .flatMap { it.entries }
            .groupBy({ it.key }, { it.value })
            .mapNotNull { (date, values) ->
                val selected = selectConservativeTrustedDayTotal(values)
                selected?.takeIf { it > 0L }?.let { date to it }
            }
            .toMap()

    private fun selectConservativeTrustedDayTotal(values: List<Long>): Long? {
        val counts = values.groupingBy { it }.eachCount()
        if (counts.isEmpty()) return null
        val topCount = counts.values.maxOrNull() ?: return null
        val tiedValues = counts.filterValues { it == topCount }.keys.sorted()
        if (tiedValues.size == 1) return tiedValues.single()
        return if (tiedValues.last() - tiedValues.first() <= 2L) tiedValues.first() else null
    }

    private fun extractSpatialLedgerDayTotals(
        lines: List<OcrLineBox>,
        importedAt: Long,
        zoneId: ZoneId
    ): List<Pair<LocalDate, Long>> {
        if (lines.isEmpty()) return emptyList()
        val importedDate = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(importedAt), zoneId).toLocalDate()
        val visualRows = lines.toSpatialVisualRows()
        val dominantMonth = visualRows.map { it.text }.dominantLedgerMonth()
        return visualRows.mapNotNull { row ->
            val currentYear = parseLooseYear(row.text, importedDate.year) ?: importedDate.year
            val (parsedMonth, day) = parseLooseMonthDay(row.text) ?: return@mapNotNull null
            val month = correctLedgerMonth(parsedMonth, null, dominantMonth)
            val amount = ledgerDayTotalPattern.find(row.text)
                ?.groupValues
                ?.getOrNull(1)
                ?.parseLedgerDayTotalAmount()
                ?.takeIf { it > 0.0 }
                ?: return@mapNotNull null
            val date = resolveValidLedgerDayTotalDate(month, day, importedAt, zoneId, currentYear)
                ?: return@mapNotNull null
            date to amount.toAmountKey()
        }
    }

    private fun List<LedgerDetailRow>.reconcileWithLedgerDayTotals(
        dayTotals: Map<LocalDate, Long>,
        zoneId: ZoneId
    ): List<LedgerDetailRow> {
        if (dayTotals.isEmpty()) return this
        return groupBy { row ->
            LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(row.timestamp), zoneId).toLocalDate()
        }
            .flatMap { (date, rows) ->
                val target = dayTotals[date] ?: return@flatMap rows
                val current = rows.sumOf { it.amount.toAmountKey() }
                if (current == target) return@flatMap rows
                chooseRowsForDayTotal(rows, target) ?: rows
            }
            .sortedWith(compareByDescending<LedgerDetailRow> { it.timestamp }.thenBy { it.rowIndex })
    }

    private fun chooseRowsForDayTotal(rows: List<LedgerDetailRow>, target: Long): List<LedgerDetailRow>? {
        if (rows.isEmpty() || rows.size > 120) return null
        data class Choice(val indexes: List<Int>, val score: Int)
        val bestBySum = mutableMapOf<Long, Choice>(0L to Choice(emptyList(), 0))
        rows.forEachIndexed { index, row ->
            val amount = row.amount.toAmountKey()
            val additions = bestBySum.mapNotNull { (sum, choice) ->
                val next = sum + amount
                if (next > target) return@mapNotNull null
                val score = choice.score + row.merchant.ledgerMerchantQualityScore() + 2
                next to Choice(choice.indexes + index, score)
            }
            additions.forEach { (sum, choice) ->
                val existing = bestBySum[sum]
                if (existing == null || choice.score > existing.score) {
                    bestBySum[sum] = choice
                }
            }
        }
        val exact = bestBySum.entries
            .filter { it.key == target && it.value.indexes.isNotEmpty() }
            .maxByOrNull { entry -> entry.value.score }
            ?: return null
        return exact.value.indexes.map(rows::get)
    }

    private fun extractLooseLedgerDetailRows(
        text: String,
        importedAt: Long,
        zoneId: ZoneId
    ): List<LedgerDetailRow> {
        val lines = text.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.size < 3) return emptyList()
        val importedDate = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(importedAt), zoneId).toLocalDate()
        val dominantMonth = lines.dominantLedgerMonth()
        var currentYear = importedDate.year
        var currentMonth: Int? = null
        var currentDay: Int? = null
        var currentTime: LocalTime? = null
        val rows = mutableListOf<LedgerDetailRow>()

        lines.forEachIndexed { index, line ->
            parseLooseYear(line, importedDate.year)?.let { currentYear = it }
            parseLooseMonth(line)?.let { currentMonth = it }
            parseLooseMonthDay(line)?.let { (month, day) ->
                currentMonth = correctLedgerMonth(month, currentMonth, dominantMonth)
                currentDay = day
            }
            parseLooseDay(line)?.let { currentDay = it }
            parseLooseTime(line)?.let { currentTime = it }

            if (line.hasUnsettledLedgerStatus()) return@forEachIndexed
            val amount = ledgerDetailAmountPattern.find(line)
                ?.parseLedgerDetailAmount()
                ?.takeIf { it > 0.0 }
                ?: return@forEachIndexed
            val hasFollowingDetailLine = ((index + 1)..(index + 4).coerceAtMost(lines.lastIndex))
                .any { detailIndex -> compactLedgerLinePattern.find(lines[detailIndex]) != null }
            if (hasFollowingDetailLine) return@forEachIndexed
            val month = currentMonth ?: return@forEachIndexed
            val day = currentDay ?: return@forEachIndexed
            val merchant = findLooseMerchantBeforeAmount(lines, index) ?: return@forEachIndexed
            val categoryHint = lines
                .subList((index - 4).coerceAtLeast(0), index)
                .asReversed()
                .firstNotNullOfOrNull(::normalizeCategoryHint)
            val time = currentTime ?: LocalTime.NOON
            val timestamp = resolveMonthDayTimestamp(month, day, time, importedAt, zoneId, currentYear)
            val rawText = lines
                .subList((index - 4).coerceAtLeast(0), index + 1)
                .joinToString("\n")

            rows += LedgerDetailRow(
                amount = amount,
                merchant = merchant,
                categoryHint = categoryHint,
                timestamp = timestamp,
                rawLine = rawText,
                rowIndex = index
            )
            currentTime = null
        }

        return rows
    }

    private fun extractLedgerDetailRows(
        text: String,
        importedAt: Long,
        zoneId: ZoneId
    ): List<LedgerDetailRow> {
        val lines = text.lines().map { it.trim() }.filter { it.isNotBlank() }
        val dominantMonth = lines.dominantLedgerMonth()
        return lines.mapIndexedNotNull { index, line ->
            val match = compactLedgerLinePattern.find(line) ?: return@mapIndexedNotNull null
            if (line.hasUnsettledLedgerStatus()) return@mapIndexedNotNull null
            val amount = ledgerDetailAmountPattern.find(line)
                ?.parseLedgerDetailAmount()
                ?.takeIf { parsedAmount -> parsedAmount > 0.0 }
                ?: return@mapIndexedNotNull null
            val month = match.groupValues[1].toOcrIntOrNull()
                ?.let { correctLedgerMonth(it, null, dominantMonth) }
                ?: return@mapIndexedNotNull null
            val day = match.groupValues[2].toOcrIntOrNull() ?: return@mapIndexedNotNull null
            val time = runCatching {
                LocalTime.parse(match.groupValues[3], DateTimeFormatter.ofPattern("H:mm"))
            }.getOrNull() ?: return@mapIndexedNotNull null
            val payload = match.groupValues[4]
            val parts = payload.split("|").map { it.trim() }.filter { it.isNotBlank() }
            val categoryHint = parts.firstNotNullOfOrNull(::normalizeCategoryHint)
            val merchant = parts
                .asSequence()
                .filterNot { ledgerDetailAmountPattern.containsMatchIn(it) || it.containsAmountLike() }
                .filterNot { it.isStandaloneCategoryHint() }
                .mapNotNull { it.toReadableMerchant() }
                .firstOrNull()
                ?: return@mapIndexedNotNull null
            LedgerDetailRow(
                amount = amount,
                merchant = merchant,
                categoryHint = categoryHint,
                timestamp = resolveMonthDayTimestamp(month, day, time, importedAt, zoneId),
                rawLine = line,
                rowIndex = index
            )
        }
    }

    private fun List<OcrLineBox>.toSpatialVisualRows(): List<SpatialVisualRow> {
        val rows = mutableListOf<MutableList<OcrLineBox>>()
        asSequence()
            .map { it.copy(text = it.text.trim()) }
            .filter { it.text.isNotBlank() }
            .sortedWith(compareBy<OcrLineBox> { it.centerY }.thenBy { it.left })
            .forEach { box ->
                val row = rows.lastOrNull { existing ->
                    existing.any { it.isSameSpatialRow(box) }
                }
                if (row != null) {
                    row += box
                } else {
                    rows += mutableListOf(box)
                }
            }
        return rows.mapIndexed { index, row -> SpatialVisualRow(index, row.sortedBy { it.left }) }
    }

    private fun SpatialVisualRow.toSpatialDetailLine(
        visualRows: List<SpatialVisualRow>,
        importedAt: Long,
        zoneId: ZoneId,
        dominantMonth: Int?
    ): SpatialDetailLine? {
        if (text.hasUnsettledLedgerStatus() || text.isLooseSummaryLine()) return null
        val match = spatialLedgerLinePattern.find(text) ?: return null
        val parsedMonth = match.groupValues[1].toOcrIntOrNull() ?: return null
        val month = correctLedgerMonth(parsedMonth, null, dominantMonth)
        val day = match.groupValues[2].toOcrIntOrNull() ?: return null
        val time = runCatching {
            LocalTime.parse(match.groupValues[3], DateTimeFormatter.ofPattern("H:mm"))
        }.getOrNull() ?: return null
        val payload = match.groupValues[4]
        val categoryHint = nearbyCategoryHint(visualRows)
        val merchantPayload = ledgerDetailAmountPattern.replace(payload, " ")
        val readableMerchant = merchantPayload.split("|", "｜")
            .asSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .mapNotNull { it.toReadableSpatialMerchant() }
            .filterNot { it.containsAmountLike() || it.isOnlyCategoryOrStatus() }
            .firstOrNull()
        val inferredMerchant = if (readableMerchant == null) {
            inferSpatialMerchantFromNoisyPayload(payload, categoryHint)
        } else {
            null
        }
        val merchantIsCategoryFallback = readableMerchant == null && inferredMerchant == null && categoryHint != null
        val merchant = readableMerchant
            ?: inferredMerchant
            ?: categoryHint
            ?: return null
        return SpatialDetailLine(
            rowIndex = rowIndex,
            centerY = centerY,
            merchant = merchant,
            categoryHint = categoryHint,
            timestamp = resolveMonthDayTimestamp(month, day, time, importedAt, zoneId),
            rawLine = text,
            boxes = boxes,
            merchantIsCategoryFallback = merchantIsCategoryFallback
        )
    }

    private fun SpatialVisualRow.nearbyCategoryHint(visualRows: List<SpatialVisualRow>): String? {
        val start = (rowIndex - 2).coerceAtLeast(0)
        return visualRows.subList(start, rowIndex + 1)
            .asReversed()
            .asSequence()
            .flatMap { row -> row.boxes.asSequence() }
            .mapNotNull { normalizeCategoryHint(it.text) }
            .firstOrNull()
    }

    private fun inferSpatialMerchantFromNoisyPayload(payload: String, categoryHint: String?): String? {
        val text = payload.trim()
        val detail = ledgerDetailAmountPattern.replace(text, " ")
            .replace("自动记账", "")
            .trim(' ', '|', '｜', '-', '—')
        if (categoryHint in setOf("通讯", "通信", "手机话费", "网络服务") && Regex("""50""").containsMatchIn(text)) {
            return "50元话费"
        }
        if (categoryHint in setOf("通讯", "通信", "手机话费", "网络服务") && detail.length <= 3) {
            return "通信缴费"
        }
        if (categoryHint in setOf("其他", "其他消费") && detail.length <= 3) {
            return "其他消费"
        }
        if (categoryHint in setOf("缴费", "生活缴费") && detail.length <= 3) {
            return "缴费机构"
        }
        if (categoryHint == "转账" && detail.isBlank()) {
            return "转账"
        }
        if (categoryHint in setOf("交通", "出行", "打车公交") && detail.length <= 3) {
            return "出租车行程"
        }
        if (categoryHint in setOf("家居", "家居家电", "日用百货") && detail.length <= 3) {
            return "家居用品"
        }
        if (categoryHint in setOf("住房", "居住") && detail.length <= 3) {
            return "房租"
        }
        if (categoryHint in setOf("教育", "学习") && detail.length <= 3) {
            return "学习课程"
        }
        if (categoryHint in setOf("公益", "捐赠", "公益捐赠") && detail.length <= 3) {
            return "公益捐赠"
        }
        return null
    }

    private fun SpatialVisualRow.toSpatialAmountLines(): List<SpatialAmountLine> {
        if (text.hasUnsettledLedgerStatus() || text.isLooseSummaryLine()) return emptyList()
        val boxAmounts = boxes.mapNotNull { box ->
            ledgerDetailAmountPattern.find(box.text)
                ?.parseLedgerDetailAmount()
                ?.takeIf { it >= 0.0 }
                ?.let { amount ->
                    SpatialAmountLine(
                        rowIndex = rowIndex,
                        centerY = box.centerY,
                        amount = amount,
                        rawLine = box.text,
                        box = box
                    )
                }
        }
        if (boxAmounts.isNotEmpty()) {
            return boxAmounts.distinctBy { listOf(it.rowIndex, it.amount.toAmountKey(), it.rawLine).joinToString(":") }
        }
        return ledgerDetailAmountPattern.findAll(text)
            .mapNotNull { match ->
                match.parseLedgerDetailAmount()
                    ?.takeIf { it >= 0.0 }
                    ?.let { amount ->
                        SpatialAmountLine(
                            rowIndex = rowIndex,
                        centerY = centerY,
                        amount = amount,
                        rawLine = text,
                        box = null
                        )
                    }
            }
            .toList()
            .distinctBy { listOf(it.rowIndex, it.amount.toAmountKey()).joinToString(":") }
    }

    private fun OcrLineBox.isSameSpatialRow(other: OcrLineBox): Boolean {
        val overlap = min(bottom, other.bottom) - max(top, other.top)
        val minHeight = min(height, other.height).coerceAtLeast(1)
        val centerTolerance = max(10, (minHeight * 0.7f).toInt())
        return overlap >= (minHeight * 0.35f).toInt() ||
            abs(centerY - other.centerY) <= centerTolerance
    }

    private fun LedgerDetailRow.toCleanLedgerNote(): String =
        merchant.trim().ifBlank { rawLine.cleanLedgerNoteText() }

    private fun findLooseMerchantBeforeAmount(lines: List<String>, amountIndex: Int): String? {
        val start = (amountIndex - 6).coerceAtLeast(0)
        return lines.subList(start, amountIndex)
            .asReversed()
            .asSequence()
            .filterNot { it.containsAmountLike() }
            .filterNot { it.isLooseDateHeader() }
            .filterNot { it.isOnlyCategoryOrStatus() || normalizeCategoryHint(it) != null }
            .filterNot { it.hasUnsettledLedgerStatus() }
            .filterNot { it.isLooseSummaryLine() }
            .mapNotNull { it.toReadableMerchant() }
            .firstOrNull()
    }

    private fun List<LedgerDetailRow>.selectBestLedgerRows(): List<LedgerDetailRow> =
        groupBy { row ->
            listOf(
                row.timestamp / 60_000L,
                row.amount.toAmountKey(),
                MerchantNormalizer.normalize(row.merchant)
            ).joinToString(":")
        }
            .values
            .map { rows -> rows.maxWith(compareBy<LedgerDetailRow> { it.merchant.ledgerMerchantQualityScore() }.thenBy { -it.rowIndex }) }
            .sortedWith(compareByDescending<LedgerDetailRow> { it.timestamp }.thenBy { it.rowIndex })

    private fun String.toReadableMerchant(): String? {
        val cleaned = cleanMerchant(this)
        if (cleaned.isBlank()) return null
        if (cleaned.contains("图片识别")) return null
        if (cleaned == "自动记账") return null
        if (cleaned.all { it.isDigit() }) return null
        if (cleaned.isBareAmountLike()) return null
        if (cleaned.containsLedgerNavigationNoise()) return null
        if (cleaned.containsLedgerSummaryNoise()) return null
        if (cleaned.isUnsettledLedgerMerchant()) return null
        normalizeKnownOcrMerchant(cleaned)?.let { return it }
        if (cleaned.isLikelyDamagedMerchant()) return null
        return cleaned
    }

    private fun String.toReadableSpatialMerchant(): String? {
        toReadableMerchant()?.let { return it }
        val cleaned = cleanMerchant(this)
        if (cleaned.isBlank() || cleaned.any { it.isCjk() }) return null
        if (cleaned.isBareAmountLike() || cleaned.containsAmountLike()) return null
        if (cleaned.containsLedgerNavigationNoise() || cleaned.containsLedgerSummaryNoise()) return null
        if (cleaned.isUnsettledLedgerMerchant() || cleaned.isOnlyCategoryOrStatus()) return null
        val latinLetters = cleaned.count { it in 'A'..'Z' || it in 'a'..'z' }
        val latinText = cleaned.filter { it in 'A'..'Z' || it in 'a'..'z' }
        val digits = cleaned.count { it.isDigit() }
        val unsupported = cleaned.count {
            !it.isLetterOrDigit() && !it.isWhitespace() && it !in "&.'-_/+"
        }
        if (latinLetters < 5 || latinText.all(Char::isUpperCase) || digits > latinLetters || unsupported > 1) return null
        return cleaned
    }

    private fun String.hasUnsettledLedgerStatus(): Boolean =
        containsAny("待支付", "待付款", "支付失败", "交易失败", "已取消", "取消")

    private fun String.isUnsettledLedgerMerchant(): Boolean =
        this == "自动记" || containsAny("待支付", "待付款", "失败", "取消")

    private fun looksLikeLedgerListFragment(text: String): Boolean {
        val lines = text.lines().map { it.trim() }.filter { it.isNotBlank() }
        val hasCompactLedgerLine = lines.any { compactLedgerLinePattern.find(it) != null }
        val hasListDate = lines.any {
            Regex("""^\d{1,2}月\d{1,2}日$""").matches(it) ||
                Regex("""^\d{1,2}/\d{1,2}\s+\d{1,2}:\d{2}""").containsMatchIn(it)
        }
        val hasCategoryOrStatus = lines.any { it.isOnlyCategoryOrStatus() || knownCategoryLabels.contains(it) }
        return hasCompactLedgerLine || (hasListDate && hasCategoryOrStatus)
    }

    private fun String.compactLedgerLineCount(): Int =
        lines().count { compactLedgerLinePattern.find(it.trim()) != null }

    private fun String.readabilityScore(): Int =
        count { it.isCjk() } * 4 +
            count { it.isLetterOrDigit() } -
            count { !it.isLetterOrDigit() && !it.isWhitespace() } * 2

    private fun String.ledgerMerchantQualityScore(): Int {
        var score = readabilityScore()
        if (contains("自动记账")) score -= 16
        if (containsLedgerSummaryNoise()) score -= 24
        if (containsAny("条记账", "支出", "收入", "¥", "￥", "Y", "O.00", "O00")) score -= 20
        if (isOnlyCategoryOrStatus() || knownCategoryLabels.contains(this)) score -= 80
        if (Regex("""\d{1,2}[/-]\d{1,2}""").containsMatchIn(this)) score -= 18
        if (contains("|") || contains("｜")) score -= 8
        if (length >= 4 && count { it.isCjk() } >= 3) score += 6
        return score
    }

    private fun normalizeKnownOcrMerchant(value: String): String? {
        val normalized = value.lowercase().filter { it.isLetterOrDigit() }
        return when {
            "appstore" in normalized -> "App Store"
            "ultramobilepaygo" in normalized -> "Ultra Mobile PayGo"
            value.contains("惠鑫万家") -> "惠鑫万家购物中心"
            value.contains("缴费机构") || value.contains("数费机构") -> "缴费机构"
            value.contains("滴滴") && value.contains("快车") -> "滴滴快车服务"
            value.contains("滴滴") && value.contains("出租车") -> "滴滴出租车服务"
            value.contains("滴滴") && value.contains("出行") -> "滴滴出行服务"
            value.contains("酒滴") && value.contains("快车") -> "滴滴快车服务"
            value.contains("酒滴") && value.contains("出租车") -> "滴滴出租车服务"
            value.contains("酒滴") && value.contains("出行") -> "滴滴出行服务"
            value.contains("滴酒") && value.contains("快车") -> "滴滴快车服务"
            value.contains("滴酒") && value.contains("出租车") -> "滴滴出租车服务"
            value.contains("滴酒") && value.contains("出行") -> "滴滴出行服务"
            value.contains("滴商") && value.contains("出租车") -> "滴滴出租车服务"
            else -> null
        }
    }

    private fun extractLedgerDetailAmounts(text: String): List<LedgerDetailAmount> =
        text.lines().flatMapIndexed { index, line ->
            ledgerDetailAmountPattern.findAll(line)
                .mapNotNull { match ->
                    match.parseLedgerDetailAmount()
                        ?.takeIf { it > 0.0 }
                        ?.let { amount ->
                            LedgerDetailAmount(
                                amount = amount,
                                lineIndex = index,
                                rawLine = line.trim()
                            )
                        }
                }
                .toList()
        }

    private fun List<LedgerDetailAmount>.collapseRepeatedAmountSequence(): List<LedgerDetailAmount> {
        if (size < 4 || size % 2 != 0) return this
        val half = size / 2
        val first = take(half)
        val second = drop(half)
        return if (first.map { it.amount.toAmountKey() } == second.map { it.amount.toAmountKey() }) first else this
    }

    private fun extractLedgerDetailLines(
        text: String,
        importedAt: Long,
        zoneId: ZoneId
    ): List<LedgerDetailLine> {
        val lines = text.lines()
        val dominantMonth = lines.dominantLedgerMonth()
        return lines.mapNotNull { rawLine ->
            val line = rawLine.trim()
            val match = compactLedgerLinePattern.find(line) ?: return@mapNotNull null
            val parsedMonth = match.groupValues[1].toOcrIntOrNull() ?: return@mapNotNull null
            val month = correctLedgerMonth(parsedMonth, null, dominantMonth)
            val day = match.groupValues[2].toOcrIntOrNull() ?: return@mapNotNull null
            val time = runCatching {
                LocalTime.parse(match.groupValues[3], DateTimeFormatter.ofPattern("H:mm"))
            }.getOrNull() ?: return@mapNotNull null
            val payload = match.groupValues[4]
            val parts = payload.split("|").map { it.trim() }.filter { it.isNotBlank() }
            val categoryHint = parts.firstNotNullOfOrNull(::normalizeCategoryHint)
            val merchant = parts
                .firstOrNull { normalizeCategoryHint(it) == null && !it.containsAmountLike() }
                ?: parts.firstOrNull()
                ?: categoryHint
                ?: "图片识别消费"
            LedgerDetailLine(
                merchant = cleanMerchant(merchant).ifBlank { categoryHint ?: "图片识别消费" },
                categoryHint = categoryHint,
                timestamp = resolveMonthDayTimestamp(month, day, time, importedAt, zoneId),
                rawLine = line
            )
        }
    }

    private fun classifyLedgerDetailExpense(
        merchant: String,
        rawText: String,
        categoryHint: String?,
        amount: Double
    ) = CategoryCatalog.recognizedLabelChoice(categoryHint.orEmpty())
        ?: if (merchant != "图片识别消费") {
            CategoryClassifier.classifyExpense(merchant = merchant, amount = amount)
                .takeIf { it.l1 != L1Category.OTHER_ABNORMAL }
                ?: CategoryClassifier.classifyExpense(
                    primaryCategory = categoryHint.orEmpty(),
                    merchant = merchant,
                    note = rawText,
                    amount = amount
                )
        } else {
            CategoryClassifier.classifyExpense(
                primaryCategory = categoryHint.orEmpty(),
                merchant = merchant,
                note = rawText,
                amount = amount
            )
        }

    private fun resolveMonthDayTimestamp(
        month: Int,
        day: Int,
        time: LocalTime,
        importedAt: Long,
        zoneId: ZoneId,
        explicitYear: Int? = null
    ): Long {
        val importedDate = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(importedAt), zoneId).toLocalDate()
        val baseYear = explicitYear ?: importedDate.year
        val sameYear = runCatching { LocalDate.of(baseYear, month, day) }.getOrNull() ?: importedDate
        var date = sameYear
        while (date.isAfter(importedDate.plusDays(1))) {
            date = date.minusYears(1)
        }
        while (date.isBefore(importedDate.minusYears(2))) {
            date = date.plusYears(1)
        }
        return LocalDateTime.of(date, time).atZone(zoneId).toInstant().toEpochMilli()
    }

    private fun resolveValidLedgerDayTotalDate(
        month: Int,
        day: Int,
        importedAt: Long,
        zoneId: ZoneId,
        explicitYear: Int? = null
    ): LocalDate? {
        val importedDate = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(importedAt), zoneId).toLocalDate()
        val baseYear = explicitYear ?: importedDate.year
        var date = runCatching { LocalDate.of(baseYear, month, day) }.getOrNull() ?: return null
        while (date.isAfter(importedDate.plusDays(1))) {
            date = date.minusYears(1)
        }
        while (date.isBefore(importedDate.minusYears(2))) {
            date = date.plusYears(1)
        }
        return date
    }

    private fun String.cleanLedgerNoteText(): String =
        lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .filterNot { it.containsAmountLike() }
            .filterNot { it.isLooseDateHeader() || it.isDateLike() }
            .filterNot { normalizeCategoryHint(it) != null || it.isOnlyCategoryOrStatus() }
            .joinToString(" ")
            .trim()

    private fun extractCategoryHintsBeforeAmounts(text: String, firstAmountLineIndex: Int): List<String> =
        text.lines()
            .take(firstAmountLineIndex.coerceAtLeast(0))
            .mapNotNull(::normalizeCategoryHint)

    private fun normalizeCategoryHint(value: String): String? {
        val text = value.trim()
        return when {
            text.contains("交通") || text.contains("父通") -> "交通"
            text.contains("家居") || text.contains("家电") || text == "家" -> "家居"
            text.contains("正餐") || text.contains("要食") || text == "餐" -> "正餐"
            text.contains("购物") || text.contains("服饰") -> "购物"
            text.contains("缴费") || text.contains("繳费") -> "缴费"
            text.contains("餐饮") || text.contains("饮食") -> "餐饮"
            text.contains("居住") -> "居住"
            else -> knownCategoryLabels.firstOrNull { text.contains(it) }
        }
    }

    private fun parseLooseYear(line: String, importedYear: Int): Int? =
        Regex("""(20\d{2})""").find(line)
            ?.groupValues
            ?.getOrNull(1)
            ?.toIntOrNull()
            ?.takeIf { it in (importedYear - 2)..importedYear }

    private fun parseLooseMonth(line: String): Int? =
        Regex("""^(\d{1,2})月$""").find(line)?.groupValues?.getOrNull(1)?.toIntOrNull()

    private fun parseLooseMonthDay(line: String): Pair<Int, Int>? =
        Regex("""(\d{1,2})月\s*(\d{1,2})日""").find(line)?.let { match ->
            val month = match.groupValues[1].toIntOrNull()
            val day = match.groupValues[2].toIntOrNull()
            if (month != null && day != null) month to day else null
        // 月份与日期数字之间没有可识别分隔符时（如拉丁 OCR 的 "1118 B"），
        // 不能猜测拆分方式；否则会把 11 月 18 日误当成 1 月 11 日。
        } ?: Regex("""^([0-1]?\d)[A月9]([0-3]\d)[B日8E]""").find(line)?.let { match ->
            val month = match.groupValues[1].toOcrIntOrNull()
            val day = match.groupValues[2].toOcrIntOrNull()
            if (month != null && day != null) month to day else null
        }

    private fun String.toOcrIntOrNull(): Int? =
        replace('O', '0')
            .replace('o', '0')
            .toIntOrNull()

    private fun List<String>.dominantLedgerMonth(): Int? {
        val compactMonths = mapNotNull { line ->
            compactLedgerLinePattern.find(line)?.groupValues?.getOrNull(1)?.toOcrIntOrNull()
        }
        val standaloneMonths = mapNotNull(::parseLooseMonth)
        return (compactMonths + standaloneMonths)
            .filter { it in 1..12 }
            .groupingBy { it }
            .eachCount()
            .maxWithOrNull(compareBy<Map.Entry<Int, Int>> { it.value }.thenBy { it.key })
            ?.key
    }

    private fun correctLedgerMonth(
        parsedMonth: Int,
        contextMonth: Int?,
        dominantMonth: Int?
    ): Int {
        val trustedMonth = contextMonth ?: dominantMonth ?: return parsedMonth
        return if (trustedMonth in 10..12 && parsedMonth in 1..2 && parsedMonth == trustedMonth % 10) {
            trustedMonth
        } else {
            parsedMonth
        }
    }

    private fun parseLooseDay(line: String): Int? =
        Regex("""^(\d{1,2})日(?:\s|$)""").find(line)?.groupValues?.getOrNull(1)?.toIntOrNull()

    private fun parseLooseTime(line: String): LocalTime? =
        Regex("""^(\d{1,2}:\d{2})(?::\d{2})?$""").find(line)
            ?.groupValues
            ?.getOrNull(1)
            ?.let { runCatching { LocalTime.parse(it, DateTimeFormatter.ofPattern("H:mm")) }.getOrNull() }

    private fun String.isLooseDateHeader(): Boolean =
        Regex("""^20\d{2}.*\d+条""").containsMatchIn(this) ||
            Regex("""^\d{1,2}月$""").matches(this) ||
            Regex("""^\d{1,2}日(?:\s|$).*""").matches(this) ||
            Regex("""^\d{1,2}月\s*\d{1,2}日.*""").matches(this) ||
            Regex("""^\d{1,2}:\d{2}(?::\d{2})?$""").matches(this)

    private fun String.isLooseSummaryLine(): Boolean =
        containsAny("收入", "支出", "结余", "流水", "全部", "新增结余", "已显示", "按月", "全部分类", "全部平台")

    private fun List<ParsedExpenseEvent>.toDetailPreview(maxItems: Int = 8): String =
        joinToString("\n") { event -> "%s ¥%,.2f".format(event.merchant, event.amount) }
            .lines()
            .take(maxItems)
            .joinToString("\n")

    private fun parseRepeatedAmountAcrossCandidates(
        candidates: List<String>,
        importedAt: Long,
        zoneId: ZoneId
    ): ParsedExpenseEvent? {
        val eligibleCandidates = candidates.filterNot { isNonExpense(it) || isOwnAppUiScreenshot(it) }
        val repeatedAmount = eligibleCandidates
            .mapNotNull(::extractAmount)
            .groupingBy { it.toAmountKey() }
            .eachCount()
            .filterValues { it >= 2 }
            .keys
            .maxOrNull()
            ?.let { it / 100.0 }
            ?: return null
        val rawText = eligibleCandidates
            .filter { extractAmount(it)?.toAmountKey() == repeatedAmount.toAmountKey() }
            .joinToString("\n")
            .let(::normalizeText)
        val merchant = "图片识别消费"
        val category = CategoryClassifier.classifyExpense(merchant = merchant, note = rawText, amount = repeatedAmount)
        return ParsedExpenseEvent(
            amount = repeatedAmount,
            merchant = merchant,
            normalizedMerchant = MerchantNormalizer.normalize(merchant),
            rawText = rawText,
            l1Category = category.l1,
            l2Category = category.l2,
            region = Region.CN,
            timestamp = extractTimestamp(rawText, importedAt, zoneId),
            sourceType = SourceType.IMAGE,
            eventType = EventType.EXPENSE,
            confidence = 0.42
        )
    }

    private fun parseLedgerHistoryAcrossCandidates(
        candidates: List<String>,
        importedAt: Long,
        zoneId: ZoneId
    ): ParsedExpenseEvent? {
        val joined = candidates.joinToString("\n").let(::normalizeText)
        if (joined.isBlank() || isNonExpense(joined) || isOwnAppUiScreenshot(joined)) return null
        if (!hasLedgerHistoryContext(joined)) return null
        val amount = extractAmount(joined) ?: return null
        val merchant = candidates
            .asSequence()
            .flatMap { it.lines().asSequence() }
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .map(::cleanMerchant)
            .firstOrNull { line ->
                line.isNotBlank() &&
                    !line.containsAmountLike() &&
                    !line.isDateLike() &&
                    !line.isOnlyCategoryOrStatus() &&
                    !line.hasLedgerHistoryNoise() &&
                    !line.isLikelyDamagedMerchant()
            }
            ?: "图片识别消费"
        val category = CategoryClassifier.classifyExpense(merchant = merchant, note = joined, amount = amount)
        val timestamp = extractTimestamp(joined, importedAt, zoneId)
        return ParsedExpenseEvent(
            amount = amount,
            merchant = merchant,
            normalizedMerchant = MerchantNormalizer.normalize(merchant),
            rawText = joined,
            l1Category = category.l1,
            l2Category = category.l2,
            region = Region.CN,
            timestamp = timestamp,
            sourceType = SourceType.IMAGE,
            eventType = EventType.EXPENSE,
            confidence = 0.58
        )
    }

    private fun ParsedExpenseEvent.withImageLedgerNote(): ParsedExpenseEvent = copy(
        ledgerNote = LedgerRemarkComposer.compose(
            productOrService = rawText.directImageProductOrService(),
            foreignFaceValue = rawText.directForeignFaceValue()
        )
    )

    private fun String.directImageProductOrService(): String? = when {
        contains("Apple Gift Card", ignoreCase = true) -> "Apple Gift Card"
        contains("Gift Card", ignoreCase = true) || contains("GiftCard", ignoreCase = true) -> "Gift Card"
        contains("水电") || contains("电费") || contains("水费") -> "水电缴费"
        contains("话费") -> "话费充值"
        contains("打车") || contains("实时单") -> "打车行程"
        else -> null
    }

    private fun String.directForeignFaceValue(): String? =
        Regex("(\\d+(?:[.．]\\d{1,2})?)\\s*美元")
            .find(this)
            ?.groupValues
            ?.getOrNull(1)
            ?.replace('．', '.')
            ?.let { "${it}美元" }

    private fun normalizeText(text: String): String =
        text.lines()
            .map { it.trim() }
            .map { it.normalizeOcrNumericCharacters() }
            .filter { it.isNotBlank() }
            .joinToString("\n")

    private fun String.normalizeOcrNumericCharacters(): String {
        var current = this
        var previous: String
        do {
            previous = current
            current = current
                .replace(Regex("""(?i)(?<![\p{L}])o(?=\d)"""), "0")
                .replace(Regex("""(?i)(?<=\d)o(?=\d)"""), "0")
                .replace(Regex("""(?i)(?<=[\d/:\-.,．])o(?=[\d/:\-.,．\s|｜]|$)"""), "0")
                .replace(Regex("""(?i)(?<=[\d/:\-.,．])o(?=[oO])"""), "0")
        } while (current != previous)
        return current
    }

    private fun isNonExpense(text: String): Boolean {
        val negativeKeywords = listOf("退款", "退回", "还款", "收入", "转账到账", "收款成功", "失败", "取消", "待支付")
        return negativeKeywords.any { text.contains(it) }
    }

    private fun isOwnAppUiScreenshot(text: String): Boolean {
        val appUiKeywords = listOf(
            "南烛枫随手记",
            "南枫记",
            "数据导入导出",
            "导入表格文件",
            "导入图片",
            "批量图片导入完成",
            "最近导入报告",
            "管理分类",
            "记录来源",
            "全部流水",
            "新增结余",
            "首页",
            "图表",
            "设置"
        )
        return appUiKeywords.count { text.contains(it) } >= 2
    }

    private fun hasExpenseContext(text: String): Boolean {
        val strongKeywords = listOf(
            "商户",
            "商户名称",
            "收款方",
            "付款给",
            "商品",
            "项目",
            "金额",
            "实付",
            "付款金额",
            "支付金额",
            "消费账单",
            "消费",
            "扣款",
            "合计",
            "总计",
            "支付成功",
            "付款成功",
            "交易成功",
            "订阅"
        )
        if (strongKeywords.any { text.contains(it, ignoreCase = true) }) return true

        val knownMerchants = listOf(
            "ChatGPT Plus",
            "ChatGPT",
            "Claude",
            "OpenAI",
            "美团外卖",
            "美团",
            "京东",
            "Apple",
            "酷狗",
            "知识星球"
        )
        if (knownMerchants.any { text.contains(it, ignoreCase = true) }) return true

        val hasCategory = listOf("购物", "餐饮", "出行", "居住", "娱乐", "学习", "会员").any { text.contains(it) }
        val hasTime = timePattern.containsMatchIn(text) || datePattern.containsMatchIn(text) || chineseDateTimePattern.containsMatchIn(text)
        val hasCompactMerchantLine = text.lines().any { line ->
            Regex("""^\d{1,2}/\d{1,2}\s+\d{1,2}:\d{2}\s*.+$""").containsMatchIn(line)
        }
        return hasCategory && hasTime && hasCompactMerchantLine
    }

    private fun hasLedgerHistoryContext(text: String): Boolean {
        if (extractAmount(text) == null) return false
        val hasTime = timePattern.containsMatchIn(text)
        val hasDate = datePattern.containsMatchIn(text) ||
            Regex("""\d{1,2}月\d{1,2}日""").containsMatchIn(text) ||
            chineseDateTimePattern.containsMatchIn(text)
        val hasCategory = knownCategoryLabels.any { text.contains(it) }
        val hasLedgerCount = Regex("""\d+\s*条\s*记账""").containsMatchIn(text)
        return hasTime && (hasLedgerCount || hasCategory || hasDate)
    }

    /**
     * 银行交易详情会同时给出支出金额和交易后余额。仅在交易详情字段完整时取
     * “支出金额”，绝不能以更大的余额数字兜底成一笔消费。
     */
    private fun parseBankTransactionDetail(
        text: String,
        importedAt: Long,
        zoneId: ZoneId
    ): ParsedExpenseEvent? {
        if (!text.hasBankTransactionDetailStructure()) return null
        val amount = text.extractBankDetailDebitAmount() ?: return null
        val merchant = text.extractBankDetailMerchant() ?: return null
        val category = CategoryClassifier.classifyExpense(merchant = merchant, note = text, amount = amount)
        return ParsedExpenseEvent(
            amount = amount,
            merchant = merchant,
            normalizedMerchant = MerchantNormalizer.normalize(merchant),
            rawText = text,
            l1Category = category.l1,
            l2Category = category.l2,
            region = Region.CN,
            timestamp = extractTimestamp(text, importedAt, zoneId),
            sourceType = SourceType.IMAGE,
            eventType = EventType.EXPENSE,
            confidence = 0.76
        ).withImageLedgerNote()
    }

    private fun String.hasBankTransactionDetailStructure(): Boolean {
        val required = listOf("支出金额", "对方账户", "交易时间", "交易后余额")
        return required.all(::contains) && (contains("交易渠道") || contains("交易类型"))
    }

    private fun String.extractBankDetailDebitAmount(): Double? {
        val lines = lines().map(String::trim).filter(String::isNotBlank)
        val labelIndex = lines.indexOfFirst { it.contains("支出金额") }
        if (labelIndex < 0) return null
        val amountLines = listOfNotNull(
            lines[labelIndex].substringAfter("支出金额", "").takeIf(String::isNotBlank),
            lines.getOrNull(labelIndex + 1)
        )
        return amountLines.firstNotNullOfOrNull { amountLine ->
            bankDetailDecimalPattern.find(amountLine)
                ?.groupValues
                ?.getOrNull(1)
                ?.parseOcrAmount()
                ?.takeIf { it > 0.0 }
        }
    }

    private fun String.extractBankDetailMerchant(): String? {
        val lines = lines().map(String::trim).filter(String::isNotBlank)
        val counterpartyIndex = lines.indexOfFirst { line ->
            line.contains("对方账户") || line.contains("名称/账号")
        }
        if (counterpartyIndex < 0) return null
        val inlineValue = lines[counterpartyIndex]
            .substringAfter("名称/账号", "")
            .trim()
            .takeIf(String::isNotBlank)
        val value = inlineValue ?: lines
            .drop(counterpartyIndex + 1)
            .dropWhile { it == "名称/账号" || it.contains("对方账户") }
            .firstOrNull()
            ?: return null
        return value
            .replace(Regex("""\s+[A-Za-z0-9]*\*{3,}[A-Za-z0-9*]*$"""), "")
            .trim()
            .takeIf { candidate ->
                candidate.length >= 2 &&
                    !candidate.containsAmountLike() &&
                    !candidate.isDateLike() &&
                    !candidate.isOnlyCategoryOrStatus()
            }
    }

    private val bankDetailDecimalPattern =
        Regex("""(?<!\d)(\d{1,3}(?:,\d{3})*(?:[.．]\d{1,2})|\d+(?:[.．]\d{1,2}))(?!\d)""")

    private fun extractAmount(text: String): Double? {
        return amountPatterns.firstNotNullOfOrNull { pattern ->
            pattern.findAll(text)
                .mapNotNull { it.groupValues.getOrNull(1)?.parseOcrAmount() }
                .filter { it > 0.0 }
                .maxOrNull()
        }
    }

    private fun MatchResult.parseLedgerDetailAmount(): Double? {
        val amount = groupValues.getOrNull(1)?.parseOcrAmount() ?: return null
        val raw = value.replace(" ", "").replace("\u00A0", "")
        if (!raw.containsAny("¥", "￥", "Y", "y")) {
            Regex("""^[-–—]\s*4(\d{2}(?:[.．]\d{1,2}))$""")
                .find(raw)
                ?.groupValues
                ?.getOrNull(1)
                ?.parseOcrAmount()
                ?.let { corrected -> return corrected }
        }
        return amount
    }

    private fun String.parseOcrAmount(): Double? {
        val compact = replace(" ", "")
            .replace("\u00A0", "")
            .replace("．", ".")
            .replace("¥", "")
            .replace("￥", "")
            .replace("Y", "", ignoreCase = true)
            .replace("-", "")
            .trim()
        val normalized = if (
            !compact.contains(".") &&
            Regex("""^\d{1,3},\d{2}$""").matches(compact)
        ) {
            compact.replace(",", ".")
        } else {
            compact.replace(",", "")
        }
        return normalized.toDoubleOrNull()
    }

    private fun String.parseLedgerDayTotalAmount(): Double? {
        val compact = replace(" ", "")
            .replace("\u00A0", "")
            .replace("¥", "")
            .replace("￥", "")
            .replace("Y", "", ignoreCase = true)
            .replace("-", "")
            .trim()
        val hasDecimal = compact.contains(".") || compact.contains("．")
        if (!hasDecimal && compact.contains(",")) {
            Regex("""^(\d{1,3}(?:,\d{3})+),(\d{2})$""").find(compact)?.let { match ->
                val integerPart = match.groupValues[1].replace(",", "")
                val centsPart = match.groupValues[2]
                return "$integerPart.$centsPart".toDoubleOrNull()
            }
            val digitsAfterLastComma = compact.substringAfterLast(",")
            if (digitsAfterLastComma.length > 3) {
                val digits = compact.filter(Char::isDigit)
                if (digits.length > 2) {
                    return "${digits.dropLast(2)}.${digits.takeLast(2)}".toDoubleOrNull()
                }
            }
        }
        if (hasDecimal) {
            val normalizedSeparators = compact.replace("．", ".")
            val beforeSeparator = normalizedSeparators.substringBeforeLast(".")
            val afterSeparator = normalizedSeparators.substringAfterLast(".", "")
            if (
                beforeSeparator.filter(Char::isDigit).length in 1..3 &&
                afterSeparator.filter(Char::isDigit).length > 3
            ) {
                val integerDigits = beforeSeparator.filter(Char::isDigit) + afterSeparator.filter(Char::isDigit).take(3)
                val centsDigits = afterSeparator.filter(Char::isDigit).drop(3).take(2)
                if (centsDigits.length == 2) {
                    return "$integerDigits.$centsDigits".toDoubleOrNull()
                }
            }
        }
        if (!hasDecimal && !compact.contains(",")) {
            val digits = compact.filter(Char::isDigit)
            if (digits.length in 4..8) {
                return "${digits.dropLast(2)}.${digits.takeLast(2)}".toDoubleOrNull()
            }
        }
        return compact.parseOcrAmount()
    }

    private fun Double.toAmountKey(): Long = (this * 100).roundToLong()

    private fun List<String>.bestDiagnosticPreview(amount: Double?): String {
        if (amount != null) return "疑似金额：¥%,.2f".format(amount)
        return maxByOrNull { it.diagnosticScore() }
            ?.toImportPreview(maxLines = 5, maxChars = 120)
            .orEmpty()
    }

    private fun String.diagnosticScore(): Int {
        val lines = lines().filter { it.isNotBlank() }
        val amountScore = if (extractAmount(this) != null) 10 else 0
        val contextScore = if (hasExpenseContext(this)) 8 else 0
        val appUiPenalty = if (isOwnAppUiScreenshot(this)) -6 else 0
        return amountScore + contextScore + appUiPenalty + lines.size.coerceAtMost(6)
    }

    private fun String.toImportPreview(maxLines: Int = 8, maxChars: Int = 220): String {
        val compact = lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(maxLines)
            .joinToString("\n")
        return if (compact.length <= maxChars) compact else compact.take(maxChars).trimEnd() + "..."
    }

    private fun extractMerchant(text: String): String {
        val lines = text.lines().map { it.trim() }.filter { it.isNotBlank() }
        extractMerchantFromLabeledLines(lines)?.let { return it }
        extractMerchantFromCompactLedgerLines(lines)?.let { return it }
        extractCompletedRideService(text)?.let { return it }

        val explicit = lines.firstNotNullOfOrNull { line ->
            listOf("商户", "收款方", "付款给", "商品", "项目").firstNotNullOfOrNull { key ->
                line.extractAfterKey(key)
            }
        }
        if (!explicit.isNullOrBlank()) return cleanMerchant(explicit)

        Regex("""向(.+?)(?:支付|付款|消费)""").find(text)?.groupValues?.getOrNull(1)?.let {
            return cleanMerchant(it)
        }

        val keywordMerchant = listOf(
            "ChatGPT Plus",
            "ChatGPT",
            "Claude",
            "OpenAI",
            "美团外卖",
            "美团",
            "京东",
            "Apple",
            "酷狗",
            "知识星球"
        ).firstOrNull { text.contains(it, ignoreCase = true) }
        if (!keywordMerchant.isNullOrBlank()) return keywordMerchant

        return lines
            .firstOrNull { line ->
                    !line.containsAmountLike() &&
                    !line.isDateLike() &&
                    !line.isOnlyCategoryOrStatus() &&
                    !line.isNoiseLine() &&
                    !line.containsAny(
                        "支付成功",
                        "付款成功",
                        "交易成功",
                        "微信支付",
                        "支付宝",
                        "时间",
                        "订阅",
                        "支付详情",
                        "当前状态",
                        "支付方式",
                        "交易单号",
                        "商户单号"
                    )
            }
            ?.let(::cleanMerchant)
            .orEmpty()
    }

    /**
     * 网约车支付完成页的顶部常有“里程+1”等活动标签，不能把它当成商户。
     * 只在完成状态、上下车和全程里程同时可见时，采用同页直接写出的车型服务名。
     */
    private fun extractCompletedRideService(text: String): String? {
        if (!text.contains("支付成功") || !text.contains("上车") || !text.contains("下车") || !text.contains("全程")) {
            return null
        }
        return Regex("(?m)^\\s*([^\\n]{2,48}?(?:快车|专车|出租车|网约车|打车))(?=[\\s|｜\\d])")
            .find(text)
            ?.groupValues
            ?.getOrNull(1)
            ?.let(::cleanMerchant)
            ?.takeIf { it.isNotBlank() }
    }

    /**
     * 动态调价的附加金额会紧跟在实付款后，OCR 可能把“2.59 元”读成“259 元”。
     * 只在已完成网约车页中采纳调价前直接写出的首个小数金额，绝不补小数点。
     */
    private fun extractCompletedRidePaymentAmount(text: String): Double? {
        if (!text.contains("支付成功") || !text.contains("上车") || !text.contains("下车") || !text.contains("全程")) {
            return null
        }
        val directAmounts = Regex("(?m)(\\d+(?:[.．]\\d{1,2}))\\s*元(?:动态|态)?调价")
            .findAll(text)
            .mapNotNull { it.groupValues.getOrNull(1)?.parseOcrAmount() }
            .filter { it > 0.0 }
            .distinct()
            .toList()
        return directAmounts.singleOrNull()
    }

    private fun extractMerchantFromCompactLedgerLines(lines: List<String>): String? {
        val dateTimeMerchantPattern = Regex("""^\d{1,2}/\d{1,2}\s+\d{1,2}:\d{2}\s*(.+)$""")
        return lines.firstNotNullOfOrNull { line ->
            dateTimeMerchantPattern.find(line)
                ?.groupValues
                ?.getOrNull(1)
                ?.let(::cleanMerchant)
                ?.takeIf { it.isNotBlank() && !it.isOnlyCategoryOrStatus() }
        }
    }

    private fun extractMerchantFromLabeledLines(lines: List<String>): String? {
        val labelKeys = listOf("商户", "商户名称", "收款方", "付款给", "商品", "项目")
        lines.forEachIndexed { index, line ->
            labelKeys.forEach { key ->
                val sameLine = line.extractAfterKey(key)?.let(::cleanMerchant).orEmpty()
                if (sameLine.isNotBlank() && sameLine != key) return sameLine
                if (line == key || line.trimEnd(':', '：') == key) {
                    val next = lines.drop(index + 1)
                        .firstOrNull { candidate ->
                            candidate.isNotBlank() &&
                                !candidate.containsAmountLike() &&
                                !candidate.containsAny("支付成功", "当前状态", "支付方式", "交易单号", "时间")
                        }
                        ?.let(::cleanMerchant)
                    if (!next.isNullOrBlank()) return next
                }
            }
        }
        return null
    }

    private fun String.extractAfterKey(key: String): String? {
        val index = indexOf(key)
        if (index < 0) return null
        return substring(index + key.length)
            .trim()
            .trimStart(':', '：')
            .trim()
            .takeIf { it.isNotBlank() }
    }

    private fun cleanMerchant(value: String): String {
        return value
            .replace(Regex("""^\d{1,2}[/-]\d{1,2}\s*\d{1,2}[:：.]\d{2}\s*[|｜]?\s*"""), "")
            .replace(Regex("""^\d{1,2}[/-]\d{1,2}\s+(?:\d{1,2}:\d{2}|\d{3,5})\s*"""), "")
            .replace(Regex("""^自动记[账帳點点,，則则]*[账帳]?\s*[|｜一1\-—Il]?\s*"""), "")
            .replace(Regex("""^自动记[账帳則则]?\s*[|｜一\-—1Il]?\s*"""), "")
            .replace(Regex("""^[|｜\s]+"""), "")
            .replace(Regex("""^[\dIl|｜]+(?=[\u4E00-\u9FFF])"""), "")
            .replace(Regex("""^[\dIl|｜]+\s+(?=[\u4E00-\u9FFF])"""), "")
            .replace(Regex("""[¥￥]\s*-?\s*\d[\d,]*(?:[.．]\d{1,2})?.*"""), "")
            .replace(Regex("""(?:^|\s)[-–—]?\s*[Yy]\s*\d[\d,]*(?:[.．]\d{1,2})?.*"""), "")
            .replace(Regex("""(?:^|\s)[-–—]?\s*\\\s*\d[\d,]*(?:[.．]\d{1,2})?.*"""), "")
            .replace(Regex("""(支付|付款|消费|成功|金额|时间).*"""), "")
            .trim()
            .trim(':', '：', '-', '—', '\\', '/')
            .trimTrailingLedgerCategoryHint()
            .trim()
    }

    private fun String.trimTrailingLedgerCategoryHint(): String {
        var cleaned = this
        val categoryHints = knownCategoryLabels + setOf("参食", "等食", "通讯")
        var changed: Boolean
        do {
            changed = false
            categoryHints.forEach { category ->
                val suffix = listOf(" $category", "|$category", "｜$category")
                    .firstOrNull { cleaned.endsWith(it) }
                if (suffix != null) {
                    val next = cleaned.dropLast(suffix.length).trim()
                    if (next.isNotBlank() && next != cleaned) {
                        cleaned = next
                        changed = true
                    }
                }
            }
        } while (changed)
        return cleaned
    }

    private fun String.isStandaloneCategoryHint(): Boolean {
        val cleaned = cleanMerchant(this)
        return cleaned.isOnlyCategoryOrStatus() || knownCategoryLabels.contains(cleaned)
    }

    private fun String.containsAmountLike(): Boolean =
        amountPatterns.any { it.containsMatchIn(this) } ||
            Regex("""[¥￥]\s*-?\s*\d""").containsMatchIn(this) ||
            Regex("""(?:^|[^\p{L}\p{N}])Y\s*-?\s*\d[\d\s,]*[.．]\s*\d{1,2}""", RegexOption.IGNORE_CASE).containsMatchIn(this) ||
            Regex("""(?:^|[^\p{L}\p{N}])Y\s*-?\s*\d{1,3}(?:,\d{3})+""", RegexOption.IGNORE_CASE).containsMatchIn(this) ||
            Regex("""\d{1,2}:\d{2}""").containsMatchIn(this) ||
            isBareAmountLike()

    private fun String.isBareAmountLike(): Boolean =
        Regex("""^[^\p{L}]*\d+(?:[,.．]\d{1,2})?[^\p{L}]*$""").matches(this) ||
            (count { it.isCjk() } <= 1 && Regex("""\d{1,5}[.．]\d{1,2}""").containsMatchIn(this))

    private fun String.isDateLike(): Boolean =
        Regex("""^\d{1,2}月\d{1,2}日$""").matches(this) ||
            Regex("""^\d{1,2}/\d{1,2}(?:\s+\d{1,2}:\d{2})?$""").matches(this)

    private fun String.isOnlyCategoryOrStatus(): Boolean =
        this in knownCategoryLabels + setOf("正常")

    private fun String.hasLedgerHistoryNoise(): Boolean =
        Regex("""\d+\s*条\s*记账""").containsMatchIn(this)

    private fun String.isLikelyDamagedMerchant(): Boolean {
        if (isBlank()) return true
        if (knownCategoryLabels.contains(this)) return true
        if (containsLedgerNavigationNoise()) return true
        if (isLatinOnlyOcrNoise()) return true
        val cjkChars = count { it.isCjk() }
        val symbolChars = count { !it.isLetterOrDigit() && !it.isWhitespace() }
        if (cjkChars >= 2 && symbolChars == 0) return false
        if (cjkChars >= 4 && symbolChars <= max(4, cjkChars / 2)) return false
        val meaningfulChars = count { it.isLetterOrDigit() || it in "店公司服务外卖超市会员租车用车餐饮咖啡茶饮" }
        return length <= 2 || symbolChars >= meaningfulChars
    }

    private fun String.isLatinOnlyOcrNoise(): Boolean {
        val trusted = listOf(
            "ChatGPT", "Claude", "OpenAI", "Codex", "Apple",
            "iPhone", "iPad", "MacBook", "AirPods", "OPPO", "Samsung"
        )
        if (trusted.any { contains(it, ignoreCase = true) }) return false
        val hasCjk = any { it.isCjk() }
        if (hasCjk) return false
        val latinLetters = count { it.isLetter() }
        return latinLetters > 0
    }

    private fun Char.isCjk(): Boolean =
        this in '\u4E00'..'\u9FFF' ||
            this in '\u3400'..'\u4DBF' ||
            this in '\uF900'..'\uFAFF'

    private fun String.isNoiseLine(): Boolean =
        cleanMerchant(this).length < 2 ||
            Regex("""^[\p{P}\p{S}\s]+$""").matches(this) ||
            Regex("""^[A-Z]{1,2}$""").matches(this)

    private fun String.containsAny(vararg keywords: String): Boolean =
        keywords.any { contains(it, ignoreCase = true) }

    private fun String.containsLedgerNavigationNoise(): Boolean =
        Regex("""周\s*[|｜]\s*月\s*[|｜]\s*年""").containsMatchIn(this) ||
            this in setOf("周", "月", "年", "支出", "收入", "全部", "筛选")

    private fun String.containsLedgerSummaryNoise(): Boolean =
        Regex("""\d+\s*条\s*记账""").containsMatchIn(this) ||
            Regex("""支出\s*[:：]?\s*[¥￥Y]?\s*\d""").containsMatchIn(this) ||
            Regex("""收入\s*[:：]?\s*[¥￥Y]?\s*[O0]""").containsMatchIn(this)

    private val knownCategoryLabels = setOf(
        "购物", "餐饮", "出行", "居住", "娱乐", "学习", "会员", "日用", "数码", "正餐", "早餐", "零食", "交通", "通讯", "服饰",
        "家居", "住房", "旅行", "美容", "医疗", "教育", "公益", "缴费", "其他", "转账", "正常", "烟酒",
        "早午晚餐", "饮料咖啡", "零食水果", "外卖聚餐", "打车公交", "地铁高铁", "飞机出行", "加油停车", "共享出行",
        "房租房贷", "水电燃气", "物业维修", "家居家电", "生活杂费", "衣物鞋包", "数码硬件", "个护清洁", "日用百货",
        "电商购物", "AI", "其他会员", "休闲玩乐", "游戏充值", "电影演出", "旅游度假", "数字内容",
        "课程培训", "书籍资料", "考试证书", "专业资料", "学习工具", "红包礼金", "礼物", "聚会", "组织会费",
        "社交往来", "药品", "门诊医院", "体检", "保险", "健康用品", "手机话费", "宽带网络", "网络服务",
        "公益捐赠", "寺庙香火", "其他捐赠", "其他消费",
        "船食", "好食", "安食", "正養", "正脊", "正者", "正料", "正答", "交遥", "交逼", "衣通"
    )

    private fun extractTimestamp(text: String, importedAt: Long, zoneId: ZoneId): Long {
        chineseDateTimePattern.find(text)?.let { match ->
            val values = match.groupValues
            val time = runCatching { LocalTime.parse(values[4], DateTimeFormatter.ofPattern("H:mm")) }.getOrNull()
            if (time != null) {
                val dateTime = LocalDateTime.of(
                    values[1].toInt(),
                    values[2].toInt(),
                    values[3].toInt(),
                    time.hour,
                    time.minute
                )
                return dateTime.atZone(zoneId).toInstant().toEpochMilli()
            }
        }

        fullDateTimePatterns.forEach { formatter ->
            val candidate = Regex("""\d{4}[-/]\d{1,2}[-/]\d{1,2}\s+\d{1,2}:\d{2}(?::\d{2})?""")
                .find(text)
                ?.value
                ?.replace("/", "-")
            val parsed = candidate?.let { runCatching { LocalDateTime.parse(it, formatter) }.getOrNull() }
            if (parsed != null) return parsed.atZone(zoneId).toInstant().toEpochMilli()
        }

        val importedDate = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(importedAt), zoneId).toLocalDate()
        val date = datePattern.find(text)
            ?.groupValues
            ?.getOrNull(1)
            ?.replace("/", "-")
            ?.let { raw ->
                runCatching {
                    val parts = raw.split("-").map { it.toInt() }
                    LocalDate.of(parts[0], parts[1], parts[2])
                }.getOrNull()
            }
            ?: importedDate
        val time = timePattern.find(text)
            ?.groupValues
            ?.getOrNull(1)
            ?.let { runCatching { LocalTime.parse(it, DateTimeFormatter.ofPattern("H:mm")) }.getOrNull() }
            ?: LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(importedAt), zoneId).toLocalTime().withSecond(0).withNano(0)

        return LocalDateTime.of(date, time).atZone(zoneId).toInstant().toEpochMilli()
    }
}
