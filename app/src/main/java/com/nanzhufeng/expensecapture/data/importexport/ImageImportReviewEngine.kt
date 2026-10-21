package com.nanzhufeng.expensecapture.data.importexport

import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToLong

/** Source-backed daily total attached to one selected image during manual review. */
data class ImageImportDayEvidence(
    val imageIndex: Int,
    val date: LocalDate,
    val expectedCents: Long,
    val parsedCents: Long,
    val parsedCount: Int
)

data class ImageImportReviewEntry(
    val id: String,
    val event: ParsedExpenseEvent,
    val imageIndex: Int? = null
)

data class ImageImportReviewCandidate(
    val id: String,
    val event: ParsedExpenseEvent,
    val sourceSummary: String,
    val imageIndex: Int? = null,
    /** 由整段 OCR 文本拼出的回退候选，没有可供人工逐行核对的位置。 */
    val isAggregateFallback: Boolean = false
)

data class ImageImportReviewGroup(
    val id: String,
    val day: LocalDate?,
    val candidates: List<ImageImportReviewCandidate>,
    /** The original source image remains addressable even when OCR produced no candidate. */
    val imageIndex: Int? = candidates.firstOrNull()?.imageIndex,
    val reason: String = "",
    val kind: ImageImportReviewGroupKind = ImageImportReviewGroupKind.CANDIDATE
)

enum class ImageImportReviewGroupKind {
    CANDIDATE,
    RECONCILIATION,
    RECOGNITION_FAILURE,
    WRITE_REJECTED
}

data class ImageImportReviewSource(
    val baseReport: ImportReport,
    val dayEvidence: List<ImageImportDayEvidence>,
    val parsedEntries: List<ImageImportReviewEntry>,
    val unresolvedGroups: List<ImageImportReviewGroup>
)

sealed interface ImageImportReviewResolution {
    data class Adopt(
        val candidateId: String,
        val reviewedEvent: ParsedExpenseEvent,
        val reviewedAgainstSource: Boolean,
        val reviewNote: String
    ) : ImageImportReviewResolution

    data class Reject(
        val reviewedAgainstSource: Boolean,
        val reviewNote: String
    ) : ImageImportReviewResolution
}

data class ImageImportReviewDraft(
    val excludedEntryIds: Set<String> = emptySet(),
    val entryOverrides: Map<String, ParsedExpenseEvent> = emptyMap(),
    val groupResolutions: Map<String, ImageImportReviewResolution> = emptyMap(),
    val manualAdditions: List<ImageImportReviewManualAddition> = emptyList()
)

/** A user-supplied row is admissible only when its exact source image was reviewed. */
data class ImageImportReviewManualAddition(
    val id: String,
    val imageIndex: Int,
    val event: ParsedExpenseEvent,
    val reviewedAgainstSource: Boolean,
    val reviewNote: String
) {
    companion object {
        /** 同一原图日内，只有同一时间、金额和商户才视为同一条草稿并允许覆盖。 */
        fun idFor(imageIndex: Int, date: LocalDate, event: ParsedExpenseEvent): String {
            val cents = (event.amount * 100).roundToLong()
            val merchant = event.normalizedMerchant.ifBlank { event.merchant }
                .trim()
                .lowercase()
                .replace("|", "∣")
            return "manual:$imageIndex:$date:${event.timestamp}:$cents:$merchant"
        }
    }
}

data class ImageImportReviewResult(
    val report: ImportReport,
    val remainingBlockers: List<String>,
    val canCommit: Boolean,
    val resolvedGroupIds: Set<String> = emptySet()
)

