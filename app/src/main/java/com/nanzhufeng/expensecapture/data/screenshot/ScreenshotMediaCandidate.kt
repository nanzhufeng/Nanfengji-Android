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
            candidate.createdAtMillis > watermarkMillis &&
            candidate.id !in seenIds
}
