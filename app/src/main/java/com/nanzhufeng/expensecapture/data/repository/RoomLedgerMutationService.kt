package com.nanzhufeng.expensecapture.data.repository

import com.nanzhufeng.expensecapture.data.backup.LedgerMutationGate
import com.nanzhufeng.expensecapture.data.db.ExpenseDao
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.db.MerchantCategoryWeightEntity
import com.nanzhufeng.expensecapture.data.db.MerchantLearningDao
import com.nanzhufeng.expensecapture.data.db.MerchantProfileEntity
import com.nanzhufeng.expensecapture.data.db.LedgerLearningDao
import com.nanzhufeng.expensecapture.data.db.PersonalCategoryRuleEntity
import com.nanzhufeng.expensecapture.data.db.CorrectionLearningDao
import com.nanzhufeng.expensecapture.data.db.RateSource
import com.nanzhufeng.expensecapture.data.db.RateStatus
import com.nanzhufeng.expensecapture.data.db.SubscriptionDao
import com.nanzhufeng.expensecapture.data.db.SubscriptionOccurrenceEntity
import com.nanzhufeng.expensecapture.data.evidence.DetachedEvidenceLinks
import com.nanzhufeng.expensecapture.data.exchangerate.ExpenseRateSnapshotPreparer
import com.nanzhufeng.expensecapture.domain.engine.ClassificationEngine
import com.nanzhufeng.expensecapture.domain.engine.MerchantNormalizer
import com.nanzhufeng.expensecapture.domain.ledger.mutation.AutomaticEventPolicy
import com.nanzhufeng.expensecapture.domain.ledger.mutation.ExpenseEditorDraft
import com.nanzhufeng.expensecapture.domain.ledger.mutation.ImageImportMutationResult
import com.nanzhufeng.expensecapture.domain.ledger.mutation.ImportedExpenseDraft
import com.nanzhufeng.expensecapture.domain.ledger.mutation.LedgerMutationResult
import com.nanzhufeng.expensecapture.domain.ledger.mutation.LedgerMutationService
import com.nanzhufeng.expensecapture.domain.ledger.mutation.SubscriptionOccurrenceDraft
import com.nanzhufeng.expensecapture.domain.ledger.mutation.imageImportMutationEventKey
import com.nanzhufeng.expensecapture.domain.model.CategoryCatalog
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import com.nanzhufeng.expensecapture.domain.model.SourceType
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale
import kotlin.math.abs

interface LedgerTransactionRunner {
    suspend fun <T> run(block: suspend () -> T): T
}

