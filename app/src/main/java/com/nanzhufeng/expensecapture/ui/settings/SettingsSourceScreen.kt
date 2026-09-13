package com.nanzhufeng.expensecapture.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nanzhufeng.expensecapture.data.db.ScreenshotEvidenceEntity
import com.nanzhufeng.expensecapture.data.importexport.ImportReport
import com.nanzhufeng.expensecapture.data.screenshot.AutomaticLedgerRemarkCandidate
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotAnalysisSummaryCodec
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotBackgroundStartupSupport
import com.nanzhufeng.expensecapture.domain.model.SourceType
import com.nanzhufeng.expensecapture.ui.capture.FlatIcon
import com.nanzhufeng.expensecapture.ui.capture.FlatIconKind
import com.nanzhufeng.expensecapture.ui.capture.iconKindForSource
import com.nanzhufeng.expensecapture.ui.common.AppAlertDialog
import com.nanzhufeng.expensecapture.ui.common.SectionHeader
import com.nanzhufeng.expensecapture.ui.common.SuishoujiColors
import com.nanzhufeng.expensecapture.ui.common.readingMaxWidthFor
import com.nanzhufeng.expensecapture.ui.common.sourceAccent
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens
import com.nanzhufeng.expensecapture.viewmodel.SourceStatus
import com.nanzhufeng.expensecapture.viewmodel.recordMethodStatuses

