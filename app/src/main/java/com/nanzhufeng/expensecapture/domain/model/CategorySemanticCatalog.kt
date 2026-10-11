package com.nanzhufeng.expensecapture.domain.model

/** 只把商品与商户语义转换为证据；最终优先级与冲突由 [AutomaticCategoryDecisionCore] 统一裁决。 */
internal object CategorySemanticCatalog {
    fun evidenceFor(merchant: String, productTexts: List<String>, includeIndustryFallback: Boolean = false): List<CategoryEvidence> {
        val combinedText = (listOf(merchant) + productTexts).joinToString(" ")
        val modelMembershipChoice = when {
            merchant.contains("OpenRouter", ignoreCase = true) ->
                CategoryChoice(L1Category.MEMBERSHIP, "OpenRouter")
            containsAny(combinedText, "人工智能", "AI工具", "模型调用", "模型额度", "API", "Token") ||
                containsAny(combinedText, "OpenAI", "DeepSeek", "深度求索", "Midjourney", "Runway") ->
                CategoryChoice(L1Category.MEMBERSHIP, "AI")
            merchant.contains("ChatGPT", ignoreCase = true) ->
                CategoryChoice(L1Category.MEMBERSHIP, "ChatGPT")
            merchant.contains("Claude", ignoreCase = true) ->
                CategoryChoice(L1Category.MEMBERSHIP, "Claude")
            else -> null
        }
        if (modelMembershipChoice != null) {
            return listOf(CategoryEvidence(modelMembershipChoice, CategoryEvidenceKind.MERCHANT_TYPE, merchant))
        }

        return buildList {
        productTexts.filter(String::isNotBlank).forEach { product ->
            productRules.filter { rule -> rule.keywords.any { product.contains(it, ignoreCase = true) } }
                .forEach { rule -> add(CategoryEvidence(rule.choice, CategoryEvidenceKind.PRODUCT, product)) }
        }
        (merchantRules + if (includeIndustryFallback) modelIndustryRules else emptyList()).firstOrNull { rule -> rule.keywords.any { merchant.contains(it, ignoreCase = true) } }
            ?.let { rule -> add(CategoryEvidence(rule.choice, CategoryEvidenceKind.MERCHANT_TYPE, merchant)) }
        }
    }

    private data class SemanticRule(val choice: CategoryChoice, val keywords: Set<String>)

    private val productRules = listOf(
        SemanticRule(
            CategoryChoice(L1Category.SOCIAL, "组织会费"),
            setOf("党费", "团费", "组织会费", "工会会费", "协会会费", "商会会费")
        ),
        SemanticRule(CategoryChoice(L1Category.MEMBERSHIP, "Apple"), setOf("Apple Gift Card", "Apple GiftCard")),
        SemanticRule(
            CategoryChoice(L1Category.DIGITAL_SERVICE, "网络服务"),
            setOf("云服务", "云计算", "云服务器", "云存储", "对象存储", "云数据库", "云主机", "云资源", "云产品")
        ),
        SemanticRule(CategoryChoice(L1Category.FOOD, "零食水果"), setOf("QQ糖", "辣条", "雪糕", "零食", "水果")),
        SemanticRule(CategoryChoice(L1Category.FOOD, "烟酒茶"), setOf("奶茶", "咖啡", "茶饮", "果汁", "可乐", "香烟", "烟草", "白酒", "啤酒", "红酒", "纯净水", "矿泉水", "饮用水", "乌龙茶")),
        SemanticRule(CategoryChoice(L1Category.TRANSPORT, "充电加油停车"), setOf("停车费", "停车服务", "停车详情", "充电桩", "充电站", "汽车充电", "充电服务费")),
        SemanticRule(CategoryChoice(L1Category.FOOD, "早中晚餐"), setOf("门店用餐", "餐厅用餐", "餐饮消费")),
        SemanticRule(CategoryChoice(L1Category.HEALTH, "药品"), setOf("处方药", "感冒药", "退烧药", "胃药", "药品")),
        SemanticRule(CategoryChoice(L1Category.SHOPPING, "个护清洁"), setOf("洗发水", "护发素", "沐浴露", "牙膏")),
        SemanticRule(
            CategoryChoice(L1Category.SHOPPING, "数码硬件"),
            setOf("显卡", "RTX", "GeForce", "GPU")
        ),
        SemanticRule(
            CategoryChoice(L1Category.SHOPPING, "日用百货"),
            setOf("抽纸", "纸巾", "卷纸", "厕纸", "湿厕纸", "纸品", "垃圾袋", "保鲜袋")
        )
    )

    private val merchantRules = listOf(
        SemanticRule(
            CategoryChoice(L1Category.SOCIAL, "组织会费"),
            setOf("中国共产党", "共产主义青年团", "共青团委员会", "工会委员会", "委员会组织部")
        ),
        SemanticRule(
            CategoryChoice(L1Category.LIVING, "水电燃气"),
            setOf("供电公司", "电力公司", "燃气公司", "自来水公司")
        ),
        SemanticRule(CategoryChoice(L1Category.HEALTH, "药品"), setOf("药店", "药房"))
    )

    private val modelIndustryRules = listOf(
        SemanticRule(CategoryChoice(L1Category.FOOD, "早中晚餐"), setOf("餐饮管理", "餐饮有限公司", "餐厅", "饭店"))
    )

    /**
     * 超市是足够的商户经营类型信号。最终裁决仅在没有同商户个人历史时使用它，
     * 不把商品 OCR、平台或模型字段叠加为进入自动归类的门槛。
     */
    fun fallbackEvidenceForMerchant(merchant: String): CategoryEvidence? =
        merchant.takeIf { value -> value.contains("超市") }?.let { value ->
            CategoryEvidence(
                choice = CategoryChoice(L1Category.FOOD, "零食水果"),
                kind = CategoryEvidenceKind.MERCHANT_TYPE,
                snippet = value
            )
        }

    private fun containsAny(text: String, vararg keywords: String): Boolean =
        keywords.any { text.contains(it, ignoreCase = true) }
}
