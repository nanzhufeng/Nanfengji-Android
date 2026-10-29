package com.nanzhufeng.expensecapture.domain.model

/**
 * 来源协议值的唯一公开展示策略。
 *
 * 历史协议枚举和输入别名可以继续保留，但页面、筛选、图表、导出与设置
 * 不得直接展示协议名或自行定义另一套平台名称。
 */
fun SourceType.displayLabel(): String = when (this) {
    SourceType.ALIPAY -> "支付宝"
    SourceType.WECHAT_PAY -> "微信"
    SourceType.BANK_CARD -> "银行卡"
    SourceType.CREDIT_CARD -> "信用卡"
    SourceType.JD_BAITIAO -> "京东"
    SourceType.MEITUAN_MONTHLY_PAY -> "美团"
    SourceType.TAOBAO -> "淘宝"
    SourceType.PINDUODUO -> "拼多多"
    SourceType.CSV, SourceType.XLSX -> "表格导入"
    SourceType.ONE_SHOT_CAPTURE -> "一键采集"
    SourceType.IMAGE -> "图片导入"
    SourceType.MANUAL -> "手动记账"
    SourceType.SUBSCRIPTION_PLAN -> "订阅计划"
    SourceType.UNKNOWN -> "未知来源"
}

fun SourceType.displayMark(): String = when (this) {
    SourceType.MANUAL -> "手"
    SourceType.WECHAT_PAY -> "微"
    SourceType.ALIPAY -> "支"
    SourceType.BANK_CARD -> "银"
    SourceType.CREDIT_CARD -> "卡"
    SourceType.JD_BAITIAO -> "京"
    SourceType.MEITUAN_MONTHLY_PAY -> "月"
    SourceType.TAOBAO -> "淘"
    SourceType.PINDUODUO -> "拼"
    SourceType.CSV, SourceType.XLSX -> "表"
    SourceType.ONE_SHOT_CAPTURE -> "采"
    SourceType.IMAGE -> "图"
    SourceType.SUBSCRIPTION_PLAN -> "会"
    SourceType.UNKNOWN -> "?"
}
