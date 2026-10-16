package com.nanzhufeng.expensecapture.ui.settings

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.nanzhufeng.expensecapture.data.importexport.ImageImportReviewDraftStore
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
import com.nanzhufeng.expensecapture.ui.common.accessibleContentColor
import com.nanzhufeng.expensecapture.ui.common.AppDatePickerHost
import com.nanzhufeng.expensecapture.ui.common.appDatePickerColors
import com.nanzhufeng.expensecapture.ui.common.rememberAppDatePickerState
import com.nanzhufeng.expensecapture.ui.common.showAppDatePicker
import com.nanzhufeng.expensecapture.ui.capture.FlatIcon
import com.nanzhufeng.expensecapture.ui.capture.FlatIconKind
import com.nanzhufeng.expensecapture.ui.presentation.MoneyText
import com.nanzhufeng.expensecapture.ui.navigation.MainBottomNavigationContentInset
import com.nanzhufeng.expensecapture.ui.theme.AppSkin
import com.nanzhufeng.expensecapture.ui.theme.AppFontSize
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens
import com.nanzhufeng.expensecapture.viewmodel.SourceStatus
import com.nanzhufeng.expensecapture.domain.model.SourceType
import com.nanzhufeng.expensecapture.BuildConfig
import java.time.LocalDate
import java.time.ZoneId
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

internal val SettingsBottomContentInset = MainBottomNavigationContentInset + 38.dp

