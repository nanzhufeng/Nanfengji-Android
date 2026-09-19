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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.nanzhufeng.expensecapture.ExpenseCaptureApplication
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nanzhufeng.expensecapture.data.importexport.ImportReport
import com.nanzhufeng.expensecapture.domain.model.SourceType
import com.nanzhufeng.expensecapture.ui.capture.FlatIcon
import com.nanzhufeng.expensecapture.ui.capture.FlatIconKind
import com.nanzhufeng.expensecapture.ui.capture.iconKindForSource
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
    latestImportReport: ImportReport?,
    onImportData: () -> Unit,
    onImportImage: () -> Unit,
    onOpenManualEntry: () -> Unit,
    onOpenImportReport: () -> Unit,
    onOpenOneShotCapture: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppSkinTokens.current
    val context = LocalContext.current
    val probe = remember(context) { (context.applicationContext as ExpenseCaptureApplication).shortcutProbe }
    val captureState by probe.state.collectAsState()
    val captureBindings by rememberCaptureShortcutBindings()
    val recordMethods = sourceStatuses.recordMethodStatuses()
    val isImporting = importProgressMessage != null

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
                        title = "一键采集",
                        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                    )
                }
                item {
                    SettingsActionGroup(
                        items = buildList {
                            add(
                                SettingsActionItem(
                                    key = "one-shot-capture",
                                    title = "一键采集",
                                    supportingText = "双指上划 · 上下音量键",
                                    valueText = captureConfigurationLabel(captureState, captureBindings),
                                    accent = SuishoujiColors.MossGreen,
                                    icon = { FlatIcon(FlatIconKind.SHIELD, SuishoujiColors.MossGreen, Modifier.size(20.dp)) },
                                    onClick = onOpenOneShotCapture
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

                if (latestImportReport != null) {
                    item {
                        SectionHeader(
                            title = "最近结果",
                            modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                        )
                    }
                    item {
                        SettingsActionGroup(
                            items = buildList {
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
