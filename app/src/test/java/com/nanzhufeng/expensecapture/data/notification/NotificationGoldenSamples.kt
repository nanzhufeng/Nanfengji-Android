package com.nanzhufeng.expensecapture.data.notification

data class NotificationGoldenSample(
    val name: String,
    val sourceQuality: String = "SYNTHETIC",
    val payloads: List<NotificationCapturePayload>,
    val persistedEventIds: List<Long?>,
    val expectedDecisions: List<NotificationCaptureDecision>,
    val expectedLedgerWrites: Int
)

object NotificationGoldenSamples {
    val all = listOf(
        NotificationGoldenSample(
            name = "微信支付已完成消费",
            payloads = listOf(
                payload(
                    packageName = "com.tencent.mm",
                    appName = "微信",
                    title = "微信支付",
                    text = "收款方：星巴克中国\n金额：¥32.00\n支付成功"
                )
            ),
            persistedEventIds = listOf(1L),
            expectedDecisions = listOf(NotificationCaptureDecision.IMPORTED),
            expectedLedgerWrites = 1
        ),
        NotificationGoldenSample(
            name = "支付宝已完成消费",
            payloads = listOf(
                payload(
                    packageName = "com.eg.android.AlipayGphone",
                    appName = "支付宝",
                    title = "支付宝",
                    text = "付款成功 ￥43.80\n商家：鸭喜香轻柠茶"
                )
            ),
            persistedEventIds = listOf(2L),
            expectedDecisions = listOf(NotificationCaptureDecision.IMPORTED),
            expectedLedgerWrites = 1
        ),
        NotificationGoldenSample(
            name = "京东金融白条已完成消费",
            payloads = listOf(
                payload(
                    packageName = "com.jd.jrapp",
                    appName = "京东金融",
                    title = "京东白条",
                    text = "白条支付成功，交易金额¥599.00，商户：京东自营"
                )
            ),
            persistedEventIds = listOf(3L),
            expectedDecisions = listOf(NotificationCaptureDecision.IMPORTED),
            expectedLedgerWrites = 1
        ),
        NotificationGoldenSample(
            name = "处理中缴费不入账",
            payloads = listOf(
                payload(
                    packageName = "com.eg.android.AlipayGphone",
                    appName = "支付宝",
                    title = "支付宝",
                    text = "缴费机构处理中，预计48小时内到账成功，金额¥100.00"
                )
            ),
            persistedEventIds = emptyList(),
            expectedDecisions = listOf(NotificationCaptureDecision.REJECTED_PENDING),
            expectedLedgerWrites = 0
        ),
        NotificationGoldenSample(
            name = "退款不计生活支出",
            payloads = listOf(
                payload(
                    packageName = "com.eg.android.AlipayGphone",
                    appName = "支付宝",
                    title = "支付宝",
                    text = "退款成功，已退回¥43.80，商家：鸭喜香轻柠茶"
                )
            ),
            persistedEventIds = listOf(4L),
            expectedDecisions = listOf(NotificationCaptureDecision.IMPORTED),
            expectedLedgerWrites = 1
        ),
        NotificationGoldenSample(
            name = "转账不计生活支出",
            payloads = listOf(
                payload(
                    packageName = "com.tencent.mm",
                    appName = "微信",
                    title = "微信支付",
                    text = "转账给张三 ¥200.00 已完成"
                )
            ),
            persistedEventIds = listOf(5L),
            expectedDecisions = listOf(NotificationCaptureDecision.IMPORTED),
            expectedLedgerWrites = 1
        ),
        NotificationGoldenSample(
            name = "重复支付宝通知仅保留一条流水",
            payloads = listOf(
                payload(
                    packageName = "com.eg.android.AlipayGphone",
                    appName = "支付宝",
                    title = "支付宝",
                    text = "付款成功 ￥43.80\n商家：鸭喜香轻柠茶",
                    notificationKey = "alipay-duplicate"
                ),
                payload(
                    packageName = "com.eg.android.AlipayGphone",
                    appName = "支付宝",
                    title = "支付宝",
                    text = "付款成功 ￥43.80\n商家：鸭喜香轻柠茶",
                    notificationKey = "alipay-duplicate"
                )
            ),
            persistedEventIds = listOf(6L, null),
            expectedDecisions = listOf(
                NotificationCaptureDecision.IMPORTED,
                NotificationCaptureDecision.DUPLICATE
            ),
            expectedLedgerWrites = 1
        )
    )

    private fun payload(
        packageName: String,
        appName: String,
        title: String,
        text: String,
        notificationKey: String = "$packageName:$title:$text"
    ) = NotificationCapturePayload(
        packageName = packageName,
        appName = appName,
        notificationKey = notificationKey,
        channelId = "synthetic-payment",
        channelName = "模拟支付通知",
        title = title,
        text = text,
        timestamp = 1_000L
    )
}
