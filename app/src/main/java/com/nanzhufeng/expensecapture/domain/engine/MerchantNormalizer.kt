package com.nanzhufeng.expensecapture.domain.engine

object MerchantNormalizer {
    private val weakWords = listOf(
        "官方旗舰店",
        "旗舰店",
        "官方店",
        "外卖订单",
        "订单",
        "外卖",
        // 闪购是履约入口，不是商户身份；保留它会让同一超市的历史偏好被拆成两个商户。
        "闪购"
    )

    private val branchWords = listOf(
        "北京国贸店",
        "上海静安店"
    )

    fun normalize(input: String): String {
        var value = input.trim()
            // 美团 OCR 会把“约”稳定误读为繁体“約”；归一化后才能与同订单首图关联。
            .replace('約', '约')
            // OCR 常漏掉店铺括号的右半边；从开括号起都是分店/商品描述，不能把同一商户拆开。
            .replace("[（(].*$".toRegex(), "")
            .replace("（.*?）".toRegex(), "")
            .replace("\\(.*?\\)".toRegex(), "")
            .replace("\\s+".toRegex(), "")

        // “块送”“快迭”是截图 OCR 对“快送”的稳定单字误读；仅收敛该履约词，不做泛化的模糊替换。
        value = value
            .replace("块送", "快送")
            .replace("快迭", "快送")

        weakWords.forEach { value = value.replace(it, "") }
        branchWords.forEach { value = value.replace(it, "") }

        return value.ifBlank { input.trim() }
    }

}
