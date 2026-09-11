package com.nanzhufeng.expensecapture.data.screenshot

import com.nanzhufeng.expensecapture.data.importexport.OcrLineBox
import com.nanzhufeng.expensecapture.data.importexport.OcrPreprocessKind
import com.nanzhufeng.expensecapture.data.importexport.OcrRecognizerKind
import com.nanzhufeng.expensecapture.data.importexport.OcrTextCandidate
import kotlin.math.abs
import kotlin.math.roundToLong

internal data class ScreenshotSettlementResolution(
    val evidence: ScreenshotFieldEvidence<Double>? = null,
    val conflict: Boolean = false,
    val candidateValues: List<String> = emptyList(),
    val candidateEvidence: Map<String, List<String>> = emptyMap()
)

/** 截图结算额证据的唯一所有者；任何不确定单项都不能独立裁决。 */
internal object ScreenshotSettlementEvidenceResolver {
    fun resolve(candidates: List<OcrTextCandidate>): ScreenshotSettlementResolution {
        val scopedCandidates = ScreenshotOrderDetailScope.scope(candidates)
        val normalizedLines = scopedCandidates
            .flatMap(OcrTextCandidate::textVariants)
            .flatMap { it.lineSequence().toList() }
            .map(::normalizeLine)
            .filter(String::isNotBlank)
        val ranked = buildList {
            ScreenshotPaymentSuccessPageEvidenceExtractor.extract(scopedCandidates)
                ?.chargedAmount
                ?.let { charged ->
                    add(
                        RankedSettlementEvidence(
                            amount = charged.value,
                            tier = SettlementEvidenceTier.PRIMARY_CHARGED,
                            dimensions = setOf(
                                SettlementEvidenceDimension.TOTAL_SEMANTIC,
                                SettlementEvidenceDimension.SOURCE_GEOMETRY,
                                SettlementEvidenceDimension.ORDER_STRUCTURE
                            ),
                            snippets = charged.snippets
                        )
                    )
                }
            addAll(primarySignedBillAmounts(scopedCandidates))
            addAll(bankTransactionDebitRows(scopedCandidates))
            addAll(explicitPaidRows(scopedCandidates))
            addAll(adjacentExplicitPaidRows(scopedCandidates))
            addAll(directTotalRows(scopedCandidates, normalizedLines))
            addAll(discountedSettlementRows(normalizedLines))
            addAll(corroboratedTextualTotals(scopedCandidates))
            addAll(corroboratedTotals(scopedCandidates, normalizedLines))
            addAll(genericSettlementRows(scopedCandidates, normalizedLines))
        }
        return resolveRanked(ranked)
    }

    /**
     * Alipay/WeChat bill details place the actually charged amount as a standalone signed
     * amount between the page header and the success state. It outranks order amount and
     * discount rows below it; those rows describe composition rather than the final debit.
     */
    private fun primarySignedBillAmounts(
        candidates: List<OcrTextCandidate>
    ): List<RankedSettlementEvidence> = candidates
        .flatMap(OcrTextCandidate::textVariants)
        .mapNotNull { text ->
            val lines = text.lineSequence().map(::normalizeLine).filter(String::isNotBlank).toList()
            // Navigation glyphs and adjacent tab labels are commonly merged into the title
            // (for example “く账单详情 | 全部账单”). Match the semantic title, not an
            // unrealistically exact OCR line.
            val headerIndex = lines.indexOfFirst(::isPaymentBillDetailHeader)
            val successIndex = lines.indexOfFirst { line -> paymentSuccessLabels.any(line::contains) }
            if (headerIndex < 0 || successIndex <= headerIndex) return@mapNotNull null
            lines.subList(headerIndex + 1, successIndex)
                .firstNotNullOfOrNull { line ->
                    primarySignedPaymentAmountPattern.matchEntire(line.replace(" ", ""))
                        ?.groupValues
                        ?.getOrNull(1)
                        ?.standardDecimal()
                        ?.toDoubleOrNull()
                        ?.let(::abs)
                        ?.takeIf { it > 0.0 }
                        ?.let { amount ->
                            ranked(
                                amount = amount,
                                tier = SettlementEvidenceTier.PRIMARY_CHARGED,
                                dimensions = setOf(
                                    SettlementEvidenceDimension.TOTAL_SEMANTIC,
                                    SettlementEvidenceDimension.ORDER_STRUCTURE
                                ),
                                snippet = line
                            )
                        }
                }
        }
        .distinctBy { evidence -> evidence.amount.toCents() to evidence.snippets }

