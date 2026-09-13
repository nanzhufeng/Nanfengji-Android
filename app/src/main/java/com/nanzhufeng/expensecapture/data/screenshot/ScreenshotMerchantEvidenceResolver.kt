package com.nanzhufeng.expensecapture.data.screenshot

import com.nanzhufeng.expensecapture.data.importexport.OcrLineBox
import com.nanzhufeng.expensecapture.data.importexport.OcrPreprocessKind
import com.nanzhufeng.expensecapture.data.importexport.OcrRecognizerKind
import com.nanzhufeng.expensecapture.data.importexport.OcrTextCandidate
import com.nanzhufeng.expensecapture.domain.engine.MerchantNormalizer

/** 截图商户字段的唯一证据裁决入口：先区分页面文字角色，再以复合证据确认未标注商户。 */
internal data class ScreenshotMerchantResolution(
    val evidence: ScreenshotFieldEvidence<String>? = null,
    val conflict: Boolean = false,
    val candidateValues: List<String> = emptyList(),
    val acceptedEvidence: List<String> = emptyList(),
    val rejectedEvidence: List<String> = emptyList()
)

internal object ScreenshotMerchantEvidenceResolver {
    fun resolve(candidates: List<OcrTextCandidate>): ScreenshotMerchantResolution {
        val scopedCandidates = ScreenshotOrderDetailScope.scope(candidates)
        val rejected = mutableListOf<String>()
        val paymentSuccessPage = ScreenshotPaymentSuccessPageEvidenceExtractor.extract(scopedCandidates)
        val observations = buildList {
            addAll(scopedCandidates.flatMapIndexed { candidateIndex, candidate ->
                candidateObservations(candidate, candidateIndex, rejected)
            })
            paymentSuccessPage?.merchant?.let { merchant ->
                add(
                    MerchantObservation(
                        value = merchant.value,
                        snippet = merchant.snippets.joinToString(" | "),
                        candidateIndex = PAYMENT_SUCCESS_PAGE_CANDIDATE,
                        dimensions = setOf(
                            MerchantSupportDimension.ORDER_LOCATION,
                            MerchantSupportDimension.ORDER_SETTLEMENT_CONTEXT,
                            MerchantSupportDimension.ORDER_DETAIL_REGION
                        ),
                        role = MerchantRole.PAYMENT_PAYEE,
                        sourcePriority = 0,
                        region = null
                    )
                )
            }
        }
        val qualified = observations
            .groupBy { MerchantNormalizer.normalize(it.value) }
            .filterKeys(String::isNotBlank)
            .values
            .toList()
            .mergeCompatibleOcrVariants()
            .mapNotNull { group -> group.toQualifiedMerchant() }

        val ranked = qualified.sortedWith(
            compareByDescending<QualifiedMerchant>(QualifiedMerchant::semanticSupportCount)
                .thenByDescending(QualifiedMerchant::ocrVoteCount)
                .thenBy { MerchantNormalizer.normalize(it.value) }
        )
        val winner = ranked.firstOrNull()
        val competing = if (winner == null) {
            emptyList()
        } else {
            ranked.drop(1).filterNot(winner::hasDecisiveConsensusOver)
        }
        if (winner == null || competing.isNotEmpty()) {
            val finalists = if (winner == null) emptyList() else listOf(winner) + competing
            return ScreenshotMerchantResolution(
                conflict = finalists.size > 1,
                candidateValues = finalists.map(QualifiedMerchant::value).distinct(),
                acceptedEvidence = finalists.flatMap(QualifiedMerchant::snippets).distinct(),
                rejectedEvidence = rejected.distinct()
            )
        }

        val discarded = ranked.drop(1)
        rejected += discarded.flatMap(QualifiedMerchant::snippets)
        val merchant = winner
        val correctedMerchant = ScreenshotMerchantOcrCorrection.correct(
            merchant = merchant.value,
            corroboratingText = scopedCandidates.joinToString("\n") { it.textVariants().joinToString("\n") }
        )
        return ScreenshotMerchantResolution(
            evidence = ScreenshotFieldEvidence(
                value = correctedMerchant,
                snippets = merchant.snippets,
                confidence = merchant.confidence
            ),
            candidateValues = listOf(correctedMerchant),
            acceptedEvidence = merchant.snippets,
            rejectedEvidence = rejected.distinct()
        )
    }

