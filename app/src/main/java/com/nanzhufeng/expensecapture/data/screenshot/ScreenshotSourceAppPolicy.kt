package com.nanzhufeng.expensecapture.data.screenshot

/** 用户于 2026-09-13 明确指定的应用；不按品牌、包名前缀或截图文字扩张。 */
internal object ScreenshotSourceAppPolicy {
    val applications = linkedMapOf(
        "com.eg.android.AlipayGphone" to "支付宝",
        "com.taobao.taobao" to "淘宝",
        "com.sankuai.meituan" to "美团",
        "com.jingdong.app.mall" to "京东",
        "com.ss.android.ugc.aweme" to "抖音",
        "com.tencent.mm" to "微信",
        "com.chinamworld.bocmbci" to "中国银行",
        "com.icbc" to "中国工商银行",
        "cmb.pb" to "招商银行",
        "com.sdu.didi.psnger" to "滴滴",
        "com.autonavi.minimap" to "高德地图",
        "com.Qunar" to "去哪儿旅行",
        "ctrip.android.view" to "携程"
    )

    fun allows(packageName: String?): Boolean = packageName != null && packageName in applications
}

/** 只保留窗口归属，不持久化应用使用历史；多应用前台（分屏）不能证明单一来源。 */
internal class ScreenshotForegroundTimeline {
    private val active = mutableSetOf<Pair<String, String>>()

    fun resumed(packageName: String, activityName: String) {
        active += packageName to activityName
    }

    fun paused(packageName: String, activityName: String) {
        active -= packageName to activityName
    }

    fun clear() = active.clear()

    fun sourcePackage(): String? = active.map { it.first }.distinct().singleOrNull()
}
