package com.nanzhufeng.expensecapture

import android.Manifest
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.hardware.biometrics.BiometricManager
import com.nanzhufeng.expensecapture.feedback.DynamicIslandWindow
import com.nanzhufeng.expensecapture.feedback.IslandAction
import com.nanzhufeng.expensecapture.feedback.IslandKind
import com.nanzhufeng.expensecapture.feedback.IslandNotice
import android.hardware.biometrics.BiometricPrompt
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nanzhufeng.expensecapture.data.backup.BackupFormat
import com.nanzhufeng.expensecapture.data.backup.BackupFormatDetector
import com.nanzhufeng.expensecapture.data.backup.FullBackupInspection
import com.nanzhufeng.expensecapture.data.backup.FullBackupWriteResult
import com.nanzhufeng.expensecapture.data.backup.RestoreMode
import com.nanzhufeng.expensecapture.data.backup.RestoreResult
import com.nanzhufeng.expensecapture.data.backup.StagedFullBackup
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.db.ScreenshotEvidenceEntity
import com.nanzhufeng.expensecapture.data.evidence.PendingManualImageEvidence
import com.nanzhufeng.expensecapture.data.evidence.ManualImageCommitResult
import com.nanzhufeng.expensecapture.data.importexport.ImageLedgerExporter
import com.nanzhufeng.expensecapture.data.importexport.ImageImportOutcome
import com.nanzhufeng.expensecapture.data.importexport.ImageImportOutcomeKind
import com.nanzhufeng.expensecapture.data.importexport.ExportDateRange
import com.nanzhufeng.expensecapture.data.importexport.ExportOperationUiGate
import com.nanzhufeng.expensecapture.data.importexport.LedgerExportFileName
import com.nanzhufeng.expensecapture.data.importexport.ImportReport
import com.nanzhufeng.expensecapture.data.importexport.PortableSubscriptionArchive
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureTriggerScheduler
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureForegroundService
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotBackgroundStartupSupport
import com.nanzhufeng.expensecapture.data.notification.NotificationSourcePlatform
import com.nanzhufeng.expensecapture.data.repository.toRuntimeCategoryCatalog
import com.nanzhufeng.expensecapture.domain.model.ParsedExpenseEvent
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerDateRanges
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerRangePreset
import com.nanzhufeng.expensecapture.domain.model.SourceType
import com.nanzhufeng.expensecapture.ui.analytics.AnalyticsScreen
import com.nanzhufeng.expensecapture.ui.analytics.ReportDetailScreen
import com.nanzhufeng.expensecapture.ui.capture.LedgerSearchScreen
import com.nanzhufeng.expensecapture.ui.capture.CapturePanelScreen
import com.nanzhufeng.expensecapture.ui.capture.ExpenseEditScreen
import com.nanzhufeng.expensecapture.ui.capture.createNewManualExpenseDraft
import com.nanzhufeng.expensecapture.ui.capture.toEditorDraft
import com.nanzhufeng.expensecapture.ui.capture.LedgerDateFilter
import com.nanzhufeng.expensecapture.ui.capture.rememberLedgerInteractionState
import com.nanzhufeng.expensecapture.ui.common.AppSurfaceBackground
import com.nanzhufeng.expensecapture.ui.common.FileOperationDialog
import com.nanzhufeng.expensecapture.ui.common.FileOperationUiState
import com.nanzhufeng.expensecapture.ui.common.ModalBackdropHost
import com.nanzhufeng.expensecapture.ui.common.modalBackdropContentLayer
import com.nanzhufeng.expensecapture.ui.common.softCircleShadow
import com.nanzhufeng.expensecapture.ui.common.softLayerShadow
import com.nanzhufeng.expensecapture.ui.home.HomeScreen
import com.nanzhufeng.expensecapture.ui.home.detailRange
import com.nanzhufeng.expensecapture.ui.home.rememberSpendingCalendarUiState
import com.nanzhufeng.expensecapture.ui.navigation.AppOverlay
import com.nanzhufeng.expensecapture.ui.navigation.LedgerEntryMode
import com.nanzhufeng.expensecapture.ui.navigation.MainBottomBar
import com.nanzhufeng.expensecapture.ui.navigation.RootPageHost
import com.nanzhufeng.expensecapture.ui.navigation.MainTab
import com.nanzhufeng.expensecapture.ui.navigation.SystemGestureNavigationPolicy
import com.nanzhufeng.expensecapture.ui.settings.CategoryManagerScreen
import com.nanzhufeng.expensecapture.ui.settings.BackupRestoreScreen
import com.nanzhufeng.expensecapture.ui.settings.BackupRestoreStep
import com.nanzhufeng.expensecapture.ui.settings.BackupRestoreUiState
import com.nanzhufeng.expensecapture.ui.settings.EvidenceStorageManagementUiState
import com.nanzhufeng.expensecapture.ui.settings.BackupExportRequest
import com.nanzhufeng.expensecapture.ui.settings.BackupInputRoute
import com.nanzhufeng.expensecapture.ui.settings.FULL_BACKUP_DOCUMENT_MIME
import com.nanzhufeng.expensecapture.ui.settings.RestoreStageSession
import com.nanzhufeng.expensecapture.ui.settings.OwnedStageReference
import com.nanzhufeng.expensecapture.ui.settings.closeStagesOnIo
import com.nanzhufeng.expensecapture.ui.settings.SettingsScreen
import com.nanzhufeng.expensecapture.ui.settings.ImageImportReviewUiState
import com.nanzhufeng.expensecapture.ui.settings.fullBackupDocumentName
import com.nanzhufeng.expensecapture.ui.settings.backupInputRoute
import com.nanzhufeng.expensecapture.ui.settings.backupRestoreLeaveMessage
import com.nanzhufeng.expensecapture.ui.settings.canLeaveBackupRestore
import com.nanzhufeng.expensecapture.ui.settings.tableImportMimeTypes
import com.nanzhufeng.expensecapture.ui.settings.SubscriptionPlansScreen
import com.nanzhufeng.expensecapture.ui.theme.ExpenseCaptureTheme
import com.nanzhufeng.expensecapture.ui.theme.AppSkin
import com.nanzhufeng.expensecapture.viewmodel.CategoryManagerViewModel
import com.nanzhufeng.expensecapture.viewmodel.AppNavigationViewModel
import com.nanzhufeng.expensecapture.viewmodel.AppCurrentDateClock
import com.nanzhufeng.expensecapture.viewmodel.AnalyticsViewModel
import com.nanzhufeng.expensecapture.viewmodel.CapturePanelViewModel
import dev.chrisbanes.haze.HazeDefaults
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
import com.nanzhufeng.expensecapture.viewmodel.HomeViewModel
import com.nanzhufeng.expensecapture.viewmodel.LedgerViewModel
import com.nanzhufeng.expensecapture.viewmodel.LedgerEntryFilters
import com.nanzhufeng.expensecapture.viewmodel.LedgerGroupMode
import com.nanzhufeng.expensecapture.viewmodel.LedgerPresentationMode
import com.nanzhufeng.expensecapture.viewmodel.ReportDetailViewModel
import com.nanzhufeng.expensecapture.viewmodel.SubscriptionPlansViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDateTime
import java.time.LocalDate
import java.time.ZoneId

class MainActivity : ComponentActivity() {
    private lateinit var dataTransfer: MainActivityDataTransfer
    private val exportOperationUiGate = ExportOperationUiGate()
    private val appCurrentDateClock = AppCurrentDateClock()
    companion object {
        const val EXTRA_CAPTURE_REVIEW_TASK_KEY = "capture_review_task_key"
        const val EXTRA_CAPTURE_EXPENSE_ID = "capture_expense_id"
        private const val TAG = "ExpenseImageImport"
    }

    private lateinit var importDataLauncher: ActivityResultLauncher<Array<String>>
    private lateinit var importImagesLauncher: ActivityResultLauncher<Array<String>>
    private lateinit var exportCsvLauncher: ExportFileLauncher
    private lateinit var exportXlsxLauncher: ExportFileLauncher
    private lateinit var exportImageLauncher: ExportFileLauncher
    private lateinit var exportImageBundleLauncher: ExportFileLauncher
    private lateinit var exportFullBackupLauncher: ExportFileLauncher
    private lateinit var rememberedExportPicker: RememberedExportFilePicker
    private lateinit var exportDirectorySettings: ExportDirectorySettings
    private lateinit var restoreFullBackupLauncher: ActivityResultLauncher<Array<String>>
    private lateinit var screenshotImagePermissionLauncher: ActivityResultLauncher<String>
    private var screenshotOverlaySettingsRequested = false
    private var pendingExportRows: List<ExpenseEntity> = emptyList()
    private var onImportReportUpdated: ((ImportReport) -> Unit)? = null
    private var onPendingImageEventsUpdated: ((List<ParsedExpenseEvent>) -> Unit)? = null
    private var onImportProgressUpdated: ((String?) -> Unit)? = null
    private var onFileOperationStateUpdated: ((FileOperationUiState?) -> Unit)? = null
    private var onNotificationPermissionUpdated: ((Boolean) -> Unit)? = null
    private var onNotificationSourceSettingsReturned: ((NotificationSourcePlatform) -> Unit)? = null
    private var pendingNotificationSourcePlatform: NotificationSourcePlatform? = null
    private var onScreenshotCaptureEnabledUpdated: ((Boolean) -> Unit)? = null
    private var onScreenshotAutoDeleteEnabledUpdated: ((Boolean) -> Unit)? = null
    private var onScreenshotAutoDeletePermissionUpdated: ((Boolean) -> Unit)? = null
    private var pendingManualImageEvidence: List<PendingManualImageEvidence> = emptyList()
    private var onBackupRestoreStateUpdated: ((BackupRestoreUiState) -> Unit)? = null
    private var onBackupPasswordClearRequested: (() -> Unit)? = null
    private var pendingBackupRequest: BackupExportRequest? = null
    private var pendingRestoreUri: Uri? = null
    private val restoreStageSession = RestoreStageSession<StagedFullBackup>()
    private var restoreSessionToken = 0L
    private var restoreInspectionJob: Job? = null
    private var restoreExecutionJob: Job? = null
    private var pendingCaptureReviewTaskKey by mutableStateOf<String?>(null)
    private var pendingCaptureExpenseId by mutableStateOf<Long?>(null)
    private val islandWindow by lazy { DynamicIslandWindow(this, token = { window.decorView.windowToken }) }


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SystemGestureNavigationPolicy.apply(window)
        forwardCaptureReviewIntent(intent)
        val app = application as ExpenseCaptureApplication
        dataTransfer = MainActivityDataTransfer(app, contentResolver)
        registerDataLaunchers(app)

