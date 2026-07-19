package com.nanzhufeng.expensecapture.data.parser

import com.nanzhufeng.expensecapture.domain.model.SourceType

object SourceRuleMatcher {
    fun match(packageName: String, title: String, text: String): SourceType {
        val raw = "$title $text"
        return when {
            packageName.contains("taobao") -> SourceType.TAOBAO
            packageName.contains("pinduoduo") -> SourceType.PINDUODUO
            packageName == "com.tencent.mm" || raw.contains("微信支付") -> SourceType.WECHAT_PAY
            packageName.contains("alipay") || raw.contains("支付宝") -> SourceType.ALIPAY
            raw.contains("京东白条") || raw.contains("白条支付") -> SourceType.JD_BAITIAO
            raw.contains("美团月付") || raw.contains("月付支付") -> SourceType.MEITUAN_MONTHLY_PAY
            raw.contains("信用卡") -> SourceType.CREDIT_CARD
            raw.contains("银行卡") || raw.contains("储蓄卡") -> SourceType.BANK_CARD
            raw.contains("银行") -> SourceType.BANK_CARD
            else -> SourceType.UNKNOWN
        }
    }
}
