package com.nanzhufeng.expensecapture.data.screenshot

import com.nanzhufeng.expensecapture.data.importexport.OcrPreprocessKind
import com.nanzhufeng.expensecapture.data.importexport.OcrRecognitionEvidence
import com.nanzhufeng.expensecapture.data.importexport.OcrRecognizerKind
import com.nanzhufeng.expensecapture.data.importexport.OcrLineBox
import com.nanzhufeng.expensecapture.data.importexport.OcrTextCandidate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotSettlementEvidenceResolverTest {
    @Test
    fun `item paid rows do not outrank the Meituan order settlement row`() {
        val result = ScreenshotSettlementEvidenceResolver.resolve(
            listOf(
                OcrTextCandidate(
                    text = """
                        订单号码 3022 2308 0600 5249 72
                        下单时间 2026-07-22 19:24:27
                        支付方式 月付支付
                        商品费用
                        满佳壹超市（相城中心店）>
                        周长江小豆条 12g/袋
                        实付¥0.51
                        认养一头牛 浓浓牛乳冰淇淋
                        实付¥5.81
                        中泰牌冰凉酸乌梅 26g/袋
                        实付¥0.58
                        展开商品（共15件）
                        打包费
                        配送费
                        实付款
                        ¥26.05
                    """.trimIndent(),
                    spatialText = """
                        商品费用
                        满佳壹超市（相城中心店）>
                        周长江小豆条 12g/袋 | 实付¥0.51
                        认养一头牛 浓浓牛乳冰淇淋 | 实付¥5.81
                        中泰牌冰凉酸乌梅 26g/袋 | 实付¥0.58
                        展开商品（共15件）
                        打包费
                        配送费 | 免配送费
                        实付款 | ¥26.05
                    """.trimIndent(),
                    lines = emptyList(),
                    origin = OcrRecognitionEvidence(
                        recognizerKind = OcrRecognizerKind.CHINESE,
                        preprocessKind = OcrPreprocessKind.SOURCE
                    )
                ),
                cropCandidate(
                    OcrRecognizerKind.CHINESE,
                    "实付¥0.58\n打包费\n配送费\n实付款\n¥26.05"
                ),
                cropCandidate(OcrRecognizerKind.LATIN, "0.58\n26.05")
            )
        )

        assertEquals(26.05, result.evidence?.value ?: 0.0, 0.001)
        assertFalse(result.conflict)
        assertEquals(listOf("26.05"), result.candidateValues)
    }

    @Test
    fun `missing label coordinates still accepts independently corroborated order total`() {
        val result = ScreenshotSettlementEvidenceResolver.resolve(
            listOf(
                sourceCandidate(
                    """
                        订单信息
                        商品费用
                        满佳喜超市(相城中心店)>
                        商品甲 实付¥1.02
                        商品乙 实付¥0.54
                        商品丙 实付¥1.30
                        实付款
                    """.trimIndent()
                ),
                cropCandidate(OcrRecognizerKind.CHINESE, "实付¥1.30\n¥27.25"),
                cropCandidate(OcrRecognizerKind.LATIN, "¥27.25")
            )
        )

        assertEquals(27.25, result.evidence?.value ?: 0.0, 0.001)
        assertFalse(result.conflict)
    }

    @Test
    fun `crop source alone neither accepts nor rejects an amount`() {
        val result = ScreenshotSettlementEvidenceResolver.resolve(
            listOf(
                sourceCandidate("订单信息\n商品费用"),
                cropCandidate(OcrRecognizerKind.CHINESE, "¥27.25")
            )
        )

        assertNull(result.evidence)
        assertFalse(result.conflict)
    }

    @Test
    fun `two independently supported totals remain a conflict`() {
        val result = ScreenshotSettlementEvidenceResolver.resolve(
            listOf(
                sourceCandidate("订单信息\n商品费用\n实付款\n总计"),
                cropCandidate(OcrRecognizerKind.CHINESE, "¥27.25\n¥31.80"),
                cropCandidate(OcrRecognizerKind.LATIN, "27.25\n31.80")
            )
        )

        assertNull(result.evidence)
        assertTrue(result.conflict)
        assertEquals(setOf("27.25", "31.8"), result.candidateValues.toSet())
    }

    @Test
    fun `repeated main order total outranks isolated payment and add-on amounts`() {
        val result = ScreenshotSettlementEvidenceResolver.resolve(
            ScreenshotFindN5OrderFixtures.fulaiweiCouponCandidates()
        )

        assertEquals(24.8, result.evidence?.value ?: 0.0, 0.001)
        assertFalse(result.conflict)
    }

    @Test
    fun `explicit paid amount outranks discount on the same visual row`() {
        val result = ScreenshotSettlementEvidenceResolver.resolve(
            listOf(sourceCandidate("订单信息\n总优惠¥19.7 实付¥4"))
        )

        assertEquals(4.0, result.evidence?.value ?: 0.0, 0.001)
        assertFalse(result.conflict)
        assertEquals(listOf("4.0"), result.candidateValues)
    }

    @Test
    fun `split paid label and amount outrank taobao discount and original total`() {
        val result = ScreenshotSettlementEvidenceResolver.resolve(
            listOf(
                sourceCandidate(
                    """
                    淘宝闪购
                    订单信息
                    商品总额 ¥38.60
                    优惠 ¥12.00
                    实付
                    ¥26.60
                    """.trimIndent()
                )
            )
        )

        assertEquals(26.60, result.evidence?.value ?: 0.0, 0.001)
        assertFalse(result.conflict)
        assertEquals(listOf("26.6"), result.candidateValues)
    }

    @Test
    fun `foldable split view takes explicit paid amount only from active detail pane`() {
        val result = ScreenshotSettlementEvidenceResolver.resolve(
            listOf(
                OcrTextCandidate(
                    text = "左栏实付款 ¥4.00\n左栏实付款 ¥15.30\n价格明细\n总优惠 ¥8.40 实付 ¥15.30\n订单号 8099400353779349896",
                    spatialText = "",
                    lines = listOf(
                        OcrLineBox("实付款 ¥4.00", 430, 850, 720, 920),
                        OcrLineBox("实付款 ¥15.30", 430, 1370, 720, 1440),
                        OcrLineBox("价格明细", 790, 1370, 1120, 1440),
                        OcrLineBox("总优惠 ¥8.40 实付 ¥15.30", 1510, 1370, 2210, 1440),
                        OcrLineBox("订单号 8099400353779349896", 790, 2190, 2180, 2260)
                    ),
                    origin = OcrRecognitionEvidence(
                        recognizerKind = OcrRecognizerKind.CHINESE,
                        preprocessKind = OcrPreprocessKind.SOURCE,
                        sourceImageWidth = 2248,
                        sourceImageHeight = 2480
                    )
                )
            )
        )

        assertEquals(15.30, result.evidence?.value ?: 0.0, 0.001)
        assertFalse(result.conflict)
        assertEquals(listOf("15.3"), result.candidateValues)
    }

    @Test
    fun `discount composition never competes with the final total on the same visual row`() {
        val result = ScreenshotSettlementEvidenceResolver.resolve(
            listOf(
                OcrTextCandidate(
                    text = "订单编号 8642097315486207\n实付款\n共减¥27.35 合计¥86.40",
                    spatialText = "订单编号 8642097315486207\n实付款 | 共减¥27.35 合计¥86.40",
                    lines = listOf(
                        OcrLineBox("订单编号 8642097315486207", 64, 700, 1_070, 750),
                        OcrLineBox("实付款", 64, 1_599, 188, 1_638),
                        OcrLineBox("共减¥27.35 合计¥86.40", 510, 1_595, 1_073, 1_639)
                    ),
                    origin = OcrRecognitionEvidence(
                        recognizerKind = OcrRecognizerKind.CHINESE,
                        preprocessKind = OcrPreprocessKind.SOURCE
                    )
                )
            )
        )

        assertEquals(86.40, result.evidence?.value ?: 0.0, 0.001)
        assertFalse(result.conflict)
        assertFalse(result.candidateValues.contains("27.35"))
    }

    private fun sourceCandidate(text: String) = OcrTextCandidate(
        text = text,
        spatialText = "",
        lines = emptyList(),
        origin = OcrRecognitionEvidence(
            recognizerKind = OcrRecognizerKind.CHINESE,
            preprocessKind = OcrPreprocessKind.SOURCE
        )
    )

    private fun cropCandidate(recognizer: OcrRecognizerKind, text: String) = OcrTextCandidate(
        text = text,
        spatialText = "",
        lines = emptyList(),
        origin = OcrRecognitionEvidence(
            recognizerKind = recognizer,
            preprocessKind = OcrPreprocessKind.PAYMENT_TOTAL_CROP
        )
    )
}