/** Rebuilds a review-safe source from the formal preview report, without Room access. */
object ImageImportReviewSourceFactory {
    fun fromReport(report: ImportReport): ImageImportReviewSource {
        if (report.isCompletedImageReviewReport) {
            return ImageImportReviewSource(
                baseReport = report,
                dayEvidence = report.imageDayEvidence,
                parsedEntries = emptyList(),
                unresolvedGroups = emptyList()
            )
        }
        val zone = ZoneId.systemDefault()
        val expectedByDay = report.imageDayEvidence.groupBy(ImageImportDayEvidence::date)
            .mapNotNull { (date, evidence) ->
                evidence.map(ImageImportDayEvidence::expectedCents).distinct().singleOrNull()?.let { date to it }
            }
            .toMap()
        val parsedByDay = report.pendingImageEvents.groupBy { event ->
            Instant.ofEpochMilli(event.timestamp).atZone(zone).toLocalDate()
        }.mapValues { (_, events) -> events.sumOf { (it.amount * 100).roundToLong() } }
        val globallyBalancedDays = expectedByDay
            .filter { (date, expectedCents) -> parsedByDay[date] == expectedCents }
            .keys
        val mismatchedSourceDays = expectedByDay
            .filter { (date, expectedCents) -> parsedByDay[date] != expectedCents }
            .keys
        // imageReviewEntries 是逐图 OCR 证据，可能包含在跨图去重或日总额校验中已被剔除的行。
        // 人工复核只能编辑最终 canonical 事件；否则确认一次会把中间证据重新写回账本。
        val entriesByEvent = report.imageReviewEntries
            .groupBy(ImageImportReviewEntry::event)
            .mapValues { (_, entries) -> ArrayDeque(entries) }
        val parsedEntries = report.pendingImageEvents.mapIndexed { index, event ->
            entriesByEvent[event]?.removeFirstOrNull()
                ?: ImageImportReviewEntry("canonical:parsed:$index", event)
        }
        val unresolvedGroups = report.imageDiagnostics.flatMap { diagnostic ->
            diagnostic.candidateDecisions
                .filter { decision ->
                    decision.status == "UNRESOLVED" &&
                        !decision.isAggregateFallbackOnBalancedSourceDay(
                            diagnosticIndex = diagnostic.index,
                            dayEvidence = report.imageDayEvidence,
                            zone = zone
                        ) && !decision.isCandidateOnGloballyBalancedSourceDay(globallyBalancedDays, zone)
                }
                .map { decision ->
                    val candidates = decision.candidates.map { candidate ->
                        candidate.copy(imageIndex = candidate.imageIndex ?: diagnostic.index)
                    }
                    ImageImportReviewGroup(
                        id = decision.groupId,
                        day = candidates.firstOrNull()?.event?.let { event ->
                            Instant.ofEpochMilli(event.timestamp).atZone(zone).toLocalDate()
                        },
                        candidates = candidates,
                        imageIndex = candidates.firstOrNull()?.imageIndex ?: diagnostic.index,
                        reason = decision.reason,
                        kind = decision.groupKind()
                    )
                }
        }.toMutableList()
        val candidateDays = unresolvedGroups
            .filter { it.candidates.isNotEmpty() }
            .mapNotNull(ImageImportReviewGroup::day)
            .toSet()
        if (expectedByDay.isNotEmpty() && mismatchedSourceDays.all { it in candidateDays }) {
            unresolvedGroups.removeAll { group ->
                group.kind == ImageImportReviewGroupKind.RECONCILIATION && group.candidates.isEmpty()
            }
        }
        report.imageOutcomes
            .filter { it.kind == ImageImportOutcomeKind.RETRYABLE_FAILURE }
            .forEach { outcome ->
                val groupId = "image:${outcome.imageIndex}:recognition-failure"
                if (unresolvedGroups.none { it.id == groupId }) {
                    unresolvedGroups += ImageImportReviewGroup(
                        id = groupId,
                        day = null,
                        candidates = emptyList(),
                        imageIndex = outcome.imageIndex,
                        reason = outcome.reason.ifBlank { "图片识别失败" },
                        kind = ImageImportReviewGroupKind.RECOGNITION_FAILURE
                    )
                }
            }
        return ImageImportReviewSource(
            baseReport = report,
            dayEvidence = report.imageDayEvidence,
            parsedEntries = parsedEntries,
            unresolvedGroups = unresolvedGroups
        )
    }

