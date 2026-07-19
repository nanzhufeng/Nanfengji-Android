package com.nanzhufeng.expensecapture.data.screenshot

import com.nanzhufeng.expensecapture.data.importexport.OcrPreprocessKind
import com.nanzhufeng.expensecapture.data.importexport.OcrLineBox
import com.nanzhufeng.expensecapture.data.importexport.OcrRecognitionEvidence
import com.nanzhufeng.expensecapture.data.importexport.OcrRecognizerKind
import com.nanzhufeng.expensecapture.data.importexport.OcrTextCandidate

/** Find N5 福来魏订单的去标识化 OCR 候选拓扑，用于防止干净样本掩盖真实回归。 */
internal object ScreenshotFindN5OrderFixtures {
    /** 设备历史证据 #159 的去标识化微信账单；保留“商户全称”标签和付款方式干扰项。 */
    fun wechatBill159Candidates(): List<OcrTextCandidate> = listOf(
        realCandidate(
            text = """
                当前状态 支付成功
                支付时间 2026年6月20日 15:01:56
                商品 测试门店
                商户全称 古茗科技集团有限公司
                收单机构 财付通支付科技有限公司
                支付方式 零钱
                -113.00
                交易单号 123456789012345678
                商户单号 987654321098765432
                商家小程序 小古茗茶饮点单
                账单服务 本服务由财付通提供
            """.trimIndent(),
            lines = emptyList(),
            recognizer = OcrRecognizerKind.CHINESE,
            preprocess = OcrPreprocessKind.SOURCE
        )
    )

    /** 设备历史证据 #224 的去标识化京东首页商品流；它不是订单或交易详情。 */
    fun jdHomeFeed224Candidates(): List<OcrTextCandidate> = listOf(
        realCandidate(
            text = """
                特价首页 秒送外卖 新品
                超级补贴 抽红包推荐
                京东快递 京东超市
                自营秒送 买药秒送
                Pixel 8a ¥7064
                eSIM ¥6.98
                立即抢购>
                首页 消息 购物车 我的
            """.trimIndent(),
            lines = emptyList(),
            recognizer = OcrRecognizerKind.CHINESE,
            preprocess = OcrPreprocessKind.SOURCE
        )
    )

    fun fulaiweiDelivery213Candidates(): List<OcrTextCandidate> = listOf(
        realCandidate(
            text = """
                11:55
                尊敬的黑金会员,骑手正在为您送货
                订单信息
                配送地址测试商务广场(1号楼)
                商品费用
                福来魏·凉皮大王肉夹馍(泰元商业街店)〉
                共7件
                合计¥3293
            """.trimIndent(),
            spatialText = """
                11:55
                尊敬的黑金会员,骑手正在为您送货
                订单信息
                配送地址测试商务广场(1号楼)
                商品费用
                福来魏·凉皮大王肉夹馍(泰元商业街店)〉
                共7件 | 合计¥3293
            """.trimIndent(),
            lines = listOf(
                OcrLineBox("商品费用", 58, 2195, 233, 2239),
                OcrLineBox("福来魏·凉皮大王肉夹馍(泰元商业街店)〉", 57, 2303, 647, 2334),
                OcrLineBox("共7件", 434, 2432, 513, 2462),
                OcrLineBox("合计¥3293", 851, 2415, 1081, 2470)
            ),
            recognizer = OcrRecognizerKind.CHINESE,
            preprocess = OcrPreprocessKind.SOURCE
        ),
        realCandidate(
            text = "共7件\n合计¥32,93",
            spatialText = "共7件 | 合计¥32,93",
            lines = listOf(
                OcrLineBox("共7件", 434, 2432, 513, 2462),
                OcrLineBox("合计¥32,93", 851, 2416, 1081, 2470)
            ),
            recognizer = OcrRecognizerKind.LATIN,
            preprocess = OcrPreprocessKind.SOURCE
        ),
        realCandidate(
            text = "商品费用\n福来魏·凉皮大王肉夹馍(泰元商业街店)〉\n共7件\n合计¥32.93",
            spatialText = "商品费用\n福来魏·凉皮大王肉夹馍(泰元商业街店)〉\n共7件 | 合计¥32.93",
            lines = listOf(
                OcrLineBox("商品费用", 164, 1174, 655, 1293),
                OcrLineBox("福来魏·凉皮大王肉夹馍(泰元商业街店)〉", 162, 1471, 1818, 1562),
                OcrLineBox("共7件", 1216, 1831, 1442, 1922),
                OcrLineBox("合计¥32.93", 2389, 1798, 3038, 1944)
            ),
            recognizer = OcrRecognizerKind.CHINESE,
            preprocess = OcrPreprocessKind.PAYMENT_TOTAL_CROP
        )
    )

