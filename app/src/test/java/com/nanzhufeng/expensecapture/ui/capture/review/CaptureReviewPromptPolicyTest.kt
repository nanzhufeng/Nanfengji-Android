package com.nanzhufeng.expensecapture.ui.capture.review

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptureReviewPromptPolicyTest {
    @Test
    fun selectsSurfaceFromForegroundAndOverlayCapability() {
        assertEquals(PromptSurface.IN_APP, CaptureReviewPromptPolicy.choose(true, true))
        assertEquals(PromptSurface.OVERLAY, CaptureReviewPromptPolicy.choose(false, true))
        assertEquals(PromptSurface.NOTIFICATION, CaptureReviewPromptPolicy.choose(false, false))
    }

    @Test
    fun visibleKeysAreBoundedAndDeduplicated() {
        val policy = CaptureReviewPromptPolicy(maxVisibleKeys = 2)

        assertTrue(policy.markVisible("screenshot:251"))
        assertTrue(!policy.markVisible("screenshot:251"))
        assertTrue(policy.markVisible("screenshot:252"))
        assertTrue(policy.markVisible("screenshot:253"))
        assertTrue(policy.markVisible("screenshot:251"))
    }
}
