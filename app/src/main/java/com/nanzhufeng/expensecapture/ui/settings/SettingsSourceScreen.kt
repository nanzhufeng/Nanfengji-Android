package com.nanzhufeng.expensecapture.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nanzhufeng.expensecapture.ui.common.AppAlertDialog
import com.nanzhufeng.expensecapture.ui.theme.AppIcon
import kotlinx.coroutines.launch

import com.nanzhufeng.expensecapture.ui.common.SecondaryPageHeader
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

internal fun compactImportReportSummary(report: ImportReport): String = buildList {
    if (report.imageOutcomes.isNotEmpty()) {
        add("已入账 ${report.imageImportedCount}")
        if (report.imageDuplicateCount > 0) add("重复 ${report.imageDuplicateCount}")
        if (report.imageReviewCount > 0) add("待复核 ${report.imageReviewCount}")
        if (report.imageRetryableFailureCount > 0) add("识别失败 ${report.imageRetryableFailureCount}")
        if (report.imageIgnoredCount > 0) add("已忽略 ${report.imageIgnoredCount}")
    } else {
        add("已导入／更新 ${report.changedCount} 条")
        if (report.tableRejectedCount > 0) add("未导入 ${report.tableRejectedCount} 行")
        if (report.unmatchedRefundCount > 0) add("退款待匹配 ${report.unmatchedRefundCount} 条")
    }
}.joinToString(" · ")

@Composable
internal fun ImportReportScreen(
    report: ImportReport?,
    onOpenImageReview: (ImportReport) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onDismissReport: (suspend () -> Unit)? = null,
    operationProgressMessage: String? = null
) {
    val colors = LocalAppSkinTokens.current
    val scope = rememberCoroutineScope()
    var removing by remember { mutableStateOf(false) }
    val busy = removing || operationProgressMessage != null
    var confirmation by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    fun removeReport() {
        val remove = onDismissReport ?: return
        if (busy) return
        removing = true
        error = null
        scope.launch {
            try { remove() }
            catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (_: Exception) { error = "移除报告失败，请重试" }
            finally { removing = false }
        }
    }
    if (confirmation) AppAlertDialog(
        containerColor = colors.modalSurface,
        onDismissRequest = { confirmation = false },
        title = { Text("移除本次报告？") },
        text = { Text("还有未完成的项目。仅移除报告及未保存复核，已经入账的流水和原图会保留。") },
        confirmButton = { TextButton(onClick = { confirmation = false; removeReport() }) { Text("移除报告") } },
        dismissButton = { TextButton(onClick = { confirmation = false }) { Text("继续处理") } }
    )
    androidx.activity.compose.BackHandler(enabled = removing) {}
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val readingMaxWidth = readingMaxWidthFor(maxWidth)
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            SecondaryPageHeader(title = "最近导入报告", onBack = onBack, backEnabled = !removing,
                modifier = Modifier.padding(horizontal = 16.dp), trailingContent = {
                    if (onDismissReport != null && report != null) IconButton(
                        enabled = !busy,
                        onClick = {
                            if (report.hasImageReviewWork || report.pendingImageEvents.isNotEmpty() || report.unmatchedRefundCount > 0) {
                                confirmation = true
                            } else removeReport()
                        }
                    ) { AppIcon(Icons.Default.Close, contentDescription = "移除本次报告") }
                })
            LazyColumn(
                modifier = Modifier.weight(1f)
                    .then(readingMaxWidth?.let { Modifier.widthIn(max = it) } ?: Modifier)
                    .fillMaxSize().padding(horizontal = 16.dp),
                contentPadding = PaddingValues(bottom = SettingsBottomContentInset),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                error?.let { message -> item { Text(message, color = colors.error) } }
                if (busy) item { Text(operationProgressMessage ?: "正在移除报告…", color = colors.textSecondary) }
                item {
                    if (report == null) Text("暂无导入报告", color = colors.textSecondary)
                    else ImportReportCard(report, onOpenImageReview)
                }
            }
        }
    }
}
