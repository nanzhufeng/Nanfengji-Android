package com.nanzhufeng.expensecapture.data.backup

import com.nanzhufeng.expensecapture.data.db.*
import com.nanzhufeng.expensecapture.data.subscription.SubscriptionEditorDraft

internal object FullBackupEntityMapper {
    fun expense(entity: ExpenseEntity) = BackupExpense(
        id = expenseId(entity.id), amount = entity.amount, refundAmount = entity.refundAmount,
        refundNote = entity.refundNote, refundUpdatedAt = entity.refundUpdatedAt, merchant = entity.merchant,
        normalizedMerchant = entity.normalizedMerchant, rawText = entity.rawText, l1Category = entity.l1Category.name,
        l2Category = entity.l2Category, region = entity.region.name, currencyCode = entity.currencyCode,
        accountName = entity.accountName, importEvidence = entity.importEvidence, timestamp = entity.timestamp,
        source = entity.source.name, confidence = entity.confidence, userCorrected = entity.userCorrected,
        eventType = entity.eventType.name, includedInSpending = entity.includedInSpending,
        dedupGroupId = entity.dedupGroupId, createdAt = entity.createdAt, updatedAt = entity.updatedAt,
        hiddenFromDefaultViews = entity.hiddenFromDefaultViews,
        userRemark = entity.userRemark, cnyRate = entity.cnyRate,
        rateReferenceEpochDay = entity.rateReferenceEpochDay,
        rateSource = entity.rateSource?.name, rateStatus = entity.rateStatus.name,
        decisionSource = entity.decisionSource, appliedRuleId = entity.appliedRuleId,
        appliedMemoryId = entity.appliedMemoryId, decisionVersion = entity.decisionVersion,
        correctionLearningPending = entity.correctionLearningPending,
        correctionLearningOriginalL1 = entity.correctionLearningOriginalL1?.name,
        correctionLearningOriginalL2 = entity.correctionLearningOriginalL2,
        correctionLearningOriginalSource = entity.correctionLearningOriginalSource?.name,
        correctionLearningOriginalEventType = entity.correctionLearningOriginalEventType?.name,
        correctionLearningOriginalCurrencyCode = entity.correctionLearningOriginalCurrencyCode,
        correctionLearningOriginalRemark = entity.correctionLearningOriginalRemark
    )

    fun notification(entity: NotificationEvidenceEntity) = BackupNotificationEvidence(
        id = notificationId(entity.id), packageName = entity.packageName, appName = entity.appName,
        title = entity.title, text = entity.text, rawText = entity.rawText, parsedAmount = entity.parsedAmount,
        parsedMerchant = entity.parsedMerchant, detectedSourceType = entity.detectedSourceType.name,
        eventType = entity.eventType.name, timestamp = entity.timestamp,
        linkedExpenseId = entity.linkedExpenseId?.let(::expenseId), dedupGroupId = entity.dedupGroupId,
        confidence = entity.confidence, notificationKey = entity.notificationKey, channelId = entity.channelId,
        channelName = entity.channelName, decision = entity.decision.name, decisionReason = entity.decisionReason
    )

    fun screenshot(entity: ScreenshotEvidenceEntity) = BackupScreenshotEvidence(
        id = screenshotId(entity.id), capturedAt = entity.capturedAt, observedAt = entity.observedAt,
        rawText = entity.rawText, parsedAmount = entity.parsedAmount, parsedMerchant = entity.parsedMerchant,
        linkedExpenseId = entity.linkedExpenseId?.let(::expenseId), decision = entity.decision.name,
        decisionReason = entity.decisionReason, assetId = entity.assetId, sourceKind = entity.sourceKind.name
    )

    fun review(entity: CaptureReviewEntity) = BackupCaptureReview(
        taskKey = entity.taskKey, sourceKind = entity.sourceKind.name, sourceEvidenceId = entity.sourceEvidenceId,
        state = entity.state.name, reasonCode = entity.reasonCode.name, reasonMessage = entity.reasonMessage,
        draftJson = entity.draftJson, issuesJson = entity.issuesJson,
        linkedExpenseId = entity.linkedExpenseId?.let(::expenseId), createdAt = entity.createdAt, updatedAt = entity.updatedAt
    )

