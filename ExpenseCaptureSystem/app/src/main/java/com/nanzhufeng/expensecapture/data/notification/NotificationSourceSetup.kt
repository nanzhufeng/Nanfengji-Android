package com.nanzhufeng.expensecapture.data.notification

import com.nanzhufeng.expensecapture.data.db.NotificationEvidenceEntity
import com.nanzhufeng.expensecapture.domain.model.SourceType
import com.nanzhufeng.expensecapture.domain.model.displayLabel

enum class NotificationSourcePlatform(
    val displayName: String,
    val packageName: String,
    val guidance: String
) {
    WECHAT_PAY(
        displayName = "微信支付",
        packageName = "com.tencent.mm",
        guidance = "通知辅助：收到系统通知后验证通道。"
    ),
    ALIPAY(
        displayName = "支付宝",
        packageName = "com.eg.android.AlipayGphone",
        guidance = "通知辅助：付款页截图仍是主收录方式。"
    ),
    JD_MALL(
        displayName = "京东商城",
        packageName = "com.jingdong.app.mall",
        guidance = "通知辅助：普通订单格式待真实系统通知验证。"
    ),
    JD_BAITIAO(
        displayName = SourceType.JD_BAITIAO.displayLabel(),
        packageName = "com.jd.jrapp",
        guidance = "通知辅助：京东交易仍以截图识别为准。"
    ),
    MEITUAN(
        displayName = "美团",
        packageName = "com.sankuai.meituan",
        guidance = "通知辅助：普通订单格式待真实系统通知验证。"
    ),
    BANK_OF_CHINA(
        displayName = "中国银行",
        packageName = "com.chinamworld.bocmbci",
        guidance = "通知辅助：转账、还款和到账不会计入生活支出。"
    )
}

/**
 * 截图 + OCR 是当前唯一的自动录入路径。保留通知相关数据结构以兼容历史证据，
 * 但系统通知一律不再进入解析或账本写入流程。
 */
fun isSupportedNotificationSourcePackage(packageName: String): Boolean = false

enum class NotificationSourceSetupStatus {
    UNAVAILABLE,
    NOT_CONNECTED,
    GUIDED_WAITING_FOR_FIRST_NOTIFICATION,
    ORDER_RECEIVED_PENDING_LEDGER,
    VERIFIED
}

fun NotificationSourceSetupStatus.displayText(): String = when (this) {
    NotificationSourceSetupStatus.UNAVAILABLE -> "通知录入已停用"
    NotificationSourceSetupStatus.NOT_CONNECTED -> "通知辅助未设置"
    NotificationSourceSetupStatus.GUIDED_WAITING_FOR_FIRST_NOTIFICATION -> "已打开通知设置 · 待系统通知"
    NotificationSourceSetupStatus.ORDER_RECEIVED_PENDING_LEDGER -> "已收到系统通知 · 待核对"
    NotificationSourceSetupStatus.VERIFIED -> "系统通知已验证"
}

data class NotificationSourceSetup(
    val platform: NotificationSourcePlatform,
    val status: NotificationSourceSetupStatus,
    val latestEvidence: NotificationEvidenceEntity?
)

object NotificationSourceSetupReducer {
    fun reduce(
        platform: NotificationSourcePlatform,
        installedPackages: Set<String>,
        guidedPlatformIds: Set<String>,
        evidence: List<NotificationEvidenceEntity>
    ): NotificationSourceSetup {
        // 通知收录已整体停用，不能再让历史证据或旧引导状态显示为“已验证”。
        return NotificationSourceSetup(
            platform = platform,
            status = NotificationSourceSetupStatus.UNAVAILABLE,
            latestEvidence = null
        )
    }
}

fun NotificationEvidenceEntity.decisionDisplayText(): String = when (decision) {
    NotificationCaptureDecision.IMPORTED -> "已入账"
    NotificationCaptureDecision.DUPLICATE -> "重复提醒，未重复入账"
    NotificationCaptureDecision.REQUIRES_REVIEW -> "待人工核对"
    NotificationCaptureDecision.REJECTED_PENDING -> "已阻止：交易处理中"
    NotificationCaptureDecision.REJECTED_FAILURE -> "已阻止：交易失败"
}
