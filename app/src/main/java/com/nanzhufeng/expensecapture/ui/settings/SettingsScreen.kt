package com.nanzhufeng.expensecapture.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.activity.compose.BackHandler
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nanzhufeng.expensecapture.data.importexport.ImportReport
import com.nanzhufeng.expensecapture.data.db.ScreenshotEvidenceEntity
import com.nanzhufeng.expensecapture.data.screenshot.AutomaticLedgerRemarkCandidate
import com.nanzhufeng.expensecapture.data.screenshot.AutomaticLedgerRemarkCleanup
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotAnalysisSummaryCodec
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotBackgroundStartupSupport
import com.nanzhufeng.expensecapture.data.importexport.ExportDateRange
import com.nanzhufeng.expensecapture.data.importexport.ImageImportPreviewFormatter
import com.nanzhufeng.expensecapture.data.importexport.ImageImportReviewDraftStore
import com.nanzhufeng.expensecapture.data.importexport.ImageImportReviewSourceFactory
import com.nanzhufeng.expensecapture.data.importexport.UnmatchedRefundReportItem
import com.nanzhufeng.expensecapture.data.notification.NotificationSourcePlatform
import com.nanzhufeng.expensecapture.data.notification.NotificationSourceSetup
import com.nanzhufeng.expensecapture.data.notification.NotificationSourceSetupStatus
import com.nanzhufeng.expensecapture.data.notification.decisionDisplayText
import com.nanzhufeng.expensecapture.data.notification.displayText
import com.nanzhufeng.expensecapture.data.repository.DataClearSelection
import com.nanzhufeng.expensecapture.ui.common.GlassCard
import com.nanzhufeng.expensecapture.ui.common.AppAlertDialog
import com.nanzhufeng.expensecapture.ui.common.GroupedActionCard
import com.nanzhufeng.expensecapture.ui.common.GroupedActionItem
import com.nanzhufeng.expensecapture.ui.common.SectionHeader
import com.nanzhufeng.expensecapture.ui.common.readingMaxWidthFor
import com.nanzhufeng.expensecapture.ui.common.SuishoujiColors
import com.nanzhufeng.expensecapture.ui.common.AppDatePickerHost
import com.nanzhufeng.expensecapture.ui.common.appDatePickerColors
import com.nanzhufeng.expensecapture.ui.common.rememberAppDatePickerState
import com.nanzhufeng.expensecapture.ui.common.showAppDatePicker
import com.nanzhufeng.expensecapture.ui.common.sourceAccent
import com.nanzhufeng.expensecapture.ui.capture.FlatIcon
import com.nanzhufeng.expensecapture.ui.capture.FlatIconKind
import com.nanzhufeng.expensecapture.ui.capture.iconKindForSource
import com.nanzhufeng.expensecapture.ui.presentation.MoneyText
import com.nanzhufeng.expensecapture.ui.theme.AppSkin
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens
import com.nanzhufeng.expensecapture.viewmodel.SourceStatus
import com.nanzhufeng.expensecapture.viewmodel.recordMethodStatuses
import com.nanzhufeng.expensecapture.domain.model.SourceType
import com.nanzhufeng.expensecapture.BuildConfig
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.nanzhufeng.expensecapture.data.maintenance.TemporaryCleanupResult
import com.nanzhufeng.expensecapture.data.maintenance.TemporaryStorageSummary

