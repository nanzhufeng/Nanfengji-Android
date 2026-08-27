package com.nanzhufeng.expensecapture.data.parser

import com.nanzhufeng.expensecapture.data.importexport.OcrLineBox
import com.nanzhufeng.expensecapture.data.importexport.OcrRecognitionEvidence
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToLong

enum class ImageCandidateParsePath { SPATIAL_ROW, TEXT, TEXT_AGGREGATE }

enum class ImageMerchantQuality { READABLE, CATEGORY_ONLY, DAMAGED, NUMERIC_ONLY, NOISE }

enum class ImageCandidateDecisionStatus { PASSTHROUGH, RESOLVED, UNRESOLVED }

data class ImageCandidateFieldEvidence(
    val text: String,
    val rowIndex: Int?,
    val lineBox: OcrLineBox?,
    val usedImportedAtFallback: Boolean = false
)

data class ImageExpenseCandidate(
    val event: ParsedExpenseEvent,
    val origin: OcrRecognitionEvidence,
    val parsePath: ImageCandidateParsePath,
    val dateTimeEvidence: ImageCandidateFieldEvidence,
    val merchantEvidence: ImageCandidateFieldEvidence,
    val amountEvidence: ImageCandidateFieldEvidence,
    val merchantQuality: ImageMerchantQuality,
    val hasDayTotalSupport: Boolean
)

data class ImageCandidateDecision(
    val groupId: String,
    val status: ImageCandidateDecisionStatus,
    val candidates: List<ImageExpenseCandidate>,
    val selectedEvent: ParsedExpenseEvent?,
    val selectedSource: String,
    val selectedPosition: String,
    val reason: String
)

data class ImageCandidateArbitrationResult(
    val acceptedEvents: List<ParsedExpenseEvent>,
    val decisions: List<ImageCandidateDecision>
)

object ImageCandidateArbitrator {
    fun arbitrate(candidates: List<ImageExpenseCandidate>): ImageCandidateArbitrationResult {
        if (candidates.isEmpty()) return ImageCandidateArbitrationResult(emptyList(), emptyList())
        val spatialCandidates = candidates.filter { it.parsePath == ImageCandidateParsePath.SPATIAL_ROW }
        val conflictingAggregateFallbacks = candidates.filter { candidate ->
            candidate.parsePath == ImageCandidateParsePath.TEXT_AGGREGATE &&
                spatialCandidates.any { spatial -> candidate.sameMinuteAndMerchantAs(spatial) } &&
                spatialCandidates.none { spatial ->
                    candidate.sameMinuteAndMerchantAs(spatial) &&
                        candidate.event.amount.toCents() == spatial.event.amount.toCents()
                }
        }
        val primaryCandidates = candidates.filterNot { it in conflictingAggregateFallbacks }
        val groups = mutableListOf<MutableList<ImageExpenseCandidate>>()
        primaryCandidates.sortedWith(compareBy<ImageExpenseCandidate> { it.event.timestamp }.thenBy { it.event.merchant })
            .forEach { candidate ->
                val group = groups.firstOrNull { existing -> existing.any { it.mightDescribeSameEvent(candidate) } }
                if (group == null) groups += mutableListOf(candidate) else group += candidate
            }
        val aggregateConflictDecisions = conflictingAggregateFallbacks
            .groupBy { candidate ->
                "${candidate.event.timestamp / 60_000L}:${candidate.event.normalizedMerchant}"
            }
            .values
            .map { conflicts ->
                ImageCandidateDecision(
                    groupId = conflicts.joinToString("|") { candidate ->
                        "${candidate.event.timestamp / 60_000L}:${candidate.event.amount.toCents()}:${candidate.event.normalizedMerchant}"
                    },
                    status = ImageCandidateDecisionStatus.UNRESOLVED,
                    candidates = conflicts,
                    selectedEvent = null,
                    selectedSource = "",
                    selectedPosition = "",
                    reason = "汇总文本金额与空间行冲突，仅供人工复核"
                )
            }
        val decisions = groups.map(::decide) + aggregateConflictDecisions
        return ImageCandidateArbitrationResult(
            acceptedEvents = decisions.mapNotNull { it.selectedEvent },
            decisions = decisions
        )
    }