    fun fulaiweiCommaDecimal214Candidates(): List<OcrTextCandidate> = listOf(
        realCandidate(
            text = "订单信息\n商品费用\n福来魏·凉皮大王肉夹馍(泰元商业街店)〉\n共7件\n合计¥3293",
            spatialText = "订单信息\n商品费用\n福来魏·凉皮大王肉夹馍(泰元商业街店)〉\n共7件 | 合计¥3293",
            lines = listOf(
                OcrLineBox("商品费用", 58, 1459, 233, 1502),
                OcrLineBox("福来魏·凉皮大王肉夹馍(泰元商业街店)〉", 58, 1567, 647, 1598),
                OcrLineBox("共7件", 434, 1696, 513, 1726),
                OcrLineBox("合计¥3293", 852, 1678, 1081, 1733)
            ),
            recognizer = OcrRecognizerKind.CHINESE,
            preprocess = OcrPreprocessKind.SOURCE
        ),
        realCandidate(
            text = "32,93",
            spatialText = "32,93",
            lines = listOf(OcrLineBox("32,93", 852, 1679, 1081, 1732)),
            recognizer = OcrRecognizerKind.LATIN,
            preprocess = OcrPreprocessKind.SOURCE
        )
    )

    fun fulaiweiCoupon218Candidates(): List<OcrTextCandidate> =
        fulaiweiEvidence208Candidates().mapIndexed { index, candidate ->
            if (index == 0) {
                candidate.copy(
                    text = "订单号码302209751577983448\n配送地址测试商务广场(1号楼)\n${candidate.text}",
                    spatialText = "订单号码302209751577983448\n配送地址测试商务广场(1号楼)\n${candidate.spatialText}"
                )
            } else {
                candidate
            }
        }

    fun supermarket219Candidates(): List<OcrTextCandidate> = listOf(
        realCandidate(
            text = """
                商品费用
                满住喜超市(相城中心店)>
                展开商品(共18件)
                配送地址测试商务广场(1号楼)
                期望时间7月12日19:56-20:11
                实付款¥27.65
            """.trimIndent(),
            lines = emptyList(),
            recognizer = OcrRecognizerKind.CHINESE,
            preprocess = OcrPreprocessKind.SOURCE
        )
    )

    fun supermarket220Candidates(): List<OcrTextCandidate> = listOf(
        realCandidate(
            text = """
                商品费用
                満往喜超市(相城中心心店)>
                展开商品(共18件)
                配送地址测试商务广场(1号楼)
                期望时间7月12日19:56-20:11
                实付款¥27.65
            """.trimIndent(),
            lines = emptyList(),
            recognizer = OcrRecognizerKind.CHINESE,
            preprocess = OcrPreprocessKind.SOURCE
        )
    )

