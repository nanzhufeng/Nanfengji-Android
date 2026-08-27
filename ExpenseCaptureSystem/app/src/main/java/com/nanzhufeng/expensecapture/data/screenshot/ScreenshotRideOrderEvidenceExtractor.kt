package com.nanzhufeng.expensecapture.data.screenshot

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.abs

/**
 * 行程订单的唯一字段适配器。
 *
 * 地图、广告、任务和路线信息可以出现在同一屏；只有行程完成结构中的承运服务、
 * 实付金额和上下车时间可以成为账本字段。
 */
internal object ScreenshotRideOrderEvidenceExtractor {
    fun extract(rawText: String, capturedAt: Long): ScreenshotEvidenceContribution? {
        val normalized = rawText.normalizeRideText()
        val assessment = assess(normalized) ?: return null
        val carrier = resolveCarrier(normalized)
        val timestamp = rideCompletionTimestamp(normalized, capturedAt)
        val source = ScreenshotContributionSource.RIDE_ORDER
        return ScreenshotEvidenceContribution(
            fields = listOf(
                ScreenshotFieldContribution.Merchant(carrier, source, 0, listOf(carrier)),
                ScreenshotFieldContribution.SettlementAmount(
                    assessment.amount.value,
                    source,
                    0,
                    listOf(assessment.amount.snippet)
                ),
                ScreenshotFieldContribution.Platform(
                    ScreenshotPlatform.GAODE,
                    source,
                    0,
                    assessment.platformSnippets
                ),
                ScreenshotFieldContribution.Timestamp(
                    timestamp.epochMillis,
                    timestamp.source,
                    source,
                    0,
                    listOfNotNull(findRideTime(normalized, dropoffPatterns)?.snippet)
                ),
                ScreenshotFieldContribution.ProductHint(
                    "打车行程",
                    source,
                    0,
                    listOfNotNull(rideOrderTypeLabels.firstOrNull(normalized::contains))
                )
            )
        )
    }

    fun isGaodeRidePage(rawText: String): Boolean = assess(rawText.normalizeRideText()) != null

    /**
     * 这里只形成平台候选，不形成订单结论。
     * 品牌、单个动作、状态或路线文字都不能独自决定平台。
     */
    fun hasCorroboratedGaodePlatform(rawText: String): Boolean {
        val normalized = rawText.normalizeRideText()
        if (hasConflictingPageIdentity(normalized)) return false
        val directBrand = gaodeBrandLabels.any(normalized::contains)
        val actionCount = gaodeActionLabels.count(normalized::contains)
        val hasOrderType = rideOrderTypeLabels.any(normalized::contains)
        val hasRoute = routeSummaryPattern.containsMatchIn(normalized)
        val hasDriverOrVehicle = driverOrVehiclePattern.containsMatchIn(normalized)
        val hasTimeline = findRideTime(normalized, pickupPatterns) != null ||
            findRideTime(normalized, dropoffPatterns) != null
        val hasRideDetail = rideDetailLabels.any(normalized::contains)
        val independentRideGroups = listOf(
            hasOrderType,
            hasRoute,
            hasDriverOrVehicle,
            hasTimeline,
            hasRideDetail,
            actionCount >= 2
        ).count { it }
        return when {
            directBrand -> independentRideGroups >= 1
            actionCount >= 3 -> true
            hasOrderType -> independentRideGroups >= 3
            actionCount >= 2 -> hasRoute || hasDriverOrVehicle || hasTimeline
            else -> false
        }
    }

    fun platformEvidenceSnippets(rawText: String): List<String> {
        val normalized = rawText.normalizeRideText()
        return normalized.lineSequence()
            .map(String::trim)
            .filter(String::isNotBlank)
            .filter { line ->
                gaodeBrandLabels.any(line::contains) ||
                    gaodeActionLabels.any(line::contains) ||
                    rideOrderTypeLabels.any(line::contains) ||
                    routeSummaryPattern.containsMatchIn(line) ||
                    driverOrVehiclePattern.containsMatchIn(line) ||
                    pickupPatterns.any { it.containsMatchIn(line) } ||
                    dropoffPatterns.any { it.containsMatchIn(line) }
            }
            .distinct()
            .toList()
    }