    fun actionableReviewCount(report: ImportReport): Int {
        if (report.isCompletedImageReviewReport) return 0
        val hasStructuredDecisions = report.imageDiagnostics.any { it.candidateDecisions.isNotEmpty() }
        if (!hasStructuredDecisions) {
            return report.imageOutcomes
                .filter { it.kind == ImageImportOutcomeKind.REQUIRES_REVIEW }
                .sumOf { it.count }
        }
        return fromReport(report).unresolvedGroups.count { group ->
            group.kind != ImageImportReviewGroupKind.RECOGNITION_FAILURE
        }
    }

    private fun ImageCandidateDecisionDiagnostic.groupKind(): ImageImportReviewGroupKind = when {
        groupId.endsWith(":recognition-failure") -> ImageImportReviewGroupKind.RECOGNITION_FAILURE
        ":write-rejected:" in groupId -> ImageImportReviewGroupKind.WRITE_REJECTED
        candidates.isEmpty() -> ImageImportReviewGroupKind.RECONCILIATION
        else -> ImageImportReviewGroupKind.CANDIDATE
    }

    /**
     * 无行号/位置的整段文本回退不能让用户据此“按原图采用”。
     * 若其对应原图日已经精确闭合，仅保留在诊断中，不把它升级为复核阻断。
     */
    private fun ImageCandidateDecisionDiagnostic.isAggregateFallbackOnBalancedSourceDay(
        diagnosticIndex: Int,
        dayEvidence: List<ImageImportDayEvidence>,
        zone: ZoneId
    ): Boolean {
        if (candidates.isEmpty() || candidates.any { !it.isAggregateFallback }) return false
        return candidates.all { candidate ->
            val date = Instant.ofEpochMilli(candidate.event.timestamp).atZone(zone).toLocalDate()
            val imageIndex = candidate.imageIndex ?: diagnosticIndex
            dayEvidence.any { evidence ->
                evidence.imageIndex == imageIndex &&
                    evidence.date == date &&
                    evidence.expectedCents == evidence.parsedCents
            }
        }
    }

    private fun ImageCandidateDecisionDiagnostic.isCandidateOnGloballyBalancedSourceDay(
        globallyBalancedDays: Set<LocalDate>,
        zone: ZoneId
    ): Boolean {
        if (candidates.isEmpty()) return false
        return candidates.all { candidate ->
            Instant.ofEpochMilli(candidate.event.timestamp).atZone(zone).toLocalDate() in globallyBalancedDays
        }
    }
}

/**
 * Pure, non-persistent review layer. It deliberately refuses to infer a candidate from a
 * reconciliation difference: the caller must submit a source-reviewed group resolution.
 */