    private fun decide(candidates: List<ImageExpenseCandidate>): ImageCandidateDecision {
        val groupId = candidates.joinToString("|") { candidate ->
            "${candidate.event.timestamp / 60_000L}:${candidate.event.amount.toCents()}:${candidate.event.normalizedMerchant}"
        }
        if (candidates.all { it.merchantQuality == ImageMerchantQuality.CATEGORY_ONLY }) {
            return ImageCandidateDecision(
                groupId, ImageCandidateDecisionStatus.UNRESOLVED, candidates, null, "", "",
                "原图没有可安全采用的商家名称，已用分类预填并保留金额与时间"
            )
        }
        if (candidates.size == 1) {
            val candidate = candidates.single()
            return ImageCandidateDecision(
                groupId, ImageCandidateDecisionStatus.PASSTHROUGH, candidates, candidate.event,
                candidate.origin.toDisplaySummary(), candidate.positionSummary(), "无同笔冲突候选"
            )
        }

        val exactSpatialConsensus = candidates.filter { it.parsePath == ImageCandidateParsePath.SPATIAL_ROW }
        val hasRepeatedSourceRow = exactSpatialConsensus.indices.any { left ->
            ((left + 1) until exactSpatialConsensus.size).any { right ->
                exactSpatialConsensus[left].sameSpatialLedgerRowAs(exactSpatialConsensus[right])
            }
        }
        if (
            exactSpatialConsensus.size > 1 &&
            candidates.all { it.sameIdentityAs(candidates.first()) } &&
            hasRepeatedSourceRow &&
            exactSpatialConsensus.map { it.origin }.distinct().size > 1
        ) {
            val selected = exactSpatialConsensus.maxBy { it.event.confidence }
            return ImageCandidateDecision(
                groupId, ImageCandidateDecisionStatus.RESOLVED, candidates, selected.event,
                selected.origin.toDisplaySummary(), selected.positionSummary(),
                "独立空间识别在同一原图行上完全一致"
            )
        }

        val strong = candidates.filter { it.hasSpatialRowBinding() }
        if (strong.size == 1) {
            val selected = strong.single()
            return ImageCandidateDecision(
                groupId, ImageCandidateDecisionStatus.RESOLVED, candidates, selected.event,
                selected.origin.toDisplaySummary(), selected.positionSummary(), "空间行证据完整，压制低质量重复候选"
            )
        }
        if (strong.size > 1 && strong.all { it.sameIdentityAs(strong.first()) }) {
            val selected = strong.maxBy { it.event.confidence }
            return ImageCandidateDecision(
                groupId, ImageCandidateDecisionStatus.RESOLVED, candidates, selected.event,
                selected.origin.toDisplaySummary(), selected.positionSummary(), "多个空间行候选一致"
            )
        }
        if (strong.size > 1 && strong.all { it.isSameSpatialOcrVariantOf(strong.first()) }) {
            val selected = strong.bestMerchantConsensusCandidate()
            return ImageCandidateDecision(
                groupId, ImageCandidateDecisionStatus.RESOLVED, candidates, selected.event,
                selected.origin.toDisplaySummary(), selected.positionSummary(), "同一空间行或重叠分段的 OCR 变体一致"
            )
        }
        val dualPath = candidates.groupBy { it.identityKey() }
            .values
            .filter { variants ->
                variants.map { it.origin }.distinct().size >= 2 &&
                    variants.any { it.hasReadableMerchantAndAmount() }
            }
            .maxWithOrNull(
                compareBy<List<ImageExpenseCandidate>> { variants ->
                    variants.filter { it.parsePath == ImageCandidateParsePath.SPATIAL_ROW }
                        .map { it.origin }
                        .distinct()
                        .size
                }
                    .thenBy { variants -> variants.count { it.parsePath == ImageCandidateParsePath.SPATIAL_ROW } }
                    .thenBy { variants -> variants.map { it.origin }.distinct().size }
                    .thenBy { variants -> variants.sumOf { it.event.confidence } }
            )
        if (dualPath != null) {
            val selected = dualPath.maxBy { it.event.confidence }
            return ImageCandidateDecision(
                groupId, ImageCandidateDecisionStatus.RESOLVED, candidates, selected.event,
                selected.origin.toDisplaySummary(), selected.positionSummary(), "独立识别路径一致"
            )
        }
        return ImageCandidateDecision(
            groupId, ImageCandidateDecisionStatus.UNRESOLVED, candidates, null, "", "",
            "候选证据不足或冲突未决"
        )
    }