    fun journeySignature(rawText: String): String? {
        if (!isGaodeRidePage(rawText)) return null
        val normalized = rawText.normalizeRideText()
        val start = findRideTime(normalized, pickupPatterns)?.signature
        val end = findRideTime(normalized, dropoffPatterns)?.signature
        if (start == null || end == null) return null
        return "$start-$end"
    }

    private fun assess(normalized: String): RideAssessment? {
        if (!hasCorroboratedGaodePlatform(normalized)) return null
        val statusSnippets = completionLabels.filter(normalized::contains)
        if (statusSnippets.isEmpty()) return null
        val amount = resolvePaidAmount(normalized) ?: return null
        val platformSnippets = platformEvidenceSnippets(normalized)
        if (platformSnippets.size < 2) return null
        return RideAssessment(amount, platformSnippets)
    }

    private fun rideCompletionTimestamp(
        rawText: String,
        capturedAt: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): ScreenshotTransactionTimestamp {
        val match = findRideTime(rawText, dropoffPatterns)
            ?: return ScreenshotTransactionTimestamp(capturedAt, ScreenshotTransactionTimeSource.CAPTURED_AT)
        val capturedDate = LocalDateTime.ofInstant(Instant.ofEpochMilli(capturedAt), zoneId).toLocalDate()
        val nearest = listOf(capturedDate.minusDays(1), capturedDate, capturedDate.plusDays(1))
            .mapNotNull { date -> date.atTimeOrNull(match.hour, match.minute) }
            .minByOrNull { value ->
                abs(value.atZone(zoneId).toInstant().toEpochMilli() - capturedAt)
            }
            ?: return ScreenshotTransactionTimestamp(capturedAt, ScreenshotTransactionTimeSource.CAPTURED_AT)
        return ScreenshotTransactionTimestamp(
            nearest.atZone(zoneId).toInstant().toEpochMilli(),
            ScreenshotTransactionTimeSource.ORDER_TIME
        )
    }

    private fun LocalDate.atTimeOrNull(hour: Int, minute: Int): LocalDateTime? =
        runCatching { atTime(hour, minute) }.getOrNull()

    private fun String.normalizeRideText(): String = replace('．', '.')
        .replace('｜', '|')
        .replace(Regex("[ \\t]+"), " ")

    private fun resolvePaidAmount(rawText: String): AmountEvidence? {
        val lines = rawText.lineSequence().map(String::trim).filter(String::isNotBlank).toList()
        val carrierLineIndexes = lines.mapIndexedNotNull { index, line ->
            index.takeIf {
                line.contains('|') &&
                    (driverOrVehiclePattern.containsMatchIn(line) || rideClassLabels.any(line::contains))
            }
        }
        val candidates = buildList {
            lines.forEachIndexed { index, line ->
                explicitSettlementPatterns.forEach { pattern ->
                    pattern.find(line)?.toAmountEvidence(line, index, 100)?.let(::add)
                }
                primaryAmountWithAdjustmentPattern.find(line)
                    ?.toAmountEvidence(line, index, 90)
                    ?.let(::add)
                if (
                    carrierLineIndexes.any { carrierIndex -> index - carrierIndex in 1..2 } &&
                    promotionLabels.none(line::contains)
                ) {
                    leadingRideAmountPattern.find(line)
                        ?.toAmountEvidence(line, index, 85)
                        ?.let(::add)
                }
                if (promotionLabels.none(line::contains)) {
                    standaloneCurrencyPattern.matchEntire(line)
                        ?.toAmountEvidence(line, index, 70)
                        ?.let(::add)
                    standaloneYuanPattern.matchEntire(line)
                        ?.toAmountEvidence(line, index, 60)
                        ?.let(::add)
                }
            }
        }
        val bestPriority = candidates.maxOfOrNull(AmountEvidence::priority) ?: return null
        val winners = candidates.filter { it.priority == bestPriority }
            .distinctBy { kotlin.math.round(it.value * 100).toLong() }
        return winners.singleOrNull()
    }