@Composable
internal fun SourceSettingsScreen(
    sourceStatuses: List<SourceStatus>,
    importProgressMessage: String?,
    screenshotCaptureEnabled: Boolean,
    screenshotAutoDeleteEnabled: Boolean,
    screenshotAutoDeletePermissionGranted: Boolean,
    latestScreenshotEvidence: ScreenshotEvidenceEntity?,
    latestImportReport: ImportReport?,
    onImportData: () -> Unit,
    onImportImage: () -> Unit,
    onEnableScreenshotCapture: () -> Unit,
    onDisableScreenshotCapture: () -> Unit,
    onOpenScreenshotDeletionSettings: () -> Unit,
    onOpenScreenshotBackgroundSettings: () -> Unit,
    onOpenManualEntry: () -> Unit,
    onOpenImportReport: () -> Unit,
    automaticRemarkCandidates: List<AutomaticLedgerRemarkCandidate>?,
    automaticRemarkCleanupMessage: String?,
    onPreviewAutomaticRemarkCleanup: () -> Unit,
    onApplyAutomaticRemarkCleanup: (Set<Long>) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val sourceAppAccess = remember(context) { com.nanzhufeng.expensecapture.data.screenshot.ScreenshotSourceAppAccess(context) }
    var sourceAppAccessGranted by remember { mutableStateOf(sourceAppAccess.isGranted()) }
    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner, sourceAppAccess) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) sourceAppAccessGranted = sourceAppAccess.isGranted()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val colors = LocalAppSkinTokens.current
    val backgroundStartupGuidance = remember {
        ScreenshotBackgroundStartupSupport.guidance(android.os.Build.MANUFACTURER)
    }
    val recordMethods = sourceStatuses.recordMethodStatuses()
    val isImporting = importProgressMessage != null
    var latestScreenshotDialogVisible by rememberSaveable { mutableStateOf(false) }
    var automaticRemarkDialogVisible by rememberSaveable { mutableStateOf(false) }
    var automaticRemarkConfirmationVisible by rememberSaveable { mutableStateOf(false) }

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
                        text = "‹ 授权与导入",
                        modifier = Modifier.clickable(onClick = onBack),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                }

                if (importProgressMessage != null) {
                    item { OperationProgressRow(importProgressMessage) }
                }

                item {
                    SectionHeader(
                        title = "自动收录",
                        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                    )
                }
                item {
                    SettingsActionGroup(
                        items = buildList {
                            add(
                                SettingsActionItem(
                                    key = "screenshot-capture",
                                    title = "截图自动收录",
                                    supportingText = if (sourceAppAccessGranted) "仅指定 13 个应用的账单、订单或支付页面"
                                        else "需允许使用情况访问，仅用于判断截图来自哪个应用",
                                    valueText = if (!sourceAppAccessGranted) "待授权" else if (screenshotCaptureEnabled) "运行中" else "已关闭",
                                    showsDisclosure = false,
                                    accent = SuishoujiColors.MossGreen,
                                    icon = {
                                        FlatIcon(FlatIconKind.AI_KNOT, SuishoujiColors.MossGreen, Modifier.size(20.dp))
                                    },
                                    onClick = if (!sourceAppAccessGranted) {
                                        { sourceAppAccess.openSettings() }
                                    } else if (screenshotCaptureEnabled) {
                                        onDisableScreenshotCapture
                                    } else {
                                        onEnableScreenshotCapture
                                    }
                                )
                            )
                            add(
                                SettingsActionItem(
                                    key = "screenshot-deletion",
                                    title = "自动删图",
                                    supportingText = when {
                                        !screenshotAutoDeleteEnabled -> "仅保留原截图，不会自动删除"
                                        !screenshotAutoDeletePermissionGranted -> "仅删成功入账或确认重复；仍需系统授权"
                                        else -> "成功入账或确认重复后自动删除原截图"
                                    },
                                    valueText = when {
                                        !screenshotAutoDeleteEnabled -> "已关闭"
                                        !screenshotAutoDeletePermissionGranted -> "待授权"
                                        else -> "已开启"
                                    },
                                    accent = SuishoujiColors.WarmOrange,
                                    icon = {
                                        FlatIcon(FlatIconKind.BOX, SuishoujiColors.WarmOrange, Modifier.size(20.dp))
                                    },
                                    onClick = onOpenScreenshotDeletionSettings
                                )
                            )
                            if (backgroundStartupGuidance.required) {
                                add(
                                    SettingsActionItem(
                                        key = "background-startup",
                                        title = "后台运行",
                                        supportingText = backgroundStartupGuidance.title,
                                        valueText = "检查",
                                        accent = SuishoujiColors.SoftPurple,
                                        icon = {
                                            FlatIcon(FlatIconKind.SHIELD, SuishoujiColors.SoftPurple, Modifier.size(20.dp))
                                        },
                                        onClick = onOpenScreenshotBackgroundSettings
                                    )
                                )
                            }
                            add(
                                SettingsActionItem(
                                    key = "automatic-remark-cleanup",
                                    title = "整理自动备注",
                                    supportingText = "仅处理未人工修改的截图流水",
                                    accent = SuishoujiColors.MistBlue,
                                    icon = {
                                        FlatIcon(FlatIconKind.TOOL, SuishoujiColors.MistBlue, Modifier.size(20.dp))
                                    },
                                    onClick = {
                                        automaticRemarkDialogVisible = true
                                        onPreviewAutomaticRemarkCleanup()
                                    }
                                )
                            )
                        }
                    )
                }

                item {
                    SectionHeader(
                        title = "导入方式",
                        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                    )
                }
                item {
                    SettingsActionGroup(
                        items = listOf(SourceType.IMAGE, SourceType.CSV, SourceType.MANUAL).mapNotNull { source ->
                            recordMethods.firstOrNull { it.source == source }?.let {
                                SettingsActionItem(
                                    key = "record-${source.name}",
                                    title = recordMethodTitle(source),
                                    supportingText = recordMethodSupportingText(source),
                                    valueText = if (isImporting && source != SourceType.MANUAL) "处理中" else null,
                                    enabled = recordMethodActionEnabled(source, isImporting),
                                    accent = sourceAccent(source),
                                    icon = {
                                        FlatIcon(iconKindForSource(source), sourceAccent(source), Modifier.size(20.dp))
                                    },
                                    onClick = when (source) {
                                        SourceType.IMAGE -> onImportImage
                                        SourceType.CSV -> onImportData
                                        SourceType.MANUAL -> onOpenManualEntry
                                        else -> error("Unsupported record method: $source")
                                    }
                                )
                            }
                        }
                    )
                }

                if (latestScreenshotEvidence != null || latestImportReport != null) {
                    item {
                        SectionHeader(
                            title = "最近结果",
                            modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                        )
                    }
                    item {
                        SettingsActionGroup(
                            items = buildList {
                                latestScreenshotEvidence?.let { evidence ->
                                    add(
                                        SettingsActionItem(
                                            key = "latest-screenshot",
                                            title = "最近截图处理",
                                            supportingText = evidence.decisionReason,
                                            accent = SuishoujiColors.MossGreen,
                                            icon = {
                                                FlatIcon(FlatIconKind.STATS_TODAY, SuishoujiColors.MossGreen, Modifier.size(20.dp))
                                            },
                                            onClick = { latestScreenshotDialogVisible = true }
                                        )
                                    )
                                }
                                latestImportReport?.let { report ->
                                    add(
                                        SettingsActionItem(
                                            key = "latest-import-report",
                                            title = "最近导入报告",
                                            supportingText = compactImportReportSummary(report),
                                            valueText = if (report.hasImageReviewWork) "待处理" else null,
                                            accent = SuishoujiColors.WarmOrange,
                                            icon = {
                                                FlatIcon(FlatIconKind.TABLE_FILE, SuishoujiColors.WarmOrange, Modifier.size(20.dp))
                                            },
                                            onClick = onOpenImportReport
                                        )
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (latestScreenshotDialogVisible) {
        val evidence = latestScreenshotEvidence
        AppAlertDialog(
            onDismissRequest = { latestScreenshotDialogVisible = false },
            containerColor = colors.modalSurface,
            title = { Text("最近截图处理") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(evidence?.decisionReason.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                    evidence?.analysisSummary
                        ?.let(ScreenshotAnalysisSummaryCodec::decode)
                        ?.let { summary ->
                            Text(
                                summary.toDisplayText(),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                }
            },
            confirmButton = {
                TextButton(onClick = { latestScreenshotDialogVisible = false }) { Text("关闭") }
            }
        )
    }

    if (automaticRemarkDialogVisible) {
        val candidates = automaticRemarkCandidates
        AppAlertDialog(
            onDismissRequest = { automaticRemarkDialogVisible = false },
            containerColor = colors.modalSurface,
            title = { Text("整理自动备注") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    when {
                        candidates == null -> Text("正在检查可整理的截图流水…")
                        candidates.isEmpty() -> Text(
                            automaticRemarkCleanupMessage ?: "没有符合条件的自动备注。"
                        )
                        else -> {
                            Text("发现 ${candidates.size} 条未人工修改的自动备注。")
                            candidates.take(5).forEach { candidate ->
                                Text(
                                    "${candidate.merchant}：${candidate.newNote.ifBlank { "清空无效备注" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                            if (candidates.size > 5) {
                                Text("另有 ${candidates.size - 5} 条", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (!candidates.isNullOrEmpty()) {
                    TextButton(
                        onClick = {
                            automaticRemarkDialogVisible = false
                            automaticRemarkConfirmationVisible = true
                        }
                    ) { Text("整理 ${candidates.size} 条") }
                }
            },
            dismissButton = {
                TextButton(onClick = { automaticRemarkDialogVisible = false }) { Text("关闭") }
            }
        )
    }

    if (automaticRemarkConfirmationVisible) {
        val candidates = automaticRemarkCandidates.orEmpty()
        AppAlertDialog(
            onDismissRequest = { automaticRemarkConfirmationVisible = false },
            containerColor = colors.modalSurface,
            title = { Text("确认整理自动备注") },
            text = {
                Text("仅更新 ${candidates.size} 条未人工修改且有关联截图证据的备注；金额、日期、分类和证据不变。")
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

private fun recordMethodTitle(source: SourceType): String = when (source) {
    SourceType.IMAGE -> "从图片导入"
    SourceType.CSV -> "从表格导入"
    SourceType.MANUAL -> "手动记一笔"
    else -> error("Unsupported record method: $source")
}

private fun recordMethodSupportingText(source: SourceType): String? = when (source) {
    SourceType.IMAGE -> "识别订单与账单截图"
    SourceType.CSV -> "支持 CSV 与 XLSX"
    SourceType.MANUAL -> null
    else -> error("Unsupported record method: $source")
}

internal fun compactImportReportSummary(report: ImportReport): String =
    if (report.imageOutcomes.isNotEmpty()) {
        "已入账 ${report.imageImportedCount} · 重复 ${report.imageDuplicateCount} · 待复核 ${report.imageReviewCount}"
    } else {
        "解析 ${report.parsedCount} · 导入 ${report.changedCount} · 拒绝 ${report.tableRejectedCount}"
    }

@Composable
internal fun ImportReportScreen(
    report: ImportReport?,
    onOpenImageReview: (ImportReport) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppSkinTokens.current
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
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Text(
                        text = "‹ 最近导入报告",
                        modifier = Modifier.clickable(onClick = onBack),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                }
                item {
                    if (report == null) {
                        Text("暂无导入报告", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                    } else {
                        ImportReportCard(report, onOpenImageReview)
                    }
                }
            }
        }
    }
}