    fun fulaiweiCompleted225Candidates(): List<OcrTextCandidate> = listOf(
        realCandidate(
            text = """
                尊敬的黑金会员,订单已完成
                订单信息
                配送地址测试商务广场(1号楼)
                订单号码30221107 05364624 93
                下单时间 2026-07-14 11:18:29
                支付方式美团月付(实付¥32.93)
                商品费用
                福来魏·凉皮大王肉夹馍(泰元商业街衔店)>
                共7件
                合计¥32.93
            """.trimIndent(),
            lines = listOf(
                OcrLineBox("订单号码30221107 05364624 93", 45, 1599, 667, 1637),
                OcrLineBox("下单时间 2026-07-14 11:18:29", 59, 1707, 582, 1742),
                OcrLineBox("商品费用", 59, 2064, 234, 2106),
                OcrLineBox("福来魏·凉皮大王肉夹馍(泰元商业街衔店)>", 57, 2170, 646, 2201),
                OcrLineBox("共7件", 416, 2297, 522, 2333),
                OcrLineBox("合计¥32.93", 851, 2281, 1079, 2336)
            ),
            recognizer = OcrRecognizerKind.CHINESE,
            preprocess = OcrPreprocessKind.SOURCE
        )
    )

    fun fulaiweiTruncated226Candidates(): List<OcrTextCandidate> = listOf(
        realCandidate(
            text = """
                尊敬的黑金会员,订单已完成
                订单信息
                配送地址测试商务广场(1号楼)
                订单号码3022 1107 0536 4624 93
                下单时间 2026-07-14 11:18:29
                支付方式美团月付(实付¥32.93)
                商品费用
                福来魏·凉皮大王肉夹馍(泰元商业街店)>
                共7件
                合计¥32.93
            """.trimIndent(),
            lines = listOf(
                OcrLineBox("订单号码3022 1107 0536 4624 93", 58, 1615, 664, 1650),
                OcrLineBox("下单时间 2026-07-14 11:18:29", 45, 1717, 582, 1757),
                OcrLineBox("支付方式美团月付(实付¥32.93)", 58, 1824, 616, 1860),
                OcrLineBox("商品费用", 58, 2074, 234, 2119),
                OcrLineBox("福来魏·凉皮大王肉夹馍(泰元商业街店)>", 58, 2183, 647, 2214),
                OcrLineBox("共7件", 434, 2312, 513, 2342),
                OcrLineBox("合计¥32.93", 851, 2295, 1081, 2349)
            ),
            recognizer = OcrRecognizerKind.CHINESE,
            preprocess = OcrPreprocessKind.SOURCE
        ),
        realCandidate(
            text = "支付方式美团月付(实付¥32.93)\n商品费用\n福来魏·凉皮大王肉夹馍(泰元商业街店)〉\n共7件\n合计¥32.9",
            spatialText = "支付方式美团月付(实付¥32.93)\n商品费用\n福来魏·凉皮大王肉夹馍(泰元商业街店)〉\n共7件 | 合计¥32.9",
            lines = listOf(
                OcrLineBox("支付方式美团月付(实付¥32.93)", 164, 127, 1727, 230),
                OcrLineBox("商品费用", 168, 837, 656, 956),
                OcrLineBox("福来魏·凉皮大王肉夹馍(泰元商业街店)〉", 162, 1137, 1809, 1225),
                OcrLineBox("共7件", 1217, 1496, 1443, 1584),
                OcrLineBox("合计¥32.9", 2387, 1456, 2972, 1602)
            ),
            recognizer = OcrRecognizerKind.CHINESE,
            preprocess = OcrPreprocessKind.PAYMENT_TOTAL_CROP
        ),
        realCandidate(
            text = "32.93",
            spatialText = "32.93",
            lines = listOf(OcrLineBox("32.93", 2450, 1453, 3006, 1601)),
            recognizer = OcrRecognizerKind.LATIN,
            preprocess = OcrPreprocessKind.PAYMENT_TOTAL_CROP
        )
    )