    /** 明示“实付/支付金额”的值高于同一行的优惠、红包、原价等旁支金额。 */
    private fun explicitPaidRows(candidates: List<OcrTextCandidate>): List<RankedSettlementEvidence> {
        val itemLevelAmounts = candidates
            .filterNot { it.origin.preprocessKind == OcrPreprocessKind.PAYMENT_TOTAL_CROP }
            .flatMap { candidate ->
                val lines = candidate.spatialText.lineSequence().map(::normalizeLine).toList()
                val hasItemizedOrderStructure = lines.any { "商品费用" in it || "商品費用" in it } &&
                    (lines.any { "展开商品" in it } || lines.count(::isBarePaidLabel) >= 2)
                lines.filter { line -> hasItemizedOrderStructure && isSpatialItemPaidRow(line) }
            }
            .mapNotNull { line ->
                explicitPaidPattern.find(line)?.groupValues?.getOrNull(1)
                    ?.standardDecimal()
                    ?.toDoubleOrNull()
                    ?.takeIf { it > 0.0 }
                    ?.toCents()
            }
            .toSet()

        return candidates
            .filterNot { it.origin.preprocessKind == OcrPreprocessKind.PAYMENT_TOTAL_CROP }
            .flatMap(OcrTextCandidate::textVariants)
            .flatMap { it.lineSequence().toList() }
            .map(::normalizeLine)
            .filter(String::isNotBlank)
            .distinct()
            .mapNotNull { line ->
            if (
                itemPaidPattern.containsMatchIn(line) ||
                supplementaryOrderLabels.any(line::contains) ||
                paymentMethodLabels.any(line::contains)
            ) {
                return@mapNotNull null
            }
            explicitPaidPattern.find(line)?.groupValues?.getOrNull(1)
                ?.standardDecimal()
                ?.toDoubleOrNull()
                ?.takeIf { it > 0.0 }
                ?.takeUnless { amount ->
                    isBarePaidLabel(line) && amount.toCents() in itemLevelAmounts
                }
                ?.let { amount ->
                    ranked(
                        amount = amount,
                        tier = SettlementEvidenceTier.EXPLICIT_PAID,
                        dimensions = setOf(SettlementEvidenceDimension.TOTAL_SEMANTIC),
                        snippet = line
                    )
                }
        }
    }

    /** OCR 经常把订单级“实付”和金额拆成相邻两行；仍按显式结算额处理。 */
    private fun adjacentExplicitPaidRows(candidates: List<OcrTextCandidate>): List<RankedSettlementEvidence> =
        candidates
            .filterNot { it.origin.preprocessKind == OcrPreprocessKind.PAYMENT_TOTAL_CROP }
            .flatMap(OcrTextCandidate::textVariants)
            .flatMap { text ->
                val lines = text.lineSequence().map(::normalizeLine).filter(String::isNotBlank).toList()
                lines.zipWithNext().mapNotNull { (label, amountLine) ->
                    val normalizedLabel = label.trim().trim(':', '：', '|', '｜').trim()
                    if (normalizedLabel !in standalonePaidLabels) return@mapNotNull null
                    standaloneCurrencyAmountPattern.matchEntire(amountLine)?.groupValues?.getOrNull(1)
                        ?.standardDecimal()
                        ?.toDoubleOrNull()
                        ?.takeIf { it > 0.0 }
                        ?.let { amount ->
                            ranked(
                                amount = amount,
                                tier = SettlementEvidenceTier.EXPLICIT_PAID,
                                dimensions = setOf(
                                    SettlementEvidenceDimension.TOTAL_SEMANTIC,
                                    SettlementEvidenceDimension.ORDER_STRUCTURE
                                ),
                                snippet = "$label $amountLine"
                            )
                        }
                }
            }
            .distinctBy { it.amount.toCents() to it.snippets }