    private fun candidateObservations(
        candidate: OcrTextCandidate,
        candidateIndex: Int,
        rejected: MutableList<String>
    ): List<MerchantObservation> {
        val activeOrderRegion = ScreenshotActiveOrderRegionResolver.resolve(candidate.lines)
        val lines = candidate.textVariants()
            .flatMap(String::lines)
            .flatMap { line -> line.split('|', '｜') }
            .map(::normalizeLine)
            .filter(String::isNotBlank)
            .distinct()
        val hasOrderSettlementContext = lines.any { it.contains("订单") } &&
            lines.any { line -> ScreenshotTransactionRoleClassifier.settlementLabels.any(line::contains) }
        val hasRefundSettlementContext = ScreenshotRefundEvidenceExtractor.isRefund(lines.joinToString("\n")) &&
            lines.any { it.contains("实付") || it.contains("合计") || it.contains("退款金额") }
        val hasPaymentSettlementContext =
            lines.any { line -> paymentBillDetailHeaders.any(line::contains) } &&
                lines.any { line -> paymentSuccessLabels.any(line::contains) } &&
                lines.any { line -> line.isPrimarySignedPaymentAmount() }
        val hasBankTransactionDetailContext = lines.hasBankTransactionDetailStructure()
        val firstSettlementTop = candidate.lines
            .filter { line -> line.text.isSettlementAnchor() }
            .minOfOrNull(OcrLineBox::top)
        val sourcePriority = candidate.origin.merchantSourcePriority()
        val observations = buildList {
            activeOrderRegion?.subject
                ?.takeIf { subjectLine -> !subjectLine.text.hasMerchantHeaderDelimiter() }
                ?.takeIf { candidate.lines.none { line -> line.text.isStoreEntryAction() } }
                ?.let { subjectLine ->
                subjectLine.text
                    .trim()
                    .trimEnd('.', '…')
                    .toMerchantValue()
                    ?.let { merchant ->
                        add(
                            MerchantObservation(
                                value = merchant,
                                snippet = subjectLine.text,
                                candidateIndex = candidateIndex,
                                dimensions = supportFor(
                                    merchant,
                                    MerchantSupportDimension.ORDER_LOCATION
                                ) + setOf(
                                    MerchantSupportDimension.ORDER_SETTLEMENT_CONTEXT,
                                    MerchantSupportDimension.ORDER_DETAIL_REGION
                                ),
                                role = MerchantRole.ORDER_DETAIL_HEADER,
                                sourcePriority = sourcePriority,
                                region = subjectLine.toMerchantRegion()
                            )
                        )
                    }
            }
            lines.forEach { line ->
                merchantLabelPattern.find(line)
                    ?.let { match ->
                        val label = match.groupValues.getOrNull(1).orEmpty()
                        val value = match.groupValues.getOrNull(2)?.toMerchantValue() ?: return@let
                        val region = candidate.regionForLine(line)
                        val settlementTopForMerchant = region?.let {
                            candidate.lines.firstSettlementTopInSamePane(it)
                        } ?: firstSettlementTop
                        if (
                            region != null &&
                            settlementTopForMerchant != null &&
                            region.top >= settlementTopForMerchant
                        ) {
                            rejected += line
                            return@let
                        }
                        val dimensions = buildSet {
                            add(MerchantSupportDimension.EXPLICIT_LABEL)
                            if (hasOrderSettlementContext || hasPaymentSettlementContext || hasRefundSettlementContext) {
                                add(MerchantSupportDimension.ORDER_SETTLEMENT_CONTEXT)
                            }
                            if (region != null && candidate.lines.hasOrderDetailAnchorNear(region)) {
                                add(MerchantSupportDimension.ORDER_DETAIL_REGION)
                                add(MerchantSupportDimension.ORDER_LOCATION)
                            }
                        }
                        add(
                            MerchantObservation(
                                value = value,
                                snippet = line,
                                candidateIndex = candidateIndex,
                                dimensions = dimensions,
                                role = label.toMerchantRole(),
                                sourcePriority = sourcePriority,
                                region = region
                            )
                        )
                    }
                    ?: if (!ScreenshotMerchantTextRoleClassifier.canBecomeMerchant(line)) {
                        rejected += line
                    } else {
                        Unit
                    }
                }

            // 银行交易明细把对方名称/账号独立排在标签下方；该字段与交易时间、
            // 支出金额、交易后余额一起出现时，是直接的付款对象证据。
            if (hasBankTransactionDetailContext) {
                lines.bankCounterparty()?.toMerchantValue()?.let { merchant ->
                    add(
                        MerchantObservation(
                            value = merchant,
                            snippet = "对方账户 $merchant",
                            candidateIndex = candidateIndex,
                            dimensions = setOf(
                                MerchantSupportDimension.EXPLICIT_LABEL,
                                MerchantSupportDimension.ORDER_SETTLEMENT_CONTEXT,
                                MerchantSupportDimension.ORDER_DETAIL_REGION
                            ),
                            role = MerchantRole.PAYMENT_PAYEE,
                            sourcePriority = sourcePriority,
                            region = null
                        )
                    )
                }
            }

            // Payment bill details put the transaction subject directly above the signed
            // charged amount. This is a structural merchant role even when the name has no
            // business suffix such as “店/公司”; downstream payee, card and product fields
            // must not compete with this top-level subject.
            lines.paymentBillSubjectPair()?.let { (subject, amount) ->
                subject.toMerchantValue()?.let { merchant ->
                    add(
                        MerchantObservation(
                            value = merchant,
                            snippet = "$subject | $amount",
                            candidateIndex = candidateIndex,
                            dimensions = setOf(
                                MerchantSupportDimension.ORDER_LOCATION,
                                MerchantSupportDimension.ORDER_SETTLEMENT_CONTEXT,
                                MerchantSupportDimension.ORDER_DETAIL_REGION
                            ),
                            role = MerchantRole.ORDER_STORE,
                            sourcePriority = sourcePriority,
                            region = candidate.regionForLine(subject)
                        )
                    )
                }
            }

            // 商城订单常把“自营/官方”徽章与店名合并成一行，右侧“进店”按钮却是
            // 独立 OCR 行。店名本身可能没有箭头或“商家：”标签；只要它位于订单结算
            // 语境中、具备实体后缀且不含金额，就按未标注商家候选处理。按钮和数量由
            // 统一文本角色分类器排除，不能反过来竞争商家。
            if (hasOrderSettlementContext && lines.any { line -> line.isStoreEntryAction() }) {
                lines.mapNotNull { line -> line.toUnlabelledStoreEntity() }
                    .forEach { (entity, line) ->
                        val merchant = entity.removeLeadingBadgeArtifactWhenProductCorroborates(lines)
                            .toMerchantValue()
                            ?: return@forEach
                        val region = candidate.regionForLine(line)
                        val dimensions = mutableSetOf(
                            MerchantSupportDimension.ORDER_CONTEXT,
                            MerchantSupportDimension.ORDER_SETTLEMENT_CONTEXT,
                            MerchantSupportDimension.ENTITY_SEMANTICS
                        )
                        if (region != null && firstSettlementTop != null && region.top < firstSettlementTop) {
                            dimensions += MerchantSupportDimension.ORDER_LOCATION
                            if (candidate.lines.hasOrderDetailAnchorNear(region)) {
                                dimensions += MerchantSupportDimension.ORDER_DETAIL_REGION
                            }
                        }
                        add(
                            MerchantObservation(
                                value = merchant,
                                snippet = line,
                                candidateIndex = candidateIndex,
                                dimensions = dimensions,
                                role = MerchantRole.ORDER_STORE,
                                sourcePriority = sourcePriority,
                                region = region
                            )
                        )
                    }
            }

            lines.zipWithNext()
                .filter { (title, value) -> title.isProductFeeLabel() && value.isMerchantCandidate() }
                .forEach { (_, value) ->
                    val merchant = value.toMerchantValue() ?: return@forEach
                    val dimensions = supportFor(merchant, MerchantSupportDimension.ORDER_LOCATION).toMutableSet()
                    if (hasOrderSettlementContext) {
                        dimensions += MerchantSupportDimension.ORDER_SETTLEMENT_CONTEXT
                    }
                    add(
                        MerchantObservation(
                            value = merchant,
                            snippet = value,
                            candidateIndex = candidateIndex,
                            dimensions = dimensions,
                            role = MerchantRole.ORDER_STORE,
                            sourcePriority = sourcePriority,
                            region = candidate.regionForLine(value)
                        )
                    )
                }

            spatialMerchantBelowProductFee(candidate.lines).forEach { (value, line) ->
                val merchant = value.toMerchantValue() ?: return@forEach
                add(
                    MerchantObservation(
                        value = merchant,
                        snippet = value,
                        candidateIndex = candidateIndex,
                        dimensions = supportFor(merchant, MerchantSupportDimension.ORDER_LOCATION),
                        role = MerchantRole.ORDER_STORE,
                        sourcePriority = sourcePriority,
                        region = line.toMerchantRegion()
                    )
                )
            }

            // OCR can merge the store header and a delivery badge into one visual line, for
            // example "闪购 示例餐馆> 蜂鸟准时达".  Classifying the whole merged line first
            // incorrectly rejects the real store because the suffix has a status role.  Split
            // the semantic field at the header delimiter, then classify only the store span.
            lines.mapNotNull { line ->
                val merchant = merchantHeaderPattern.find(line)
                    ?.groupValues
                    ?.getOrNull(1)
                    ?.toMerchantValue()
                    ?: return@mapNotNull null
                if (!ScreenshotMerchantTextRoleClassifier.canBecomeMerchant(merchant)) {
                    rejected += line
                    return@mapNotNull null
                }
                merchant to line
            }
                .forEach { (merchant, line) ->
                    val region = candidate.regionForLine(line)
                    if (
                        activeOrderRegion != null &&
                        (region == null || !activeOrderRegion.isSubject(region.toLineBox()))
                    ) {
                        rejected += line
                        return@forEach
                    }
                    val settlementTopForMerchant = region?.let { candidate.lines.firstSettlementTopInSamePane(it) }
                        ?: firstSettlementTop
                    if (region != null && settlementTopForMerchant != null && region.top >= settlementTopForMerchant) {
                        rejected += line
                        return@forEach
                    }
                    val dimensions = supportFor(merchant, MerchantSupportDimension.ORDER_CONTEXT).toMutableSet()
                    // 无坐标 OCR 仍可用“订单标题 → 店铺导航 → 实付区”的顺序确认店名，
                    // 不要求店名一定带“店/公司”后缀，也不把实付区下面的权益按钮视为店铺。
                    if (region == null && hasOrderSettlementContext && lines.none { it.contains("商品费用") }) {
                        val settlementIndex = lines.indexOfFirst { it.isSettlementAnchor() }
                        val headerIndex = lines.indexOf(line)
                        if (settlementIndex >= 0 && headerIndex >= settlementIndex) {
                            rejected += line
                            return@forEach
                        }
                        val nearestHeader = lines.take(settlementIndex.coerceAtLeast(0)).lastOrNull { text ->
                            merchantHeaderPattern.find(text)?.groupValues?.getOrNull(1)?.toMerchantValue() != null
                        }
                        if (line == nearestHeader) {
                            dimensions += MerchantSupportDimension.ORDER_LOCATION
                            dimensions += MerchantSupportDimension.ORDER_SETTLEMENT_CONTEXT
                        }
                    }
                    val isNearestHeaderBeforeSettlement = region != null &&
                        settlementTopForMerchant != null &&
                        candidate.lines.isNearestMerchantHeaderBeforeSettlement(
                            merchant = region,
                            settlementTop = settlementTopForMerchant
                        )
                    if (isNearestHeaderBeforeSettlement) {
                        dimensions += MerchantSupportDimension.ORDER_LOCATION
                    }
                    val belongsToActiveOrderDetail = region?.let { merchantRegion ->
                        isNearestHeaderBeforeSettlement && candidate.lines.hasOrderDetailAnchorNear(merchantRegion)
                    } == true
                    if (belongsToActiveOrderDetail) {
                        dimensions += MerchantSupportDimension.ORDER_DETAIL_REGION
                        dimensions += MerchantSupportDimension.ORDER_LOCATION
                    }
                    add(
                        MerchantObservation(
                            value = merchant,
                            snippet = line,
                            candidateIndex = candidateIndex,
                            dimensions = dimensions,
                            role = if (belongsToActiveOrderDetail) {
                                MerchantRole.ORDER_DETAIL_HEADER
                            } else {
                                MerchantRole.ORDER_HEADER
                            },
                            sourcePriority = sourcePriority,
                            region = region
                        )
                    )
                }
        }
        return observations.distinctBy { it.value to it.snippet }
    }

