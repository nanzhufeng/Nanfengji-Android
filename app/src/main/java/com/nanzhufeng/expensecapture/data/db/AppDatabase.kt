package com.nanzhufeng.expensecapture.data.db

import androidx.room.Database
import androidx.room.migration.Migration
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ExpenseEntity::class,
        NotificationEvidenceEntity::class,
        ScreenshotEvidenceEntity::class,
        EvidenceAssetEntity::class,
        SubscriptionPlanEntity::class,
        SubscriptionOccurrenceEntity::class,
        MerchantProfileEntity::class,
        MerchantCategoryWeightEntity::class,
        ManagedCategoryEntity::class,
        CaptureReviewEntity::class,
        DailyExchangeRateEntity::class,
        AiUsageEntity::class,
        AiAnalysisEntity::class,
        LedgerLearningCorrectionEntity::class,
        PersonalCategoryRuleEntity::class,
        CorrectionLearningEventEntity::class,
        PersonalCategoryMemoryEntity::class,
        LearningJobEntity::class,
        ScreenshotPipelineStageEntity::class
    ],
    version = 33,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun expenseDao(): ExpenseDao
    abstract fun notificationEvidenceDao(): NotificationEvidenceDao
    abstract fun screenshotEvidenceDao(): ScreenshotEvidenceDao
    abstract fun evidenceAssetDao(): EvidenceAssetDao
    abstract fun subscriptionDao(): SubscriptionDao
    abstract fun merchantLearningDao(): MerchantLearningDao
    abstract fun categoryDao(): CategoryDao
    abstract fun captureReviewDao(): CaptureReviewDao
    abstract fun dailyExchangeRateDao(): DailyExchangeRateDao
    abstract fun aiUsageDao(): AiUsageDao
    abstract fun aiAnalysisDao(): AiAnalysisDao
    abstract fun ledgerLearningDao(): LedgerLearningDao
    abstract fun correctionLearningDao(): CorrectionLearningDao
    abstract fun screenshotPipelineStageDao(): ScreenshotPipelineStageDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE expenses ADD COLUMN refundAmount REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE expenses ADD COLUMN refundNote TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE expenses ADD COLUMN refundUpdatedAt INTEGER")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE expenses ADD COLUMN l2Category TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS managed_categories (
                        `key` TEXT NOT NULL PRIMARY KEY,
                        level INTEGER NOT NULL,
                        parentKey TEXT NOT NULL,
                        l1Category TEXT NOT NULL,
                        name TEXT NOT NULL,
                        sortOrder INTEGER NOT NULL,
                        enabled INTEGER NOT NULL,
                        builtIn INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_managed_categories_parentKey ON managed_categories(parentKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_managed_categories_l1Category ON managed_categories(l1Category)")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    UPDATE expenses
                    SET includedInSpending = 0,
                        updatedAt = strftime('%s','now') * 1000
                    WHERE source = 'IMAGE'
                      AND eventType = 'EXPENSE'
                      AND includedInSpending = 1
                      AND (
                        merchant IN ('图片识别消费', '图片识别')
                        OR normalizedMerchant IN ('图片识别消费', '图片识别')
                      )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    UPDATE expenses
                    SET includedInSpending = 0,
                        updatedAt = strftime('%s','now') * 1000
                    WHERE source = 'IMAGE'
                      AND eventType = 'EXPENSE'
                      AND includedInSpending = 1
                      AND (
                        (merchant <> '' AND merchant NOT GLOB '*[^0-9]*')
                        OR merchant = '自动记'
                        OR rawText LIKE '%缴费机构处理中%'
                        OR rawText LIKE '%处理中%'
                      )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    UPDATE expenses
                    SET l2Category = '其他会员',
                        updatedAt = strftime('%s','now') * 1000
                    WHERE l1Category = 'MEMBERSHIP'
                      AND l2Category = '数字平台会员'
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    DELETE FROM managed_categories
                    WHERE l1Category = 'MEMBERSHIP'
                      AND name = '数字平台会员'
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    UPDATE managed_categories
                    SET `key` = 'l2:MEMBERSHIP:default:1',
                        sortOrder = 1,
                        updatedAt = strftime('%s','now') * 1000
                    WHERE l1Category = 'MEMBERSHIP'
                      AND name = '其他会员'
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE expenses ADD COLUMN currencyCode TEXT NOT NULL DEFAULT 'CNY'")
                db.execSQL("ALTER TABLE expenses ADD COLUMN accountName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE expenses ADD COLUMN importEvidence TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    "UPDATE expenses SET currencyCode = CASE region " +
                        "WHEN 'HK' THEN 'HKD' WHEN 'US' THEN 'USD' ELSE 'CNY' END"
                )
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE merchant_profiles " +
                        "ADD COLUMN consistentCorrections INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notification_evidence ADD COLUMN notificationKey TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE notification_evidence ADD COLUMN channelId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE notification_evidence ADD COLUMN channelName TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    "ALTER TABLE notification_evidence ADD COLUMN decision TEXT NOT NULL DEFAULT 'REQUIRES_REVIEW'"
                )
                db.execSQL("ALTER TABLE notification_evidence ADD COLUMN decisionReason TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS screenshot_evidence (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        mediaStoreId INTEGER NOT NULL,
                        contentUri TEXT NOT NULL,
                        capturedAt INTEGER NOT NULL,
                        observedAt INTEGER NOT NULL,
                        rawText TEXT NOT NULL,
                        parsedAmount REAL,
                        parsedMerchant TEXT,
                        linkedExpenseId INTEGER,
                        decision TEXT NOT NULL,
                        decisionReason TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_screenshot_evidence_mediaStoreId " +
                        "ON screenshot_evidence (mediaStoreId)"
                )
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS subscription_plans (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        planKey TEXT NOT NULL,
                        displayName TEXT NOT NULL,
                        merchant TEXT NOT NULL,
                        normalizedMerchant TEXT NOT NULL,
                        amount REAL NOT NULL,
                        region TEXT NOT NULL,
                        currencyCode TEXT NOT NULL,
                        accountName TEXT NOT NULL,
                        l2Category TEXT NOT NULL,
                        note TEXT NOT NULL,
                        cadence TEXT NOT NULL,
                        billingMonth INTEGER,
                        billingDay INTEGER NOT NULL,
                        effectiveStartEpochDay INTEGER NOT NULL,
                        paused INTEGER NOT NULL,
                        archivedAt INTEGER,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_subscription_plans_planKey ON subscription_plans (planKey)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS subscription_occurrences (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        planId INTEGER NOT NULL,
                        periodKey TEXT NOT NULL,
                        scheduledAt INTEGER NOT NULL,
                        expenseId INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_subscription_occurrences_planId_periodKey " +
                        "ON subscription_occurrences (planId, periodKey)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_subscription_occurrences_expenseId ON subscription_occurrences (expenseId)")
            }
        }

        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE subscription_plans " +
                        "ADD COLUMN l1Category TEXT NOT NULL DEFAULT 'MEMBERSHIP'"
                )
            }
        }

        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS evidence_assets (
                        assetId TEXT NOT NULL PRIMARY KEY,
                        sha256 TEXT,
                        relativePath TEXT NOT NULL,
                        mimeType TEXT NOT NULL,
                        extension TEXT NOT NULL,
                        byteSize INTEGER NOT NULL,
                        width INTEGER NOT NULL,
                        height INTEGER NOT NULL,
                        source TEXT NOT NULL,
                        status TEXT NOT NULL,
                        statusReason TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_evidence_assets_sha256 " +
                        "ON evidence_assets (sha256)"
                )
                db.execSQL(
                    """
                    CREATE TABLE screenshot_evidence_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        mediaStoreId INTEGER,
                        contentUri TEXT NOT NULL,
                        capturedAt INTEGER NOT NULL,
                        observedAt INTEGER NOT NULL,
                        rawText TEXT NOT NULL,
                        parsedAmount REAL,
                        parsedMerchant TEXT,
                        linkedExpenseId INTEGER,
                        decision TEXT NOT NULL,
                        decisionReason TEXT NOT NULL,
                        assetId TEXT,
                        sourceKind TEXT NOT NULL DEFAULT 'AUTO_SCREENSHOT'
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO screenshot_evidence_new (
                        id,
                        mediaStoreId,
                        contentUri,
                        capturedAt,
                        observedAt,
                        rawText,
                        parsedAmount,
                        parsedMerchant,
                        linkedExpenseId,
                        decision,
                        decisionReason,
                        assetId,
                        sourceKind
                    )
                    SELECT
                        id,
                        mediaStoreId,
                        contentUri,
                        capturedAt,
                        observedAt,
                        rawText,
                        parsedAmount,
                        parsedMerchant,
                        linkedExpenseId,
                        decision,
                        decisionReason,
                        NULL,
                        'AUTO_SCREENSHOT'
                    FROM screenshot_evidence
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE screenshot_evidence")
                db.execSQL("ALTER TABLE screenshot_evidence_new RENAME TO screenshot_evidence")
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_screenshot_evidence_mediaStoreId " +
                        "ON screenshot_evidence (mediaStoreId)"
                )
            }
        }

        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE evidence_assets_new (
                        assetId TEXT NOT NULL PRIMARY KEY,
                        sha256 TEXT,
                        relativePath TEXT NOT NULL,
                        mimeType TEXT NOT NULL,
                        extension TEXT NOT NULL,
                        byteSize INTEGER NOT NULL,
                        width INTEGER NOT NULL,
                        height INTEGER NOT NULL,
                        source TEXT NOT NULL,
                        status TEXT NOT NULL,
                        statusReason TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO evidence_assets_new (
                        assetId, sha256, relativePath, mimeType, extension, byteSize,
                        width, height, source, status, statusReason, createdAt, updatedAt
                    )
                    SELECT
                        assetId, sha256, relativePath, mimeType, extension, byteSize,
                        width, height, source, status, statusReason, createdAt, updatedAt
                    FROM evidence_assets
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE evidence_assets")
                db.execSQL("ALTER TABLE evidence_assets_new RENAME TO evidence_assets")
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_evidence_assets_sha256 " +
                        "ON evidence_assets (sha256)"
                )

                db.execSQL(
                    """
                    CREATE TABLE screenshot_evidence_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        mediaStoreId INTEGER,
                        contentUri TEXT NOT NULL,
                        capturedAt INTEGER NOT NULL,
                        observedAt INTEGER NOT NULL,
                        rawText TEXT NOT NULL,
                        parsedAmount REAL,
                        parsedMerchant TEXT,
                        linkedExpenseId INTEGER,
                        decision TEXT NOT NULL,
                        decisionReason TEXT NOT NULL,
                        assetId TEXT,
                        sourceKind TEXT NOT NULL DEFAULT 'AUTO_SCREENSHOT'
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO screenshot_evidence_new (
                        id, mediaStoreId, contentUri, capturedAt, observedAt, rawText,
                        parsedAmount, parsedMerchant, linkedExpenseId, decision, decisionReason,
                        assetId, sourceKind
                    )
                    SELECT
                        id, mediaStoreId, contentUri, capturedAt, observedAt, rawText,
                        parsedAmount, parsedMerchant, linkedExpenseId, decision, decisionReason,
                        assetId, sourceKind
                    FROM screenshot_evidence
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE screenshot_evidence")
                db.execSQL("ALTER TABLE screenshot_evidence_new RENAME TO screenshot_evidence")
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_screenshot_evidence_mediaStoreId " +
                        "ON screenshot_evidence (mediaStoreId)"
                )
            }
        }

        val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE screenshot_evidence ADD COLUMN analysisSummary TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "UPDATE expenses SET l2Category = 'AI' " +
                        "WHERE l1Category = 'MEMBERSHIP' AND l2Category = 'AI 工具会员'"
                )
                db.execSQL(
                    "UPDATE subscription_plans SET l2Category = 'AI' " +
                        "WHERE l1Category = 'MEMBERSHIP' AND l2Category = 'AI 工具会员'"
                )
                db.execSQL(
                    "UPDATE managed_categories SET name = 'AI' " +
                        "WHERE l1Category = 'MEMBERSHIP' AND name = 'AI 工具会员'"
                )
            }
        }

        val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE expenses ADD COLUMN userRemark TEXT")
            }
        }

        val MIGRATION_18_19 = object : Migration(18, 19) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_expenses_timestamp_id` " +
                        "ON `expenses` (`timestamp`, `id`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_expenses_source_timestamp_id` " +
                        "ON `expenses` (`source`, `timestamp`, `id`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_expenses_l1Category_timestamp_id` " +
                        "ON `expenses` (`l1Category`, `timestamp`, `id`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS " +
                        "`index_expenses_eventType_includedInSpending_timestamp_id` " +
                        "ON `expenses` (`eventType`, `includedInSpending`, `timestamp`, `id`)"
                )
            }
        }

        val MIGRATION_19_20 = object : Migration(19, 20) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `capture_review_cases` (
                        `taskKey` TEXT NOT NULL,
                        `sourceKind` TEXT NOT NULL,
                        `sourceEvidenceId` INTEGER NOT NULL,
                        `state` TEXT NOT NULL,
                        `reasonCode` TEXT NOT NULL,
                        `reasonMessage` TEXT NOT NULL,
                        `draftJson` TEXT NOT NULL,
                        `issuesJson` TEXT NOT NULL,
                        `linkedExpenseId` INTEGER,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`taskKey`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_capture_review_cases_sourceKind_sourceEvidenceId` " +
                        "ON `capture_review_cases` (`sourceKind`, `sourceEvidenceId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_capture_review_cases_state_createdAt` " +
                        "ON `capture_review_cases` (`state`, `createdAt`)"
                )
            }
        }

        val MIGRATION_20_21 = object : Migration(20, 21) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE expenses ADD COLUMN cnyRate REAL")
                db.execSQL("ALTER TABLE expenses ADD COLUMN rateReferenceEpochDay INTEGER")
                db.execSQL("ALTER TABLE expenses ADD COLUMN rateSource TEXT")
                db.execSQL(
                    "ALTER TABLE expenses ADD COLUMN rateStatus TEXT NOT NULL DEFAULT 'PENDING'"
                )
                db.execSQL(
                    "UPDATE expenses SET cnyRate = 1.0, " +
                        "rateReferenceEpochDay = CAST(strftime('%s', datetime(timestamp / 1000, " +
                        "'unixepoch', 'localtime', 'start of day')) / 86400 AS INTEGER), " +
                        "rateSource = 'CNY_SELF', rateStatus = 'RESOLVED' " +
                        "WHERE currencyCode = 'CNY'"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS daily_exchange_rates (
                        currencyCode TEXT NOT NULL,
                        requestedEpochDay INTEGER NOT NULL,
                        referenceEpochDay INTEGER,
                        rateToCny REAL,
                        source TEXT,
                        fetchedAt INTEGER NOT NULL,
                        status TEXT NOT NULL,
                        lastError TEXT NOT NULL,
                        PRIMARY KEY(currencyCode, requestedEpochDay)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_21_22 = object : Migration(21, 22) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS ai_usage_records (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        captureKey TEXT NOT NULL,
                        applicationId TEXT NOT NULL,
                        taskType TEXT NOT NULL,
                        providerId TEXT NOT NULL,
                        model TEXT NOT NULL,
                        inputTokens INTEGER,
                        outputTokens INTEGER,
                        costAmount REAL,
                        providerCurrency TEXT,
                        balance REAL,
                        status TEXT NOT NULL,
                        errorMessage TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        completedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_ai_usage_records_createdAt ON ai_usage_records (createdAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_ai_usage_records_providerId_model ON ai_usage_records (providerId, model)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_ai_usage_records_applicationId_taskType ON ai_usage_records (applicationId, taskType)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_ai_usage_records_captureKey ON ai_usage_records (captureKey)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS ai_analysis_records (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        captureKey TEXT NOT NULL,
                        assetId TEXT,
                        providerId TEXT NOT NULL,
                        model TEXT NOT NULL,
                        promptVersion TEXT NOT NULL,
                        responseJson TEXT NOT NULL,
                        candidateJson TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_ai_analysis_records_captureKey ON ai_analysis_records (captureKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_ai_analysis_records_assetId ON ai_analysis_records (assetId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_ai_analysis_records_createdAt ON ai_analysis_records (createdAt)")
            }
        }

        val MIGRATION_22_23 = object : Migration(22, 23) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE ai_usage_records ADD COLUMN analysisIdentity TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_ai_usage_records_captureKey_analysisIdentity " +
                        "ON ai_usage_records (captureKey, analysisIdentity)"
                )
            }
        }

        val MIGRATION_23_24 = object : Migration(23, 24) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS ledger_learning_corrections (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        expenseId INTEGER NOT NULL,
                        evidenceId INTEGER NOT NULL,
                        originalL1 TEXT NOT NULL,
                        originalL2 TEXT NOT NULL,
                        correctedL1 TEXT NOT NULL,
                        correctedL2 TEXT NOT NULL,
                        normalizedMerchant TEXT NOT NULL,
                        merchantSemantic TEXT NOT NULL,
                        productSemantic TEXT NOT NULL,
                        changedFields TEXT NOT NULL,
                        state TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        processedAt INTEGER
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_ledger_learning_corrections_expenseId ON ledger_learning_corrections (expenseId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_ledger_learning_corrections_state_createdAt ON ledger_learning_corrections (state, createdAt)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS personal_category_rules (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        normalizedMerchant TEXT NOT NULL,
                        requiredKeywords TEXT NOT NULL,
                        l1Category TEXT NOT NULL,
                        l2Category TEXT NOT NULL,
                        rationale TEXT NOT NULL,
                        sourceCorrectionIds TEXT NOT NULL,
                        enabled INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_personal_category_rules_normalizedMerchant_enabled ON personal_category_rules (normalizedMerchant, enabled)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_personal_category_rules_createdAt ON personal_category_rules (createdAt)")
            }
        }

        val MIGRATION_24_25 = object : Migration(24, 25) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE expenses ADD COLUMN hiddenFromDefaultViews INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_expenses_hiddenFromDefaultViews_timestamp_id " +
                        "ON expenses (hiddenFromDefaultViews, timestamp, id)"
                )
            }
        }

        val MIGRATION_25_26 = object : Migration(25, 26) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE expenses ADD COLUMN decisionSource TEXT NOT NULL DEFAULT 'AUTOMATIC'")
                db.execSQL("ALTER TABLE expenses ADD COLUMN appliedRuleId INTEGER")
                db.execSQL("ALTER TABLE expenses ADD COLUMN appliedMemoryId INTEGER")
                db.execSQL("ALTER TABLE expenses ADD COLUMN decisionVersion INTEGER NOT NULL DEFAULT 1")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS correction_learning_events (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, expenseId INTEGER NOT NULL, revision INTEGER NOT NULL, " +
                        "sourceType TEXT NOT NULL, originalL1 TEXT NOT NULL, originalL2 TEXT NOT NULL, correctedL1 TEXT NOT NULL, correctedL2 TEXT NOT NULL, " +
                        "decisionSource TEXT NOT NULL, correctedRuleId INTEGER, normalizedMerchant TEXT NOT NULL, safeProductSemantic TEXT NOT NULL, " +
                        "evidenceId INTEGER, evidenceState TEXT NOT NULL, consentAtCreation INTEGER NOT NULL, localApplied INTEGER NOT NULL, " +
                        "excludedFromAi INTEGER NOT NULL, status TEXT NOT NULL, statusReason TEXT NOT NULL, jobId INTEGER, usageId INTEGER, " +
                        "createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)"
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_correction_learning_events_expenseId_revision ON correction_learning_events (expenseId, revision)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_correction_learning_events_status_updatedAt ON correction_learning_events (status, updatedAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_correction_learning_events_normalizedMerchant ON correction_learning_events (normalizedMerchant)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_correction_learning_events_jobId ON correction_learning_events (jobId)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS personal_category_memories (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, eventId INTEGER NOT NULL, expenseId INTEGER NOT NULL, normalizedMerchant TEXT NOT NULL, " +
                        "productFingerprint TEXT NOT NULL, l1Category TEXT NOT NULL, l2Category TEXT NOT NULL, specificity TEXT NOT NULL, " +
                        "enabled INTEGER NOT NULL, pinned INTEGER NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, lastAppliedAt INTEGER)"
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_personal_category_memories_eventId ON personal_category_memories (eventId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_personal_category_memories_expenseId_enabled ON personal_category_memories (expenseId, enabled)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_personal_category_memories_normalizedMerchant_productFingerprint_enabled ON personal_category_memories (normalizedMerchant, productFingerprint, enabled)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS learning_jobs (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, idempotencyKey TEXT NOT NULL, status TEXT NOT NULL, statusReason TEXT NOT NULL, " +
                        "attempt INTEGER NOT NULL, nextRunAt INTEGER, leaseUntil INTEGER, usageId INTEGER, errorCategory TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_learning_jobs_status_nextRunAt ON learning_jobs (status, nextRunAt)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_learning_jobs_idempotencyKey ON learning_jobs (idempotencyKey)")
                db.execSQL("ALTER TABLE personal_category_rules ADD COLUMN status TEXT NOT NULL DEFAULT 'ACTIVE'")
                db.execSQL("ALTER TABLE personal_category_rules ADD COLUMN evidenceCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE personal_category_rules ADD COLUMN appliedCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE personal_category_rules ADD COLUMN overriddenCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE personal_category_rules ADD COLUMN disabledReason TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE personal_category_rules ADD COLUMN lastAppliedAt INTEGER")
                db.execSQL("ALTER TABLE personal_category_rules ADD COLUMN lastOverriddenAt INTEGER")
                db.execSQL("ALTER TABLE personal_category_rules ADD COLUMN version INTEGER NOT NULL DEFAULT 1")
            }
        }

        /**
         * 学习事件不允许再回滚人工账单保存。若独立学习事务异常，保留原分类快照，
         * 由本地回填任务可靠补齐事件和记忆。
         */
        val MIGRATION_26_27 = object : Migration(26, 27) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE expenses ADD COLUMN correctionLearningPending INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE expenses ADD COLUMN correctionLearningOriginalL1 TEXT")
                db.execSQL("ALTER TABLE expenses ADD COLUMN correctionLearningOriginalL2 TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE expenses ADD COLUMN correctionLearningOriginalSource TEXT")
            }
        }

        /** 截图自动录入的跨进程阶段审计，保留有限状态而非 OCR 或图片内容。 */
        val MIGRATION_27_28 = object : Migration(27, 28) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS screenshot_pipeline_stage (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "mediaStoreId INTEGER NOT NULL, capturedAtMillis INTEGER NOT NULL, " +
                        "capturedAtClockSource TEXT NOT NULL, stage TEXT NOT NULL, outcome TEXT NOT NULL, " +
                        "reasonCode TEXT NOT NULL, detail TEXT NOT NULL, processName TEXT NOT NULL, " +
                        "appVersionCode INTEGER NOT NULL, wallClockMillis INTEGER NOT NULL, " +
                        "elapsedRealtimeMillis INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_screenshot_pipeline_stage_mediaStoreId_wallClockMillis " +
                        "ON screenshot_pipeline_stage (mediaStoreId, wallClockMillis)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_screenshot_pipeline_stage_stage_wallClockMillis " +
                        "ON screenshot_pipeline_stage (stage, wallClockMillis)"
                )
            }
        }

        val MIGRATION_28_29 = object : Migration(28, 29) {
            override fun migrate(db: SupportSQLiteDatabase) {
                for (table in listOf("correction_learning_events", "ledger_learning_corrections", "personal_category_rules")) {
                    db.execSQL("ALTER TABLE $table ADD COLUMN originalEventType TEXT")
                    db.execSQL("ALTER TABLE $table ADD COLUMN correctedEventType TEXT")
                }
                db.execSQL("ALTER TABLE expenses ADD COLUMN correctionLearningOriginalEventType TEXT")
            }
        }

        val MIGRATION_29_30 = object : Migration(29, 30) {
            override fun migrate(db: SupportSQLiteDatabase) {
                for (table in listOf("correction_learning_events", "ledger_learning_corrections", "personal_category_rules")) {
                    for (field in listOf("originalSource", "correctedSource", "originalCurrencyCode", "correctedCurrencyCode", "originalRemark", "correctedRemark")) {
                        db.execSQL("ALTER TABLE $table ADD COLUMN $field TEXT")
                    }
                }
                db.execSQL("ALTER TABLE expenses ADD COLUMN correctionLearningOriginalCurrencyCode TEXT")
                db.execSQL("ALTER TABLE expenses ADD COLUMN correctionLearningOriginalRemark TEXT")
            }
        }

        val MIGRATION_30_31 = object : Migration(30, 31) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 仅合并当前引用的精确退役名称；自建同名项和原始修正事实不改写。
                val renames = listOf(Triple("FOOD", "早餐", "早中晚餐"), Triple("FOOD", "正餐", "早中晚餐"),
                    Triple("FOOD", "饮料咖啡", "烟酒茶"), Triple("TRANSPORT", "加油停车", "充电加油停车"))
                for ((l1, oldName, newName) in renames) {
                    for (table in listOf("expenses", "subscription_plans", "personal_category_memories", "personal_category_rules")) {
                        db.execSQL("UPDATE `$table` SET l2Category = ? WHERE l1Category = ? AND l2Category = ? " +
                            "AND NOT EXISTS (SELECT 1 FROM managed_categories WHERE level = 2 AND builtIn = 0 AND l1Category = ? AND name = ?)",
                            arrayOf(newName, l1, oldName, l1, oldName))
                    }
                }
            }
        }

        val MIGRATION_31_32 = object : Migration(31, 32) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 固定的精确退役名称对应表；当前名称绝不按槽位或排序重新分类。
                val renames = listOf(Triple("FOOD", "外卖聚餐", "外卖"), Triple("FOOD", "饮料", "烟酒茶"),
                    Triple("FOOD", "饮料咖啡", "烟酒茶"), Triple("FOOD", "早餐", "早中晚餐"),
                    Triple("FOOD", "正餐", "早中晚餐"), Triple("TRANSPORT", "加油停车", "充电加油停车"),
                    Triple("MEMBERSHIP", "AI 工具会员", "AI"), Triple("MEMBERSHIP", "数字平台会员", "其他会员"))
                for ((l1, oldName, newName) in renames) {
                    for (table in listOf("expenses", "subscription_plans", "personal_category_memories", "personal_category_rules")) {
                        db.execSQL("UPDATE `$table` SET l2Category = ? WHERE l1Category = ? AND l2Category = ? " +
                            "AND NOT EXISTS (SELECT 1 FROM managed_categories WHERE level = 2 AND builtIn = 0 AND l1Category = ? AND name = ?)",
                            arrayOf(newName, l1, oldName, l1, oldName))
                    }
                    if (l1 == "FOOD" && oldName == "正餐")
                        db.execSQL("UPDATE managed_categories SET enabled = 0 WHERE level = 2 AND builtIn = 1 AND l1Category = ? AND name = ?", arrayOf(l1, oldName))
                    else db.execSQL("UPDATE managed_categories SET name = ? WHERE level = 2 AND builtIn = 1 AND l1Category = ? AND name = ?", arrayOf(newName, l1, oldName))
                }
                // 记录身份、金额、日期、原始修正事件及保存恢复快照均不改写。
            }
        }

        /** Lookup-only, non-unique: legacy duplicate identities and every ledger field remain intact. */
        val MIGRATION_32_33 = object : Migration(32, 33) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_expenses_dedupGroupId` ON `expenses` (`dedupGroupId`)")
            }
        }

        val MIGRATIONS: Array<Migration> = arrayOf(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_4_5,
            MIGRATION_5_6,
            MIGRATION_6_7,
            MIGRATION_7_8,
            MIGRATION_8_9,
            MIGRATION_9_10,
            MIGRATION_10_11,
            MIGRATION_11_12,
            MIGRATION_12_13,
            MIGRATION_13_14,
            MIGRATION_14_15,
            MIGRATION_15_16,
            MIGRATION_16_17,
            MIGRATION_17_18,
            MIGRATION_18_19,
            MIGRATION_19_20,
            MIGRATION_20_21,
            MIGRATION_21_22,
            MIGRATION_22_23,
            MIGRATION_23_24,
            MIGRATION_24_25,
            MIGRATION_25_26,
            MIGRATION_26_27,
            MIGRATION_27_28,
            MIGRATION_28_29,
            MIGRATION_29_30,
            MIGRATION_30_31,
            MIGRATION_31_32,
            MIGRATION_32_33
        )
    }
}
