package com.nanzhufeng.expensecapture.data.screenshot

import org.junit.Assert.*
import org.junit.Test

class ScreenshotSourceAppPolicyTest {
    @Test fun `only thirteen explicitly selected packages are admitted`() {
        val expected = setOf("com.eg.android.AlipayGphone", "com.taobao.taobao", "com.sankuai.meituan",
            "com.jingdong.app.mall", "com.ss.android.ugc.aweme", "com.tencent.mm", "com.chinamworld.bocmbci",
            "com.icbc", "cmb.pb", "com.sdu.didi.psnger", "com.autonavi.minimap", "com.Qunar", "ctrip.android.view")
        assertEquals(expected, ScreenshotSourceAppPolicy.applications.keys)
        expected.forEach { assertTrue(it, ScreenshotSourceAppPolicy.allows(it)) }
        listOf(null, "", "com.nanzhufeng.expensecapture", "com.android.settings", "com.android.chrome",
            "com.chinamworld.main", "com.jd.jrapp", "com.sankuai.meituan.takeout",
            "com.tencent.mm.clone", "com.ss.android.ugc.trill").forEach { assertFalse(it, ScreenshotSourceAppPolicy.allows(it)) }
    }

    @Test fun `foreground changes self screenshots unknown and split screen fail closed`() {
        val timeline = ScreenshotForegroundTimeline()
        assertFalse(ScreenshotSourceAppPolicy.allows(timeline.sourcePackage()))
        timeline.resumed("com.taobao.taobao", "Order")
        assertTrue(ScreenshotSourceAppPolicy.allows(timeline.sourcePackage()))
        timeline.resumed("com.nanzhufeng.expensecapture", "Main")
        assertFalse(ScreenshotSourceAppPolicy.allows(timeline.sourcePackage()))
        timeline.paused("com.taobao.taobao", "Order")
        assertFalse(ScreenshotSourceAppPolicy.allows(timeline.sourcePackage()))
        timeline.clear()
        timeline.resumed("com.tencent.mm", "Pay")
        timeline.resumed("com.taobao.taobao", "Order")
        assertNull(timeline.sourcePackage())
        timeline.paused("com.taobao.taobao", "Order")
        assertEquals("com.tencent.mm", timeline.sourcePackage())
        timeline.clear()
        assertNull(timeline.sourcePackage())
    }

    @Test fun `old activity pause does not erase new activity in same app`() {
        val timeline = ScreenshotForegroundTimeline()
        timeline.resumed("cmb.pb", "Home")
        timeline.resumed("cmb.pb", "Detail")
        timeline.paused("cmb.pb", "Home")
        assertEquals("cmb.pb", timeline.sourcePackage())
    }
}