    private fun MatchResult.toAmountEvidence(
        line: String,
        lineIndex: Int,
        priority: Int
    ): AmountEvidence? {
        val value = groupValues.getOrNull(1)
            ?.replace('．', '.')
            ?.toDoubleOrNull()
            ?.takeIf { it > 0.0 }
            ?: return null
        return AmountEvidence(value, line, lineIndex, priority)
    }

    private fun resolveCarrier(rawText: String): String {
        val lines = rawText.lineSequence().map(String::trim).filter(String::isNotBlank).toList()
        lines.forEach { line ->
            explicitCarrierPattern.find(line)?.groupValues?.getOrNull(1)
                ?.sanitizeCarrier()
                ?.let { return it }
        }
        lines.filter { line ->
            line.contains('|') &&
                (driverOrVehiclePattern.containsMatchIn(line) || rideClassLabels.any(line::contains))
        }.forEach { line ->
            line.substringBefore('|').sanitizeCarrier()?.let { return it }
        }
        lines.filter(driverOrVehiclePattern::containsMatchIn).forEach { line ->
            driverCarrierPattern.find(line)?.groupValues?.getOrNull(1)
                ?.sanitizeCarrier()
                ?.let { return it }
        }
        lines.filter { line ->
            rideClassLabels.any(line::contains) &&
                completionLabels.none(line::contains) &&
                gaodeActionLabels.none(line::contains) &&
                !line.containsAmount()
        }.forEach { line ->
            line.sanitizeCarrier()?.let { return it }
        }
        return "高德打车"
    }

    private fun String.sanitizeCarrier(): String? {
        val value = substringBefore('|')
            .replace(explicitCarrierLabelPattern, "")
            .replace(driverSuffixPattern, "")
            .replace(Regex("""\d+$"""), "")
            .trim(' ', '-', '—', '|', '·', '•', ':', '：')
        return value.takeIf { candidate ->
            candidate.length in 2..36 &&
                candidate !in invalidCarrierValues &&
                !candidate.containsAmount() &&
                completionLabels.none(candidate::contains) &&
                gaodeActionLabels.none(candidate::contains)
        }
    }

    private fun String.containsAmount(): Boolean =
        Regex("""[¥￥]\s*\d|\d+(?:[.]\d{1,2})?\s*元""").containsMatchIn(this)

    private fun findRideTime(rawText: String, patterns: List<Regex>): RideTimeEvidence? =
        patterns.firstNotNullOfOrNull { pattern ->
            pattern.find(rawText)?.let { match ->
                val hour = match.groupValues.getOrNull(1)?.toIntOrNull() ?: return@let null
                val minute = match.groupValues.getOrNull(2)?.toIntOrNull() ?: return@let null
                if (hour !in 0..23 || minute !in 0..59) return@let null
                RideTimeEvidence(hour, minute, match.value)
            }
        }

    private fun hasConflictingPageIdentity(rawText: String): Boolean =
        gaodeBrandLabels.none(rawText::contains) &&
            conflictingPageLabels.any(rawText::contains)

    private data class RideAssessment(
        val amount: AmountEvidence,
        val platformSnippets: List<String>
    )

    private data class AmountEvidence(
        val value: Double,
        val snippet: String,
        val lineIndex: Int,
        val priority: Int
    )

    private data class RideTimeEvidence(
        val hour: Int,
        val minute: Int,
        val snippet: String
    ) {
        val signature: String = "%02d:%02d".format(hour, minute)
    }

