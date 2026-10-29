package com.nanzhufeng.expensecapture

import com.nanzhufeng.expensecapture.data.screenshot.toOcrTextCandidate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import com.google.mlkit.common.MlKit
import java.io.OutputStream
import androidx.room.Room
import androidx.room.withTransaction
import com.nanzhufeng.expensecapture.data.notification.NotificationCaptureCoordinator
import com.nanzhufeng.expensecapture.data.notification.NotificationSourcePlatform
import com.nanzhufeng.expensecapture.data.notification.NotificationSourceSetupRepository
import com.nanzhufeng.expensecapture.data.notification.RoomNotificationCapturePersistence
import com.nanzhufeng.expensecapture.data.notification.SharedPreferencesNotificationSourceSetupStore
import com.nanzhufeng.expensecapture.data.backup.FullBackupCaptureResult
import com.nanzhufeng.expensecapture.data.backup.FullBackupExportPreview
import com.nanzhufeng.expensecapture.data.backup.FullBackupRepository
import com.nanzhufeng.expensecapture.data.backup.FullBackupWriteResult
import com.nanzhufeng.expensecapture.data.backup.FullBackupInspection
import com.nanzhufeng.expensecapture.data.backup.FullBackupRestoreCoordinator
import com.nanzhufeng.expensecapture.data.backup.RestoreMode
import com.nanzhufeng.expensecapture.data.backup.RestorePreview
import com.nanzhufeng.expensecapture.data.backup.RestoreResult
import com.nanzhufeng.expensecapture.data.backup.RoomFullBackupRestoreStore
import com.nanzhufeng.expensecapture.data.backup.AppDatabaseRoomRestoreDaoBundle
import com.nanzhufeng.expensecapture.data.backup.FileRestoreJournalStore
import com.nanzhufeng.expensecapture.data.backup.RestoreRuntimeController
import com.nanzhufeng.expensecapture.data.backup.CompensatingRestoreRuntimeController
import com.nanzhufeng.expensecapture.data.backup.AppBackupTemporaryOperations
import com.nanzhufeng.expensecapture.data.backup.AppBackupFormatTemporaryOperations
import com.nanzhufeng.expensecapture.data.backup.LedgerMutationGate
import com.nanzhufeng.expensecapture.data.backup.LedgerMutationLease
import com.nanzhufeng.expensecapture.data.backup.SharedPreferencesAppSettingsSnapshotStore
import com.nanzhufeng.expensecapture.data.db.AppDatabase
import com.nanzhufeng.expensecapture.data.cloud.AndroidKeystoreCloudCredentialStore
import com.nanzhufeng.expensecapture.data.cloud.AndroidGoogleSignInClient
import com.nanzhufeng.expensecapture.data.cloud.FullBackupCloudSnapshotBridge
import com.nanzhufeng.expensecapture.data.cloud.NanfengGoogleSignInClient
import com.nanzhufeng.expensecapture.data.cloud.CloudSyncState
import com.nanzhufeng.expensecapture.data.cloud.NanfengCloudSyncCoordinator
import com.nanzhufeng.expensecapture.data.cloud.NanfengCloudSyncScheduler
import com.nanzhufeng.expensecapture.data.cloud.NanfengCloudStructuredDataObserver
import com.nanzhufeng.expensecapture.data.cloud.SupabaseCloudConfig
import com.nanzhufeng.expensecapture.data.cloud.SupabaseNanfengCloudGateway
import com.nanzhufeng.expensecapture.data.importexport.PortableSubscriptionArchive
import com.nanzhufeng.expensecapture.data.importexport.PortableSubscriptionArchiveData
import com.nanzhufeng.expensecapture.data.importexport.ImageTextRecognizer
import com.nanzhufeng.expensecapture.data.importexport.AsyncImageImportReviewDraftStore
import com.nanzhufeng.expensecapture.data.importexport.SharedPreferencesImageImportReviewDraftStore
import com.nanzhufeng.expensecapture.data.evidence.ImageEvidenceIngestion
import com.nanzhufeng.expensecapture.data.evidence.PrivateEvidenceStore
import com.nanzhufeng.expensecapture.data.evidence.EvidenceGenerationStore
import com.nanzhufeng.expensecapture.data.evidence.EvidenceStorageRepository
import com.nanzhufeng.expensecapture.data.evidence.EvidenceLinkIntegrityService
import com.nanzhufeng.expensecapture.data.evidence.HistoricalEvidenceBackfillScheduler
import com.nanzhufeng.expensecapture.data.exchangerate.ExchangeRateRefreshScheduler
import com.nanzhufeng.expensecapture.data.exchangerate.ExchangeRateSnapshotService
import com.nanzhufeng.expensecapture.data.exchangerate.FrankfurterExchangeRateClient
import com.nanzhufeng.expensecapture.data.exchangerate.RoomExchangeRateStore
import com.nanzhufeng.expensecapture.data.screenshot.RoomScreenshotCapturePersistence
import com.nanzhufeng.expensecapture.data.screenshot.RoomScreenshotPipelineAudit
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotAutoCaptureManager
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureForegroundService
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureTriggerScheduler
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotEvidenceCoordinator
import com.nanzhufeng.expensecapture.data.screenshot.SharedPreferencesScreenshotCapturePreferences
import com.nanzhufeng.expensecapture.data.ai.RoomScreenshotAiAuditStore
import com.nanzhufeng.expensecapture.data.ai.ScreenshotAiEnrichmentCoordinator
import com.nanzhufeng.expensecapture.data.ai.ScreenshotAiPersonalLearningContext
import com.nanzhufeng.expensecapture.data.ai.ScreenshotAiUsageController
import com.nanzhufeng.expensecapture.data.ai.ScreenshotAiProviderRegistry
import com.nanzhufeng.expensecapture.data.ai.SecureScreenshotAiSettings
import com.nanzhufeng.expensecapture.data.ai.LedgerLearningCoordinator
import com.nanzhufeng.expensecapture.data.ai.LedgerLearningScheduler
import com.nanzhufeng.expensecapture.data.ai.CorrectionLearningBackfillScheduler
import com.nanzhufeng.expensecapture.data.review.RoomCaptureReviewRepository
import com.nanzhufeng.expensecapture.data.subscription.SubscriptionCoordinator
import com.nanzhufeng.expensecapture.data.subscription.SharedPreferencesSubscriptionEditorDraftStore
import com.nanzhufeng.expensecapture.data.subscription.SubscriptionEditorDraftStore
import com.nanzhufeng.expensecapture.data.subscription.SubscriptionPlanRepository
import com.nanzhufeng.expensecapture.data.subscription.SubscriptionPlanRepositoryImpl
import com.nanzhufeng.expensecapture.data.subscription.SubscriptionScheduler
import com.nanzhufeng.expensecapture.data.repository.CategoryRepository
import com.nanzhufeng.expensecapture.data.repository.CategoryRepositoryImpl
import com.nanzhufeng.expensecapture.data.repository.currentRuntimeCatalog
import com.nanzhufeng.expensecapture.data.repository.toRuntimeCategoryCatalog
import com.nanzhufeng.expensecapture.data.repository.ExpenseRepository
import com.nanzhufeng.expensecapture.data.repository.ExpenseRepositoryImpl
import com.nanzhufeng.expensecapture.data.privacy.PrivateLedgerAccessController
import com.nanzhufeng.expensecapture.data.privacy.PrivateLedgerTotpStore
import com.nanzhufeng.expensecapture.data.repository.LedgerTransactionRunner
import com.nanzhufeng.expensecapture.data.repository.LedgerQueryRepository
import com.nanzhufeng.expensecapture.data.repository.RoomLedgerQueryRepository
import com.nanzhufeng.expensecapture.data.repository.RoomLedgerMutationService
import com.nanzhufeng.expensecapture.data.repository.RoomLedgerCorrectionLearningRecorder
import com.nanzhufeng.expensecapture.data.repository.NoopLedgerCorrectionLearningRecorder
import com.nanzhufeng.expensecapture.data.repository.RoomCorrectionLearningWriter
import com.nanzhufeng.expensecapture.data.repository.CorrectionLearningHistoricalBackfill
import com.nanzhufeng.expensecapture.data.repository.resolvePersonalCategoryPreference
import com.nanzhufeng.expensecapture.data.repository.applyPersonalCategoryRuleHit
import com.nanzhufeng.expensecapture.data.repository.matchingLearningRules
import com.nanzhufeng.expensecapture.data.repository.toExternalProductSemantic
import com.nanzhufeng.expensecapture.data.repository.toFingerprint
import com.nanzhufeng.expensecapture.data.repository.DataClearSelection
import com.nanzhufeng.expensecapture.data.repository.DataClearSummary
import com.nanzhufeng.expensecapture.data.maintenance.DataClearCoordinator
import com.nanzhufeng.expensecapture.data.maintenance.AppTemporaryFileStore
import com.nanzhufeng.expensecapture.data.maintenance.AppTemporaryFileMaintenanceScheduler
import com.nanzhufeng.expensecapture.data.importexport.AppPortableArchiveTemporaryOperations
import com.nanzhufeng.expensecapture.domain.ledger.mutation.LedgerMutationService
import com.nanzhufeng.expensecapture.domain.model.CategoryChoice
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewRepository
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewCoordinator
import com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewWriteGate
import com.nanzhufeng.expensecapture.ui.capture.review.CaptureReviewPromptPresenter
import com.nanzhufeng.expensecapture.ui.theme.AppSkinPreferenceStore
import com.nanzhufeng.expensecapture.ui.theme.AppFontSizePreferenceStore
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.map

