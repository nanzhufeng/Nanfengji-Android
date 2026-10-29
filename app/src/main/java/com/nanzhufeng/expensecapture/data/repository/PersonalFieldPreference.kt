package com.nanzhufeng.expensecapture.data.repository

import com.nanzhufeng.expensecapture.data.db.CorrectionLearningDao
import com.nanzhufeng.expensecapture.data.db.CorrectionLearningEventEntity
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import com.nanzhufeng.expensecapture.domain.model.Region
import com.nanzhufeng.expensecapture.domain.model.SourceType

/** null means no learned override; an empty remark is the user's explicit clearing. */
data class PersonalFieldPreference(
    val source: SourceType? = null,
    val currencyCode: String? = null,
    val remark: String? = null
) {
    fun applyTo(event: ParsedExpenseEvent): ParsedExpenseEvent = event.copy(
        sourceType = source ?: event.sourceType,
        currencyCode = currencyCode ?: event.currencyCode,
        region = when (currencyCode) { "CNY" -> Region.CN; "USD" -> Region.US; "HKD" -> Region.HK; else -> event.region },
        userRemark = remark ?: event.userRemark
    )
    val isEmpty: Boolean get() = source == null && currencyCode == null && remark == null
}

internal suspend fun resolvePersonalFieldPreference(
    event: ParsedExpenseEvent,
    dao: CorrectionLearningDao,
    knownEvents: List<CorrectionLearningEventEntity>? = null
): PersonalFieldPreference {
    val events = (knownEvents ?: dao.listAllEvents())
        .groupBy { it.expenseId }.values.map { revisions -> revisions.maxBy { it.revision } }
        .filter { it.status !in setOf("SUPERSEDED", "LOCAL_MEMORY_DISABLED") }
    val merchant = resolveLearningMerchantIdentity(event.normalizedMerchant, events, event.merchantAliases)
        ?: return PersonalFieldPreference()
    val semantic = event.ledgerNote.ifBlank { event.userRemark.orEmpty() }.toExternalProductSemantic().toFingerprint()
    val keywords = semantic.toLearningKeywords()
    if (keywords.size < 2) return PersonalFieldPreference()
    val matches = events.filter { it.normalizedMerchant == merchant && compatibleTypeLearningSemantics(semantic, it.safeProductSemantic) }
        .mapNotNull { row -> keywords.intersect(row.safeProductSemantic.toLearningKeywords()).size
            .takeIf { it >= 2 }?.let { row to it } }
    fun <T> unique(select: (CorrectionLearningEventEntity) -> T?): T? {
        val candidates = matches.mapNotNull { (row, score) -> select(row)?.let { it to score } }
        val best = candidates.maxOfOrNull { it.second } ?: return null
        return candidates.filter { it.second == best }.map { it.first }.distinct().singleOrNull()
    }
    val source = unique { row -> row.correctedSource?.takeIf {
        row.originalSource.matchesFieldLearningSource(event.sourceType) && it != row.originalSource && it.isAutomaticLearningSource() &&
            (!it.isGenericImageInput() || it == event.sourceType)
    } }
    val currency = unique { row -> row.correctedCurrencyCode?.takeIf {
        row.originalSource.matchesFieldLearningSource(event.sourceType) && row.originalCurrencyCode == event.currencyCode &&
            it != row.originalCurrencyCode && it in setOf("CNY", "USD", "HKD")
    } }
    val remark = unique { row -> row.correctedRemark?.takeIf {
        row.originalRemark != null && row.originalRemark != it &&
            row.originalSource.matchesFieldLearningSource(event.sourceType) && row.originalCurrencyCode == event.currencyCode &&
            semantic == row.safeProductSemantic &&
            row.originalRemark == event.userRemark.orEmpty() && safeRemarkNumbers(it, event)
    } }
    return PersonalFieldPreference(source, currency, remark)
}

/** A memorized note cannot bring an old amount/date/order number into a different transaction. */
internal fun safeRemarkNumbers(remark: String, event: ParsedExpenseEvent): Boolean {
    val numbers = Regex("\\d+(?:[.,]\\d+)*")
    val present = numbers.findAll(event.ledgerNote + " " + event.userRemark.orEmpty()).map { it.value }.toSet()
    return numbers.findAll(remark).all { it.value in present }
}

// Generic source names split by input channel; keep existing merchant/product learning compatible.
private fun SourceType.isGenericImageInput() = this == SourceType.IMAGE || this == SourceType.ONE_SHOT_CAPTURE
private fun SourceType?.matchesFieldLearningSource(current: SourceType) =
    this == current || (this?.isGenericImageInput() == true && current.isGenericImageInput())
