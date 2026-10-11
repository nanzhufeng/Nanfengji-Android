package com.nanzhufeng.expensecapture.domain.model

data class CategoryChoice(
    val l1: L1Category,
    val l2: String
)

data class MembershipQuickChoice(
    val label: String,
    val l2: String
)

object CategoryCatalog {
    val expenseL1Categories = listOf(
        L1Category.FOOD,
        L1Category.TRANSPORT,
        L1Category.LIVING,
        L1Category.SHOPPING,
        L1Category.MEMBERSHIP,
        L1Category.ENTERTAINMENT,
        L1Category.LEARNING,
        L1Category.SOCIAL,
        L1Category.HEALTH,
        L1Category.DIGITAL_SERVICE,
        L1Category.DONATION,
        L1Category.FINANCE,
        L1Category.OTHER_ABNORMAL
    )

    val expenseL2Options: Map<L1Category, List<String>> = mapOf(
        L1Category.FOOD to listOf("外卖", "烟酒茶", "零食水果", "早中晚餐"),
        L1Category.TRANSPORT to listOf("打车公交", "地铁高铁", "飞机出行", "充电加油停车", "共享出行"),
        L1Category.LIVING to listOf("房租房贷", "水电燃气", "物业维修", "家居家电", "生活杂费"),
        L1Category.SHOPPING to listOf("衣物鞋包", "数码硬件", "个护清洁", "日用百货", "电商购物"),
        L1Category.MEMBERSHIP to listOf("AI", "OpenRouter", "ChatGPT", "Claude", "Apple", "酷狗", "知识星球", "京东", "其他会员"),
        L1Category.ENTERTAINMENT to listOf("休闲玩乐", "游戏充值", "电影演出", "旅游度假", "数字内容"),
        L1Category.LEARNING to listOf("课程培训", "书籍资料", "考试证书", "专业资料", "学习工具"),
        L1Category.SOCIAL to listOf("红包礼金", "礼物", "聚会", "组织会费", "社交往来"),
        L1Category.HEALTH to listOf("药品", "门诊医院", "体检", "保险", "健康用品"),
        L1Category.DIGITAL_SERVICE to listOf("手机话费", "宽带网络", "网络服务"),
        L1Category.DONATION to listOf("公益捐赠", "寺庙香火", "其他捐赠"),
        L1Category.FINANCE to listOf("投资亏损", "赔偿罚款", "缴税", "贷款"),
        L1Category.OTHER_ABNORMAL to listOf("其他消费", "意外损失")
    )

    val incomeGroups: Map<String, List<String>> = mapOf(
        "职业收入" to listOf("工资收入", "奖金收入", "外包收入"),
        "其他收入" to listOf("投资收入", "利息收入", "礼金收入", "意外来钱")
    )

    val membershipQuickChoices = listOf(
        MembershipQuickChoice("AI", "AI"),
        MembershipQuickChoice("OpenRouter", "OpenRouter"),
        MembershipQuickChoice("ChatGPT", "ChatGPT"),
        MembershipQuickChoice("Claude", "Claude"),
        MembershipQuickChoice("Apple", "Apple"),
        MembershipQuickChoice("酷狗", "酷狗"),
        MembershipQuickChoice("知识星球", "知识星球"),
        MembershipQuickChoice("京东", "京东")
    )

    fun defaultL2(l1: L1Category): String = when (l1) {
        L1Category.INCOME -> incomeGroups.values.firstOrNull()?.firstOrNull().orEmpty()
        else -> expenseL2Options[l1]?.firstOrNull().orEmpty()
    }

    fun l2OptionsFor(l1: L1Category): List<String> =
        expenseL2Options[l1].orEmpty()

    /** AI 只能从当前正式分类目录中选择；“其他消费”是未识别状态，不作为推荐选项。 */
    fun expenseCategoryPromptSchema(): String = expenseL2Options
        .filterKeys { it != L1Category.OTHER_ABNORMAL }
        .entries
        .joinToString("；") { (l1, options) -> "${l1.label}：${options.joinToString("、")}" }