class ExpenseCaptureApplication : Application(), com.nanzhufeng.expensecapture.data.capture.ShortcutProbeOwner, com.nanzhufeng.expensecapture.data.capture.OneShotCaptureOwner {
    internal val captureServiceDiagnostics by lazy {
        com.nanzhufeng.expensecapture.data.capture.CaptureServiceDiagnostics(this)
    }
    lateinit var appSkinPreferenceStore: AppSkinPreferenceStore
        private set
    lateinit var appFontSizePreferenceStore: AppFontSizePreferenceStore
        private set
    lateinit var temporaryFileStore: AppTemporaryFileStore
        private set
    lateinit var backupTemporaryOperations: AppBackupTemporaryOperations
        private set
    lateinit var backupFormatTemporaryOperations: AppBackupFormatTemporaryOperations
        private set
    lateinit var portableArchiveTemporaryOperations: AppPortableArchiveTemporaryOperations
        private set
    lateinit var database: AppDatabase
        private set
    lateinit var correctionLearningHistoricalBackfill: CorrectionLearningHistoricalBackfill
        private set

    lateinit var repository: ExpenseRepository
        private set

    lateinit var ledgerQueries: LedgerQueryRepository
        private set

    lateinit var privateLedgerAccess: PrivateLedgerAccessController
        private set
    lateinit var privateLedgerTotp: PrivateLedgerTotpStore
        private set

    private val correctionLearningScope = kotlinx.coroutines.CoroutineScope(
        kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO
    )

    lateinit var ledgerMutations: LedgerMutationService
        private set

