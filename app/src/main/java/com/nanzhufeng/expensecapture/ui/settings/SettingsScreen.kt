package com.nanzhufeng.expensecapture.ui.settings

import com.nanzhufeng.expensecapture.ui.common.appFormFieldColors

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.activity.compose.BackHandler
import com.nanzhufeng.expensecapture.ui.common.AppButton as Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import com.nanzhufeng.expensecapture.ui.theme.AppIcon as Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nanzhufeng.expensecapture.data.importexport.ImportReport
import com.nanzhufeng.expensecapture.data.db.ScreenshotEvidenceEntity
import com.nanzhufeng.expensecapture.data.importexport.ExportDateRange
import com.nanzhufeng.expensecapture.data.importexport.ImageImportPreviewFormatter
import com.nanzhufeng.expensecapture.data.importexport.AsyncImageImportReviewDraftStore
import com.nanzhufeng.expensecapture.data.importexport.ImageImportReviewSourceFactory
import com.nanzhufeng.expensecapture.data.importexport.UnmatchedRefundReportItem
import com.nanzhufeng.expensecapture.data.notification.NotificationSourcePlatform
import com.nanzhufeng.expensecapture.data.notification.NotificationSourceSetup
import com.nanzhufeng.expensecapture.data.repository.DataClearSelection
import com.nanzhufeng.expensecapture.ui.common.GlassCard
import com.nanzhufeng.expensecapture.ui.common.AppAlertDialog
import com.nanzhufeng.expensecapture.ui.common.SectionHeader
import com.nanzhufeng.expensecapture.ui.common.readingMaxWidthFor
import com.nanzhufeng.expensecapture.ui.common.SuishoujiColors
import com.nanzhufeng.expensecapture.ui.common.sourceAccent
import com.nanzhufeng.expensecapture.ui.common.accessibleContentColor
import com.nanzhufeng.expensecapture.ui.common.accessiblePreferredColor
import com.nanzhufeng.expensecapture.ui.common.AppDateRangePickerDialog
import com.nanzhufeng.expensecapture.ui.capture.FlatIcon
import com.nanzhufeng.expensecapture.ui.capture.FlatIconKind
import com.nanzhufeng.expensecapture.ui.capture.iconKindForSource
import com.nanzhufeng.expensecapture.ui.presentation.MoneyText
import com.nanzhufeng.expensecapture.ui.common.SecondaryPageHeader
import com.nanzhufeng.expensecapture.ui.theme.AppSkin
import com.nanzhufeng.expensecapture.ui.theme.AppFontSize
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens
import com.nanzhufeng.expensecapture.viewmodel.SourceStatus
import com.nanzhufeng.expensecapture.domain.model.SourceType
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import com.nanzhufeng.expensecapture.data.maintenance.TemporaryCleanupResult
import com.nanzhufeng.expensecapture.data.maintenance.TemporaryStorageSummary
import com.nanzhufeng.expensecapture.data.ai.ScreenshotAiUsageController
import com.nanzhufeng.expensecapture.data.ai.SecureScreenshotAiSettings
import com.nanzhufeng.expensecapture.data.cloud.CloudSyncState
import com.nanzhufeng.expensecapture.data.cloud.NanfengCloudSyncCoordinator
import com.nanzhufeng.expensecapture.data.cloud.NanfengGoogleSignInClient
import com.nanzhufeng.expensecapture.data.privacy.TotpProvisioning
import com.nanzhufeng.expensecapture.domain.ledger.query.LedgerVisibility
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter

internal val SettingsBottomContentInset = 24.dp

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    selectedSkin: AppSkin,
    onSkinPreview: (AppSkin) -> Unit,
    onSkinCommitted: (AppSkin) -> Unit,
    selectedFontSize: AppFontSize,
    onFontSizeCommitted: (AppFontSize) -> Unit,
    notificationEnabled: Boolean,
    notificationSourceSetups: List<NotificationSourceSetup>,
    sourceStatuses: List<SourceStatus>,
    latestImportReport: ImportReport?,
    importProgressMessage: String?,
    screenshotCaptureEnabled: Boolean,
    screenshotAutoDeleteEnabled: Boolean,
    screenshotAutoDeletePermissionGranted: Boolean,
    latestScreenshotEvidence: ScreenshotEvidenceEntity?,
    subscriptionPlanCount: Int,
    nearestSubscriptionDue: LocalDate?,
    onOpenPermission: () -> Unit,
    onOpenNotificationSourceSettings: (NotificationSourcePlatform) -> Unit,
    onOpenManualEntry: () -> Unit,
    onImportData: () -> Unit,
    onImportImage: () -> Unit,
    onOpenImageEvidence: (Long) -> Unit,
    onEnableScreenshotCapture: () -> Unit,
    onDisableScreenshotCapture: () -> Unit,
    onOpenScreenshotDeletionSettings: () -> Unit,
    onOpenScreenshotBackgroundSettings: () -> Unit,
    onReanalyzeImageReview: suspend (ImportReport) -> ImportReport,
    onApplyImageReview: suspend (ImportReport) -> ImportReport,
    onDismissImportReport: suspend () -> Unit,
    imageImportReviewDraftStore: AsyncImageImportReviewDraftStore,
    onExportCsv: (ExportDateRange) -> Unit,
    onExportXlsx: (ExportDateRange) -> Unit,
    onExportImage: (ExportDateRange) -> Unit,
    onOpenBackupRestore: () -> Unit,
    exportDirectoryLabel: String,
    onChooseExportDirectory: () -> Unit,
    onClearData: (DataClearSelection) -> Unit,
    onOpenCategories: () -> Unit,
    onOpenSubscriptions: () -> Unit,
    privateLedgerVisibility: LedgerVisibility,
    onRequestPrivateLedgerAccess: () -> Unit,
    onLockPrivateLedger: () -> Unit,
    privateLedgerAuthenticatorConfigured: Boolean,
    onVerifyPrivateLedgerTotp: (String) -> Boolean,
    onUnlockPrivateLedger: () -> Unit,
    onBeginPrivateLedgerTotp: () -> TotpProvisioning,
    onConfirmPrivateLedgerTotp: (String) -> Boolean,
    onCancelPrivateLedgerTotpEnrollment: () -> Unit,
    screenshotAiSettings: SecureScreenshotAiSettings,
    screenshotAiUsageController: ScreenshotAiUsageController,
    nanfengCloudSyncCoordinator: NanfengCloudSyncCoordinator,
    nanfengGoogleSignInClient: NanfengGoogleSignInClient,
    readTemporaryStorage: () -> TemporaryStorageSummary,
    clearTemporaryStorage: () -> TemporaryCleanupResult,
    evidenceStorageState: EvidenceStorageManagementUiState,
    onRefreshEvidenceStorage: () -> Unit,
    onShowEvidenceClearConfirmation: () -> Unit,
    onDismissEvidenceClearConfirmation: () -> Unit,
    onClearConfirmedEvidence: () -> Unit,
    modifier: Modifier = Modifier,
    onRootPageChanged: (Boolean) -> Unit = {}
) {
    val cloudSyncState by nanfengCloudSyncCoordinator.state.collectAsState()
    var page by rememberSaveable { mutableStateOf(SettingsPage.ROOT) }
    val rootStateHolder = rememberSaveableStateHolder()
    LaunchedEffect(page) { onRootPageChanged(page == SettingsPage.ROOT) }
    val scope = rememberCoroutineScope()
    var imageImportReviewState by remember { mutableStateOf<ImageImportReviewUiState?>(null) }
    var imageImportReviewReanalyzing by remember { mutableStateOf(false) }
    var requestedImageReviewReport by remember { mutableStateOf<ImportReport?>(null) }
    val draftWriteFailure by imageImportReviewDraftStore.writeFailure.collectAsState()
    var imageImportReviewActionMessage by remember { mutableStateOf<String?>(null) }
    BackHandler(enabled = page != SettingsPage.ROOT) {
        page = when (page) {
            SettingsPage.IMAGE_IMPORT_REVIEW,
            SettingsPage.IMPORT_REPORT -> SettingsPage.EXPORT
            else -> SettingsPage.ROOT
        }
    }

    val openImageReview: (ImportReport) -> Unit = { report ->
        requestedImageReviewReport = report
        imageImportReviewState = null
        imageImportReviewActionMessage = null
        page = SettingsPage.IMAGE_IMPORT_REVIEW
    }
    LaunchedEffect(page, requestedImageReviewReport) {
        if (page != SettingsPage.IMAGE_IMPORT_REVIEW) return@LaunchedEffect
        try {
            val session = imageImportReviewDraftStore.load()
            imageImportReviewState = withContext(Dispatchers.Default) {
                restoreImageImportReviewState(requestedImageReviewReport ?: latestImportReport, session)
            }
            imageImportReviewState?.let { imageImportReviewDraftStore.save(it.toSession()) }
        } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled
        } catch (_: Exception) { imageImportReviewActionMessage = "无法读取复核草稿，请返回后重试" }
    }

    Box(modifier = modifier.fillMaxSize().navigationBarsPadding()) {
    when (page) {
        SettingsPage.ROOT -> rootStateHolder.SaveableStateProvider("settings-root") {
            SettingsRootScreen(
                onBack = onBack,
                selectedSkin = selectedSkin,
                onSkinPreview = onSkinPreview,
                onSkinCommitted = onSkinCommitted,
                selectedFontSize = selectedFontSize,
                onFontSizeCommitted = onFontSizeCommitted,
                latestImportReport = latestImportReport,
                operationProgressMessage = importProgressMessage,
                onOpenExport = { page = SettingsPage.EXPORT },
                onOpenBackupRestore = onOpenBackupRestore,
                exportDirectoryLabel = exportDirectoryLabel,
                onChooseExportDirectory = onChooseExportDirectory,
                cloudSyncState = cloudSyncState,
                onOpenCloudSync = { page = SettingsPage.NANFENG_CLOUD },
                onOpenDataCleanup = { page = SettingsPage.DATA_CLEANUP },
                onOpenCategories = onOpenCategories,
                subscriptionPlanCount = subscriptionPlanCount,
                nearestSubscriptionDue = nearestSubscriptionDue,
                onOpenSubscriptions = onOpenSubscriptions,
                onOpenPrivateLedger = { page = SettingsPage.PRIVATE_LEDGER },
                onOpenAiSettings = { page = SettingsPage.NANFENG_AI },
                onOpenAbout = { page = SettingsPage.ABOUT },
                onOpenCaptureSettings = { page = SettingsPage.ONE_SHOT_CAPTURE },
                modifier = Modifier
            )
        }
        SettingsPage.EXPORT -> rootStateHolder.SaveableStateProvider("settings-export") {
            SettingsExportScreen(
                onBack = { page = SettingsPage.ROOT },
                onImportImage = onImportImage,
                onImportData = onImportData,
                onOpenManualEntry = onOpenManualEntry,
                latestImportReport = latestImportReport,
                onOpenImportReport = { page = SettingsPage.IMPORT_REPORT },
                onExportCsv = onExportCsv,
                onExportXlsx = onExportXlsx,
                onExportImage = onExportImage,
                operationProgressMessage = importProgressMessage
            )
        }
        SettingsPage.DATA_CLEANUP -> DataCleanupSettingsScreen(
            readTemporaryStorage = readTemporaryStorage,
            clearTemporaryStorage = clearTemporaryStorage,
            onClearData = onClearData,
            onBack = { page = SettingsPage.ROOT },
            evidenceStorageState = evidenceStorageState,
            onRefreshEvidenceStorage = onRefreshEvidenceStorage,
            onShowEvidenceClearConfirmation = onShowEvidenceClearConfirmation,
            onDismissEvidenceClearConfirmation = onDismissEvidenceClearConfirmation,
            onClearConfirmedEvidence = onClearConfirmedEvidence
        )
        // Restore old saved navigation without retaining the removed intermediate page.
        SettingsPage.SOURCES -> LaunchedEffect(Unit) { page = SettingsPage.ONE_SHOT_CAPTURE }
        SettingsPage.IMPORT_REPORT -> ImportReportScreen(
            report = latestImportReport,
            operationProgressMessage = importProgressMessage,
            onOpenImageReview = openImageReview,
            onDismissReport = {
                onDismissImportReport()
                imageImportReviewState = null
                requestedImageReviewReport = null
                page = SettingsPage.EXPORT
            },
            onBack = { page = SettingsPage.EXPORT },
            modifier = Modifier
        )
        SettingsPage.IMAGE_IMPORT_REVIEW -> if (imageImportReviewState == null) {
            Column(Modifier.fillMaxSize()) {
                SecondaryPageHeader(title = "图片复核", onBack = { page = SettingsPage.EXPORT })
                Text(imageImportReviewActionMessage ?: "正在读取复核草稿…", Modifier.padding(20.dp))
            }
        } else ImageImportReviewScreen(
            state = checkNotNull(imageImportReviewState),
            onOpenImageEvidence = onOpenImageEvidence,
            onSelectDay = { day ->
                imageImportReviewState = checkNotNull(imageImportReviewState).copy(selectedDay = day)
                imageImportReviewDraftStore.enqueueSave(checkNotNull(imageImportReviewState).toSession())
            },
            onUpdateState = { updated ->
                imageImportReviewState = updated
                imageImportReviewDraftStore.enqueueSave(updated.toSession())
            },
            reanalyzeMessage = draftWriteFailure ?: imageImportReviewActionMessage ?: importProgressMessage,
            isReanalyzing = imageImportReviewReanalyzing || importProgressMessage != null,
            onRetryDraftSave = if (draftWriteFailure != null) ({
                imageImportReviewState?.let { imageImportReviewDraftStore.enqueueSave(it.toSession()) }
                Unit
            }) else null,
            onReanalyze = reanalyze@ {
                if (imageImportReviewReanalyzing) return@reanalyze
                imageImportReviewReanalyzing = true
                scope.launch {
                    imageImportReviewActionMessage = "正在重新分析原图…"
                    try {
                        val refreshed = onReanalyzeImageReview(checkNotNull(imageImportReviewState).source.baseReport)
                        imageImportReviewState = withContext(Dispatchers.Default) { ImageImportReviewUiState.from(refreshed) }
                        imageImportReviewDraftStore.enqueueSave(checkNotNull(imageImportReviewState).toSession())
                        imageImportReviewActionMessage = "重新分析完成，请处理剩余项目"
                    } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled
                    } catch (_: Exception) {
                        imageImportReviewActionMessage = "重新分析失败，复核选择已保留，请重试"
                    } finally { imageImportReviewReanalyzing = false }
                }
            },
            onReviewReady = { reviewedReport ->
                val savedReport = onApplyImageReview(reviewedReport)
                imageImportReviewState = withContext(Dispatchers.Default) { ImageImportReviewUiState.from(savedReport) }
                requestedImageReviewReport = savedReport
                if (savedReport.hasImageReviewWork) {
                    imageImportReviewActionMessage = "已保存可处理项目，仍有写入提醒需要复核"
                } else {
                    imageImportReviewState = null
                    requestedImageReviewReport = null
                    page = SettingsPage.EXPORT
                }
            },
            onDismissReport = {
                onDismissImportReport()
                imageImportReviewState = null
                requestedImageReviewReport = null
                page = SettingsPage.EXPORT
            },
            onBack = { page = SettingsPage.EXPORT },
            modifier = Modifier
        )
        SettingsPage.NANFENG_AI -> NanfengAiSettingsScreen(
            settings = screenshotAiSettings,
            usageController = screenshotAiUsageController,
            onBack = { page = SettingsPage.ROOT },
            modifier = Modifier
        )
        SettingsPage.NANFENG_CLOUD -> NanfengCloudSettingsScreen(
            coordinator = nanfengCloudSyncCoordinator,
            googleSignInClient = nanfengGoogleSignInClient,
            onClearLocalData = {
                onClearData(
                    DataClearSelection(
                        ledger = true,
                        learning = true,
                        customCategories = true,
                        importReport = true,
                        subscriptions = true
                    )
                )
            },
            onBack = { page = SettingsPage.ROOT },
            modifier = Modifier
        )
        SettingsPage.PRIVATE_LEDGER -> PrivateLedgerSettingsScreen(
            visibility = privateLedgerVisibility,
            onRequestAccess = onRequestPrivateLedgerAccess,
            onLock = onLockPrivateLedger,
            authenticatorConfigured = privateLedgerAuthenticatorConfigured,
            onVerifyTotp = onVerifyPrivateLedgerTotp,
            onUnlock = onUnlockPrivateLedger,
            onBeginTotp = onBeginPrivateLedgerTotp,
            onConfirmTotp = onConfirmPrivateLedgerTotp,
            onCancelTotpEnrollment = onCancelPrivateLedgerTotpEnrollment,
            onBack = { page = SettingsPage.ROOT },
            modifier = Modifier
        )
        SettingsPage.ONE_SHOT_CAPTURE -> OneShotCaptureSettingsScreen(
            onBack = { page = SettingsPage.ROOT },
            modifier = Modifier
        )
        SettingsPage.ABOUT -> AboutScreen(
            onBack = { page = SettingsPage.ROOT },
            modifier = Modifier
        )
    }
    }
}