object ImageImportReviewEngine {
    fun reconcile(source: ImageImportReviewSource, draft: ImageImportReviewDraft): ImageImportReviewResult {
        if (source.baseReport.isCompletedImageReviewReport) {
            return ImageImportReviewResult(
                report = source.baseReport,
                remainingBlockers = emptyList(),
                canCommit = true
            )
        }
        val blockers = mutableListOf<String>()
        val selectedEntries = source.parsedEntries
            .filterNot { entry -> entry.id in draft.excludedEntryIds }
            .map { entry -> entry.copy(event = draft.entryOverrides[entry.id] ?: entry.event) }
            .toMutableList()
        val resolvedGroupIds = mutableSetOf<String>()

        source.unresolvedGroups.forEach { group ->
            when (val resolution = draft.groupResolutions[group.id]) {
                null -> blockers += "${group.day.displayLabel()} 存在未决 OCR 候选"
                is ImageImportReviewResolution.Reject -> {
                    if (!resolution.reviewedAgainstSource) {
                        blockers += "${group.day.displayLabel()} 的拒绝尚未确认已核对原图"
                    } else {
                        resolvedGroupIds += group.id
                    }
                }
                is ImageImportReviewResolution.Adopt -> {
                    val candidate = group.candidates.firstOrNull { it.id == resolution.candidateId }
                    if (candidate == null) {
                        blockers += "${group.day.displayLabel()} 选择了不存在的 OCR 候选"
                    } else if (!resolution.reviewedAgainstSource) {
                        blockers += "${group.day.displayLabel()} 的采用尚未确认已核对原图"
                    } else if (!resolution.reviewedEvent.hasReviewableFields()) {
                        blockers += "${group.day.displayLabel()} 的人工复核明细不完整"
                    } else {
                        selectedEntries += ImageImportReviewEntry(
                            id = "review:${group.id}:${candidate.id}",
                            event = resolution.reviewedEvent,
                            imageIndex = candidate.imageIndex
                        )
                        resolvedGroupIds += group.id
                    }
                }
            }
        }

        draft.manualAdditions.forEach { addition ->
            when {
                !addition.reviewedAgainstSource -> {
                    blockers += "${addition.imageIndex}号原图的人工补录尚未确认已核对原图"
                }
                !addition.event.hasReviewableFields() -> {
                    blockers += "${addition.imageIndex}号原图的人工补录字段不完整"
                }
                else -> selectedEntries += ImageImportReviewEntry(
                    id = "manual:${addition.id}",
                    event = addition.event,
                    imageIndex = addition.imageIndex
                )
            }
        }

        val reviewedDiagnostics = source.baseReport.imageDiagnostics.map { diagnostic ->
            diagnostic.copy(
                candidateDecisions = diagnostic.candidateDecisions.map { decision ->
                    if (decision.groupId in resolvedGroupIds && decision.status == "UNRESOLVED") {
                        decision.copy(status = "RESOLVED", reason = "已人工原图复核")
                    } else {
                        decision
                    }
                }
            )
        }
        val selectedEvents = ImportReport.canonicalizeReviewedImageEvents(selectedEntries.map(ImageImportReviewEntry::event))
        val distinctBlockers = blockers.distinct()
        val selectedDayTotals = selectedEvents.groupBy { event ->
            Instant.ofEpochMilli(event.timestamp).atZone(ZoneId.systemDefault()).toLocalDate()
        }.mapValues { (_, events) -> events.sumOf { (it.amount * 100).roundToLong() } }
        val validatedDayKeys = if (distinctBlockers.isEmpty()) {
            source.dayEvidence.groupBy(ImageImportDayEvidence::date)
                .mapNotNull { (date, evidence) ->
                    val expected = evidence.map(ImageImportDayEvidence::expectedCents).distinct().singleOrNull()
                    date.toString().takeIf { expected != null && selectedDayTotals[date] == expected }
                }
                .toSet()
        } else {
            emptySet()
        }
        val report = source.baseReport.copy(
            parsedCount = selectedEvents.size,
            pendingImageEvents = selectedEvents,
            imageReviewEntries = selectedEntries,
            imageDiagnostics = reviewedDiagnostics,
            imageReconciliationBlockingReason = distinctBlockers.joinToString("\n"),
            validatedImageMonthKeys = if (distinctBlockers.isEmpty()) {
                ImportReport.buildValidatedImageMonthKeys(selectedEvents, reviewedDiagnostics)
            } else {
                emptySet()
            },
            validatedImageDayKeys = validatedDayKeys,
            message = if (distinctBlockers.isEmpty()) {
                if (selectedEvents.isEmpty()) "图片复核完成，没有新增流水" else "图片复核完成，准备写入 ${selectedEvents.size} 条"
            } else {
                "图片复核仍有 ${distinctBlockers.size} 项需要处理"
            }
        )
        return ImageImportReviewResult(
            report = report,
            remainingBlockers = distinctBlockers,
            canCommit = distinctBlockers.isEmpty(),
            resolvedGroupIds = resolvedGroupIds
        )
    }

    private fun ParsedExpenseEvent.hasReviewableFields(): Boolean =
        amount.isFinite() && amount > 0.0 && rawText.isNotBlank()

    private fun LocalDate?.displayLabel(): String = this?.toString() ?: "未知日期"
}