    /** 银行交易详情的“支出金额”与“交易后余额”必须按字段名区分，不能取页面最大数。 */
    private fun bankTransactionDebitRows(candidates: List<OcrTextCandidate>): List<RankedSettlementEvidence> = candidates
        .flatMap(OcrTextCandidate::textVariants)
        .flatMap { text ->
            val lines = text.lineSequence().map(::normalizeLine).filter(String::isNotBlank).toList()
            if (!lines.hasBankTransactionDetailStructure()) return@flatMap emptyList()
            val index = lines.indexOfFirst { it.contains("支出金额") }
            val amountLines = listOfNotNull(
                lines.getOrNull(index)?.substringAfter("支出金额", "")?.takeIf(String::isNotBlank),
                lines.getOrNull(index + 1)
            )
            val amountText = amountLines.firstOrNull { value -> bankDebitAmountPattern.containsMatchIn(value) }
            val amount = amountText
                ?.let { bankDebitAmountPattern.find(it)?.groupValues?.getOrNull(1) }
                ?.standardDecimal()
                ?.toDoubleOrNull()
                ?.takeIf { it > 0.0 }
                ?: return@flatMap emptyList()
            listOf(
                ranked(
                    amount = amount,
                    tier = SettlementEvidenceTier.EXPLICIT_PAID,
                    dimensions = setOf(
                        SettlementEvidenceDimension.TOTAL_SEMANTIC,
                        SettlementEvidenceDimension.ORDER_STRUCTURE
                    ),
                    snippet = "${lines[index]} $amountText"
                )
            )
        }
        .distinctBy { it.amount.toCents() to it.snippets }

    private fun List<String>.hasBankTransactionDetailStructure(): Boolean =
        listOf("支出金额", "对方账户", "交易时间", "交易后余额").all { label -> any { line -> line.contains(label) } } &&
            any { line -> line.contains("交易渠道") || line.contains("交易类型") }

    private fun directTotalRows(
        candidates: List<OcrTextCandidate>,
        lines: List<String>
    ): List<RankedSettlementEvidence> {
        val allSpatialLines = candidates.flatMap(OcrTextCandidate::lines)
        val spatial = allSpatialLines
            .map { line -> line to normalizeLine(line.text) }
            .filter { (_, text) -> isOrderTotalLabel(text) }
            .flatMap { (labelLine, labelText) ->
                allSpatialLines.mapNotNull { amountLine ->
                    val amountText = normalizeLine(amountLine.text)
                    spatialAmountFrom(amountText)
                        ?.takeIf { labelAndAmountShareVisualRow(labelLine, amountLine) }
                        ?.let { amount ->
                            ranked(
                                amount = amount,
                                tier = SettlementEvidenceTier.DIRECT_TOTAL_ROW,
                                dimensions = setOf(
                                    SettlementEvidenceDimension.TOTAL_SEMANTIC,
                                    SettlementEvidenceDimension.SOURCE_GEOMETRY
                                ),
                                snippet = "$labelText ${normalizeLine(amountLine.text)}"
                            )
                        }
                }
            }
        val textual = lines.flatMap { line ->
            if (!isOrderTotalLabel(line)) {
                emptyList()
            } else {
                (orderTotalAmountPattern.findAll(line) +
                    discountComposedIntegerTotalPattern.findAll(line) +
                    paymentMethodPaidAmountPattern.findAll(line))
                    .distinctBy { match -> match.range }
                    .mapNotNull { match ->
                    match.groupValues.getOrNull(1)
                        ?.standardDecimal()
                        ?.toDoubleOrNull()
                        ?.takeIf { it > 0.0 }
                        ?.let { amount ->
                            ranked(
                                amount = amount,
                                tier = SettlementEvidenceTier.TEXTUAL_TOTAL,
                                dimensions = setOf(SettlementEvidenceDimension.TOTAL_SEMANTIC),
                                snippet = line
                            )
                        }
                }.toList()
            }
        }
        return spatial + textual
    }

