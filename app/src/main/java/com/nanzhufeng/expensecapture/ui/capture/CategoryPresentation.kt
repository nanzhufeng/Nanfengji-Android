package com.nanzhufeng.expensecapture.ui.capture

import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType
import com.nanzhufeng.expensecapture.data.repository.ManagedCategoryGroup

/** One naming/icon projection, shared by management, entry and ledger consumers. */
internal data class CategoryPresentation(val label: String, val icon: FlatIconKind)

internal fun primaryCategoryPresentation(group: ManagedCategoryGroup) =
    CategoryPresentation(group.label, primaryCategoryIcon(group.l1))

internal fun primaryCategoryIcon(l1: L1Category): FlatIconKind = when (l1) {
    L1Category.FOOD -> FlatIconKind.FOOD
    L1Category.TRANSPORT -> FlatIconKind.TRANSPORT
    L1Category.LIVING -> FlatIconKind.HOME
    L1Category.SHOPPING -> FlatIconKind.SHOPPING_BAG
    L1Category.MEMBERSHIP -> FlatIconKind.MEMBERSHIP
    L1Category.ENTERTAINMENT -> FlatIconKind.ENTERTAINMENT
    L1Category.LEARNING -> FlatIconKind.LEARNING
    L1Category.SOCIAL -> FlatIconKind.SOCIAL
    L1Category.HEALTH -> FlatIconKind.HEALTH
    L1Category.DIGITAL_SERVICE -> FlatIconKind.NETWORK
    L1Category.DONATION -> FlatIconKind.DONATION
    L1Category.FINANCE -> FlatIconKind.FINANCE
    L1Category.OTHER_ABNORMAL -> FlatIconKind.OTHER
    L1Category.INCOME -> FlatIconKind.INCOME
    else -> FlatIconKind.OTHER
}

internal fun secondaryCategoryPresentation(l1: L1Category, name: String) =
    CategoryPresentation(name, iconKindForCategorySummary(l1, name))

fun iconKindForCategorySummary(l1: L1Category, l2: String): FlatIconKind =
    CategoryIconCatalog.exact(l1, l2) ?: if (l2.isBlank()) primaryCategoryIcon(l1)
    else iconKindForOption(l2).takeUnless { it == FlatIconKind.OTHER } ?: primaryCategoryIcon(l1)

internal fun iconKindForIncome(label: String): FlatIconKind =
    CategoryIconCatalog.exact(L1Category.INCOME, label) ?: FlatIconKind.INCOME

fun iconKindForSource(source: SourceType): FlatIconKind = when (source) {
    SourceType.MANUAL -> FlatIconKind.MANUAL_PEN
    SourceType.WECHAT_PAY -> FlatIconKind.WECHAT
    SourceType.ALIPAY -> FlatIconKind.ALIPAY
    SourceType.BANK_CARD -> FlatIconKind.BANK_CARD
    SourceType.CREDIT_CARD -> FlatIconKind.CREDIT_CARD
    SourceType.JD_BAITIAO -> FlatIconKind.JD_BAG
    SourceType.MEITUAN_MONTHLY_PAY -> FlatIconKind.MEITUAN
    SourceType.TAOBAO -> FlatIconKind.TAOBAO
    SourceType.PINDUODUO -> FlatIconKind.PINDUODUO
    SourceType.CSV, SourceType.XLSX -> FlatIconKind.TABLE_FILE
    SourceType.ONE_SHOT_CAPTURE -> FlatIconKind.SHIELD
    SourceType.IMAGE -> FlatIconKind.IMAGE_IMPORT
    SourceType.SUBSCRIPTION_PLAN -> FlatIconKind.AI_KNOT
    SourceType.UNKNOWN -> FlatIconKind.OTHER
}

internal fun iconKindForRegion(region: Region): FlatIconKind = when (region) {
    Region.CN -> FlatIconKind.CURRENCY_CNY
    Region.US -> FlatIconKind.CURRENCY_USD
    Region.HK -> FlatIconKind.CURRENCY_HKD
}

