package com.nanzhufeng.expensecapture.debug

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.nanzhufeng.expensecapture.ExpenseCaptureApplication
import com.nanzhufeng.expensecapture.data.diagnostic.OcrDiagnosticMode
import com.nanzhufeng.expensecapture.data.diagnostic.OcrDiagnosticTrace
import com.nanzhufeng.expensecapture.data.diagnostic.OcrDiagnosticBatchTrace
import com.nanzhufeng.expensecapture.data.diagnostic.OcrDiagnosticTraceFactory
import com.nanzhufeng.expensecapture.data.importexport.ImportReport
import com.nanzhufeng.expensecapture.debug.diagnostic.OcrDiagnosticRunner
import com.nanzhufeng.expensecapture.debug.diagnostic.OcrDiagnosticStore
import com.nanzhufeng.expensecapture.ui.common.AppSurfaceBackground
import com.nanzhufeng.expensecapture.ui.common.GlassCard
import com.nanzhufeng.expensecapture.ui.common.SuishoujiColors
import com.nanzhufeng.expensecapture.ui.theme.ExpenseCaptureTheme
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Debug-only, file-picker based OCR replay. It never confirms an import or writes ledger rows. */
class OcrDiagnosticActivity : ComponentActivity() {
    private val app: ExpenseCaptureApplication get() = application as ExpenseCaptureApplication
    private lateinit var runner: OcrDiagnosticRunner
    private lateinit var store: OcrDiagnosticStore
    private var screenState by mutableStateOf(OcrDiagnosticUiState.Idle as OcrDiagnosticUiState)
    private var mode by mutableStateOf(OcrDiagnosticMode.IMAGE_IMPORT)
    private var beforeSnapshot by mutableStateOf<OcrDiagnosticSafetySnapshot?>(null)
    private var afterSnapshot by mutableStateOf<OcrDiagnosticSafetySnapshot?>(null)
    private var batchImportReport by mutableStateOf<ImportReport?>(null)
    private var batchTrace by mutableStateOf<OcrDiagnosticBatchTrace?>(null)

    private val imagePicker = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) replay(uris)
    }
    private val jsonExporter = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) exportLatestTrace(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runner = OcrDiagnosticRunner(this)
        store = OcrDiagnosticStore(filesDir.resolve("ocr-diagnostics"))
        setContent {
            ExpenseCaptureTheme {
                DiagnosticScreen(
                    state = screenState,
                    mode = mode,
                    beforeSnapshot = beforeSnapshot,
                    afterSnapshot = afterSnapshot,
                    batchImportReport = batchImportReport,
                    onModeChange = { mode = it },
                    onChooseImages = { imagePicker.launch(arrayOf("image/*")) },
                    onExport = { jsonExporter.launch("ocr-diagnostic-${batchTrace?.runId ?: screenState.traces.lastOrNull()?.runId ?: "trace"}.json") },
                    onBack = ::finish
                )
            }
        }
    }

    private fun replay(uris: List<Uri>) {
        lifecycleScope.launch {
            screenState = OcrDiagnosticUiState.Idle.start(uris.size)
            beforeSnapshot = withContext(Dispatchers.IO) { OcrDiagnosticSafetySnapshot.read(app.database) }
            afterSnapshot = null
            batchImportReport = null
            batchTrace = null
            try {
                uris.forEach { uri ->
                    val trace = withContext(Dispatchers.IO) {
                        runner.run(uri, displayName(uri), mode).also(store::save)
                    }
                    screenState = screenState.append(trace)
                }
                if (mode == OcrDiagnosticMode.IMAGE_IMPORT) {
                    batchImportReport = ImportReport.combineImageReports(
                        screenState.traces.mapNotNull(OcrDiagnosticTrace::imageImportReport)
                    )
                }
                batchTrace = OcrDiagnosticBatchTrace(
                    runId = UUID.randomUUID().toString(),
                    mode = mode,
                    startedAtMillis = screenState.traces.firstOrNull()?.startedAtMillis ?: 0L,
                    completedAtMillis = screenState.traces.lastOrNull()?.completedAtMillis ?: 0L,
                    traces = screenState.traces,
                    imageImportSummary = batchImportReport?.let(OcrDiagnosticTraceFactory::imageImportSummary)
                ).also(store::save)
                afterSnapshot = withContext(Dispatchers.IO) { OcrDiagnosticSafetySnapshot.read(app.database) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                val sourceName = withContext(Dispatchers.IO) {
                    displayName(uris.getOrNull(screenState.current) ?: uris.first())
                }
                screenState = screenState.fail(
                    sourceName = sourceName,
                    reason = error.javaClass.simpleName
                )
                afterSnapshot = withContext(Dispatchers.IO) { OcrDiagnosticSafetySnapshot.read(app.database) }
            }
        }
    }

    private fun exportLatestTrace(uri: Uri) {
        val trace = screenState.traces.lastOrNull() ?: return
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    contentResolver.openOutputStream(uri)?.use { output ->
                        batchTrace?.let { batch -> store.export(batch, output) } ?: store.export(trace, output)
                    }
                        ?: error("Cannot open output document")
                }
                Toast.makeText(this@OcrDiagnosticActivity, "已导出当前诊断 JSON", Toast.LENGTH_SHORT).show()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                Toast.makeText(this@OcrDiagnosticActivity, "导出失败：${error.javaClass.simpleName}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun displayName(uri: Uri): String = contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor ->
            val column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (column >= 0 && cursor.moveToFirst()) cursor.getString(column) else null
        }
        ?: uri.lastPathSegment.orEmpty().ifBlank { "未命名图片" }
}

