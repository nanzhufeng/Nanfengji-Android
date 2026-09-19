package com.nanzhufeng.expensecapture.feedback

enum class IslandKind { INFO, PROCESSING, SUCCESS, DUPLICATE, REVIEW, ERROR }

data class IslandAction(val label: String, val invoke: () -> Unit)

/** Presentation consumes a factual outcome; it never infers ledger results from text. */
data class IslandNotice(
    val title: String,
    val detail: String? = null,
    val kind: IslandKind = IslandKind.INFO,
    val progress: Float? = null,
    val actions: List<IslandAction> = emptyList(),
    /** Capture feedback stays small; a tap invokes its primary review action directly. */
    val compactOnly: Boolean = false
) {
    val hasDetails: Boolean get() = !compactOnly && (!detail.isNullOrBlank() || actions.size > 1)
    val compactLabel: String get() = when {
        kind == IslandKind.REVIEW && actions.isNotEmpty() -> "人工核对"
        compactOnly && kind == IslandKind.PROCESSING -> "采集中"
        compactOnly && kind == IslandKind.SUCCESS -> "录入成功"
        else -> title
    }
}

internal object IslandLayoutPolicy {
    const val compactHeightDp = 36f
    const val interactiveHeightDp = 48f
    fun compactWidthDp(textWidthDp: Float, cameraWidthDp: Float, displayWidthDp: Float): Float {
        val content = if (cameraWidthDp > 0f) cameraWidthDp + 8f + 2f * maxOf(16f, textWidthDp)
            else 16f + 8f + textWidthDp
        return (content + 24f).coerceIn(80f, (displayWidthDp - 32f).coerceIn(80f, 280f))
    }

    fun width(screenWidth: Int, density: Float): Int =
        (screenWidth - 32 * density).toInt().coerceAtLeast(1).coerceAtMost((388 * density).toInt())

    fun duration(notice: IslandNotice): Long = when (notice.kind) {
        IslandKind.PROCESSING -> 0L
        IslandKind.REVIEW, IslandKind.ERROR -> 8_000L
        else -> 3_200L
    }
}