internal fun iconKindForOption(label: String, mark: String = ""): FlatIconKind {
    CategoryIconCatalog.exactLabel(label)?.let { return it }
    val text = "$label $mark"
    return when {
        text.contains("职业收入") -> FlatIconKind.INCOME_EMPLOYMENT
        text.contains("其他收入") -> FlatIconKind.INCOME_OTHER
        text.contains("ChatGPT", ignoreCase = true) -> FlatIconKind.CHATGPT
        text.contains("OpenRouter", ignoreCase = true) -> FlatIconKind.OPENROUTER
        text.contains("Claude", ignoreCase = true) -> FlatIconKind.CLAUDE
        text.contains("Apple", ignoreCase = true) -> FlatIconKind.APPLE
        text.contains("酷狗") -> FlatIconKind.KUGOU
        text.contains("知识星球") -> FlatIconKind.KNOWLEDGE_PLANET
        text.contains("京东") -> FlatIconKind.JD_BAG
        text.contains("AI", ignoreCase = true) || text.contains("会员") || text.contains("订阅") -> FlatIconKind.AI_KNOT
        text.contains("早餐") -> FlatIconKind.BREAKFAST
        text.contains("正餐") || text.contains("饭") || text.contains("餐") -> FlatIconKind.MEAL
        text.contains("饮料") || text.contains("咖啡") || text.contains("茶") -> FlatIconKind.DRINK
        text.contains("零食") || text.contains("水果") -> FlatIconKind.FRUIT
        text.contains("外卖") || text.contains("聚餐") -> FlatIconKind.GROUP_MEAL
        text.contains("饮食") -> FlatIconKind.FOOD
        text.contains("公交") || text.contains("打车") || text.contains("出行交通") -> FlatIconKind.CAR
        text.contains("地铁") || text.contains("高铁") || text.contains("火车") -> FlatIconKind.TRAIN
        text.contains("飞机") -> FlatIconKind.PLANE
        text.contains("加油") || text.contains("停车") -> FlatIconKind.FUEL
        text.contains("共享") -> FlatIconKind.BIKE
        text.contains("房租") || text.contains("房贷") || text.contains("居住") -> FlatIconKind.HOME
        text.contains("水电") || text.contains("燃气") -> FlatIconKind.WATER
        text.contains("物业") || text.contains("维修") -> FlatIconKind.REPAIR
        text.contains("家居") || text.contains("家电") -> FlatIconKind.SOFA
        text.contains("衣物") || text.contains("电商") || text.contains("购物") -> FlatIconKind.SHOPPING_BAG
        text.contains("数码") || text.contains("硬件") -> FlatIconKind.DEVICE
        text.contains("个护") || text.contains("清洁") -> FlatIconKind.BOTTLE
        text.contains("日用") || text.contains("百货") -> FlatIconKind.BOX
        text.contains("娱乐") || text.contains("休闲") || text.contains("玩乐") -> FlatIconKind.ENTERTAINMENT
        text.contains("游戏") -> FlatIconKind.GAME
        text.contains("电影") || text.contains("演出") -> FlatIconKind.MOVIE
        text.contains("旅游") || text.contains("度假") -> FlatIconKind.TRAVEL
        text.contains("课程") -> FlatIconKind.COURSE
        text.contains("书籍") -> FlatIconKind.BOOK
        text.contains("考试") || text.contains("证书") -> FlatIconKind.CERTIFICATE
        text.contains("专业资料") || text.contains("资料") -> FlatIconKind.REFERENCE
        text.contains("学习工具") -> FlatIconKind.STUDY_TOOL
        text.contains("学习") -> FlatIconKind.COURSE
        text.contains("工具") -> FlatIconKind.TOOL
        text.contains("红包") || text.contains("礼金") || text.contains("礼物") -> FlatIconKind.GIFT
        text.contains("人情") || text.contains("社交") || text.contains("聚会") || text.contains("会费") -> FlatIconKind.SOCIAL
        text.contains("药") || text.contains("医疗") || text.contains("医院") || text.contains("健康") -> FlatIconKind.HEALTH
        text.contains("保险") -> FlatIconKind.SHIELD
        text.contains("捐") || text.contains("公益") -> FlatIconKind.DONATION
        text.contains("话费") || text.contains("通信") -> FlatIconKind.DEVICE
        text.contains("宽带") || text.contains("网络") -> FlatIconKind.PLANET
        text.contains("微信") -> FlatIconKind.WECHAT
        text.contains("支付宝") -> FlatIconKind.ALIPAY
        text.contains("银行卡") -> FlatIconKind.BANK_CARD
        text.contains("信用卡") -> FlatIconKind.CREDIT_CARD
        text.contains("美团") -> FlatIconKind.MEITUAN
        text.contains("淘宝") -> FlatIconKind.TAOBAO
        text.contains("拼多多") -> FlatIconKind.PINDUODUO
        text.contains("表格") || text.contains("CSV", ignoreCase = true) || text.contains("XLSX", ignoreCase = true) -> FlatIconKind.TABLE_FILE
        else -> FlatIconKind.OTHER
    }
}


/** A live draft follows its chosen stable key when the category is renamed. */
internal fun currentCategoryName(
    groups: List<ManagedCategoryGroup>,
    l1: L1Category,
    stableKey: String?,
    fallbackName: String
): String = groups.firstOrNull { it.l1 == l1 }?.l2Options
    ?.firstOrNull { it.key == stableKey && it.enabled }?.name ?: fallbackName