@Composable
private fun DiagnosticScreen(
    state: OcrDiagnosticUiState,
    mode: OcrDiagnosticMode,
    beforeSnapshot: OcrDiagnosticSafetySnapshot?,
    afterSnapshot: OcrDiagnosticSafetySnapshot?,
    batchImportReport: ImportReport?,
    onModeChange: (OcrDiagnosticMode) -> Unit,
    onChooseImages: () -> Unit,
    onExport: () -> Unit,
    onBack: () -> Unit
) {
    val running = state is OcrDiagnosticUiState.Running
    val safe = beforeSnapshot != null && afterSnapshot != null && beforeSnapshot.diff(afterSnapshot).isEmpty()
    AppSurfaceBackground {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).statusBarsPadding().padding(top = 18.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = onBack) { Text("返回") }
                Column(modifier = Modifier.weight(1f)) {
                    Text("图片 OCR 诊断（不写账）", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Text("仅运行识别与裁决；不写流水、不改统计、不删除图片", style = MaterialTheme.typography.bodySmall, color = SuishoujiColors.DustyRed)
                }
            }
            DiagnosticCard {
                Text("诊断模式", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ModeButton("图片导入分析", mode == OcrDiagnosticMode.IMAGE_IMPORT, !running, Modifier.weight(1f)) { onModeChange(OcrDiagnosticMode.IMAGE_IMPORT) }
                    ModeButton("单笔截图分析", mode == OcrDiagnosticMode.TRANSACTION_SCREENSHOT, !running, Modifier.weight(1f)) { onModeChange(OcrDiagnosticMode.TRANSACTION_SCREENSHOT) }
                }
                Button(onClick = onChooseImages, enabled = !running, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = SuishoujiColors.MossGreen)) {
                    Text(if (running) "正在串行分析…" else "选择图片开始诊断")
                }
                OutlinedButton(onClick = onExport, enabled = state.traces.isNotEmpty(), modifier = Modifier.fillMaxWidth()) { Text("导出当前诊断 JSON") }
            }
            DiagnosticCard {
                Text("处理进度", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("${state.current} / ${state.total} 张", style = MaterialTheme.typography.bodyMedium)
                if (running) CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = SuishoujiColors.WarmOrange)
                if (state is OcrDiagnosticUiState.Failed) Text("${state.sourceName}：${state.reason}", color = SuishoujiColors.DustyRed, style = MaterialTheme.typography.bodySmall)
            }
            SafetySnapshotCard(beforeSnapshot, afterSnapshot, safe)
            batchImportReport?.let { report -> ImageImportBatchReportCard(report) }
            state.traces.forEach { TraceCard(it) }
        }
    }
}