@Composable
fun SettingsScreen(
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
    onApplyImageReview: (ImportReport) -> Unit,
    imageImportReviewDraftStore: ImageImportReviewDraftStore,
    onExportCsv: (ExportDateRange) -> Unit,
    onExportXlsx: (ExportDateRange) -> Unit,
    onExportImage: (ExportDateRange) -> Unit,
    onOpenBackupRestore: () -> Unit,
    exportDirectoryLabel: String,
    onChooseExportDirectory: () -> Unit,
    onClearData: (DataClearSelection) -> Unit,
    onOpenCategories: () -> Unit,
    onOpenSubscriptions: () -> Unit,
    onOpenOcrDiagnostics: () -> Unit,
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
    modifier: Modifier = Modifier
) {
    val cloudSyncState by nanfengCloudSyncCoordinator.state.collectAsState()
    var page by rememberSaveable { mutableStateOf(SettingsPage.ROOT) }
    val scope = rememberCoroutineScope()
    var imageImportReviewState by remember {
        mutableStateOf(imageImportReviewDraftStore.load()?.let(ImageImportReviewUiState::fromSession))
    }
    var imageImportReviewActionMessage by remember { mutableStateOf<String?>(null) }
    BackHandler(enabled = page != SettingsPage.ROOT) {
        page = when (page) {
            SettingsPage.IMAGE_IMPORT_REVIEW,
            SettingsPage.ONE_SHOT_CAPTURE,
            SettingsPage.IMPORT_REPORT -> SettingsPage.SOURCES
            else -> SettingsPage.ROOT
        }
    }

    val openImageReview: (ImportReport) -> Unit = { report ->
        imageImportReviewState = imageImportReviewDraftStore.load()
            ?.let(ImageImportReviewUiState::fromSession)
            ?: ImageImportReviewUiState.from(report)
        imageImportReviewDraftStore.save(checkNotNull(imageImportReviewState).toSession())
        page = SettingsPage.IMAGE_IMPORT_REVIEW
    }

    when (page) {
        SettingsPage.ROOT -> SettingsRootScreen(
            selectedSkin = selectedSkin,
            onSkinPreview = onSkinPreview,
            onSkinCommitted = onSkinCommitted,
            selectedFontSize = selectedFontSize,
            onFontSizeCommitted = onFontSizeCommitted,
            latestImportReport = latestImportReport,
            operationProgressMessage = importProgressMessage,
            onExportCsv = onExportCsv,
            onExportXlsx = onExportXlsx,
            onExportImage = onExportImage,
            onOpenBackupRestore = onOpenBackupRestore,
            exportDirectoryLabel = exportDirectoryLabel,
            onChooseExportDirectory = onChooseExportDirectory,
            cloudSyncState = cloudSyncState,
            onOpenCloudSync = { page = SettingsPage.NANFENG_CLOUD },
            onClearData = onClearData,
            onOpenCategories = onOpenCategories,
            subscriptionPlanCount = subscriptionPlanCount,
            nearestSubscriptionDue = nearestSubscriptionDue,
            onOpenSubscriptions = onOpenSubscriptions,
            onOpenOcrDiagnostics = onOpenOcrDiagnostics,
            onOpenPrivateLedger = { page = SettingsPage.PRIVATE_LEDGER },
            onOpenAiSettings = { page = SettingsPage.NANFENG_AI },
            onOpenAbout = { page = SettingsPage.ABOUT },
            readTemporaryStorage = readTemporaryStorage,
            clearTemporaryStorage = clearTemporaryStorage,
            onOpenSources = { page = SettingsPage.SOURCES },
            modifier = modifier
        )
        SettingsPage.SOURCES -> SourceSettingsScreen(
            sourceStatuses = sourceStatuses,
            importProgressMessage = importProgressMessage,
            latestImportReport = latestImportReport,
            onImportData = onImportData,
            onImportImage = onImportImage,
            onOpenManualEntry = onOpenManualEntry,
            onOpenImportReport = { page = SettingsPage.IMPORT_REPORT },
            onOpenOneShotCapture = { page = SettingsPage.ONE_SHOT_CAPTURE },
            onBack = { page = SettingsPage.ROOT },
            modifier = modifier
        )
        SettingsPage.IMPORT_REPORT -> ImportReportScreen(
            report = latestImportReport,
            onOpenImageReview = openImageReview,
            onBack = { page = SettingsPage.SOURCES },
            modifier = modifier
        )
        SettingsPage.IMAGE_IMPORT_REVIEW -> ImageImportReviewScreen(
            state = checkNotNull(imageImportReviewState),
            onOpenImageEvidence = onOpenImageEvidence,
            onSelectDay = { day ->
                imageImportReviewState = checkNotNull(imageImportReviewState).copy(selectedDay = day)
                imageImportReviewDraftStore.save(checkNotNull(imageImportReviewState).toSession())
            },
            onUpdateState = { updated ->
                imageImportReviewState = updated
                imageImportReviewDraftStore.save(updated.toSession())
            },
            reanalyzeMessage = imageImportReviewActionMessage,
            onReanalyze = {
                scope.launch {
                    imageImportReviewActionMessage = "正在按最新规则分析全部原图..."
                    runCatching {
                        onReanalyzeImageReview(checkNotNull(imageImportReviewState).source.baseReport)
                    }.onSuccess { refreshed ->
                        imageImportReviewState = ImageImportReviewUiState.from(refreshed)
                        imageImportReviewDraftStore.save(checkNotNull(imageImportReviewState).toSession())
                        imageImportReviewActionMessage =
                            "重新分析完成：自动通过 ${refreshed.pendingImageEvents.size} 笔，待确认 ${refreshed.imageReviewCount} 笔。"
                    }.onFailure { error ->
                        imageImportReviewActionMessage =
                            "重新分析失败：${error.message?.takeIf(String::isNotBlank) ?: "无法读取原图证据"}"
                    }
                }
            },
            onReviewReady = { reviewedReport ->
                onApplyImageReview(reviewedReport)
                page = SettingsPage.SOURCES
            },
            onBack = { page = SettingsPage.SOURCES },
            modifier = modifier
        )
        SettingsPage.NANFENG_AI -> NanfengAiSettingsScreen(
            settings = screenshotAiSettings,
            usageController = screenshotAiUsageController,
            onBack = { page = SettingsPage.ROOT },
            modifier = modifier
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
            modifier = modifier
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
            modifier = modifier
        )
        SettingsPage.ONE_SHOT_CAPTURE -> OneShotCaptureSettingsScreen(
            onBack = { page = SettingsPage.SOURCES },
            modifier = modifier
        )
        SettingsPage.ABOUT -> AboutScreen(
            onBack = { page = SettingsPage.ROOT },
            modifier = modifier
        )
    }
}

