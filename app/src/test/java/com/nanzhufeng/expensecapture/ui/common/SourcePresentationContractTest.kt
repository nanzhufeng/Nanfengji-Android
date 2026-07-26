package com.nanzhufeng.expensecapture.ui.common

import com.nanzhufeng.expensecapture.data.notification.NotificationSourcePlatform
import com.nanzhufeng.expensecapture.domain.model.SourceType
import com.nanzhufeng.expensecapture.domain.model.displayLabel
import com.nanzhufeng.expensecapture.domain.model.displayMark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SourcePresentationContractTest {
    @Test
    fun jdUsesOnePublicNameWithoutExposingLegacyBaitiaoProtocol() {
        assertEquals("京东", SourceType.JD_BAITIAO.displayLabel())
        assertEquals("京", SourceType.JD_BAITIAO.displayMark())
        assertEquals("京东", NotificationSourcePlatform.JD_BAITIAO.displayName)
        assertEquals("京", sourceMark(SourceType.JD_BAITIAO))
        assertFalse(NotificationSourcePlatform.JD_BAITIAO.guidance.contains("白条"))
    }
}