@Composable
fun SettingsScreen(
    selectedSkin: AppSkin,
    onSkinPreview: (AppSkin) -> Unit,
    onSkinCommitted: (AppSkin) -> Unit,
    notificationEnabled: Boolean,
    notificationSourceSetups: List<NotificationSourceSetup>,
    sourceStatuses: List<SourceStatus>,
    latestImportReport: ImportReport?,
    importProgressMessage: String?,
    screenshotCaptureEnabled: Boolean,
    screenshotAutoDeleteEnabled: Boolean,
    latestScreenshotEvidence: ScreenshotEvidenceEntity?,
    automaticLedgerRemarkCleanup: AutomaticLedgerRemarkCleanup,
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
    onClearData: (DataClearSelection) -> Unit,
    onOpenCategories: () -> Unit,
    onOpenSubscriptions: () -> Unit,
    onOpenOcrDiagnostics: () -> Unit,
    readTemporaryStorage: () -> TemporaryStorageSummary,
    clearTemporaryStorage: () -> TemporaryCleanupResult,
    modifier: Modifier = Modifier
) {
    var page by rememberSaveable { mutableStateOf(SettingsPage.ROOT) }
    val scope = rememberCoroutineScope()
    var automaticRemarkCandidates by remember { mutableStateOf<List<AutomaticLedgerRemarkCandidate>?>(null) }
    var automaticRemarkCleanupMessage by remember { mutableStateOf<String?>(null) }
    var imageImportReviewState by remember {
        mutableStateOf(imageImportReviewDraftStore.load()?.let(ImageImportReviewUiState::fromSession))
    }
    var imageImportReviewActionMessage by remember { mutableStateOf<String?>(null) }
    BackHandler(enabled = page != SettingsPage.ROOT) {
        page = if (page == SettingsPage.IMAGE_IMPORT_REVIEW) SettingsPage.SOURCES else SettingsPage.ROOT
    }

    when (page) {
        SettingsPage.ROOT -> SettingsRootScreen(
            selectedSkin = selectedSkin,
            onSkinPreview = onSkinPreview,
            onSkinCommitted = onSkinCommitted,
            latestImportReport = latestImportReport,
            operationProgressMessage = importProgressMessage,
            onExportCsv = onExportCsv,
            onExportXlsx = onExportXlsx,
            onExportImage = onExportImage,
            onOpenBackupRestore = onOpenBackupRestore,
            onClearData = onClearData,
            onOpenCategories = onOpenCategories,
            subscriptionPlanCount = subscriptionPlanCount,
            nearestSubscriptionDue = nearestSubscriptionDue,
            onOpenSubscriptions = onOpenSubscriptions,
            onOpenOcrDiagnostics = onOpenOcrDiagnostics,
            readTemporaryStorage = readTemporaryStorage,
            clearTemporaryStorage = clearTemporaryStorage,
            onOpenSources = { page = SettingsPage.SOURCES },
            modifier = modifier
        )
        SettingsPage.SOURCES -> SourceSettingsScreen(
            notificationEnabled = notificationEnabled,
            notificationSourceSetups = notificationSourceSetups,
            sourceStatuses = sourceStatuses,
            importProgressMessage = importProgressMessage,
            screenshotCaptureEnabled = screenshotCaptureEnabled,
            screenshotAutoDeleteEnabled = screenshotAutoDeleteEnabled,
            latestScreenshotEvidence = latestScreenshotEvidence,
            latestImportReport = latestImportReport,
            onOpenNotificationSourceSettings = onOpenNotificationSourceSettings,
            onImportData = onImportData,
            onImportImage = onImportImage,
            onEnableScreenshotCapture = onEnableScreenshotCapture,
            onDisableScreenshotCapture = onDisableScreenshotCapture,
            onOpenScreenshotDeletionSettings = onOpenScreenshotDeletionSettings,
            onOpenScreenshotBackgroundSettings = onOpenScreenshotBackgroundSettings,
            onOpenManualEntry = onOpenManualEntry,
            onOpenImageReview = { report ->
                imageImportReviewState = imageImportReviewDraftStore.load()
                    ?.let(ImageImportReviewUiState::fromSession)
                    ?: ImageImportReviewUiState.from(report)
                imageImportReviewDraftStore.save(checkNotNull(imageImportReviewState).toSession())
                page = SettingsPage.IMAGE_IMPORT_REVIEW
            },
            automaticRemarkCandidates = automaticRemarkCandidates,
            automaticRemarkCleanupMessage = automaticRemarkCleanupMessage,
            onPreviewAutomaticRemarkCleanup = {
                scope.launch {
                    automaticRemarkCleanupMessage = null
                    automaticRemarkCandidates = automaticLedgerRemarkCleanup.preview()
                }
            },
            onApplyAutomaticRemarkCleanup = { expenseIds ->
                scope.launch {
                    val changed = automaticLedgerRemarkCleanup.apply(expenseIds)
                    automaticRemarkCleanupMessage = "已自动整理 $changed 条备注；原始截图证据保持不变。"
                    automaticRemarkCandidates = null
                }
            },
            onBack = { page = SettingsPage.ROOT },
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
    }
}

private enum class SettingsPage {
    ROOT,
    SOURCES,
    IMAGE_IMPORT_REVIEW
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

/** 设置首页只保留记录来源入口，截图+OCR 是其中的自动收录主路径。 */
internal data class RecordSourceEntrySpec(
    val title: String,
    val subtitle: String,
    val screenshotMetricLabel: String
)

internal fun recordSourceEntrySpec(): RecordSourceEntrySpec = RecordSourceEntrySpec(
    title = "授权与导入",
    subtitle = "截图+OCR 自动收录（主路径）、图片导入与最近报告。",
    screenshotMetricLabel = "截图主路径"
)

@Composable
private fun SettingsRootScreen(
    selectedSkin: AppSkin,
    onSkinPreview: (AppSkin) -> Unit,
    onSkinCommitted: (AppSkin) -> Unit,
    latestImportReport: ImportReport?,
    operationProgressMessage: String?,
    onExportCsv: (ExportDateRange) -> Unit,
    onExportXlsx: (ExportDateRange) -> Unit,
    onExportImage: (ExportDateRange) -> Unit,
    onOpenBackupRestore: () -> Unit,
    onClearData: (DataClearSelection) -> Unit,
    onOpenCategories: () -> Unit,
    subscriptionPlanCount: Int,
    nearestSubscriptionDue: LocalDate?,
    onOpenSubscriptions: () -> Unit,
    onOpenOcrDiagnostics: () -> Unit,
    readTemporaryStorage: () -> TemporaryStorageSummary,
    clearTemporaryStorage: () -> TemporaryCleanupResult,
    onOpenSources: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppSkinTokens.current
    var showSkinPicker by rememberSaveable { mutableStateOf(false) }
    val settingsListState = rememberLazyListState()
    val settingsScope = rememberCoroutineScope()
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val readingMaxWidth = readingMaxWidthFor(maxWidth)
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                state = settingsListState,
                modifier = Modifier
                    .then(readingMaxWidth?.let { Modifier.widthIn(max = it) } ?: Modifier)
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
                    .padding(top = 40.dp),
                contentPadding = PaddingValues(bottom = 112.dp),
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
                        title = "皮肤",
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
                        title = "权限与采集",
                        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                    )
                }
                item { SourceEntryCard(onOpenSources) }

                item {
                    SectionHeader(
                        title = "账本与分类",
                        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                    )
                }
                item {
                    SettingsLedgerAndCategorySection(
                        planCount = subscriptionPlanCount,
                        nearestDue = nearestSubscriptionDue,
                        onOpenSubscriptions = onOpenSubscriptions,
                        onOpenCategories = onOpenCategories
                    )
                }

                item {
                    SectionHeader(
                        title = "导出与备份",
                        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                    )
                }
                item {
                    SettingsTransferSection(
                        onExportCsv = onExportCsv,
                        onExportXlsx = onExportXlsx,
                        onExportImage = onExportImage,
                        operationProgressMessage = operationProgressMessage,
                        onOpenBackupRestore = onOpenBackupRestore,
                        onExportPanelExpanded = {
                            settingsScope.launch {
                                delay(80)
                                val transferItemIndex = if (operationProgressMessage == null) 8 else 9
                                settingsListState.animateScrollToItem(transferItemIndex, scrollOffset = -12)
                            }
                        }
                    )
                }

                item {
                    SectionHeader(
                        title = "存储与诊断",
                        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                    )
                }
                item { TemporaryStorageCard(readTemporaryStorage, clearTemporaryStorage) }
                if (BuildConfig.DEBUG) {
                    item {
                        SettingCard(
                            title = "图片 OCR 诊断",
                            subtitle = "仅分析选中的图片；不写流水、不改统计、不删除图片。"
                        ) {
                            OutlinedButton(
                                onClick = onOpenOcrDiagnostics,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("打开不写账诊断")
                            }
                        }
                    }
                }

                item {
                    SectionHeader(
                        title = "危险操作",
                        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                    )
                }
                item { DataMaintenanceCard(onClearData) }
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
}