    lateinit var exchangeRateSnapshots: ExchangeRateSnapshotService
        private set

    lateinit var categoryRepository: CategoryRepository
        private set

    lateinit var subscriptionPlanRepository: SubscriptionPlanRepository
        private set

    lateinit var subscriptionCoordinator: SubscriptionCoordinator
        private set

    lateinit var subscriptionEditorDraftStore: SubscriptionEditorDraftStore
        private set

    lateinit var imageImportReviewDraftStore: AsyncImageImportReviewDraftStore
        private set

    lateinit var notificationCaptureCoordinator: NotificationCaptureCoordinator
        private set

    lateinit var notificationSourceSetupRepository: NotificationSourceSetupRepository
        private set
    lateinit var screenshotAiEnrichment: ScreenshotAiEnrichmentCoordinator
        private set
    lateinit var screenshotAutoCaptureManager: ScreenshotAutoCaptureManager
        private set
    override val shortcutProbe by lazy {
        com.nanzhufeng.expensecapture.data.capture.createShortcutProbe(this)
    }
    private var oneShotRecovery: kotlinx.coroutines.Job? = null
    override fun presentOneShotReview(taskKey: String, issue: String?) { captureReviewPromptPresenter.present(taskKey, issue) }
    override val oneShotCaptureProcessor by lazy {
        com.nanzhufeng.expensecapture.data.capture.OneShotCaptureProcessor(
            privateEvidenceStore, screenshotEvidenceCoordinator,
            enrich = { asset -> screenshotAiEnrichment.enrichScreenshot(
                captureKey = "window:${asset.assetId}", assetId = asset.assetId,
                candidates = emptyList(), openImage = { privateEvidenceStore.open(asset) }) },
            beforeCapture = { oneShotRecovery?.join() },
            onTiming = { stage, ms -> android.util.Log.i("NanfengCaptureTiming", "stage=$stage durationMs=$ms") }
        )
    }
    lateinit var screenshotEvidenceCoordinator: ScreenshotEvidenceCoordinator
        private set
    lateinit var captureReviewRepository: CaptureReviewRepository
        private set
    lateinit var captureReviewCoordinator: CaptureReviewCoordinator
        private set
    lateinit var captureReviewPromptPresenter: CaptureReviewPromptPresenter
        private set
    lateinit var privateEvidenceStore: PrivateEvidenceStore
        private set
    lateinit var evidenceStorageRepository: EvidenceStorageRepository
        private set
    lateinit var evidenceGenerationStore: EvidenceGenerationStore
        private set
    lateinit var imageEvidenceIngestion: ImageEvidenceIngestion
        private set
    lateinit var screenshotAiSettings: SecureScreenshotAiSettings
    lateinit var screenshotAiUsageController: ScreenshotAiUsageController
        private set
    lateinit var ledgerLearningCoordinator: LedgerLearningCoordinator
        private set
    lateinit var fullBackupRepository: FullBackupRepository
        private set
    lateinit var fullBackupRestoreCoordinator: FullBackupRestoreCoordinator
        private set
    lateinit var nanfengCloudSyncCoordinator: NanfengCloudSyncCoordinator
        private set
    lateinit var nanfengGoogleSignInClient: NanfengGoogleSignInClient
        private set
    lateinit var ledgerMutationGate: LedgerMutationGate
        private set
    lateinit var dataClearCoordinator: DataClearCoordinator
        private set
    private var nanfengCloudStructuredDataObserver: NanfengCloudStructuredDataObserver? = null