private enum class SettingsPage {
    ROOT,
    SOURCES,
    IMPORT_REPORT,
    IMAGE_IMPORT_REVIEW,
    NANFENG_AI,
    NANFENG_CLOUD,
    PRIVATE_LEDGER,
    ABOUT,
    ONE_SHOT_CAPTURE
}

internal enum class RecordSourceSection {
    SCREENSHOT_CAPTURE,
    IMAGE_IMPORT,
    RECENT_IMPORT_REPORT,
    NOTIFICATION_ASSISTANCE
}

internal fun recordSourceSections(latestImportReport: ImportReport?): List<RecordSourceSection> = buildList {
    add(RecordSourceSection.SCREENSHOT_CAPTURE)
    add(RecordSourceSection.IMAGE_IMPORT)
    if (latestImportReport != null) add(RecordSourceSection.RECENT_IMPORT_REPORT)
}

/** 设置首页只保留记录来源入口，一键采集入口与既有录入方式分开配置。 */
internal data class RecordSourceEntrySpec(
    val title: String,
    val supportingText: String
)

internal fun recordSourceEntrySpec(): RecordSourceEntrySpec = RecordSourceEntrySpec(
    title = "授权与导入",
    supportingText = "一键采集、图片与表格"
)

@Composable
private fun SettingsRootScreen(
    selectedSkin: AppSkin,
    onSkinPreview: (AppSkin) -> Unit,
    onSkinCommitted: (AppSkin) -> Unit,
    selectedFontSize: AppFontSize,
    onFontSizeCommitted: (AppFontSize) -> Unit,
    latestImportReport: ImportReport?,
    operationProgressMessage: String?,
    onExportCsv: (ExportDateRange) -> Unit,
    onExportXlsx: (ExportDateRange) -> Unit,
    onExportImage: (ExportDateRange) -> Unit,
    onOpenBackupRestore: () -> Unit,
    exportDirectoryLabel: String,
    onChooseExportDirectory: () -> Unit,
    cloudSyncState: CloudSyncState,
    onOpenCloudSync: () -> Unit,
    onClearData: (DataClearSelection) -> Unit,
    onOpenCategories: () -> Unit,
    subscriptionPlanCount: Int,
    nearestSubscriptionDue: LocalDate?,
    onOpenSubscriptions: () -> Unit,
    onOpenOcrDiagnostics: () -> Unit,
    onOpenPrivateLedger: () -> Unit,
    onOpenAiSettings: () -> Unit,
    onOpenAbout: () -> Unit,
    readTemporaryStorage: () -> TemporaryStorageSummary,
    clearTemporaryStorage: () -> TemporaryCleanupResult,
    onOpenSources: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppSkinTokens.current
    var showSkinPicker by rememberSaveable { mutableStateOf(false) }
    var showFontSizePicker by rememberSaveable { mutableStateOf(false) }
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val readingMaxWidth = readingMaxWidthFor(maxWidth)
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier
                    .then(readingMaxWidth?.let { Modifier.widthIn(max = it) } ?: Modifier)
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
                    .padding(top = 40.dp),
                contentPadding = PaddingValues(bottom = SettingsBottomContentInset),
                verticalArrangement = Arrangement.spacedBy(2.5f.dp)
            ) {
                item {
                    Text(
                        "设置",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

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
                    SectionHeader(
                        title = "字体大小",
                        modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)
                    )
                }
                item {
                    SettingsActionGroup(
                        items = listOf(
                            SettingsActionItem(
                                key = "font-size",
                                title = "当前：${selectedFontSize.displayName}",
                                accent = colors.primaryAccent,
                                icon = {
                                    FlatIcon(FlatIconKind.TOOL, colors.primaryAccent, Modifier.size(20.dp))
                                },
                                onClick = { showFontSizePicker = true }
                            )
                        )
                    )
                }

                item {
                    SectionHeader(
                        title = "南枫云",
                        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                    )
                }
                item {
                    SettingsNanfengAccountSection(
                        cloudSyncState = cloudSyncState,
                        onOpenCloudSync = onOpenCloudSync
                    )
                }

                item {
                    SectionHeader(
                        title = "AI 服务",
                        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                    )
                }
                item {
                    SettingsAiServiceSection(onOpenAiSettings = onOpenAiSettings)
                }

                item {
                    SectionHeader(
                        title = "记录",
                        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                    )
                }
                item {
                    SettingsRecordSection(
                        onOpenSources = onOpenSources,
                        planCount = subscriptionPlanCount,
                        nearestDue = nearestSubscriptionDue,
                        onOpenSubscriptions = onOpenSubscriptions,
                        onOpenCategories = onOpenCategories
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
                        onExportCsv = onExportCsv,
                        onExportXlsx = onExportXlsx,
                        onExportImage = onExportImage,
                        operationProgressMessage = operationProgressMessage,
                        onOpenBackupRestore = onOpenBackupRestore,
                        exportDirectoryLabel = exportDirectoryLabel,
                        onChooseExportDirectory = onChooseExportDirectory,
                        readTemporaryStorage = readTemporaryStorage,
                        clearTemporaryStorage = clearTemporaryStorage
                    )
                }

                item {
                    SectionHeader(
                        title = "高级",
                        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                    )
                }
                item {
                    SettingsAdvancedSection(
                        onOpenOcrDiagnostics = onOpenOcrDiagnostics,
                        onOpenPrivateLedger = onOpenPrivateLedger,
                        onClearData = onClearData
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
    if (showFontSizePicker) {
        FontSizePickerDialog(
            selectedFontSize = selectedFontSize,
            onFontSizeSelected = onFontSizeCommitted,
            onDismissRequest = { showFontSizePicker = false }
        )
    }
}

@Composable
private fun FontSizePickerDialog(
    selectedFontSize: AppFontSize,
    onFontSizeSelected: (AppFontSize) -> Unit,
    onDismissRequest: () -> Unit
) {
    val colors = LocalAppSkinTokens.current
    AppAlertDialog(
        onDismissRequest = onDismissRequest,
        containerColor = colors.modalSurface,
        title = { Text("字体大小") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AppFontSize.entries.forEach { option ->
                    val selected = option == selectedFontSize
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) colors.primaryAccent.copy(alpha = 0.10f) else Color.Transparent)
                            .clickable {
                                onFontSizeSelected(option)
                                onDismissRequest()
                            }
                            .padding(horizontal = 4.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = selected, onClick = null)
                        Column(Modifier.padding(start = 6.dp)) {
                            Text(option.displayName, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismissRequest) { Text("完成") }
        }
    )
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
        subtitle = if (report.imageOutcomes.isNotEmpty()) {
            "已入账 ${report.imageImportedCount} · 重复 ${report.imageDuplicateCount} · 待复核 ${report.imageReviewCount} · 识别失败 ${report.imageRetryableFailureCount} · 已忽略 ${report.imageIgnoredCount}"
        } else {
            "解析 ${report.parsedCount} 条，导入/更新 ${report.changedCount} 条，拒绝 ${report.tableRejectedCount} 行，未匹配退款 ${report.unmatchedRefundCount} 条。"
        }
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
    onOpenSources: () -> Unit,
    onOpenSubscriptions: () -> Unit,
    onOpenCategories: () -> Unit
) {
    val sourceEntry = recordSourceEntrySpec()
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
                accent = SuishoujiColors.MossGreen,
                icon = {
                    FlatIcon(
                        FlatIconKind.TABLE_FILE,
                        SuishoujiColors.MossGreen,
                        Modifier.size(20.dp)
                    )
                },
                onClick = onOpenSources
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
                        Modifier.size(20.dp)
                    )
                },
                onClick = onOpenSubscriptions
            ),
            SettingsActionItem(
                key = "categories",
                title = "分类管理",
                accent = SuishoujiColors.MossGreen,
                icon = {
                    FlatIcon(
                        FlatIconKind.BOX,
                        SuishoujiColors.MossGreen,
                        Modifier.size(20.dp)
                    )
                },
                onClick = onOpenCategories
            )
        )
    )
}