    private fun List<MerchantObservation>.toQualifiedMerchant(): QualifiedMerchant? {
        val support = flatMapTo(linkedSetOf()) { it.dimensions }
        if (map(MerchantObservation::candidateIndex).distinct().size >= 2) {
            support += MerchantSupportDimension.CROSS_OCR
        }
        val consensusDimensions = support.toConsensusDimensions()
        val hasContext = consensusDimensions.any { it in contextualConsensusDimensions }
        return takeIf { hasContext && consensusDimensions.size >= 2 }
            ?.buildQualifiedMerchant(support)
    }

    /**
     * 同一订单位置、不同 OCR 预处理得到的近似商户名，属于交叉佐证而不是两家商户冲突。
     * 近似文本本身不能成立：两侧都必须已有订单位置证据，且来自不同 OCR 候选。
     */
    private fun List<List<MerchantObservation>>.mergeCompatibleOcrVariants(): List<List<MerchantObservation>> {
        val merged = mutableListOf<List<MerchantObservation>>()
        forEach { incoming ->
            val matchIndex = merged.indexOfFirst { existing ->
                existing.canMergeAsOcrVariant(incoming)
            }
            if (matchIndex >= 0) {
                merged[matchIndex] = merged[matchIndex] + incoming
            } else {
                merged += incoming
            }
        }
        return merged
    }