private enum class SettingsPage {
    ROOT,
    EXPORT,
    DATA_CLEANUP,
    SOURCES,
    IMPORT_REPORT,
    IMAGE_IMPORT_REVIEW,
    NANFENG_AI,
    NANFENG_CLOUD,
    PRIVATE_LEDGER,
    ABOUT,
    ONE_SHOT_CAPTURE
}

/** 设置首页直接进入一键采集；导入与导出使用独立入口。 */
internal data class RecordSourceEntrySpec(
    val title: String,
    val supportingText: String
)

internal fun recordSourceEntrySpec(): RecordSourceEntrySpec = RecordSourceEntrySpec(
    title = "一键采集",
    supportingText = "双指上划 · 上下音量键"
)

@Composable
private fun SettingsRootScreen(
    onBack: () -> Unit,
    selectedSkin: AppSkin,
    onSkinPreview: (AppSkin) -> Unit,
    onSkinCommitted: (AppSkin) -> Unit,
    selectedFontSize: AppFontSize,
    onFontSizeCommitted: (AppFontSize) -> Unit,
    latestImportReport: ImportReport?,
    operationProgressMessage: String?,
    onOpenExport: () -> Unit,
    onOpenBackupRestore: () -> Unit,
    exportDirectoryLabel: String,
    onChooseExportDirectory: () -> Unit,
    cloudSyncState: CloudSyncState,
    onOpenCloudSync: () -> Unit,
    onOpenDataCleanup: () -> Unit,
    onOpenCategories: () -> Unit,
    subscriptionPlanCount: Int,
    nearestSubscriptionDue: LocalDate?,
    onOpenSubscriptions: () -> Unit,
    onOpenPrivateLedger: () -> Unit,
    onOpenAiSettings: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenCaptureSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppSkinTokens.current
    var showSkinPicker by rememberSaveable { mutableStateOf(false) }
    var showFontSizePicker by rememberSaveable { mutableStateOf(false) }
    var fontSizeAnchor by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val readingMaxWidth = readingMaxWidthFor(maxWidth)
        Column(Modifier.fillMaxSize().statusBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            SecondaryPageHeader(title = "设置", onBack = onBack, modifier = Modifier.padding(horizontal = 16.dp))
            LazyColumn(
                modifier = Modifier
                    .then(readingMaxWidth?.let { Modifier.widthIn(max = it) } ?: Modifier)
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(bottom = SettingsBottomContentInset),
                verticalArrangement = Arrangement.spacedBy(2.5f.dp)
            ) {
                if (operationProgressMessage != null) {
                    item {
                        OperationProgressRow(operationProgressMessage)
                    }
                }

                item {
                    SectionHeader(
                        title = "外观",
                        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                    )
                }
                item {
                    SkinPickerSettingRow(
                        selectedSkin = selectedSkin,
                        onClick = { showSkinPicker = true },
                        modifier = Modifier.semantics {
                            contentDescription = "当前皮肤：${selectedSkin.displayName}，点击选择视觉皮肤"
                        }
                    )
                }
                item {
                    SettingsActionGroup(
                        items = listOf(
                            SettingsActionItem(
                                key = "font-size", title = "字体大小", valueText = selectedFontSize.displayName,
                                accent = colors.primaryAccent,
                                icon = { FlatIcon(FlatIconKind.FONT, colors.primaryAccent, Modifier.size(30.dp)) },
                                onClick = { showFontSizePicker = true },
                                onBoundsChanged = { fontSizeAnchor = it }
                            ),
                            SettingsActionItem(
                                key = "private-ledger", title = "显示偏好", accent = SuishoujiColors.MistBlue,
                                icon = { FlatIcon(FlatIconKind.VISIBILITY, SuishoujiColors.MistBlue, Modifier.size(30.dp)) },
                                onClick = onOpenPrivateLedger
                            )
                        )
                    )
                }

                item {
                    SectionHeader(
                        title = "基础功能",
                        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                    )
                }
                item {
                    SettingsRecordSection(
                        onOpenCaptureSettings = onOpenCaptureSettings,
                        planCount = subscriptionPlanCount,
                        nearestDue = nearestSubscriptionDue,
                        onOpenSubscriptions = onOpenSubscriptions,
                        onOpenCategories = onOpenCategories,
                        onOpenAiSettings = onOpenAiSettings
                    )
                }


                item {
                    SectionHeader(
                        title = "数据",
                        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                    )
                }
                item {
                    SettingsDataSection(
                        onOpenExport = onOpenExport,
                        onOpenBackupRestore = onOpenBackupRestore,
                        exportDirectoryLabel = exportDirectoryLabel,
                        onChooseExportDirectory = onChooseExportDirectory,
                        cloudSyncState = cloudSyncState,
                        onOpenCloudSync = onOpenCloudSync,
                        onOpenDataCleanup = onOpenDataCleanup
                    )
                }

                item {
                    SectionHeader(
                        title = "关于",
                        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                    )
                }
                item {
                    SettingsAboutSection(onOpenAbout = onOpenAbout)
                }
            }
        }
    }
    if (showSkinPicker) {
        AppSkinPickerDialog(
            selectedSkin = selectedSkin,
            onSkinPreview = onSkinPreview,
            onSkinCommitted = onSkinCommitted,
            onDismissRequest = { showSkinPicker = false }
        )
    }
    if (showFontSizePicker && fontSizeAnchor != null) {
        FontSizePickerPopup(
            anchorBounds = requireNotNull(fontSizeAnchor),
            selectedFontSize = selectedFontSize,
            onFontSizeSelected = onFontSizeCommitted,
            onDismissRequest = { showFontSizePicker = false }
        )
    }
}

