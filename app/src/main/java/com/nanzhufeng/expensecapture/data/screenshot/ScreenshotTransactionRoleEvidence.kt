package com.nanzhufeng.expensecapture.data.screenshot

/**
 * 截图交易页面的通用角色模型。
 *
 * 平台名称、某个按钮或某个金额标签都只能贡献一个角色，不能单独决定提示、字段或入账。
 * 平台适配器只能补充同一套角色词形，不能再创建“满足整张固定模板才返回全部字段”的旁路。
 */
internal enum class ScreenshotTransactionRole {
    LIFECYCLE,
    ORDER_IDENTITY,
    MERCHANT,
    SETTLEMENT,
    PAYMENT_METHOD,
    PRODUCT,
    FULFILLMENT,
    ACTION,
    PLATFORM
}

internal data class ScreenshotTransactionRoleEvidence(
    val roles: Set<ScreenshotTransactionRole>,
    val snippets: Map<ScreenshotTransactionRole, List<String>>
) {
    fun has(role: ScreenshotTransactionRole): Boolean = role in roles
}

internal object ScreenshotTransactionRoleClassifier {
    val settlementLabels = listOf(
        "实际支付", "实际付款", "实付款", "实付总计", "实付金额", "支付金额", "付款金额", "交易金额", "支出金额", "实付",
        "订单总额", "订单合计", "合计", "总计"
    )
    val paymentMethodLabels = listOf("支付方式", "付款方式", "付款渠道", "支付渠道", "交易渠道", "退款方式")

    fun classify(rawText: String): ScreenshotTransactionRoleEvidence {
        val lines = rawText.normalizeRoleText()
            .lineSequence()
            .map(String::trim)
            .filter(String::isNotBlank)
            .toList()
        val matches = linkedMapOf<ScreenshotTransactionRole, MutableList<String>>()

        fun collect(role: ScreenshotTransactionRole, predicate: (String) -> Boolean) {
            lines.filter(predicate).takeIf(List<String>::isNotEmpty)?.let { snippets ->
                matches.getOrPut(role, ::mutableListOf).addAll(snippets)
            }
        }

        collect(ScreenshotTransactionRole.LIFECYCLE) { line ->
            lifecycleSignals.any(line::contains) || lifecyclePatterns.any { it.containsMatchIn(line) }
        }
        collect(ScreenshotTransactionRole.ORDER_IDENTITY) { line ->
            orderIdentitySignals.any(line::contains) || orderIdentityPatterns.any { it.containsMatchIn(line) }
        }
        collect(ScreenshotTransactionRole.MERCHANT) { line ->
            merchantLabelPattern.containsMatchIn(line) || merchantHeaderPattern.containsMatchIn(line)
        }
        collect(ScreenshotTransactionRole.SETTLEMENT) { line ->
            settlementLabels.any(line::contains) || signedAmountPattern.containsMatchIn(line) ||
                directCurrencyAmountPattern.containsMatchIn(line)
        }
        collect(ScreenshotTransactionRole.PAYMENT_METHOD) { line -> paymentMethodLabels.any(line::contains) }
        collect(ScreenshotTransactionRole.PRODUCT) { line -> productSignals.any(line::contains) }
        collect(ScreenshotTransactionRole.FULFILLMENT) { line ->
            fulfillmentSignals.any(line::contains) || fulfillmentPatterns.any { it.containsMatchIn(line) }
        }
        collect(ScreenshotTransactionRole.ACTION) { line -> actionSignals.any(line::contains) }
        collect(ScreenshotTransactionRole.PLATFORM) { line -> platformSignals.any(line::contains) }

        return ScreenshotTransactionRoleEvidence(
            roles = matches.keys,
            snippets = matches.mapValues { (_, values) -> values.distinct() }
        )
    }

    private fun String.normalizeRoleText(): String = replace('騎', '骑')
        .replace('聯', '联')
        .replace('繫', '系')
        .replace('預', '预')
        .replace('訂', '订')
        .replace('單', '单')
        .replace('費', '费')
        .replace('計', '计')
        .replace('額', '额')

    private val lifecycleSignals = listOf(
        "商家正在备餐", "商家已出餐", "订单助手", "订单配送中", "订单待取餐", "订单已完成", "订单完成",
        "交易成功", "支付成功", "付款成功", "退款成功", "已送达", "已完成"
    )
    private val lifecyclePatterns = listOf(
        Regex("骑[士手].{0,10}(?:赶往商家|配送中|取餐|送达)"),
        Regex("(?:待|正在|已)(?:备餐|出餐|取餐|配送|送达)")
    )
    private val orderIdentitySignals = listOf(
        "订单详情", "订单信息", "账单详情", "支付详情", "付款详情", "订单编号", "订单号", "交易单号", "商户单号"
    )
    private val orderIdentityPatterns = listOf(Regex("(?:订单|交易|商户)(?:编号|单号|号)"))
    private val merchantLabelPattern = Regex("(?:商家|商户|收款方|付款给|对方账户|名称/账号)(?:全称)?\\s*[:：]?")
    private val merchantHeaderPattern = Regex("^[^>＞〉|｜]{2,48}[>＞〉]")
    private val signedAmountPattern = Regex("[-−–—]\\s*[¥￥]?\\d+(?:[.．]\\d{1,2})")
    private val directCurrencyAmountPattern = Regex("[¥￥]\\s*\\d+(?:[.．]\\d{1,2})")
    private val productSignals = listOf("商品费用", "商品总额", "商品信息", "商品明细", "商品名称", "价格明细", "展开商品")
    private val fulfillmentSignals = listOf(
        "预计送达", "预计到达", "送至", "配送服务", "距商家", "取餐码", "收货地址", "配送地址", "全程", "实时单"
    )
    private val fulfillmentPatterns = listOf(
        Regex("预计\\d{1,2}[:：]\\d{2}[-至~～]\\d{1,2}[:：]\\d{2}"),
        Regex("距商家\\d+(?:米|m|km|公里)")
    )
    private val actionSignals = listOf(
        "改订单信息", "修改订单", "联系商家", "联系骑士", "联系骑手", "催单", "取消订单", "申请退款", "查看订单"
    )
    private val platformSignals = listOf(
        "美团外卖", "美团", "淘宝闪购", "淘宝", "饿了么", "京东", "拼多多", "抖音商城", "高德打车", "滴滴出行",
        "支付宝", "微信支付", "中国银行"
    )
}
