package com.nanzhufeng.expensecapture.domain.engine

object MerchantNormalizer {
    private val weakWords = listOf(
        "官方旗舰店",
        "旗舰店",
        "官方店",
        "外卖订单",
        "订单",
        "外卖"
    )

    private val branchWords = listOf(
        "北京国贸店",
        "上海静安店"
    )

    fun normalize(input: String): String {
        var value = input.trim()
            // 美团 OCR 会把“约”稳定误读为繁体“約”；归一化后才能与同订单首图关联。
            .replace('約', '约')
            .replace("（.*?）".toRegex(), "")
            .replace("\\(.*?\\)".toRegex(), "")
            .replace("\\s+".toRegex(), "")

        weakWords.forEach { value = value.replace(it, "") }
        branchWords.forEach { value = value.replace(it, "") }

        return value.ifBlank { input.trim() }
    }

}