    fun plan(entity: SubscriptionPlanEntity) = BackupSubscriptionPlan(
        id = planId(entity.id), planKey = entity.planKey, displayName = entity.displayName, merchant = entity.merchant,
        normalizedMerchant = entity.normalizedMerchant, amount = entity.amount, l1Category = entity.l1Category.name,
        region = entity.region.name, currencyCode = entity.currencyCode, accountName = entity.accountName,
        l2Category = entity.l2Category, note = entity.note, cadence = entity.cadence.name,
        billingMonth = entity.billingMonth, billingDay = entity.billingDay,
        effectiveStartEpochDay = entity.effectiveStartEpochDay, paused = entity.paused, archivedAt = entity.archivedAt,
        createdAt = entity.createdAt, updatedAt = entity.updatedAt
    )

    fun occurrence(entity: SubscriptionOccurrenceEntity, planKey: String) = BackupSubscriptionOccurrence(
        id = occurrenceId(entity.id), planId = planId(entity.planId), planKey = planKey,
        periodKey = entity.periodKey, scheduledAt = entity.scheduledAt, expenseId = expenseId(entity.expenseId),
        createdAt = entity.createdAt
    )

    fun profile(entity: MerchantProfileEntity) = BackupMerchantProfile(
        entity.normalizedMerchant, entity.merchant, entity.preferredCategory.name, entity.lastUpdated,
        entity.totalCorrections, entity.consistentCorrections
    )

    fun weight(entity: MerchantCategoryWeightEntity) = BackupMerchantCategoryWeight(
        entity.normalizedMerchant, entity.l1Category.name, entity.weight, entity.lastUpdated
    )

    fun category(entity: ManagedCategoryEntity) = BackupManagedCategory(
        entity.key, entity.level, entity.parentKey, entity.l1Category.name, entity.name, entity.sortOrder,
        entity.enabled, entity.builtIn, entity.createdAt, entity.updatedAt
    )

    fun asset(entity: EvidenceAssetEntity) = BackupEvidenceAsset(
        entity.assetId, entity.sha256, entity.mimeType, entity.extension, entity.byteSize, entity.width,
        entity.height, entity.source.name, entity.status.name, entity.statusReason, entity.createdAt,
        entity.updatedAt, relativePath = ""
    )

    fun correctionEvent(entity: CorrectionLearningEventEntity) = BackupCorrectionLearningEvent(
        originalEventType = entity.originalEventType?.name, correctedEventType = entity.correctedEventType?.name,
        originalSource = entity.originalSource?.name, correctedSource = entity.correctedSource?.name,
        originalCurrencyCode = entity.originalCurrencyCode, correctedCurrencyCode = entity.correctedCurrencyCode,
        originalRemark = entity.originalRemark, correctedRemark = entity.correctedRemark,
        id = correctionEventId(entity.id), expenseId = expenseId(entity.expenseId), revision = entity.revision,
        sourceType = entity.sourceType.name, originalL1 = entity.originalL1.name, originalL2 = entity.originalL2,
        correctedL1 = entity.correctedL1.name, correctedL2 = entity.correctedL2,
        decisionSource = entity.decisionSource, correctedRuleId = entity.correctedRuleId?.let(::ruleId),
        normalizedMerchant = entity.normalizedMerchant, safeProductSemantic = entity.safeProductSemantic,
        evidenceId = entity.evidenceId?.let(::screenshotId), evidenceState = entity.evidenceState,
        consentAtCreation = entity.consentAtCreation, localApplied = entity.localApplied,
        excludedFromAi = entity.excludedFromAi, status = entity.status, statusReason = entity.statusReason,
        jobId = entity.jobId?.let(::learningJobId), createdAt = entity.createdAt, updatedAt = entity.updatedAt
    )

    fun memory(entity: PersonalCategoryMemoryEntity) = BackupPersonalCategoryMemory(
        id = memoryId(entity.id), eventId = correctionEventId(entity.eventId), expenseId = expenseId(entity.expenseId),
        normalizedMerchant = entity.normalizedMerchant, productFingerprint = entity.productFingerprint,
        l1Category = entity.l1Category.name, l2Category = entity.l2Category, specificity = entity.specificity,
        enabled = entity.enabled, pinned = entity.pinned, createdAt = entity.createdAt, updatedAt = entity.updatedAt,
        lastAppliedAt = entity.lastAppliedAt
    )