    /**
     * 同一总额从不同原始 OCR 输入中重复出现时，可信度高于只出现一次的支付方式或附加项金额。
     * 候选索引代表独立图像输入；同一候选的 text/spatialText 重复不会被重复计票。
     */
    private fun corroboratedTextualTotals(
        candidates: List<OcrTextCandidate>
    ): List<RankedSettlementEvidence> {
        val observations = candidates.withIndex()
            .filterNot { (_, candidate) ->
                candidate.origin.preprocessKind == OcrPreprocessKind.PAYMENT_TOTAL_CROP
            }
            .flatMap { (candidateIndex, candidate) ->
                candidate.textVariants().flatMap { text ->
                    text.lineSequence().flatMap { rawLine ->
                        val line = normalizeLine(rawLine)
                        if (!isOrderTotalLabel(line) || supplementaryOrderLabels.any(line::contains)) {
                            emptySequence()
                        } else {
                            decimalAmountPattern.findAll(line).mapNotNull { match ->
                                match.groupValues.getOrNull(1)
                                    ?.standardDecimal()
                                    ?.toDoubleOrNull()
                                    ?.takeIf { it > 0.0 }
                                    ?.let { amount -> TextSettlementObservation(candidateIndex, amount, line) }
                            }
                        }
                    }.toList()
                }
            }
            .distinctBy { observation -> observation.candidateIndex to observation.amount.toCents() }

        return observations.groupBy { it.amount.toCents() }
            .values
            .mapNotNull { group ->
                group.takeIf { supported ->
                    supported.map(TextSettlementObservation::candidateIndex).distinct().size >= 2
                }?.let { supported ->
                    RankedSettlementEvidence(
                        amount = supported.first().amount,
                        tier = SettlementEvidenceTier.CORROBORATED_TOTAL,
                        dimensions = setOf(
                            SettlementEvidenceDimension.TOTAL_SEMANTIC,
                            SettlementEvidenceDimension.OCR_INPUT_CONSENSUS
                        ),
                        snippets = supported.map(TextSettlementObservation::snippet).distinct()
                    )
                }
            }
    }

    private fun discountedSettlementRows(lines: List<String>): List<RankedSettlementEvidence> =
        lines.mapNotNull { line ->
            discountedSettlementPattern.find(line)?.groupValues?.getOrNull(1)
                ?.standardDecimal()
                ?.toDoubleOrNull()
                ?.takeIf { it > 0.0 }
                ?.let { amount ->
                    ranked(
                        amount = amount,
                        tier = SettlementEvidenceTier.DISCOUNTED_SETTLEMENT,
                        dimensions = setOf(
                            SettlementEvidenceDimension.TOTAL_SEMANTIC,
                            SettlementEvidenceDimension.ORDER_STRUCTURE
                        ),
                        snippet = line
                    )
                }
        }