internal fun recordMethodActionEnabled(source: SourceType, isImporting: Boolean): Boolean =
    !isImporting || source == SourceType.MANUAL

/** 账户与模型服务紧随皮肤选择，独立于数据与高级工具。 */
@Composable
private fun SettingsNanfengAccountSection(
    cloudSyncState: CloudSyncState,
    onOpenCloudSync: () -> Unit
) {
    SettingsActionGroup(
        items = listOf(
            SettingsActionItem(
                key = "nanfeng-account",
                title = "Google 账号与同步",
                supportingText = cloudSyncStateLabel(cloudSyncState),
                accent = SuishoujiColors.MistBlue,
                icon = {
                    FlatIcon(
                        FlatIconKind.SHIELD,
                        SuishoujiColors.MistBlue,
                        Modifier.size(20.dp)
                    )
                },
                onClick = onOpenCloudSync
            )
        )
    )
}

@Composable
private fun SettingsAiServiceSection(onOpenAiSettings: () -> Unit) {
    SettingsActionGroup(
        items = listOf(
            SettingsActionItem(
                key = "nanfeng-ai",
                title = "AI 模型服务",
                supportingText = "模型设置与调用记录",
                accent = SuishoujiColors.WarmOrange,
                icon = {
                    FlatIcon(
                        FlatIconKind.AI_KNOT,
                        SuishoujiColors.WarmOrange,
                        Modifier.size(20.dp)
                    )
                },
                onClick = onOpenAiSettings
            )
        )
    )
}

