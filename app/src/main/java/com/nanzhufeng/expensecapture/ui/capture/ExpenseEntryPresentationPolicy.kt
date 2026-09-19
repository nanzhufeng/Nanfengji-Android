package com.nanzhufeng.expensecapture.ui.capture

import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.EventType
import androidx.compose.ui.graphics.Color
import com.nanzhufeng.expensecapture.ui.common.SuishoujiColors

/**
 * 记一笔的纯展示规则：不参与账本存储，不改变币种代码或分类语义。
 */
internal fun regionDisplayName(region: Region): String = when (region) {
    Region.CN -> "人民币"
    Region.US -> "美元"
    Region.HK -> "港币"
}

/** 二级分类始终使用三个固定坑位；文字保持单行，卡片不能因字体或尾行数量漂移。 */
internal fun categoryGridColumnsFor(@Suppress("UNUSED_PARAMETER") fontScale: Float): Int = 3

/** Shared transaction-property colors for ledger icons and the entry editor. */
internal fun EventType.entryAccentColor(): Color = when (this) {
    EventType.INCOME -> SuishoujiColors.MossGreen
    EventType.TRANSFER, EventType.REPAYMENT -> SuishoujiColors.MistBlue
    EventType.REFUND -> SuishoujiColors.Sage
    else -> SuishoujiColors.WarmOrange
}