@Composable
private fun ImageImportBatchReportCard(report: ImportReport) {
    DiagnosticCard {
        Text("图片导入完整分析（不写账）", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text("待确认 ${report.pendingImageEvents.size} 条 · 失败 ${report.failedCount} 张 · 已解析 ${report.parsedCount} 条", style = MaterialTheme.typography.bodySmall)
        if (report.imageReconciliationSummary.isNotBlank()) Text(report.imageReconciliationSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (report.imageReconciliationBlockingReason.isNotBlank()) Text(report.imageReconciliationBlockingReason, style = MaterialTheme.typography.bodySmall, color = SuishoujiColors.DustyRed)
    }
}

@Composable
private fun ModeButton(label: String, selected: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        colors = ButtonDefaults.outlinedButtonColors(containerColor = if (selected) SuishoujiColors.WarmOrange.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface)
    ) { Text(label) }
}

@Composable
private fun SafetySnapshotCard(before: OcrDiagnosticSafetySnapshot?, after: OcrDiagnosticSafetySnapshot?, safe: Boolean) {
    DiagnosticCard {
        Text("数据安全快照", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        if (before == null) Text("选择图片后读取诊断前快照", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        else {
            SnapshotLine("流水条数", before.expenseCount, after?.expenseCount)
            SnapshotLine("计入支出（分）", before.includedSpendingCents, after?.includedSpendingCents)
            SnapshotLine("截图证据条数", before.screenshotEvidenceCount, after?.screenshotEvidenceCount)
            SnapshotLine("最新截图证据 ID", before.latestScreenshotEvidenceId, after?.latestScreenshotEvidenceId)
            if (after != null) Text(if (safe) "无写账验证通过" else "检测到数据变化，诊断结果无效", color = if (safe) SuishoujiColors.MossGreen else SuishoujiColors.DustyRed, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SnapshotLine(label: String, before: Any?, after: Any?) {
    val changed = after != null && before != after
    Text("$label：$before → ${after ?: "待完成"}", style = MaterialTheme.typography.bodySmall, color = if (changed) SuishoujiColors.DustyRed else MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun TraceCard(trace: OcrDiagnosticTrace) {
    var expanded by remember(trace) { mutableStateOf(false) }
    DiagnosticCard(Modifier.clickable { expanded = !expanded }) {
        Text(trace.sourceName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text("${trace.sourceImageWidth} × ${trace.sourceImageHeight} · ${trace.mode} · ${trace.completedAtMillis - trace.startedAtMillis}ms", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("候选 ${trace.candidates.size} · 事件 ${trace.parse.events.size} · 截图裁决 ${trace.parse.screenshotDecision ?: "—"}", style = MaterialTheme.typography.bodySmall)
        if (trace.parse.screenshotMerchant != null || trace.parse.screenshotAmount != null) {
            Text(
                "最终字段：${trace.parse.screenshotMerchant ?: "—"} · " +
                    (trace.parse.screenshotAmount?.let { amount -> "¥${"%.2f".format(Locale.ROOT, amount)}" } ?: "—"),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold
            )
        }
        trace.imageImportDayReconciliations
            .filter { it.differenceCents != 0L }
            .take(3)
            .takeIf { it.isNotEmpty() }
            ?.let { mismatches ->
                Text(
                    "日对账差异：" + mismatches.joinToString("；") { item ->
                        "${item.date} 差 ¥%.2f".format(item.differenceCents / 100.0)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = SuishoujiColors.DustyRed
                )
            }
        trace.failure?.let { Text("${it.stage}: ${it.reason}", style = MaterialTheme.typography.bodySmall, color = SuishoujiColors.DustyRed) }
        Text(if (expanded) "收起识别详情" else "展开识别详情", style = MaterialTheme.typography.labelSmall, color = SuishoujiColors.MossGreen)
        if (expanded) {
            trace.imageImportDayReconciliations.forEach { item ->
                Text(
                    "日对账 ${item.date}：原图 ¥%.2f，解析 ¥%.2f，${item.parsedCount} 条，差 ¥%.2f".format(
                        item.expectedCents / 100.0,
                        item.parsedCents / 100.0,
                        item.differenceCents / 100.0
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (item.differenceCents == 0L) MaterialTheme.colorScheme.onSurfaceVariant else SuishoujiColors.DustyRed
                )
            }
            trace.candidates.forEachIndexed { index, candidate ->
                Text("#${index + 1} ${candidate.recognizer}/${candidate.preprocess} · 分段 ${candidate.segmentIndex + 1}/${candidate.segmentCount} · y=${candidate.segmentTop}-${candidate.segmentBottom}", style = MaterialTheme.typography.labelSmall)
                Text(candidate.text.take(500), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (candidate.spatialText.isNotBlank()) Text(candidate.spatialText.take(500), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (candidate.lines.isNotEmpty()) Text("空间行：${candidate.lines.joinToString { "${it.left},${it.top}-${it.right},${it.bottom}" }}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun DiagnosticCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    GlassCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = { content() })
    }
}