@Composable
private fun SettingsAboutSection(onOpenAbout: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val versionName = remember(context) { nanfengjiAboutInfo(context).versionName }
    SettingsActionGroup(
        items = listOf(
            SettingsActionItem(
                key = "about-nanfengji",
                title = "南枫记",
                valueText = "v$versionName",
                accent = SuishoujiColors.MossGreen,
                icon = {
                    FlatIcon(
                        FlatIconKind.BOX,
                        SuishoujiColors.MossGreen,
                        Modifier.size(20.dp)
                    )
                },
                onClick = onOpenAbout
            )
        )
    )
}

@Composable
private fun SettingsDataSection(
    onExportCsv: (ExportDateRange) -> Unit,
    onExportXlsx: (ExportDateRange) -> Unit,
    onExportImage: (ExportDateRange) -> Unit,
    operationProgressMessage: String?,
    onOpenBackupRestore: () -> Unit,
    exportDirectoryLabel: String,
    onChooseExportDirectory: () -> Unit,
    readTemporaryStorage: () -> TemporaryStorageSummary,
    clearTemporaryStorage: () -> TemporaryCleanupResult
) {
    var exportPanelVisible by rememberSaveable { mutableStateOf(false) }
    var temporaryDialogVisible by rememberSaveable { mutableStateOf(false) }
    var temporarySummary by remember { mutableStateOf(readTemporaryStorage()) }
    var temporaryMessage by remember { mutableStateOf<String?>(null) }
    var temporaryBusy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingsActionGroup(
            items = listOf(
                SettingsActionItem(
                    key = "export",
                    title = "导出记录",
                    valueText = if (exportPanelVisible) "收起" else null,
                    accent = SuishoujiColors.MossGreen,
                    icon = {
                        FlatIcon(
                            FlatIconKind.TABLE_FILE,
                            SuishoujiColors.MossGreen,
                            Modifier.size(20.dp)
                        )
                    },
                    onClick = {
                        exportPanelVisible = !exportPanelVisible
                    }
                ),
                SettingsActionItem(
                    key = "backup",
                    title = "备份与恢复",
                    accent = SuishoujiColors.WarmOrange,
                    icon = {
                        FlatIcon(
                            FlatIconKind.BOOK,
                            SuishoujiColors.WarmOrange,
                            Modifier.size(20.dp)
                        )
                    },
                    onClick = onOpenBackupRestore
                ),
                SettingsActionItem(
                    key = "export-directory",
                    title = "导出保存位置",
                    supportingText = exportDirectoryLabel,
                    accent = SuishoujiColors.MistBlue,
                    icon = { FlatIcon(FlatIconKind.BOX, SuishoujiColors.MistBlue, Modifier.size(20.dp)) },
                    onClick = onChooseExportDirectory
                ),
                SettingsActionItem(
                    key = "temporary-storage",
                    title = "临时文件",
                    valueText = temporaryStorageLabel(temporarySummary),
                    accent = SuishoujiColors.MistBlue,
                    icon = {
                        FlatIcon(
                            FlatIconKind.BOX,
                            SuishoujiColors.MistBlue,
                            Modifier.size(20.dp)
                        )
                    },
                    onClick = {
                        temporarySummary = readTemporaryStorage()
                        temporaryMessage = null
                        temporaryDialogVisible = true
                    }
                )
            )
        )
        if (exportPanelVisible) {
            ExportActionsPanel(onExportCsv, onExportXlsx, onExportImage, operationProgressMessage)
        }
    }
    if (temporaryDialogVisible) {
        AppAlertDialog(
            onDismissRequest = { if (!temporaryBusy) temporaryDialogVisible = false },
            containerColor = LocalAppSkinTokens.current.modalSurface,
            title = { Text("临时文件") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        temporaryMessage ?: temporaryStorageLabel(temporarySummary),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "仅清理导入与识别缓存，不影响账本。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            temporaryBusy = true
                            val result = clearTemporaryStorage()
                            temporarySummary = readTemporaryStorage()
                            temporaryMessage = "已释放 ${temporaryBytes(result.releasedBytes)}" +
                                if (result.failedItemCount > 0) " · ${result.failedItemCount} 项失败" else ""
                            temporaryBusy = false
                        }
                    },
                    enabled = !temporaryBusy && temporarySummary.itemCount > 0
                ) {
                    Text(if (temporaryBusy) "清理中…" else "清理")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { temporaryDialogVisible = false },
                    enabled = !temporaryBusy
                ) { Text("关闭") }
            }
        )
    }
}

