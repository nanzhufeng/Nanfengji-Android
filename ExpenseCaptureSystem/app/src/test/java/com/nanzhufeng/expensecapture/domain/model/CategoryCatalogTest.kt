package com.nanzhufeng.expensecapture.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryCatalogTest {
    private data class CategoryScenario(
        val merchant: String,
        val amount: Double,
        val l1: L1Category,
        val l2: String
    )

    @Test
    fun `ChatGPT subscription uses the dedicated membership category`() {
        val result = CategoryClassifier.classifyExpense(
            primaryCategory = "生活",
            secondaryCategory = "会员",
            merchant = "ChatGPT",
            note = "AI 工具会员"
        )

        assertEquals(L1Category.MEMBERSHIP, result.l1)
        assertEquals("ChatGPT", result.l2)
    }

    @Test
    fun `Apple gift cards use the dedicated Apple membership category`() {
        val result = CategoryClassifier.classifyExpense(
            merchant = "Pockyt Shop",
            note = "Apple Gift Card US - Pockyt GiftCard",
            sourceType = SourceType.ALIPAY
        )

        assertEquals(L1Category.MEMBERSHIP, result.l1)
        assertEquals("Apple", result.l2)
    }

    @Test
    fun `phone and broadband stay under short network category`() {
        val phone = CategoryClassifier.classifyExpense("生活", "话费")
        val broadband = CategoryClassifier.classifyExpense("生活", "宽带")

        assertEquals(L1Category.DIGITAL_SERVICE, phone.l1)
        assertEquals("手机话费", phone.l2)
        assertEquals(L1Category.DIGITAL_SERVICE, broadband.l1)
        assertEquals("宽带网络", broadband.l2)
    }

    @Test
    fun `personal care shopping does not fall into other`() {
        val result = CategoryClassifier.classifyExpense(
            primaryCategory = "购物消费",
            secondaryCategory = "洗护用品"
        )

        assertEquals(L1Category.SHOPPING, result.l1)
        assertEquals("个护清洁", result.l2)
    }

    @Test
    fun `recognized bill labels map directly into the canonical category tree`() {
        assertEquals(
            CategoryChoice(L1Category.FOOD, "正餐"),
            CategoryCatalog.recognizedLabelChoice("正餐")
        )
        assertEquals(
            CategoryChoice(L1Category.MEMBERSHIP, "AI"),
            CategoryCatalog.recognizedLabelChoice("AI")
        )
        assertEquals(
            CategoryChoice(L1Category.SHOPPING, "电商购物"),
            CategoryCatalog.recognizedLabelChoice("购物")
        )
        assertEquals(
            CategoryChoice(L1Category.TRANSPORT, "打车公交"),
            CategoryCatalog.recognizedLabelChoice("交通")
        )
    }

    @Test
    fun `meal item names are classified as food before clothing keywords`() {
        val result = CategoryClassifier.classifyExpense(
            merchant = "老醋三样、炭烤鸡皮、尖椒包香肠"
        )

        assertEquals(L1Category.FOOD, result.l1)
        assertEquals("正餐", result.l2)
    }

    @Test
    fun `Meituan burger branch containing high speed rail is delivery food`() {
        val result = CategoryClassifier.classifyExpense(
            merchant = "牛约堡-牛内汉堡(高铁新城店)",
            note = "美团快送 商品费用 配送服务 合计¥41.10",
            sourceType = SourceType.MEITUAN_MONTHLY_PAY
        )

        assertEquals(L1Category.FOOD, result.l1)
        assertEquals("外卖聚餐", result.l2)
    }

    @Test
    fun `branch location containing high speed rail is not a rail transit expense`() {
        val result = CategoryClassifier.classifyExpense(
            merchant = "艾炒酸奶(苏州高铁吾悦店)",
            note = "美团 商品费用"
        )

        assertEquals(L1Category.FOOD, result.l1)
        assertEquals("饮料咖啡", result.l2)
    }

    @Test
    fun `rail ticket with travel evidence remains rail transit`() {
        val result = CategoryClassifier.classifyExpense(
            merchant = "中国铁路12306",
            note = "高铁票 G1234 乘车检票"
        )

        assertEquals(L1Category.TRANSPORT, result.l1)
        assertEquals("地铁高铁", result.l2)
    }

    @Test
    fun `Meituan dairy branch with high speed rail location stays food`() {
        val result = CategoryClassifier.classifyExpense(
            merchant = "艾炒酸奶(苏州高铁吾悦店)",
            note = "商品费用",
            sourceType = SourceType.MEITUAN_MONTHLY_PAY
        )

        assertEquals(L1Category.FOOD, result.l1)
        assertEquals("饮料咖啡", result.l2)
    }

    @Test
    fun `Meituan prepared meal beats generic product label`() {
        val result = CategoryClassifier.classifyExpense(
            merchant = "南枫记·示例餐厅(星河中店)",
            note = "商品费用 配送服务",
            sourceType = SourceType.MEITUAN_MONTHLY_PAY
        )

        assertEquals(L1Category.FOOD, result.l1)
        assertEquals("外卖聚餐", result.l2)
    }

    @Test
    fun `Meituan tea merchant is not reclassified by an unrelated food advertisement in OCR`() {
        val result = CategoryClassifier.classifyExpense(
            merchant = "喜茶(苏州北高铁站吾悦店)",
            note = "商品费用 鸭喜香轻柠茶(超大杯) 塔斯汀中国汉堡 今日免单000份",
            sourceType = SourceType.MEITUAN_MONTHLY_PAY
        )

        assertEquals(L1Category.FOOD, result.l1)
        assertEquals("饮料咖啡", result.l2)
    }

    @Test
    fun `Meituan generic product label defaults to snack fruit`() {
        val result = CategoryClassifier.classifyExpense(
            merchant = "美团闪购测试商户",
            note = "商品费用",
            sourceType = SourceType.MEITUAN_MONTHLY_PAY
        )

        assertEquals(L1Category.FOOD, result.l1)
        assertEquals("零食水果", result.l2)
    }

    @Test
    fun `Meituan specific daily good keeps its semantic shopping category`() {
        val result = CategoryClassifier.classifyExpense(
            merchant = "美团闪购屈臣氏",
            note = "商品费用 洗发水",
            sourceType = SourceType.MEITUAN_MONTHLY_PAY
        )

        assertEquals(L1Category.SHOPPING, result.l1)
        assertEquals("个护清洁", result.l2)
    }

    @Test
    fun `Jd generic product label remains ecommerce`() {
        val result = CategoryClassifier.classifyExpense(
            merchant = "京东订单",
            note = "商品费用",
            sourceType = SourceType.JD_BAITIAO
        )

        assertEquals(L1Category.SHOPPING, result.l1)
        assertEquals("电商购物", result.l2)
    }

    @Test
    fun `Meituan source defaults to snack fruit even with rail words`() {
        val result = CategoryClassifier.classifyExpense(
            merchant = "美团闪购测试商户",
            note = "高铁票 G1234 车次 乘车",
            sourceType = SourceType.MEITUAN_MONTHLY_PAY
        )

        assertEquals(L1Category.FOOD, result.l1)
        assertEquals("零食水果", result.l2)
    }

    @Test
    fun `rail ticket remains transport outside Meituan`() {
        val result = CategoryClassifier.classifyExpense(
            merchant = "中国铁路12306",
            note = "高铁票 G1234 车次 乘车",
            sourceType = SourceType.UNKNOWN
        )

        assertEquals(L1Category.TRANSPORT, result.l1)
        assertEquals("地铁高铁", result.l2)
    }

    @Test
    fun `income is not part of expense category picker`() {
        assertFalse(CategoryCatalog.expenseL1Categories.contains(L1Category.INCOME))
    }

    @Test
    fun `membership catalog exposes the same eight canonical options used by the editor`() {
        assertEquals(
            listOf("AI", "OpenRouter", "ChatGPT", "Claude", "Apple", "酷狗", "知识星球", "京东", "其他会员"),
            CategoryCatalog.l2OptionsFor(L1Category.MEMBERSHIP)
        )
        assertFalse(CategoryCatalog.l2OptionsFor(L1Category.MEMBERSHIP).contains("数字平台会员"))
        assertFalse(CategoryCatalog.membershipQuickChoices.any { it.l2 == "数字平台会员" })
    }

    @Test
    fun `app store membership imports map to Apple membership`() {
        val result = CategoryClassifier.classifyExpense(merchant = "App Store")

        assertEquals(L1Category.MEMBERSHIP, result.l1)
        assertEquals("Apple", result.l2)
    }

    @Test
    fun `old imported other rows can be reclassified for reports`() {
        val result = CategoryClassifier.effectiveExpenseCategory(
            storedL1 = L1Category.OTHER_ABNORMAL,
            storedL2 = "",
            merchant = "会员",
            note = "ChatGPT Plus"
        )

        assertEquals(L1Category.MEMBERSHIP, result.l1)
        assertEquals("ChatGPT", result.l2)
    }

    @Test
    fun `product semantics beat broad single character category hints`() {
        val scenarios = listOf(
            CategoryScenario("迈博旅苹果17pro壳", 66.26, L1Category.SHOPPING, "数码硬件"),
            CategoryScenario("苹果40W电源适配器", 329.00, L1Category.SHOPPING, "数码硬件"),
            CategoryScenario("打包费", 2.20, L1Category.LIVING, "生活杂费"),
            CategoryScenario("相宜本草去死皮啫喱", 27.52, L1Category.SHOPPING, "个护清洁"),
            CategoryScenario("华尔丝奢品沙龙", 58.00, L1Category.SHOPPING, "个护清洁"),
            CategoryScenario("可悠然沐浴产品", 82.34, L1Category.SHOPPING, "个护清洁"),
            CategoryScenario("正泰投钮开关", 56.46, L1Category.SHOPPING, "日用百货"),
            CategoryScenario("埃美柯黄铜闸阀", 43.70, L1Category.SHOPPING, "日用百货"),
            CategoryScenario("国际电工插排", 13.12, L1Category.SHOPPING, "日用百货"),
            CategoryScenario("绿田20V锂电池包", 138.00, L1Category.SHOPPING, "日用百货"),
            CategoryScenario("1 BIMLL汽车头枕", 75.00, L1Category.SHOPPING, "日用百货"),
            CategoryScenario("神券包", 4.90, L1Category.SHOPPING, "电商购物"),
            CategoryScenario("中国共产党宿迁市委员会组织部", 5.00, L1Category.SOCIAL, "组织会费"),
            CategoryScenario("中国共产党", 4.80, L1Category.SOCIAL, "组织会费"),
            CategoryScenario("穹隆山景区门票", 75.50, L1Category.ENTERTAINMENT, "旅游度假"),
            CategoryScenario("海露玻璃酸钠滴眼液", 45.00, L1Category.HEALTH, "健康用品"),
            CategoryScenario("百利冷隐形眼镜润眼液", 35.00, L1Category.HEALTH, "健康用品"),
            CategoryScenario("PLUS京典年卡", 99.00, L1Category.MEMBERSHIP, "京东"),
            CategoryScenario("Chat GPT会员", 148.00, L1Category.MEMBERSHIP, "ChatGPT"),
            CategoryScenario("5 U出行-经济型", 13.37, L1Category.TRANSPORT, "打车公交"),
            CategoryScenario("茶花刷子等", 20.00, L1Category.SHOPPING, "日用百货")
        )

        scenarios.forEach { scenario ->
            val result = CategoryClassifier.classifyExpense(
                primaryCategory = "家居",
                merchant = scenario.merchant,
                amount = scenario.amount
            )
            assertEquals(scenario.merchant, scenario.l1, result.l1)
            assertEquals(scenario.merchant, scenario.l2, result.l2)
        }
    }

    @Test
    fun `small household hardware does not become large home appliance`() {
        val small = CategoryClassifier.classifyExpense(
            primaryCategory = "家居",
            merchant = "摩恩手持花洒",
            amount = 329.00
        )
        val large = CategoryClassifier.classifyExpense(
            primaryCategory = "家居",
            merchant = "海尔洗衣机",
            amount = 3299.00
        )

        assertEquals("日用百货", small.l2)
        assertEquals("家居家电", large.l2)
    }

    @Test
    fun `membership catalog exposes AI but not legacy AI tools name`() {
        val options = CategoryCatalog.l2OptionsFor(L1Category.MEMBERSHIP)

        assertTrue(options.contains("AI"))
        assertFalse(options.contains("AI 工具会员"))
    }

    @Test
    fun `food options put delivery first and breakfast and meals last`() {
        assertEquals(
            listOf("外卖聚餐", "饮料咖啡", "零食水果", "早餐", "正餐"),
            CategoryCatalog.l2OptionsFor(L1Category.FOOD)
        )
    }

    @Test
    fun `legacy AI tools membership normalizes to AI`() {
        assertEquals(
            CategoryChoice(L1Category.MEMBERSHIP, "AI"),
            CategoryCatalog.normalizeStoredChoice(L1Category.MEMBERSHIP, "AI 工具会员")
        )
    }

    @Test
    fun `Meituan restaurant ignores isolated AI OCR noise`() {
        val result = CategoryClassifier.classifyExpense(
            merchant = "南枫记·示例餐厅(星河中心店)",
            note = "订单已完成 商品费用 合计¥24.8 Ai-!",
            sourceType = SourceType.MEITUAN_MONTHLY_PAY
        )

        assertEquals(CategoryChoice(L1Category.FOOD, "外卖聚餐"), result)
    }

    @Test
    fun `model APIs use AI while subscriptions keep dedicated membership categories`() {
        val chatGpt = CategoryClassifier.classifyExpense(merchant = "ChatGPT Plus")
        val claude = CategoryClassifier.classifyExpense(merchant = "Claude Pro")
        val api = CategoryClassifier.classifyExpense(merchant = "ChatGPT", note = "API Token 充值")

        assertEquals(CategoryChoice(L1Category.MEMBERSHIP, "ChatGPT"), chatGpt)
        assertEquals(CategoryChoice(L1Category.MEMBERSHIP, "Claude"), claude)
        assertEquals(CategoryChoice(L1Category.MEMBERSHIP, "AI"), api)
        assertEquals(
            CategoryChoice(L1Category.MEMBERSHIP, "OpenRouter"),
            CategoryClassifier.classifyExpense(merchant = "OpenRouter 模型服务")
        )
    }
}