    private fun corroboratedTotals(
        candidates: List<OcrTextCandidate>,
        normalizedLines: List<String>
    ): List<RankedSettlementEvidence> {
        val nonCropLines = candidates
            .filterNot { it.origin.preprocessKind == OcrPreprocessKind.PAYMENT_TOTAL_CROP }
            .flatMap(OcrTextCandidate::textVariants)
            .flatMap { it.lineSequence().toList() }
            .map(::normalizeLine)
        val hasTotalSemantic = nonCropLines.any(::isOrderTotalLabel)
        val hasOrderStructure = normalizedLines.any { "订单信息" in it } &&
            normalizedLines.any { "商品费用" in it }
        if (!hasTotalSemantic || !hasOrderStructure) return emptyList()

        val observations = candidates
            .filter { candidate ->
                candidate.origin.preprocessKind == OcrPreprocessKind.PAYMENT_TOTAL_CROP &&
                    candidate.origin.recognizerKind != OcrRecognizerKind.UNKNOWN
            }
            .flatMap { candidate ->
                candidate.textVariants().flatMap { text ->
                    text.lineSequence().mapNotNull { rawLine ->
                        val line = normalizeLine(rawLine)
                        val isItemPaid = line.contains("实付") && !isOrderTotalLabel(line)
                        if (isItemPaid) {
                            null
                        } else {
                            amountFrom(line)?.let { amount ->
                                SettlementObservation(
                                    amount = amount,
                                    recognizer = candidate.origin.recognizerKind,
                                    snippet = line
                                )
                            }
                        }
                    }.toList()
                }
            }
            .distinctBy { observation ->
                Triple(observation.amount.toCents(), observation.recognizer, observation.snippet)
            }
        return observations
            .groupBy { it.amount.toCents() }
            .values
            .mapNotNull { group ->
                val recognizers = group.map(SettlementObservation::recognizer).distinct()
                group.takeIf { recognizers.size >= 2 }?.let { supported ->
                    RankedSettlementEvidence(
                        amount = supported.first().amount,
                        tier = SettlementEvidenceTier.CORROBORATED_TOTAL,
                        dimensions = setOf(
                            SettlementEvidenceDimension.TOTAL_SEMANTIC,
                            SettlementEvidenceDimension.RECOGNIZER_CONSENSUS,
                            SettlementEvidenceDimension.ORDER_STRUCTURE,
                            SettlementEvidenceDimension.ITEM_EXCLUSION
                        ),
                        snippets = supported.map(SettlementObservation::snippet).distinct()
                    )
                }
            }
    }

    private fun genericSettlementRows(
        candidates: List<OcrTextCandidate>,
        lines: List<String>
    ): List<RankedSettlementEvidence> {
        val spatialLines = candidates
            .flatMap(OcrTextCandidate::lines)
            .map { line -> line to normalizeLine(line.text) }
            .filter { (_, text) -> text.isNotBlank() }
        val labels = spatialLines.filter { (_, text) ->
            settlementLabels.any(text::contains) && !itemPaidPattern.containsMatchIn(text)
        }
        val amounts = spatialLines.mapNotNull { (line, _) ->
            val text = normalizeLine(line.text)
            spatialAmountFrom(text)
                ?.let { amount -> SpatialSettlementAmount(line, amount) }
        }
        val spatial = labels.flatMap { (labelLine, labelText) ->
            amounts.filter { amount -> labelAndAmountShareVisualRow(labelLine, amount.line) }
                .map { amount ->
                    ranked(
                        amount = amount.value,
                        tier = SettlementEvidenceTier.GENERIC_SETTLEMENT,
                        dimensions = setOf(SettlementEvidenceDimension.SOURCE_GEOMETRY),
                        snippet = "$labelText ${normalizeLine(amount.line.text)}"
                    )
                }
        }
        val textual = lines.flatMap { line ->
            if (itemPaidPattern.containsMatchIn(line)) {
                emptyList()
            } else {
                settlementPattern.findAll(line).mapNotNull { match ->
                    match.groupValues.getOrNull(1)
                        ?.standardDecimal()
                        ?.toDoubleOrNull()
                        ?.takeIf { it > 0.0 }
                        ?.let { amount ->
                            ranked(
                                amount = amount,
                                tier = SettlementEvidenceTier.GENERIC_SETTLEMENT,
                                dimensions = setOf(SettlementEvidenceDimension.TOTAL_SEMANTIC),
                                snippet = line
                            )
                        }
                }.toList()
            }
        }
        return spatial + textual
    }

