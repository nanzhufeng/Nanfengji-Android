package com.nanzhufeng.expensecapture.data.parser

import com.nanzhufeng.expensecapture.domain.model.EventType

object EventTypeDetector {
    private val repaymentKeywords = listOf("还款", "账单已还清", "自动还款", "还清")
    private val refundKeywords = listOf("退款", "退回", "已退")
    private val transferKeywords = listOf("转账", "充值", "提现", "余额变动")
    private val investmentKeywords = listOf("基金", "定投", "申购", "认购", "买入", "理财", "蚂蚁财富", "广发基金", "华安基金")
    private val incomeKeywords = listOf("收入", "到账")
    private val expenseKeywords = listOf("支付成功", "付款成功", "消费", "扣款", "交易成功", "白条支付", "月付支付")

    fun detect(rawText: String): EventType {
        val text = rawText.trim()
        if (repaymentKeywords.any { text.contains(it) }) return EventType.REPAYMENT
        if (refundKeywords.any { text.contains(it) }) return EventType.REFUND
        if (isInvestmentTransfer(text)) return EventType.TRANSFER
        if (transferKeywords.any { text.contains(it) }) return EventType.TRANSFER
        if (
            (incomeKeywords.any { text.contains(it) } || (text.contains("收款") && !text.contains("收款方"))) &&
            !text.contains("扣款")
        ) return EventType.INCOME
        if (expenseKeywords.any { text.contains(it) }) return EventType.EXPENSE
        return EventType.ABNORMAL
    }

    private fun isInvestmentTransfer(text: String): Boolean =
        investmentKeywords.any { text.contains(it) } &&
            listOf("扣款", "支付", "申购", "认购", "买入", "定投", "交易", "受理").any { text.contains(it) }
}
