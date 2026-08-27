package com.nanzhufeng.expensecapture.data.screenshot

import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType

internal enum class ScreenshotContributionSource {
    ORDER_PAGE,
    RIDE_ORDER,
    COMPACT_ORDER,
    COMMERCE_ORDER,
    PAYMENT_DETAIL,
    /** 用户配置的模型对整张交易页的结构化理解；只与 OCR 并列参与融合，不能直写账本。 */
    MODEL,
    COMPATIBILITY
}

/** 解析器只能提交字段证据；最终事件与写库动作只能由唯一裁决核心生成。 */
internal sealed interface ScreenshotFieldContribution {
    val source: ScreenshotContributionSource
    val priority: Int
    val snippets: List<String>

    data class Merchant(
        val value: String,
        override val source: ScreenshotContributionSource,
        override val priority: Int,
        override val snippets: List<String>
    ) : ScreenshotFieldContribution

    data class SettlementAmount(
        val value: Double,
        override val source: ScreenshotContributionSource,
        override val priority: Int,
        override val snippets: List<String>
    ) : ScreenshotFieldContribution

    data class Timestamp(
        val value: Long,
        val timeSource: ScreenshotTransactionTimeSource,
        override val source: ScreenshotContributionSource,
        override val priority: Int,
        override val snippets: List<String>
    ) : ScreenshotFieldContribution

    data class Platform(
        val value: ScreenshotPlatform,
        override val source: ScreenshotContributionSource,
        override val priority: Int,
        override val snippets: List<String>
    ) : ScreenshotFieldContribution

    data class SourceTypeValue(
        val value: SourceType,
        override val source: ScreenshotContributionSource,
        override val priority: Int,
        override val snippets: List<String>
    ) : ScreenshotFieldContribution

    data class EventTypeValue(
        val value: EventType,
        override val source: ScreenshotContributionSource,
        override val priority: Int,
        override val snippets: List<String>
    ) : ScreenshotFieldContribution

    data class RegionValue(
        val value: Region,
        override val source: ScreenshotContributionSource,
        override val priority: Int,
        override val snippets: List<String>
    ) : ScreenshotFieldContribution

    data class ProductHint(
        val value: String,
        override val source: ScreenshotContributionSource,
        override val priority: Int,
        override val snippets: List<String>
    ) : ScreenshotFieldContribution
}

internal data class ScreenshotEvidenceContribution(
    val fields: List<ScreenshotFieldContribution>
)