@Composable
private fun ExportActionsPanel(
    onExportCsv: (ExportDateRange) -> Unit,
    onExportXlsx: (ExportDateRange) -> Unit,
    onExportImage: (ExportDateRange) -> Unit,
    operationProgressMessage: String?
) {
    val skin = LocalAppSkinTokens.current
    val panelColor = Color.White
    val panelContent = accessibleContentColor(panelColor, skin.textPrimary, Color.Black)
    val selectedColor = skin.actionContainer
    val selectedContent = accessibleContentColor(selectedColor, Color.White, Color.Black)
    val datePickerColors = appDatePickerColors()
    val datePickerState = rememberAppDatePickerState()
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    var selectedRange by remember { mutableStateOf(ExportDateRange.all()) }
    AppDatePickerHost(datePickerState, datePickerColors)

    fun chooseCustomRange() {
        datePickerState.showAppDatePicker(today) { startYear, startMonth, startDay ->
            val start = LocalDate.of(startYear, startMonth + 1, startDay)
            datePickerState.showAppDatePicker(start) { endYear, endMonth, endDay ->
                val end = LocalDate.of(endYear, endMonth + 1, endDay)
                if (!end.isBefore(start)) selectedRange = ExportDateRange.custom(start, end, zone)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(panelColor)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("导出范围：${selectedRange.label}", style = MaterialTheme.typography.bodySmall, color = panelContent)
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
                    onClick = { if (range == null) chooseCustomRange() else selectedRange = range },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(if (selected) 1.5.dp else 1.dp,
                        if (selected) selectedColor else skin.outline),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = panelColor,
                        labelColor = panelContent,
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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { onExportCsv(selectedRange) },
                enabled = operationProgressMessage == null,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = SuishoujiColors.MossGreen.copy(alpha = 0.10f),
                    contentColor = LocalAppSkinTokens.current.readableAccent(SuishoujiColors.MossGreen)
                )
            ) { Text("CSV") }
            OutlinedButton(
                onClick = { onExportXlsx(selectedRange) },
                enabled = operationProgressMessage == null,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = SuishoujiColors.MistBlue.copy(alpha = 0.12f),
                    contentColor = LocalAppSkinTokens.current.readableAccent(SuishoujiColors.MistBlue)
                )
            ) { Text("XLSX") }
            OutlinedButton(
                onClick = { onExportImage(selectedRange) },
                enabled = operationProgressMessage == null,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = SuishoujiColors.WarmOrange.copy(alpha = 0.10f),
                    contentColor = LocalAppSkinTokens.current.readableAccent(SuishoujiColors.WarmOrange)
                )
            ) { Text("图片") }
        }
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
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "‹",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.textPrimary,
                modifier = Modifier.clickable(onClick = onBack)
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text("显示偏好", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
            }
        }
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
                                FlatIcon(FlatIconKind.BOX, SuishoujiColors.MistBlue, Modifier.size(20.dp))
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
private fun SettingsAdvancedSection(
    onOpenOcrDiagnostics: () -> Unit,
    onOpenPrivateLedger: () -> Unit,
    onClearData: (DataClearSelection) -> Unit
) {
    var clearDialogVisible by rememberSaveable { mutableStateOf(false) }
    val items = buildList {
        if (BuildConfig.DEBUG) {
            add(
                SettingsActionItem(
                    key = "ocr-diagnostics",
                    title = "图片 OCR 诊断",
                    supportingText = "不写入账本",
                    accent = SuishoujiColors.MistBlue,
                    icon = {
                        FlatIcon(
                            FlatIconKind.TABLE_FILE,
                            SuishoujiColors.MistBlue,
                            Modifier.size(20.dp)
                        )
                    },
                    onClick = onOpenOcrDiagnostics
                )
            )
        }
        add(
            SettingsActionItem(
                key = "private-ledger",
                title = "显示偏好",
                supportingText = null,
                accent = SuishoujiColors.MistBlue,
                icon = {
                    FlatIcon(
                        FlatIconKind.BOX,
                        SuishoujiColors.MistBlue,
                        Modifier.size(20.dp)
                    )
                },
                onClick = onOpenPrivateLedger
            )
        )
        add(
            SettingsActionItem(
                key = "clear-data",
                title = "清除数据",
                accent = SuishoujiColors.DustyRed,
                icon = {
                    FlatIcon(
                        FlatIconKind.BOX,
                        SuishoujiColors.DustyRed,
                        Modifier.size(20.dp)
                    )
                },
                onClick = { clearDialogVisible = true }
            )
        )
    }
    SettingsActionGroup(items = items)
    if (clearDialogVisible) {
        DataClearDialog(
            onDismiss = { clearDialogVisible = false },
            onConfirm = {
                onClearData(it)
                clearDialogVisible = false
            }
        )
    }
}