    private fun resolveRanked(values: List<RankedSettlementEvidence>): ScreenshotSettlementResolution {
        if (values.isEmpty()) return ScreenshotSettlementResolution()
        val highestRank = values.maxOf { it.tier.rank }
        val highest = values.filter { it.tier.rank == highestRank }
        val grouped = highest.groupBy { it.amount.toCents() }
        val winner = when {
            grouped.isEmpty() -> return ScreenshotSettlementResolution()
            grouped.size == 1 -> grouped.values.single()
            else -> dominantFullPrecisionGroup(grouped)
                ?: return ScreenshotSettlementResolution(
                    conflict = true,
                    candidateValues = grouped.values.map { it.first().amount.toString() }.distinct(),
                    candidateEvidence = grouped.values.associate { matches ->
                        matches.first().amount.toString() to matches.flatMap(RankedSettlementEvidence::snippets).distinct()
                    }
                )
        }
        return ScreenshotSettlementResolution(
            evidence = ScreenshotFieldEvidence(
                value = winner.first().amount,
                snippets = winner.flatMap(RankedSettlementEvidence::snippets).distinct(),
                confidence = 9
            ),
            candidateValues = listOf(winner.first().amount.toString()),
            candidateEvidence = mapOf(
                winner.first().amount.toString() to winner.flatMap(RankedSettlementEvidence::snippets).distinct()
            )
        )
    }

    private fun dominantFullPrecisionGroup(
        grouped: Map<Long, List<RankedSettlementEvidence>>
    ): List<RankedSettlementEvidence>? {
        val winner = grouped.maxByOrNull { (_, matches) -> matches.size } ?: return null
        if (winner.value.size < 2 || grouped.values.count { it.size == winner.value.size } > 1) return null
        val conflictsAreTruncatedWinner = grouped.keys
            .filterNot { it == winner.key }
            .all { candidateCents ->
                candidateCents % 10L == 0L && candidateCents / 10L == winner.key / 10L
            }
        return winner.value.takeIf { conflictsAreTruncatedWinner }
    }

    private fun ranked(
        amount: Double,
        tier: SettlementEvidenceTier,
        dimensions: Set<SettlementEvidenceDimension>,
        snippet: String
    ) = RankedSettlementEvidence(amount, tier, dimensions, listOf(snippet))

    private fun amountFrom(value: String): Double? = (currencyDecimalPattern.find(value) ?: decimalAmountPattern.find(value))
        ?.groupValues
        ?.getOrNull(1)
        ?.standardDecimal()
        ?.toDoubleOrNull()
        ?.takeIf { it > 0.0 }

    /**
     * 空间 OCR 行若同时含多个金额，必须由该行自己的结算语义指出最终值；禁止借用
     * 另一识别器的标签后默认取第一个数字。只有单一金额行才允许按几何关系配对。
     */
    private fun spatialAmountFrom(value: String): Double? {
        amountAfterOrderTotalLabel(value)?.let { return it }
        val amounts = decimalAmountPattern.findAll(value)
            .mapNotNull { match ->
                match.groupValues.getOrNull(1)
                    ?.standardDecimal()
                    ?.toDoubleOrNull()
                    ?.takeIf { it > 0.0 }
            }
            .distinct()
            .toList()
        return amounts.singleOrNull()
    }

    private fun amountAfterOrderTotalLabel(value: String): Double? =
        (orderTotalAmountPattern.find(value)
            ?: discountComposedIntegerTotalPattern.find(value)
            ?: paymentMethodPaidAmountPattern.find(value))
        ?.groupValues
        ?.getOrNull(1)
        ?.standardDecimal()
        ?.toDoubleOrNull()
        ?.takeIf { it > 0.0 }