    fun fulaiweiCouponCandidates(): List<OcrTextCandidate> = listOf(
        OcrTextCandidate(
            text = """
                订单已完成
                下单时间 2026-07-13 13:15:42
                支付方式 美团月付(实付¥36.8)
                商品费用
                福来魏·凉皮大王肉夹馍(泰元商业街店))
                |共6件 | 合计¥24.8
                随单购买
                |神券包查看> | 合计¥12
            """.trimIndent(),
            spatialText = "商品费用\n福来魏·凉皮大王肉夹馍(泰元商业街店)) | 进商家粉丝群\n|共6件 | 合计¥24.8",
            lines = emptyList(),
            origin = OcrRecognitionEvidence(
                recognizerKind = OcrRecognizerKind.CHINESE,
                preprocessKind = OcrPreprocessKind.SOURCE
            )
        ),
        OcrTextCandidate(
            text = "商品费用\n福來魏·涼皮大王肉夾饃(泰元商业街店)〉\n合计¥24.8",
            spatialText = "",
            lines = emptyList(),
            origin = OcrRecognitionEvidence(
                recognizerKind = OcrRecognizerKind.CHINESE,
                preprocessKind = OcrPreprocessKind.HIGH_CONTRAST
            )
        ),
        OcrTextCandidate(
            text = "ait¥24.8\nSit¥12",
            spatialText = "ait¥24.8\nSit¥12",
            lines = emptyList(),
            origin = OcrRecognitionEvidence(
                recognizerKind = OcrRecognizerKind.LATIN,
                preprocessKind = OcrPreprocessKind.PAYMENT_TOTAL_CROP
            )
        )
    )

    /**
     * 证据 #208 的相关候选拓扑：来源全文与金额裁剪分别给出主单、附单金额。
     * 不能把它们预先拼成“神券包 + 金额”的理想单行，否则会掩盖真机路径差异。
     */
    fun fulaiweiEvidence208Candidates(): List<OcrTextCandidate> = listOf(
        OcrTextCandidate(
            text = """
                订单已完成
                下单时间2026-07-13 13:15:42
                支付方式美团月付(实付¥36.8)
                商品费用
                福来魏·凉皮大王肉夹馍(泰元商业街衔店)>
                随单购买
                神券包查看>
                点击收起へ
                共6件
                费用明细<
                台计¥24.8
                台计¥12
            """.trimIndent(),
            spatialText = """
                订单已完成
                下单时间2026-07-13 13:15:42
                支付方式美团月付(实付¥36.8)
                商品费用
                福来魏·凉皮大王肉夹馍(泰元商业街衔店)> | 进商家粉丝群
                共6件 | 台计¥24.8
                随单购买
                神券包查看> | 台计¥12
                费用明细<
            """.trimIndent(),
            lines = emptyList(),
            origin = OcrRecognitionEvidence(
                recognizerKind = OcrRecognizerKind.CHINESE,
                preprocessKind = OcrPreprocessKind.SOURCE
            )
        ),
        OcrTextCandidate(
            text = """
                随单购买
                |神券包查看>
                |共6件
                费用明细<
                合计¥24.8
                合计¥12
            """.trimIndent(),
            spatialText = """
                |共6件 | 合计¥24.8
                随单购买
                |神券包查看> | 合计¥12
                费用明细<
            """.trimIndent(),
            lines = emptyList(),
            origin = OcrRecognitionEvidence(
                recognizerKind = OcrRecognizerKind.CHINESE,
                preprocessKind = OcrPreprocessKind.PAYMENT_TOTAL_CROP
            )
        ),
        OcrTextCandidate(
            text = """
                随单购买
                神券包查看>
                共6件
                费用明细v
                合计¥24.8
                合计¥12
            """.trimIndent(),
            spatialText = """
                共6件 | 合计¥24.8
                随单购买
                神券包查看> | 合计¥12
                费用明细v
            """.trimIndent(),
            lines = emptyList(),
            origin = OcrRecognitionEvidence(
                recognizerKind = OcrRecognizerKind.CHINESE,
                preprocessKind = OcrPreprocessKind.PAYMENT_TOTAL_CROP
            )
        )
    )

