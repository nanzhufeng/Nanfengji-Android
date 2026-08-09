package com.nanzhufeng.expensecapture.data.screenshot

data class ScreenshotMediaCandidate(
    val id: Long,
    val contentUri: String,
    val relativePath: String,
    val createdAtMillis: Long,
    val displayName: String? = null,
    val isPending: Boolean = false,
    val publishedAtMillis: Long = createdAtMillis
)

internal object ScreenshotCaptureKey {
    private const val SCREENSHOT_PREFIX = "Screenshot_"

    fun isScreenshotDisplayName(displayName: String): Boolean =
        displayName.indexOf(SCREENSHOT_PREFIX, ignoreCase = true) >= 0

    fun fromDisplayName(displayName: String): String {
        val screenshotStart = displayName.indexOf(SCREENSHOT_PREFIX, ignoreCase = true)
        return if (screenshotStart >= 0) displayName.substring(screenshotStart) else displayName
    }
}

internal fun ScreenshotMediaCandidate.feedbackCaptureKey(): String =
    displayName
        ?.takeIf(String::isNotBlank)
        ?.let(ScreenshotCaptureKey::fromDisplayName)
        ?: "MediaStore#$id"

internal object ScreenshotMediaReadinessPolicy {
    fun isReady(candidate: ScreenshotMediaCandidate?, contentReadable: Boolean): Boolean =
        candidate != null && !candidate.isPending && contentReadable
}

object ScreenshotCandidatePolicy {
    fun eligibleAfter(
        candidate: ScreenshotMediaCandidate,
        watermarkMillis: Long,
        seenIds: Set<Long>
    ): Boolean =
        candidate.relativePath in ScreenshotWatchPaths.mediaStoreRelativeDirectories() &&
            !candidate.isPending &&
            // ColorOS 的 DATE_TAKEN 可能取自截图文件名或延迟写入，不能用它否决一张
            // 已在启用后刚由 MediaStore 发布的真实新截图；发布时间才是增量入口的事实。
            (candidate.createdAtMillis > watermarkMillis ||
                candidate.publishedAtMillis > watermarkMillis) &&
            candidate.id !in seenIds
}

/**
 * ColorOS 偶尔在实体截图已经落盘后长期保留 IS_PENDING。此时只允许当前启用期内、
 * 未处理过的记录通过文件副本兜底；仍沿用同一个 MediaStore ID 做去重。
 */
internal object ScreenshotPendingMediaFallbackPolicy {
    fun mayUseStableFile(
        candidate: ScreenshotMediaCandidate,
        watermarkMillis: Long,
        seenIds: Set<Long>
    ): Boolean =
        candidate.isPending &&
            candidate.relativePath in ScreenshotWatchPaths.mediaStoreRelativeDirectories() &&
            candidate.publishedAtMillis > watermarkMillis &&
            candidate.id !in seenIds
}