@Composable
internal fun ImportReportCard(
    report: ImportReport,
    onOpenImageReview: (ImportReport) -> Unit
) {
    val reviewSummary = remember(report) {
        val groups = ImageImportReviewSourceFactory.fromReport(report).unresolvedGroups
        ImageImportReviewPresentationPolicy.summary(groups)
    }
    val liveOrderCount = if (reviewSummary.orderCount + reviewSummary.noticeCount > 0) {
        reviewSummary.orderCount
    } else {
        report.imageReviewCount
    }
    val liveNoticeCount = if (reviewSummary.orderCount + reviewSummary.noticeCount > 0) {
        reviewSummary.noticeCount
    } else {
        report.imageRetryableFailureCount
    }
    val hasTechnicalDetails = report.recognizedTextPreview.isNotBlank() ||
        report.imageReconciliationSummary.isNotBlank() ||
        report.imageDiagnostics.isNotEmpty() ||
        report.tableRejectedRows.isNotEmpty()
    var technicalDetailsExpanded by rememberSaveable { mutableStateOf(false) }
    SettingCard(
        title = "最近导入报告",
        subtitle = compactImportReportSummary(report)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!report.hasImageReviewWork && report.message.isNotBlank()) {
                Text(report.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
            }
            if (report.hasImageReviewWork) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SuishoujiColors.WarmOrange.copy(alpha = 0.08f))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text(
                        "待确认 $liveOrderCount 笔订单 · 核对提醒 $liveNoticeCount",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "可信明细已经正常入账；这里仅保留冲突、缺失或识别失败的图片，不会再次确认整个批次。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(onClick = { onOpenImageReview(report) }, modifier = Modifier.fillMaxWidth()) {
                        Text("处理待复核项目")
                    }
                }
            }
            if (hasTechnicalDetails) {
                TextButton(onClick = { technicalDetailsExpanded = !technicalDetailsExpanded }) {
                    Text(if (technicalDetailsExpanded) "收起技术详情" else "查看技术详情")
                }
            }
            if (technicalDetailsExpanded && report.recognizedTextPreview.isNotBlank()) {
                Text(
                    "识别文字：\n${report.recognizedTextPreview}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (
                technicalDetailsExpanded &&
                !report.isCompletedImageReviewReport &&
                report.imageReconciliationSummary.isNotBlank()
            ) {
                Text(
                    report.imageReconciliationSummary,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (technicalDetailsExpanded && report.imageDiagnostics.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SuishoujiColors.MistBlue.copy(alpha = 0.08f))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        "逐图诊断",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    report.imageDiagnostics.forEach { item ->
                        Text(
                            "图${item.index}：候选 ${item.candidateCount} 组，文字 ${item.recognizedLineCount} 行，解析 ${item.parsedCount} 条。${item.message}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (item.parsedPreview.isNotBlank()) {
                            Text(
                                item.parsedPreview.lines().take(3).joinToString("\n"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        item.candidateDecisions.take(4).forEach { decision ->
                            Text(
                                "${decision.status}：${decision.selectedSource.ifBlank { "候选" }} ${decision.selectedPosition}。${decision.reason}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (decision.status == "UNRESOLVED") SuishoujiColors.DustyRed else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (item.candidateDecisions.size > 4) {
                            Text(
                                "还有 ${item.candidateDecisions.size - 4} 组候选决定未显示",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            if (technicalDetailsExpanded && report.tableRejectedRows.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SuishoujiColors.DustyRed.copy(alpha = 0.08f))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        "表格拒绝明细",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    report.tableRejectedRows.take(8).forEach { item ->
                        Text(
                            "${item.fileType} / ${item.sheetName} / 第 ${item.rowNumber} 行：${item.reason}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (report.tableRejectedRows.size > 8) {
                        Text(
                            "还有 ${report.tableRejectedRows.size - 8} 行未显示",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            if (report.unmatchedRefunds.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    report.unmatchedRefunds.take(5).forEach { item ->
                        UnmatchedRefundRow(item)
                    }
                    if (report.unmatchedRefunds.size > 5) {
                        Text(
                            "还有 ${report.unmatchedRefunds.size - 5} 条未显示",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UnmatchedRefundRow(item: UnmatchedRefundReportItem) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SuishoujiColors.DustyRed.copy(alpha = 0.07f), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(item.merchant, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
            Text("${item.category} · ${item.note.ifBlank { "无备注" }}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            "退 ${MoneyText.plain(item.amount)}",
            style = MaterialTheme.typography.labelSmall,
            color = SuishoujiColors.DustyRed,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun SettingsRecordSection(
    planCount: Int,
    nearestDue: LocalDate?,
    onOpenCaptureSettings: () -> Unit,
    onOpenSubscriptions: () -> Unit,
    onOpenCategories: () -> Unit,
    onOpenAiSettings: () -> Unit
) {
    val sourceEntry = recordSourceEntrySpec()
    val context = androidx.compose.ui.platform.LocalContext.current
    val probe = remember(context) { (context.applicationContext as com.nanzhufeng.expensecapture.ExpenseCaptureApplication).shortcutProbe }
    val captureState by probe.state.collectAsState()
    val captureBindings by rememberCaptureShortcutBindings()
    val subscriptionSummary = if (planCount == 0) "未设置" else "$planCount 项"
    val subscriptionDescription = nearestDue
        ?.takeIf { planCount > 0 }
        ?.let { "最近 ${it.monthValue}月${it.dayOfMonth}日扣款" }
    SettingsActionGroup(
        items = listOf(
            SettingsActionItem(
                key = "sources",
                title = sourceEntry.title,
                supportingText = sourceEntry.supportingText,
                valueText = captureConfigurationLabel(captureState, captureBindings),
                accent = SuishoujiColors.MossGreen,
                icon = {
                    FlatIcon(
                        FlatIconKind.SHIELD,
                        SuishoujiColors.MossGreen,
                        Modifier.size(30.dp)
                    )
                },
                onClick = onOpenCaptureSettings
            ),
            SettingsActionItem(
                key = "nanfeng-ai", title = "AI 模型服务", accent = SuishoujiColors.WarmOrange,
                icon = { FlatIcon(FlatIconKind.AI_KNOT, SuishoujiColors.WarmOrange, Modifier.size(30.dp)) },
                onClick = onOpenAiSettings
            ),
            SettingsActionItem(
                key = "categories",
                title = "分类管理",
                accent = SuishoujiColors.MossGreen,
                icon = {
                    FlatIcon(
                        FlatIconKind.CATEGORIES,
                        SuishoujiColors.MossGreen,
                        Modifier.size(30.dp)
                    )
                },
                onClick = onOpenCategories
            ),
            SettingsActionItem(
                key = "subscriptions",
                title = "定期扣款",
                supportingText = subscriptionDescription,
                valueText = subscriptionSummary,
                accent = SuishoujiColors.SoftPurple,
                icon = {
                    FlatIcon(
                        FlatIconKind.CALENDAR,
                        SuishoujiColors.SoftPurple,
                        Modifier.size(30.dp)
                    )
                },
                onClick = onOpenSubscriptions
            )
        )
    )
}

internal fun recordMethodActionEnabled(source: SourceType, isImporting: Boolean): Boolean =
    !isImporting || source == SourceType.MANUAL

@Composable
private fun SettingsAboutSection(onOpenAbout: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val versionName = remember(context) { nanfengjiAboutInfo(context).versionName }
    SettingsActionGroup(items = buildList {
        add(SettingsActionItem(
            key = "about-nanfengji", title = "南枫记", valueText = "v$versionName",
            accent = SuishoujiColors.MossGreen,
            icon = { FlatIcon(FlatIconKind.INFO, SuishoujiColors.MossGreen, Modifier.size(30.dp)) },
            onClick = onOpenAbout
        ))

    })
}

@Composable
private fun SettingsDataSection(
    onOpenExport: () -> Unit,
    onOpenBackupRestore: () -> Unit,
    exportDirectoryLabel: String,
    onChooseExportDirectory: () -> Unit,
    cloudSyncState: CloudSyncState,
    onOpenCloudSync: () -> Unit,
    onOpenDataCleanup: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingsActionGroup(
            items = listOf(
                SettingsActionItem(
                    key = "nanfeng-account", title = "Google 账号与同步",
                    supportingText = cloudSyncStateLabel(cloudSyncState), accent = SuishoujiColors.MistBlue,
                    icon = { FlatIcon(FlatIconKind.ACCOUNT, SuishoujiColors.MistBlue, Modifier.size(30.dp)) },
                    onClick = onOpenCloudSync
                ),
                SettingsActionItem(
                    key = "export",
                    title = "导入与导出",
                    accent = SuishoujiColors.MossGreen,
                    icon = {
                        FlatIcon(
                            FlatIconKind.EXPORT,
                            SuishoujiColors.MossGreen,
                            Modifier.size(30.dp)
                        )
                    },
                    onClick = onOpenExport
                ),
                SettingsActionItem(
                    key = "backup",
                    title = "备份与恢复",
                    accent = SuishoujiColors.WarmOrange,
                    icon = {
                        FlatIcon(
                            FlatIconKind.BACKUP,
                            SuishoujiColors.WarmOrange,
                            Modifier.size(30.dp)
                        )
                    },
                    onClick = onOpenBackupRestore
                ),
                SettingsActionItem(
                    key = "export-directory",
                    title = "导出路径",
                    supportingText = exportDirectoryLabel,
                    accent = SuishoujiColors.MistBlue,
                    icon = { FlatIcon(FlatIconKind.FOLDER, SuishoujiColors.MistBlue, Modifier.size(30.dp)) },
                    onClick = onChooseExportDirectory
                ),
                SettingsActionItem(
                    key = "data-cleanup", title = "数据清理", accent = SuishoujiColors.MistBlue,
                    icon = { FlatIcon(FlatIconKind.CLEANUP, SuishoujiColors.MistBlue, Modifier.size(30.dp)) },
                    onClick = onOpenDataCleanup
                )
            )
        )
    }
}

@Composable
private fun SettingsExportScreen(
    onBack: () -> Unit,
    onImportImage: () -> Unit,
    onImportData: () -> Unit,
    onOpenManualEntry: () -> Unit,
    latestImportReport: ImportReport?,
    onOpenImportReport: () -> Unit,
    onExportCsv: (ExportDateRange) -> Unit,
    onExportXlsx: (ExportDateRange) -> Unit,
    onExportImage: (ExportDateRange) -> Unit,
    operationProgressMessage: String?
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val readingMaxWidth = readingMaxWidthFor(maxWidth)
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            SecondaryPageHeader(title = "导入与导出", onBack = onBack, modifier = Modifier.padding(horizontal = 16.dp))
            Column(
                modifier = Modifier
                    .then(readingMaxWidth?.let { Modifier.widthIn(max = it) } ?: Modifier)
                    .weight(1f).fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = SettingsBottomContentInset)
            ) {
                SectionHeader(title = "导入方式", modifier = Modifier.padding(bottom = 6.dp))
                SettingsActionGroup(
                    items = listOf(
                        Triple(SourceType.IMAGE, "从图片导入", "识别订单与账单截图"),
                        Triple(SourceType.CSV, "从表格导入", "支持 CSV 与 XLSX"),
                        Triple(SourceType.MANUAL, "手动记一笔", null)
                    ).map { (source, title, detail) ->
                        SettingsActionItem(
                            key = "import-${source.name}",
                            title = title,
                            supportingText = detail,
                            valueText = if (operationProgressMessage != null && source != SourceType.MANUAL) "处理中" else null,
                            enabled = recordMethodActionEnabled(source, operationProgressMessage != null),
                            accent = sourceAccent(source),
                            icon = { FlatIcon(iconKindForSource(source), sourceAccent(source), Modifier.size(30.dp)) },
                            onClick = when (source) {
                                SourceType.IMAGE -> onImportImage
                                SourceType.CSV -> onImportData
                                SourceType.MANUAL -> onOpenManualEntry
                                else -> error("Unsupported import method: $source")
                            }
                        )
                    }
                )
                SectionHeader(title = "最近结果", modifier = Modifier.padding(top = 16.dp, bottom = 6.dp))
                SettingsActionGroup(
                    items = listOf(
                        SettingsActionItem(
                            key = "latest-import-report",
                            title = "最近导入报告",
                            supportingText = latestImportReport?.let(::compactImportReportSummary) ?: "暂无导入记录",
                            valueText = if (latestImportReport?.hasImageReviewWork == true) "待处理" else null,
                            enabled = latestImportReport != null,
                            accent = SuishoujiColors.WarmOrange,
                            icon = { FlatIcon(FlatIconKind.TABLE_FILE, SuishoujiColors.WarmOrange, Modifier.size(30.dp)) },
                            onClick = onOpenImportReport
                        )
                    )
                )
                SectionHeader(title = "导出设置", modifier = Modifier.padding(top = 16.dp, bottom = 6.dp))
                ExportActionsPanel(onExportCsv, onExportXlsx, onExportImage, operationProgressMessage)
            }
        }
    }
}

private enum class ExportFormat(val label: String) { CSV("CSV"), XLSX("XLSX"), IMAGE("图片") }

@Composable
internal fun ExportActionsPanel(
    onExportCsv: (ExportDateRange) -> Unit,
    onExportXlsx: (ExportDateRange) -> Unit,
    onExportImage: (ExportDateRange) -> Unit,
    operationProgressMessage: String?
) {
    val skin = LocalAppSkinTokens.current
    val panelColor = if (skin.isDark) skin.surface else Color.White
    val panelContent = accessibleContentColor(panelColor, skin.textPrimary, Color.Black)
    val choiceColor = skin.controlSurface
    val choiceContent = accessibleContentColor(choiceColor, skin.textPrimary, Color.Black)
    val selectedColor = skin.selectionSurface(SuishoujiColors.WarmOrange)
    val selectedContent = accessiblePreferredColor(skin.primaryAccent, skin.textPrimary, selectedColor)
    val actionColor = skin.actionContainer
    val actionContent = accessibleContentColor(actionColor, Color.White, Color.Black)
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    var selectedRange by rememberSaveable(stateSaver = listSaver<ExportDateRange, String>(
        save = { listOf(it.startInclusive?.toString().orEmpty(), it.endExclusive?.toString().orEmpty(), it.label) },
        restore = { ExportDateRange(it[0].toLongOrNull(), it[1].toLongOrNull(), it[2]) }
    )) { mutableStateOf(ExportDateRange.all()) }
    var selectedFormat by rememberSaveable { mutableStateOf(ExportFormat.CSV) }
    val busy = operationProgressMessage != null
    var customRangeVisible by rememberSaveable { mutableStateOf(false) }
    if (customRangeVisible) {
        AppDateRangePickerDialog(
            initialStart = selectedRange.startInclusive?.let { java.time.Instant.ofEpochMilli(it).atZone(zone).toLocalDate() },
            initialEnd = selectedRange.endExclusive?.let { java.time.Instant.ofEpochMilli(it - 1).atZone(zone).toLocalDate() },
            today = today,
            onRangeSelected = { start, end -> selectedRange = ExportDateRange.custom(start, end, zone) },
            onDismissRequest = { customRangeVisible = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(panelColor)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("时间范围：${selectedRange.label}", style = MaterialTheme.typography.bodySmall, color = panelContent)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val ranges = listOf(
                "全部" to ExportDateRange.all(),
                "本月" to ExportDateRange.month(today, zone),
                "今年" to ExportDateRange.year(today, zone),
                "自定义" to null
            )
            ranges.forEach { (label, range) ->
                val selected = if (range != null) selectedRange == range
                    else ranges.none { (_, preset) -> preset == selectedRange }
                FilterChip(
                    selected = selected,
                    onClick = { if (range == null) customRangeVisible = true else selectedRange = range },
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                    shape = com.nanzhufeng.expensecapture.ui.common.AppButtonShape,
                    border = null,
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = choiceColor,
                        labelColor = choiceContent,
                        selectedContainerColor = selectedColor,
                        selectedLabelColor = selectedContent
                    ),
                    label = {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically) {
                            if (selected) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(2.dp))
                            }
                            Text(label, maxLines = 1, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium)
                        }
                    }
                )
            }
        }
        Text("文件格式", style = MaterialTheme.typography.bodySmall, color = panelContent)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ExportFormat.entries.forEach { format ->
                val selected = selectedFormat == format
                FilterChip(
                    selected = selected,
                    onClick = { selectedFormat = format },
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                    shape = com.nanzhufeng.expensecapture.ui.common.AppButtonShape,
                    border = null,
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = choiceColor, labelColor = choiceContent,
                        selectedContainerColor = selectedColor, selectedLabelColor = selectedContent
                    ),
                    label = {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            if (selected) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(2.dp))
                            }
                            Text(format.label, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium)
                        }
                    }
                )
            }
        }
        Button(
            onClick = {
                when (selectedFormat) {
                    ExportFormat.CSV -> onExportCsv(selectedRange)
                    ExportFormat.XLSX -> onExportXlsx(selectedRange)
                    ExportFormat.IMAGE -> onExportImage(selectedRange)
                }
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
            shape = com.nanzhufeng.expensecapture.ui.common.AppButtonShape,
            colors = ButtonDefaults.buttonColors(containerColor = actionColor, contentColor = actionContent)
        ) { Text(if (busy) "正在处理…" else "导出", fontWeight = FontWeight.SemiBold) }
        operationProgressMessage?.let { OperationProgressRow(it) }
    }
}

@Composable
private fun PrivateLedgerSettingsScreen(
    visibility: LedgerVisibility,
    onRequestAccess: () -> Unit,
    onLock: () -> Unit,
    authenticatorConfigured: Boolean,
    onVerifyTotp: (String) -> Boolean,
    onUnlock: () -> Unit,
    onBeginTotp: () -> TotpProvisioning,
    onConfirmTotp: (String) -> Boolean,
    onCancelTotpEnrollment: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppSkinTokens.current
    val fullView = visibility == LedgerVisibility.FULL
    var authenticatorSetupVisible by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp).padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SecondaryPageHeader(title = "显示偏好", onBack = onBack)
        if (fullView) {
            Button(
                onClick = onLock,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = SuishoujiColors.DustyRed)
            ) {
                Text("关闭完整显示")
            }
        }
        if (!fullView) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                SettingsActionGroup(
                    items = listOf(
                        SettingsActionItem(
                            key = "private-ledger-open",
                            title = "打开完整显示",
                            supportingText = null,
                            accent = SuishoujiColors.MistBlue,
                            icon = {
                                FlatIcon(FlatIconKind.VISIBILITY, SuishoujiColors.MistBlue, Modifier.size(30.dp))
                            },
                            onClick = {
                                if (authenticatorConfigured) {
                                    onRequestAccess()
                                } else {
                                    authenticatorSetupVisible = true
                                }
                            }
                        )
                    ),
                    modifier = Modifier.widthIn(max = 460.dp)
                )
            }
        }
    }
    if (authenticatorSetupVisible) {
        GoogleAuthenticatorDialog(
            mode = GoogleAuthenticatorDialogMode.SETUP,
            onVerifyTotp = onVerifyTotp,
            onUnlock = onUnlock,
            onRequestDeviceAccess = onRequestAccess,
            onBeginTotp = onBeginTotp,
            onConfirmTotp = onConfirmTotp,
            onCancelTotpEnrollment = onCancelTotpEnrollment,
            onSwitchToSetup = {},
            onDismiss = { authenticatorSetupVisible = false }
        )
    }
}

private enum class GoogleAuthenticatorDialogMode {
    VERIFY_TO_DISPLAY,
    SETUP
}

@Composable
private fun GoogleAuthenticatorDialog(
    mode: GoogleAuthenticatorDialogMode,
    onVerifyTotp: (String) -> Boolean,
    onUnlock: () -> Unit,
    onRequestDeviceAccess: () -> Unit,
    onBeginTotp: () -> TotpProvisioning,
    onConfirmTotp: (String) -> Boolean,
    onCancelTotpEnrollment: () -> Unit,
    onSwitchToSetup: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalAppSkinTokens.current
    var totpCode by rememberSaveable { mutableStateOf("") }
    var totpError by rememberSaveable { mutableStateOf<String?>(null) }
    if (mode == GoogleAuthenticatorDialogMode.VERIFY_TO_DISPLAY) {
        AppAlertDialog(
            onDismissRequest = onDismiss,
            containerColor = colors.modalSurface,
            title = { Text("Google Authenticator 验证") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        colors = appFormFieldColors(),
                        value = totpCode,
                        onValueChange = { value ->
                            totpCode = value.filter(Char::isDigit).take(6)
                            totpError = null
                        },
                        placeholder = {
                            Text(
                                "输入当前 6 位动态码",
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Center
                            )
                        },
                        textStyle = MaterialTheme.typography.titleLarge.copy(textAlign = TextAlign.Center),
                        isError = totpError != null,
                        supportingText = { totpError?.let { message -> Text(message) } },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onSwitchToSetup) { Text("重新设置") }
                        TextButton(onClick = {
                            onDismiss()
                            onRequestDeviceAccess()
                        }) { Text("使用系统验证") }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (onVerifyTotp(totpCode)) {
                        onUnlock()
                        onDismiss()
                    } else {
                        totpError = "动态码无效或已过期"
                    }
                }) { Text("验证并显示") }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
        )
        return
    }
    var provisioning by remember { mutableStateOf<TotpProvisioning?>(onBeginTotp()) }
    provisioning?.let { enrollment ->
        val clipboard = LocalClipboardManager.current
        val qrCode = remember(enrollment.secret) {
            runCatching {
                val matrix = MultiFormatWriter().encode(enrollment.otpAuthUri(), BarcodeFormat.QR_CODE, 512, 512)
                Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888).apply {
                    for (x in 0 until matrix.width) {
                        for (y in 0 until matrix.height) {
                            setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
                        }
                    }
                }.asImageBitmap()
            }.getOrNull()
        }
        AppAlertDialog(
            onDismissRequest = {
                onCancelTotpEnrollment()
                provisioning = null
                onDismiss()
            },
            containerColor = colors.modalSurface,
            title = { Text("设置 Google Authenticator") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text("扫描二维码", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                    qrCode?.let { bitmap ->
                        Image(
                            bitmap = bitmap,
                            contentDescription = "Google Authenticator 配置二维码",
                            modifier = Modifier.size(208.dp)
                        )
                    }
                    Text(
                        "手动输入密钥",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary,
                        modifier = Modifier.align(Alignment.Start)
                    )
                    OutlinedTextField(
                        colors = appFormFieldColors(),
                        value = enrollment.secret,
                        onValueChange = {},
                        readOnly = true,
                        singleLine = true,
                        label = { Text("密钥") },
                        trailingIcon = {
                            TextButton(onClick = { clipboard.setText(AnnotatedString(enrollment.secret)) }) {
                                Text("复制")
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        colors = appFormFieldColors(),
                        value = totpCode,
                        onValueChange = { value ->
                            totpCode = value.filter(Char::isDigit).take(6)
                            totpError = null
                        },
                        placeholder = {
                            Text(
                                "输入当前 6 位动态码",
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Center
                            )
                        },
                        textStyle = MaterialTheme.typography.titleLarge.copy(textAlign = TextAlign.Center),
                        isError = totpError != null,
                        supportingText = { totpError?.let { message -> Text(message) } },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (onConfirmTotp(totpCode)) {
                        provisioning = null
                        onDismiss()
                    } else {
                        totpError = "动态码无效或已过期"
                    }
                }) { Text("启用") }
            },
            dismissButton = {
                TextButton(onClick = {
                    onCancelTotpEnrollment()
                    provisioning = null
                    onDismiss()
                }) { Text("取消") }
            }
        )
    }
}

@Composable
internal fun OperationProgressRow(message: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SuishoujiColors.WarmOrange.copy(alpha = 0.10f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(16.dp),
            strokeWidth = 2.dp,
            color = SuishoujiColors.WarmOrange
        )
        Text(
            message,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun SettingCard(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
        }
    }
}

internal fun temporaryStorageLabel(summary: TemporaryStorageSummary): String =
    if (summary.itemCount == 0) "0 B" else "${summary.itemCount} 项 · ${temporaryBytes(summary.totalBytes)}"

internal fun temporaryBytes(bytes: Long): String = when {
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> "%.1f KB".format(bytes / 1024.0)
    else -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
}
