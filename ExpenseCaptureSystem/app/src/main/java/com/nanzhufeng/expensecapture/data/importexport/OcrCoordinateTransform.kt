package com.nanzhufeng.expensecapture.data.importexport

import kotlin.math.roundToInt

/** 一次 OCR 输入在原图中的真实范围。 */
internal data class OcrSourceRect(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    val width: Int = (right - left).coerceAtLeast(1)
    val height: Int = (bottom - top).coerceAtLeast(1)
}

/** 把裁切、缩放后的 OCR 坐标统一还原到原图坐标。 */
internal data class OcrCoordinateTransform(
    val sourceWidth: Int,
    val sourceHeight: Int,
    val sourceRect: OcrSourceRect,
    val inputWidth: Int,
    val inputHeight: Int
) {
    fun toSource(line: OcrLineBox): OcrLineBox = line.copy(
        left = mapX(line.left),
        top = mapY(line.top),
        right = mapX(line.right),
        bottom = mapY(line.bottom)
    )

    private fun mapX(value: Int): Int =
        (sourceRect.left + value.toDouble() * sourceRect.width / inputWidth.coerceAtLeast(1))
            .roundToInt()
            .coerceIn(0, sourceWidth)

    private fun mapY(value: Int): Int =
        (sourceRect.top + value.toDouble() * sourceRect.height / inputHeight.coerceAtLeast(1))
            .roundToInt()
            .coerceIn(0, sourceHeight)
}

/** 整行框缺失时，只合并 OCR 已实际返回的文字元素框，不猜测位置。 */
internal fun mergeOcrBounds(bounds: List<OcrLineBox>, text: String): OcrLineBox? =
    bounds.takeIf { it.isNotEmpty() }?.let { values ->
        OcrLineBox(
            text = text,
            left = values.minOf(OcrLineBox::left),
            top = values.minOf(OcrLineBox::top),
            right = values.maxOf(OcrLineBox::right),
            bottom = values.maxOf(OcrLineBox::bottom)
        )
    }