    /**
     * Maps a category label already recognized from a bill into the canonical category tree.
     * Exact L2 labels are authoritative; short ledger headings use a conservative default L2.
     */
    fun recognizedLabelChoice(label: String): CategoryChoice? {
        val normalized = label.trim().replace(Regex("""\s+"""), "")
        if (normalized.isBlank()) return null
        legacyL2Aliases.forEach { (l1, aliases) -> aliases[normalized]?.let { return CategoryChoice(l1, it) } }
        expenseL2Options.forEach { (l1, options) ->
            options.firstOrNull { it.replace(" ", "") == normalized }?.let { l2 ->
                return CategoryChoice(l1, l2)
            }
        }
        incomeGroups.forEach { (_, options) ->
            options.firstOrNull { it.replace(" ", "") == normalized }?.let { l2 ->
                return CategoryChoice(L1Category.INCOME, l2)
            }
        }
        L1Category.entries.firstOrNull { it.label.replace(" ", "") == normalized }?.let { l1 ->
            return CategoryChoice(l1, defaultL2(l1))
        }
        return when (normalized) {
            "餐饮", "饮食", "餐" -> CategoryChoice(L1Category.FOOD, "早中晚餐")
            "交通", "出行" -> CategoryChoice(L1Category.TRANSPORT, "打车公交")
            "家居", "家电" -> CategoryChoice(L1Category.LIVING, "家居家电")
            "居住", "住房" -> CategoryChoice(L1Category.LIVING, "房租房贷")
            "购物" -> CategoryChoice(L1Category.SHOPPING, "电商购物")
            "服饰" -> CategoryChoice(L1Category.SHOPPING, "衣物鞋包")
            "缴费" -> CategoryChoice(L1Category.LIVING, "生活杂费")
            "通讯" -> CategoryChoice(L1Category.DIGITAL_SERVICE, "手机话费")
            else -> null
        }
    }

    fun displayOrder(
        l1: L1Category,
        name: String,
        builtIn: Boolean,
        storedSortOrder: Int
    ): Int {
        if (l1 == L1Category.MEMBERSHIP) {
            return l2OptionsFor(l1).indexOf(name).takeIf { it >= 0 }
                ?: 1_000 + storedSortOrder.coerceAtLeast(0)
        }
        if (l1 != L1Category.FOOD) return storedSortOrder
        return when (name) {
            "外卖" -> 0
            "烟酒茶" -> 100
            "零食水果" -> 200
            "早中晚餐" -> 10_000
            else -> (if (builtIn) 500 else 1_000) + storedSortOrder.coerceAtLeast(0)
        }
    }

    /** 饮食与会员沿用已发布的主键位置；视觉顺序不改变持久身份。 */
    fun builtInStorageIndex(l1: L1Category, name: String, displayIndex: Int): Int =
        if (l1 == L1Category.FOOD) {
            // 首个已发布目录：早餐0、正餐1、饮料咖啡2、零食水果3、外卖聚餐4。
            // 视觉顺序不能改变这些持久标识；合并餐类沿用早餐0，正餐1保留停用。
            when (name) {
                "外卖" -> 4
                "烟酒茶" -> 2
                "零食水果" -> 3
                "早中晚餐" -> 0
                else -> displayIndex
            }
        } else if (l1 == L1Category.MEMBERSHIP) {
            when (name) {
                "AI" -> 0
                "其他会员" -> 1
                "ChatGPT" -> 2
                "Claude" -> 3
                "Apple" -> 4
                "酷狗" -> 5
                "知识星球" -> 6
                "京东" -> 7
                "OpenRouter" -> 8
                else -> displayIndex
            }
        } else {
            displayIndex
        }

    fun incomeGroupFor(l2: String): String =
        incomeGroups.entries.firstOrNull { (_, options) -> l2 in options }?.key
            ?: incomeGroups.keys.first()