        setContent {
            LaunchedEffect(appCurrentDateClock) {
                appCurrentDateClock.monitor()
            }
            val currentDate by appCurrentDateClock.currentDate.collectAsState()
            val privateLedgerVisibility by app.privateLedgerAccess.visibility.collectAsState()
            var privateLedgerAuthenticatorConfigured by remember { mutableStateOf(app.privateLedgerTotp.configured) }
            var selectedSkin by remember { mutableStateOf(app.appSkinPreferenceStore.read()) }
            var selectedFontSize by remember { mutableStateOf(app.appFontSizePreferenceStore.read()) }
            val navigationViewModel: AppNavigationViewModel = viewModel()
            val navigationState by navigationViewModel.state.collectAsState()
            var settledRootTab by remember { mutableStateOf(navigationState.selectedTab) }
            var settingsRootVisible by remember { mutableStateOf(true) }
            ExpenseCaptureTheme(
                skin = selectedSkin,
                fontSize = selectedFontSize,
                materialHeaderVisible = navigationState.topOverlay == null &&
                    (navigationState.selectedTab != MainTab.SETTINGS || settledRootTab != navigationState.selectedTab)
            ) {
                AppSurfaceBackground {
                    val navigationStateHolder = rememberSaveableStateHolder()
                    val reportSessions: com.nanzhufeng.expensecapture.viewmodel.ReportDetailSessions = viewModel {
                        com.nanzhufeng.expensecapture.viewmodel.ReportDetailSessions(app.ledgerQueries)
                    }
                    LaunchedEffect(navigationState.overlays) {
                        reportSessions.retain(navigationState.overlays.filterIsInstance<AppOverlay.ReportDetail>().map { it.instanceId }.toSet())
                    }
                    LaunchedEffect(Unit) {
                        app.captureReviewPromptPresenter.inAppRequests.collect { taskKey ->
                            val owner = "review:$taskKey"
                            val reviewReason = withContext(Dispatchers.IO) { app.captureReviewRepository.get(taskKey)?.reasonMessage }
                            val shown = islandWindow.show(owner, IslandNotice(
                                title = "待核对",
                                compactOnly = true,
                                expandable = true,
                                detail = reviewReason?.takeIf { it.isNotBlank() } ?: "证据已保留，确认后再入账",
                                kind = IslandKind.REVIEW,
                                actions = listOf(
                                    IslandAction("人工核对") {
                                        islandWindow.dismiss(owner)
                                        navigationViewModel.openCaptureReviews()
                                    },
                                    IslandAction("稍后") { islandWindow.dismiss(owner) }
                                )
                            ), onDismiss = { app.captureReviewPromptPresenter.onInAppRequestHandled(taskKey) })
                            if (!shown) app.captureReviewPromptPresenter.onInAppRequestHandled(taskKey)
                        }
                    }
                    LaunchedEffect(pendingCaptureReviewTaskKey) {
                        pendingCaptureReviewTaskKey?.let { taskKey ->
                            navigationViewModel.openCaptureReviews()
                            pendingCaptureReviewTaskKey = null
                        }
                    }
                    LaunchedEffect(pendingCaptureExpenseId) {
                        pendingCaptureExpenseId?.let { id ->
                            pendingCaptureExpenseId = null
                            val expense = withContext(Dispatchers.IO) { app.database.expenseDao().findById(id) }
                            if (expense != null && !expense.hiddenFromDefaultViews) navigationViewModel.openEditor(expense.toEditorDraft())
                        }
                    }
                    var latestImportReport by remember { mutableStateOf<ImportReport?>(null) }
                    var pendingImageEvents by remember { mutableStateOf(emptyList<ParsedExpenseEvent>()) }
                    var importReportRevision by remember { mutableStateOf(0L) }
                    LaunchedEffect(app.imageImportReviewDraftStore) {
                        val expectedRevision = importReportRevision
                        val session = app.imageImportReviewDraftStore.load()
                        val report = withContext(Dispatchers.Default) {
                            session?.let(ImageImportReviewUiState::fromSession)?.reviewResult?.report
                        }
                        if (expectedRevision == importReportRevision) {
                            latestImportReport = report
                            pendingImageEvents = report?.pendingImageEvents.orEmpty()
                        }
                    }
                    var importProgressMessage by remember { mutableStateOf<String?>(null) }
                    var fileOperationState by remember { mutableStateOf<FileOperationUiState?>(null) }
                    var backupRestoreState by remember { mutableStateOf(BackupRestoreUiState()) }
                    var evidenceStorageState by remember { mutableStateOf(EvidenceStorageManagementUiState()) }
                    var backupPassword by remember { mutableStateOf("") }
                    var backupPasswordProtectionEnabled by remember { mutableStateOf(false) }
                    var notificationEnabled by remember { mutableStateOf(isNotificationListenerEnabled()) }
                    var screenshotCaptureEnabled by remember { mutableStateOf(app.screenshotAutoCaptureManager.enabled) }
                    var screenshotAutoDeleteEnabled by remember {
                        mutableStateOf(app.screenshotAutoCaptureManager.autoDeleteEnabled)
                    }
                    var screenshotAutoDeletePermissionGranted by remember {
                        mutableStateOf(app.screenshotAutoCaptureManager.canDeleteExternalScreenshots)
                    }
                    val ledgerInteractionState = rememberLedgerInteractionState()
                    val calendarState = rememberSpendingCalendarUiState()
                    val viewModel = remember {
                        CapturePanelViewModel(
                            repository = app.ledgerQueries,
                            mutations = app.ledgerMutations,
                            notificationSourceSetupRepository = app.notificationSourceSetupRepository
                        )
                    }
                    val categoryViewModel = remember { CategoryManagerViewModel(app.categoryRepository) }
                    val subscriptionViewModel = remember {
                        SubscriptionPlansViewModel(
                            repository = app.subscriptionPlanRepository,
                            reconcile = { app.subscriptionCoordinator.reconcile() }
                        )
                    }
                    val pageStarted = lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)
                    val homeViewModel = remember {
                        HomeViewModel(
                            app.ledgerQueries,
                            app.captureReviewRepository,
                            currentDates = appCurrentDateClock.currentDate,
                            initiallyActive = pageStarted && navigationState.selectedTab == MainTab.HOME && navigationState.topOverlay == null
                        )
                    }
                    val ledgerViewModel = remember { LedgerViewModel(app.ledgerQueries, initiallyActive = pageStarted && navigationState.selectedTab == MainTab.LEDGER && navigationState.topOverlay == null) }
                    val analyticsViewModel = remember {
                        AnalyticsViewModel(
                            app.ledgerQueries,
                            currentDates = appCurrentDateClock.currentDate,
                            initiallyActive = pageStarted && navigationState.selectedTab == MainTab.REPORTS && navigationState.topOverlay == null
                        )
                    }
                    androidx.compose.runtime.DisposableEffect(navigationState.selectedTab, navigationState.topOverlay, homeViewModel, ledgerViewModel, analyticsViewModel) {
                        val binding = com.nanzhufeng.expensecapture.viewmodel.PageReadLifecycleBinding(lifecycle) { started ->
                            homeViewModel.setActive(started && navigationState.selectedTab == MainTab.HOME && navigationState.topOverlay == null)
                            ledgerViewModel.setSummaryActive(started && navigationState.selectedTab == MainTab.LEDGER && navigationState.topOverlay == null)
                            analyticsViewModel.setActive(started && navigationState.selectedTab == MainTab.REPORTS && navigationState.topOverlay == null)
                        }
                        onDispose { binding.close() }
                    }
                    androidx.compose.runtime.DisposableEffect(homeViewModel, ledgerViewModel, analyticsViewModel) {
                        onDispose {
                            homeViewModel.setActive(false)
                            analyticsViewModel.setActive(false)
                            ledgerViewModel.stopReads()
                        }
                    }
                    val subscriptionDraftStore = remember { app.subscriptionEditorDraftStore }
                    LaunchedEffect(viewModel) {
                        viewModel.actionResults.collect { result ->
                            if (result is com.nanzhufeng.expensecapture.domain.ledger.mutation.LedgerMutationResult.Rejected) {
                                showIslandMessage(result.reason, IslandKind.ERROR)
                            }
                        }
                    }
                    val captureState by viewModel.uiState.collectAsState()
                    val pendingLedgerActions by viewModel.pendingActions.collectAsState()
                    val homeState by homeViewModel.uiState.collectAsState()
                    val ledgerState by ledgerViewModel.uiState.collectAsState()
                    val searchPresent = AppOverlay.LedgerSearch in navigationState.overlays
                    val searchReader = remember(searchPresent) {
                        if (searchPresent) LedgerViewModel(app.ledgerQueries, initiallyActive = false).apply {
                            val filter = ledgerViewModel.uiState.value.filters
                            applyEntry(LedgerEntryFilters(filter.startInclusive, filter.endExclusive,
                                filter.includedInSpending, LedgerGroupMode.MONTH,
                                com.nanzhufeng.expensecapture.viewmodel.LedgerPresentationMode.GROUPED,
                                filter.sources, filter.effectiveCategory))
                        } else null
                    }
                    androidx.compose.runtime.DisposableEffect(searchReader, navigationState.topOverlay) {
                        val binding = com.nanzhufeng.expensecapture.viewmodel.PageReadLifecycleBinding(lifecycle) { started ->
                            searchReader?.setSummaryActive(started && navigationState.topOverlay == AppOverlay.LedgerSearch)
                        }
                        onDispose { binding.close() }
                    }
                    androidx.compose.runtime.DisposableEffect(searchReader) {
                        onDispose { searchReader?.stopReads() }
                    }

                    val analyticsState by analyticsViewModel.uiState.collectAsState()
                    val latestScreenshotEvidence by app.database.screenshotEvidenceDao().observeLatest().collectAsState(initial = null)
                    val categoryState by categoryViewModel.uiState.collectAsState()
                    val subscriptionState by subscriptionViewModel.uiState.collectAsState()
                    LaunchedEffect(
                        navigationState.ledgerDateFilter,
                        navigationState.ledgerEntryMode,
                        ledgerInteractionState.customStart,
                        ledgerInteractionState.customEnd,
                        ledgerInteractionState.groupMode,
                        ledgerInteractionState.sourceFilter,
                        ledgerInteractionState.categoryFilter,
                        currentDate
                    ) {
                        val range = ledgerDateRange(
                            navigationState.ledgerDateFilter,
                            ledgerInteractionState.customStart,
                            ledgerInteractionState.customEnd,
                            today = currentDate
                        )
                        val entry = when (navigationState.ledgerEntryMode) {
                            LedgerEntryMode.HOME_SPENDING -> LedgerEntryFilters(
                                startInclusive = range.first,
                                endExclusive = range.second,
                                includedInSpending = true,
                                groupMode = LedgerGroupMode.DAY,
                                presentationMode = LedgerPresentationMode.FLAT_DAILY_SPENDING
                            )
                            LedgerEntryMode.GENERIC -> LedgerEntryFilters(
                                startInclusive = range.first,
                                endExclusive = range.second,
                                includedInSpending = null,
                                groupMode = ledgerInteractionState.groupMode,
                                presentationMode = LedgerPresentationMode.GROUPED,
                                sources = ledgerInteractionState.sourceFilter.toLedgerSourceSet(),
                                effectiveCategory = ledgerInteractionState.categoryFilter
                            )
                        }
                        ledgerViewModel.applyEntry(entry)
                    }
                    val refreshEvidenceStorage: () -> Unit = {
                        lifecycleScope.launch {
                            evidenceStorageState = evidenceStorageState.copy(isLoading = true, resultMessage = "")
                            try {
                                val storage = withContext(Dispatchers.IO) {
                                    val summary = app.evidenceStorageRepository.loadSummary()
                                    val clearable = app.evidenceStorageRepository.listClearableAssets()
                                    Triple(summary, clearable, app.evidenceStorageRepository.activeBytesFor(clearable))
                                }
                                evidenceStorageState = EvidenceStorageManagementUiState(
                                    summary = storage.first,
                                    clearableAssetIds = storage.second.map { it.assetId },
                                    clearableCount = storage.second.size,
                                    clearableBytes = storage.third
                                )
                            } catch (_: Exception) {
                                evidenceStorageState = evidenceStorageState.copy(
                                    isLoading = false,
                                    resultMessage = "无法读取证据存储统计，请稍后重试。"
                                )
                            }
                        }
                        Unit
                    }

                    SideEffect {
                        onImportReportUpdated = { importReportRevision++; latestImportReport = it }
                        onPendingImageEventsUpdated = { importReportRevision++; pendingImageEvents = it }
                        onImportProgressUpdated = { importProgressMessage = it }
                        onFileOperationStateUpdated = { fileOperationState = it }
                        onNotificationPermissionUpdated = { notificationEnabled = it }
                        onNotificationSourceSettingsReturned = viewModel::markNotificationSourceSettingsReturned
                        onScreenshotCaptureEnabledUpdated = { screenshotCaptureEnabled = it }
                        onScreenshotAutoDeleteEnabledUpdated = { screenshotAutoDeleteEnabled = it }
                        onScreenshotAutoDeletePermissionUpdated = { granted ->
                            screenshotAutoDeletePermissionGranted = granted
                        }
                        onBackupRestoreStateUpdated = { backupRestoreState = it }
                        onBackupPasswordClearRequested = {
                            backupPassword = ""
                            backupPasswordProtectionEnabled = false
                        }
                    }

                    val backAction = {
                        val topOverlay = navigationState.topOverlay
                        if (topOverlay == AppOverlay.BackupRestore && !canLeaveBackupRestore(backupRestoreState)) {
                            backupRestoreState = backupRestoreState.copy(
                                primaryMessage = backupRestoreLeaveMessage(backupRestoreState)
                            )
                        } else {
                            if (topOverlay == AppOverlay.BackupRestore) {
                                endRestoreSession()
                                backupPassword = ""
                            }
                            topOverlay?.let { navigationStateHolder.removeState(it.saveableKey) }
                            navigationViewModel.back()
                        }
                        Unit
                    }

                    BackHandler(enabled = navigationState.canGoBack, onBack = backAction)

                    val rootModifier = Modifier.swipeBack(
                        enabled = navigationState.topOverlay != null,
                        onBack = backAction
                    )

                    ModalBackdropHost {
                    val modalContentModifier = rootModifier.modalBackdropContentLayer()
                    when (val topOverlay = navigationState.topOverlay) {
                        AppOverlay.CaptureReviews -> navigationStateHolder.SaveableStateProvider(topOverlay.saveableKey) {
                            val reviewViewModel = remember {
                                com.nanzhufeng.expensecapture.viewmodel.CaptureReviewViewModel(
                                    app.captureReviewRepository,
                                    app.captureReviewCoordinator,
                                    retryModel = app::retryScreenshotModel
                                )
                            }
                            val pendingReviews by reviewViewModel.pending.collectAsState()
                            val retryingReviews by reviewViewModel.retrying.collectAsState()
                            val confirmingReviews by reviewViewModel.confirming.collectAsState()
                            com.nanzhufeng.expensecapture.ui.capture.review.CaptureReviewScreen(
                                cases = pendingReviews,
                                onRetry = { taskKey -> reviewViewModel.retry(taskKey) { showIslandMessage(it) } },
                                retryingTaskKeys = retryingReviews,
                                confirmingTaskKeys = confirmingReviews,
                                onConfirm = { taskKey, draft -> reviewViewModel.confirm(taskKey, draft) { result ->
                                    showIslandMessage(captureReviewResultMessage(result))
                                } },
                                onReject = { taskKey -> reviewViewModel.reject(taskKey) { result ->
                                    showIslandMessage(captureReviewResultMessage(result))
                                } },
                                onBack = {
                                    navigationStateHolder.removeState(topOverlay.saveableKey)
                                    navigationViewModel.back()
                                },
                                categoryCatalog = categoryState.enabledGroups.toRuntimeCategoryCatalog(),
                                modifier = modalContentModifier
                            )
                        }
                        AppOverlay.BackupRestore -> navigationStateHolder.SaveableStateProvider(topOverlay.saveableKey) {
                            BackupRestoreScreen(
                            state = backupRestoreState,
                            password = backupPassword,
                            passwordProtectionEnabled = backupPasswordProtectionEnabled,
                            onPasswordChange = { backupPassword = it },
                            onPasswordProtectionChange = { enabled ->
                                backupPasswordProtectionEnabled = enabled
                                if (!enabled) {
                                    backupPassword = ""
                                    clearPendingBackupRequest()
                                }
                            },
                            onBack = {
                                if (!canLeaveBackupRestore(backupRestoreState)) {
                                    backupRestoreState = backupRestoreState.copy(primaryMessage = backupRestoreLeaveMessage(backupRestoreState))
                                } else {
                                    endRestoreSession()
                                    backupPassword = ""
                                    navigationStateHolder.removeState(topOverlay.saveableKey)
                                    navigationViewModel.back()
                                }
                            },
                            onRequestExportPreview = {
                                lifecycleScope.launch {
                                    backupRestoreState = BackupRestoreUiState(step = BackupRestoreStep.RESTORING, busy = true, primaryMessage = "正在汇总完整备份…")
                                    val preview = withContext(Dispatchers.IO) { app.previewFullBackupExport() }
                                    backupRestoreState = when (preview) {
                                        is com.nanzhufeng.expensecapture.data.backup.FullBackupExportPreview.Ready -> BackupRestoreUiState.exportPreview(preview.preview, backupPasswordProtectionEnabled)
                                        is com.nanzhufeng.expensecapture.data.backup.FullBackupExportPreview.Rejected -> BackupRestoreUiState.failure(preview.reason)
                                    }
                                }
                            },
                            onCreateBackup = {
                                clearPendingBackupRequest()
                                pendingBackupRequest = BackupExportRequest(backupPasswordProtectionEnabled, backupPassword)
                                exportFullBackupLauncher.launch(fullBackupDocumentName(LocalDateTime.now()))
                            },
                            onPickBackupToRestore = {
                                val token = beginRestoreSession()
                                backupPassword = ""
                                restoreFullBackupLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed"))
                                // 选文件器取消时 token 仍有效；回调会统一收口它。
                                restoreSessionToken = token
                            },
                            onVerifyPassword = {
                                val uri = pendingRestoreUri ?: return@BackupRestoreScreen
                                val token = beginRestoreSession()
                                restoreInspectionJob = lifecycleScope.launch { inspectFullBackupForRestore(app, uri, backupPassword.toCharArray(), token) }
                            },
                            onRestore = { mode ->
                                restoreExecutionJob = lifecycleScope.launch { restoreStagedFullBackup(app, mode, restoreSessionToken) }
                            },
                            onRestoreLegacy = {
                                val uri = pendingRestoreUri ?: return@BackupRestoreScreen
                                restoreExecutionJob = lifecycleScope.launch {
                                    restoreLegacyPortableBackup(app, uri, restoreSessionToken)
                                }
                            },
                            onDismissResult = {
                                endRestoreSession()
                                backupPassword = ""
                                backupPasswordProtectionEnabled = false
                                backupRestoreState = BackupRestoreUiState()
                            },
                                modifier = modalContentModifier
                            )
                        }

                        AppOverlay.SubscriptionManager -> navigationStateHolder.SaveableStateProvider(topOverlay.saveableKey) {
                            SubscriptionPlansScreen(
                            state = subscriptionState,
                            categoryGroups = categoryState.enabledGroups,
                            onBack = backAction,
                            onSave = subscriptionViewModel::save,
                            onPause = subscriptionViewModel::pause,
                            onResume = subscriptionViewModel::resume,
                            onArchive = subscriptionViewModel::archive,
                            draftStore = subscriptionDraftStore,
                            onOpenLedger = {
                                navigationStateHolder.removeState(topOverlay.saveableKey)
                                navigationViewModel.navigateToLedger(LedgerDateFilter.ALL)
                            },
                            modifier = modalContentModifier
                            )
                        }

                        AppOverlay.CategoryManager -> navigationStateHolder.SaveableStateProvider(topOverlay.saveableKey) {
                            CategoryManagerScreen(
                            state = categoryState,
                            onBack = backAction,
                            onSelectL1 = categoryViewModel::selectL1,
                            onAddL2 = categoryViewModel::addL2,
                            onAddL1 = categoryViewModel::addL1,
                            onRenameL1 = categoryViewModel::renameL1,
                            onRenameL2 = categoryViewModel::renameL2,
                            onDisableL2 = categoryViewModel::disableL2,
                            onRestoreDefaults = categoryViewModel::restoreDefaults,
                            onClearMessage = categoryViewModel::clearMessage,
                            modifier = modalContentModifier
                            )
                        }

                        is AppOverlay.Editor -> navigationStateHolder.SaveableStateProvider(topOverlay.saveableKey) {
                            ExpenseEditScreen(
                            draft = topOverlay.draft,
                            onBack = backAction,
                            onSave = viewModel::saveExpense,
                            onSaved = {
                                navigationStateHolder.removeState(topOverlay.saveableKey)
                                navigationViewModel.back()
                            },
                            categoryGroups = categoryState.enabledGroups,
                            onManageCategories = navigationViewModel::openCategoryManager,
                            modifier = modalContentModifier
                            )
                        }

                        AppOverlay.LedgerSearch -> navigationStateHolder.SaveableStateProvider(topOverlay.saveableKey) {
                            val reader = requireNotNull(searchReader)
                            val searchState by reader.uiState.collectAsState()
                            LedgerSearchScreen(
                                state = searchState,
                                onBack = backAction,
                                onQueryChange = reader::updateSearchText,
                                onLoadMore = reader::loadMore,
                                onRetryPage = reader::retryPage,
                                onRetryRead = reader::retryRead,
                                onOpenEditor = { navigationViewModel.openEditor(it.toEditorDraft()) },
                                onDuplicateExpense = { viewModel.duplicateExpense(it.id) },
                                onRefundExpense = { viewModel.markRefund(it.id) },
                                onDeleteExpense = { viewModel.deleteExpense(it.id) },
                                pendingActionIds = pendingLedgerActions,
                                modifier = modalContentModifier
                            )
                        }

                        is AppOverlay.ReportDetail -> navigationStateHolder.SaveableStateProvider(topOverlay.saveableKey) {
                            val reportDetailViewModel = reportSessions.get(topOverlay.instanceId, topOverlay.detail)
                            val reportDetailState by reportDetailViewModel.uiState.collectAsState()
                            ReportDetailScreen(
                            state = reportDetailState,
                            categoryGroups = categoryState.enabledGroups,
                            onChangeCategories = app.ledgerMutations::changeCategories,
                            onBatchSaved = { count -> showIslandMessage(if (count == 0) "分类无需修改" else "已修改 $count 条分类") },
                            onBack = backAction,
                            onLoadMore = reportDetailViewModel::loadMore,
                            onRetry = reportDetailViewModel::retry,
                            onOpenEditor = { navigationViewModel.openEditor(it.toEditorDraft()) },
                            onDuplicateExpense = { viewModel.duplicateExpense(it.id) },
                            onRefundExpense = { viewModel.markRefund(it.id) },
                            onDeleteExpense = { viewModel.deleteExpense(it.id) },
                            pendingActionIds = pendingLedgerActions,
                            modifier = modalContentModifier
                            )
                        }

                        null -> run {
                            val bottomBarHazeState = remember { HazeState() }
                            RootPageHost(
                                selectedTab = navigationState.selectedTab,
                                swipeEnabled = navigationState.selectedTab != MainTab.SETTINGS || settingsRootVisible,
                                onSwipe = navigationViewModel::swipeRootPage,
                                onSettled = { settledRootTab = it }
                            ) { renderedTab ->
                            Box(modifier = Modifier.fillMaxSize()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .then(if (renderedTab == MainTab.HOME) Modifier.haze(
                                            state = bottomBarHazeState,
                                            style = HazeDefaults.style(backgroundColor = Color.Transparent)
                                        ) else Modifier)
                                ) {
                            val contentModifier = modalContentModifier
                            navigationStateHolder.SaveableStateProvider(renderedTab.saveableKey) {
                            when (renderedTab) {
                                MainTab.HOME -> HomeScreen(
                                    state = homeState,
                                    calendarState = calendarState,
                                    onOpenLedger = { range ->
                                        navigationViewModel.navigateToLedger(range)
                                    },
                                    onOpenHomeSpendingLedger = navigationViewModel::navigateToHomeSpendingLedger,
                                    onCalendarRangeChange = { range ->
                                        homeViewModel.updateCalendarRange(range.startDate, range.endDate)
                                    },
                                    onOpenLedgerDetails = { period ->
                                        val range = period.detailRange()
                                        ledgerInteractionState.customStart = range.startDate.toString()
                                        ledgerInteractionState.customEnd = range.endDate.toString()
                                        ledgerInteractionState.groupMode = LedgerGroupMode.DAY
                                        ledgerInteractionState.sourceFilter = null
                                        ledgerInteractionState.categoryFilter = null
                                        ledgerInteractionState.activeSheet = null
                                        ledgerInteractionState.resetExpansion()
                                        navigationViewModel.navigateToLedger(LedgerDateFilter.CUSTOM)
                                    },
                                    onOpenCaptureReviews = navigationViewModel::openCaptureReviews,
                                    modifier = contentModifier
                                )

                                MainTab.LEDGER -> CapturePanelScreen(
                                    onBack = backAction,
                                    state = ledgerState,
                                    interactionState = ledgerInteractionState,
                                    selectedDateFilter = navigationState.ledgerDateFilter,
                                    onDateFilterChange = navigationViewModel::updateLedgerDateFilter,
                                    onGroupModeChange = ledgerViewModel::updateGroupMode,
                                    onSourceFilterChange = ledgerViewModel::updateSources,
                                    onCategoryFilterChange = ledgerViewModel::updateEffectiveCategory,
                                    onSearch = navigationViewModel::openLedgerSearch,
                                    onExpandGroup = ledgerViewModel::expandGroup,
                                    onLoadMore = ledgerViewModel::loadMore,
                                    onRetryPage = ledgerViewModel::retryPage,
                                    onRetryRead = ledgerViewModel::retryRead,
                                    onCreateExpense = {
                                        navigationViewModel.openEditor(
                                            createNewManualExpenseDraft(categoryState.enabledGroups)
                                        )
                                    },
                                    onOpenEditor = { navigationViewModel.openEditor(it.toEditorDraft()) },
                                    onDuplicateExpense = { viewModel.duplicateExpense(it.id) },
                                    onRefundExpense = { viewModel.markRefund(it.id) },
                                    onDeleteExpense = { viewModel.deleteExpense(it.id) },
                            pendingActionIds = pendingLedgerActions,
                                    modifier = contentModifier
                                )

                                MainTab.REPORTS -> AnalyticsScreen(
                                    onBack = backAction,
                                    state = analyticsState,
                                    onRangeChange = analyticsViewModel::updateRange,
                                    onChartModeChange = analyticsViewModel::updateChartMode,
                                    onRankingSortChange = analyticsViewModel::updateRankingSort,
                                    onPreviousRankingPage = analyticsViewModel::previousRankingPage,
                                    onNextRankingPage = analyticsViewModel::nextRankingPage,
                                    onRetryRanking = analyticsViewModel::retryRanking,
                                    onOpenExpense = { navigationViewModel.openEditor(it.toEditorDraft()) },
                                    onBarModeChange = analyticsViewModel::updateBarMode,
                                    onOpenDetail = navigationViewModel::openReportDetail,
                                    onCreateExpense = {
                                        navigationViewModel.openEditor(
                                            createNewManualExpenseDraft(categoryState.enabledGroups)
                                        )
                                    },
                                    modifier = contentModifier
                                )

                                MainTab.SETTINGS -> SettingsScreen(
                                    onBack = backAction,
                                    selectedSkin = selectedSkin,
                                    onSkinPreview = { skin ->
                                        selectedSkin = skin
                                    },
                                    onSkinCommitted = { skin ->
                                        app.appSkinPreferenceStore.write(skin)
                                        selectedSkin = skin
                                    },
                                    selectedFontSize = selectedFontSize,
                                    onFontSizeCommitted = { fontSize ->
                                        app.appFontSizePreferenceStore.write(fontSize)
                                        selectedFontSize = fontSize
                                    },
                                    notificationEnabled = notificationEnabled,
                                    notificationSourceSetups = captureState.notificationSourceSetups,
                                    sourceStatuses = captureState.sourceStatuses,
                                    latestImportReport = latestImportReport,
                                    importProgressMessage = importProgressMessage,
                                    screenshotCaptureEnabled = screenshotCaptureEnabled,
                                    screenshotAutoDeleteEnabled = screenshotAutoDeleteEnabled,
                                    screenshotAutoDeletePermissionGranted = screenshotAutoDeletePermissionGranted,
                                    latestScreenshotEvidence = latestScreenshotEvidence,
                                    subscriptionPlanCount = subscriptionState.active.size,
                                    nearestSubscriptionDue = subscriptionState.nearestDueDate,
                                    onOpenPermission = { openNotificationSettings() },
                                    onOpenNotificationSourceSettings = ::openNotificationSourceSettings,
                                    onOpenManualEntry = {
                                        navigationViewModel.openEditor(
                                            createNewManualExpenseDraft(categoryState.enabledGroups)
                                        )
                                    },
                                    onImportData = {
                                        importDataLauncher.launch(tableImportMimeTypes())
                                    },
                                    onImportImage = {
                                        importImagesLauncher.launch(arrayOf("image/*"))
                                    },
                                    onOpenImageEvidence = { evidenceId ->
                                        lifecycleScope.launch {
                                            runCatching {
                                                dataTransfer.originalImageViewIntent(evidenceId)
                                            }.onSuccess { intent ->
                                                runCatching { startActivity(intent) }
                                                    .onFailure { error ->
                                                        showIslandMessage("无法打开原图：${error.message.orEmpty()}", IslandKind.ERROR)
                                                    }
                                            }.onFailure { error ->
                                                showIslandMessage("无法读取原图：${error.message.orEmpty()}", IslandKind.ERROR)
                                            }
                                        }
                                    },
                                    onEnableScreenshotCapture = {
                                        screenshotImagePermissionLauncher.launch(screenshotImagePermissionForCurrentSdk())
                                    },
                                    onDisableScreenshotCapture = {
                                        app.screenshotAutoCaptureManager.disable()
                                        ScreenshotCaptureTriggerScheduler.cancel(this@MainActivity)
                                        ScreenshotCaptureForegroundService.stop(this@MainActivity)
                                        screenshotCaptureEnabled = false
                                    },
                                    onOpenScreenshotDeletionSettings = {
                                        val manager = app.screenshotAutoCaptureManager
                                        if (manager.autoDeleteEnabled && manager.canDeleteExternalScreenshots) {
                                            manager.setAutoDeleteEnabled(false)
                                            screenshotAutoDeleteEnabled = false
                                            showIslandMessage("已关闭自动删图，之后会保留原截图")
                                        } else {
                                            manager.setAutoDeleteEnabled(true)
                                            screenshotAutoDeleteEnabled = true
                                            openScreenshotExternalDeletionSettings()
                                        }
                                    },
                                    onOpenScreenshotBackgroundSettings = {
                                        when (ScreenshotBackgroundStartupSupport.openSystemSettings(this@MainActivity)) {
                                            ScreenshotBackgroundStartupSupport.SettingsDestination.VENDOR_AUTOSTART ->
                                                showIslandMessage("已打开自启动列表，请开启南枫记")
                                            ScreenshotBackgroundStartupSupport.SettingsDestination.APP_DETAILS ->
                                                showIslandMessage("已打开南枫记应用详情，请进入电池或后台运行设置")
                                            ScreenshotBackgroundStartupSupport.SettingsDestination.APP_LIST ->
                                                showIslandMessage("请选择南枫记，再进入电池或后台运行设置")
                                            ScreenshotBackgroundStartupSupport.SettingsDestination.SYSTEM_SETTINGS ->
                                                showIslandMessage("请在系统设置中搜索“南枫记”并开启自启动")
                                        }
                                    },
                                    onReanalyzeImageReview = { sourceReport ->
                                        importProgressMessage = "正在按最新规则重新分析全部原图..."
                                        try {
                                            val preview = dataTransfer.reanalyzeStoredImageImport(sourceReport)
                                            pendingManualImageEvidence = preview.pendingImages
                                            importReportRevision++
                                            latestImportReport = preview.report
                                            preview.report
                                        } finally {
                                            importProgressMessage = null
                                        }
                                    },
                                    onApplyImageReview = { reviewedReport ->
                                        lifecycleScope.async {
                                            onImportProgressUpdated?.invoke("正在保存已复核的剩余项目...")
                                            try {
                                                val restoredPendingEvidence = (
                                                    pendingManualImageEvidence +
                                                        dataTransfer.restorePendingImageEvidence(reviewedReport)
                                                    ).distinctBy { it.imageIndex }
                                                val reviewedPendingEvidence = restoredPendingEvidence.map { pending ->
                                                    pending.copy(
                                                        events = reviewedReport.imageReviewEntries
                                                            .filter { it.imageIndex == pending.imageIndex }
                                                            .map { it.event }
                                                    )
                                                }
                                                val (report, imageResults) = dataTransfer.commitImageImport(
                                                    sourceReport = reviewedReport,
                                                    pendingImages = reviewedPendingEvidence,
                                                    finalizingReview = true
                                                )
                                                pendingManualImageEvidence = finalizeManualImageEvidence(
                                                    app = app,
                                                    report = report,
                                                    results = imageResults,
                                                    pending = reviewedPendingEvidence
                                                )
                                                pendingImageEvents = emptyList()
                                                if (report.hasImageReviewWork) {
                                                    app.imageImportReviewDraftStore.save(withContext(Dispatchers.Default) { ImageImportReviewUiState.from(report).toSession() })
                                                } else {
                                                    app.imageImportReviewDraftStore.clear()
                                                }
                                                importReportRevision++
                                                latestImportReport = report
                                                showIslandMessage(report.toastMessage())
                                                report
                                            } finally {
                                                onImportProgressUpdated?.invoke(null)
                                            }
                                        }.await()
                                    },
                                    onDismissImportReport = {
                                        lifecycleScope.async {
                                            app.imageImportReviewDraftStore.clear()
                                            importReportRevision++
                                            latestImportReport = null
                                            pendingImageEvents = emptyList()
                                            pendingManualImageEvidence = emptyList()
                                            showIslandMessage("已移除本次导入报告")
                                        }.await()
                                    },
                                    imageImportReviewDraftStore = app.imageImportReviewDraftStore,
                                    exportDirectoryLabel = exportDirectorySettings.directoryLabel.collectAsState().value,
                                    onChooseExportDirectory = exportDirectorySettings::choose,
                                    onExportCsv = { range ->
                                        prepareExport(app, range) {
                                            exportCsvLauncher.launch(LedgerExportFileName.create(range, "流水", "csv"))
                                        }
                                    },
                                    onExportXlsx = { range ->
                                        prepareExport(app, range) {
                                            exportXlsxLauncher.launch(LedgerExportFileName.create(range, "流水", "xlsx"))
                                        }
                                    },
                                    onExportImage = { range ->
                                        prepareExport(app, range) {
                                            if (ImageLedgerExporter.pageCount(pendingExportRows.size) > 1) {
                                                exportImageBundleLauncher.launch(LedgerExportFileName.create(range, "流水图片", "zip"))
                                            } else {
                                                exportImageLauncher.launch(LedgerExportFileName.create(range, "流水图片", "png"))
                                            }
                                        }
                                    },
                                    onOpenBackupRestore = {
                                        backupPassword = ""
                                        backupPasswordProtectionEnabled = false
                                        backupRestoreState = BackupRestoreUiState()
                                        navigationViewModel.openBackupRestore()
                                    },
                                    onClearData = { selection ->
                                        lifecycleScope.launch {
                                            app.clearSelectedData(selection)
                                            if (selection.importReport) {
                                                importReportRevision++
                                                latestImportReport = null
                                                pendingImageEvents = emptyList()
                                                app.imageImportReviewDraftStore.clear()
                                            }
                                            showIslandMessage("已清除所选数据", IslandKind.SUCCESS)
                                        }
                                    },
                                    onOpenCategories = navigationViewModel::openCategoryManager,
                                    onOpenSubscriptions = navigationViewModel::openSubscriptionManager,
                                    privateLedgerVisibility = privateLedgerVisibility,
                                    onRequestPrivateLedgerAccess = {
                                        authenticatePrivateLedger(selectedSkin) {
                                            app.privateLedgerAccess.unlock()
                                        }
                                    },
                                    onLockPrivateLedger = app.privateLedgerAccess::lock,
                                    privateLedgerAuthenticatorConfigured = privateLedgerAuthenticatorConfigured,
                                    onVerifyPrivateLedgerTotp = app.privateLedgerTotp::verify,
                                    onUnlockPrivateLedger = app.privateLedgerAccess::unlock,
                                    onBeginPrivateLedgerTotp = app.privateLedgerTotp::beginEnrollment,
                                    onConfirmPrivateLedgerTotp = { code ->
                                        app.privateLedgerTotp.confirmEnrollment(code).also { configured ->
                                            privateLedgerAuthenticatorConfigured = configured
                                        }
                                    },
                                    onCancelPrivateLedgerTotpEnrollment = app.privateLedgerTotp::cancelEnrollment,
                                    screenshotAiSettings = app.screenshotAiSettings,
                                    screenshotAiUsageController = app.screenshotAiUsageController,
                                    nanfengCloudSyncCoordinator = app.nanfengCloudSyncCoordinator,
                                    nanfengGoogleSignInClient = app.nanfengGoogleSignInClient,
                                    readTemporaryStorage = app.temporaryFileStore::summary,
                                    clearTemporaryStorage = app.temporaryFileStore::cleanupIdleNow,
                                    evidenceStorageState = evidenceStorageState,
                                    onRefreshEvidenceStorage = refreshEvidenceStorage,
                                    onShowEvidenceClearConfirmation = {
                                        evidenceStorageState = evidenceStorageState.copy(showConfirmation = true, resultMessage = "")
                                    },
                                    onDismissEvidenceClearConfirmation = {
                                        evidenceStorageState = evidenceStorageState.copy(showConfirmation = false)
                                    },
                                    onClearConfirmedEvidence = {
                                        lifecycleScope.launch {
                                            evidenceStorageState = evidenceStorageState.copy(isClearing = true)
                                            try {
                                                val result = withContext(Dispatchers.IO) {
                                                    app.evidenceStorageRepository.clearConfirmedAssets(evidenceStorageState.clearableAssetIds)
                                                }
                                                val remaining = withContext(Dispatchers.IO) {
                                                    val assets = app.evidenceStorageRepository.listClearableAssets()
                                                    assets to app.evidenceStorageRepository.activeBytesFor(assets)
                                                }
                                                val failed = result.items.count { it.outcome.name == "FAILED" }
                                                val skipped = result.items.count { it.outcome.name == "SKIPPED_NOT_ELIGIBLE" }
                                                val cleanupWarnings = result.items.mapNotNull { it.cleanupWarning.takeIf(String::isNotBlank) }.distinct()
                                                evidenceStorageState = EvidenceStorageManagementUiState(
                                                    summary = result.summary,
                                                    clearableAssetIds = remaining.first.map { it.assetId },
                                                    clearableCount = remaining.first.size,
                                                    clearableBytes = remaining.second,
                                                    resultMessage = "已清理 ${result.items.count { it.outcome.name == "CLEARED" }} 张；失败 $failed 张，已保留；条件变化跳过 $skipped 张。" +
                                                        cleanupWarnings.takeIf { it.isNotEmpty() }?.joinToString(prefix = " ")
                                                )
                                            } catch (_: Exception) {
                                                evidenceStorageState = evidenceStorageState.copy(
                                                    isClearing = false,
                                                    showConfirmation = false,
                                                    resultMessage = "清理未完成，请稍后重试。"
                                                )
                                            }
                                        }
                                    },
                                    onRootPageChanged = { settingsRootVisible = it },
                                    modifier = contentModifier
                                )
                            }
                            }
                                }
                                if (renderedTab == MainTab.HOME) {
                                    MainBottomBar(
                                        selectedTab = navigationState.selectedTab,
                                        onSelect = { tab ->
                                            navigationStateHolder.removeState(tab.saveableKey)
                                            when (tab) {
                                                MainTab.HOME -> calendarState.resetToDefaults()
                                                MainTab.LEDGER -> ledgerInteractionState.resetToDefaults()
                                                MainTab.REPORTS, MainTab.SETTINGS -> Unit
                                            }
                                            navigationViewModel.selectBottomTab(tab)
                                        },
                                        onCreate = {
                                            navigationViewModel.openEditor(
                                                createNewManualExpenseDraft(categoryState.enabledGroups)
                                            )
                                        },
                                        hazeState = bottomBarHazeState,
                                        modifier = Modifier.align(Alignment.BottomCenter)
                                    )
                                }
                            }
                            }
                        }
                        }
                        fileOperationState?.let { operation ->
                            FileOperationDialog(
                                state = operation,
                                onDismiss = { fileOperationState = null }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        appCurrentDateClock.refresh()
        if (::exportDirectorySettings.isInitialized) exportDirectorySettings.refresh()
        (application as ExpenseCaptureApplication).captureReviewPromptPresenter.setAppForeground(true)
        onNotificationPermissionUpdated?.invoke(isNotificationListenerEnabled())
        val app = application as ExpenseCaptureApplication
        onScreenshotAutoDeletePermissionUpdated?.invoke(
            app.screenshotAutoCaptureManager.canDeleteExternalScreenshots
        )
        lifecycleScope.launch {
            try {
                app.subscriptionCoordinator.reconcile()
            } catch (error: Exception) {
                Log.w(TAG, "会员订阅补记检查失败", error)
            }
        }
        if (app.screenshotAutoCaptureManager.enabled && !screenshotOverlaySettingsRequested) {
            screenshotOverlaySettingsRequested = true
            openScreenshotOverlaySettingsIfNeeded()
        }
        pendingNotificationSourcePlatform?.let { platform ->
            pendingNotificationSourcePlatform = null
            onNotificationSourceSettingsReturned?.invoke(platform)
        }
    }

    override fun onPause() {
        islandWindow.close()
        (application as ExpenseCaptureApplication).captureReviewPromptPresenter.setAppForeground(false)
        super.onPause()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        forwardCaptureReviewIntent(intent)
    }

    private fun forwardCaptureReviewIntent(intent: Intent?) {
        pendingCaptureReviewTaskKey = intent?.getStringExtra(EXTRA_CAPTURE_REVIEW_TASK_KEY)
        pendingCaptureExpenseId = intent?.getLongExtra(EXTRA_CAPTURE_EXPENSE_ID, -1L)?.takeIf { it > 0L }
    }

    override fun onDestroy() {
        if (::rememberedExportPicker.isInitialized) rememberedExportPicker.close()
        islandWindow.close()
        val stagesToClose = detachRestoreSession()
        if (stagesToClose.isNotEmpty()) {
            lifecycleScope.launch(NonCancellable + Dispatchers.IO) {
                closeStagesOnIo(stagesToClose).warning?.let { Log.w(TAG, it) }
            }
        }
        clearPendingBackupRequest()
        super.onDestroy()
    }

    private fun openScreenshotOverlaySettingsIfNeeded() {
        if (Settings.canDrawOverlays(this)) return
        startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
    }

    private fun openScreenshotExternalDeletionSettings() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            showIslandMessage("当前系统不支持自动删图授权")
            return
        }
        val intent = Intent(
            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
            Uri.parse("package:$packageName")
        )
        runCatching { startActivity(intent) }
            .onFailure {
                startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
    }

    private fun screenshotImagePermissionForCurrentSdk(): String =
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_IMAGES
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    private fun registerDataLaunchers(app: ExpenseCaptureApplication) {
        exportDirectorySettings = ExportDirectorySettings(this, onMessage = { message -> showIslandMessage(message) })
        rememberedExportPicker = RememberedExportFilePicker(this,
            onResolving = { updateFileOperation(FileOperationUiState.running("正在导出", "正在打开保存目录…")) },
            onFailure = { message -> updateFileOperation(FileOperationUiState.failure("无法保存导出", message)) }
        )
        screenshotImagePermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                app.screenshotAutoCaptureManager.enable()
                ScreenshotCaptureTriggerScheduler.reconcileDesiredState(this)
                ScreenshotCaptureForegroundService.startIfEnabled(this)
                openScreenshotOverlaySettingsIfNeeded()
                onScreenshotCaptureEnabledUpdated?.invoke(true)
                showIslandMessage("已开启自动收录新截图")
            } else {
                showIslandMessage("需要允许读取图片，才能自动收录新截图")
            }
        }
        importDataLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@registerForActivityResult
            lifecycleScope.launch {
                onImportProgressUpdated?.invoke("正在导入表格文件...")
                try {
                    val report = dataTransfer.importData(uri)
                    onImportReportUpdated?.invoke(report)
                    showIslandMessage(report.toastMessage())
                } finally {
                    onImportProgressUpdated?.invoke(null)
                }
            }
        }
        importImagesLauncher = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            if (uris.isEmpty()) return@registerForActivityResult
            lifecycleScope.launch {
                onImportProgressUpdated?.invoke("正在准备解析 ${uris.size} 张图片...")
                try {
                    val existingSession = app.imageImportReviewDraftStore.load()
                    val existingReport = existingSession?.sourceReport
                    val nextImageIndex = listOfNotNull(
                        existingReport?.imageDiagnostics?.maxOfOrNull { it.index },
                        existingReport?.imageOutcomes?.maxOfOrNull { it.imageIndex }
                    ).maxOrNull()?.plus(1) ?: 1
                    val preview = dataTransfer.previewImageImports(uris, startingIndex = nextImageIndex) { current, total ->
                        onImportProgressUpdated?.invoke("正在处理图片 $current/$total")
                    }
                    onImportProgressUpdated?.invoke("正在写入可信明细，问题项将单独保留")
                    val (newReport, imageResults) = dataTransfer.commitImageImport(
                        sourceReport = preview.report,
                        pendingImages = preview.pendingImages
                    )
                    val remainingNewEvidence = finalizeManualImageEvidence(
                        app = app,
                        report = newReport,
                        results = imageResults,
                        pending = preview.pendingImages
                    )
                    pendingManualImageEvidence = pendingManualImageEvidence + remainingNewEvidence
                    val report = existingReport?.let {
                        ImportReport.mergeImageImportResults(listOf(it, newReport))
                    } ?: newReport
                    if (report.hasImageReviewWork) {
                        app.imageImportReviewDraftStore.save(
                            existingSession?.copy(sourceReport = report)
                                ?: withContext(Dispatchers.Default) { ImageImportReviewUiState.from(report).toSession() }
                        )
                    } else {
                        app.imageImportReviewDraftStore.clear()
                    }
                    onPendingImageEventsUpdated?.invoke(emptyList())
                    onImportReportUpdated?.invoke(report)
                    showIslandMessage(report.toastMessage())
                } finally {
                    onImportProgressUpdated?.invoke(null)
                }
            }
        }
        exportCsvLauncher = rememberedExportPicker.launcher("text/csv") { uri ->
            if (uri == null) {
                onFileOperationStateUpdated?.invoke(null)
                return@launcher
            }
            runExportOperation("正在生成精简 CSV（${pendingExportRows.size} 条）…", "CSV 已导出", exportUri = uri) { operationId ->
                dataTransfer.exportCsv(uri, pendingExportRows) { current, total ->
                    updateExportProgress(operationId, "正在写入 CSV", current, total, "条")
                }
            }
        }
        exportXlsxLauncher = rememberedExportPicker.launcher("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet") { uri ->
            if (uri == null) {
                onFileOperationStateUpdated?.invoke(null)
                return@launcher
            }
            runExportOperation("正在生成 XLSX（${pendingExportRows.size} 条）…", "XLSX 已导出", exportUri = uri) { operationId ->
                dataTransfer.exportXlsx(uri, pendingExportRows) { current, total ->
                    updateExportProgress(operationId, "正在写入 XLSX", current, total, "条")
                }
            }
        }
        exportImageLauncher = rememberedExportPicker.launcher("image/png") { uri ->
            if (uri == null) {
                onFileOperationStateUpdated?.invoke(null)
                return@launcher
            }
            runExportOperation("正在生成流水图片…", "图片已导出", exportUri = uri) { operationId ->
                updateExportProgress(operationId, "正在生成流水图片", 0, 1, "页")
                dataTransfer.exportImage(uri, pendingExportRows)
                updateExportProgress(operationId, "正在生成流水图片", 1, 1, "页")
            }
        }
        exportImageBundleLauncher = rememberedExportPicker.launcher("application/zip") { uri ->
            if (uri == null) {
                onFileOperationStateUpdated?.invoke(null)
                return@launcher
            }
            runExportOperation("正在生成分页流水图片…", "流水图片已分页导出", exportUri = uri) { operationId ->
                dataTransfer.exportImageBundle(uri, pendingExportRows) { current, total ->
                    updateExportProgress(operationId, "正在生成流水图片", current, total, "页")
                }
            }
        }
        exportFullBackupLauncher = rememberedExportPicker.launcher(FULL_BACKUP_DOCUMENT_MIME) { uri ->
            if (uri == null) {
                clearPendingBackupRequest()
                onBackupPasswordClearRequested?.invoke()
                onBackupRestoreStateUpdated?.invoke(BackupRestoreUiState())
                onFileOperationStateUpdated?.invoke(null)
                return@launcher
            }
            lifecycleScope.launch {
                onBackupRestoreStateUpdated?.invoke(BackupRestoreUiState(step = BackupRestoreStep.RESTORING, busy = true, primaryMessage = "正在创建完整备份…"))
                updateFileOperation(FileOperationUiState.running("正在创建完整备份", "正在整理账本、设置与原图…"))
                val writeResult = try {
                    withContext(Dispatchers.IO) {
                        contentResolver.openOutputStream(uri)?.use { output ->
                            val password = takePendingBackupPassword()
                            try {
                                updateFileOperation(FileOperationUiState.running("正在创建完整备份", "正在压缩并校验完整备份…"))
                                app.exportFullBackup(output, password)
                            } finally {
                                password?.fill('\u0000')
                            }
                        } ?: FullBackupWriteResult.Rejected("无法写入所选位置")
                    }
                } catch (cancelled: CancellationException) {
                    discardFailedExport(uri)
                    throw cancelled
                } catch (failure: Exception) {
                    FullBackupWriteResult.Rejected("创建完整备份失败：${failure.message ?: failure.javaClass.simpleName}")
                } finally {
                    clearPendingBackupRequest()
                    onBackupPasswordClearRequested?.invoke()
                }
                val result = if (writeResult is FullBackupWriteResult.Rejected) {
                    val warning = discardFailedExport(uri)
                    FullBackupWriteResult.Rejected(writeResult.reason + warning.orEmpty())
                } else writeResult
                onBackupRestoreStateUpdated?.invoke(
                    when (result) {
                        is FullBackupWriteResult.Success -> BackupRestoreUiState.result(
                            emptySet(),
                            "完整备份已创建。${result.cleanupWarning?.let { " $it" }.orEmpty()}"
                        )
                        is FullBackupWriteResult.Rejected -> BackupRestoreUiState.failure(result.reason)
                    }
                )
                updateFileOperation(
                    when (result) {
                        is FullBackupWriteResult.Success -> FileOperationUiState.success(
                            "完整备份已完成",
                            "备份文件已经写入并完成校验。"
                        )
                        is FullBackupWriteResult.Rejected -> FileOperationUiState.failure(
                            "完整备份失败",
                            result.reason
                        )
                    }
                )
            }
        }
        restoreFullBackupLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) {
                endRestoreSession()
                return@registerForActivityResult
            }
            pendingRestoreUri = uri
            val token = restoreSessionToken
            restoreInspectionJob = lifecycleScope.launch { inspectSelectedBackupForRestore(app, uri, token) }
        }
    }

    private suspend fun finalizeManualImageEvidence(
        app: ExpenseCaptureApplication,
        report: ImportReport,
        results: List<ManualImageCommitResult>,
        pending: List<PendingManualImageEvidence>
    ): List<PendingManualImageEvidence> = withContext(Dispatchers.IO) {
        val reviewIndexes = report.imageOutcomes
            .filter { it.kind in setOf(ImageImportOutcomeKind.REQUIRES_REVIEW, ImageImportOutcomeKind.RETRYABLE_FAILURE) }
            .mapTo(mutableSetOf(), { it.imageIndex })
        val ignoredIndexes = report.imageOutcomes
            .filter { it.kind == ImageImportOutcomeKind.IGNORED }
            .mapTo(mutableSetOf(), { it.imageIndex })
        pending.mapNotNull { image ->
            val result = results.firstOrNull { it.imageIndex == image.imageIndex }
            when {
                image.imageIndex in reviewIndexes -> {
                    val reason = report.imageOutcomes
                        .filter { it.imageIndex == image.imageIndex && it.kind in setOf(
                            ImageImportOutcomeKind.REQUIRES_REVIEW,
                            ImageImportOutcomeKind.RETRYABLE_FAILURE
                        ) }
                        .map(ImageImportOutcome::reason)
                        .filter(String::isNotBlank)
                        .distinct()
                        .joinToString("；")
                    app.screenshotEvidenceCoordinator.retainManualEvidenceForReview(
                        evidence = image.evidence,
                        writtenCount = result?.writtenCount ?: 0,
                        duplicateCount = result?.duplicateCount ?: 0,
                        reason = reason
                    )
                    image.copy(events = result?.rejectedEvents.orEmpty())
                }
                image.imageIndex in ignoredIndexes -> {
                    app.screenshotEvidenceCoordinator.finalizeManualIgnored(
                        evidence = image.evidence,
                        reason = report.imageOutcomes.firstOrNull {
                            it.imageIndex == image.imageIndex && it.kind == ImageImportOutcomeKind.IGNORED
                        }?.reason.orEmpty()
                    )
                    null
                }
                result != null -> {
                    app.screenshotEvidenceCoordinator.finalizeManualEvidence(
                        evidence = image.evidence,
                        writtenCount = result.writtenCount,
                        duplicateCount = result.duplicateCount
                    )
                    null
                }
                else -> {
                    app.screenshotEvidenceCoordinator.finalizeManualEvidence(
                        evidence = image.evidence,
                        writtenCount = 0,
                        duplicateCount = 0
                    )
                    null
                }
            }
        }
    }

    private fun showIslandMessage(message: String, kind: IslandKind = IslandKind.INFO) {
        islandWindow.show("app-message", IslandNotice(
            title = message,
            detail = message.takeIf { it.length > 24 },
            kind = kind
        ))
    }

    private fun prepareExport(
        app: ExpenseCaptureApplication,
        range: ExportDateRange,
        onReady: () -> Unit
    ) {
        lifecycleScope.launch {
            try {
                pendingExportRows = withContext(Dispatchers.IO) {
                    range.filter(app.repository.listAll())
                }
                onReady()
            } catch (failure: Exception) {
                pendingExportRows = emptyList()
                updateFileOperation(
                    FileOperationUiState.failure(
                        "无法准备导出",
                        "读取导出流水失败：${failure.message ?: failure.javaClass.simpleName}"
                    )
                )
            }
        }
    }

    private fun runExportOperation(
        startMessage: String,
        successMessage: String,
        exportUri: Uri,
        operation: suspend (operationId: Long) -> Unit
    ) {
        lifecycleScope.launch {
            val operationId = exportOperationUiGate.begin()
            updateFileOperation(FileOperationUiState.running("正在导出", startMessage))
            try {
                operation(operationId)
                if (exportOperationUiGate.complete(operationId)) {
                    updateFileOperation(FileOperationUiState.success("导出完成", successMessage))
                }
            } catch (cancelled: CancellationException) {
                discardFailedExport(exportUri)
                throw cancelled
            } catch (failure: Exception) {
                val warning = discardFailedExport(exportUri)
                Log.e(TAG, "Export failed", failure)
                if (exportOperationUiGate.complete(operationId)) {
                    updateFileOperation(
                        FileOperationUiState.failure(
                            "导出失败",
                            (failure.message ?: failure.javaClass.simpleName) + warning.orEmpty()
                        )
                    )
                }
            }
        }
    }

    private suspend fun discardFailedExport(uri: Uri): String? = withContext(NonCancellable + Dispatchers.IO) {
        runCatching {
            com.nanzhufeng.expensecapture.data.export.RememberedExportDirectory(this@MainActivity).discard(uri.toString())
        }.fold(onSuccess = { null }, onFailure = { "；未完成文件清理失败，请在保存目录中检查" })
    }

    private fun updateExportProgress(operationId: Long, label: String, current: Int, total: Int, unit: String) {
        runOnUiThread {
            if (exportOperationUiGate.acceptsProgress(operationId)) {
                onFileOperationStateUpdated?.invoke(
                    FileOperationUiState.running(
                        title = "正在导出",
                        message = "$label · $current/$total $unit",
                        current = current,
                        total = total
                    )
                )
            }
        }
    }

    private fun updateFileOperation(state: FileOperationUiState) {
        runOnUiThread { onFileOperationStateUpdated?.invoke(state) }
    }

    private fun clearPendingBackupRequest() {
        pendingBackupRequest?.clear()
        pendingBackupRequest = null
    }

    private fun takePendingBackupPassword(): CharArray? = pendingBackupRequest?.takePassword().also {
        pendingBackupRequest = null
    }

    private fun beginRestoreSession(): Long {
        restoreInspectionJob?.cancel()
        restoreExecutionJob?.cancel()
        pendingRestoreUri = null
        val begin = restoreStageSession.begin()
        closeStagesInBackground(begin.stagesToClose)
        restoreSessionToken = begin.token
        return restoreSessionToken
    }

    private fun endRestoreSession() {
        closeStagesInBackground(detachRestoreSession())
    }

    private fun detachRestoreSession(): List<StagedFullBackup> {
        restoreInspectionJob?.cancel()
        restoreInspectionJob = null
        restoreExecutionJob?.cancel()
        restoreExecutionJob = null
        pendingRestoreUri = null
        val stages = restoreStageSession.end()
        restoreSessionToken += 1
        return stages
    }

    private fun closeStagesInBackground(stages: List<StagedFullBackup>) {
        if (stages.isEmpty()) return
        lifecycleScope.launch(NonCancellable) {
            closeStagesOnIo(stages).warning?.let { Log.w(TAG, it) }
        }
    }

    private fun updateRestoreState(token: Long, state: BackupRestoreUiState) {
        if (restoreStageSession.isActive(token)) onBackupRestoreStateUpdated?.invoke(state)
    }

    private suspend fun inspectSelectedBackupForRestore(app: ExpenseCaptureApplication, uri: Uri, token: Long) {
        if (!restoreStageSession.isActive(token)) return
        updateRestoreState(token, BackupRestoreUiState(step = BackupRestoreStep.RESTORING, busy = true, primaryMessage = "正在检测备份格式…"))
        val inspection = withContext(Dispatchers.IO) {
            contentResolver.openInputStream(uri)?.use(BackupFormatDetector(tempOperations = app.backupFormatTemporaryOperations)::inspect)
                ?: return@withContext null
        }
        if (inspection == null) {
            updateRestoreState(token, BackupRestoreUiState.failure("无法读取所选备份文件"))
            return
        }
        when (backupInputRoute(inspection.format)) {
            BackupInputRoute.LEGACY,
            BackupInputRoute.PASSWORD,
            BackupInputRoute.UNSUPPORTED -> updateRestoreState(token, BackupRestoreUiState.forInspection(inspection))

            BackupInputRoute.FULL -> inspectFullBackupForRestore(app, uri, password = null, token = token)
        }
    }

    private suspend fun inspectFullBackupForRestore(app: ExpenseCaptureApplication, uri: Uri, password: CharArray?, token: Long) {
        if (!restoreStageSession.isActive(token)) {
            password?.fill('\u0000')
            return
        }
        updateRestoreState(token, BackupRestoreUiState(step = BackupRestoreStep.RESTORING, busy = true, primaryMessage = "正在校验完整备份…"))
        val ownedStage = OwnedStageReference<StagedFullBackup>()
        try {
            val inspection = try {
                withContext(Dispatchers.IO) {
                    val inputLease = copyRestoreInput(app, uri)
                    try {
                        app.inspectAndStageFullBackup(inputLease.file, password).also { result ->
                            if (result is FullBackupInspection.Ready) ownedStage.register(result.staged)
                        }
                    } finally {
                        password?.fill('\u0000')
                        inputLease.close()
                    }
                }
            } catch (failure: CancellationException) {
                throw failure
            } catch (failure: Exception) {
                updateRestoreState(token, BackupRestoreUiState.failure("完整备份校验失败：${failure.message ?: failure.javaClass.simpleName}"))
                return
            }
            when (inspection) {
                is FullBackupInspection.Ready -> {
                    val staged = ownedStage.takeForTransfer() ?: return
                    val accepted = restoreStageSession.accept(token, staged)
                    closeStagesOnIo(accepted.stagesToClose).warning?.let { Log.w(TAG, it) }
                    if (!accepted.accepted) return
                    try {
                        val preview = withContext(Dispatchers.IO) { app.previewFullBackupRestore(staged) }
                        updateRestoreState(token, BackupRestoreUiState.restorePreview(preview))
                    } catch (failure: CancellationException) {
                        throw failure
                    } catch (failure: Exception) {
                        if (restoreStageSession.isActive(token)) {
                            val cleanup = closeStagesOnIo(restoreStageSession.end())
                            onBackupRestoreStateUpdated?.invoke(
                                BackupRestoreUiState.failure(
                                    "无法生成恢复预览：${failure.message ?: failure.javaClass.simpleName}" +
                                        cleanup.warning?.let { " $it" }.orEmpty()
                                )
                            )
                        }
                    }
                }
                FullBackupInspection.PasswordRequired -> updateRestoreState(token,
                    BackupRestoreUiState(step = BackupRestoreStep.PASSWORD, primaryMessage = "加密归档，需密码验证格式")
                )
                is FullBackupInspection.Rejected -> updateRestoreState(token, BackupRestoreUiState.failure(inspection.reason))
            }
        } finally {
            closeStagesOnIo(listOfNotNull(ownedStage.takeForCleanup())).warning?.let { Log.w(TAG, it) }
        }
    }

    private suspend fun restoreStagedFullBackup(app: ExpenseCaptureApplication, mode: RestoreMode, token: Long) {
        val staged = restoreStageSession.release(token) as? StagedFullBackup
        if (staged == null) {
            updateRestoreState(token, BackupRestoreUiState.failure("恢复预览已失效，请重新选择备份文件"))
            return
        }
        updateRestoreState(token, BackupRestoreUiState(step = BackupRestoreStep.RESTORING, busy = true, primaryMessage = "正在恢复完整备份…"))
        var cleanupWarning: String? = null
        val result: RestoreResult = try {
            withContext(Dispatchers.IO) { app.restoreFullBackup(staged, mode) }
        } catch (failure: CancellationException) {
            throw failure
        } catch (failure: Exception) {
            RestoreResult.RolledBack("恢复发生异常：${failure.message ?: failure.javaClass.simpleName}")
        } finally {
            cleanupWarning = closeStagesOnIo(listOf(staged)).warning
        }
        updateRestoreState(token,
            when (result) {
                is RestoreResult.Success -> BackupRestoreUiState.result(
                    result.permissionsToRegrant,
                    "完整恢复已完成；冲突 ${result.summary.conflicts.conflicts.size} 项。" +
                        cleanupWarning?.let { " $it" }.orEmpty()
                )
                is RestoreResult.Rejected -> BackupRestoreUiState.failure(
                    result.reason + cleanupWarning?.let { " $it" }.orEmpty()
                )
                is RestoreResult.RolledBack -> BackupRestoreUiState.failure(
                    "恢复未完成，已回滚：${result.reason}" + cleanupWarning?.let { " $it" }.orEmpty()
                )
            }
        )
    }

    private suspend fun restoreLegacyPortableBackup(app: ExpenseCaptureApplication, uri: Uri, token: Long) {
        updateRestoreState(token, BackupRestoreUiState(step = BackupRestoreStep.RESTORING, busy = true, primaryMessage = "正在按旧版兼容方式导入…"))
        val result = withContext(Dispatchers.IO) {
            val archive = contentResolver.openInputStream(uri)?.use {
                PortableSubscriptionArchive.parse(it, tempOperations = app.portableArchiveTemporaryOperations)
            }
            // 解析阶段仍可取消；一旦进入事务，页面返回会被 busy 拦截，避免后台继续写入。
            if (!restoreStageSession.isActive(token)) return@withContext null
            archive?.let { app.restorePortableLedger(it) }
        }
        updateRestoreState(token,
            if (result == null) BackupRestoreUiState.failure("无法读取旧版便携账本")
            else BackupRestoreUiState.result(
                emptySet(),
                "旧版便携账本已导入：流水 ${result.restoredExpenses} 条，订阅 ${result.restoredPlans} 项，执行记录 ${result.restoredOccurrences} 条。"
            )
        )
    }

    private fun copyRestoreInput(app: ExpenseCaptureApplication, uri: Uri): com.nanzhufeng.expensecapture.data.maintenance.TemporaryFileLease {
        val lease = app.temporaryFileStore.createFile(
            com.nanzhufeng.expensecapture.data.maintenance.TemporaryPurpose.FULL_RESTORE,
            "nanfeng-full-restore-",
            ".zip"
        )
        val target = lease.file
        try {
            contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().buffered().use { output -> input.copyTo(output, 64 * 1024) }
            } ?: error("无法读取所选备份文件")
            return lease
        } catch (failure: Throwable) {
            lease.close()
            throw failure
        }
    }

    private fun openNotificationSettings() {
        startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    private fun openNotificationSourceSettings(platform: NotificationSourcePlatform) {
        val intents = listOf(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, platform.packageName),
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                .setData(Uri.fromParts("package", platform.packageName, null))
        )
        for (intent in intents) {
            if (intent.resolveActivity(packageManager) == null) continue
            try {
                startActivity(intent)
                pendingNotificationSourcePlatform = platform
                return
            } catch (_: ActivityNotFoundException) {
                // 尝试下一个系统设置入口。
            }
        }
        showIslandMessage("无法打开该应用的系统设置，请在系统设置中手动开启通知")
    }

    private fun isNotificationListenerEnabled(): Boolean {
        val enabledListeners = Settings.Secure.getString(
            contentResolver,
            "enabled_notification_listeners"
        ).orEmpty()
        return enabledListeners.contains(packageName)
    }

    private fun authenticatePrivateLedger(skin: AppSkin, onAuthenticated: () -> Unit) {
        val app = application as ExpenseCaptureApplication
        if (app.privateLedgerTotp.configured) {
            val dialogContext = com.nanzhufeng.expensecapture.ui.theme.appSkinDialogContext(this, skin.tokens)
            AlertDialog.Builder(dialogContext)
                .setTitle("验证显示")
                .setItems(arrayOf("系统验证", "Google Authenticator")) { _, selected ->
                    if (selected == 0) authenticatePrivateLedgerWithDevice(onAuthenticated)
                    else promptPrivateLedgerTotp(app, skin, onAuthenticated)
                }
                .show().also { com.nanzhufeng.expensecapture.ui.theme.centerAppSkinDialogTitle(it) }
            return
        }
        authenticatePrivateLedgerWithDevice(onAuthenticated)
    }

    private fun authenticatePrivateLedgerWithDevice(onAuthenticated: () -> Unit) {
        val prompt = BiometricPrompt.Builder(this)
            .setTitle("验证显示")
            .apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    setAllowedAuthenticators(
                        BiometricManager.Authenticators.BIOMETRIC_STRONG or
                            BiometricManager.Authenticators.DEVICE_CREDENTIAL
                    )
                } else {
                    @Suppress("DEPRECATION")
                    setDeviceCredentialAllowed(true)
                }
            }
            .build()
        prompt.authenticate(
            CancellationSignal(),
            mainExecutor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onAuthenticated()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    if (errorCode != BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED) {
                        showIslandMessage("验证未完成：$errString", IslandKind.ERROR)
                    }
                }
            }
        )
    }

    private fun promptPrivateLedgerTotp(
        app: ExpenseCaptureApplication,
        skin: AppSkin,
        onAuthenticated: () -> Unit
    ) {
        val dialogContext = com.nanzhufeng.expensecapture.ui.theme.appSkinDialogContext(this, skin.tokens)
        val codeInput = com.nanzhufeng.expensecapture.ui.theme.appSkinDialogInput(dialogContext, skin.tokens).apply {
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            hint = "请输入6位动态码"
            gravity = Gravity.CENTER
        }
        AlertDialog.Builder(dialogContext)
            .setTitle("Google Authenticator 验证")
            .setView(codeInput)
            .setNegativeButton("取消", null)
            .setPositiveButton("验证", null)
            .create()
            .also { dialog ->
                dialog.setOnShowListener {
                    com.nanzhufeng.expensecapture.ui.theme.centerAppSkinDialogTitle(dialog)
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                        if (app.privateLedgerTotp.verify(codeInput.text.toString())) {
                            dialog.dismiss()
                            onAuthenticated()
                        } else {
                            codeInput.error = "动态码无效或已过期"
                        }
                    }
                }
                dialog.show()
            }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            (application as ExpenseCaptureApplication).privateLedgerAccess.lock()
        }
    }

}

