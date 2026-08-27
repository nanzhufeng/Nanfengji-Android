package com.nanzhufeng.expensecapture.data.parser

import com.nanzhufeng.expensecapture.domain.engine.MerchantNormalizer
import com.nanzhufeng.expensecapture.domain.model.CategoryClassifier
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType

object NotificationParser {
    private val amountRegexes = listOf(
        "(?:交易金额|付款金额|支付金额|消费金额|订单金额|金额|已退回|退款|收入|支出|还款)[^\\d]{0,12}([0-9][0-9,]*(?:\\.\\d{1,2})?)".toRegex(),
        "人民币\\s*([0-9][0-9,]*(?:\\.\\d{1,2})?)\\s*元?".toRegex(),
        "[¥￥]\\s*([0-9][0-9,]*(?:\\.\\d{1,2})?)".toRegex(),
        "([0-9][0-9,]*(?:\\.\\d{1,2})?)\\s*元".toRegex()
    )
    private val merchantRegexes = listOf(
        "收款方[：:\\s]*([^\\n，,。；;]+)".toRegex(),
        "商家[：:\\s]*([^\\n，,。；;]+)".toRegex(),
        "商户[：:\\s]*([^\\n，,。；;]+)".toRegex(),
        "对方户名[：:\\s]*([^\\n，,。；;]+)".toRegex(),
        "向([^\\s，,]+)支付".toRegex(),
        "向([^\\s，,]+)付款".toRegex()
    )
    private val repaymentKeywords = listOf("还款", "账单已还清", "自动还款", "还清")
    private val negativeKeywords = listOf("失败", "未支付", "取消", "关闭", "超时", "待支付")
    private val expenseKeywords = listOf("支付成功", "付款成功", "消费", "扣款", "交易成功", "白条支付", "月付支付")

    fun parse(packageName: String, title: String, text: String, timestamp: Long): ParsedExpenseEvent? {
        val raw = "$title $text"
        val source = SourceRuleMatcher.match(packageName, title, text)
        if (source == SourceType.UNKNOWN || source == SourceType.TAOBAO || source == SourceType.PINDUODUO) {
            return null
        }

        val amount = extractAmount(raw) ?: return null
        val merchant = merchantRegexes.firstNotNullOfOrNull { regex ->
            regex.find(raw)?.groupValues?.getOrNull(1)
        }?.cleanMerchant() ?: source.defaultMerchant()
        val normalized = MerchantNormalizer.normalize(merchant)
        val eventType = detectEventType(raw)
        val category = defaultCategory(source, normalized, raw, amount)

        return ParsedExpenseEvent(
            amount = amount,
            merchant = merchant,
            normalizedMerchant = normalized,
            rawText = raw,
            l1Category = category.l1,
            l2Category = category.l2,
            region = Region.CN,
            timestamp = timestamp,
            sourceType = source,
            eventType = eventType,
            confidence = if (eventType.includedInSpending) 0.72 else 0.62
        )
    }

    private fun detectEventType(raw: String): EventType {
        if (negativeKeywords.any { raw.contains(it) }) return EventType.ABNORMAL

        val detected = EventTypeDetector.detect(raw)
        if (detected != EventType.ABNORMAL) return detected

        return when {
            repaymentKeywords.any { raw.contains(it) } -> EventType.REPAYMENT
            merchantRegexes.any { it.containsMatchIn(raw) } -> EventType.EXPENSE
            expenseKeywords.any { raw.contains(it) } -> EventType.EXPENSE
            else -> EventType.ABNORMAL
        }
    }

    private fun extractAmount(raw: String): Double? =
        amountRegexes.firstNotNullOfOrNull { regex ->
            regex.find(raw)
                ?.groupValues
                ?.getOrNull(1)
                ?.replace(",", "")
                ?.toDoubleOrNull()
        }

    private fun String.cleanMerchant(): String =
        trim()
            .trim('：', ':', '，', ',', '。', '；', ';')

    private fun SourceType.defaultMerchant(): String = when (this) {
        SourceType.JD_BAITIAO -> "京东"
        SourceType.MEITUAN_MONTHLY_PAY -> "美团"
        SourceType.WECHAT_PAY -> "微信支付"
        SourceType.ALIPAY -> "支付宝"
        SourceType.BANK_CARD -> "银行卡"
        SourceType.CREDIT_CARD -> "信用卡"
        else -> "未知商户"
    }

    private fun defaultCategory(source: SourceType, merchant: String, raw: String, amount: Double) =
        when {
            merchant.contains("美团") -> CategoryClassifier.classifyExpense(secondaryCategory = "外卖", merchant = merchant, note = raw, amount = amount)
            source == SourceType.JD_BAITIAO -> CategoryClassifier.classifyExpense(secondaryCategory = "电商购物", merchant = merchant, note = raw, amount = amount)
            else -> CategoryClassifier.classifyExpense(merchant = merchant, note = raw, amount = amount)
        }
}