    private fun labelAndAmountShareVisualRow(label: OcrLineBox, amount: OcrLineBox): Boolean {
        if (label === amount) return true
        val maxVerticalDistance = maxOf(label.height, amount.height) * 2
        val sameVisualSlot = abs(label.left - amount.left) <= maxOf(label.height, amount.height) &&
            abs(label.right - amount.right) <= maxOf(label.height, amount.height) &&
            abs(label.centerY - amount.centerY) <= maxVerticalDistance
        return sameVisualSlot || (
            label.right <= amount.left && abs(label.centerY - amount.centerY) <= maxVerticalDistance
            )
    }

    private fun normalizeLine(value: String): String = value
        .replace('貳', '贰')
        .replace('計', '计')
        .trim()

    private fun isOrderTotalLabel(value: String): Boolean =
        orderTotalLabels.any(value::contains) || paymentMethodPaidPattern.containsMatchIn(value)

    /**
     * 商品详情把“商品名称 | 实付¥x”排在同一视觉行。OCR 的纯文本版本又会把
     * 右侧价格拆成独立“实付¥x”行；若不保留空间角色，它就会错误压过底部订单总额。
     */
    private fun isSpatialItemPaidRow(value: String): Boolean {
        if (!isBarePaidLabel(value)) return false
        val prefix = value.substringBeforeLast("实付").trim(' ', '|', '｜', ':', '：')
        return prefix.length >= 2 &&
            prefix.any(Char::isLetterOrDigit) &&
            itemTotalCompositionLabels.none(prefix::contains)
    }

    private fun isBarePaidLabel(value: String): Boolean =
        value.contains("实付") && orderLevelPaidLabels.none(value::contains)

    private fun isPaymentBillDetailHeader(value: String): Boolean {
        val compact = value.replace(" ", "").trim('|', '｜', '<', '＜', 'く', '‹')
        return paymentBillDetailHeaders.any(compact::contains) ||
            listOf("账单详", "支付详", "付款详").any(compact::contains)
    }

    private fun String.standardDecimal(): String {
        val compact = replace('．', '.').trim()
        return when {
            compact.contains('.') -> compact.replace(",", "").replace("，", "")
            Regex("^\\d+[,，]\\d{1,2}$").matches(compact) ->
                compact.replace(',', '.').replace('，', '.')
            else -> compact.replace(",", "").replace("，", "")
        }
    }

    private fun Double.toCents(): Long = (this * 100.0).roundToLong()

    private enum class SettlementEvidenceTier(val rank: Int) {
        GENERIC_SETTLEMENT(10),
        TEXTUAL_TOTAL(15),
        CORROBORATED_TOTAL(20),
        DISCOUNTED_SETTLEMENT(25),
        DIRECT_TOTAL_ROW(30),
        EXPLICIT_PAID(40),
        PRIMARY_CHARGED(45)
    }

    private enum class SettlementEvidenceDimension {
        TOTAL_SEMANTIC,
        SOURCE_GEOMETRY,
        OCR_INPUT_CONSENSUS,
        RECOGNIZER_CONSENSUS,
        ORDER_STRUCTURE,
        ITEM_EXCLUSION
    }

    private data class RankedSettlementEvidence(
        val amount: Double,
        val tier: SettlementEvidenceTier,
        val dimensions: Set<SettlementEvidenceDimension>,
        val snippets: List<String>
    )

    private data class SettlementObservation(
        val amount: Double,
        val recognizer: OcrRecognizerKind,
        val snippet: String
    )

    private data class TextSettlementObservation(
        val candidateIndex: Int,
        val amount: Double,
        val snippet: String
    )

    private data class SpatialSettlementAmount(val line: OcrLineBox, val value: Double)