    private fun List<MerchantObservation>.canMergeAsOcrVariant(
        other: List<MerchantObservation>
    ): Boolean {
        val left = MerchantNormalizer.normalize(first().value)
        val right = MerchantNormalizer.normalize(other.first().value)
        val separateCandidates = map(MerchantObservation::candidateIndex).toSet() !=
            other.map(MerchantObservation::candidateIndex).toSet()
        if (!separateCandidates) return false
        val sameVisualField = any { leftObservation ->
            other.any { rightObservation ->
                leftObservation.role == rightObservation.role &&
                    leftObservation.region?.matches(rightObservation.region) == true
            }
        }
        val longest = maxOf(left.length, right.length)
        if (longest < MIN_OCR_VARIANT_LENGTH) return false
        if (sameVisualField) {
            return merchantSimilarity(left, right) >= MIN_OCR_VARIANT_SIMILARITY
        }
        val bothAnchored = any { MerchantSupportDimension.ORDER_LOCATION in it.dimensions } &&
            other.any { MerchantSupportDimension.ORDER_LOCATION in it.dimensions }
        return bothAnchored && merchantSimilarity(left, right) >= MIN_OCR_VARIANT_SIMILARITY
    }

    private fun merchantSimilarity(left: String, right: String): Double {
        if (left.isBlank() || right.isBlank()) return 0.0
        val longest = maxOf(left.length, right.length)
        return 1.0 - merchantEditDistance(left, right).toDouble() / longest
    }

    private fun merchantEditDistance(left: String, right: String): Int {
        val row = IntArray(right.length + 1) { it }
        left.forEachIndexed { leftIndex, leftChar ->
            var diagonal = row[0]
            row[0] = leftIndex + 1
            right.forEachIndexed { rightIndex, rightChar ->
                val above = row[rightIndex + 1]
                row[rightIndex + 1] = minOf(
                    row[rightIndex + 1] + 1,
                    row[rightIndex] + 1,
                    diagonal + if (leftChar == rightChar) 0 else 1
                )
                diagonal = above
            }
        }
        return row.last()
    }

