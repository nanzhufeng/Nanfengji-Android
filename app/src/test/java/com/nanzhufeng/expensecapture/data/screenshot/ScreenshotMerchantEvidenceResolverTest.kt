package com.nanzhufeng.expensecapture.data.screenshot

import com.nanzhufeng.expensecapture.data.importexport.OcrPreprocessKind
import com.nanzhufeng.expensecapture.data.importexport.OcrRecognitionEvidence
import com.nanzhufeng.expensecapture.data.importexport.OcrLineBox
import com.nanzhufeng.expensecapture.data.importexport.OcrTextCandidate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotMerchantEvidenceResolverTest {
    @Test
    fun pageActionNeverCompetesWithQualifiedMerchant() {
        val result = ScreenshotMerchantEvidenceResolver.resolve(
            listOf(candidate("商品费用\n满佳喜超市(相城中心店)>\n查看权益>\n实付款 ¥27.25"))
        )

        assertEquals("满佳喜超市(相城中心店)", result.evidence?.value)
        assertFalse(result.conflict)
        assertTrue(result.rejectedEvidence.any { it.contains("查看权益") })
    }

    @Test
    fun `expand and collapse controls never enter merchant candidates`() {
        listOf("点击收起", "点击收起へ", "收起⌃", "展开详情∨").forEach { control ->
            val result = ScreenshotMerchantEvidenceResolver.resolve(
                listOf(
                    candidate(
                        """
                        订单已完成
                        商品费用
                        $control
                        山野小馆(中心店)>
                        实付款 ¥32.93
                        """.trimIndent()
                    )
                )
            )

            assertEquals(control, "山野小馆(中心店)", result.evidence?.value)
            assertFalse(control, control in result.candidateValues)
            assertTrue(control, result.rejectedEvidence.any { it.contains(control) })
        }
    }

    @Test
    fun `product fee store outranks a different arrow title elsewhere on the order page`() {
        val result = ScreenshotMerchantEvidenceResolver.resolve(
            listOf(
                candidate(
                    """
                    16:34-16:49预计送达
                    模糊的顶部标题>
                    订单信息
                    下单时间 2026-07-24 16:16:35
                    支付方式 月付(实付¥31.38)
                    商品费用
                    山野小馆(中心店)>
                    共6件
                    合计¥31.38
                    """.trimIndent()
                )
            )
        )

        assertEquals("山野小馆(中心店)", result.evidence?.value)
        assertFalse(result.conflict)
        assertFalse(result.candidateValues.any { it.contains("模糊的顶部标题") })
    }

    @Test
    fun unlabeledMerchantNeedsTwoIndependentSupportDimensions() {
        val randomTitle = ScreenshotMerchantEvidenceResolver.resolve(
            listOf(candidate("今日特惠>\n实付款 ¥27.25"))
        )
        assertNull(randomTitle.evidence)

        val corroborated = ScreenshotMerchantEvidenceResolver.resolve(
            listOf(
                candidate("商品费用\n小王手作>"),
                candidate("商品费用\n小王手作>", OcrPreprocessKind.HIGH_CONTRAST)
            )
        )
        assertEquals("小王手作", corroborated.evidence?.value)
    }

    @Test
    fun duplicatedFeeOcrStillUsesOrderAndSettlementContextToQualifyMerchant() {
        val result = ScreenshotMerchantEvidenceResolver.resolve(
            listOf(
                candidate(
                    "订单已完成\n商品费費用\n喜茶(苏州北高铁站吾悦店) 〉\n合计\n已优惠5.6元¥17.5"
                )
            )
        )

        assertEquals("喜茶(苏州北高铁站吾悦店)", result.evidence?.value)
        assertFalse(result.conflict)
    }

    @Test
    fun orderStoreOutranksSecondaryPaymentPayeeWithoutCreatingConflict() {
        val result = ScreenshotMerchantEvidenceResolver.resolve(
            listOf(
                candidate(
                    """
                    订单信息
                    商品费用
                    山野小馆(中心店)>
                    合计 ¥32.93
                    收款方：城市网络科技有限公司
                    """.trimIndent()
                )
            )
        )

        assertEquals("山野小馆(中心店)", result.evidence?.value)
        assertFalse(result.conflict)
        assertTrue(result.rejectedEvidence.any { it.contains("城市网络科技有限公司") })
    }

    @Test
    fun materiallyDifferentNamesAtTheSameCoordinatesRemainAConflict() {
        val source = candidate(
            text = "订单信息\n商品费用\n小满屋>\n合计 ¥18.00",
            preprocessKind = OcrPreprocessKind.SOURCE,
            lines = listOf(
                OcrLineBox("商品费用", 40, 100, 180, 140),
                OcrLineBox("小满屋>", 40, 150, 220, 196)
            )
        )
        val crop = candidate(
            text = "订单信息\n商品费用\n木蒲星>\n合计 ¥18.00",
            preprocessKind = OcrPreprocessKind.LONG_ORDER_HEADER,
            lines = listOf(
                OcrLineBox("商品费用", 40, 100, 180, 140),
                OcrLineBox("木蒲星>", 40, 150, 220, 196)
            )
        )

        val result = ScreenshotMerchantEvidenceResolver.resolve(listOf(source, crop))

        assertNull(result.evidence)
        assertTrue(result.conflict)
        assertTrue(result.candidateValues.any { it.contains("小满屋") })
        assertTrue(result.candidateValues.any { it.contains("木蒲星") })
    }

    @Test
    fun singleExplicitLabelNeverAuthorizesAMerchantWithoutPageContext() {
        val result = ScreenshotMerchantEvidenceResolver.resolve(
            listOf(candidate("商家：山野小馆"))
        )

        assertNull(result.evidence)
        assertFalse(result.conflict)
    }

    @Test
    fun threeConsistentOcrRoutesOutvoteOneMateriallyDifferentReading() {
        val actual = "订单信息\n商品费用\n山野小馆(中心店)>\n合计 ¥18.00"
        val noisy = "订单信息\n商品费用\n木蒲星餐厅>\n合计 ¥18.00"

        val result = ScreenshotMerchantEvidenceResolver.resolve(
            listOf(
                candidate(actual, OcrPreprocessKind.SOURCE),
                candidate(actual, OcrPreprocessKind.SCALED),
                candidate(actual, OcrPreprocessKind.HIGH_CONTRAST),
                candidate(noisy, OcrPreprocessKind.SOURCE)
            )
        )

        assertEquals("山野小馆(中心店)", result.evidence?.value)
        assertFalse(result.conflict)
        assertTrue(result.rejectedEvidence.any { it.contains("木蒲星餐厅") })
    }

    @Test
    fun distinctPrimaryMerchantsAtSameTrustLevelRemainARealConflict() {
        val result = ScreenshotMerchantEvidenceResolver.resolve(
            listOf(
                candidate("订单信息\n商品费用\n甲餐厅>\n合计 ¥18.00"),
                candidate("订单信息\n商品费用\n乙餐厅>\n合计 ¥18.00")
            )
        )

        assertNull(result.evidence)
        assertTrue(result.conflict)
    }

    @Test
    fun orderStatusAndPageActionsNeverCompeteWithTheStoreHeader() {
        val result = ScreenshotMerchantEvidenceResolver.resolve(
            listOf(
                candidate(
                    """
                    商家正在备餐>
                    【1对1急送已开启】>
                    闪购喜茶(苏州北高铁站吾悦店)>
                    订单信息
                    总优惠¥19.7 实付¥4
                    查看全部>
                    """.trimIndent()
                )
            )
        )

        assertEquals("闪购喜茶(苏州北高铁站吾悦店)", result.evidence?.value)
        assertFalse(result.conflict)
        assertTrue(result.rejectedEvidence.any { it.contains("正在备餐") })
        assertTrue(result.rejectedEvidence.any { it.contains("已开启") })
        assertTrue(result.rejectedEvidence.any { it.contains("查看全部") })
    }

    @Test
    fun `merchant header is extracted before a delivery badge merged into the same OCR line is classified`() {
        val result = ScreenshotMerchantEvidenceResolver.resolve(
            listOf(
                candidate(
                    text = """
                        商家正在备餐
                        闪购 暖野牛肉汤(中心店)> 蜂鸟准时达
                        价格明细
                        实付 ¥38.90
                        订单信息
                    """.trimIndent(),
                    lines = listOf(
                        OcrLineBox("商家正在备餐", 42, 180, 520, 250),
                        OcrLineBox("闪购 暖野牛肉汤(中心店)> 蜂鸟准时达", 42, 405, 1092, 449),
                        OcrLineBox("价格明细", 42, 670, 310, 730),
                        OcrLineBox("实付 ¥38.90", 720, 670, 1092, 730),
                        OcrLineBox("订单信息", 42, 1320, 310, 1390)
                    )
                )
            )
        )

        assertEquals("闪购 暖野牛肉汤(中心店)", result.evidence?.value)
        assertFalse(result.conflict)
    }

    @Test
    fun `meituan preparation promotion and actions never become merchants`() {
        val result = ScreenshotMerchantEvidenceResolver.resolve(
            listOf(
                candidate(
                    text = """
                        商家正在备餐
                        改订单信息 联系商家 催单 取消订单 开发票
                        店铺集点返红包 本单送达后计入任务进度
                        闪购 秦香小馆(城南店)>
                        价格明细
                        总优惠 ¥41.20 实付 ¥28.38
                        订单信息
                    """.trimIndent(),
                    lines = listOf(
                        OcrLineBox("商家正在备餐", 42, 120, 520, 190),
                        OcrLineBox("店铺集点返红包", 42, 520, 520, 590),
                        OcrLineBox("闪购 秦香小馆(城南店)>", 42, 980, 820, 1055),
                        OcrLineBox("价格明细", 42, 1320, 310, 1390),
                        OcrLineBox("订单信息", 42, 2280, 310, 2350)
                    )
                )
            )
        )

        assertEquals("闪购 秦香小馆(城南店)", result.evidence?.value)
        assertFalse(result.conflict)
        assertTrue(result.rejectedEvidence.any { it.contains("正在备餐") })
        assertTrue(result.rejectedEvidence.any { it.contains("集点返红包") })
    }

    @Test
    fun `recommendation navigation cannot become a merchant beside the order store`() {
        val result = ScreenshotMerchantEvidenceResolver.resolve(
            listOf(
                candidate(
                    """
                    闪购用户专享推荐查看全部>
                    闪购喜茶(苏州北高铁站吾悦店)>
                    订单信息
                    实付 ¥15.30
                    """.trimIndent()
                )
            )
        )

        assertEquals("闪购喜茶(苏州北高铁站吾悦店)", result.evidence?.value)
        assertFalse(result.conflict)
        assertTrue(result.rejectedEvidence.any { it.contains("用户专享推荐") })
    }

    @Test
    fun `taobao flash sale platform title never competes with the actual store`() {
        val result = ScreenshotMerchantEvidenceResolver.resolve(
            listOf(
                candidate(
                    """
                    淘宝闪购>
                    商家正在备货>
                    鲜邻优选超市(高铁新城店)>
                    订单信息
                    商品总额 ¥38.60
                    优惠 ¥12.00
                    实付
                    ¥26.60
                    """.trimIndent()
                )
            )
        )

        assertEquals("鲜邻优选超市(高铁新城店)", result.evidence?.value)
        assertFalse(result.conflict)
        assertTrue(result.rejectedEvidence.any { it.contains("淘宝闪购") })
    }

    @Test
    fun `order controls and delivery promises never compete with the store`() {
        val result = ScreenshotMerchantEvidenceResolver.resolve(
            listOf(
                candidate(
                    text = """
                        商家正在备餐>
                        送至 某商务广场
                        修改>
                        服务 超20分钟免单 送达赔2元 可叠加红包>
                        改订单信息
                        联系商家
                        催单
                        取消订单
                        开发票
                        闪购 山野牛肉汤(中心城店)>
                        价格明细
                        总优惠 ¥36.50 实付 ¥38.90
                        订单号 8000000000000000000 复制
                    """.trimIndent(),
                    lines = listOf(
                        OcrLineBox("商家正在备餐>", 50, 260, 520, 340),
                        OcrLineBox("修改>", 180, 620, 340, 680),
                        OcrLineBox("服务 超20分钟免单 送达赔2元 可叠加红包>", 50, 720, 1040, 790),
                        OcrLineBox("闪购 山野牛肉汤(中心城店)>", 50, 1710, 760, 1780),
                        OcrLineBox("价格明细", 50, 2000, 280, 2060),
                        OcrLineBox("总优惠 ¥36.50 实付 ¥38.90", 610, 1990, 1090, 2060),
                        OcrLineBox("订单号 8000000000000000000 复制", 50, 2410, 1090, 2470)
                    )
                )
            )
        )

        assertEquals("闪购 山野牛肉汤(中心城店)", result.evidence?.value)
        assertFalse(result.conflict)
        assertEquals(listOf("闪购 山野牛肉汤(中心城店)"), result.candidateValues)
        assertTrue(result.rejectedEvidence.any { it.startsWith("修改") })
        assertTrue(result.rejectedEvidence.any { it.startsWith("服务") })
    }

    @Test
    fun `dense delivery page classifies non merchant roles before merchant arbitration`() {
        val result = ScreenshotMerchantEvidenceResolver.resolve(
            listOf(
                candidate(
                    text = """
                        个商家正在备餐
                        送至星河商务中心2号楼3单元502 13800001234
                        服务超20分钟免单12:27后送达赔2.1元可叠加红包>
                        改订单信息 联系商家
                        ¥10 下1单,返10元外卖红包
                        闪购南枫牛肉汤(星河中心店)>
                        价格明细
                        总优惠¥33.5 实付¥41.9
                        收货信息
                        支付方式
                        支付宝免密支付
                    """.trimIndent(),
                    lines = listOf(
                        OcrLineBox("个商家正在备餐", 19, 139, 427, 194),
                        OcrLineBox(
                            "送至星河商务中心2号楼3单元502 13800001234",
                            50,
                            311,
                            1090,
                            390
                        ),
                        OcrLineBox(
                            "服务超20分钟免单12:27后送达赔2.1元可叠加红包>",
                            50,
                            470,
                            1085,
                            525
                        ),
                        OcrLineBox("改订单信息 联系商家", 53, 626, 426, 666),
                        OcrLineBox("¥10 下1单,返10元外卖红包", 87, 868, 703, 914),
                        OcrLineBox("闪购南枫牛肉汤(星河中心店)>", 49, 1113, 686, 1157),
                        OcrLineBox("价格明细", 50, 1386, 227, 1428),
                        OcrLineBox("总优惠¥33.5 实付¥41.9", 640, 1386, 1090, 1428),
                        OcrLineBox("收货信息", 52, 1540, 204, 1576),
                        OcrLineBox("支付方式", 52, 2415, 225, 2458),
                        OcrLineBox("支付宝免密支付", 819, 2482, 1088, 2518)
                    )
                )
            )
        )

        assertEquals("闪购南枫牛肉汤(星河中心店)", result.evidence?.value)
        assertFalse(result.conflict)
        assertEquals(listOf("闪购南枫牛肉汤(星河中心店)"), result.candidateValues)
        assertTrue(result.rejectedEvidence.any { it.startsWith("服务超20分钟免单") })
        assertTrue(result.rejectedEvidence.any { it.startsWith("送至星河商务中心") })
        assertTrue(result.rejectedEvidence.any { it.contains("外卖红包") })
        assertTrue(result.rejectedEvidence.any { it.contains("支付宝免密支付") })
    }

    @Test
    fun `only the order subject above settlement competes as merchant on a dense order page`() {
        val result = ScreenshotMerchantEvidenceResolver.resolve(
            listOf(
                candidate(
                    text = """
                        订单已送达
                        闪购 喜茶(苏州北高铁站吾悦店)>
                        价格明细
                        总优惠¥19.7 实付¥4
                        发票 未添加开票信息>
                        食无忧 去申请>
                        查看全部>
                    """.trimIndent(),
                    lines = listOf(
                        OcrLineBox("订单已送达", 40, 100, 330, 155),
                        OcrLineBox("闪购 喜茶(苏州北高铁站吾悦店)>", 40, 240, 760, 310),
                        OcrLineBox("价格明细", 40, 610, 280, 670),
                        OcrLineBox("总优惠¥19.7 实付¥4", 480, 610, 1080, 680),
                        OcrLineBox("未添加开票信息>", 650, 1040, 1080, 1100),
                        OcrLineBox("去申请>", 360, 1720, 600, 1780),
                        OcrLineBox("查看全部>", 790, 1650, 1080, 1710)
                    )
                )
            )
        )

        assertEquals("闪购 喜茶(苏州北高铁站吾悦店)", result.evidence?.value)
        assertFalse(result.conflict)
        assertEquals(listOf("闪购 喜茶(苏州北高铁站吾悦店)"), result.candidateValues)
    }

    @Test
    fun `active order subject without a navigation delimiter still wins over recommendation and fulfillment`() {
        val result = ScreenshotMerchantEvidenceResolver.resolve(
            listOf(
                candidate(
                    text = """
                        用户专享推荐
                        推荐品牌馆>
                        骑士正赶往商家
                        闪购 星河汉堡(中心店)...
                        价格明细
                        总优惠 ¥8.00 实付 ¥26.90
                        配送骑士
                        服务详情>
                        订单信息
                    """.trimIndent(),
                    lines = listOf(
                        OcrLineBox("用户专享推荐", 40, 320, 410, 380),
                        OcrLineBox("推荐品牌馆>", 40, 520, 410, 580),
                        OcrLineBox("骑士正赶往商家", 40, 690, 520, 750),
                        OcrLineBox("闪购 星河汉堡(中心店)...", 40, 930, 820, 995),
                        OcrLineBox("价格明细", 40, 1_210, 290, 1_270),
                        OcrLineBox("总优惠 ¥8.00 实付 ¥26.90", 520, 1_205, 1_090, 1_275),
                        OcrLineBox("配送骑士", 40, 1_650, 250, 1_710),
                        OcrLineBox("服务详情>", 40, 1_900, 350, 1_960),
                        OcrLineBox("订单信息", 40, 2_100, 290, 2_160)
                    )
                )
            )
        )

        assertEquals("闪购 星河汉堡(中心店)", result.evidence?.value)
        assertFalse(result.conflict)
        assertEquals(listOf("闪购 星河汉堡(中心店)"), result.candidateValues)
    }

    @Test
    fun `structured invoice and courier values below settlement never become merchants`() {
        val result = ScreenshotMerchantEvidenceResolver.resolve(
            listOf(
                candidate(
                    text = """
                        个订单已送达
                        闪购喜茶(苏州北高铁站吾悦店)>
                        价格明细
                        总优惠¥19.7 实付¥4
                        收货信息
                        发票
                        配送骑士
                        订单号
                        未添加开票信息>
                        赵硕>
                        8099400353259411720 复制
                    """.trimIndent(),
                    lines = listOf(
                        OcrLineBox("闪购喜茶(苏州北高铁站吾悦店)>", 42, 250, 815, 318),
                        OcrLineBox("价格明细", 42, 610, 310, 672),
                        OcrLineBox("总优惠¥19.7 实付¥4", 520, 610, 1080, 680),
                        OcrLineBox("发票", 42, 1030, 190, 1092),
                        OcrLineBox("未添加开票信息>", 610, 1030, 1080, 1092),
                        OcrLineBox("配送骑士", 42, 1120, 280, 1182),
                        OcrLineBox("赵硕>", 850, 1120, 1080, 1182)
                    )
                )
            )
        )

        assertEquals("闪购喜茶(苏州北高铁站吾悦店)", result.evidence?.value)
        assertFalse(result.conflict)
        assertEquals(listOf("闪购喜茶(苏州北高铁站吾悦店)"), result.candidateValues)
        assertTrue(result.rejectedEvidence.any { it.contains("未添加开票信息") })
        assertTrue(result.rejectedEvidence.any { it.contains("赵硕") })
    }

    @Test
    fun `completed order courtesy copy never competes with the order store`() {
        val result = ScreenshotMerchantEvidenceResolver.resolve(
            listOf(
                candidate(
                    text = """
                        尊敬的黑金会员，本单已送达
                        感谢您对美团的信任，期待再次光临。
                        申请售后
                        商品费用
                        满佳壹超市（相城中心店）>
                        实付款 ¥26.05
                    """.trimIndent(),
                    lines = listOf(
                        OcrLineBox("感谢您对美团的信任，期待再次光临。", 48, 240, 860, 305),
                        OcrLineBox("申请售后", 48, 360, 260, 425),
                        OcrLineBox("商品费用", 48, 520, 260, 585),
                        OcrLineBox("满佳壹超市（相城中心店）>", 48, 610, 720, 680),
                        OcrLineBox("实付款 ¥26.05", 650, 1_420, 1_080, 1_495)
                    )
                )
            )
        )

        assertEquals("满佳壹超市（相城中心店）", result.evidence?.value)
        assertFalse(result.conflict)
        assertTrue(result.rejectedEvidence.any { it.contains("再次光临") })
    }

    @Test
    fun `repeated terminal store suffix from OCR is normalized without a merchant whitelist`() {
        val result = ScreenshotMerchantEvidenceResolver.resolve(
            listOf(candidate("订单信息\n闪购喜茶(苏州北高铁站吾悦店店)>\n实付¥4"))
        )

        assertEquals("闪购喜茶(苏州北高铁站吾悦店)", result.evidence?.value)
        assertFalse(result.conflict)
    }

    @Test
    fun `foldable split view scopes merchant adjudication to the active order detail pane`() {
        val result = ScreenshotMerchantEvidenceResolver.resolve(
            listOf(
                candidate(
                    text = """
                        全部订单
                        闪购用户专享推荐 查看全部
                        闪购喜茶 苏州北高铁站
                        实付款 ¥15.30
                        闪购喜茶 苏州北高铁站
                        实付款 ¥4.00
                        订单已送达
                        闪购喜茶(苏州北高铁站吾悦店)>
                        价格明细
                        总优惠 ¥8.40 实付 ¥15.30
                        订单号 8099400353779349896
                    """.trimIndent(),
                    lines = listOf(
                        OcrLineBox("闪购用户专享推荐 查看全部", 36, 260, 720, 330),
                        OcrLineBox("闪购喜茶 苏州北高铁站>", 36, 480, 690, 550),
                        OcrLineBox("实付款 ¥15.30", 430, 850, 720, 920),
                        OcrLineBox("闪购喜茶 苏州北高铁站>", 36, 1030, 690, 1100),
                        OcrLineBox("实付款 ¥4.00", 450, 1370, 720, 1440),
                        OcrLineBox("订单已送达", 790, 180, 1320, 260),
                        OcrLineBox("闪购喜茶(苏州北高铁站吾悦店)>", 790, 1190, 1760, 1270),
                        OcrLineBox("价格明细", 790, 1370, 1120, 1440),
                        OcrLineBox("总优惠 ¥8.40 实付 ¥15.30", 1510, 1370, 2210, 1440),
                        OcrLineBox("订单号 8099400353779349896", 790, 2190, 2180, 2260)
                    )
                )
            )
        )

        assertEquals(result.toString(), "闪购喜茶(苏州北高铁站吾悦店)", result.evidence?.value)
        assertFalse(result.conflict)
        assertEquals(listOf("闪购喜茶(苏州北高铁站吾悦店)"), result.candidateValues)
    }

    @Test
    fun `only nearest eligible header before settlement receives order location support`() {
        val result = ScreenshotMerchantEvidenceResolver.resolve(
            listOf(
                candidate(
                    text = """
                        商家正在备餐
                        入口>
                        示例餐馆(中心店)>
                        实付 ¥28.38
                        订单号 8099400358737027471
                    """.trimIndent(),
                    lines = listOf(
                        OcrLineBox("商家正在备餐", 42, 120, 520, 190),
                        OcrLineBox("入口>", 42, 370, 190, 430),
                        OcrLineBox("示例餐馆(中心店)>", 42, 1_015, 720, 1_085),
                        OcrLineBox("实付 ¥28.38", 650, 1_205, 1_080, 1_280),
                        OcrLineBox("订单号 8099400358737027471", 42, 2_000, 1_080, 2_075)
                    )
                )
            )
        )

        assertEquals(result.toString(), "示例餐馆(中心店)", result.evidence?.value)
        assertFalse(result.conflict)
        assertEquals(listOf("示例餐馆(中心店)"), result.candidateValues)
    }

    @Test
    fun `store badge and action rows resolve to the unlabelled business entity`() {
        val result = ScreenshotMerchantEvidenceResolver.resolve(
            listOf(
                candidate(
                    text = """
                        京东
                        订单编号 8642097315486207
                        国星河家清纸品京东自营旗舰店
                        进店>
                        星河湿厕纸家庭装
                        共5件 >
                        实付款
                        共减¥27.35 合计¥86.40
                    """.trimIndent(),
                    lines = listOf(
                        OcrLineBox("订单编号 8642097315486207", 64, 700, 1_070, 750),
                        OcrLineBox("国星河家清纸品京东自营旗舰店", 73, 858, 747, 901),
                        OcrLineBox("进店>", 950, 898, 1_060, 935),
                        OcrLineBox("共5件 >", 916, 1_490, 1_078, 1_529),
                        OcrLineBox("实付款", 64, 1_599, 188, 1_638),
                        OcrLineBox("共减¥27.35 合计¥86.40", 510, 1_595, 1_073, 1_639),
                        OcrLineBox("星河湿厕纸家庭装", 185, 2_166, 529, 2_200)
                    )
                )
            )
        )

        assertEquals(result.toString(), "星河家清纸品京东自营旗舰店", result.evidence?.value)
        assertFalse(result.conflict)
        assertFalse(result.candidateValues.any { it in setOf("进店", "共5件") })
    }

    @Test
    fun `industry phrase ocr error is corrected only when product semantics corroborate it`() {
        val result = ScreenshotMerchantEvidenceResolver.resolve(
            listOf(
                candidate(
                    text = """
                        订单编号 8642097315486207
                        国星河家请纸品京东自营旗舰店
                        进店>
                        星河湿厕纸家庭装
                        实付款
                        合计¥86.40
                    """.trimIndent(),
                    lines = listOf(
                        OcrLineBox("订单编号 8642097315486207", 64, 700, 1_070, 750),
                        OcrLineBox("国星河家请纸品京东自营旗舰店", 73, 858, 747, 901),
                        OcrLineBox("进店>", 950, 898, 1_060, 935),
                        OcrLineBox("实付款", 64, 1_599, 188, 1_638),
                        OcrLineBox("合计¥86.40", 700, 1_595, 1_073, 1_639),
                        OcrLineBox("星河湿厕纸家庭装", 185, 2_166, 529, 2_200)
                    )
                )
            )
        )

        assertEquals("星河家清纸品京东自营旗舰店", result.evidence?.value)
        assertFalse(result.conflict)
    }

    private fun candidate(
        text: String,
        preprocessKind: OcrPreprocessKind = OcrPreprocessKind.SOURCE,
        lines: List<OcrLineBox> = emptyList()
    ): OcrTextCandidate = OcrTextCandidate(
        text = text,
        spatialText = "",
        lines = lines,
        origin = OcrRecognitionEvidence(preprocessKind = preprocessKind)
    )
}
