package com.nanzhufeng.expensecapture.ui.settings

import com.nanzhufeng.expensecapture.data.importexport.ImageImportReviewCandidate
import com.nanzhufeng.expensecapture.data.importexport.ImageImportReviewDraft
import com.nanzhufeng.expensecapture.data.importexport.ImageImportReviewGroup
import com.nanzhufeng.expensecapture.data.importexport.ImageImportReviewResolution
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent

internal enum class ImageImportReviewCardKind {
    ORDER,
    NOTICE
}

/**
 * 只负责把导入引擎给出的事实映射成界面卡片，不在 UI 层重新推断订单。
 * 有候选才是可确认订单；无候选的差额或识别失败只能作为核对提醒。
 */
internal data class ImageImportReviewCard(
    val group: ImageImportReviewGroup,
    val kind: ImageImportReviewCardKind,
    val selectedCandidate: ImageImportReviewCandidate?,
    val prefilledEvent: ParsedExpenseEvent?,
    val isResolved: Boolean
)

internal data class ImageImportReviewSummary(
    val orderCount: Int,
    val noticeCount: Int,
    val imageCount: Int
)

internal object ImageImportReviewPresentationPolicy {
    fun summary(groups: List<ImageImportReviewGroup>): ImageImportReviewSummary =
        ImageImportReviewSummary(
            orderCount = groups.count { it.candidates.isNotEmpty() },
            noticeCount = groups.count { it.candidates.isEmpty() },
            imageCount = groups.mapNotNull { it.imageIndex }.distinct().size
        )

    fun cards(
        groups: List<ImageImportReviewGroup>,
        draft: ImageImportReviewDraft
    ): List<ImageImportReviewCard> = groups.map { cardFor(it, draft) }

    fun cardFor(
        group: ImageImportReviewGroup,
        draft: ImageImportReviewDraft
    ): ImageImportReviewCard {
        val resolution = draft.groupResolutions[group.id]
        val adoption = resolution as? ImageImportReviewResolution.Adopt
        val selectedCandidate = adoption?.let { saved ->
            group.candidates.firstOrNull { it.id == saved.candidateId }
        } ?: group.candidates.firstOrNull()
        return ImageImportReviewCard(
            group = group,
            kind = if (selectedCandidate == null) ImageImportReviewCardKind.NOTICE else ImageImportReviewCardKind.ORDER,
            selectedCandidate = selectedCandidate,
            prefilledEvent = adoption?.reviewedEvent ?: selectedCandidate?.event,
            isResolved = resolution != null
        )
    }
}