private fun ledgerDateRange(
    filter: LedgerDateFilter,
    customStart: String,
    customEnd: String,
    today: LocalDate,
    zoneId: ZoneId = ZoneId.systemDefault()
): Pair<Long?, Long?> = when (filter) {
    LedgerDateFilter.ALL -> null to null
    LedgerDateFilter.TODAY,
    LedgerDateFilter.WEEK,
    LedgerDateFilter.MONTH,
    LedgerDateFilter.YEAR -> {
        val preset = when (filter) {
            LedgerDateFilter.TODAY -> LedgerRangePreset.TODAY
            LedgerDateFilter.WEEK -> LedgerRangePreset.WEEK
            LedgerDateFilter.MONTH -> LedgerRangePreset.MONTH
            LedgerDateFilter.YEAR -> LedgerRangePreset.YEAR
            else -> error("Unsupported ledger range: $filter")
        }
        LedgerDateRanges.resolve(preset, today, zoneId).let { it.startInclusive to it.endExclusive }
    }
    LedgerDateFilter.CUSTOM -> {
        val start = runCatching { LocalDate.parse(customStart) }.getOrNull()
            ?.atStartOfDay(zoneId)?.toInstant()?.toEpochMilli()
        val end = runCatching { LocalDate.parse(customEnd) }.getOrNull()
            ?.plusDays(1)?.atStartOfDay(zoneId)?.toInstant()?.toEpochMilli()
        start to end
    }
}