    private fun List<MerchantObservation>.buildQualifiedMerchant(
        support: Set<MerchantSupportDimension> = flatMapTo(linkedSetOf()) { it.dimensions }
    ): QualifiedMerchant {
        val representativeGroup = groupBy { MerchantNormalizer.normalize(it.value) }
            .values
            .sortedWith(
                compareBy<List<MerchantObservation>> { group -> group.minOf(MerchantObservation::sourcePriority) }
                    .thenByDescending { group -> group.map(MerchantObservation::candidateIndex).distinct().size }
                    .thenByDescending { group -> group.count { MerchantSupportDimension.ENTITY_SEMANTICS in it.dimensions } }
                    .thenByDescending { group -> group.maxOf { it.value.length } }
            )
            .first()
        val representative = representativeGroup
            .sortedWith(
                compareBy<MerchantObservation>(MerchantObservation::sourcePriority)
                    .thenBy(MerchantObservation::candidateIndex)
                    .thenByDescending { it.value.length }
            )
            .first()
        return QualifiedMerchant(
            value = representative.value,
            snippets = map(MerchantObservation::snippet).distinct(),
            confidence = (
                4 +
                    support.toConsensusDimensions().size +
                    map(MerchantObservation::candidateIndex).distinct().size.coerceAtMost(2)
                ).coerceAtMost(9),
            supportDimensions = support.toConsensusDimensions(),
            candidateIndices = map(MerchantObservation::candidateIndex).toSet()
        )
    }

    private fun Set<MerchantSupportDimension>.toConsensusDimensions(): Set<MerchantConsensusDimension> =
        buildSet {
            if (MerchantSupportDimension.EXPLICIT_LABEL in this@toConsensusDimensions) {
                add(MerchantConsensusDimension.LABEL)
            }
            if (
                MerchantSupportDimension.ORDER_LOCATION in this@toConsensusDimensions ||
                MerchantSupportDimension.ORDER_DETAIL_REGION in this@toConsensusDimensions
            ) {
                add(MerchantConsensusDimension.ORDER_REGION)
            }
            if (MerchantSupportDimension.ORDER_CONTEXT in this@toConsensusDimensions) {
                add(MerchantConsensusDimension.ORDER_CONTEXT)
            }
            if (MerchantSupportDimension.ORDER_SETTLEMENT_CONTEXT in this@toConsensusDimensions) {
                add(MerchantConsensusDimension.SETTLEMENT_CONTEXT)
            }
            if (MerchantSupportDimension.ENTITY_SEMANTICS in this@toConsensusDimensions) {
                add(MerchantConsensusDimension.ENTITY_SEMANTICS)
            }
            if (MerchantSupportDimension.CROSS_OCR in this@toConsensusDimensions) {
                add(MerchantConsensusDimension.OCR_AGREEMENT)
            }
        }

    private fun supportFor(
        value: String,
        location: MerchantSupportDimension
    ): Set<MerchantSupportDimension> = buildSet {
        add(location)
        if (value.hasMerchantBusinessMarker()) add(MerchantSupportDimension.ENTITY_SEMANTICS)
    }

    private fun spatialMerchantBelowProductFee(lines: List<OcrLineBox>): List<Pair<String, OcrLineBox>> {
        val normalized = lines.map { line -> line to normalizeLine(line.text) }
        val anchors = normalized.filter { (_, text) -> text.isProductFeeLabel() }
        return anchors.mapNotNull { (anchor, _) ->
            normalized.asSequence()
                .filter { (line, text) ->
                    line.top >= anchor.bottom &&
                        line.top - anchor.bottom <= maxOf(anchor.height * 8, MIN_SPATIAL_MERCHANT_DISTANCE) &&
                        line.left <= anchor.left + maxOf(anchor.height * 3, anchor.right - anchor.left) &&
                        line.right > anchor.left &&
                        text.isMerchantCandidate()
                }
                .minByOrNull { (line, _) -> line.top - anchor.bottom }
                ?.let { (line, text) -> text to line }
        }.distinctBy { (text, line) -> text to line.toMerchantRegion() }
    }

    private fun OcrTextCandidate.regionForLine(text: String): MerchantRegion? {
        val normalizedText = normalizeLine(text).trim().trim('|', '｜', '>', '＞', '〉').trim()
        return lines.firstOrNull { line ->
            val normalizedLine = normalizeLine(line.text).trim().trim('|', '｜', '>', '＞', '〉').trim()
            normalizedLine == normalizedText ||
                normalizedLine.contains(normalizedText) ||
                normalizedText.contains(normalizedLine)
        }?.toMerchantRegion()
    }

    private fun OcrLineBox.toMerchantRegion(): MerchantRegion = MerchantRegion(left, top, right, bottom)

    private fun MerchantRegion.toLineBox(): OcrLineBox = OcrLineBox(
        text = "",
        left = left,
        top = top,
        right = right,
        bottom = bottom
    )

    /**
     * 折叠屏/平板常把订单列表与当前订单详情并排显示。商户只能由包含详情结构锚点的
     * 同一视觉栏裁决，不能让另一栏的历史订单或推荐卡片参与当前订单冲突。
     */
    private fun List<OcrLineBox>.hasOrderDetailAnchorNear(merchant: MerchantRegion): Boolean = any { line ->
        val text = normalizeLine(line.text)
        text.isOrderDetailStructureAnchor() && merchant.sameVisualPane(line.toMerchantRegion()) &&
            kotlin.math.abs(line.top - merchant.top) <= MAX_DETAIL_ANCHOR_DISTANCE
    }

