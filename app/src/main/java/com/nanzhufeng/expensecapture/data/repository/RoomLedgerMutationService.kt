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
import com.nanzhufeng.expensecapture.domain.model.CategoryChoice
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import com.nanzhufeng.expensecapture.domain.model.SourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.NonCancellable
import com.nanzhufeng.expensecapture.domain.ledger.mutation.BatchCategoryResult
import kotlinx.coroutines.withContext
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
    private val personalMemoryEnabled: () -> Boolean = { true },
    private val correctionLearningWriter: CorrectionLearningWriter = NoopCorrectionLearningWriter,
    private val correctionLearningRecorder: LedgerCorrectionLearningRecorder = NoopLedgerCorrectionLearningRecorder,
    private val onAutomaticCorrectionRecorded: () -> Unit = {},
    /** 学习写入失败后立即调度本地恢复；绝不影响已保存的人工账单。 */
    private val onAutomaticCorrectionRecoveryNeeded: () -> Unit = {},
    private val mutationGate: LedgerMutationGate = LedgerMutationGate(),
    private val correctionScope: kotlinx.coroutines.CoroutineScope? = null,
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val categoryCatalogProvider: suspend () -> com.nanzhufeng.expensecapture.domain.model.CategoryRuntimeCatalog? = { null },
    private val categoryRecoveryUndoLog: com.nanzhufeng.expensecapture.data.recovery.CategoryRecoveryUndoLog? = null,
    private val onOneShotSourcesReconciled: (List<ExpenseEntity>, List<ExpenseEntity>, Int) -> Unit = { _, _, _ -> },
    private val auditOneShotSourcesWhenEmpty: () -> Boolean = { false }
) : LedgerMutationService {
    override suspend fun repairCategoryMigration(batch: com.nanzhufeng.expensecapture.domain.ledger.mutation.CategoryMigrationRecoveryBatch) = withContext(Dispatchers.IO) {
        mutationGate.withWritePermit {
            categoryRecoveryUndoLog?.let { com.nanzhufeng.expensecapture.data.recovery.VerifiedCategoryRecovery(expenseDao, transactionRunner, it).apply(batch) }
                ?: com.nanzhufeng.expensecapture.domain.ledger.mutation.CategoryMigrationRecoveryResult.Rejected("分类恢复未配置")
        }
    }
    override suspend fun undoCategoryMigrationRepair(batchId: String) = withContext(Dispatchers.IO) {
        mutationGate.withWritePermit {
            categoryRecoveryUndoLog?.let { com.nanzhufeng.expensecapture.data.recovery.VerifiedCategoryRecovery(expenseDao, transactionRunner, it).undo(batchId) }
                ?: com.nanzhufeng.expensecapture.domain.ledger.mutation.CategoryMigrationRecoveryResult.Rejected("分类恢复未配置")
        }
    }

    override suspend fun saveEditorDraft(draft: ExpenseEditorDraft): LedgerMutationResult =
        withContext(Dispatchers.IO) {
            mutationGate.withWritePermit {
                if (draft.expenseId == null) createManual(draft) else updateExisting(draft)
            }
        }

    override suspend fun changeCategories(expenseIds: Set<Long>, category: CategoryChoice): BatchCategoryResult =
        withContext(Dispatchers.IO) {
            if (expenseIds.isEmpty() || expenseIds.any { it <= 0 } || category.l2.isBlank() || category.l1 == L1Category.INCOME) {
                return@withContext BatchCategoryResult.Rejected("请选择流水和有效的支出分类")
            }
            mutationGate.withWritePermit {
                val catalog = categoryCatalogProvider()
                val target = catalog?.canonicalChoice(category) ?: if (catalog == null) {
                    CategoryCatalog.normalizeStoredChoice(category.l1, category.l2)
                } else return@withWritePermit BatchCategoryResult.Rejected("分类已变化或停用，请重新选择分类")
                val changes = mutableListOf<Pair<ExpenseEntity, ExpenseEntity>>()
                val result = transactionRunner.run {
                    val rows = expenseIds.map { expenseDao.findById(it) }
                    if (rows.any { it == null || it.eventType != EventType.EXPENSE }) {
                        return@run BatchCategoryResult.Rejected("部分流水已删除或收支类型已变化，请重新选择")
                    }
                    val now = nowMillis()
                    rows.filterNotNull().forEach { before ->
                        if (before.l1Category != target.l1 || before.l2Category != target.l2) {
                            val after = prepareCorrectionLearningRecovery(before, before.copy(
                                l1Category = target.l1, l2Category = target.l2,
                                userCorrected = true, updatedAt = now
                            ))
                            // Category-only writes retain the existing rate, amounts and evidence.
                            check(expenseDao.update(after) == 1) { "流水已变化，请重试" }
                            changes += before to after
                        }
                    }
                    BatchCategoryResult.Saved(changes.size)
                }
                if (result is BatchCategoryResult.Saved) dispatchCorrectionLearning(changes)
                result
            }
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
        val now = nowMillis()
        val correctedForLearning = prepareCorrectionLearningRecovery(expense, expense.copy(
            l1Category = category,
            l2Category = CategoryCatalog.defaultL2(category),
            userCorrected = true,
            updatedAt = now
        ))
        val result = transactionRunner.run {
            // 账单事实是第一阶段，旧商户权重和新修正学习都不可参与它的回滚边界。
            persistWithRateSnapshot(correctedForLearning, previous = expense)
            LedgerMutationResult.Updated(expenseId)
        }
        dispatchCorrectionLearning(listOf(expense to correctedForLearning))
        recordLegacyMerchantLearningAfterLedgerSave(expense, category, now)
        result
    }

    override suspend fun recordAutomaticEvent(
        event: ParsedExpenseEvent,
        policy: AutomaticEventPolicy
    ): LedgerMutationResult = mutationGate.withWritePermit {
        val catalog = categoryCatalogProvider()
        val savedChoice = CategoryChoice(event.l1Category, event.l2Category)
        val currentChoice = catalog?.canonicalChoice(savedChoice)
        val incomingChoice = currentChoice ?: if (catalog == null)
            CategoryCatalog.normalizeStoredChoice(savedChoice.l1, savedChoice.l2) else savedChoice
        val explicitFileImport = event.sourceType in setOf(SourceType.CSV, SourceType.XLSX)
        if (catalog != null && currentChoice == null && event.l1Category != L1Category.INCOME && !explicitFileImport) {
            return@withWritePermit LedgerMutationResult.Rejected("分类已变化或停用，请重新核对分类")
        }
        val categorized = applyPersonalCategoryIfEligible(event.copy(l2Category = currentChoice?.l2 ?: incomingChoice.l2), catalog)
        val finalChoice = catalog?.canonicalChoice(CategoryChoice(categorized.event.l1Category, categorized.event.l2Category))
        val categorizedEvent = categorized.event.copy(l2Category = finalChoice?.l2 ?: categorized.event.l2Category)
        if (policy != AutomaticEventPolicy.PROVEN_DISTINCT_ORDER && categorizedEvent.normalizedMerchant.isNotBlank()) {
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
                eventType = categorizedEvent.eventType,
                currencyCode = categorizedEvent.currencyCode
            )
            if (existing != null) return@withWritePermit LedgerMutationResult.Duplicate(existing.id)
            if (policy == AutomaticEventPolicy.SCREENSHOT_ORDER_TIME) {
                val amountTimeMatches = expenseDao.findUncorrectedAmountTimeCandidates(
                    minAmount = categorizedEvent.amount - AMOUNT_TOLERANCE,
                    maxAmount = categorizedEvent.amount + AMOUNT_TOLERANCE,
                    start = categorizedEvent.timestamp - EXPLICIT_ORDER_TIME_WINDOW_MS,
                    end = categorizedEvent.timestamp + EXPLICIT_ORDER_TIME_WINDOW_MS,
                    targetTimestamp = categorizedEvent.timestamp,
                    currencyCode = categorizedEvent.currencyCode,
                    eventType = categorizedEvent.eventType
                )
                if (amountTimeMatches.size == 1) {
                    val current = amountTimeMatches.single()
                    persistWithRateSnapshot(
                        current.copy(
                            amount = categorizedEvent.amount,
                            merchant = categorizedEvent.merchant,
                            normalizedMerchant = categorizedEvent.normalizedMerchant,
                            rawText = categorizedEvent.ledgerNote,
                            userRemark = categorizedEvent.userRemark ?: current.userRemark,
                            l1Category = categorizedEvent.l1Category,
                            l2Category = categorizedEvent.l2Category,
                            region = categorizedEvent.region,
                            currencyCode = categorizedEvent.currencyCode,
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

    override suspend fun reconcileOneShotCaptureSources(): Int = mutationGate.withWritePermit {
        if (expenseDao.pendingOneShotSourceReconciliationCount() == 0 && !auditOneShotSourcesWhenEmpty()) return@withWritePermit 0
        transactionRunner.run {
            val before = expenseDao.listAll()
            val count = expenseDao.reconcileOneShotCaptureSources(nowMillis())
            val after = expenseDao.listAll()
            com.nanzhufeng.expensecapture.data.recovery.CaptureSourceReconciliationReceipt.verify(before, after, count)
            onOneShotSourcesReconciled(before, after, count)
            count
        }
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
                userRemark = event.userRemark ?: current.userRemark,
                l1Category = event.l1Category,
                l2Category = event.l2Category,
                region = event.region,
                currencyCode = event.currencyCode,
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

    override suspend fun reconcileAutomaticCategory(
        expenseId: Long,
        category: CategoryChoice
    ): LedgerMutationResult = mutationGate.withWritePermit {
        val current = expenseDao.findById(expenseId)
            ?: return@withWritePermit LedgerMutationResult.Rejected("关联流水不存在或已删除")
        if (current.userCorrected) {
            return@withWritePermit LedgerMutationResult.Rejected("流水已由用户修改，不能自动覆盖")
        }
        if (current.l1Category == category.l1 && current.l2Category == category.l2) {
            return@withWritePermit LedgerMutationResult.Rejected("分类已经一致")
        }
        persistWithRateSnapshot(
            current.copy(
                l1Category = category.l1,
                l2Category = category.l2,
                decisionSource = "PERSONAL_LEARNING_RECONCILED",
                updatedAt = nowMillis()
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
        val catalog = categoryCatalogProvider()
        rows.map { original ->
            val saved = CategoryChoice(original.l1Category, original.l2Category)
            val current = if (catalog != null) catalog.canonicalChoice(saved) ?: saved
                else CategoryCatalog.normalizeStoredChoice(saved.l1, saved.l2)
            val row = original.copy(l1Category = current.l1, l2Category = current.l2)
            if (row.eventType == EventType.REFUND) {
                applyImportedRefundInsideGate(row)
            } else {
                val duplicate = expenseDao.findByDedupGroupId(row.dedupGroupId)
                if (duplicate != null) {
                    LedgerMutationResult.Duplicate(duplicate.id)
                } else {
                    LedgerMutationResult.Created(persistWithRateSnapshot(row.toExpenseEntity(), canonicalCategory = current))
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
        val saved = prepareCorrectionLearningRecovery(current, current.copy(
            amount = draft.amount,
            merchant = merchant,
            normalizedMerchant = MerchantNormalizer.normalize(merchant),
            userRemark = if (draft.userRemark.trim() == current.learningRemark()) current.userRemark else draft.userRemark.trim(),
            l1Category = draft.l1Category,
            l2Category = draft.l2Category,
            region = draft.region,
            currencyCode = if (draft.region != current.region) com.nanzhufeng.expensecapture.domain.finance.Money.currencyCode(draft.region) else current.currencyCode,
            timestamp = draft.timestamp,
            source = draft.source,
            confidence = 1.0,
            eventType = draft.eventType,
            includedInSpending = draft.eventType.includedInSpending,
            hiddenFromDefaultViews = draft.hiddenFromDefaultViews,
            userCorrected = true,
            updatedAt = nowMillis()
        ))
        val result = transactionRunner.run {
            persistWithRateSnapshot(saved, previous = current)
            LedgerMutationResult.Updated(expenseId)
        }
        dispatchCorrectionLearning(listOf(current to saved))
        return result
    }

    /** The committed ledger, not optional learning, is the editor completion boundary. */
    private suspend fun dispatchCorrectionLearning(changes: List<Pair<ExpenseEntity, ExpenseEntity>>) {
        val relevant = changes.filter { (before, after) -> requiresCorrectionLearning(before, after) }
        if (relevant.isEmpty()) return
        val scope = correctionScope
        if (scope == null) {
            relevant.forEach { (before, after) -> recordCorrectionLearningAfterLedgerSave(before, after) }
            return
        }
        scope.launch {
            try {
                mutationGate.withWritePermit {
                    relevant.forEach { (before, after) ->
                        transactionRunner.run {
                            val current = expenseDao.findById(after.id)
                            // A newer edit/delete must never receive an obsolete learning result.
                            if (current?.correctionLearningPending == true &&
                                current.updatedAt == after.updatedAt &&
                                current.l1Category == after.l1Category && current.l2Category == after.l2Category) {
                                recordCorrectionLearningAfterLedgerSave(before, after)
                            } else if (current?.correctionLearningPending == true) {
                                requestCorrectionLearningRecoverySafely()
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                requestCorrectionLearningRecoverySafely()
            }
        }
    }

    /**
     * 第一阶段只保存用户选择。对于自动流水的分类改正，同时保存恢复快照；第二阶段学习写入
     * 无论成功、失败或被系统中断，都不再能回滚这里已经落下的账单事实。
     */
    private fun prepareCorrectionLearningRecovery(
        before: ExpenseEntity,
        after: ExpenseEntity
    ): ExpenseEntity {
        if (!requiresCorrectionLearning(before, after)) return after
        val original = correctionLearningOrigin(before)
        // An uncommitted correction followed by a return to the original category is not learning.
        if (!requiresCorrectionLearning(original, after)) return after.copy(
            correctionLearningPending = false,
            correctionLearningOriginalL1 = null,
            correctionLearningOriginalL2 = "",
            correctionLearningOriginalSource = null,
            correctionLearningOriginalEventType = null,
            correctionLearningOriginalCurrencyCode = null,
            correctionLearningOriginalRemark = null
        )
        return after.copy(
            correctionLearningPending = true,
            correctionLearningOriginalL1 = original.l1Category,
            correctionLearningOriginalL2 = original.l2Category,
            correctionLearningOriginalSource = original.source,
            correctionLearningOriginalEventType = original.eventType,
            correctionLearningOriginalCurrencyCode = original.currencyCode,
            correctionLearningOriginalRemark = original.learningRemark()
        )
    }

    private fun correctionLearningOrigin(expense: ExpenseEntity): ExpenseEntity =
        if (expense.correctionLearningPending) expense.copy(
            l1Category = expense.correctionLearningOriginalL1 ?: expense.l1Category,
            l2Category = expense.correctionLearningOriginalL2,
            source = expense.correctionLearningOriginalSource ?: expense.source,
            eventType = expense.correctionLearningOriginalEventType ?: expense.eventType,
            currencyCode = expense.correctionLearningOriginalCurrencyCode ?: expense.currencyCode,
            userRemark = expense.correctionLearningOriginalRemark ?: expense.userRemark
        ) else expense

    private fun requiresCorrectionLearning(before: ExpenseEntity, after: ExpenseEntity): Boolean =
        before.id > 0 && before.source.isAutomaticLearningSource() &&
            (before.l1Category != after.l1Category || before.l2Category != after.l2Category || before.eventType != after.eventType || before.source != after.source || before.currencyCode != after.currencyCode || before.learningRemark() != after.learningRemark())

    /**
     * 第二阶段独立原子写入学习事实。失败时 pending 快照保留，回填 Worker 会用它恢复正确的
     * “原分类 → 用户分类”关系；不把失败、取消或 WorkManager 调度错误抛回编辑页。
     */
    private suspend fun recordCorrectionLearningAfterLedgerSave(
        before: ExpenseEntity,
        after: ExpenseEntity
    ) = withContext(NonCancellable) {
        val original = correctionLearningOrigin(before)
        if (!requiresCorrectionLearning(original, after)) return@withContext
        var eventRecorded = false
        var legacyRecorded = false
        try {
            transactionRunner.run {
                eventRecorded = correctionLearningWriter.recordSavedAutomaticCorrection(original, after)
                legacyRecorded = correctionLearningRecorder.recordFirstAutomaticCorrection(original, after)
                if (eventRecorded) {
                    expenseDao.clearCorrectionLearningRecovery(after.id)
                }
            }
        } catch (_: Exception) {
            // 第一阶段已经提交；保留 pending 快照并请求 Worker 恢复，不让 UI 把账单保存误报为失败。
            requestCorrectionLearningRecoverySafely()
            return@withContext
        }
        if (eventRecorded || legacyRecorded) {
            notifyAutomaticCorrectionRecordedSafely()
        }
        if (!eventRecorded) {
            // 写入器显式拒绝或暂时不可用时同样保持恢复快照，直到本地回填补齐事件。
            requestCorrectionLearningRecoverySafely()
        }
    }

    /** WorkManager 仅是唤醒器；它不可用时，账单上的 pending 快照仍会在下次启动时被扫描。 */
    private fun requestCorrectionLearningRecoverySafely() {
        runCatching(onAutomaticCorrectionRecoveryNeeded)
    }

    /** 学习事件已提交后，调度失败不能把成功的编辑反转成 UI 的“保存失败”。 */
    private fun notifyAutomaticCorrectionRecordedSafely() {
        runCatching(onAutomaticCorrectionRecorded)
    }

    /**
     * 旧商户权重只作为兼容信号。它不再是账单保存的前置条件；真正供截图录入使用的是
     * 上面的修正事件、本地记忆和 AI 规则。这里失败也不会影响已保存账单或新学习链路。
     */
    private suspend fun recordLegacyMerchantLearningAfterLedgerSave(
        expense: ExpenseEntity,
        category: L1Category,
        now: Long
    ) = withContext(NonCancellable) {
        runCatching {
            transactionRunner.run {
                val currentWeights = merchantLearningDao.weightsForMerchant(expense.normalizedMerchant)
                    .associate { it.l1Category to it.weight }
                val updatedWeights = ClassificationEngine.applyCorrection(currentWeights, category)
                val currentProfile = merchantLearningDao.profileForMerchant(expense.normalizedMerchant)
                val consistentCorrections = if (currentProfile?.preferredCategory == category) {
                    currentProfile.consistentCorrections + 1
                } else {
                    1
                }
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
            }
        }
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

    private suspend fun applyPersonalCategoryIfEligible(
        event: ParsedExpenseEvent,
        catalog: com.nanzhufeng.expensecapture.domain.model.CategoryRuntimeCatalog? = null
    ): PersonalCategoryApplication {
        if (event.manuallyConfirmed) return PersonalCategoryApplication(event, decisionSource = "MANUAL_CAPTURE_REVIEW")
        if (!personalMemoryEnabled() || event.sourceType in PERSONAL_CATEGORY_INELIGIBLE_SOURCES || event.normalizedMerchant.isBlank()) {
            return PersonalCategoryApplication(event)
        }
        val knownCorrections = correctionLearningDao?.listAllEvents().orEmpty()
        val learnedType = correctionLearningDao?.let { resolvePersonalEventTypePreference(event, it, knownCorrections) }
        val fields = correctionLearningDao?.let { resolvePersonalFieldPreference(event, it, knownCorrections) } ?: PersonalFieldPreference()
        val category = correctionLearningDao?.let { resolvePersonalCategoryPreference(event, it, knownCorrections, catalog) { id ->
            expenseDao.findById(id)?.let { row -> CategoryChoice(row.l1Category, row.l2Category) }
        } }?.let { hit ->
            if (catalog == null || hit.choice.l1 == L1Category.INCOME) hit
            else catalog.canonicalChoice(hit.choice)?.let { hit.copy(choice = it) }
        }
        val rules = projectPersonalRulesFromSources(ledgerLearningDao?.listAllRules().orEmpty(), ledgerLearningDao?.listAllCorrections().orEmpty(), knownCorrections).filter {
            catalog == null || it.l1Category == L1Category.INCOME || catalog.canonicalChoice(CategoryChoice(it.l1Category, it.l2Category)) != null
        }
        val ruleHit = applyPersonalCategoryRuleHit(event, rules, catalog)
        var resolved = fields.applyTo(ruleHit?.event ?: event).copy(eventType = learnedType ?: ruleHit?.event?.eventType ?: event.eventType)
        if (category != null) {
            category.memoryId?.let { correctionLearningDao?.markMemoryApplied(it, nowMillis()) }
            resolved = resolved.copy(l1Category = category.choice.l1, l2Category = category.choice.l2)
        }
        ruleHit?.let { ledgerLearningDao?.markRuleApplied(it.rule.id, nowMillis()) }
        return PersonalCategoryApplication(resolved,
            decisionSource = when {
                category != null || learnedType != null || !fields.isEmpty -> "PERSONAL_HISTORY"
                ruleHit != null -> "AI_PERSONAL_RULE"
                else -> "AUTOMATIC"
            }, appliedMemoryId = category?.memoryId, appliedRuleId = ruleHit?.rule?.id)
    }

    private suspend fun persistWithRateSnapshot(
        entity: ExpenseEntity,
        previous: ExpenseEntity? = null,
        canonicalCategory: CategoryChoice? = null
    ): Long {
        // An import already owns one current category snapshot for the entire operation.
        val current = canonicalCategory ?: run {
            val choice = CategoryChoice(entity.l1Category, entity.l2Category)
            val catalog = categoryCatalogProvider()
            if (catalog != null) catalog.canonicalChoice(choice) ?: choice
            else CategoryCatalog.normalizeStoredChoice(choice.l1, choice.l2)
        }
        val canonical = entity.copy(l2Category = current.l2)
        val prepared = rateSnapshots.prepare(canonical, previous)
        if (prepared.id <= 0L) return expenseDao.insert(prepared)
        val updatedRows = expenseDao.update(prepared)
        check(updatedRows == 1) { "流水不存在或已删除" }
        if (previous != null &&
            (previous.l1Category != prepared.l1Category || previous.l2Category != prepared.l2Category)
        ) {
            val persisted = expenseDao.findById(prepared.id)
            check(
                persisted?.l1Category == prepared.l1Category &&
                    persisted.l2Category == prepared.l2Category
            ) { "分类保存校验失败，请重试" }
        }
        return prepared.id
    }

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
        userRemark = userRemark,
        l1Category = l1Category,
        l2Category = l2Category,
        region = region,
        currencyCode = currencyCode,
        timestamp = timestamp,
        source = sourceType,
        confidence = confidence,
        userCorrected = manuallyConfirmed,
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
        add(event.currencyCode)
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
            currencyCode == event.currencyCode &&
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
    rules: List<PersonalCategoryRuleEntity>,
    catalog: com.nanzhufeng.expensecapture.domain.model.CategoryRuntimeCatalog? = null
): PersonalCategoryRuleHit? {
    if (event.sourceType in PERSONAL_CATEGORY_INELIGIBLE_SOURCES || event.normalizedMerchant.isBlank()) return null
    fun choiceOf(rule: PersonalCategoryRuleEntity): CategoryChoice? {
        val saved = CategoryChoice(rule.l1Category, rule.l2Category)
        return if (catalog != null && saved.l1 != L1Category.INCOME) catalog.canonicalChoice(saved)
            else CategoryCatalog.normalizeStoredChoice(saved.l1, saved.l2)
    }
    val merchantRules = matchingLearningRules(event.normalizedMerchant, rules, event.merchantAliases)
        .filter { choiceOf(it) != null }
    if (merchantRules.isEmpty()) return null
    fun PersonalCategoryRuleEntity.hasFieldChanges() = originalEventType != correctedEventType ||
        originalSource != correctedSource || originalCurrencyCode != correctedCurrencyCode || originalRemark != correctedRemark
    val semantic = event.ledgerNote.ifBlank { event.userRemark.orEmpty() }
    val keywords = semantic.toLearningKeywords()
    val narrow = merchantRules.filter { it.hasFieldChanges() }.filter { rule ->
        val terms = rule.requiredKeywords.split('\u001F').flatMap { it.toLearningKeywords() }.toSet()
        terms.size >= 2 && terms.intersect(keywords).size >= 2 &&
            compatibleTypeLearningSemantics(semantic, rule.requiredKeywords) &&
            (rule.originalEventType == null || rule.originalEventType == event.eventType || event.eventType == EventType.ABNORMAL) &&
            (rule.originalSource == null || rule.originalSource == event.sourceType) &&
            (rule.originalCurrencyCode == null || rule.originalCurrencyCode == event.currencyCode) &&
            (rule.correctedCurrencyCode == null || rule.correctedCurrencyCode in setOf("CNY", "USD", "HKD")) &&
            (rule.correctedSource == null || rule.correctedSource.isAutomaticLearningSource()) &&
            (rule.originalRemark == rule.correctedRemark ||
                rule.originalRemark == event.userRemark.orEmpty() && rule.correctedRemark != null && safeRemarkNumbers(rule.correctedRemark, event))
    }
    val categoryOnly = merchantRules.filterNot { it.hasFieldChanges() }
    val candidates = if (narrow.isNotEmpty()) narrow else {
        val choices = categoryOnly.map { choiceOf(it) }.distinct()
        if (choices.size == 1) categoryOnly else categoryOnly.filter { rule ->
            val terms = rule.requiredKeywords.split('\u001F').flatMap { it.toLearningKeywords() }.toSet()
            terms.isNotEmpty() && terms.intersect(keywords).size >= minOf(2, terms.size)
        }
    }
    if (candidates.isEmpty()) return null
    fun resolved(rule: PersonalCategoryRuleEntity): ParsedExpenseEvent {
        val choice = requireNotNull(choiceOf(rule))
        return PersonalFieldPreference(rule.correctedSource, rule.correctedCurrencyCode, rule.correctedRemark)
            .applyTo(event).copy(l1Category = choice.l1, l2Category = choice.l2, eventType = rule.correctedEventType ?: event.eventType)
    }
    // Competing evidence must not pick a platform/currency/note by row order.
    if (candidates.map(::resolved).distinct().size != 1) return null
    val rule = candidates.maxByOrNull { it.updatedAt } ?: return null
    return PersonalCategoryRuleHit(resolved(rule), rule)
}

private val PERSONAL_CATEGORY_INELIGIBLE_SOURCES = setOf(SourceType.CSV, SourceType.XLSX, SourceType.MANUAL)
