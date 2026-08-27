package com.nanzhufeng.expensecapture.data.importexport

enum class OcrRecognizerKind(val label: String) {
    UNKNOWN("未知"),
    CHINESE("中文"),
    LATIN("拉丁"),
    AI("智能模型")
}

enum class OcrPreprocessKind(val label: String) {
    UNKNOWN("未知"),
    SOURCE("原图"),
    SCALED("放大"),
    HIGH_CONTRAST("高对比"),
    DARK_HIGH_CONTRAST("深色高对比"),
    DARK_LEDGER_CROP("深色账本裁剪"),
    LONG_TOP("长图顶部"),
    LONG_DETAIL("长图细节"),
    LONG_ORDER_HEADER("长图订单商家区"),
    LONG_ORDER_INFO("长图订单信息区"),
    PAYMENT_TOTAL_CROP("订单总额裁剪"),
    AI_STRUCTURED("模型结构化候选")
}

data class OcrRecognitionEvidence(
    val recognizerKind: OcrRecognizerKind = OcrRecognizerKind.UNKNOWN,
    val preprocessKind: OcrPreprocessKind = OcrPreprocessKind.UNKNOWN,
    val segmentIndex: Int = 0,
    val segmentCount: Int = 1,
    val segmentTop: Int = 0,
    val segmentBottom: Int = 0,
    val sourceImageWidth: Int = 0,
    val sourceImageHeight: Int = 0,
    val sourceCropLeft: Int = 0,
    val sourceCropTop: Int = 0,
    val sourceCropRight: Int = sourceImageWidth,
    val sourceCropBottom: Int = sourceImageHeight,
    val inputImageWidth: Int = sourceImageWidth,
    val inputImageHeight: Int = sourceImageHeight
) {
    fun toDisplaySummary(): String =
        "${recognizerKind.label}/${preprocessKind.label}/分块 $segmentIndex/$segmentCount [$segmentTop-$segmentBottom]"
}