    private val legacyL2Aliases = mapOf(
        L1Category.FOOD to mapOf("外卖聚餐" to "外卖", "早餐" to "早中晚餐", "正餐" to "早中晚餐", "饮料咖啡" to "烟酒茶", "饮料" to "烟酒茶"),
        L1Category.TRANSPORT to mapOf("加油停车" to "充电加油停车"),
        L1Category.MEMBERSHIP to mapOf(
            "AI 工具会员" to "AI",
            "数字平台会员" to "其他会员"
        )
    )

    /** 已知旧名称只作为兼容输入；用户管理的二级分类不能被静态默认项覆盖。 */
    fun legacyLabelsFor(l1: L1Category, l2: String): Set<String> =
        legacyL2Aliases[l1].orEmpty().filterValues { it == l2 }.keys

    /** 明确退役名称的精确对应表；不依据持久槽位或识别内容。 */
    fun retiredL2Renames(l1: L1Category): Map<String, String> = legacyL2Aliases[l1].orEmpty()

    fun canonicalL2Name(l1: L1Category, l2: String): String = legacyL2Aliases[l1]?.get(l2) ?: l2

    fun normalizeStoredChoice(l1: L1Category, l2: String): CategoryChoice {
        if (l1.name.startsWith("CUSTOM:")) return CategoryChoice(l1, l2)
        val canonicalL2 = canonicalL2Name(l1, l2)
        // 存量/便携数据可含用户管理的二级分类；静态默认目录不能把它改成第一项。
        // 自动录入的启用/停用校验由当前 CategoryRuntimeCatalog 所有。
        return CategoryChoice(l1, canonicalL2.ifBlank { defaultL2(l1) })
    }

    fun isMembershipQuickLabel(label: String): Boolean =
        label == "其他会员" || membershipQuickChoices.any { it.label == label }
}

object CategoryClassifier {
    fun effectiveExpenseCategory(
        storedL1: L1Category,
        storedL2: String,
        merchant: String,
        note: String,
        amount: Double? = null
    ): CategoryChoice {
        if (storedL1 != L1Category.OTHER_ABNORMAL && storedL2.isNotBlank()) {
            return CategoryCatalog.normalizeStoredChoice(storedL1, storedL2)
        }
        val inferred = classifyExpense(
            primaryCategory = storedL1.label,
            secondaryCategory = storedL2,
            merchant = merchant,
            note = note,
            amount = amount
        )
        return if (inferred.l1 != L1Category.OTHER_ABNORMAL) {
            inferred
        } else {
            CategoryChoice(storedL1, storedL2.ifBlank { CategoryCatalog.defaultL2(storedL1) })
        }
    }

    fun classifyExpense(
        primaryCategory: String = "",
        secondaryCategory: String = "",
        merchant: String = "",
        note: String = "",
        amount: Double? = null,
        sourceType: SourceType = SourceType.UNKNOWN
    ): CategoryChoice = when (val decision = AutomaticCategoryDecisionCore.decide(
        AutomaticCategoryDecisionInput(
            merchant = merchant,
            productTexts = listOf(note),
            sourceType = sourceType,
            primaryCategory = primaryCategory,
            secondaryCategory = secondaryCategory,
            amount = amount
        )
    )) {
        is AutomaticCategoryDecision.Resolved -> decision.choice
        is AutomaticCategoryDecision.ReviewRequired -> CategoryChoice(L1Category.OTHER_ABNORMAL, "其他消费")
    }