    private fun ImageExpenseCandidate.mightDescribeSameEvent(other: ImageExpenseCandidate): Boolean {
        val sameDay = Instant.ofEpochMilli(event.timestamp).atZone(ZoneId.systemDefault()).toLocalDate() ==
            Instant.ofEpochMilli(other.event.timestamp).atZone(ZoneId.systemDefault()).toLocalDate()
        if (!sameDay || abs(event.timestamp - other.event.timestamp) > 60_000L) return false
        val sameMerchant = event.normalizedMerchant.isNotBlank() && event.normalizedMerchant == other.event.normalizedMerchant
        val sameAmount = event.amount.toCents() == other.event.amount.toCents()
        if (sameMerchant) {
            if (sameAmount) return true
            val bothSpatial = parsePath == ImageCandidateParsePath.SPATIAL_ROW &&
                other.parsePath == ImageCandidateParsePath.SPATIAL_ROW
            if (bothSpatial) return hasSameSourceCoordinateRowAs(other)
            val bothTextOnly = parsePath != ImageCandidateParsePath.SPATIAL_ROW &&
                other.parsePath != ImageCandidateParsePath.SPATIAL_ROW
            return bothTextOnly
        }
        if (!sameAmount) return false
        return sameSpatialLedgerRowAs(other) ||
            (hasOverlappingSourceSegmentWith(other) && event.normalizedMerchant.isLikelyOcrVariantOf(other.event.normalizedMerchant))
    }

    private fun ImageExpenseCandidate.sameMinuteAndMerchantAs(other: ImageExpenseCandidate): Boolean =
        event.timestamp / 60_000L == other.event.timestamp / 60_000L &&
            event.normalizedMerchant.isNotBlank() &&
            other.event.normalizedMerchant.isNotBlank() &&
            (event.normalizedMerchant == other.event.normalizedMerchant ||
                event.normalizedMerchant.isPlausibleAggregateOcrVariantOf(other.event.normalizedMerchant))

    private fun String.isPlausibleAggregateOcrVariantOf(other: String): Boolean {
        if (isBlank() || other.isBlank()) return false
        val tolerance = maxOf(2, minOf(length, other.length) / 8)
        return kotlin.math.abs(length - other.length) <= tolerance && editDistanceTo(other) <= tolerance
    }

    private fun ImageExpenseCandidate.isSameSpatialOcrVariantOf(other: ImageExpenseCandidate): Boolean =
        event.timestamp / 60_000L == other.event.timestamp / 60_000L &&
            event.amount.toCents() == other.event.amount.toCents() &&
            (sameSpatialLedgerRowAs(other) ||
                (hasOverlappingSourceSegmentWith(other) && event.normalizedMerchant.isLikelyOcrVariantOf(other.event.normalizedMerchant)))

    private fun ImageExpenseCandidate.sameSpatialLedgerRowAs(other: ImageExpenseCandidate): Boolean =
        parsePath == ImageCandidateParsePath.SPATIAL_ROW &&
            other.parsePath == ImageCandidateParsePath.SPATIAL_ROW &&
            amountEvidence.rowIndex != null && other.amountEvidence.rowIndex != null &&
            amountEvidence.lineBox != null && other.amountEvidence.lineBox != null &&
            (
                (
                    origin.segmentTop == other.origin.segmentTop &&
                        origin.segmentBottom == other.origin.segmentBottom &&
                        abs(amountEvidence.rowIndex - other.amountEvidence.rowIndex) <= 1
                    ) ||
                    hasSameSourceCoordinateRowAs(other)
                )

    private fun ImageExpenseCandidate.hasSameSourceCoordinateRowAs(other: ImageExpenseCandidate): Boolean {
        val leftMerchant = merchantEvidence.lineBox ?: return false
        val rightMerchant = other.merchantEvidence.lineBox ?: return false
        val leftAmount = amountEvidence.lineBox ?: return false
        val rightAmount = other.amountEvidence.lineBox ?: return false
        val sameSource = origin.sourceImageWidth > 0 && origin.sourceImageHeight > 0 &&
            origin.sourceImageWidth == other.origin.sourceImageWidth &&
            origin.sourceImageHeight == other.origin.sourceImageHeight
        return sameSource && leftMerchant.sameSourceFieldAs(rightMerchant) && leftAmount.sameSourceFieldAs(rightAmount)
    }