class RoomLedgerMutationService(
    private val expenseDao: ExpenseDao,
    private val merchantLearningDao: MerchantLearningDao,
    private val subscriptionDao: SubscriptionDao,
    private val transactionRunner: LedgerTransactionRunner,
    private val detachDeletedEvidence: suspend (Long) -> DetachedEvidenceLinks,
    private val rateSnapshots: ExpenseRateSnapshotPreparer,
    private val ledgerLearningDao: LedgerLearningDao? = null,
    private val correctionLearningDao: CorrectionLearningDao? = null,
    private val correctionLearningWriter: CorrectionLearningWriter = NoopCorrectionLearningWriter,
    private val correctionLearningRecorder: LedgerCorrectionLearningRecorder = NoopLedgerCorrectionLearningRecorder,
    private val onAutomaticCorrectionRecorded: () -> Unit = {},
    private val mutationGate: LedgerMutationGate = LedgerMutationGate(),
    private val nowMillis: () -> Long = System::currentTimeMillis
) : LedgerMutationService {
    override suspend fun saveEditorDraft(draft: ExpenseEditorDraft): LedgerMutationResult =
        mutationGate.withWritePermit {
            if (draft.expenseId == null) createManual(draft) else updateExisting(draft)
        }

    override suspend fun duplicate(expenseId: Long): LedgerMutationResult = mutationGate.withWritePermit {
        val current = expenseDao.findById(expenseId)
            ?: return@withWritePermit LedgerMutationResult.Rejected("流水不存在或已删除")
        val now = nowMillis()
        val insertedId = persistWithRateSnapshot(
            current.copy(
                id = 0,
                timestamp = now,
                dedupGroupId = "${current.dedupGroupId}:copy:$now",
                createdAt = now,
                updatedAt = now
            ),
            previous = current
        )
        LedgerMutationResult.Created(insertedId)
    }

    override suspend fun markFullRefund(expenseId: Long): LedgerMutationResult = mutationGate.withWritePermit {
        val current = expenseDao.findById(expenseId)
            ?: return@withWritePermit LedgerMutationResult.Rejected("流水不存在或已删除")
        val now = nowMillis()
        persistWithRateSnapshot(
            current.copy(
                refundAmount = current.amount.coerceAtLeast(0.0),
                refundNote = appendRefundNote(current.refundNote, "全额退款：手动标记"),
                refundUpdatedAt = now,
                userCorrected = true,
                updatedAt = now
            ),
            previous = current
        )
        LedgerMutationResult.Updated(expenseId)
    }

    override suspend fun delete(expenseId: Long): LedgerMutationResult = mutationGate.withWritePermit {
        val current = expenseDao.findById(expenseId)
            ?: return@withWritePermit LedgerMutationResult.Rejected("流水不存在或已删除")
        transactionRunner.run {
            val detached = detachDeletedEvidence(expenseId)
            expenseDao.delete(current)
            LedgerMutationResult.Deleted(
                expenseId = expenseId,
                detachedScreenshotCount = detached.screenshotCount,
                detachedNotificationCount = detached.notificationCount
            )
        }
    }

    override suspend fun correctCategory(
        expenseId: Long,
        category: L1Category
    ): LedgerMutationResult = mutationGate.withWritePermit {
        val expense = expenseDao.findById(expenseId)
            ?: return@withWritePermit LedgerMutationResult.Rejected("流水不存在或已删除")
        var recordedLearning = false
        val result = transactionRunner.run {
            val currentWeights = merchantLearningDao.weightsForMerchant(expense.normalizedMerchant)
                .associate { it.l1Category to it.weight }
            val updatedWeights = ClassificationEngine.applyCorrection(currentWeights, category)
            val currentProfile = merchantLearningDao.profileForMerchant(expense.normalizedMerchant)
            val consistentCorrections = if (currentProfile?.preferredCategory == category) {
                currentProfile.consistentCorrections + 1
            } else {
                1
            }
            val now = nowMillis()
            merchantLearningDao.upsertWeights(
                updatedWeights.map { (l1Category, weight) ->
                    MerchantCategoryWeightEntity(
                        normalizedMerchant = expense.normalizedMerchant,
                        l1Category = l1Category,
                        weight = weight,
                        lastUpdated = now
                    )
                }
            )
            merchantLearningDao.upsertProfile(
                MerchantProfileEntity(
                    normalizedMerchant = expense.normalizedMerchant,
                    merchant = expense.merchant,
                    preferredCategory = category,
                    lastUpdated = now,
                    totalCorrections = (currentProfile?.totalCorrections ?: 0) + 1,
                    consistentCorrections = consistentCorrections
                )
            )
            val corrected = expense.copy(
                    l1Category = category,
                    l2Category = CategoryCatalog.defaultL2(category),
                    userCorrected = true,
                    updatedAt = now
                )
            persistWithRateSnapshot(corrected, previous = expense)
            recordedLearning = correctionLearningWriter.recordSavedAutomaticCorrection(expense, corrected)
            recordedLearning = correctionLearningRecorder.recordFirstAutomaticCorrection(expense, corrected) || recordedLearning
            LedgerMutationResult.Updated(expenseId)
        }
        if (recordedLearning) onAutomaticCorrectionRecorded()
        result
    }

    override suspend fun recordAutomaticEvent(
        event: ParsedExpenseEvent,
        policy: AutomaticEventPolicy
    ): LedgerMutationResult = mutationGate.withWritePermit {
        val categorized = applyPersonalCategoryIfEligible(event)
        val categorizedEvent = categorized.event
        if (policy != AutomaticEventPolicy.PROVEN_DISTINCT_ORDER) {
            val window = when (policy) {
                AutomaticEventPolicy.STANDARD_WINDOW -> DEDUP_WINDOW_MS
                AutomaticEventPolicy.SCREENSHOT_WINDOW -> SCREENSHOT_DEDUP_WINDOW_MS
                AutomaticEventPolicy.SCREENSHOT_ORDER_TIME -> EXPLICIT_ORDER_TIME_WINDOW_MS
                AutomaticEventPolicy.PROVEN_DISTINCT_ORDER -> error("已处理的订单策略")
            }
            val existing = expenseDao.findSimilar(
                normalizedMerchant = categorizedEvent.normalizedMerchant,
                minAmount = categorizedEvent.amount - AMOUNT_TOLERANCE,
                maxAmount = categorizedEvent.amount + AMOUNT_TOLERANCE,
                start = categorizedEvent.timestamp - window,
                end = categorizedEvent.timestamp + window,
                eventType = categorizedEvent.eventType
            )
            if (existing != null) return@withWritePermit LedgerMutationResult.Duplicate(existing.id)
            if (policy == AutomaticEventPolicy.SCREENSHOT_ORDER_TIME) {
                val amountTimeMatches = expenseDao.findUncorrectedAmountTimeCandidates(
                    minAmount = categorizedEvent.amount - AMOUNT_TOLERANCE,
                    maxAmount = categorizedEvent.amount + AMOUNT_TOLERANCE,
                    start = categorizedEvent.timestamp - EXPLICIT_ORDER_TIME_WINDOW_MS,
                    end = categorizedEvent.timestamp + EXPLICIT_ORDER_TIME_WINDOW_MS,
                    targetTimestamp = categorizedEvent.timestamp
                )
                if (amountTimeMatches.size == 1) {
                    val current = amountTimeMatches.single()
                    persistWithRateSnapshot(
                        current.copy(
                            amount = categorizedEvent.amount,
                            merchant = categorizedEvent.merchant,
                            normalizedMerchant = categorizedEvent.normalizedMerchant,
                            rawText = categorizedEvent.ledgerNote,
                            l1Category = categorizedEvent.l1Category,
                            l2Category = categorizedEvent.l2Category,
                            region = categorizedEvent.region,
                            source = categorizedEvent.sourceType,
                            confidence = categorizedEvent.confidence,
                            eventType = categorizedEvent.eventType,
                            includedInSpending = categorizedEvent.eventType.includedInSpending,
                            timestamp = categorizedEvent.timestamp,
                            dedupGroupId = buildDedupGroupId(categorizedEvent),
                            decisionSource = categorized.decisionSource,
                            appliedRuleId = categorized.appliedRuleId,
                            appliedMemoryId = categorized.appliedMemoryId,
                            updatedAt = nowMillis()
                        ),
                        previous = current
                    )
                    return@withWritePermit LedgerMutationResult.Updated(current.id)
                }
                if (amountTimeMatches.size > 1) {
                    return@withWritePermit LedgerMutationResult.Rejected(
                        "相同金额和支付时间附近存在多条图片流水，需要人工确认"
                    )
                }
            }
        }
        val discriminator = if (policy == AutomaticEventPolicy.PROVEN_DISTINCT_ORDER) {
            "screenshot:${categorizedEvent.rawText.hashCode()}"
        } else {
            null
        }
        val insertedId = persistWithRateSnapshot(categorized.event.toExpenseEntity(
            dedupDiscriminator = discriminator,
            decisionSource = categorized.decisionSource,
            appliedRuleId = categorized.appliedRuleId,
            appliedMemoryId = categorized.appliedMemoryId
        ))
        LedgerMutationResult.Created(insertedId)
    }

    override suspend fun repairAutomaticExpense(
        expenseId: Long,
        event: ParsedExpenseEvent
    ): LedgerMutationResult = mutationGate.withWritePermit {
        val current = expenseDao.findById(expenseId)
            ?: return@withWritePermit LedgerMutationResult.Rejected("关联流水不存在或已删除")
        if (current.userCorrected) {
            return@withWritePermit LedgerMutationResult.Rejected("流水已由用户修改，不能自动覆盖")
        }
        val now = nowMillis()
        persistWithRateSnapshot(
            current.copy(
                amount = event.amount,
                merchant = event.merchant,
                normalizedMerchant = event.normalizedMerchant,
                rawText = event.ledgerNote,
                l1Category = event.l1Category,
                l2Category = event.l2Category,
                region = event.region,
                source = event.sourceType,
                confidence = event.confidence,
                eventType = event.eventType,
                includedInSpending = event.eventType.includedInSpending,
                timestamp = event.timestamp,
                dedupGroupId = buildDedupGroupId(event),
                updatedAt = now
            ),
            previous = current
        )
        LedgerMutationResult.Updated(expenseId)
    }

    override suspend fun applyImportedRefund(draft: ImportedExpenseDraft): LedgerMutationResult =
        mutationGate.withWritePermit { applyImportedRefundInsideGate(draft) }

    override suspend fun importReviewedRows(
        rows: List<ImportedExpenseDraft>
    ): List<LedgerMutationResult> = mutationGate.withWritePermit {
        rows.map { row ->
            if (row.eventType == EventType.REFUND) {
                applyImportedRefundInsideGate(row)
            } else {
                val duplicate = expenseDao.findByDedupGroupId(row.dedupGroupId)
                if (duplicate != null) {
                    LedgerMutationResult.Duplicate(duplicate.id)
                } else {
                    LedgerMutationResult.Created(persistWithRateSnapshot(row.toExpenseEntity()))
                }
            }
        }
    }

    override suspend fun replaceReviewedImageMonths(
        events: List<ParsedExpenseEvent>,
        monthKeys: Set<String>
    ): ImageImportMutationResult {
        require(events.isNotEmpty()) { "没有可替换的图片明细" }
        require(events.all { it.sourceType == SourceType.IMAGE }) { "月份替换只允许图片导入明细" }
        val zone = ZoneId.systemDefault()
        val eventsByMonth = events.groupBy { event -> event.monthKey(zone) }
        require(eventsByMonth.keys == monthKeys) { "只有完成月总额和条数对账的月份才能替换旧数据" }

        return mutationGate.withWritePermit {
            transactionRunner.run {
                var removedCount = 0
                var insertedCount = 0
                var preservedCorrectedCount = 0
                val insertedEventKeys = mutableListOf<String>()
                eventsByMonth.toSortedMap().forEach { (monthKey, monthEvents) ->
                    val month = YearMonth.parse(monthKey)
                    val start = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
                    val end = month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
                    val protectedRows = expenseDao
                        .listBySourceAndPeriod(SourceType.IMAGE, start, end)
                        .filter(ExpenseEntity::userCorrected)
                    preservedCorrectedCount += protectedRows.size
                    removedCount += expenseDao.deleteUncorrectedBySourceAndPeriod(SourceType.IMAGE, start, end)
                    monthEvents
                        .distinctBy(::imageImportMutationEventKey)
                        .filterNot { event -> protectedRows.any { protected -> protected.matches(event) } }
                        .forEach { event ->
                            val categorized = applyPersonalCategoryIfEligible(event)
                            persistWithRateSnapshot(categorized.event.toExpenseEntity(
                                decisionSource = categorized.decisionSource,
                                appliedRuleId = categorized.appliedRuleId,
                                appliedMemoryId = categorized.appliedMemoryId
                            ))
                            insertedCount++
                            insertedEventKeys += imageImportMutationEventKey(event)
                        }
                }
                ImageImportMutationResult(
                    insertedCount = insertedCount,
                    removedCount = removedCount,
                    preservedCorrectedCount = preservedCorrectedCount,
                    insertedEventKeys = insertedEventKeys
                )
            }
        }
    }

    override suspend fun replaceReviewedImageDays(
        events: List<ParsedExpenseEvent>,
        dayKeys: Set<String>
    ): ImageImportMutationResult {
        require(events.isNotEmpty()) { "没有可替换的图片明细" }
        require(events.all { it.sourceType == SourceType.IMAGE }) { "逐日替换只允许图片导入明细" }
        val zone = ZoneId.systemDefault()
        val eventsByDay = events.groupBy { event ->
            Instant.ofEpochMilli(event.timestamp).atZone(zone).toLocalDate().toString()
        }
        require(eventsByDay.keys == dayKeys) { "只有完成逐日原账对账的日期才能替换旧数据" }

        return mutationGate.withWritePermit {
            transactionRunner.run {
                var removedCount = 0
                var insertedCount = 0
                var preservedCorrectedCount = 0
                val insertedEventKeys = mutableListOf<String>()
                eventsByDay.toSortedMap().forEach { (dayKey, dayEvents) ->
                    val day = LocalDate.parse(dayKey)
                    val start = day.atStartOfDay(zone).toInstant().toEpochMilli()
                    val end = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
                    val protectedRows = expenseDao
                        .listBySourceAndPeriod(SourceType.IMAGE, start, end)
                        .filter(ExpenseEntity::userCorrected)
                    preservedCorrectedCount += protectedRows.size
                    removedCount += expenseDao.deleteUncorrectedBySourceAndPeriod(SourceType.IMAGE, start, end)
                    dayEvents
                        .distinctBy(::imageImportMutationEventKey)
                        .filterNot { event -> protectedRows.any { protected -> protected.matches(event) } }
                        .forEach { event ->
                            val categorized = applyPersonalCategoryIfEligible(event)
                            persistWithRateSnapshot(categorized.event.toExpenseEntity(
                                decisionSource = categorized.decisionSource,
                                appliedRuleId = categorized.appliedRuleId,
                                appliedMemoryId = categorized.appliedMemoryId
                            ))
                            insertedCount++
                            insertedEventKeys += imageImportMutationEventKey(event)
                        }
                }
                ImageImportMutationResult(
                    insertedCount = insertedCount,
                    removedCount = removedCount,
                    preservedCorrectedCount = preservedCorrectedCount,
                    insertedEventKeys = insertedEventKeys
                )
            }
        }
    }

    override suspend fun recordSubscriptionOccurrence(
        draft: SubscriptionOccurrenceDraft
    ): LedgerMutationResult = mutationGate.withWritePermit {
        transactionRunner.run {
            val occurrenceId = subscriptionDao.insertOccurrenceIgnore(
                SubscriptionOccurrenceEntity(
                    planId = draft.planId,
                    periodKey = draft.periodKey,
                    scheduledAt = draft.scheduledAt,
                    expenseId = 0L
                )
            )
            if (occurrenceId == -1L) {
                val existing = subscriptionDao.occurrencesForPlan(draft.planId)
                    .firstOrNull { it.periodKey == draft.periodKey }
                return@run if (existing?.expenseId != null && existing.expenseId > 0L) {
                    LedgerMutationResult.Duplicate(existing.expenseId)
                } else {
                    LedgerMutationResult.Rejected("订阅周期已占位但未关联流水")
                }
            }
            val expenseId = persistWithRateSnapshot(draft.toExpenseEntity())
            subscriptionDao.updateOccurrenceExpenseId(occurrenceId, expenseId)
            LedgerMutationResult.Created(expenseId)
        }
    }

    override suspend fun updateAutomaticRemarkIfUncorrected(
        expenseId: Long,
        remark: String
    ): LedgerMutationResult = mutationGate.withWritePermit {
        val current = expenseDao.findById(expenseId)
            ?: return@withWritePermit LedgerMutationResult.Rejected("流水不存在或已删除")
        if (current.userCorrected) {
            return@withWritePermit LedgerMutationResult.Rejected("流水已由用户修改，不能自动覆盖")
        }
        val changed = expenseDao.updateRawTextIfUncorrected(expenseId, remark, nowMillis())
        if (changed == 1) {
            LedgerMutationResult.Updated(expenseId)
        } else {
            LedgerMutationResult.Rejected("流水状态已变化，未覆盖自动备注")
        }
    }

    private suspend fun createManual(draft: ExpenseEditorDraft): LedgerMutationResult {
        val now = nowMillis()
        val merchant = draft.merchant.trim()
            .ifBlank { draft.l2Category.trim() }
            .ifBlank { "手动消费" }
        val expenseId = persistWithRateSnapshot(
            ExpenseEntity(
                amount = draft.amount,
                merchant = merchant,
                normalizedMerchant = MerchantNormalizer.normalize(merchant),
                rawText = "",
                userRemark = draft.userRemark.trim(),
                l1Category = draft.l1Category,
                l2Category = draft.l2Category,
                region = draft.region,
                timestamp = draft.timestamp,
                source = draft.source,
                confidence = 1.0,
                userCorrected = true,
                eventType = draft.eventType,
                includedInSpending = draft.eventType.includedInSpending,
                dedupGroupId = "manual:${draft.timestamp}:$now",
                hiddenFromDefaultViews = draft.hiddenFromDefaultViews,
                createdAt = now,
                updatedAt = now
            )
        )
        return LedgerMutationResult.Created(expenseId)
    }

    private suspend fun updateExisting(draft: ExpenseEditorDraft): LedgerMutationResult {
        val expenseId = checkNotNull(draft.expenseId)
        val current = expenseDao.findById(expenseId)
            ?: return LedgerMutationResult.Rejected("流水不存在或已删除")
        val merchant = draft.merchant.trim()
            .ifBlank { draft.l2Category.trim() }
            .ifBlank { current.merchant }
        val saved = current.copy(
            amount = draft.amount,
            merchant = merchant,
            normalizedMerchant = MerchantNormalizer.normalize(merchant),
            userRemark = draft.userRemark.trim(),
            l1Category = draft.l1Category,
            l2Category = draft.l2Category,
            region = draft.region,
            timestamp = draft.timestamp,
            source = draft.source,
            confidence = 1.0,
            eventType = draft.eventType,
            includedInSpending = draft.eventType.includedInSpending,
            hiddenFromDefaultViews = draft.hiddenFromDefaultViews,
            userCorrected = true,
            updatedAt = nowMillis()
        )
        var recordedLearning = false
        val result = transactionRunner.run {
            persistWithRateSnapshot(saved, previous = current)
            recordedLearning = correctionLearningWriter.recordSavedAutomaticCorrection(current, saved)
            recordedLearning = correctionLearningRecorder.recordFirstAutomaticCorrection(current, saved) || recordedLearning
            LedgerMutationResult.Updated(expenseId)
        }
        if (recordedLearning) onAutomaticCorrectionRecorded()
        return result
    }

    private suspend fun applyImportedRefundInsideGate(
        draft: ImportedExpenseDraft
    ): LedgerMutationResult {
        val refundAmount = abs(draft.amount)
        if (refundAmount <= AMOUNT_TOLERANCE) {
            return LedgerMutationResult.Rejected("退款金额无效")
        }
        val target = expenseDao.findRefundTarget(
            l1Category = draft.l1Category,
            region = draft.region,
            normalizedMerchant = draft.normalizedMerchant,
            minAmount = refundAmount,
            start = draft.timestamp - REFUND_LOOKBACK_MS,
            end = draft.timestamp,
            eventType = EventType.EXPENSE
        ) ?: return LedgerMutationResult.Rejected("未找到可关联的原支出")
        val now = nowMillis()
        val mergedRefund = (target.refundAmount + refundAmount)
            .coerceAtMost(target.amount.coerceAtLeast(0.0))
        persistWithRateSnapshot(
            target.copy(
                refundAmount = mergedRefund,
                refundNote = appendRefundNote(
                    target.refundNote,
                    "退款 ${formatAmount(refundAmount)}：${draft.rawText.ifBlank { draft.merchant }}"
                ),
                refundUpdatedAt = now,
                userCorrected = true,
                updatedAt = now
            ),
            previous = target
        )
        return LedgerMutationResult.Updated(target.id)
    }

    private suspend fun applyPersonalCategoryIfEligible(event: ParsedExpenseEvent): PersonalCategoryApplication {
        if (event.sourceType in PERSONAL_CATEGORY_INELIGIBLE_SOURCES || event.normalizedMerchant.isBlank()) {
            return PersonalCategoryApplication(event)
        }
        val fingerprint = event.ledgerNote.toExternalProductSemantic().toFingerprint()
        if (fingerprint.isNotBlank() && !event.normalizedMerchant.isAggregateMerchant()) {
            val memories = correctionLearningDao?.activeSpecificMemories(event.normalizedMerchant, fingerprint).orEmpty()
            val choices = memories.map { memory -> CategoryCatalog.normalizeStoredChoice(memory.l1Category, memory.l2Category) }
                .distinct()
            if (choices.size == 1) {
                val memory = memories.first { CategoryCatalog.normalizeStoredChoice(it.l1Category, it.l2Category) == choices.single() }
                correctionLearningDao?.markMemoryApplied(memory.id, nowMillis())
                return PersonalCategoryApplication(
                    event = event.copy(l1Category = choices.single().l1, l2Category = choices.single().l2),
                    decisionSource = "PERSONAL_MEMORY",
                    appliedMemoryId = memory.id
                )
            }
        }
        val rules = ledgerLearningDao?.enabledRulesForMerchant(event.normalizedMerchant).orEmpty()
        val ruleHit = applyPersonalCategoryRuleHit(event, rules)
        return ruleHit?.let { hit ->
            ledgerLearningDao?.markRuleApplied(hit.rule.id, nowMillis())
            PersonalCategoryApplication(hit.event, decisionSource = "AI_PERSONAL_RULE", appliedRuleId = hit.rule.id)
        } ?: PersonalCategoryApplication(event)
    }

    private suspend fun persistWithRateSnapshot(
        entity: ExpenseEntity,
        previous: ExpenseEntity? = null
    ): Long = expenseDao.insert(rateSnapshots.prepare(entity, previous))

    private fun ParsedExpenseEvent.toExpenseEntity(
        dedupDiscriminator: String? = null,
        decisionSource: String = "AUTOMATIC",
        appliedRuleId: Long? = null,
        appliedMemoryId: Long? = null
    ): ExpenseEntity = ExpenseEntity(
        amount = amount,
        merchant = merchant,
        normalizedMerchant = normalizedMerchant,
        rawText = ledgerNote,
        l1Category = l1Category,
        l2Category = l2Category,
        region = region,
        timestamp = timestamp,
        source = sourceType,
        confidence = confidence,
        eventType = eventType,
        includedInSpending = includedInSpending,
        dedupGroupId = buildDedupGroupId(this, dedupDiscriminator),
        decisionSource = decisionSource,
        appliedRuleId = appliedRuleId,
        appliedMemoryId = appliedMemoryId
    )

    private fun ImportedExpenseDraft.toExpenseEntity(): ExpenseEntity = ExpenseEntity(
        amount = amount,
        refundAmount = refundAmount,
        refundNote = refundNote,
        refundUpdatedAt = refundUpdatedAt,
        merchant = merchant,
        normalizedMerchant = normalizedMerchant.ifBlank { MerchantNormalizer.normalize(merchant) },
        rawText = rawText,
        userRemark = userRemark,
        l1Category = l1Category,
        l2Category = l2Category,
        region = region,
        currencyCode = currencyCode,
        accountName = accountName,
        importEvidence = importEvidence,
        timestamp = timestamp,
        source = source,
        confidence = confidence,
        userCorrected = userCorrected,
        eventType = eventType,
        includedInSpending = includedInSpending,
        dedupGroupId = dedupGroupId,
        createdAt = createdAt,
        updatedAt = updatedAt,
        cnyRate = cnyRate,
        rateReferenceEpochDay = rateReferenceEpochDay,
        rateSource = rateSource?.let { runCatching { RateSource.valueOf(it) }.getOrNull() },
        rateStatus = rateStatus?.let { runCatching { RateStatus.valueOf(it) }.getOrNull() }
            ?: if (currencyCode == "CNY") RateStatus.RESOLVED else RateStatus.PENDING
    )

    private fun SubscriptionOccurrenceDraft.toExpenseEntity(): ExpenseEntity = ExpenseEntity(
        amount = amount,
        merchant = merchant,
        normalizedMerchant = normalizedMerchant,
        rawText = rawText,
        userRemark = userRemark,
        l1Category = l1Category,
        l2Category = l2Category,
        region = region,
        currencyCode = currencyCode,
        accountName = accountName,
        importEvidence = "subscription:$planKey:$periodKey",
        timestamp = scheduledAt,
        source = SourceType.SUBSCRIPTION_PLAN,
        confidence = 1.0,
        eventType = EventType.EXPENSE,
        includedInSpending = true,
        dedupGroupId = "subscription:$planKey:$periodKey"
    )

    private fun buildDedupGroupId(
        event: ParsedExpenseEvent,
        discriminator: String? = null
    ): String = buildList {
        add(event.sourceType.name)
        add(event.eventType.name)
        add(event.normalizedMerchant)
        add(formatAmount(event.amount))
        add((event.timestamp / DEDUP_WINDOW_MS).toString())
        discriminator?.let(::add)
    }.joinToString(":")

    private fun ParsedExpenseEvent.monthKey(zoneId: ZoneId): String {
        val date = Instant.ofEpochMilli(timestamp).atZone(zoneId).toLocalDate()
        return "%04d-%02d".format(Locale.US, date.year, date.monthValue)
    }

    private fun ExpenseEntity.matches(event: ParsedExpenseEvent): Boolean =
        normalizedMerchant == event.normalizedMerchant &&
            abs(amount - event.amount) <= AMOUNT_TOLERANCE &&
            abs(timestamp - event.timestamp) <= DEDUP_WINDOW_MS &&
            eventType == event.eventType

    private fun appendRefundNote(existing: String, next: String): String =
        if (existing.isBlank()) next else "$existing\n$next"

    private fun formatAmount(amount: Double): String = String.format(Locale.US, "%.2f", amount)

    private companion object {
        const val DEDUP_WINDOW_MS = 10 * 60 * 1000L
        const val SCREENSHOT_DEDUP_WINDOW_MS = 60 * 60 * 1000L
        const val EXPLICIT_ORDER_TIME_WINDOW_MS = 60 * 1000L
        const val AMOUNT_TOLERANCE = 0.01
        const val REFUND_LOOKBACK_MS = 180L * 24 * 60 * 60 * 1000
        const val REQUIRED_CONSISTENT_CORRECTIONS = 2
    }
}

