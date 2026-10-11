package com.nanzhufeng.expensecapture.domain.model

object LegacySuishoujiCategoryMapper {
    private data class Rule(
        val primaries: Set<String>,
        val secondaries: Set<String>,
        val choice: CategoryChoice
    )

    private val foodPrimaries = setOf("食品酒水", "食", "食品")
    private val transportPrimaries = setOf("行车交通", "行", "出行")
    private val housingPrimaries = setOf("居家物业", "居家生活", "住", "住房", "生活")
    private val shoppingPrimaries = setOf("购物", "购物消费", "衣", "衣服", "衣服饰品")

    private val rules = listOf(
        rule(foodPrimaries, setOf("早餐"), L1Category.FOOD, "早中晚餐"),
        rule(
            foodPrimaries,
            setOf("早午晚餐", "早.中.晚餐", "中餐", "晚餐", "美食", "买菜", "粮油米面"),
            L1Category.FOOD,
            "早中晚餐"
        ),
        rule(
            foodPrimaries,
            setOf("饮料奶茶咖啡", "饮料奶茶", "饮料咖啡", "烟酒茶", "酒水"),
            L1Category.FOOD,
            "烟酒茶"
        ),
        rule(foodPrimaries, setOf("水果零食", "零食", "零食水果", "水果"), L1Category.FOOD, "零食水果"),
        rule(foodPrimaries, setOf("外出美食", "外卖", "聚餐"), L1Category.FOOD, "外卖"),

        rule(transportPrimaries, setOf("打车公交", "公共交通", "打车租车", "打车", "租车", "公交", "交通卡充值", "公交卡充值"), L1Category.TRANSPORT, "打车公交"),
        rule(transportPrimaries, setOf("地铁", "火车", "高铁", "火车票", "高铁票"), L1Category.TRANSPORT, "地铁高铁"),
        rule(transportPrimaries, setOf("飞机", "机票"), L1Category.TRANSPORT, "飞机出行"),
        rule(transportPrimaries, setOf("加油", "加油费", "停车", "停车费"), L1Category.TRANSPORT, "充电加油停车"),
        rule(transportPrimaries, setOf("自行车", "共享单车"), L1Category.TRANSPORT, "共享出行"),

        rule(housingPrimaries, setOf("房租", "房贷"), L1Category.LIVING, "房租房贷"),
        rule(housingPrimaries, setOf("水电煤气", "水电费", "电费", "水费", "燃气费"), L1Category.LIVING, "水电燃气"),
        rule(housingPrimaries, setOf("维修保养", "物管费", "物业管理"), L1Category.LIVING, "物业维修"),
        rule(housingPrimaries, setOf("家居家电", "家电"), L1Category.LIVING, "家居家电"),
        rule(housingPrimaries, setOf("日常用品", "日用品", "生活用品"), L1Category.SHOPPING, "日用百货"),
        rule(housingPrimaries, setOf("网费"), L1Category.DIGITAL_SERVICE, "宽带网络"),
        rule(housingPrimaries, setOf("话费", "手机费"), L1Category.DIGITAL_SERVICE, "手机话费"),
        rule(housingPrimaries, setOf("伙食费"), L1Category.FOOD, "早中晚餐"),
        rule(housingPrimaries, setOf("会员", "会员账号"), L1Category.MEMBERSHIP, "其他会员"),
        rule(housingPrimaries, setOf("数码产品"), L1Category.SHOPPING, "数码硬件"),
        rule(housingPrimaries, setOf("药品"), L1Category.HEALTH, "药品"),
        rule(housingPrimaries, setOf("洗护用品", "护肤品"), L1Category.SHOPPING, "个护清洁"),
        rule(housingPrimaries, setOf("党费"), L1Category.SOCIAL, "组织会费"),
        rule(housingPrimaries, setOf("绿植"), L1Category.SHOPPING, "日用百货"),
        rule(housingPrimaries, setOf("书", "书籍"), L1Category.LEARNING, "书籍资料"),
        rule(housingPrimaries, setOf("理发"), L1Category.SHOPPING, "个护清洁"),

        rule(shoppingPrimaries, setOf("衣裤鞋帽", "衣服裤子", "衣服.裤子", "鞋袜", "鞋.帽.包包", "鞋帽包包"), L1Category.SHOPPING, "衣物鞋包"),
        rule(shoppingPrimaries, setOf("洗护用品", "清洁用品", "美妆护肤"), L1Category.SHOPPING, "个护清洁"),
        rule(shoppingPrimaries, setOf("电子数码", "数码产品", "数码硬件"), L1Category.SHOPPING, "数码硬件"),
        rule(shoppingPrimaries, setOf("家居日用", "办公用品", "家用纺织", "厨房用品", "家居饰品", "汽车用品"), L1Category.SHOPPING, "日用百货"),
        rule(shoppingPrimaries, setOf("家具家电"), L1Category.LIVING, "家居家电"),
        rule(shoppingPrimaries, setOf("书报杂志"), L1Category.LEARNING, "书籍资料"),

        rule(setOf("交流通讯"), setOf("手机费", "话费"), L1Category.DIGITAL_SERVICE, "手机话费"),
        rule(setOf("交流通讯"), setOf("上网费", "网费"), L1Category.DIGITAL_SERVICE, "宽带网络"),
        rule(setOf("交流通讯"), setOf("邮寄费"), L1Category.LIVING, "生活杂费"),

        rule(setOf("学习", "学习进修"), setOf("培训进修", "课程培训"), L1Category.LEARNING, "课程培训"),
        rule(setOf("学习", "学习进修"), setOf("书籍", "书报杂志"), L1Category.LEARNING, "书籍资料"),
        rule(setOf("学习", "学习进修"), setOf("工具", "数码装备"), L1Category.LEARNING, "学习工具"),

        rule(setOf("医疗保健"), setOf("药品费", "药品"), L1Category.HEALTH, "药品"),
        rule(setOf("医疗保健"), setOf("治疗费"), L1Category.HEALTH, "门诊医院"),
        rule(setOf("医疗保健"), setOf("保健费", "用品"), L1Category.HEALTH, "健康用品"),
        rule(setOf("医疗教育"), setOf("药品费"), L1Category.HEALTH, "药品"),
        rule(setOf("医疗教育"), setOf("学费"), L1Category.LEARNING, "课程培训"),

        rule(setOf("人情费用", "人情往来", "送"), setOf("红包", "婚嫁"), L1Category.SOCIAL, "红包礼金"),
        rule(setOf("人情费用", "人情往来", "送"), setOf("送礼请客", "请客", "孝敬家长"), L1Category.SOCIAL, "社交往来"),

        rule(setOf("休闲娱乐", "玩", "娱乐"), setOf("休闲玩乐", "其他娱乐", "玩乐", "运动健身", "运动", "K歌", "棋牌"), L1Category.ENTERTAINMENT, "休闲玩乐"),
        rule(setOf("休闲娱乐", "玩", "娱乐"), setOf("电影", "电影票"), L1Category.ENTERTAINMENT, "电影演出"),
        rule(setOf("休闲娱乐", "玩", "娱乐"), setOf("旅游度假", "旅游", "酒店住宿"), L1Category.ENTERTAINMENT, "旅游度假"),
        rule(setOf("休闲娱乐", "玩", "娱乐"), setOf("聚会", "交际聚会", "腐败聚会"), L1Category.SOCIAL, "聚会"),
        rule(setOf("出差旅游"), setOf("住宿费"), L1Category.ENTERTAINMENT, "旅游度假"),

        rule(transportPrimaries, setOf("公交地铁"), L1Category.TRANSPORT, "打车公交"),
        rule(transportPrimaries, setOf("私家车费用"), L1Category.TRANSPORT, "充电加油停车"),

        rule(setOf("捐赠"), setOf("爱心捐赠", "慈善捐助"), L1Category.DONATION, "公益捐赠"),
        rule(setOf("金融保险"), setOf("消费税收"), L1Category.FINANCE, "缴税"),
        rule(setOf("金融保险"), setOf("银行手续"), L1Category.OTHER_ABNORMAL, "其他消费")
    )

    fun map(primary: String, secondary: String): CategoryChoice? {
        val normalizedPrimary = normalize(primary)
        val normalizedSecondary = normalize(secondary)
        if (normalizedPrimary.isBlank() || normalizedSecondary.isBlank()) return null

        return rules.firstOrNull { rule ->
            normalizedPrimary in rule.primaries && normalizedSecondary in rule.secondaries
        }?.choice?.takeIf { choice ->
            choice.l2 in CategoryCatalog.l2OptionsFor(choice.l1)
        }
    }

    private fun rule(
        primaries: Set<String>,
        secondaries: Set<String>,
        l1: L1Category,
        l2: String
    ): Rule = Rule(
        primaries = primaries.map(::normalize).toSet(),
        secondaries = secondaries.map(::normalize).toSet(),
        choice = CategoryChoice(l1, l2)
    )

    private fun normalize(value: String): String = value
        .trim()
        .lowercase()
        .replace(Regex("\\s+"), "")
        .replace(Regex("[.。·]"), "")
}