    private fun OcrLineBox.sameSourceFieldAs(other: OcrLineBox): Boolean {
        val verticalTolerance = maxOf(height, other.height, SOURCE_ROW_TOLERANCE)
        val horizontalTolerance = maxOf(height, other.height, SOURCE_COLUMN_TOLERANCE)
        return abs(centerY - other.centerY) <= verticalTolerance &&
            abs(left - other.left) <= horizontalTolerance &&
            abs(right - other.right) <= maxOf(horizontalTolerance * 2, SOURCE_RIGHT_EDGE_TOLERANCE)
    }

    /** Picks the OCR medoid, avoiding arbitrary first/longest-name choices. */
    private fun List<ImageExpenseCandidate>.bestMerchantConsensusCandidate(): ImageExpenseCandidate =
        minWithOrNull(
            compareBy<ImageExpenseCandidate> { candidate ->
                val merchant = candidate.event.normalizedMerchant
                sumOf { other -> merchant.editDistanceTo(other.event.normalizedMerchant) }
            }.thenByDescending { it.event.confidence }
        ) ?: first()

    private fun String.editDistanceTo(other: String): Int {
        val row = IntArray(other.length + 1) { it }
        forEachIndexed { leftIndex, leftChar ->
            var diagonal = row[0]
            row[0] = leftIndex + 1
            other.forEachIndexed { rightIndex, rightChar ->
                val above = row[rightIndex + 1]
                row[rightIndex + 1] = minOf(
                    row[rightIndex + 1] + 1,
                    row[rightIndex] + 1,
                    diagonal + if (leftChar == rightChar) 0 else 1
                )
                diagonal = above
            }
        }
        return row.last()
    }

    private fun ImageExpenseCandidate.hasOverlappingSourceSegmentWith(other: ImageExpenseCandidate): Boolean =
        origin.sourceImageWidth == other.origin.sourceImageWidth &&
            origin.sourceImageHeight == other.origin.sourceImageHeight &&
            minOf(origin.segmentBottom, other.origin.segmentBottom) > maxOf(origin.segmentTop, other.origin.segmentTop)

    private fun String.isLikelyOcrVariantOf(other: String): Boolean {
        if (isBlank() || other.isBlank()) return false
        if (this == other) return true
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
        return edits + (if (longIndex < longer.length) 1 else 0) <= 1
    }

    private fun ImageExpenseCandidate.hasSpatialRowBinding(): Boolean {
        val date = dateTimeEvidence.lineBox ?: return false
        val merchant = merchantEvidence.lineBox ?: return false
        val amount = amountEvidence.lineBox ?: return false
        val sameOrAdjacentRow = listOf(dateTimeEvidence.rowIndex, merchantEvidence.rowIndex, amountEvidence.rowIndex)
            .filterNotNull()
            .let { rows -> rows.isNotEmpty() && rows.max() - rows.min() <= 1 }
        return parsePath == ImageCandidateParsePath.SPATIAL_ROW &&
            merchantQuality == ImageMerchantQuality.READABLE &&
            !dateTimeEvidence.usedImportedAtFallback && sameOrAdjacentRow &&
            amount.left >= merchant.right && amount.centerY >= merchant.top - merchant.height && amount.centerY <= merchant.bottom + merchant.height
    }

    private fun ImageExpenseCandidate.hasReadableMerchantAndAmount(): Boolean =
        merchantQuality == ImageMerchantQuality.READABLE && amountEvidence.lineBox != null

    private fun ImageExpenseCandidate.sameIdentityAs(other: ImageExpenseCandidate): Boolean = identityKey() == other.identityKey()

    private fun ImageExpenseCandidate.identityKey(): String =
        "${event.timestamp / 60_000L}:${event.amount.toCents()}:${event.normalizedMerchant}"

    private fun ImageExpenseCandidate.positionSummary(): String =
        listOfNotNull(dateTimeEvidence.rowIndex, merchantEvidence.rowIndex, amountEvidence.rowIndex)
            .distinct().sorted().joinToString(prefix = "行 ")

    private fun Double.toCents(): Long = (this * 100).roundToLong()

    private const val SOURCE_ROW_TOLERANCE = 16
    private const val SOURCE_COLUMN_TOLERANCE = 24
    private const val SOURCE_RIGHT_EDGE_TOLERANCE = 48
}