/**
 * 个人规则只覆盖后续自动录入，并要求商户与商品语义同时唯一命中。
 * 提取为纯函数以锁定“学习规则 → 下一笔自动录入”的完整回归路径。
 */
internal data class PersonalCategoryApplication(
    val event: ParsedExpenseEvent,
    val decisionSource: String = "AUTOMATIC",
    val appliedRuleId: Long? = null,
    val appliedMemoryId: Long? = null
)

internal data class PersonalCategoryRuleHit(
    val event: ParsedExpenseEvent,
    val rule: PersonalCategoryRuleEntity
)

internal fun applyPersonalCategoryRules(
    event: ParsedExpenseEvent,
    rules: List<PersonalCategoryRuleEntity>
): ParsedExpenseEvent = applyPersonalCategoryRuleHit(event, rules)?.event ?: event

internal fun applyPersonalCategoryRuleHit(
    event: ParsedExpenseEvent,
    rules: List<PersonalCategoryRuleEntity>
): PersonalCategoryRuleHit? {
    if (event.sourceType in PERSONAL_CATEGORY_INELIGIBLE_SOURCES || event.normalizedMerchant.isBlank()) return null
    val semanticText = "${event.merchant} ${event.ledgerNote}".lowercase()
    val matching = rules.mapNotNull { rule ->
        val keywords = rule.requiredKeywords.split('\u001F').filter(String::isNotBlank)
        rule.takeIf { keywords.isNotEmpty() && keywords.all { keyword -> semanticText.contains(keyword.lowercase()) } }
            ?.let { matchingRule -> matchingRule to CategoryCatalog.normalizeStoredChoice(matchingRule.l1Category, matchingRule.l2Category) }
    }
    val matchingChoices = matching.map { (_, choice) -> choice }.distinct()
    // 商户本身不能再作为自动覆盖规则。多个个人规则相撞时宁可保持原裁决并进入既有可编辑链。
    val choice = matchingChoices.singleOrNull() ?: return null
    val rule = matching.firstOrNull { (_, current) -> current == choice }?.first ?: return null
    return PersonalCategoryRuleHit(event.copy(l1Category = choice.l1, l2Category = choice.l2), rule)
}

private val PERSONAL_CATEGORY_INELIGIBLE_SOURCES = setOf(SourceType.CSV, SourceType.XLSX, SourceType.MANUAL)
