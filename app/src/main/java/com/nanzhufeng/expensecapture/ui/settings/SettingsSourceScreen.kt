package com.nanzhufeng.expensecapture.ui.settings

import androidx.compose.foundation.layout.statusBarsPadding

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
    BoxWithConstraints(modifier = modifier.fillMaxSize().statusBarsPadding()) {
        val readingMaxWidth = readingMaxWidthFor(maxWidth)
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier
                    .then(readingMaxWidth?.let { Modifier.widthIn(max = it) } ?: Modifier)
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(bottom = SettingsBottomContentInset),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    SecondaryPageHeader(title = "最近导入报告", onBack = onBack)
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
