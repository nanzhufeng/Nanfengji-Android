package com.nanzhufeng.expensecapture.data.repository

import com.nanzhufeng.expensecapture.data.db.CorrectionLearningDao
import com.nanzhufeng.expensecapture.data.db.CorrectionLearningEventEntity
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.db.LearningJobEntity
import com.nanzhufeng.expensecapture.data.db.LedgerLearningDao
import com.nanzhufeng.expensecapture.data.db.PersonalCategoryRuleEntity
import com.nanzhufeng.expensecapture.data.db.PersonalCategoryMemoryEntity
import com.nanzhufeng.expensecapture.data.db.ScreenshotEvidenceEntity
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.CategoryCatalog
import com.nanzhufeng.expensecapture.domain.model.CategoryChoice
import com.nanzhufeng.expensecapture.domain.model.SourceType
import com.nanzhufeng.expensecapture.domain.engine.MerchantNormalizer

fun interface CorrectionLearningWriter {
    /** 成功写入本地事件即返回 true；它不等同于已发起 AI 请求。 */
    suspend fun recordSavedAutomaticCorrection(before: ExpenseEntity, after: ExpenseEntity): Boolean
}

object NoopCorrectionLearningWriter : CorrectionLearningWriter {
    override suspend fun recordSavedAutomaticCorrection(before: ExpenseEntity, after: ExpenseEntity): Boolean = false
}

/**
 * 修正学习的唯一写入器。调用方在账单事实提交后，以独立事务原子写入事件、旧事件折叠和本地
 * 记忆；任何异常都会留下账单上的恢复快照并由 Worker 补齐，绝不能阻断用户的本地修正事实。
 */
