package com.nanzhufeng.expensecapture.ui.capture

import com.nanzhufeng.expensecapture.domain.model.CategoryCatalog
import com.nanzhufeng.expensecapture.domain.model.L1Category

/** Exhaustive built-in category artwork. Labels are presentation only; no ledger reclassification. */
internal object CategoryIconCatalog {
    val secondary: Map<L1Category, Map<String, FlatIconKind>> = mapOf(
        L1Category.FOOD to mapOf(
            "外卖" to FlatIconKind.GROUP_MEAL,
            "烟酒茶" to FlatIconKind.DRINK,
            "零食水果" to FlatIconKind.FRUIT,
            "早中晚餐" to FlatIconKind.MEAL
        ),
        L1Category.TRANSPORT to mapOf(
            "打车公交" to FlatIconKind.CAR,
            "地铁高铁" to FlatIconKind.TRAIN,
            "飞机出行" to FlatIconKind.PLANE,
            "充电加油停车" to FlatIconKind.FUEL,
            "共享出行" to FlatIconKind.BIKE
        ),
        L1Category.LIVING to mapOf(
            "房租房贷" to FlatIconKind.RENT,
            "水电燃气" to FlatIconKind.WATER,
            "物业维修" to FlatIconKind.REPAIR,
            "家居家电" to FlatIconKind.SOFA,
            "生活杂费" to FlatIconKind.LIVING_BILLS
        ),
        L1Category.SHOPPING to mapOf(
            "衣物鞋包" to FlatIconKind.CLOTHING,
            "数码硬件" to FlatIconKind.DEVICE,
            "个护清洁" to FlatIconKind.BOTTLE,
            "日用百货" to FlatIconKind.BOX,
            "电商购物" to FlatIconKind.SHOPPING_CART
        ),
        L1Category.MEMBERSHIP to mapOf(
            "AI" to FlatIconKind.AI_KNOT,
            "OpenRouter" to FlatIconKind.OPENROUTER,
            "ChatGPT" to FlatIconKind.CHATGPT,
            "Claude" to FlatIconKind.CLAUDE,
            "Apple" to FlatIconKind.APPLE,
            "酷狗" to FlatIconKind.KUGOU,
            "知识星球" to FlatIconKind.KNOWLEDGE_PLANET,
            "京东" to FlatIconKind.JD_BAG,
            "其他会员" to FlatIconKind.MEMBER_CARD
        ),
        L1Category.ENTERTAINMENT to mapOf(
            "休闲玩乐" to FlatIconKind.LEISURE,
            "游戏充值" to FlatIconKind.GAME,
            "电影演出" to FlatIconKind.MOVIE,
            "旅游度假" to FlatIconKind.TRAVEL,
            "数字内容" to FlatIconKind.DIGITAL_CONTENT
        ),
        L1Category.LEARNING to mapOf(
            "课程培训" to FlatIconKind.COURSE,
            "书籍资料" to FlatIconKind.BOOK,
            "考试证书" to FlatIconKind.CERTIFICATE,
            "专业资料" to FlatIconKind.REFERENCE,
            "学习工具" to FlatIconKind.STUDY_TOOL
        ),
        L1Category.SOCIAL to mapOf(
            "红包礼金" to FlatIconKind.RED_ENVELOPE,
            "礼物" to FlatIconKind.GIFT,
            "聚会" to FlatIconKind.PARTY,
            "组织会费" to FlatIconKind.ORGANIZATION,
            "社交往来" to FlatIconKind.SOCIAL_EXCHANGE
        ),
        L1Category.HEALTH to mapOf(
            "药品" to FlatIconKind.MEDICINE,
            "门诊医院" to FlatIconKind.HOSPITAL,
            "体检" to FlatIconKind.CHECKUP,
            "保险" to FlatIconKind.SHIELD,
            "健康用品" to FlatIconKind.HEALTH_SUPPLIES
        ),
        L1Category.DIGITAL_SERVICE to mapOf(
            "手机话费" to FlatIconKind.PHONE,
            "宽带网络" to FlatIconKind.BROADBAND,
            "网络服务" to FlatIconKind.NETWORK_SERVICE
        ),
        L1Category.DONATION to mapOf(
            "公益捐赠" to FlatIconKind.CHARITY,
            "寺庙香火" to FlatIconKind.TEMPLE,
            "其他捐赠" to FlatIconKind.COMMUNITY_SUPPORT
        ),
        L1Category.FINANCE to mapOf(
            "投资亏损" to FlatIconKind.INVESTMENT_LOSS,
            "赔偿罚款" to FlatIconKind.FINE,
            "缴税" to FlatIconKind.TAX,
            "贷款" to FlatIconKind.LOAN
        ),
        L1Category.OTHER_ABNORMAL to mapOf(
            "其他消费" to FlatIconKind.OTHER_EXPENSE,
            "意外损失" to FlatIconKind.LOSS
        ),
        L1Category.INCOME to mapOf(
            "工资收入" to FlatIconKind.INCOME_WORK,
            "奖金收入" to FlatIconKind.BONUS,
            "外包收入" to FlatIconKind.FREELANCE_INCOME,
            "投资收入" to FlatIconKind.INCOME_INVEST,
            "利息收入" to FlatIconKind.INCOME_INTEREST,
            "礼金收入" to FlatIconKind.GIFT_INCOME,
            "意外来钱" to FlatIconKind.WINDFALL
        ),
    )

    fun exact(l1: L1Category, label: String): FlatIconKind? =
        secondary[l1]?.get(CategoryCatalog.canonicalL2Name(l1, label.trim()))

    fun exactLabel(label: String): FlatIconKind? =
        secondary.values.firstNotNullOfOrNull { it[label.trim()] }
}
