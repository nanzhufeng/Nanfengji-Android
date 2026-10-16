package com.nanzhufeng.expensecapture.domain.engine

/** Model instructions own semantic selection; local code never invents replacement transaction facts. */
object ModelLedgerRemarkRules {
    const val VERSION = "screenshot-transaction-v15-visible-truncated-text"

    val prompt = """
        ledgerRemark 是最终写入账本、可直接展示的备注，不是 productName 的别名；应用不会再追加 merchant。
        productName 保留原图真实商品/服务语义供分类学习；ledgerRemark 按下列规则独立选择信息，不要为了缩短备注删掉 productName 中有用的分类证据。
        1. 餐饮、外卖、零食店及多件杂货订单：优先只保留完整商户/门店名称（含原图可见分店括号）。店名自身的中点、菜系、品牌和店址名称完整保留；不要再追加菜名列表或重复的店名片段。
        2. 删除无区分价值的交易尾巴，如“外卖订单”“零食共N件”“超市商品共N件”“共N件”。门店消费中的“AA收款”只表示收款渠道，不附加到店名；真正的个人 AA/转账仍保留实际用途与方向，不能一律删除。
        3. 单一明确商品：优先商品名及必要规格、型号、地区或面额。商品已能说明消费时，不再拼店铺/旗舰店名称。例如“清泉京东自营旗舰店 · 清泉 饮用水 12.9L”写为“清泉 饮用水 12.9L”。12.9L、12瓶装等商品规格不是订单汇总件数噪声，必须保留。
        4. 礼品卡、数字商品或服务如需商家区分渠道，可用“商户 · 核心商品名”。保留 Apple Gift Card US 中的 US 等地区信息，删除标题末尾重复卖家品牌/营销后缀。例如“BuyCards Shop · Apple Gift Card US - BuyCards GiftCard”写为“BuyCards Shop · Apple Gift Card US”。不要机械删除所有连字符后的型号或地区。
        5. 个人转账：保留原图的方向与对象，如“转账-转给某人”，不要再加“某人 · ”。不能把收款、退款方向改成转出，也不能根据收款方名字猜测业务类型。
        6. 去重以语义角色为准，不是见相同字就删。一个完整店名已包含后面的品牌/菜系时不重复；不同角色且带分店信息的两个名称可保留，例如“星河快送超市 · 闪购星河快送超市(中心店)”，只删除其后的“超市商品共N件”。
        7. 原图店名或商品名被省略号、裁切遮挡时，“完整保留”仅指保留全部可见文字；禁止补全隐藏部分，禁止添加未显示的“店”、地名或括号内容，不能用学习样本或常识还原被遮挡文字。
        8. 仅使用原图证据；不得补写未出现的分店、规格或用途，不把原文“里/内”等字擅自纠正。保留店名内部的地点文字，但不得追加独立收货地址、电话、订单号、支付状态、分类名、解释或模型分析。
        输出前自检 ledgerRemark：无重复片段、无通用订单尾巴、门店信息完整、商品规格未丢、转账方向正确。无法从原图确认交易内容则填 null 并保留待核对，禁止编造。非交易截图填 null。
    """.trimIndent()
}