    /** 仅通过应用保存的证据重试；成功结果仍走现有去重和写入入口。 */
    suspend fun retryScreenshotModel(taskKey: String): String = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val review = captureReviewRepository.get(taskKey) ?: return@withContext "待处理记录不存在"
        if (review.state != com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewState.PENDING)
            return@withContext "这条记录已经处理"
        val evidence = database.screenshotEvidenceDao().findById(review.sourceEvidenceId)
            ?: return@withContext "原图证据记录不存在"
        val asset = evidence.assetId?.let { database.evidenceAssetDao().findById(it) }
        val summary = com.nanzhufeng.expensecapture.data.screenshot.ScreenshotAnalysisSummaryCodec.decode(evidence.analysisSummary)
        val candidates = summary?.ocrCandidates?.map { it.toOcrTextCandidate() }?.takeIf { it.isNotEmpty() }
            ?: listOf(com.nanzhufeng.expensecapture.data.importexport.OcrTextCandidate(evidence.rawText, evidence.rawText, emptyList()))
        val enrichment = screenshotAiEnrichment.enrichScreenshot(
            captureKey = "review-retry:${evidence.id}", assetId = evidence.assetId, candidates = candidates,
            openImage = asset?.let { stored -> { privateEvidenceStore.open(stored) } }
        )
        if (captureReviewRepository.get(taskKey)?.state != com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewState.PENDING)
            return@withContext "这条记录已在识别期间处理，未重复写入"
        val feedback = screenshotEvidenceCoordinator.retryCaptureWithFeedback(
            evidence = evidence, recognized = enrichment.candidates,
            ai = enrichment.modelCandidate, failure = enrichment.failureReason
        )
        val saved = database.screenshotEvidenceDao().findById(evidence.id)
        if (feedback.decision in setOf(
                com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureDecision.IMPORTED,
                com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureDecision.DUPLICATE)) {
            saved?.linkedExpenseId?.let { expenseId ->
                captureReviewRepository.completeImported(taskKey, false, expenseId,
                    feedback.decision == com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureDecision.DUPLICATE,
                    "模型重新识别完成", System.currentTimeMillis())
            }
        }
        if (feedback.decision == com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureDecision.IGNORED) {
            val reason = "模型判断该图片不是交易截图，未写入账本"
            val code = com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewIssueCode.MODEL_NOT_TRANSACTION
            captureReviewRepository.createPending(review.copy(
                reasonCode = code, reasonMessage = reason,
                draft = com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewDraft(rawText = evidence.rawText),
                issues = listOf(com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewIssue(code, reason)),
                updatedAt = System.currentTimeMillis()
            ))
            return@withContext reason
        }
        feedback.userFacingReason.ifBlank { "模型判断这不是可录入的交易截图" }
    }

    override fun onCreate() {
        super.onCreate()
        val screenshotCaptureProcess = isScreenshotCaptureProcess()
        if (!screenshotCaptureProcess && android.os.Build.VERSION.SDK_INT >= 34) {
            runCatching { captureServiceDiagnostics.start() }
        }
        if (screenshotCaptureProcess) {
            // ML Kit 的 AndroidX Startup provider 只在主进程自动初始化；独立截图进程必须
            // 在创建任何 TextRecognizer 前显式初始化，否则会收到截图却无法进入 OCR。
            MlKit.initialize(applicationContext)
        }
        appSkinPreferenceStore = AppSkinPreferenceStore(applicationContext)
        appFontSizePreferenceStore = AppFontSizePreferenceStore(applicationContext)
        ledgerMutationGate = LedgerMutationGate()
        database = Room.databaseBuilder(
            applicationContext,
            AppDatabase::class.java,
            "expense_capture.db"
        ).addMigrations(*AppDatabase.MIGRATIONS)
            .enableMultiInstanceInvalidation()
            .build()
        val evidenceLinkIntegrityService = EvidenceLinkIntegrityService(
            screenshotEvidenceDao = database.screenshotEvidenceDao(),
            notificationEvidenceDao = database.notificationEvidenceDao()
        )
        privateLedgerAccess = PrivateLedgerAccessController()
        privateLedgerTotp = PrivateLedgerTotpStore(applicationContext)
        repository = ExpenseRepositoryImpl(
            expenseDao = database.expenseDao(),
            visibility = privateLedgerAccess.visibility
        )
        categoryRepository = CategoryRepositoryImpl(database.categoryDao())
        ledgerQueries = RoomLedgerQueryRepository(
            expenseDao = database.expenseDao(),
            visibility = privateLedgerAccess.visibility
        )
        exchangeRateSnapshots = ExchangeRateSnapshotService(
            store = RoomExchangeRateStore(
                rates = database.dailyExchangeRateDao(),
                expenses = database.expenseDao()
            ),
            client = FrankfurterExchangeRateClient(),
            scheduler = ExchangeRateRefreshScheduler(applicationContext)
        )
        ledgerMutations = RoomLedgerMutationService(
            expenseDao = database.expenseDao(),
            merchantLearningDao = database.merchantLearningDao(),
            subscriptionDao = database.subscriptionDao(),
            transactionRunner = object : LedgerTransactionRunner {
                override suspend fun <T> run(block: suspend () -> T): T =
                    database.withTransaction { block() }
            },
            detachDeletedEvidence = evidenceLinkIntegrityService::detachDeletedExpense,
            rateSnapshots = exchangeRateSnapshots,
            ledgerLearningDao = database.ledgerLearningDao(),
            correctionLearningDao = database.correctionLearningDao(),
            personalMemoryEnabled = { screenshotAiSettings.isPersonalCategoryMemoryEnabled() },
            correctionLearningWriter = RoomCorrectionLearningWriter(
                dao = database.correctionLearningDao(),
                importedEvidenceForExpense = database.screenshotEvidenceDao()::importedForExpense,
                aiLearningEnabled = { screenshotAiSettings.isLedgerLearningEnabled() },
                personalMemoryEnabled = { screenshotAiSettings.isPersonalCategoryMemoryEnabled() },
                ruleDao = database.ledgerLearningDao()
            ),
            correctionLearningRecorder = NoopLedgerCorrectionLearningRecorder,
            correctionScope = correctionLearningScope,
            onAutomaticCorrectionRecorded = { LedgerLearningScheduler.enqueue(applicationContext) },
            onAutomaticCorrectionRecoveryNeeded = {
                CorrectionLearningBackfillScheduler.enqueue(applicationContext)
            },
            mutationGate = ledgerMutationGate,
            categoryCatalogProvider = categoryRepository::currentRuntimeCatalog,
            auditOneShotSourcesWhenEmpty = { !filesDir.resolve(com.nanzhufeng.expensecapture.data.recovery.CaptureSourceReconciliationReceipt.FILE_NAME).exists() },
            onOneShotSourcesReconciled = com.nanzhufeng.expensecapture.data.recovery.CaptureSourceReconciliationReceipt(
                filesDir.resolve(com.nanzhufeng.expensecapture.data.recovery.CaptureSourceReconciliationReceipt.FILE_NAME))::record,
            categoryRecoveryUndoLog = com.nanzhufeng.expensecapture.data.recovery.CategoryRecoveryUndoLog(filesDir.resolve("category-recovery-undo"))
        )
        dataClearCoordinator = DataClearCoordinator(
            mutationGate = ledgerMutationGate,
            transactionRunner = { block -> database.withTransaction { block() } },
            clearLedger = {
                database.notificationEvidenceDao().deleteAll() +
                    database.screenshotEvidenceDao().deleteAll() +
                    database.expenseDao().deleteAll()
            },
            clearLearning = {
                database.merchantLearningDao().deleteProfiles() +
                    database.merchantLearningDao().deleteWeights() +
                    database.ledgerLearningDao().deleteCorrections() +
                    database.ledgerLearningDao().deleteRules() +
                    database.correctionLearningDao().deleteEvents() +
                    database.correctionLearningDao().deleteMemories() +
                    database.correctionLearningDao().deleteJobs()
            },
            clearCustomCategories = { database.categoryDao().deleteCustom() },
            clearSubscriptions = {
                database.subscriptionDao().deleteAllOccurrences() +
                    database.subscriptionDao().deleteAllPlans()
            }
        )
        subscriptionPlanRepository = SubscriptionPlanRepositoryImpl(database.subscriptionDao())
        subscriptionCoordinator = SubscriptionCoordinator(
            subscriptionDao = database.subscriptionDao(),
            expenseRepository = repository,
            mutations = ledgerMutations
        )
        val enqueueCloudSyncAfterChange = {
            NanfengCloudSyncScheduler.enqueueAfterLocalChange(applicationContext)
        }
        subscriptionEditorDraftStore = SharedPreferencesSubscriptionEditorDraftStore(
            applicationContext,
            enqueueCloudSyncAfterChange
        )
        imageImportReviewDraftStore = AsyncImageImportReviewDraftStore(
            SharedPreferencesImageImportReviewDraftStore(applicationContext),
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)
        )
        captureReviewRepository = RoomCaptureReviewRepository(
            dao = database.captureReviewDao(),
            screenshotEvidenceDao = database.screenshotEvidenceDao(),
            notificationEvidenceDao = database.notificationEvidenceDao(),
            runInTransaction = { block -> database.withTransaction { block() } },
            categoryCatalogs = categoryRepository.observeEnabledGroups()
                .map { groups -> groups.toRuntimeCategoryCatalog() },
            categoryCatalogSnapshot = categoryRepository::currentRuntimeCatalog
        )
        notificationCaptureCoordinator = NotificationCaptureCoordinator(
            RoomNotificationCapturePersistence(
                evidenceDao = database.notificationEvidenceDao(),
                mutations = ledgerMutations,
                subscriptionCoordinator = subscriptionCoordinator,
                mutationGate = ledgerMutationGate
            ),
            mutationGate = ledgerMutationGate,
            reviewRepository = captureReviewRepository
        )
        val screenshotPreferences = SharedPreferencesScreenshotCapturePreferences(
            applicationContext,
            enqueueCloudSyncAfterChange
        )
        val notificationSetupStore = SharedPreferencesNotificationSourceSetupStore(
            applicationContext,
            enqueueCloudSyncAfterChange
        )
        val evidenceRoot = filesDir.resolve("evidence")
        evidenceGenerationStore = EvidenceGenerationStore(evidenceRoot)
        privateEvidenceStore = PrivateEvidenceStore(
            root = evidenceRoot,
            dao = database.evidenceAssetDao(),
            generationStore = evidenceGenerationStore
        )
        evidenceStorageRepository = EvidenceStorageRepository(
            assetDao = database.evidenceAssetDao(),
            screenshotEvidenceDao = database.screenshotEvidenceDao(),
            clearOriginal = privateEvidenceStore::clearConfirmedWithOutcome,
            activeFileBytes = privateEvidenceStore::activeOriginalByteSize,
            residualCleanupSummary = privateEvidenceStore::residualCleanupSummary,
            retryResidualCleanup = privateEvidenceStore::retryResidualCleanup
        )
        captureReviewCoordinator = CaptureReviewCoordinator(
            repository = captureReviewRepository,
            mutations = ledgerMutations,
            categoryCatalogProvider = categoryRepository::currentRuntimeCatalog,
            writeGate = CaptureReviewWriteGate { block -> ledgerMutationGate.withWritePermit { block() } }
        )
        captureReviewPromptPresenter = CaptureReviewPromptPresenter(applicationContext)
        screenshotEvidenceCoordinator = ScreenshotEvidenceCoordinator(
            RoomScreenshotCapturePersistence(
                evidenceDao = database.screenshotEvidenceDao(),
                mutations = ledgerMutations,
                subscriptionCoordinator = subscriptionCoordinator,
                mutationGate = ledgerMutationGate,
                readExpense = database.expenseDao()::findById
            ),
            mutationGate = ledgerMutationGate,
            reviewRepository = captureReviewRepository,
            categoryCatalogProvider = categoryRepository::currentRuntimeCatalog,
            modelRequired = true,
            learnedFieldsFor = { event ->
                if (!screenshotAiSettings.isPersonalCategoryMemoryEnabled()) {
                    com.nanzhufeng.expensecapture.data.screenshot.LearnedCaptureFields()
                } else {
                    val dao = database.correctionLearningDao()
                    val corrections = dao.listAllEvents()
                    val currentCatalog = categoryRepository.currentRuntimeCatalog()
                    val category = resolvePersonalCategoryPreference(event, dao, corrections, currentCatalog) { id ->
                        database.expenseDao().findById(id)?.let { row -> CategoryChoice(row.l1Category, row.l2Category) }
                    }?.choice
                    val type = com.nanzhufeng.expensecapture.data.repository.resolvePersonalEventTypePreference(event, dao, corrections)
                    val fields = com.nanzhufeng.expensecapture.data.repository.resolvePersonalFieldPreference(event, dao, corrections)
                    val rule = applyPersonalCategoryRuleHit(event,
                        matchingLearningRules(event.normalizedMerchant, com.nanzhufeng.expensecapture.data.repository.projectPersonalRulesFromSources(
                            database.ledgerLearningDao().listAllRules(), database.ledgerLearningDao().listAllCorrections(), corrections)), currentCatalog)
                    com.nanzhufeng.expensecapture.data.screenshot.LearnedCaptureFields(
                        category ?: rule?.event?.let { CategoryChoice(it.l1Category, it.l2Category) },
                        type ?: rule?.event?.eventType?.takeIf { it != event.eventType },
                        com.nanzhufeng.expensecapture.data.repository.PersonalFieldPreference(
                            fields.source ?: rule?.event?.sourceType?.takeIf { it != event.sourceType },
                            fields.currencyCode ?: rule?.event?.currencyCode?.takeIf { it != event.currencyCode },
                            fields.remark ?: rule?.event?.userRemark?.takeIf { it != event.userRemark }
                        )
                    )
                }
            },
            onTiming = { stage, ms -> android.util.Log.i("NanfengCaptureTiming", "stage=$stage durationMs=$ms") },
            onDecisionDiagnostic = { diagnostic ->
                Log.i(
                    "NanfengScreenshotDecision",
                    "capture=${diagnostic.captureKey} aiStructured=${diagnostic.hasAiStructuredFields} " +
                        "typedAi=${diagnostic.hasTypedAiCandidate} merchant=${diagnostic.typedAiMerchant} " +
                        "nonZeroAmount=${diagnostic.typedAiNonZeroAmount} " +
                        "category=${diagnostic.resolvedCategory ?: "unresolved"} " +
                        "action=${diagnostic.action} reason=${diagnostic.reason} events=${diagnostic.eventCount}"
                )
            }
        )
        if (Application.getProcessName() == packageName) oneShotRecovery = correctionLearningScope.launch {
            runCatching {
                val count = ledgerMutations.reconcileOneShotCaptureSources()
                com.nanzhufeng.expensecapture.data.recovery.CaptureSourceReconciliationReceipt(
                    filesDir.resolve(com.nanzhufeng.expensecapture.data.recovery.CaptureSourceReconciliationReceipt.FILE_NAME)).confirmCommitted { database.expenseDao().listAll() }
                count
            }
                .onSuccess { count -> Log.i("NanfengOneShot", "capture source reconciliation updated=$count") }
                .onFailure { Log.w("NanfengOneShot", "capture source reconciliation deferred") }
            runCatching { screenshotEvidenceCoordinator.recoverInterruptedWindowCaptures() }
                .onFailure { Log.w("NanfengOneShot", "interrupted evidence recovery deferred") }
        }
        imageEvidenceIngestion = ImageEvidenceIngestion(
            store = privateEvidenceStore,
            recognize = { open, fastScreenshotMode ->
                ImageTextRecognizer.recognizeOcrCandidatesFromInput(open, fastScreenshotMode)
            },
            recognizeWithPreliminary = { open, fastScreenshotMode, onPreliminaryCandidates ->
                ImageTextRecognizer.recognizeOcrCandidatesFromInput(
                    open = open,
                    fastScreenshotMode = fastScreenshotMode,
                    onPreliminaryCandidates = onPreliminaryCandidates
                )
            }
        )
        screenshotAiSettings = SecureScreenshotAiSettings(applicationContext)
        screenshotAiUsageController = ScreenshotAiUsageController(
            settings = screenshotAiSettings,
            registry = ScreenshotAiProviderRegistry(),
            usageDao = database.aiUsageDao(),
            correctionLearningDao = database.correctionLearningDao()
        )
        ledgerLearningCoordinator = LedgerLearningCoordinator(
            settings = screenshotAiSettings,
            registry = ScreenshotAiProviderRegistry(),
            dao = database.ledgerLearningDao(),
            categoryCatalog = categoryRepository::currentRuntimeCatalog,
            usageDao = database.aiUsageDao(),
            correctionLearningDao = database.correctionLearningDao()
        )
        correctionLearningHistoricalBackfill = CorrectionLearningHistoricalBackfill(
            expenseDao = database.expenseDao(),
            correctionDao = database.correctionLearningDao(),
            transactionRunner = object : LedgerTransactionRunner {
                override suspend fun <T> run(block: suspend () -> T): T = database.withTransaction { block() }
            }
        )
        screenshotAiEnrichment = ScreenshotAiEnrichmentCoordinator(
                settings = screenshotAiSettings,
                registry = ScreenshotAiProviderRegistry(),
                audit = RoomScreenshotAiAuditStore(
                    usageDao = database.aiUsageDao(),
                    analysisDao = database.aiAnalysisDao()
                ),
                categoryCatalogProvider = categoryRepository::currentRuntimeCatalog,
                canResolveLearnedFields = screenshotEvidenceCoordinator::canResolveModelFields,
                personalContextProvider = {
                    if (!screenshotAiSettings.isPersonalCategoryMemoryEnabled()) "" else {
                        ScreenshotAiPersonalLearningContext.build(
                            correctionEvents = database.correctionLearningDao().observeRecentEvents(100).first(),
                            rules = database.ledgerLearningDao().listAllRules()
                        )
                    }
                }
            )
        screenshotAutoCaptureManager = ScreenshotAutoCaptureManager(
            applicationContext,
            screenshotPreferences,
            screenshotEvidenceCoordinator,
            imageEvidenceIngestion,
            captureReviewPromptPresenter,
            aiEnrichment = screenshotAiEnrichment,
            openPrivateEvidence = privateEvidenceStore::open,
            pipelineAudit = RoomScreenshotPipelineAudit(
                applicationContext,
                database.screenshotPipelineStageDao()
            )
        )
        // 截图前台服务与内容 Job 位于独立进程。到这里，截图识别、裁决、提示及写入所需
        // 依赖已经完整；不得继续启动订阅、备份恢复和通用维护任务，避免双进程重复调度。
        // Retire persisted MediaStore jobs on upgrade, including capture-process cold starts.
        ScreenshotCaptureTriggerScheduler.cancel(applicationContext)
        ScreenshotCaptureForegroundService.stop(applicationContext)
        if (screenshotCaptureProcess) return
        notificationSourceSetupRepository = NotificationSourceSetupRepository(
            installedPackages = ::installedNotificationSourcePackages,
            guidedStore = notificationSetupStore,
            evidence = database.notificationEvidenceDao().observeAll()
        )
        temporaryFileStore = AppTemporaryFileStore(cacheDir)
        backupTemporaryOperations = AppBackupTemporaryOperations(temporaryFileStore)
        backupFormatTemporaryOperations = AppBackupFormatTemporaryOperations(temporaryFileStore)
        portableArchiveTemporaryOperations = AppPortableArchiveTemporaryOperations(temporaryFileStore)
        fullBackupRepository = FullBackupRepository(
            database = database,
            settingsStore = SharedPreferencesAppSettingsSnapshotStore(screenshotPreferences, notificationSetupStore),
            draftStore = subscriptionEditorDraftStore,
            privateEvidenceStore = privateEvidenceStore,
            appVersion = {
                packageManager.getPackageInfo(packageName, 0).versionName ?: "unknown"
            },
            archiveWriter = com.nanzhufeng.expensecapture.data.backup.FullBackupArchiveWriter { snapshot, output, password ->
                com.nanzhufeng.expensecapture.data.backup.FullBackupArchive.write(snapshot, output, password, backupTemporaryOperations)
            }
        )
        val restoreJournalStore = FileRestoreJournalStore(evidenceRoot.resolve("restore-journal"))
        fullBackupRestoreCoordinator = FullBackupRestoreCoordinator(
            store = RoomFullBackupRestoreStore(
                daoBundle = AppDatabaseRoomRestoreDaoBundle(database),
                backupRepository = fullBackupRepository,
                settingsStore = SharedPreferencesAppSettingsSnapshotStore(screenshotPreferences, notificationSetupStore),
                draftStore = subscriptionEditorDraftStore,
                generations = evidenceGenerationStore,
                rollbackDirectory = evidenceRoot.resolve("restore-rollbacks"),
                tempOperations = backupTemporaryOperations,
                pause = {
                    screenshotAutoCaptureManager.stopObserving()
                    SubscriptionScheduler.pause(applicationContext)
                },
                resume = {
                    SubscriptionScheduler.ensureScheduled(applicationContext)
                    ScreenshotCaptureTriggerScheduler.reconcileDesiredState(applicationContext)
                    ScreenshotCaptureForegroundService.startIfEnabled(applicationContext)
                }
            ),
            journalStore = restoreJournalStore,
            availableBytes = { filesDir.usableSpace },
            archiveInspector = { file, password ->
                com.nanzhufeng.expensecapture.data.backup.FullBackupArchive.inspect(
                    file, password, com.nanzhufeng.expensecapture.data.backup.ArchiveSafetyLimits(), backupTemporaryOperations
                )
            },
            runtimeController = CompensatingRestoreRuntimeController(
                acquireGateLease = { ledgerMutationGate.pauseAndAwaitIdle() },
                stopScreenshotCapture = {
                        screenshotAutoCaptureManager.stopObserving()
                        ScreenshotCaptureTriggerScheduler.cancel(applicationContext)
                        ScreenshotCaptureForegroundService.stop(applicationContext)
                },
                cancelSubscriptions = { SubscriptionScheduler.pause(applicationContext) },
                resumeSubscriptions = { SubscriptionScheduler.ensureScheduled(applicationContext) },
                startScreenshotCapture = {
                    ScreenshotCaptureTriggerScheduler.reconcileDesiredState(applicationContext)
                    ScreenshotCaptureForegroundService.startIfEnabled(applicationContext)
                }
            )
        )
        nanfengGoogleSignInClient = AndroidGoogleSignInClient(
            applicationContext,
            BuildConfig.NANFENG_CLOUD_GOOGLE_SERVER_CLIENT_ID
        )
        nanfengCloudSyncCoordinator = NanfengCloudSyncCoordinator(
            gateway = SupabaseNanfengCloudGateway(
                SupabaseCloudConfig(
                    url = BuildConfig.NANFENG_CLOUD_URL,
                    publishableKey = BuildConfig.NANFENG_CLOUD_PUBLISHABLE_KEY,
                    phoneAuthEnabled = BuildConfig.NANFENG_CLOUD_PHONE_AUTH_ENABLED
                )
            ),
            credentialStore = AndroidKeystoreCloudCredentialStore(applicationContext),
            snapshotBridge = FullBackupCloudSnapshotBridge(
                backupRepository = fullBackupRepository,
                restoreCoordinator = fullBackupRestoreCoordinator,
                cacheDirectory = cacheDir.resolve("nanfeng-cloud")
            ),
            onSignedIn = { NanfengCloudSyncScheduler.enable(applicationContext) },
            onSignedOut = { NanfengCloudSyncScheduler.disable(applicationContext) }
        )
        nanfengCloudStructuredDataObserver = NanfengCloudStructuredDataObserver(
            enqueueCloudSyncAfterChange
        ).also(database.invalidationTracker::addObserver)
        if (nanfengCloudSyncCoordinator.state.value is CloudSyncState.Ready) {
            NanfengCloudSyncScheduler.enable(applicationContext)
            // 承接主进程未存活期间由截图进程或系统任务写入的结构化数据。
            NanfengCloudSyncScheduler.enqueueAfterLocalChange(applicationContext)
        }
        // 必须在截图观察和订阅补记启动前完成上一轮未完成恢复的回滚。
        val runtimeResumeStillPending = runBlocking(Dispatchers.IO) {
            fullBackupRestoreCoordinator.recoverIfNeeded()
            restoreJournalStore.read()?.phase in setOf(
                com.nanzhufeng.expensecapture.data.backup.RestorePhase.COMPLETE_PENDING_RESUME,
                com.nanzhufeng.expensecapture.data.backup.RestorePhase.ROLLBACK_PENDING_RESUME
            )
        }
        if (runtimeResumeStillPending) return
        HistoricalEvidenceBackfillScheduler.ensureScheduled(applicationContext)
        CorrectionLearningBackfillScheduler.enqueue(applicationContext)
        // 已保留的修正会在版本更新后获得新的本地归纳能力；冷启动必须重新检查，不能要求用户
        // 再做一笔无关修正才唤醒学习链路。
        LedgerLearningScheduler.enqueue(applicationContext)
        SubscriptionScheduler.ensureScheduled(applicationContext)
        AppTemporaryFileMaintenanceScheduler.ensureScheduled(applicationContext)
        // 内容 Job 自己负责处理后重挂；Application 冷启动可能正由该 Job 拉起，
        // 此处不得再次 schedule/cancel，否则会在 OCR 前取消系统唤醒链路。
        ScreenshotCaptureForegroundService.startIfEnabled(applicationContext)
    }

    private fun isScreenshotCaptureProcess(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            Application.getProcessName().endsWith(SCREENSHOT_CAPTURE_PROCESS_SUFFIX)

    suspend fun captureFullBackupSnapshot(): FullBackupCaptureResult = fullBackupRepository.captureSnapshot()

    fun nanfengCloudSyncCoordinatorOrNull(): NanfengCloudSyncCoordinator? =
        if (::nanfengCloudSyncCoordinator.isInitialized) nanfengCloudSyncCoordinator else null

    suspend fun previewFullBackupExport(): FullBackupExportPreview = fullBackupRepository.previewExport(includeOriginalImages = false)

    suspend fun exportFullBackup(output: OutputStream, password: CharArray?): FullBackupWriteResult =
        fullBackupRepository.export(output, password, includeOriginalImages = false)

    suspend fun inspectAndStageFullBackup(input: File, password: CharArray?): FullBackupInspection =
        fullBackupRestoreCoordinator.inspectAndStage(input, password)

    suspend fun previewFullBackupRestore(staged: com.nanzhufeng.expensecapture.data.backup.StagedFullBackup): RestorePreview =
        fullBackupRestoreCoordinator.preview(staged)

    suspend fun restoreFullBackup(
        staged: com.nanzhufeng.expensecapture.data.backup.StagedFullBackup,
        mode: RestoreMode
    ): RestoreResult = fullBackupRestoreCoordinator.restore(staged, mode)

    suspend fun clearSelectedData(selection: DataClearSelection): DataClearSummary =
        dataClearCoordinator.clear(selection)

    suspend fun restorePortableLedger(data: PortableSubscriptionArchiveData): PortableLedgerRestoreResult =
        database.withTransaction {
            val expenseDao = database.expenseDao()
            val subscriptionDao = database.subscriptionDao()
            var restoredExpenses = 0
            var restoredPlans = 0
            var restoredOccurrences = 0

            data.expenses.forEach { portableExpense ->
                val existing = portableExpense.importEvidence.takeIf { it.isNotBlank() }
                    ?.let { evidence -> expenseDao.findByImportEvidence(evidence) }
                    ?: expenseDao.findByDedupGroupId(portableExpense.dedupGroupId)
                if (existing == null) {
                    expenseDao.insert(portableExpense.copy(id = 0))
                    restoredExpenses++
                }
            }
            data.plans.forEach { portablePlan ->
                val existing = subscriptionDao.findPlanByKey(portablePlan.planKey)
                if (existing == null) {
                    subscriptionDao.insertPlan(portablePlan.copy(id = 0))
                    restoredPlans++
                } else {
                    subscriptionDao.updatePlan(portablePlan.copy(id = existing.id))
                }
            }
            data.occurrences.forEach { portableOccurrence ->
                val plan = subscriptionDao.findPlanByKey(portableOccurrence.planKey) ?: return@forEach
                val expense = expenseDao.findByImportEvidence(portableOccurrence.expenseImportEvidence) ?: return@forEach
                val inserted = subscriptionDao.insertOccurrenceIgnore(
                    com.nanzhufeng.expensecapture.data.db.SubscriptionOccurrenceEntity(
                        planId = plan.id,
                        periodKey = portableOccurrence.periodKey,
                        scheduledAt = portableOccurrence.scheduledAt,
                        expenseId = expense.id
                    )
                )
                if (inserted != -1L) restoredOccurrences++
            }
            PortableLedgerRestoreResult(restoredExpenses, restoredPlans, restoredOccurrences)
        }

    private fun installedNotificationSourcePackages(): Set<String> =
        NotificationSourcePlatform.entries
            .filter { platform -> isPackageInstalled(platform.packageName) }
            .mapTo(mutableSetOf()) { it.packageName }

    private fun isPackageInstalled(packageName: String): Boolean = try {
        packageManager.getApplicationInfo(packageName, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    private companion object {
        const val SCREENSHOT_CAPTURE_PROCESS_SUFFIX = ":screenshot_capture"
    }
}

data class PortableLedgerRestoreResult(
    val restoredExpenses: Int,
    val restoredPlans: Int,
    val restoredOccurrences: Int
)