    private val decimalAmountPattern = Regex("[¥￥y]?\\s*(\\d+(?:[.．，,]\\d{1,2}))")
    private val currencyDecimalPattern = Regex("[¥￥]\\s*(\\d+(?:[.．，,]\\d{1,2}))")
    private val currencyAmountPattern = Regex("[¥￥y]\\s*(\\d+(?:[.．，,]\\d{1,2})?)")
    private val standaloneCurrencyAmountPattern = Regex("^[¥￥Yy]\\s*(\\d+(?:[.．，,]\\d{1,2})?)\\s*(?:元)?$")
    private val discountedSettlementPattern =
        Regex("已优惠\\s*\\d+(?:[.．]\\d{1,2})?\\s*元\\s*[|｜]?\\s*[¥￥]\\s*(\\d+(?:[.．]\\d{1,2})?)")
    private val explicitPaidPattern = Regex(
        "(?:实际支付|实际付款|实付款|实付总计|实付金额|支付金额|付款金额|交易金额|支出金额|实付)\\s*[|｜:：]?\\s*[¥￥y]?\\s*(\\d+(?:[.．，,]\\d{1,2})?)"
    )
    private val orderTotalAmountPattern = Regex(
        "(?:实际支付|实际付款|实付款|实付总计|实付金额|订单总额|订单合计|总计|合计|台计|合計|台計|" +
            "支付金额|付款金额|交易金额)\\s*[|｜:：]?\\s*[¥￥y]?\\s*(\\d+[.．，,]\\d{1,2})"
    )
    private val discountComposedIntegerTotalPattern = Regex(
        "(?:共减|优惠).{0,24}?(?:订单合计|总计|合计|台计|合計|台計)\\s*[|｜:：]?\\s*[¥￥y]?\\s*(\\d+)"
    )
    private val paymentMethodPaidAmountPattern = Regex(
        "(?:支付方式|付款方式).{0,32}?实付\\s*[|｜:：]?\\s*[¥￥y]?\\s*(\\d+[.．，,]\\d{1,2})"
    )
    private val settlementPattern = Regex(
        "(?:实际支付|实际付款|实付款|合计|台计|合計|台計|支付金额|付款金额|交易金额|支出金额)\\s*[|｜:：]?\\s*[¥￥y]?\\s*(\\d+(?:[.．，,]\\d{1,2}))"
    )
    private val itemPaidPattern =
        Regex("(?:商品|规格|数量).{0,48}实付\\s*[¥￥y]?\\s*\\d+(?:[.．]\\d{1,2})")
    private val settlementLabels = ScreenshotTransactionRoleClassifier.settlementLabels
    private val orderTotalLabels = listOf(
        "实际支付", "实际付款", "实付款", "实付总计", "实付金额", "订单总额", "订单合计", "总计", "合计",
        "支付金额", "付款金额", "交易金额"
    )
    private val orderLevelPaidLabels = listOf(
        "实际支付", "实际付款", "实付款", "实付总计", "实付金额", "支付金额", "付款金额", "交易金额"
    )
    private val itemTotalCompositionLabels = listOf("优惠", "合计", "总计", "订单", "应付", "支付方式", "付款方式")
    private val paymentMethodPaidPattern = Regex("(?:支付方式|付款方式).{0,32}实付")
    private val paymentMethodLabels = ScreenshotTransactionRoleClassifier.paymentMethodLabels
    private val paymentBillDetailHeaders = setOf("账单详情", "支付详情", "付款详情")
    private val paymentSuccessLabels = listOf("交易成功", "支付成功", "付款成功")
    private val primarySignedPaymentAmountPattern = Regex(
        """^[-−–—][¥￥]?((?:\d{1,3}(?:[,，]\d{3})+|\d+)(?:[.．]\d{1,2}))$"""
    )
    private val bankDebitAmountPattern =
        Regex("""(?<!\d)(\d{1,3}(?:[,，]\d{3})*(?:[.．]\d{1,2})|\d+(?:[.．]\d{1,2}))(?!\d)""")
    private val supplementaryOrderLabels = listOf("随单购买", "神券包", "附加购", "加购")
    private val standalonePaidLabels = setOf(
        "实际支付", "实际付款", "实付", "实付款", "实付金额", "支付金额", "付款金额", "交易金额"
    )
}
