package com.nanzhufeng.expensecapture.domain.model

enum class L1Category(val label: String) {
    FOOD("饮食消费"),
    TRANSPORT("出行交通"),
    LIVING("居住生活"),
    SHOPPING("购物消费"),
    MEMBERSHIP("会员订阅"),
    ENTERTAINMENT("娱乐休闲"),
    LEARNING("学习成长"),
    SOCIAL("人情社交"),
    HEALTH("医疗健康"),
    DIGITAL_SERVICE("通信网络"),
    DONATION("捐赠支出"),
    INCOME("收入"),
    OTHER_ABNORMAL("其他");

    companion object {
        fun fromLabel(label: String): L1Category =
            entries.firstOrNull { it.label == label }
                ?: when (label) {
                    "通讯数字服务" -> DIGITAL_SERVICE
                    "收入（独立）" -> INCOME
                    "其他/异常" -> OTHER_ABNORMAL
                    else -> OTHER_ABNORMAL
                }
    }
}
