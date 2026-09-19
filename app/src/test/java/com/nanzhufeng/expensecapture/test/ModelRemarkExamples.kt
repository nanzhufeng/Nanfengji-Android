package com.nanzhufeng.expensecapture.test

/** User-approved results, 2026-09-19. Local fixtures only; never sent to a provider. */
data class ModelRemarkExample(val merchant: String, val product: String, val expected: String)

val modelRemarkExamples = listOf(
    ModelRemarkExample("郝面面·现炒浇头面·盖浇饭", "现炒浇头面·盖浇饭", "郝面面·现炒浇头面·盖浇饭"),
    ModelRemarkExample("来伊份零食(蔚蓝广场2R5C店)", "闪购零食共10件", "来伊份零食(蔚蓝广场2R5C店)"),
    ModelRemarkExample("Pockyt Shop", "Apple Gift Card US - Pockyt GiftCard", "Pockyt Shop · Apple Gift Card US"),
    ModelRemarkExample("老阿爸江浙土菜馆(高铁吾悦店)", "外卖订单", "老阿爸江浙土菜馆(高铁吾悦店)"),
    ModelRemarkExample("席恒哥", "转账-转给席恒哥", "转账-转给席恒哥"),
    ModelRemarkExample("好想来品牌零食(苏州相城区金辉优步水岸店)", "零食共15件", "好想来品牌零食(苏州相城区金辉优步水岸店)"),
    ModelRemarkExample("厝采·潮汕食堂(印象水街都心荟店)", "外卖订单 共7件", "厝采·潮汕食堂(印象水街都心荟店)"),
    ModelRemarkExample("云海肴汽锅鸡·云南菜(苏州高铁吾悦店)", "云海肴汽锅鸡·云南菜外卖订单", "云海肴汽锅鸡·云南菜(苏州高铁吾悦店)"),
    ModelRemarkExample("农夫山泉京东自营旗舰店", "农夫山泉 饮用水 12.9L", "农夫山泉 饮用水 12.9L"),
    ModelRemarkExample("星马快送超市", "闪购星马快送超市(相城店) 超市商品共12件", "星马快送超市 · 闪购星马快送超市(相城店)"),
    ModelRemarkExample("海口龙华阿文鋪前糟粕醋店", "AA收款", "海口龙华阿文鋪前糟粕醋店"),
    ModelRemarkExample("闪购蠡口内串·绿豆汤(高铁新城店)", "里香肉串淀粉肠等外卖订单", "闪购蠡口内串·绿豆汤(高铁新城店)")
)
