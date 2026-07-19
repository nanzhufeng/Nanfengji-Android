package com.nanzhufeng.expensecapture.data.screenshot

enum class ScreenshotCaptureDecision {
    IGNORED,
    IMPORTED,
    DUPLICATE,
    REQUIRES_REVIEW,
    REJECTED_PENDING,
    REJECTED_FAILURE
}