@Composable
private fun ImportReportCard(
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
            if (report.recognizedTextPreview.isNotBlank()) {
                Text(
                    "识别文字：\n${report.recognizedTextPreview}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!report.isCompletedImageReviewReport && report.imageReconciliationSummary.isNotBlank()) {
                Text(
                    report.imageReconciliationSummary,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
            if (report.imageDiagnostics.isNotEmpty()) {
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
            if (report.tableRejectedRows.isNotEmpty()) {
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
            if (report.unmatchedRefunds.isEmpty()) {
                Text("没有未匹配退款。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                return@Column
            }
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
private fun SourceSettingsScreen(
    notificationEnabled: Boolean,
    notificationSourceSetups: List<NotificationSourceSetup>,
    sourceStatuses: List<SourceStatus>,
    importProgressMessage: String?,
    screenshotCaptureEnabled: Boolean,
    screenshotAutoDeleteEnabled: Boolean,
    latestScreenshotEvidence: ScreenshotEvidenceEntity?,
    latestImportReport: ImportReport?,
    onOpenNotificationSourceSettings: (NotificationSourcePlatform) -> Unit,
    onImportData: () -> Unit,
    onImportImage: () -> Unit,
    onEnableScreenshotCapture: () -> Unit,
    onDisableScreenshotCapture: () -> Unit,
    onOpenScreenshotDeletionSettings: () -> Unit,
    onOpenScreenshotBackgroundSettings: () -> Unit,
    onOpenManualEntry: () -> Unit,
    onOpenImageReview: (ImportReport) -> Unit,
    automaticRemarkCandidates: List<AutomaticLedgerRemarkCandidate>?,
    automaticRemarkCleanupMessage: String?,
    onPreviewAutomaticRemarkCleanup: () -> Unit,
    onApplyAutomaticRemarkCleanup: (Set<Long>) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppSkinTokens.current
    val backgroundStartupGuidance = remember {
        ScreenshotBackgroundStartupSupport.guidance(android.os.Build.MANUFACTURER)
    }
    var automaticRemarkConfirmationVisible by rememberSaveable { mutableStateOf(false) }
    var latestAnalysisExpanded by rememberSaveable { mutableStateOf(false) }
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val columns = recordEntryColumnsFor(maxWidth)
        val recordMethods = sourceStatuses.recordMethodStatuses()
        val isImporting = importProgressMessage != null
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, top = 40.dp, end = 16.dp, bottom = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = "‹ 授权与导入",
                    modifier = Modifier.clickable(onClick = onBack),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("截图自动收录", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                text = if (screenshotCaptureEnabled) "运行中" else "已关闭",
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(
                                        (if (screenshotCaptureEnabled) colors.primaryAccent else MaterialTheme.colorScheme.outline)
                                            .copy(alpha = 0.12f)
                                    )
                                    .padding(horizontal = 9.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (screenshotCaptureEnabled) colors.primaryAccent else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text("普通截图静默跳过，交易截图才提示。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            if (screenshotAutoDeleteEnabled) "已开启：成功入账或确认重复后自动删除对应截图。" else "自动删图未授权：成功入账或确认重复后仍会保留截图。",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (screenshotAutoDeleteEnabled) MaterialTheme.colorScheme.onSurfaceVariant else SuishoujiColors.WarmOrange
                        )
                        if (backgroundStartupGuidance.required) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(SuishoujiColors.WarmOrange.copy(alpha = 0.10f))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    backgroundStartupGuidance.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    backgroundStartupGuidance.message,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                TextButton(
                                    onClick = onOpenScreenshotBackgroundSettings,
                                    modifier = Modifier.align(Alignment.End)
                                ) {
                                    Text(backgroundStartupGuidance.actionLabel)
                                }
                            }
                        }
                        latestScreenshotEvidence?.let { evidence ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.surfaceRaised)
                                    .padding(horizontal = 11.dp, vertical = 9.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("最近处理", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(evidence.decisionReason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                ScreenshotAnalysisSummaryCodec.decode(evidence.analysisSummary)?.let { summary ->
                                    TextButton(
                                        onClick = { latestAnalysisExpanded = !latestAnalysisExpanded },
                                        modifier = Modifier.align(Alignment.End)
                                    ) {
                                        Text(if (latestAnalysisExpanded) "收起分析详情" else "查看分析详情")
                                    }
                                    if (latestAnalysisExpanded) {
                                        Text(
                                            text = summary.toDisplayText(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                        val captureActionColor = if (screenshotCaptureEnabled) SuishoujiColors.DustyRed else SuishoujiColors.MossGreen
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = if (screenshotCaptureEnabled) onDisableScreenshotCapture else onEnableScreenshotCapture,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = captureActionColor.copy(alpha = 0.10f),
                                    contentColor = captureActionColor
                                ),
                                border = BorderStroke(1.dp, captureActionColor.copy(alpha = 0.42f))
                            ) {
                                Text(if (screenshotCaptureEnabled) "关闭自动收录" else "开启并授权")
                            }
                            OutlinedButton(
                                onClick = onOpenScreenshotDeletionSettings,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = SuishoujiColors.WarmOrange.copy(alpha = 0.10f),
                                    contentColor = SuishoujiColors.WarmOrange
                                ),
                                border = BorderStroke(1.dp, SuishoujiColors.WarmOrange.copy(alpha = 0.42f))
                            ) {
                                Text(if (screenshotAutoDeleteEnabled) "管理删图授权" else "授权自动删图")
                            }
                        }
                        OutlinedButton(
                            onClick = onPreviewAutomaticRemarkCleanup,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = SuishoujiColors.MistBlue.copy(alpha = 0.10f),
                                contentColor = MaterialTheme.colorScheme.onSurface
                            )
                        ) {
                            Text("整理已有自动录入备注")
                        }
                        automaticRemarkCleanupMessage?.let { message ->
                            Text(
                                message,
                                style = MaterialTheme.typography.labelSmall,
                                color = SuishoujiColors.MossGreen
                            )
                        }
                        automaticRemarkCandidates?.let { candidates ->
                            if (candidates.isEmpty()) {
                                Text(
                                    "没有符合条件的历史自动截图备注。",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(SuishoujiColors.MistBlue.copy(alpha = 0.08f))
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        "将自动整理 ${candidates.size} 条未手改的截图流水",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    candidates.take(6).forEach { candidate ->
                                        val oldNote = candidate.oldNote.ifBlank { "无备注" }
                                        val newNote = candidate.newNote.ifBlank { "清空无效备注" }
                                        Text(
                                            "${candidate.merchant}：$oldNote → $newNote",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (candidates.size > 6) {
                                        Text(
                                            "还有 ${candidates.size - 6} 条未显示",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Button(
                                        onClick = { automaticRemarkConfirmationVisible = true },
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = ButtonDefaults.buttonColors(containerColor = SuishoujiColors.MossGreen)
                                    ) {
                                        Text("确认自动整理 ${candidates.size} 条")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (importProgressMessage != null) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    OperationProgressRow(importProgressMessage)
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = "图片导入",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            recordMethods.firstOrNull { it.source == SourceType.IMAGE }?.let { imageImport ->
                item(span = { GridItemSpan(maxLineSpan) }) {
                    RecordMethodCard(
                        status = imageImport,
                        enabled = recordMethodActionEnabled(imageImport.source, isImporting),
                        onClick = onImportImage
                    )
                }
            }

            if (RecordSourceSection.RECENT_IMPORT_REPORT in recordSourceSections(latestImportReport)) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    ImportReportCard(
                        report = checkNotNull(latestImportReport),
                        onOpenImageReview = onOpenImageReview
                    )
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = "其他记录方式",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            items(
                items = recordMethods.filter { it.source != SourceType.IMAGE },
                key = { it.source.name },
                span = { GridItemSpan(maxLineSpan) }
            ) { status ->
                RecordMethodCard(
                    status = status,
                    enabled = recordMethodActionEnabled(status.source, isImporting),
                    onClick = when (status.source) {
                        SourceType.CSV -> onImportData
                        SourceType.IMAGE -> onImportImage
                        SourceType.MANUAL -> onOpenManualEntry
                        else -> error("Unsupported record method: ${status.source}")
                    }
                )
            }
        }
    }
    if (automaticRemarkConfirmationVisible) {
        val candidates = automaticRemarkCandidates.orEmpty()
        AppAlertDialog(
            onDismissRequest = { automaticRemarkConfirmationVisible = false },
            containerColor = colors.modalSurface,
            title = { Text("确认整理自动备注") },
            text = {
                Text("将仅更新 ${candidates.size} 条未人工修改、且有关联自动截图证据的备注。金额、日期、分类和原始证据均不会改变。")
            },
            confirmButton = {
                Button(
                    onClick = {
                        automaticRemarkConfirmationVisible = false
                        onApplyAutomaticRemarkCleanup(candidates.mapTo(mutableSetOf()) { it.expenseId })
                    }
                ) { Text("确认整理") }
            },
            dismissButton = {
                TextButton(onClick = { automaticRemarkConfirmationVisible = false }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun SettingsLedgerAndCategorySection(
    planCount: Int,
    nearestDue: LocalDate?,
    onOpenSubscriptions: () -> Unit,
    onOpenCategories: () -> Unit
) {
    val subscriptionSummary = if (planCount == 0) "尚未添加" else "$planCount 项计划"
    val subscriptionDescription = when {
        planCount == 0 -> "按月或按年记录定期支出。"
        nearestDue != null -> "最近 ${nearestDue.monthValue}月${nearestDue.dayOfMonth}日扣款"
        else -> "已启用，当前没有近期扣款日期。"
    }
    GroupedActionCard(
        items = listOf(
            GroupedActionItem(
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
            GroupedActionItem(
                key = "categories",
                title = "管理分类",
                supportingText = "新增、改名和删除二级分类。",
                valueText = "打开",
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

internal fun recordEntryColumnsFor(width: Dp): Int = if (width >= 440.dp) 2 else 1

internal val RecordEntryCardMinHeight = 152.dp

internal fun recordMethodActionEnabled(source: SourceType, isImporting: Boolean): Boolean =
    !isImporting || source == SourceType.MANUAL

@Composable
private fun SettingsTransferSection(
    onExportCsv: (ExportDateRange) -> Unit,
    onExportXlsx: (ExportDateRange) -> Unit,
    onExportImage: (ExportDateRange) -> Unit,
    operationProgressMessage: String?,
    onOpenBackupRestore: () -> Unit,
    onExportPanelExpanded: () -> Unit
) {
    var exportPanelVisible by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        GroupedActionCard(
            items = listOf(
                GroupedActionItem(
                    key = "export",
                    title = "记录导出",
                    supportingText = "CSV、XLSX 或图片账单。",
                    valueText = if (exportPanelVisible) "收起" else "展开",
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
                        if (exportPanelVisible) onExportPanelExpanded()
                    }
                ),
                GroupedActionItem(
                    key = "backup",
                    title = "备份与恢复",
                    supportingText = "完整迁移或校验后恢复账本。",
                    valueText = "打开",
                    accent = SuishoujiColors.WarmOrange,
                    icon = {
                        FlatIcon(
                            FlatIconKind.BOOK,
                            SuishoujiColors.WarmOrange,
                            Modifier.size(20.dp)
                        )
                    },
                    onClick = onOpenBackupRestore
                )
            )
        )
        if (exportPanelVisible) {
            ExportActionsPanel(onExportCsv, onExportXlsx, onExportImage, operationProgressMessage)
        }
    }
}

@Composable
private fun ExportActionsPanel(
    onExportCsv: (ExportDateRange) -> Unit,
    onExportXlsx: (ExportDateRange) -> Unit,
    onExportImage: (ExportDateRange) -> Unit,
    operationProgressMessage: String?
) {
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
            .background(SuishoujiColors.MistBlue.copy(alpha = 0.07f))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("导出范围：${selectedRange.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TextButton(onClick = { selectedRange = ExportDateRange.all() }, modifier = Modifier.weight(1f)) { Text("全部") }
            TextButton(onClick = { selectedRange = ExportDateRange.month(today, zone) }, modifier = Modifier.weight(1f)) { Text("本月") }
            TextButton(onClick = { selectedRange = ExportDateRange.year(today, zone) }, modifier = Modifier.weight(1f)) { Text("今年") }
            TextButton(onClick = ::chooseCustomRange, modifier = Modifier.weight(1f)) { Text("自定义") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { onExportCsv(selectedRange) },
                enabled = operationProgressMessage == null,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = SuishoujiColors.MossGreen.copy(alpha = 0.10f),
                    contentColor = SuishoujiColors.MossGreen
                )
            ) { Text("CSV") }
            OutlinedButton(
                onClick = { onExportXlsx(selectedRange) },
                enabled = operationProgressMessage == null,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = SuishoujiColors.MistBlue.copy(alpha = 0.12f),
                    contentColor = SuishoujiColors.MistBlue
                )
            ) { Text("XLSX") }
            OutlinedButton(
                onClick = { onExportImage(selectedRange) },
                enabled = operationProgressMessage == null,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = SuishoujiColors.WarmOrange.copy(alpha = 0.10f),
                    contentColor = SuishoujiColors.WarmOrange
                )
            ) { Text("图片") }
        }
        operationProgressMessage?.let { OperationProgressRow(it) }
    }
}

@Composable
private fun DataMaintenanceCard(onClearData: (DataClearSelection) -> Unit) {
    var clearDialogVisible by rememberSaveable { mutableStateOf(false) }
    SettingCard(
        title = "数据维护",
        subtitle = "按需清除本地账本、学习规则、分类或导入报告。"
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = { clearDialogVisible = true }) {
                Text("清除数据", color = SuishoujiColors.DustyRed)
            }
        }
    }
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
private fun OperationProgressRow(message: String) {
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
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
}

@Composable
private fun SourceEntryCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val entry = recordSourceEntrySpec()
    GlassCard(
        modifier = Modifier
            .then(modifier)
            .fillMaxWidth()
            .heightIn(min = RecordEntryCardMinHeight)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .background(SuishoujiColors.MossGreen.copy(alpha = 0.13f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    FlatIcon(FlatIconKind.TABLE_FILE, SuishoujiColors.MossGreen, Modifier.size(28.dp))
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(entry.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    }
                    Text(entry.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("打开  ›", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                SourceMetricChip(entry.screenshotMetricLabel, "截图识别", SuishoujiColors.MossGreen, Modifier.weight(1f))
                SourceMetricChip("图片导入", "可确认", SuishoujiColors.MistBlue, Modifier.weight(1f))
                SourceMetricChip("导入报告", "可追溯", SuishoujiColors.WarmOrange, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun NotificationSourceSetupCard(
    sourceSetup: NotificationSourceSetup,
    compact: Boolean,
    onOpenSettings: () -> Unit
) {
    val accent = when (sourceSetup.platform) {
        NotificationSourcePlatform.WECHAT_PAY -> SuishoujiColors.MossGreen
        NotificationSourcePlatform.ALIPAY -> SuishoujiColors.MistBlue
        NotificationSourcePlatform.JD_MALL,
        NotificationSourcePlatform.JD_BAITIAO -> SuishoujiColors.WarmOrange
        NotificationSourcePlatform.MEITUAN -> SuishoujiColors.DustyRed
        NotificationSourcePlatform.BANK_OF_CHINA -> SuishoujiColors.SoftPurple
    }
    val latestResult = sourceSetup.latestEvidence?.let { evidence ->
        evidence.decisionDisplayText() + evidence.decisionReason
            .takeIf { it.isNotBlank() }
            ?.let { " · $it" }
            .orEmpty()
    } ?: "等待系统通知到达后验证"
    val contentPadding = if (compact) 11.dp else 13.dp
    val verticalSpacing = if (compact) 7.dp else 9.dp
    val iconSize = if (compact) 36.dp else 42.dp
    val iconGraphicSize = if (compact) 20.dp else 23.dp
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(verticalSpacing)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(iconSize)
                        .background(accent.copy(alpha = 0.12f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    FlatIcon(notificationSourceIcon(sourceSetup.platform), accent, Modifier.size(iconGraphicSize))
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        sourceSetup.platform.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        sourceSetup.status.displayText(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                }
            }
            Text(
                sourceSetup.platform.guidance,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                latestResult,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
                onClick = onOpenSettings,
                enabled = sourceSetup.status != NotificationSourceSetupStatus.UNAVAILABLE,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = accent,
                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            ) {
                Text(
                    if (sourceSetup.status == NotificationSourceSetupStatus.UNAVAILABLE) "未安装"
                    else "打开通知设置"
                )
            }
        }
    }
}

@Composable
private fun RecordMethodCard(
    status: SourceStatus,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val accent = sourceAccent(status.source)
    val latestTime = status.latestTimestamp?.let {
        SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(it))
    } ?: "暂无记录"
    val actionLabel = when (status.source) {
        SourceType.CSV -> "导入表格"
        SourceType.IMAGE -> "导入图片"
        SourceType.MANUAL -> "记一笔"
        else -> error("Unsupported record method: ${status.source}")
    }
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(accent.copy(alpha = 0.12f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                FlatIcon(iconKindForSource(status.source), accent, Modifier.size(22.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    status.label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    "${status.count} 条记录 · $latestTime",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            OutlinedButton(
                onClick = onClick,
                enabled = enabled,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = accent)
            ) {
                Text(actionLabel)
            }
        }
    }
}

private fun notificationSourceIcon(platform: NotificationSourcePlatform): FlatIconKind = when (platform) {
    NotificationSourcePlatform.WECHAT_PAY -> FlatIconKind.WECHAT
    NotificationSourcePlatform.ALIPAY -> FlatIconKind.ALIPAY
    NotificationSourcePlatform.JD_MALL,
    NotificationSourcePlatform.JD_BAITIAO -> FlatIconKind.JD_BAG
    NotificationSourcePlatform.MEITUAN -> FlatIconKind.MEITUAN
    NotificationSourcePlatform.BANK_OF_CHINA -> FlatIconKind.BANK_CARD
}

@Composable
private fun SourceMetricChip(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(accent.copy(alpha = 0.065f), RoundedCornerShape(16.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Bold)
        Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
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

@Composable
private fun TemporaryStorageCard(read: () -> TemporaryStorageSummary, clear: () -> TemporaryCleanupResult) {
    val scope = rememberCoroutineScope()
    var summary by remember { mutableStateOf(read()) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val label = message ?: if (summary.itemCount == 0) "临时文件 0 B · 无待清理项" else "临时文件 ${summary.itemCount} 项 · ${temporaryBytes(summary.totalBytes)}"
    SettingCard("临时文件", label) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { summary = read(); message = null }, enabled = !busy, modifier = Modifier.weight(1f)) { Text("刷新") }
            OutlinedButton(onClick = { scope.launch { busy = true; val result = clear(); summary = read(); message = "已释放 ${temporaryBytes(result.releasedBytes)}，${result.failedItemCount} 项失败"; busy = false } }, enabled = !busy, modifier = Modifier.weight(1f)) { Text(if (busy) "清理中…" else "清理临时文件") }
        }
    }
}

private fun temporaryBytes(bytes: Long): String = when {
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> "%.1f KB".format(bytes / 1024.0)
    else -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
}

@Composable
private fun SourceStatusCard(status: SourceStatus) {
    val timeText = status.latestTimestamp?.let {
        SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(it))
    } ?: "暂无记录"
    val accent = sourceAccent(status.source)
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(accent.copy(alpha = 0.10f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                    FlatIcon(iconKindForSource(status.source), accent, Modifier.size(22.dp))
            }
            Column(modifier = Modifier.weight(2.4f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(status.label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        text = if (status.count > 0) "已记录" else "待接入",
                        color = if (status.count > 0) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                Text(timeText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("${status.count} 条", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