    fun job(entity: LearningJobEntity) = BackupLearningJob(
        id = learningJobId(entity.id), idempotencyKey = entity.idempotencyKey, status = entity.status,
        statusReason = entity.statusReason, attempt = entity.attempt, nextRunAt = entity.nextRunAt,
        leaseUntil = entity.leaseUntil, errorCategory = entity.errorCategory, createdAt = entity.createdAt,
        updatedAt = entity.updatedAt
    )

    fun rule(entity: PersonalCategoryRuleEntity, sources: List<String> = requireNotNull(
        com.nanzhufeng.expensecapture.domain.ledger.RuleCorrectionSources.parse(entity.sourceCorrectionIds)
    ).map { if (it.unscopedId != null) legacyCorrectionId(it.unscopedId) else it.token() }) = BackupPersonalCategoryRule(
        originalEventType = entity.originalEventType?.name, correctedEventType = entity.correctedEventType?.name,
        originalSource = entity.originalSource?.name, correctedSource = entity.correctedSource?.name,
        originalCurrencyCode = entity.originalCurrencyCode, correctedCurrencyCode = entity.correctedCurrencyCode,
        originalRemark = entity.originalRemark, correctedRemark = entity.correctedRemark,
        id = ruleId(entity.id), normalizedMerchant = entity.normalizedMerchant, requiredKeywords = entity.requiredKeywords,
        l1Category = entity.l1Category.name, l2Category = entity.l2Category, rationale = entity.rationale,
        sourceCorrectionIds = sources,
        enabled = entity.enabled, status = entity.status, evidenceCount = entity.evidenceCount,
        appliedCount = entity.appliedCount, overriddenCount = entity.overriddenCount, disabledReason = entity.disabledReason,
        lastAppliedAt = entity.lastAppliedAt, lastOverriddenAt = entity.lastOverriddenAt, version = entity.version,
        createdAt = entity.createdAt, updatedAt = entity.updatedAt
    )

    fun legacyCorrection(entity: LedgerLearningCorrectionEntity) = BackupLedgerLearningCorrection(
        originalEventType = entity.originalEventType?.name, correctedEventType = entity.correctedEventType?.name,
        originalSource = entity.originalSource?.name, correctedSource = entity.correctedSource?.name,
        originalCurrencyCode = entity.originalCurrencyCode, correctedCurrencyCode = entity.correctedCurrencyCode,
        originalRemark = entity.originalRemark, correctedRemark = entity.correctedRemark,
        id = legacyCorrectionId(entity.id), expenseId = expenseId(entity.expenseId), evidenceId = screenshotId(entity.evidenceId),
        originalL1 = entity.originalL1.name, originalL2 = entity.originalL2, correctedL1 = entity.correctedL1.name,
        correctedL2 = entity.correctedL2, normalizedMerchant = entity.normalizedMerchant,
        merchantSemantic = entity.merchantSemantic, productSemantic = entity.productSemantic,
        changedFields = entity.changedFields, state = entity.state, createdAt = entity.createdAt, processedAt = entity.processedAt
    )

    fun draft(key: String, entity: SubscriptionEditorDraft, plan: SubscriptionPlanEntity?) = BackupSubscriptionDraft(
        key = key, merchant = entity.merchant, amountText = entity.amountText, l1Category = entity.l1Category.name,
        currencyCode = entity.currencyCode, l2Category = entity.l2Category, note = entity.note,
        cadence = entity.cadence.name, billingMonthText = entity.billingMonthText,
        billingDayText = entity.billingDayText, startDateEpochDay = entity.startDateEpochDay,
        targetPlanId = plan?.id?.let(::planId), targetPlanKey = plan?.planKey
    )

    fun expenseId(id: Long) = "expense:$id"
    fun notificationId(id: Long) = "notification:$id"
    fun screenshotId(id: Long) = "screenshot:$id"
    fun planId(id: Long) = "plan:$id"
    fun occurrenceId(id: Long) = "occurrence:$id"
    fun correctionEventId(id: Long) = "correction-event:$id"
    fun memoryId(id: Long) = "personal-memory:$id"
    fun learningJobId(id: Long) = "learning-job:$id"
    fun ruleId(id: Long) = "personal-rule:$id"
    fun legacyCorrectionId(id: Long) = "legacy-correction:$id"
}