    internal fun legacyClassifyExpense(
        primaryCategory: String = "",
        secondaryCategory: String = "",
        merchant: String = "",
        note: String = "",
        amount: Double? = null,
        sourceType: SourceType = SourceType.UNKNOWN
    ): CategoryChoice {
        val text = listOf(primaryCategory, secondaryCategory, merchant, note)
            .joinToString(" ")
            .trim()
        val lower = text.lowercase()
        val compactLower = lower.replace(" ", "")
        val merchantAndNote = "$merchant $note".trim()
        val isMeituanOrder = sourceType == SourceType.MEITUAN_MONTHLY_PAY

        if (text.contains("\u7f03\u6220\u5bb3\u675e")) {
            return CategoryChoice(L1Category.TRANSPORT, "打车公交")
        }

        val candidate = when {
            hasAny(compactLower, "openrouter") ->
                CategoryChoice(L1Category.MEMBERSHIP, "OpenRouter")
            hasAny(text, "人工智能", "AI工具", "模型调用", "模型额度", "API", "Token") ||
                hasAny(compactLower, "openai", "deepseek", "深度求索", "midjourney", "runway") ->
                CategoryChoice(L1Category.MEMBERSHIP, "AI")
            hasAny(compactLower, "chatgpt") ->
                CategoryChoice(L1Category.MEMBERSHIP, "ChatGPT")
            hasAny(compactLower, "claude") ->
                CategoryChoice(L1Category.MEMBERSHIP, "Claude")

            hasAny(
                text,
                "党费", "团费", "组织会费", "工会会费", "协会会费", "商会会费",
                "中国共产党", "共产主义青年团", "共青团委员会", "工会委员会", "委员会组织部", "组织部"
            ) ->
                CategoryChoice(L1Category.SOCIAL, "组织会费")

            hasAny(text, "话费", "手机费", "Ultra Mobile", "PayGo") ||
                hasAny(merchantAndNote, "缴费机构", "数费机构") ->
                CategoryChoice(L1Category.DIGITAL_SERVICE, "手机话费")

            hasAny(text, "宽带") ->
                CategoryChoice(L1Category.DIGITAL_SERVICE, "宽带网络")

            hasAny(text, "网络服务", "网络订阅", "流量套餐", "手机流量", "上网服务") ->
                CategoryChoice(L1Category.DIGITAL_SERVICE, "网络服务")

            // 商户本身是明确饮品品牌时，优先于整页 OCR 末尾混入的其他餐饮广告。
            // 只看商户字段，不能把广告中的“汉堡”等词反向覆盖真实订单品类。
            merchant.isExplicitBeverageMerchant() ->
                CategoryChoice(L1Category.FOOD, "烟酒茶")

            // 美团的“商品费用”是页面固定字段，不能单独视为电商。只有明确的现制餐食
            // 语义才归外卖；饮料、零食、闪购日用品仍按各自商品语义继续裁决。
            isMeituanOrder && hasAny(
                merchantAndNote,
                "午餐", "晚餐", "中餐", "早午晚餐", "米饭", "炒饭", "餐饮", "餐厅", "餐馆", "饭店", "菜馆",
                "汉堡", "凉皮", "肉夹馍", "面馆", "面条", "米线", "粉丝", "饺子", "馄饨", "麻辣烫",
                "冒菜", "黄焖鸡", "猪脚饭", "烧鸭饭", "快餐", "套餐", "小吃", "卤味", "烤串", "串串",
                "烧烤", "烤肉", "火锅", "披萨", "炸鸡", "烫饭", "肥肠", "小酥肉"
            ) ->
                CategoryChoice(L1Category.FOOD, "外卖")
            hasAny(text, "早餐") -> CategoryChoice(L1Category.FOOD, "早中晚餐")
            hasAny(
                text,
                "午餐", "晚餐", "中餐", "早午晚餐", "米饭", "炒饭", "餐饮", "餐厅", "餐馆", "饭店", "菜馆",
                "汉堡", "凉皮", "肉夹馍", "面馆", "面条", "米线", "粉丝", "饺子", "馄饨", "麻辣烫",
                "冒菜", "黄焖鸡", "猪脚饭", "烧鸭饭", "快餐", "套餐", "小吃", "卤味", "烧烤", "烤肉",
                "火锅", "披萨", "炸鸡"
            ) ->
                CategoryChoice(L1Category.FOOD, "早中晚餐")
            hasAny(text, "牛肉", "羊肉", "鸡肉", "鸡皮", "香肠", "老醋", "尖椒", "炭烤", "烤串", "串串", "烫饭", "肥肠", "小酥肉") ->
                CategoryChoice(L1Category.FOOD, "早中晚餐")
            hasAny(text, "饮料", "奶茶", "酸奶", "茶饮", "柠茶", "咖啡", "星巴克", "瑞幸", "喜茶", "香烟", "烟草", "白酒", "啤酒", "红酒", "酒水") ->
                CategoryChoice(L1Category.FOOD, "烟酒茶")
            hasAny(text, "零食", "水果") ->
                CategoryChoice(L1Category.FOOD, "零食水果")
            hasAny(text, "食品", "酒水", "外卖", "聚餐") ->
                CategoryChoice(L1Category.FOOD, "外卖")

            hasAny(text, "打车", "公交", "滴滴", "网约车", "出租车", "特快服务", "快车服务", "出行-经济型", "旅程-经济型") ->
                CategoryChoice(L1Category.TRANSPORT, "打车公交")
            // “高铁/地铁”可能只是商场、分店或地址名。只有票务、车次、候车或乘车等
            // 实际出行语义同屏时，才归入地铁高铁；证据不足宁可落到其他消费。
            hasAny(text, "地铁票", "高铁票", "火车票", "铁路12306", "中国铁路", "车次", "候车", "检票", "乘车") ->
                CategoryChoice(L1Category.TRANSPORT, "地铁高铁")
            hasAny(text, "飞机", "机票") ->
                CategoryChoice(L1Category.TRANSPORT, "飞机出行")
            hasAny(text, "加油", "停车", "充电桩", "充电站", "汽车充电", "充电服务费") ->
                CategoryChoice(L1Category.TRANSPORT, "充电加油停车")
            merchantAndNote.hasMallVehiclePlateEvidence() ->
                CategoryChoice(L1Category.TRANSPORT, "充电加油停车")
            hasAny(text, "共享单车", "共享出行") ->
                CategoryChoice(L1Category.TRANSPORT, "共享出行")

            hasAny(merchantAndNote, "房租", "房贷", "房东") ->
                CategoryChoice(L1Category.LIVING, "房租房贷")
            hasAny(text, "水电", "燃气", "电费", "水费") ->
                CategoryChoice(L1Category.LIVING, "水电燃气")
            hasAny(text, "物业费", "物业管理", "上门维修", "维修服务") ->
                CategoryChoice(L1Category.LIVING, "物业维修")
            hasAny(merchantAndNote, "打包费") ->
                CategoryChoice(L1Category.LIVING, "生活杂费")
            amount != null && amount >= 1000.0 &&
                hasAny(merchantAndNote, "冰箱", "洗衣机", "电视机", "空调", "热水器", "沙发", "床垫", "扫地机器人") ->
                CategoryChoice(L1Category.LIVING, "家居家电")

            hasAny(merchantAndNote, "滴眼液", "眼药水", "润眼液", "玻璃酸钠", "隐形眼镜", "葡萄糖片") ->
                CategoryChoice(L1Category.HEALTH, "健康用品")
            hasAny(text, "洗护用品", "个护清洁") ||
                hasAny(merchantAndNote, "洗剪吹", "理发", "发型", "奢品沙龙", "去死皮", "去角质", "沐浴露", "沐浴产品", "洗面奶", "牙刷", "牙膏", "洗发水", "护发素") ->
                CategoryChoice(L1Category.SHOPPING, "个护清洁")
            hasAny(text, "数码硬件", "数码产品", "电子数码") ||
                hasAny(merchantAndNote, "手机壳", "pro壳", "电源适配器", "充电器", "充电头", "数据线", "硬盘", "键盘", "耳机", "电脑", "手机", "数码", "显卡", "RTX", "GeForce", "GPU") ->
                CategoryChoice(L1Category.SHOPPING, "数码硬件")
            hasAny(text, "日用百货") || hasAny(
                merchantAndNote,
                "日用", "日用品", "日常用品", "生活用品", "垃圾袋", "抽纸", "纸巾", "保温杯", "保溫杯",
                "鞋拔", "甲沟炎工具", "按钮开关", "旋钮开关", "投钮开关", "插座", "插排", "闸阀", "阀门",
                "水龙头", "花洒", "阴角线", "保护条", "百叶窗帘", "窗帘", "执手锁", "门锁", "三脚架",
                "汽车头枕", "头枕", "锂电池包", "电池包", "工具", "吹风机专用配件", "专用配件", "刷子",
                "扫把", "拖把", "空气炸锅", "花洒", "筷子", "碳化抑菌筷"
            ) ->
                CategoryChoice(L1Category.SHOPPING, "日用百货")
            hasAny(merchantAndNote, "神券包") ->
                CategoryChoice(L1Category.SHOPPING, "电商购物")
            hasAny(text, "衣物鞋包") ||
                hasAny(merchantAndNote, "衣物", "鞋包", "服饰", "卫衣", "毛衣", "外套", "针织衫", "衬衫", "羽绒服", "鹅绒服", "拖鞋", "皮鞋", "运动鞋", "背包", "手提包", "女包", "男包") ->
                CategoryChoice(L1Category.SHOPPING, "衣物鞋包")
            // 京东、拼多多等电商在商品语义缺失时可以保留电商兜底；美团订单页同样会
            // 出现“商品费用”，不能据此虚构为电商购物，缺少具体商品时保守归其他消费。
            !isMeituanOrder && (hasAny(text, "购物", "商品", "淘宝", "拼多多") || lower.contains("shopping")) ->
                CategoryChoice(L1Category.SHOPPING, "电商购物")

            hasAny(text, "课程", "培训", "进修") ->
                CategoryChoice(L1Category.LEARNING, "课程培训")
            hasAny(text, "书籍资料", "书籍", "图书", "教材", "电子书", "书报", "杂志") ->
                CategoryChoice(L1Category.LEARNING, "书籍资料")
            hasAny(text, "考试", "证书") ->
                CategoryChoice(L1Category.LEARNING, "考试证书")
            hasAny(text, "学习", "专业") ->
                CategoryChoice(L1Category.LEARNING, "专业资料")

            hasAny(text, "娱乐", "休闲", "玩乐") ->
                CategoryChoice(L1Category.ENTERTAINMENT, "休闲玩乐")
            hasAny(text, "游戏", "充值") ->
                CategoryChoice(L1Category.ENTERTAINMENT, "游戏充值")
            hasAny(text, "电影", "演出") ->
                CategoryChoice(L1Category.ENTERTAINMENT, "电影演出")
            hasAny(text, "旅游", "景区", "门票", "游乐园", "动物园", "博物馆") ->
                CategoryChoice(L1Category.ENTERTAINMENT, "旅游度假")

            hasAny(text, "红包", "礼金") ->
                CategoryChoice(L1Category.SOCIAL, "红包礼金")
            hasAny(text, "礼物") ->
                CategoryChoice(L1Category.SOCIAL, "礼物")
            hasAny(text, "人情", "社交", "聚会") ->
                CategoryChoice(L1Category.SOCIAL, "社交往来")

            hasAny(text, "药品", "药店", "处方药", "感冒药", "退烧药", "胃药") ->
                CategoryChoice(L1Category.HEALTH, "药品")
            hasAny(text, "医疗", "医院", "门诊") ->
                CategoryChoice(L1Category.HEALTH, "门诊医院")
            hasAny(text, "体检") ->
                CategoryChoice(L1Category.HEALTH, "体检")
            hasAny(text, "保险") ->
                CategoryChoice(L1Category.HEALTH, "保险")

            hasAny(text, "健康用品") ->
                CategoryChoice(L1Category.HEALTH, "健康用品")

            hasAny(text, "App Store", "Apple Music", "iCloud") ->
                CategoryChoice(L1Category.MEMBERSHIP, "Apple")
            hasAny(text, "酷狗") ->
                CategoryChoice(L1Category.MEMBERSHIP, "酷狗")
            hasAny(text, "知识星球") ->
                CategoryChoice(L1Category.MEMBERSHIP, "知识星球")
            hasAny(text, "京东会员", "京东PLUS", "PLUS京典年卡", "PLUS年卡") ->
                CategoryChoice(L1Category.MEMBERSHIP, "京东")
            hasAny(text, "会员", "订阅") ->
                CategoryChoice(L1Category.MEMBERSHIP, "其他会员")

            primaryCategory == "生活" || secondaryCategory == "生活杂费" ->
                CategoryChoice(L1Category.LIVING, "生活杂费")
            primaryCategory.contains("家居") || secondaryCategory.contains("家居") ->
                if (amount != null && amount >= 1000.0) {
                    CategoryChoice(L1Category.LIVING, "家居家电")
                } else {
                    CategoryChoice(L1Category.SHOPPING, "日用百货")
                }
            primaryCategory.contains("购物") || secondaryCategory.contains("购物") ->
                CategoryChoice(L1Category.SHOPPING, "电商购物")
            primaryCategory.contains("交通") || primaryCategory.contains("出行") ->
                CategoryChoice(L1Category.TRANSPORT, "打车公交")

            hasAny(text, "捐赠", "捐款", "慈善捐助", "爱心捐助", "公益慈善") ->
                CategoryChoice(L1Category.DONATION, "公益捐赠")

            else -> CategoryChoice(L1Category.OTHER_ABNORMAL, "其他消费")
        }
        // 美团的订单页只代表外卖、闪购或跑腿消费。地点、商场或店名中的交通词
        // 不能把它们升级为出行交通；“商品费用/购物”等页面通用词也不能虚构为电商。
        // 具体的日用品、个护、数码等已在上方按商品语义归类，不受这条兜底边界影响。
        return if (isMeituanOrder && (
            candidate.l1 == L1Category.TRANSPORT ||
                    (candidate.l1 == L1Category.SHOPPING && candidate.l2 == "电商购物" &&
                        !hasAny(merchantAndNote, "神券包"))
            )
        ) {
            CategoryChoice(L1Category.OTHER_ABNORMAL, "其他消费")
        } else {
            candidate
        }
    }

