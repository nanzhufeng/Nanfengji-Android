package com.nanzhufeng.expensecapture.data.capture

import org.junit.Assert.assertEquals
import org.junit.Test

class CaptureSettingsNavigationTest {
    private val label = "南枫记一键采集"

    @Test fun `ColorOS public pages lead to the actual editor without selecting options`() {
        assertEquals(CaptureSettingsStep.DOWNLOADED_APPS,
            nextCaptureSettingsStep(CaptureSettingsPage(setOf("已下载的应用"), setOf("无障碍")), label))
        assertEquals(CaptureSettingsStep.SERVICE,
            nextCaptureSettingsStep(CaptureSettingsPage(setOf(label), setOf("已下载的应用", label)), label))
        assertEquals(CaptureSettingsStep.SHORTCUTS,
            nextCaptureSettingsStep(CaptureSettingsPage(setOf("快捷启用", "应用信息"), setOf(label)), label))
        assertEquals(CaptureSettingsStep.DONE,
            nextCaptureSettingsStep(CaptureSettingsPage(setOf("双指向上滑动", "音量键", "无障碍按钮"),
                setOf("“南枫记一键采集”快捷方式")), label))
    }

    @Test fun `unknown pages other services and permission confirmations are never clicked`() {
        listOf(
            CaptureSettingsPage(setOf("允许", "取消"), setOf(label)),
            CaptureSettingsPage(setOf("快捷启用"), setOf("其他服务")),
            CaptureSettingsPage(setOf("音量键", "双指向上滑动"), setOf("其他服务快捷方式")),
            CaptureSettingsPage(emptySet(), setOf(label))
        ).forEach { assertEquals(CaptureSettingsStep.WAIT, nextCaptureSettingsStep(it, label)) }
    }
}
