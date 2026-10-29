package com.nanzhufeng.expensecapture.data.screenshot

import android.content.ContentProvider
import android.content.ContentValues
import android.content.UriMatcher
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Binder
import android.os.ParcelFileDescriptor
import android.os.Process
import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.room.withTransaction
import com.nanzhufeng.expensecapture.ExpenseCaptureApplication
import com.nanzhufeng.expensecapture.data.repository.resolveLearningMerchantIdentity
import com.nanzhufeng.expensecapture.data.repository.sameMerchantStem
import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiCostEstimator
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotAnalysisSummaryCodec
import kotlinx.coroutines.runBlocking

/**
 * 只读的 adb 审计出口。
 *
 * 这个 Provider 只提供阶段、错误码和时间；不暴露截图、OCR 原文、商户信息、账号信息或模型凭据。
 * 仅用于 release 覆盖后定位冷态截图是否进入管线。
 */
class ScreenshotPipelineAuditProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor {
        // Every audit route is private, including older stage/category/usage queries.
        // Reject before accessing application state or opening the database.
        CategoryRecoveryReadPolicy.requireAllowed(Binder.getCallingUid(), Process.myUid())
        val app = context?.applicationContext as? ExpenseCaptureApplication
            ?: error("ExpenseCaptureApplication unavailable")
        if (URI_MATCHER.match(uri) == CAPTURE_RESULT_DIAGNOSIS) {
            require(projection == null && selection == null && selectionArgs == null && sortOrder == null)
            // Bounded, metadata-only results, including detached/deleted links. No OCR, amount,
            // merchant, model body or image; never mistake an older linked result for a new capture.
            return app.database.openHelper.readableDatabase.query("""
                SELECT e.id AS evidenceId, e.capturedAt, e.decision, e.linkedExpenseId,
                    x.id AS existingLedgerId, x.timestamp AS transactionTimestamp,
                    x.source, x.eventType, x.hiddenFromDefaultViews, x.includedInSpending
                FROM screenshot_evidence e LEFT JOIN expenses x ON x.id = e.linkedExpenseId
                WHERE e.sourceKind = 'ONE_SHOT_WINDOW' ORDER BY e.id DESC LIMIT 20
            """.trimIndent())
        }
        if (URI_MATCHER.match(uri) == CAPTURE_SERVICE_DIAGNOSIS) {
            require(projection == null && selection == null && selectionArgs == null && sortOrder == null)
            return MatrixCursor(arrayOf("at", "uptime", "pid", "event", "authorized", "gesture", "volume", "connected", "enabled", "consent")).apply {
                app.captureServiceDiagnostics.snapshots().forEach {
                    addRow(arrayOf(it.atMillis, it.uptimeMillis, it.pid, it.event.name, it.authorized,
                        it.gestureAssigned, it.volumeKeysAssigned, it.serviceConnected, it.userEnabled, it.consentAccepted))
                }
            }
        }
        if (URI_MATCHER.match(uri) == MODEL_CONFIG_DIAGNOSIS) {
            require(projection == null && selection == null && selectionArgs == null && sortOrder == null)
            return MatrixCursor(arrayOf("provider", "enabled", "model", "keyPresent")).apply {
                com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiModelPresets.configurableProviderIds.forEach { id ->
                    val snapshot = app.screenshotAiSettings.localSnapshot(id)
                    addRow(arrayOf(id.name, snapshot.config.enabled, snapshot.config.model, !snapshot.apiKey.isNullOrBlank()))
                }
            }
        }
        if (URI_MATCHER.match(uri) == HTTP_DIAGNOSIS) {
            require(projection == null && selection == null && selectionArgs == null && sortOrder == null)
            return MatrixCursor(arrayOf("id", "provider", "phase", "startedAt", "updatedAt", "httpStatus", "responseBytes", "responseNonWhitespaceBytes", "model", "task", "failureCode", "phaseDurationsMs", "cacheHitTokens", "cacheMissTokens", "reasoningTokens", "firstBodyAfterStartMs", "firstNonWhitespaceAfterStartMs", "lastBodyAfterStartMs", "blankOnlyBytesBeforePayload")).apply {
                com.nanzhufeng.expensecapture.data.ai.AiHttpRequestDiagnostics.snapshots().forEach {
                    addRow(arrayOf(it.id, it.provider, it.phase, it.startedAt, it.updatedAt, it.httpStatus, it.responseBytes, it.responseNonWhitespaceBytes, it.model, it.task, it.failureCode, it.phaseDurationsMs.entries.joinToString("|") { (phase, ms) -> "$phase:$ms" }, it.cacheHitTokens, it.cacheMissTokens, it.reasoningTokens, it.firstBodyAfterStartMs, it.firstNonWhitespaceAfterStartMs, it.lastBodyAfterStartMs, it.blankOnlyBytesBeforePayload))
                }
            }
        }
        if (URI_MATCHER.match(uri) == CATEGORY_DIAGNOSIS) {
            require(projection == null && selection == null && selectionArgs == null && sortOrder == null) {
                "Category diagnosis does not accept query arguments"
            }
            return latestCategoryDiagnosis(app)
        }
        if (URI_MATCHER.match(uri) == USAGE_DIAGNOSIS) {
            require(projection == null && selection == null && selectionArgs == null && sortOrder == null) {
                "Usage diagnosis does not accept query arguments"
            }
            return latestScreenshotUsageDiagnosis(app)
        }
        require(URI_MATCHER.match(uri) == STAGE) { "Unsupported audit URI: $uri" }
        val columns = projection
            ?.toList()
            ?.also { requested -> require(requested.all(EXPOSED_COLUMNS::contains)) }
            ?.takeIf(List<String>::isNotEmpty)
            ?: EXPOSED_COLUMNS
        val where = when {
            selection == null -> ""
            selection.replace(" ", "") == "mediaStoreId=?" &&
                selectionArgs?.size == 1 && selectionArgs.single().toLongOrNull() != null ->
                " WHERE mediaStoreId = ?"
            else -> throw IllegalArgumentException("Only mediaStoreId=? is supported")
        }
        val orderBy = when (sortOrder) {
            null, "", "id ASC" -> " ORDER BY id ASC"
            "id DESC" -> " ORDER BY id DESC"
            else -> throw IllegalArgumentException("Unsupported audit sort order")
        }
        val query = SimpleSQLiteQuery(
            "SELECT ${columns.joinToString()} FROM screenshot_pipeline_stage$where$orderBy",
            selectionArgs?.copyOf(),
        )
        return app.database.openHelper.readableDatabase.query(query)
    }

    /**
     * 只为定位已发生的分类问题输出状态码和计数：不返回截图、商户、商品、金额或模型原文。
     * 这样无需再制造一笔错误截图，也能判断最近自动入账为何没有应用本地学习。
     */
    private fun latestCategoryDiagnosis(app: ExpenseCaptureApplication): Cursor = runBlocking {
        val cursor = MatrixCursor(CATEGORY_DIAGNOSIS_COLUMNS)
        val evidence = app.database.screenshotEvidenceDao().listAutomaticLedgerCandidates(1).firstOrNull()
        if (evidence == null) return@runBlocking cursor
        val summary = ScreenshotAnalysisSummaryCodec.decode(evidence.analysisSummary)
        val accepted = summary?.fieldTrace?.acceptedEvidence.orEmpty()
        val expense = evidence.linkedExpenseId?.let { expenseId ->
            app.database.expenseDao().findById(expenseId)
        }
        val learningEnabled = app.screenshotAiSettings.isPersonalCategoryMemoryEnabled()
        val merchant = expense?.normalizedMerchant.orEmpty()
        val allActiveCorrections = app.database.correctionLearningDao().listAllEvents()
            .filter { event ->
                event.status != "SUPERSEDED" &&
                    (event.originalL1 != event.correctedL1 || event.originalL2 != event.correctedL2)
            }
        val learningMerchant = resolveLearningMerchantIdentity(merchant, allActiveCorrections)
        val corrected = learningMerchant?.let { resolvedMerchant ->
            allActiveCorrections.filter { it.normalizedMerchant == resolvedMerchant }
        }.orEmpty()
        val learnedCategory = corrected
            .map { it.correctedL1.name + '/' + it.correctedL2 }
            .distinct()
            .singleOrNull()
            .orEmpty()
        val persistedCategory = expense
            ?.let { it.l1Category.name + '/' + it.l2Category }
            .orEmpty()
        val nearMerchantCorrectionCount = allActiveCorrections.count { event ->
            sameMerchantStem(merchant, event.normalizedMerchant)
        }
        val rootCode = when {
            learnedCategory.isNotBlank() && persistedCategory.isNotBlank() && learnedCategory != persistedCategory ->
                "PERSONAL_LEARNING_NOT_PERSISTED"
            "personal-category-learning" in accepted -> "PERSONAL_LEARNING_APPLIED"
            expense?.decisionSource == "PERSONAL_LEARNING_RECONCILED" -> "HISTORICAL_PERSONAL_LEARNING_RECONCILED"
            !learningEnabled -> "PERSONAL_MEMORY_DISABLED"
            merchant.isBlank() -> "MODEL_MERCHANT_EMPTY"
            !ScreenshotMerchantTextRoleClassifier.canBecomeMerchant(merchant) -> "MODEL_MERCHANT_REJECTED"
            corrected.isEmpty() && nearMerchantCorrectionCount > 0 -> "MERCHANT_VARIATION_AMBIGUOUS"
            corrected.isEmpty() -> "NO_CORRECTION_FOR_MODEL_MERCHANT"
            corrected.map { it.correctedL1.name + '/' + it.correctedL2 }.distinct().size > 1 ->
                "MERCHANT_HISTORY_CONFLICT_REQUIRES_PRODUCT_MATCH"
            "model-authoritative" in accepted -> "LEARNING_LOOKUP_NOT_APPLIED"
            else -> "NON_MODEL_DECISION"
        }
        cursor.addRow(arrayOf(
            evidence.mediaStoreId,
            rootCode,
            learningEnabled,
            corrected.size,
            corrected.map { it.correctedL1.name + '/' + it.correctedL2 }.distinct().size,
            allActiveCorrections.size,
            nearMerchantCorrectionCount,
            learnedCategory,
            persistedCategory,
            expense?.id,
            evidence.capturedAt,
            expense?.timestamp,
            summary?.timeSource,
            expense?.source?.name,
            expense?.eventType?.name,
            expense?.hiddenFromDefaultViews,
            expense?.includedInSpending
        ))
        cursor
    }

    /**
     * 只验证最新截图模型调用的金额展示条件：不返回 token 数、费用数、请求内容、截图或密钥。
     * 用于区分“实际金额”“可本地估算”和服务端没有任何用量信息三种情况。
     */
    private fun latestScreenshotUsageDiagnosis(app: ExpenseCaptureApplication): Cursor {
        val cursor = MatrixCursor(USAGE_DIAGNOSIS_COLUMNS)
        app.database.openHelper.readableDatabase.query(
            SimpleSQLiteQuery(
                "SELECT providerId, model, status, inputTokens, outputTokens, costAmount " +
                    "FROM ai_usage_records WHERE taskType = 'screenshot_capture' ORDER BY id DESC LIMIT 1"
            )
        ).use { row ->
            if (!row.moveToFirst()) return cursor
            val model = row.getString(1).orEmpty()
            val inputTokensPresent = !row.isNull(3)
            val outputTokensPresent = !row.isNull(4)
            val actualAmountPresent = !row.isNull(5)
            val estimateAvailable = if (inputTokensPresent && outputTokensPresent) {
                ScreenshotAiCostEstimator.estimate(model, row.getLong(3), row.getLong(4)) != null
            } else {
                false
            }
            val amountSource = when {
                actualAmountPresent -> "ACTUAL_AMOUNT"
                estimateAvailable -> "LOCAL_ESTIMATE"
                !inputTokensPresent || !outputTokensPresent -> "USAGE_NOT_RETURNED"
                else -> "MODEL_PRICE_UNREGISTERED"
            }
            cursor.addRow(arrayOf(
                row.getString(0).orEmpty(),
                model,
                row.getString(2).orEmpty(),
                inputTokensPresent,
                outputTokensPresent,
                actualAmountPresent,
                estimateAvailable,
                amountSource
            ))
        }
        return cursor
    }

    /** 私有只读事故取证流，不执行恢复、分类或其他账本写入。 */
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        require(URI_MATCHER.match(uri) in setOf(CATEGORY_RECOVERY_EVIDENCE, CAPTURE_SOURCE_RECONCILIATION) && mode == "r") { "Unsupported audit file" }
        CategoryRecoveryReadPolicy.requireAllowed(Binder.getCallingUid(), Process.myUid())
        val app = context?.applicationContext as? ExpenseCaptureApplication ?: error("Application unavailable")
        if (URI_MATCHER.match(uri) == CAPTURE_SOURCE_RECONCILIATION) {
            return ParcelFileDescriptor.open(app.filesDir.resolve(
                com.nanzhufeng.expensecapture.data.recovery.CaptureSourceReconciliationReceipt.FILE_NAME),
                ParcelFileDescriptor.MODE_READ_ONLY)
        }
        val pipe = ParcelFileDescriptor.createReliablePipe()
        Thread({
            try {
                val evidence = runBlocking { app.database.withTransaction {
                    CategoryRecoveryLocalEvidence(app.database.expenseDao().listAll(), app.database.correctionLearningDao().listAllEvents(), app.database.categoryDao().listAll(), app.database.captureReviewDao().listAll(),
                        app.database.ledgerLearningDao().listAllCorrections(),
                        com.nanzhufeng.expensecapture.data.recovery.CategoryRecoveryUndoLog(app.filesDir.resolve("category-recovery-undo")).readAllRecords())
                } }
                ParcelFileDescriptor.AutoCloseOutputStream(pipe[1]).bufferedWriter(Charsets.UTF_8).use { writer ->
                    categoryRecoveryEvidenceLines(evidence.expenses, evidence.corrections, evidence.categories, evidence.reviews, evidence.legacyCorrections, evidence.repairRecords)
                        .forEach { writer.write(it); writer.newLine() }
                }
            } catch (_: Exception) { runCatching { pipe[1].closeWithError("Category evidence read failed") } }
        }, "category-recovery-read").apply { isDaemon = true }.start()
        return pipe[0]
    }

    override fun getType(uri: Uri): String =
        "vnd.android.cursor.dir/vnd.com.nanzhufeng.expensecapture.audit.stage"

    override fun insert(uri: Uri, values: ContentValues?): Uri =
        throw UnsupportedOperationException("Screenshot pipeline audit is read-only")

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException("Screenshot pipeline audit is read-only")

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = throw UnsupportedOperationException("Screenshot pipeline audit is read-only")

    private companion object {
        const val CAPTURE_SOURCE_RECONCILIATION = 9
        const val CAPTURE_RESULT_DIAGNOSIS = 8
        const val CAPTURE_SERVICE_DIAGNOSIS = 7
        const val MODEL_CONFIG_DIAGNOSIS = 6
        const val HTTP_DIAGNOSIS = 5
        const val STAGE = 1
        val URI_MATCHER = UriMatcher(UriMatcher.NO_MATCH).apply {
            addURI("com.nanzhufeng.expensecapture.audit", "capture-source/reconciliation", CAPTURE_SOURCE_RECONCILIATION)
            addURI("com.nanzhufeng.expensecapture.audit", "capture-result/recent", CAPTURE_RESULT_DIAGNOSIS)
            addURI("com.nanzhufeng.expensecapture.audit", "capture-service/recent", CAPTURE_SERVICE_DIAGNOSIS)
            addURI("com.nanzhufeng.expensecapture.audit", "stage", STAGE)
            addURI("com.nanzhufeng.expensecapture.audit", "http-diagnosis/recent", HTTP_DIAGNOSIS)
            addURI("com.nanzhufeng.expensecapture.audit", "model-config/current", MODEL_CONFIG_DIAGNOSIS)
            addURI("com.nanzhufeng.expensecapture.audit", "category-recovery/evidence", CATEGORY_RECOVERY_EVIDENCE)
            addURI("com.nanzhufeng.expensecapture.audit", "category-diagnosis/latest", CATEGORY_DIAGNOSIS)
            addURI("com.nanzhufeng.expensecapture.audit", "usage-diagnosis/latest", USAGE_DIAGNOSIS)
        }
        const val CATEGORY_RECOVERY_EVIDENCE = 4
        const val CATEGORY_DIAGNOSIS = 2
        const val USAGE_DIAGNOSIS = 3
        val EXPOSED_COLUMNS = listOf(
            "id",
            "mediaStoreId",
            "capturedAtMillis",
            "capturedAtClockSource",
            "stage",
            "outcome",
            "reasonCode",
            "processName",
            "appVersionCode",
            "wallClockMillis",
            "elapsedRealtimeMillis",
        )
        val CATEGORY_DIAGNOSIS_COLUMNS = arrayOf(
            "mediaStoreId",
            "rootCode",
            "personalMemoryEnabled",
            "matchingCorrectionCount",
            "matchingCategoryCount",
            "totalActiveCorrectionCount",
            "nearMerchantCorrectionCount",
            "learnedCategory",
            "persistedCategory",
            "ledgerId",
            "capturedAt",
            "transactionTimestamp",
            "timeSource",
            "source",
            "eventType",
            "hiddenFromDefaultViews",
            "includedInSpending"
        )
        val USAGE_DIAGNOSIS_COLUMNS = arrayOf(
            "providerId",
            "model",
            "status",
            "inputTokensPresent",
            "outputTokensPresent",
            "actualAmountPresent",
            "estimateAvailable",
            "amountSource"
        )
    }
}