private fun SourceType?.toLedgerSourceSet(): Set<SourceType> = when (this) {
    null -> emptySet()
    SourceType.CSV -> setOf(SourceType.CSV, SourceType.XLSX)
    else -> setOf(this)
}

private fun captureReviewResultMessage(
    result: com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewActionResult
): String = when (result) {
    is com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewActionResult.Imported -> "已确认录入"
    is com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewActionResult.Duplicate -> "该流水已存在，未重复录入"
    is com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewActionResult.NeedsFields -> "请先补充：${result.fields.joinToString("、") { com.nanzhufeng.expensecapture.domain.capture.review.captureReviewFieldLabel(it) }}"
    com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewActionResult.RejectedByUser -> "已标记为不录入"
    is com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewActionResult.SystemFailure -> result.reason
}

private fun Modifier.swipeBack(
    enabled: Boolean,
    onBack: () -> Unit
): Modifier {
    if (!enabled) return this
    return pointerInput(Unit) {
        var totalDrag = 0f
        detectHorizontalDragGestures(
            onDragStart = { totalDrag = 0f },
            onHorizontalDrag = { _, dragAmount -> totalDrag += dragAmount },
            onDragEnd = {
                if (totalDrag > 120f) onBack()
            }
        )
    }
}
