package com.nanzhufeng.expensecapture.data.importexport

/** 手动图片导入的结构化分级；同一张图可以同时产生多种结果。 */
enum class ImageImportOutcomeKind {
    READY_TO_IMPORT,
    IMPORTED,
    DUPLICATE,
    REQUIRES_REVIEW,
    RETRYABLE_FAILURE,
    IGNORED
}

data class ImageImportOutcome(
    val imageIndex: Int,
    val kind: ImageImportOutcomeKind,
    val count: Int = 1,
    val reason: String = "",
    val evidenceId: Long? = null
)

enum class ImageImportDisposition {
    READY_TO_IMPORT,
    REQUIRES_REVIEW,
    RETRYABLE_FAILURE,
    IGNORED
}