    private fun List<OcrLineBox>.firstSettlementTopInSamePane(merchant: MerchantRegion): Int? = asSequence()
        .filter { line -> line.text.isSettlementAnchor() }
        .filter { line -> merchant.sameVisualPane(line.toMerchantRegion()) }
        .minOfOrNull(OcrLineBox::top)

    /**
     * 同一视觉栏可能同时出现入口、促销卡片和订单主体。只有结算区之前最近的合格
     * 标题行能获得订单位置证据；“只要位于实付上方”不能授权所有箭头文本成为商家。
     */
    private fun List<OcrLineBox>.isNearestMerchantHeaderBeforeSettlement(
        merchant: MerchantRegion,
        settlementTop: Int
    ): Boolean {
        val nearest = asSequence()
            .map { line -> line to normalizeLine(line.text) }
            .filter { (line, text) ->
                val merchantSpan = merchantHeaderPattern.find(text)
                    ?.groupValues
                    ?.getOrNull(1)
                    ?.toMerchantValue()
                line.top < settlementTop &&
                    merchant.sameVisualPane(line.toMerchantRegion()) &&
                    merchantSpan != null &&
                    ScreenshotMerchantTextRoleClassifier.canBecomeMerchant(merchantSpan)
            }
            .maxByOrNull { (line, _) -> line.top }
            ?.first
            ?.toMerchantRegion()
            ?: return false
        return merchant.matches(nearest)
    }

    private fun String.isOrderDetailStructureAnchor(): Boolean = orderDetailStructureLabels.any(::contains)

    private fun String.isMerchantCandidate(): Boolean =
        ScreenshotMerchantTextRoleClassifier.canBecomeMerchant(this) && toMerchantValue() != null

    private fun String.isStoreEntryAction(): Boolean =
        (contains("进店") || contains("进入店铺") || contains("进入商家")) &&
            ScreenshotMerchantTextRoleClassifier.classify(this) == MerchantTextRole.PAGE_ACTION

    private fun String.hasMerchantHeaderDelimiter(): Boolean =
        any { character -> character in merchantHeaderDelimiters }

    private fun String.toUnlabelledStoreEntity(): Pair<String, String>? {
        if (length !in 3..64 || merchantAmountPattern.containsMatchIn(this)) return null
        val entity = unlabelledStoreEntityPattern.find(this)?.groupValues?.getOrNull(1)?.trim() ?: return null
        if (!ScreenshotMerchantTextRoleClassifier.canBecomeMerchant(entity)) return null
        return entity to this
    }

    /**
     * 徽章若被 OCR 合并成一个前导字，只在商品行重复支持店名后续品牌前缀时删除。
     * 这不是字符黑名单：没有商品语义交叉印证时，原店名保持不动。
     */
    private fun String.removeLeadingBadgeArtifactWhenProductCorroborates(allLines: List<String>): String {
        if (length < 5 || merchantBusinessMarkers.none(::contains)) return this
        val remainder = drop(1)
        val brandPrefix = remainder.take(2)
        val corroboratedByProduct = brandPrefix.length == 2 && allLines.any { other ->
            other != this &&
                other.startsWith(brandPrefix) &&
                merchantBusinessMarkers.none(other::contains)
        }
        return if (corroboratedByProduct) remainder else this
    }

    private fun String.toMerchantValue(): String? {
        var value = trim().trim('|', '｜', '>', '＞', '〉').trim()
        while (value.endsWith(')') && value.count { it == ')' } > value.count { it == '(' }) value = value.dropLast(1).trimEnd()
        while (value.endsWith('）') && value.count { it == '）' } > value.count { it == '（' }) value = value.dropLast(1).trimEnd()
        value = value.replace(Regex("店{2,}(?=[)）]?$)"), "店")
        return value.takeIf {
            ScreenshotMerchantTextRoleClassifier.canBecomeMerchant(it) && it.isMeaningfulMerchantName()
        }
    }

    private fun List<String>.hasBankTransactionDetailStructure(): Boolean =
        listOf("支出金额", "对方账户", "交易时间", "交易后余额").all { label -> any { line -> line.contains(label) } } &&
            any { line -> line.contains("交易渠道") || line.contains("交易类型") }

    private fun List<String>.bankCounterparty(): String? {
        val counterpartyIndex = indexOfFirst { line -> line.contains("对方账户") || line.contains("名称/账号") }
        if (counterpartyIndex < 0) return null
        val inline = this[counterpartyIndex]
            .substringAfter("名称/账号", "")
            .trim()
            .takeIf(String::isNotBlank)
        val rawValue = inline ?: drop(counterpartyIndex + 1)
            .dropWhile { line -> line == "名称/账号" || line.contains("对方账户") }
            .firstOrNull()
            ?: return null
        return rawValue
            .replace(Regex("""\s+[A-Za-z0-9]*\*{3,}[A-Za-z0-9*]*$"""), "")
            .trim()
            .takeIf(String::isNotBlank)
    }