class RoomCorrectionLearningWriter(
    private val dao: CorrectionLearningDao,
    private val importedEvidenceForExpense: suspend (Long) -> ScreenshotEvidenceEntity?,
    private val aiLearningEnabled: () -> Boolean,
    private val personalMemoryEnabled: () -> Boolean = { true },
    private val ruleDao: LedgerLearningDao? = null,
    private val nowMillis: () -> Long = System::currentTimeMillis
) : CorrectionLearningWriter {
    override suspend fun recordSavedAutomaticCorrection(before: ExpenseEntity, after: ExpenseEntity): Boolean {
        if (before.id <= 0 || !before.source.isAutomaticLearningSource()) return false
        if (before.l1Category == after.l1Category && before.l2Category == after.l2Category && before.eventType == after.eventType && before.source == after.source && before.currencyCode == after.currencyCode && before.learningRemark() == after.learningRemark()) return false

        val history = dao.eventsForExpense(before.id)
        val previous = history.filter { it.expenseId == before.id && it.status !in setOf("SUPERSEDED", "LOCAL_MEMORY_DISABLED") }
            .maxByOrNull { it.revision }
        val originalType = if (previous?.correctedEventType == before.eventType)
            previous.originalEventType ?: before.eventType else before.eventType
        val originalSource = if (previous?.correctedSource == before.source) previous.originalSource ?: before.source else before.source
        val originalCurrency = if (previous?.correctedCurrencyCode == before.currencyCode) previous.originalCurrencyCode ?: before.currencyCode else before.currencyCode
        val beforeRemark = before.learningRemark()
        val afterRemark = after.learningRemark()
        // 未修改备注的分类修正不继承历史错误的“空 -> 备注”差异。
        val originalRemark = if (beforeRemark == afterRemark) beforeRemark
            else if (previous?.correctedRemark == beforeRemark) previous.originalRemark ?: beforeRemark
            else beforeRemark
        val now = nowMillis()
        // Re-editing an example invalidates every derived rule that cited its earlier revisions.
        val priorIds = history.filter { it.expenseId == before.id }.map { it.id }.toSet()
        val priorMerchants = history.filter { it.expenseId == before.id }.map { it.normalizedMerchant }.toSet()
        ruleDao?.let { rules ->
            rules.listAllRules().filter { rule -> rule.enabled && rule.normalizedMerchant in priorMerchants &&
                com.nanzhufeng.expensecapture.domain.ledger.RuleCorrectionSources.possibleEventIds(rule.sourceCorrectionIds).any { it in priorIds } }
                .forEach { rule -> rules.insertRule(rule.copy(enabled = false, status = "DISABLED", disabledReason = "SOURCE_REVISED", updatedAt = now)) }
        }
        // 匹配自动识别的原始商品语义，不能把修正后的备注当作下一笔输入条件。
        val semantic = if (beforeRemark != afterRemark && previous?.correctedRemark == beforeRemark)
            previous.safeProductSemantic.takeIf(String::isNotBlank) ?: before.categoryLearningSemantic()
        else before.categoryLearningSemantic()
        val evidence = importedEvidenceForExpense(before.id)
        val canApplyLocally = personalMemoryEnabled() && semantic.hasEnoughLearningKeywords()
        val aiEnabled = aiLearningEnabled()
        dao.supersedeUnconsumedEvents(before.id, "NEWER_REVISION", now)
        dao.disableMemoriesForExpense(before.id, now)
        val eventId = dao.insertEvent(
            CorrectionLearningEventEntity(
                expenseId = before.id,
                revision = dao.latestRevision(before.id) + 1,
                sourceType = before.source,
                originalEventType = originalType,
                correctedEventType = after.eventType,
                originalSource = originalSource,
                correctedSource = after.source,
                originalCurrencyCode = originalCurrency,
                correctedCurrencyCode = after.currencyCode,
                originalRemark = originalRemark,
                correctedRemark = afterRemark,
                originalL1 = before.l1Category,
                originalL2 = before.l2Category,
                correctedL1 = after.l1Category,
                correctedL2 = after.l2Category,
                decisionSource = before.decisionSource,
                correctedRuleId = before.appliedRuleId,
                normalizedMerchant = before.normalizedMerchant,
                safeProductSemantic = semantic,
                evidenceId = evidence?.id,
                evidenceState = if (evidence == null) "MISSING" else "PRESENT",
                consentAtCreation = aiEnabled,
                localApplied = canApplyLocally,
                status = when {
                    aiEnabled && semantic.hasEnoughLearningKeywords() -> "QUEUED"
                    !personalMemoryEnabled() -> "LOCAL_MEMORY_DISABLED"
                    !canApplyLocally -> "BLOCKED_NEEDS_SEMANTIC"
                    else -> "BLOCKED_LEARNING_OFF"
                },
                statusReason = when {
                    aiEnabled && semantic.hasEnoughLearningKeywords() && !personalMemoryEnabled() -> "个人分类记忆已关闭；仅等待 AI 归纳，不会自动应用本地记忆"
                    aiEnabled && semantic.hasEnoughLearningKeywords() -> "已本地记住，等待 AI 归纳"
                    !personalMemoryEnabled() -> "个人分类记忆已关闭；已保存修正，不会自动应用"
                    !canApplyLocally -> "可用备注语义不足；分类修正已保存，不猜测规则或外发"
                    else -> "AI 归纳未开启；已本地记住，不会外发"
                },
                createdAt = now,
                updatedAt = now
            )
        )
        before.appliedRuleId?.let { ruleId -> ruleDao?.registerUserOverride(ruleId, now) }
        if (canApplyLocally) {
            dao.insertMemory(
                PersonalCategoryMemoryEntity(
                    eventId = eventId,
                    expenseId = before.id,
                    normalizedMerchant = before.normalizedMerchant,
                    productFingerprint = semantic,
                    l1Category = after.l1Category,
                    l2Category = after.l2Category,
                    specificity = "MERCHANT_PRODUCT",
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
        if (aiEnabled && semantic.hasEnoughLearningKeywords()) {
            val jobId = dao.insertJob(
                LearningJobEntity(
                    idempotencyKey = "correction-event:$eventId:ledger-learning-v4",
                    status = "QUEUED",
                    createdAt = now,
                    updatedAt = now
                )
            )
            if (jobId > 0L) dao.linkEventJob(eventId, jobId, now)
        }
        return true
    }
}

internal fun SourceType.isAutomaticLearningSource(): Boolean = this !in setOf(
    SourceType.MANUAL,
    SourceType.CSV,
    SourceType.XLSX,
    SourceType.SUBSCRIPTION_PLAN,
    SourceType.UNKNOWN
)

internal fun String.toFingerprint(): String = lowercase()
    .replace(Regex("\\s+"), " ")
    .trim()
    .takeIf { it.length >= 2 }
    .orEmpty()

/**
 * 本地学习不再要求整段 OCR 完全一致。中文连续文本拆为二字词片段，英文/数字保留完整词，
 * 这样“冰拿铁咖啡”和“热拿铁咖啡”会共享“拿铁、铁咖、咖啡”等可解释关键词。
 */
internal fun String.toLearningKeywords(): Set<String> = buildSet {
    Regex("[\\p{IsHan}]{2,}|[A-Za-z]{2,}|\\d{2,}")
        .findAll(lowercase())
        .map { it.value }
        .forEach { segment ->
            if (segment.all { it.isHanScript() }) {
                segment.windowed(size = 2, step = 1, partialWindows = false)
                    .filterNot(::isGenericLearningKeyword)
                    .forEach(::add)
            } else if (!isGenericLearningKeyword(segment)) {
                add(segment)
            }
        }
}

private fun Char.isHanScript(): Boolean = Character.UnicodeScript.of(this.code) == Character.UnicodeScript.HAN

private fun isGenericLearningKeyword(keyword: String): Boolean = keyword in setOf(
    "支付", "付款", "收款", "订单", "交易", "账单", "金额", "实付", "商户", "商品", "服务", "成功", "时间",
    "the", "and", "for", "from", "with", "order", "payment", "transaction"
)

internal fun String.hasEnoughLearningKeywords(): Boolean = toLearningKeywords().size >= 2

internal data class PersonalCategoryMemoryMatch(
    val choice: CategoryChoice,
    val memory: PersonalCategoryMemoryEntity,
    val matchedKeywords: Set<String>
)

/**
 * 同一商户下至少两个关键词重合即可成为候选；只有分类唯一胜出时才自动应用。
 * 这是“先宽松命中、再处理明显冲突”，而非旧的商户+全文 OCR 精确等值比较。
 */
internal fun resolvePersonalCategoryMemory(
    semantic: String,
    memories: List<PersonalCategoryMemoryEntity>
): PersonalCategoryMemoryMatch? {
    val incomingKeywords = semantic.toLearningKeywords()
    if (incomingKeywords.size < 2) {
        val active = memories.filter { it.enabled }
        val merchant = active.map { it.normalizedMerchant }.distinct().singleOrNull() ?: return null
        if (!com.nanzhufeng.expensecapture.data.screenshot.ScreenshotMerchantTextRoleClassifier.canBecomeMerchant(merchant)) return null
        val choice = active.map { CategoryCatalog.normalizeStoredChoice(it.l1Category, it.l2Category) }.distinct().singleOrNull()
            ?.takeUnless { it.l1 == L1Category.OTHER_ABNORMAL } ?: return null
        val latest = active.maxWithOrNull(compareBy<PersonalCategoryMemoryEntity> { it.pinned }.thenBy { it.updatedAt }) ?: return null
        return PersonalCategoryMemoryMatch(choice, latest, emptySet())
    }
    val candidates = memories.filter { it.enabled }.mapNotNull { memory ->
        val overlap = incomingKeywords.intersect(memory.productFingerprint.toLearningKeywords())
        if (overlap.size < 2) return@mapNotNull null
        val choice = CategoryCatalog.normalizeStoredChoice(memory.l1Category, memory.l2Category)
        PersonalCategoryMemoryMatch(choice, memory, overlap)
    }
    if (candidates.isEmpty()) return null
    val grouped = candidates.groupBy(PersonalCategoryMemoryMatch::choice)
    val ranked = grouped.entries.sortedWith(
        compareByDescending<Map.Entry<CategoryChoice, List<PersonalCategoryMemoryMatch>>> { entry -> entry.value.size }
            .thenByDescending { entry -> entry.value.maxOf { it.matchedKeywords.size } }
    )
    val winner = ranked.first()
    val runnerUp = ranked.getOrNull(1)
    if (runnerUp != null && runnerUp.value.size == winner.value.size &&
        runnerUp.value.maxOf { it.matchedKeywords.size } == winner.value.maxOf { it.matchedKeywords.size }
    ) return null
    return winner.value.maxWithOrNull(
        compareBy<PersonalCategoryMemoryMatch> { it.memory.pinned }
            .thenBy { it.matchedKeywords.size }
            .thenBy { it.memory.updatedAt }
    )
}


internal data class PersonalCategoryPreference(val choice: com.nanzhufeng.expensecapture.domain.model.CategoryChoice, val memoryId: Long? = null)

/**
 * 商户是分类学习的主键，但订单页常把同一商户追加分店、活动或履约文字。
 * 先保留精确商户；精确不存在时，只接受唯一一条包含关系明确的商户主名称，避免把相近店铺混为一谈。
 */
internal fun resolveLearningMerchantIdentity(
    incomingMerchant: String,
    learningEvents: List<CorrectionLearningEventEntity>,
    merchantAliases: Collection<String> = emptyList()
): String? {
    return resolveLearningMerchantIdentity(
        incomingMerchant,
        learningEvents
        .filter { it.status !in setOf("SUPERSEDED", "LOCAL_MEMORY_DISABLED") }
        .map(CorrectionLearningEventEntity::normalizedMerchant),
        merchantAliases
    )
}

/** 所有学习入口共用这一身份解析，不能有规则仍偷偷退回完全一致匹配。 */
internal fun resolveLearningMerchantIdentity(
    incomingMerchant: String,
    candidateMerchants: Collection<String>,
    merchantAliases: Collection<String> = emptyList()
): String? {
    val merchants = candidateMerchants.filter(String::isNotBlank).distinct()
    val observedNames = (listOf(incomingMerchant) + merchantAliases)
        .map(MerchantNormalizer::normalize)
        .filter(String::isNotBlank)
        .distinct()
    merchants.firstOrNull { MerchantNormalizer.normalize(it) in observedNames }?.let { return it }
    return merchants.filter { candidate ->
        val normalizedCandidate = MerchantNormalizer.normalize(candidate)
        observedNames.any { observed -> sameMerchantStem(observed, normalizedCandidate) }
    }.singleOrNull()
}

internal fun sameMerchantStem(left: String, right: String): Boolean {
    val normalizedLeft = left.lowercase().filter { it.isLetterOrDigit() }
    val normalizedRight = right.lowercase().filter { it.isLetterOrDigit() }
    return normalizedLeft.length >= 4 && normalizedRight.length >= 4 &&
        (normalizedLeft.contains(normalizedRight) || normalizedRight.contains(normalizedLeft))
}

internal fun matchingLearningRules(
    incomingMerchant: String,
    rules: List<PersonalCategoryRuleEntity>,
    merchantAliases: Collection<String> = emptyList()
): List<PersonalCategoryRuleEntity> {
    val merchant = resolveLearningMerchantIdentity(
        incomingMerchant,
        rules.map(PersonalCategoryRuleEntity::normalizedMerchant),
        merchantAliases
    )
        ?: return emptyList()
    return rules.filter { rule ->
        rule.normalizedMerchant == merchant && rule.enabled && rule.status == "ACTIVE"
    }
}

/** 截图裁决与最终持久化共用同一个本地偏好查询，缺商品明细不等于没有修正历史。 */
internal suspend fun resolvePersonalCategoryPreference(
    event: com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent,
    dao: CorrectionLearningDao,
    knownEvents: List<CorrectionLearningEventEntity>? = null,
    categoryCatalog: com.nanzhufeng.expensecapture.domain.model.CategoryRuntimeCatalog? = null,
    currentExpenseCategory: (suspend (Long) -> CategoryChoice?)? = null
): PersonalCategoryPreference? {
    val learningEvents = knownEvents ?: dao.listAllEvents()
    val remarkMatch = resolveRemarkCategoryEvidence(event, learningEvents, categoryCatalog)
    if (remarkMatch.matched) return remarkMatch.choice?.let { PersonalCategoryPreference(it) }
    val merchant = event.normalizedMerchant
    if (!com.nanzhufeng.expensecapture.data.screenshot.ScreenshotMerchantTextRoleClassifier.canBecomeMerchant(merchant)) return null
    fun current(choice: CategoryChoice): CategoryChoice? = if (categoryCatalog != null && choice.l1 != L1Category.INCOME)
        categoryCatalog.canonicalChoice(choice) else CategoryCatalog.normalizeStoredChoice(choice.l1, choice.l2)
    val learningMerchant = resolveLearningMerchantIdentity(merchant, learningEvents, event.merchantAliases) ?: return null
    // 交易对象仅辅助有备注语义的近似匹配，不能单独覆盖当前备注。
    val latestByExpense = learningEvents.groupBy { it.expenseId }.mapValues { (_, revisions) -> revisions.maxBy { it.revision } }
    val semantic = (event.userRemark ?: event.ledgerNote).toExternalProductSemantic().toFingerprint()
    if (!semantic.hasEnoughLearningKeywords()) return null
    val authored = mutableListOf<PersonalCategoryMemoryEntity>()
    val byId = learningEvents.associateBy { it.id }
    for (memory in dao.activeMemoriesForMerchant(learningMerchant)) {
        val source = byId[memory.eventId]
        if (source != null && latestByExpense[source.expenseId]?.id != source.id) continue
        if (source == null && currentExpenseCategory != null) continue // 无原始来源的缓存不能自动覆盖账单。
        if (source?.status in setOf("SUPERSEDED", "LOCAL_MEMORY_DISABLED")) continue
        val projected = projectPersonalMemoryFromSource(memory, source)
        val activeChoice = current(CategoryChoice(projected.l1Category, projected.l2Category)) ?: continue
        if (source?.decisionSource == "HISTORICAL_BACKFILL" && currentExpenseCategory != null) {
            val saved = currentExpenseCategory(memory.expenseId)
            if (saved != null && current(saved) != current(CategoryChoice(projected.l1Category, projected.l2Category))) continue
        }
        authored += projected.copy(l1Category = activeChoice.l1, l2Category = activeChoice.l2)
    }
    resolvePersonalCategoryMemory(semantic, authored)?.let {
        return PersonalCategoryPreference(it.choice, it.memory.id)
    }
    return null
}


/** 收支方向只复用同一商户、相同原类型且商品语义相符的人工修正，不作商户级兜底。 */
internal suspend fun resolvePersonalEventTypePreference(
    event: com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent,
    dao: CorrectionLearningDao,
    knownEvents: List<CorrectionLearningEventEntity>? = null
): com.nanzhufeng.expensecapture.domain.model.EventType? {
    val events = (knownEvents ?: dao.listAllEvents()).filter {
        it.status !in setOf("SUPERSEDED", "LOCAL_MEMORY_DISABLED") &&
            it.originalEventType != null && it.correctedEventType != null &&
            it.originalEventType != it.correctedEventType &&
            it.correctedEventType != com.nanzhufeng.expensecapture.domain.model.EventType.ABNORMAL
    }
    val merchant = resolveLearningMerchantIdentity(event.normalizedMerchant, events, event.merchantAliases) ?: return null
    val incomingSemantic = event.ledgerNote.ifBlank { event.userRemark.orEmpty() }
    val keywords = incomingSemantic.toLearningKeywords()
    if (keywords.size < 2) return null
    val matches = events.filter {
        it.normalizedMerchant == merchant &&
            (event.eventType == it.originalEventType || event.eventType == com.nanzhufeng.expensecapture.domain.model.EventType.ABNORMAL)
    }.mapNotNull { correction ->
        if (!compatibleTypeLearningSemantics(incomingSemantic, correction.safeProductSemantic)) return@mapNotNull null
        val overlap = keywords.intersect(correction.safeProductSemantic.toLearningKeywords()).size
        if (overlap < 2) null else correction to overlap
    }
    val bestScore = matches.maxOfOrNull { it.second } ?: return null
    return matches.filter { it.second == bestScore }.mapNotNull { it.first.correctedEventType }.distinct().singleOrNull()
}

/** 这些词只用于排除交易场景冲突，永不直接生成收支类型。 */
internal fun compatibleTypeLearningSemantics(incoming: String, learned: String): Boolean {
    return typeLearningMarkers(incoming) == typeLearningMarkers(learned)
}

private val TYPE_LEARNING_MARKERS = listOf(
    listOf("退款", "退回", "退货", "返款", "refund"),
    listOf("还款", "偿还", "repayment"),
    listOf("转账", "充值", "储值", "储蓄", "礼品卡", "gift card"),
    listOf("工资", "薪资", "奖金", "salary")
)
private fun typeLearningMarkers(text: String) = TYPE_LEARNING_MARKERS.indices.filter { index ->
    TYPE_LEARNING_MARKERS[index].any { text.contains(it, ignoreCase = true) }
}.toSet()
internal fun typeLearningMarkerScore(text: String): Int = typeLearningMarkers(text).size

/** 派生缓存不能覆盖未被迁移改写的原始修正事实；保留旗标、来源和权重。 */
internal fun projectPersonalMemoryFromSource(memory: PersonalCategoryMemoryEntity, source: CorrectionLearningEventEntity?): PersonalCategoryMemoryEntity =
    if (source == null) memory else memory.copy(l1Category = source.correctedL1, l2Category = source.correctedL2)

internal fun projectPersonalRulesFromSources(
    rules: List<PersonalCategoryRuleEntity>, sources: List<com.nanzhufeng.expensecapture.data.db.LedgerLearningCorrectionEntity>,
    currentEvents: List<CorrectionLearningEventEntity> = emptyList()
): List<PersonalCategoryRuleEntity> {
    val legacyById = sources.associateBy { it.id }
    val currentById = currentEvents.associateBy { it.id }
    return rules.mapNotNull { rule ->
        val legacyIds = com.nanzhufeng.expensecapture.domain.ledger.RuleCorrectionSources.legacyCandidates(rule.sourceCorrectionIds).orEmpty().distinct()
        val modernIds = com.nanzhufeng.expensecapture.domain.ledger.RuleCorrectionSources.eventCandidates(rule.sourceCorrectionIds).orEmpty().distinct()
        if (legacyIds.isEmpty() && modernIds.isEmpty()) return@mapNotNull null
        val candidates = mutableListOf<CategoryChoice>()
        val legacy = legacyIds.mapNotNull(legacyById::get)
        if (legacyIds.isNotEmpty() && legacy.size == legacyIds.size && legacy.all { it.normalizedMerchant == rule.normalizedMerchant && it.createdAt <= rule.createdAt })
            legacy.last().let { candidates += CategoryChoice(it.correctedL1, it.correctedL2) }
        val modern = modernIds.mapNotNull(currentById::get)
        if (modernIds.isNotEmpty() && modern.size == modernIds.size && modern.all { it.normalizedMerchant == rule.normalizedMerchant && it.createdAt <= rule.createdAt }) {
            if (modern.any { it.status in setOf("SUPERSEDED", "LOCAL_MEMORY_DISABLED") }) return@mapNotNull null
            modern.last().let { candidates += CategoryChoice(it.correctedL1, it.correctedL2) }
        }
        // 两套表的数字ID会重合；缺来源或候选目标冲突时不猜测规则归属。
        val choice = candidates.distinct().singleOrNull() ?: return@mapNotNull null
        rule.copy(l1Category = choice.l1, l2Category = choice.l2)
    }
}
