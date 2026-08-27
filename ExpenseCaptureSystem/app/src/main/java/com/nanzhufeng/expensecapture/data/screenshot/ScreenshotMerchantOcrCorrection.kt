package com.nanzhufeng.expensecapture.data.screenshot

/**
 * 只修正由同页商品语义交叉证明的常见行业短语 OCR 错字；不得维护店名或平台白名单。
 */
internal object ScreenshotMerchantOcrCorrection {
    fun correct(merchant: String, corroboratingText: String): String {
        if (
            merchant.contains("家请纸品") &&
            tissueProductTerms.any { corroboratingText.contains(it) }
        ) {
            return merchant.replace("家请纸品", "家清纸品")
        }
        return merchant
    }

    private val tissueProductTerms = listOf("湿厕纸", "厕纸", "抽纸", "卷纸", "纸巾")
}