    private val gaodeBrandLabels = listOf("高德打车", "高德打车订单", "高德打车行程")
    private val gaodeActionLabels = listOf(
        "费用说明", "费用明细", "呼叫返程", "再来一单", "再叫一辆", "再次叫车", "重新叫车"
    )
    private val rideOrderTypeLabels = listOf(
        "实时单", "预约单", "特价单", "一口价", "接机单", "送机单", "拼车单"
    )
    private val rideDetailLabels = listOf("行程详情", "行程信息", "行程路线", "起点", "终点")
    private val completionLabels = listOf(
        "支付成功", "支付完成", "已支付", "行程已完成", "订单已完成", "行程已结束", "行程结束"
    )
    private val conflictingPageLabels = listOf("滴滴出行", "滴滴打车", "美团打车", "哈啰打车")
    private val promotionLabels = listOf(
        "最高", "立减", "领券", "优惠券", "奖励", "任务", "充值", "套餐", "红包"
    )
    private val rideClassLabels = listOf(
        "经济型", "舒适型", "特惠快车", "特快车", "快车", "专车", "出租车",
        "网约车", "优享", "豪华车", "商务车"
    )
    private val invalidCarrierValues = setOf(
        "高德打车", "支付成功", "支付完成", "行程已完成", "订单已完成", "实时单", "预约单"
    )
    private val routeSummaryPattern = Regex(
        """(?:全程|行程)\s*\d+(?:[.]\d+)?\s*(?:公里|千米)(?:[，,、 ]*\d+\s*分钟)?"""
    )
    private val driverOrVehiclePattern = Regex(
        """(?:[\u4e00-\u9fff]{1,2}师傅|车牌|[京津沪渝冀豫云辽黑湘皖鲁新苏浙赣鄂桂甘晋蒙陕吉闽贵粤青藏川宁琼][A-Z][A-Z0-9]{4,6})"""
    )
    private val explicitSettlementPatterns = listOf(
        Regex(
            """(?:实付(?:金额)?|实际支付|支付金额|本次支付|订单金额|车费合计|费用合计|合计|总计)\s*[:：]?\s*[¥￥]?\s*(\d+(?:[.]\d{1,2})?)\s*元?"""
        )
    )
    private val primaryAmountWithAdjustmentPattern = Regex(
        """^[^\d¥￥]{0,4}[¥￥]?\s*(\d+(?:[.]\d{1,2})?)\s*元\s*(?:已?优惠|动态调价|一口价|含|里程费|时长费|高速费|附加费)"""
    )
    private val leadingRideAmountPattern = Regex(
        """^[^\d¥￥]{0,4}[¥￥]?\s*(\d+(?:[.]\d{1,2})?)\s*元"""
    )
    private val standaloneCurrencyPattern = Regex(
        """^[¥￥]\s*(\d+(?:[.]\d{1,2})?)\s*(?:元)?(?:\s*展开)?$"""
    )
    private val standaloneYuanPattern = Regex(
        """^(\d+(?:[.]\d{1,2})?)\s*元(?:\s*展开)?$"""
    )
    private val explicitCarrierPattern = Regex(
        """^(?:服务商|承运商|出行服务商|叫车服务商)\s*[:：]\s*(.{2,48})$"""
    )
    private val explicitCarrierLabelPattern = Regex(
        """^(?:服务商|承运商|出行服务商|叫车服务商)\s*[:：]\s*"""
    )
    private val driverCarrierPattern = Regex(
        """^(.{2,40}?)(?:\d{0,2})[\u4e00-\u9fff]{1,2}师傅"""
    )
    private val driverSuffixPattern = Regex(
        """(?:\d{0,2})[\u4e00-\u9fff]{1,2}师傅.*$"""
    )
    private val pickupPatterns = listOf(
        Regex("""(\d{1,2}):(\d{2})\s*(?:上车|出发)"""),
        Regex("""(?:上车|出发)(?:时间)?\s*[:：]?\s*(\d{1,2}):(\d{2})""")
    )
    private val dropoffPatterns = listOf(
        Regex("""(\d{1,2}):(\d{2})\s*(?:下车|到达|结束)"""),
        Regex("""(?:下车|到达|结束)(?:时间)?\s*[:：]?\s*(\d{1,2}):(\d{2})""")
    )
}
