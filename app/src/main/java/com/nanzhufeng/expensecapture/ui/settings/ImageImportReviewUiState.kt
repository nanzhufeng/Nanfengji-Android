package com.nanzhufeng.expensecapture.ui.settings

import com.nanzhufeng.expensecapture.data.importexport.ImageImportReviewDraft
import com.nanzhufeng.expensecapture.data.importexport.ImageImportReviewDraftSession
import com.nanzhufeng.expensecapture.data.importexport.ImageImportReviewEngine
import com.nanzhufeng.expensecapture.data.importexport.ImageImportReviewResult
import com.nanzhufeng.expensecapture.data.importexport.ImageImportReviewResolution
import com.nanzhufeng.expensecapture.data.importexport.ImageImportReviewManualAddition
import com.nanzhufeng.expensecapture.data.importexport.ImageImportReviewSource
import com.nanzhufeng.expensecapture.data.importexport.ImageImportReviewSourceFactory
import com.nanzhufeng.expensecapture.data.importexport.ImportReport
import java.time.LocalDate

/** Activity-memory state for the non-persistent image-import review page. */
internal data class ImageImportReviewUiState(
    val source: ImageImportReviewSource,
    val draft: ImageImportReviewDraft = ImageImportReviewDraft(),
    val selectedDay: LocalDate? = source.dayEvidence.minByOrNull { it.date }?.date
) {
    val reviewResult: ImageImportReviewResult
        get() = ImageImportReviewEngine.reconcile(source, draft)

    fun withGroupResolution(groupId: String, resolution: ImageImportReviewResolution): ImageImportReviewUiState =
        copy(draft = draft.copy(groupResolutions = draft.groupResolutions + (groupId to resolution)))

    fun withManualAddition(addition: ImageImportReviewManualAddition): ImageImportReviewUiState =
        copy(draft = draft.copy(manualAdditions = draft.manualAdditions.filterNot { it.id == addition.id } + addition))

    /** 仅从本次复核草稿移除；未写入账本前不触碰任何正式流水。 */
    fun withoutManualAddition(additionId: String): ImageImportReviewUiState =
        copy(draft = draft.copy(manualAdditions = draft.manualAdditions.filterNot { it.id == additionId }))

    companion object {
        fun from(report: ImportReport): ImageImportReviewUiState =
            ImageImportReviewUiState(source = ImageImportReviewSourceFactory.fromReport(report))

        fun fromSession(session: ImageImportReviewDraftSession): ImageImportReviewUiState =
            ImageImportReviewUiState(
                source = ImageImportReviewSourceFactory.fromReport(session.sourceReport),
                draft = session.draft,
                selectedDay = session.selectedDay
            )
    }

    fun toSession(): ImageImportReviewDraftSession =
        ImageImportReviewDraftSession(
            sourceReport = source.baseReport,
            draft = draft,
            selectedDay = selectedDay
        )
}

internal fun shouldOfferImageImportReview(report: ImportReport): Boolean =
    report.hasImageReviewWork

/** Restore only this report's draft; a different import must never inherit old decisions. */
internal fun restoreImageImportReviewState(
    report: ImportReport?,
    session: ImageImportReviewDraftSession?
): ImageImportReviewUiState? {
    val restored = session?.let(ImageImportReviewUiState::fromSession)
    if (report == null) return restored
    if (report.isCompletedImageReviewReport) return ImageImportReviewUiState.from(report)
    if (restored != null && (report == session.sourceReport || report == restored.reviewResult.report)) return restored
    return ImageImportReviewUiState.from(report)
}