    private fun String.isMeaningfulMerchantName(): Boolean {
        val value = trim()
        return value.length in 2..48
    }

    private fun String.isProductFeeLabel(): Boolean =
        normalizeLine(this).replace("费费用", "费用").contains("商品费用")

    private fun List<String>.paymentBillSubjectPair(): Pair<String, String>? {
        val headerIndex = indexOfFirst { line -> paymentBillDetailHeaders.any(line::contains) }
        if (headerIndex < 0) return null
        val successIndex = indices.firstOrNull { index ->
            index > headerIndex && paymentSuccessLabels.any(this[index]::contains)
        } ?: -1
        if (successIndex <= headerIndex + 1) return null
        return subList(headerIndex + 1, successIndex)
            .zipWithNext()
            .firstOrNull { (subject, amount) ->
                subject.isMerchantCandidate() && amount.isPrimarySignedPaymentAmount()
            }
    }

    private fun String.isPrimarySignedPaymentAmount(): Boolean =
        primarySignedPaymentAmountPattern.matches(
            trim().replace(" ", "").replace('，', ',').replace('．', '.')
        )

    /**
     * 订单页里的店铺主体通常位于结算区之前；结算区之后的发票、售后、配送和权益按钮
     * 即使带有箭头，也只能是页面操作，不能因为全页同时出现“订单/实付”就升级成商户。
     */
    private fun String.isSettlementAnchor(): Boolean {
        val value = normalizeLine(this)
        if (Regex("实付\\s*满|计入任务|任务进度|挑战|急送券").containsMatchIn(value)) return false
        return settlementAnchorLabels.any(value::contains)
    }

    private fun String.hasMerchantBusinessMarker(): Boolean = merchantBusinessMarkers.any(::contains)

    private fun normalizeLine(value: String): String = value
        .replace('費', '费')
        .replace('計', '计')
        .trim()

    private fun String.toMerchantRole(): MerchantRole = when (this) {
        "商家" -> MerchantRole.EXPLICIT_STORE
        "收款方", "商户", "商户全称" -> MerchantRole.PAYMENT_PAYEE
        else -> MerchantRole.PAYMENT_PAYEE
    }

    private fun com.nanzhufeng.expensecapture.data.importexport.OcrRecognitionEvidence.merchantSourcePriority(): Int {
        val preprocessPriority = when (preprocessKind) {
            OcrPreprocessKind.UNKNOWN, OcrPreprocessKind.SOURCE -> 0
            OcrPreprocessKind.SCALED,
            OcrPreprocessKind.HIGH_CONTRAST,
            OcrPreprocessKind.DARK_HIGH_CONTRAST,
            OcrPreprocessKind.DARK_LEDGER_CROP -> 1
            OcrPreprocessKind.LONG_TOP,
            OcrPreprocessKind.LONG_DETAIL,
            OcrPreprocessKind.LONG_ORDER_HEADER,
            OcrPreprocessKind.LONG_ORDER_INFO -> 2
            OcrPreprocessKind.PAYMENT_TOTAL_CROP -> 3
            // Model output supplements OCR and still goes through this resolver;
            // it cannot outrank a directly observed OCR region on origin alone.
            OcrPreprocessKind.AI_STRUCTURED -> -1
        }
        return preprocessPriority + if (recognizerKind == OcrRecognizerKind.LATIN) 2 else 0
    }

    private data class MerchantObservation(
        val value: String,
        val snippet: String,
        val candidateIndex: Int,
        val dimensions: Set<MerchantSupportDimension>,
        val role: MerchantRole,
        val sourcePriority: Int,
        val region: MerchantRegion?
    )

    private data class QualifiedMerchant(
        val value: String,
        val snippets: List<String>,
        val confidence: Int,
        val supportDimensions: Set<MerchantConsensusDimension>,
        val candidateIndices: Set<Int>
    ) {
        val semanticSupportCount: Int
            get() = supportDimensions.count { it != MerchantConsensusDimension.OCR_AGREEMENT }
        val ocrVoteCount: Int
            get() = candidateIndices.size

        fun hasDecisiveConsensusOver(other: QualifiedMerchant): Boolean {
            val semanticLead = semanticSupportCount - other.semanticSupportCount
            val voteLead = ocrVoteCount - other.ocrVoteCount
            val activeOrderConsensus =
                MerchantConsensusDimension.ORDER_REGION in supportDimensions &&
                    MerchantConsensusDimension.SETTLEMENT_CONTEXT in supportDimensions &&
                    MerchantConsensusDimension.ORDER_REGION !in other.supportDimensions
            return semanticLead >= 2 ||
                (semanticLead >= 1 && activeOrderConsensus) ||
                (semanticLead >= 1 && ocrVoteCount >= 2 && voteLead >= 1) ||
                (semanticLead == 0 && ocrVoteCount >= 3 && voteLead >= 2)
        }
    }