    fun classifyIncome(primaryCategory: String = "", secondaryCategory: String = ""): CategoryChoice {
        val text = "$primaryCategory $secondaryCategory"
        val l2 = when {
            hasAny(text, "工资") -> "工资收入"
            hasAny(text, "奖金") -> "奖金收入"
            hasAny(text, "外包", "兼职") -> "外包收入"
            hasAny(text, "投资") -> "投资收入"
            hasAny(text, "利息") -> "利息收入"
            hasAny(text, "礼金", "红包") -> "礼金收入"
            hasAny(text, "意外") -> "意外来钱"
            else -> "工资收入"
        }
        return CategoryChoice(L1Category.INCOME, l2)
    }

    private fun String.isExplicitBeverageMerchant(): Boolean = hasAny(
        this,
        "喜茶", "星巴克", "瑞幸", "奈雪", "茶百道", "蜜雪冰城", "霸王茶姬", "古茗", "沪上阿姨",
        "奶茶", "茶饮", "咖啡"
    )

    private fun String.hasMallVehiclePlateEvidence(): Boolean =
        hasAny(this, "广场", "商场", "购物中心") &&
            Regex("[京津沪渝冀豫云辽黑湘皖鲁新苏浙赣鄂桂甘晋蒙陕吉闽贵粤青藏川宁琼][A-Z][A-Z0-9]{5,6}")
                .containsMatchIn(uppercase())

    private fun hasAny(text: String, vararg keywords: String): Boolean =
        keywords.any { text.contains(it, ignoreCase = true) }
}