@Composable
private fun DataClearDialog(onDismiss: () -> Unit, onConfirm: (DataClearSelection) -> Unit) {
    val colors = LocalAppSkinTokens.current
    var selection by remember { mutableStateOf(DataClearSelection()) }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.modalSurface,
        title = { Text("清除本地数据") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("仅清除你勾选的内容；通知读取授权会保留。", style = MaterialTheme.typography.bodySmall)
                ClearScopeRow("账本和退款关系", selection.ledger) { selection = selection.copy(ledger = it) }
                ClearScopeRow("个人学习规则", selection.learning) { selection = selection.copy(learning = it) }
                ClearScopeRow("自定义分类", selection.customCategories) { selection = selection.copy(customCategories = it) }
                ClearScopeRow("本次导入报告", selection.importReport) { selection = selection.copy(importReport = it) }
                ClearScopeRow("订阅计划和执行记录", selection.subscriptions) { selection = selection.copy(subscriptions = it) }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(selection) }, enabled = selection.hasSelection) {
                Text("确认清除", color = SuishoujiColors.DustyRed)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun ClearScopeRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { onCheckedChange(!checked) }) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Text(label, style = MaterialTheme.typography.bodyMedium)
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

private fun temporaryBytes(bytes: Long): String = when {
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> "%.1f KB".format(bytes / 1024.0)
    else -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
}