    private data class MerchantRegion(
        val left: Int,
        val top: Int,
        val right: Int,
        val bottom: Int
    ) {
        fun matches(other: MerchantRegion?): Boolean {
            other ?: return false
            val intersectionWidth = (minOf(right, other.right) - maxOf(left, other.left)).coerceAtLeast(0)
            val intersectionHeight = (minOf(bottom, other.bottom) - maxOf(top, other.top)).coerceAtLeast(0)
            val minimumWidth = minOf((right - left).coerceAtLeast(1), (other.right - other.left).coerceAtLeast(1))
            val minimumHeight = minOf((bottom - top).coerceAtLeast(1), (other.bottom - other.top).coerceAtLeast(1))
            val horizontalOverlap = intersectionWidth.toDouble() / minimumWidth
            val verticalOverlap = intersectionHeight.toDouble() / minimumHeight
            val centerDistance = kotlin.math.abs((top + bottom) - (other.top + other.bottom)) / 2
            return horizontalOverlap >= MIN_REGION_OVERLAP &&
                (verticalOverlap >= MIN_REGION_OVERLAP || centerDistance <= maxOf(minimumHeight, REGION_CENTER_TOLERANCE))
        }

        fun sameVisualPane(other: MerchantRegion): Boolean {
            val intersectionWidth = (minOf(right, other.right) - maxOf(left, other.left)).coerceAtLeast(0)
            val minimumWidth = minOf((right - left).coerceAtLeast(1), (other.right - other.left).coerceAtLeast(1))
            val horizontalOverlap = intersectionWidth.toDouble() / minimumWidth
            val leftEdgeDistance = kotlin.math.abs(left - other.left)
            val centerDistance = kotlin.math.abs((left + right) - (other.left + other.right)) / 2
            return horizontalOverlap >= MIN_PANE_OVERLAP ||
                leftEdgeDistance <= MAX_PANE_EDGE_DISTANCE ||
                centerDistance <= MAX_PANE_CENTER_DISTANCE
        }
    }

    private enum class MerchantRole(val priority: Int) {
        ORDER_STORE(0),
        ORDER_DETAIL_HEADER(1),
        EXPLICIT_STORE(2),
        PAYMENT_PAYEE(3),
        ORDER_HEADER(4)
    }

    private enum class MerchantSupportDimension {
        EXPLICIT_LABEL,
        ORDER_LOCATION,
        ORDER_CONTEXT,
        ORDER_SETTLEMENT_CONTEXT,
        ORDER_DETAIL_REGION,
        ENTITY_SEMANTICS,
        CROSS_OCR
    }
    private enum class MerchantConsensusDimension {
        LABEL,
        ORDER_REGION,
        ORDER_CONTEXT,
        SETTLEMENT_CONTEXT,
        ENTITY_SEMANTICS,
        OCR_AGREEMENT
    }
    private val contextualConsensusDimensions = setOf(
        MerchantConsensusDimension.ORDER_REGION,
        MerchantConsensusDimension.ORDER_CONTEXT,
        MerchantConsensusDimension.SETTLEMENT_CONTEXT
    )
    private val merchantHeaderPattern = Regex("^\\s*(?:[<←\\s]*)?([^>＞。｜]{2,48})[>＞。]")
    private val merchantHeaderDelimiters = setOf('>', '＞', '〉', '。')
    private val merchantLabelPattern = Regex(
        "^\\s*(商户全称|商家|收款方|商户)(?:\\s*[:：]\\s*|\\s+)([^\\n|｜]{2,48})"
    )
    private val merchantBusinessMarkers = listOf(
        "店", "超市", "便利", "餐厅", "餐馆", "市场", "门店", "商户", "商行", "公司", "酒店", "影院", "药房", "诊所", "咖啡", "茶饮", "奶茶", "水果", "生鲜"
    )
    private val merchantAmountPattern = Regex("[¥￥Yy]\\s*\\d|\\d+(?:[.．,，]\\d{1,2})")
    private val unlabelledStoreEntityPattern = Regex(
        "^(.{2,48}?(?:官方旗舰店|自营旗舰店|旗舰店|专营店|专卖店|营业厅))(?:\\s+.*)?$"
    )
    private val settlementAnchorLabels = listOf("价格明细") + ScreenshotTransactionRoleClassifier.settlementLabels
    private val paymentBillDetailHeaders = setOf("账单详情", "支付详情", "付款详情")
    private val paymentSuccessLabels = listOf("交易成功", "支付成功", "付款成功")
    private val primarySignedPaymentAmountPattern = Regex("""^[-−]\s*[¥￥]?\d+(?:[.,]\d{1,2})$""")
    private val orderDetailStructureLabels = listOf(
        "价格明细", "订单号", "订单信息", "收货信息", "配送信息", "发票", "申请售后"
    )
    private const val MIN_SPATIAL_MERCHANT_DISTANCE = 240
    private const val MIN_OCR_VARIANT_LENGTH = 6
    private const val MIN_OCR_VARIANT_SIMILARITY = 0.60
    private const val MIN_REGION_OVERLAP = 0.45
    private const val REGION_CENTER_TOLERANCE = 24
    private const val MIN_PANE_OVERLAP = 0.20
    private const val MAX_PANE_EDGE_DISTANCE = 240
    private const val MAX_PANE_CENTER_DISTANCE = 520
    private const val MAX_DETAIL_ANCHOR_DISTANCE = 1_400
    private const val PAYMENT_SUCCESS_PAGE_CANDIDATE = -1
}
