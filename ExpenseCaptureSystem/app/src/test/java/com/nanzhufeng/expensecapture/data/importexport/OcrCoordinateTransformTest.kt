package com.nanzhufeng.expensecapture.data.importexport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrCoordinateTransformTest {
    @Test
    fun `payment crop scaled boxes map back to source image`() {
        val transform = OcrCoordinateTransform(
            sourceWidth = 1080,
            sourceHeight = 2616,
            sourceRect = OcrSourceRect(0, 1778, 1080, 2563),
            inputWidth = 3456,
            inputHeight = 2512
        )

        val mapped = transform.toSource(OcrLineBox("27.25", 2848, 2205, 3440, 2360))

        assertEquals("27.25", mapped.text)
        assertTrue(mapped.left in 888..891)
        assertTrue(mapped.top in 2466..2469)
        assertTrue(mapped.right in 1074..1076)
        assertTrue(mapped.bottom in 2514..2517)
    }

    @Test
    fun `horizontal and vertical crops map into one source coordinate system`() {
        val transform = OcrCoordinateTransform(
            sourceWidth = 1600,
            sourceHeight = 3200,
            sourceRect = OcrSourceRect(160, 800, 1440, 2400),
            inputWidth = 2560,
            inputHeight = 3200
        )

        val mapped = transform.toSource(OcrLineBox("订单信息", 0, 0, 2560, 3200))

        assertEquals(OcrLineBox("订单信息", 160, 800, 1440, 2400), mapped)
    }

    @Test
    fun `line bounds fall back to union of element bounds`() {
        val merged = mergeOcrBounds(
            bounds = listOf(
                OcrLineBox("实付", 80, 40, 180, 90),
                OcrLineBox("款", 185, 40, 230, 90)
            ),
            text = "实付款"
        )

        assertEquals(OcrLineBox("实付款", 80, 40, 230, 90), merged)
    }

    @Test
    fun `missing line and element bounds stay missing`() {
        assertEquals(null, mergeOcrBounds(emptyList(), "实付款"))
    }
}