    /** 证据 #210：全文 OCR 把“随单购买”排在商户前，但行框仍保留真实垂直顺序。 */
    fun fulaiweiEvidence210Candidates(): List<OcrTextCandidate> = listOf(
        OcrTextCandidate(
            text = """
                订单已完成
                下单时间 2026-07-13 13:15:42
                支付方式美团月付(实付¥36.8)
                商品费用
                随单购买
                福来魏·凉皮大王肉史馍(泰元商业街店)>
                神券包查看>
                共6件
                台计¥ 24.8
                台计¥12
            """.trimIndent(),
            spatialText = """
                订单已完成
                下单时间 2026-07-13 13:15:42
                支付方式美团月付(实付¥36.8)
                商品费用
                福来魏·凉皮大王肉史馍(泰元商业街店)> | 进商家粉丝群
                共6件 | 台计¥ 24.8
                随单购买
                神券包查看> | 台计¥12
            """.trimIndent(),
            lines = listOf(
                OcrLineBox("订单已完成", left = 59, top = 169, right = 761, bottom = 219),
                OcrLineBox("支付方式美团月付(实付¥36.8)", left = 58, top = 1448, right = 596, bottom = 1484),
                OcrLineBox("商品费用", left = 59, top = 1701, right = 234, bottom = 1743),
                OcrLineBox("福来魏·凉皮大王肉史馍(泰元商业街店)>", left = 57, top = 1807, right = 648, bottom = 1838),
                OcrLineBox("|共6件", left = 433, top = 1936, right = 515, bottom = 1966),
                OcrLineBox("台计¥ 24.8", left = 882, top = 1921, right = 1080, bottom = 1972),
                OcrLineBox("随单购买", left = 55, top = 2101, right = 180, bottom = 2134),
                OcrLineBox("神券包查看>", left = 72, top = 2186, right = 283, bottom = 2216),
                OcrLineBox("台计¥12", left = 930, top = 2176, right = 1081, bottom = 2223)
            ),
            origin = OcrRecognitionEvidence(
                recognizerKind = OcrRecognizerKind.CHINESE,
                preprocessKind = OcrPreprocessKind.SOURCE
            )
        )
    )

    /** 证据 #211：已进入骑手配送，页面未显示订单号或“订单已完成”。 */
    fun fulaiweiEvidence211Candidates(): List<OcrTextCandidate> = listOf(
        OcrTextCandidate(
            text = """
                尊敬的黑金会员,骑手正在为您送货
                订单信息
                商品费用
                配送骑手/支付方式等
                福来魏·凉皮大王肉夹馍(泰元商业街店)>
                共7件
                美团快送
                合计¥32.93
            """.trimIndent(),
            spatialText = """
                尊敬的黑金会员,骑手正在为您送货
                美团快送
                订单信息
                商品费用
                福来魏·凉皮大王肉夹馍(泰元商业街店)> | 进商家粉丝群
                共7件 | 合计¥32.93
            """.trimIndent(),
            lines = listOf(
                OcrLineBox("商品费用", left = 58, top = 2195, right = 233, bottom = 2239),
                OcrLineBox("福来魏·凉皮大王肉夹馍(泰元商业街店) 〉", left = 57, top = 2303, right = 647, bottom = 2334),
                OcrLineBox("|共7件", left = 434, top = 2432, right = 513, bottom = 2462),
                OcrLineBox("合计¥32.93", left = 851, top = 2415, right = 1081, bottom = 2470)
            ),
            origin = OcrRecognitionEvidence(
                recognizerKind = OcrRecognizerKind.CHINESE,
                preprocessKind = OcrPreprocessKind.SOURCE
            )
        )
    )

    private fun realCandidate(
        text: String,
        spatialText: String = text,
        lines: List<OcrLineBox>,
        recognizer: OcrRecognizerKind,
        preprocess: OcrPreprocessKind
    ) = OcrTextCandidate(
        text = text,
        spatialText = spatialText,
        lines = lines,
        origin = OcrRecognitionEvidence(
            recognizerKind = recognizer,
            preprocessKind = preprocess,
            segmentIndex = 1,
            segmentCount = 1,
            segmentTop = 0,
            segmentBottom = 2616,
            sourceImageWidth = 1140,
            sourceImageHeight = 2616
        )
    )
}
