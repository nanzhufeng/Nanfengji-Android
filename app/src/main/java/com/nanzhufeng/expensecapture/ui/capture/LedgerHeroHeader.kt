package com.nanzhufeng.expensecapture.ui.capture

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import com.nanzhufeng.expensecapture.ui.theme.AppIcon as Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nanzhufeng.expensecapture.data.repository.LedgerSummary
import com.nanzhufeng.expensecapture.ui.common.MaterialPageHeader
import com.nanzhufeng.expensecapture.ui.common.materialHeaderActionCircle
import com.nanzhufeng.expensecapture.ui.presentation.MoneyText
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinVisualRecipe

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LedgerHeroHeader(
    summary: LedgerSummary,
    summaryAvailable: Boolean,
    onBack: () -> Unit,
    onSearch: () -> Unit
) {
    MaterialPageHeader(title = "流水", onBack = onBack, circleBackButton = true, action = {
        com.nanzhufeng.expensecapture.ui.home.AdaptiveHeaderForeground {
            ink -> IconButton(onClick = onSearch, modifier = Modifier.size(48.dp).clip(CircleShape).materialHeaderActionCircle(ink)) {
                Icon(Icons.Filled.Search, "搜索流水", tint = ink)
            }
        }
    }) {
        val ink = androidx.compose.material3.LocalContentColor.current
        Text("支出", color = ink.copy(alpha = 0.82f), style = MaterialTheme.typography.labelSmall)
        Text(if (summaryAvailable) MoneyText.cny(summary.spendingCny) else "—",
            color = ink, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(if (summaryAvailable) "收入 ${MoneyText.plain(summary.incomeCny)}" else "收入 —",
                color = ink, style = MaterialTheme.typography.bodySmall)
            Text(if (summaryAvailable) "结余 ${MoneyText.plain(summary.balanceCny)}" else "结余 —",
                color = ink, style = MaterialTheme.typography.bodySmall)
        }
        if (summary.pendingForeignRateCount > 0) {
            Text("${summary.pendingForeignRateCount} 笔外币汇率同步中，暂未计入折算合计",
                color = ink.copy(alpha = 0.82f), style = MaterialTheme.typography.labelSmall)
        }
    }
}
