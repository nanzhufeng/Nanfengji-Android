package com.nanzhufeng.expensecapture.ui.analytics

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.domain.finance.cnyAmountOrNull
import com.nanzhufeng.expensecapture.domain.finance.netAmount
import com.nanzhufeng.expensecapture.domain.ledger.LedgerRemarkPolicy
import com.nanzhufeng.expensecapture.domain.model.displayLabel
import com.nanzhufeng.expensecapture.ui.capture.FlatIcon
import com.nanzhufeng.expensecapture.ui.capture.iconKindForCategorySummary
import com.nanzhufeng.expensecapture.ui.presentation.MoneyText
import com.nanzhufeng.expensecapture.ui.presentation.toLedgerItemPresentation
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens
import com.nanzhufeng.expensecapture.viewmodel.AnalyticsReadStatus
import com.nanzhufeng.expensecapture.viewmodel.AnalyticsUiState
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
internal fun ExpenseRankingList(
    state: AnalyticsUiState,
    onOpenExpense: (ExpenseEntity) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onRetry: () -> Unit
) {
    val colors = LocalAppSkinTokens.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.pendingForeignRateCount > 0) {
            Text("${state.pendingForeignRateCount} 笔外币待补汇率，暂不参与排行", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
        }
        when (state.status) {
            AnalyticsReadStatus.LOADING -> Unit
            AnalyticsReadStatus.ERROR -> Button(onClick = onRetry, shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = colors.primaryAccent, contentColor = colors.onAccent)) { Text("重试") }
            AnalyticsReadStatus.EMPTY -> Text("当前范围没有可排行的消费", color = colors.textSecondary, style = MaterialTheme.typography.bodyMedium)
            AnalyticsReadStatus.READY -> {
                val start = state.rankingRequest.offset
                state.rankingPage.items.forEachIndexed { index, expense ->
                    ExpenseRankingRow(expense, start + index + 1) { onOpenExpense(expense) }
                }
            }
        }
        if (state.status == AnalyticsReadStatus.READY || (state.status == AnalyticsReadStatus.EMPTY && state.rankingRequest.offset > 0)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = onPrevious, enabled = state.rankingRequest.offset > 0, shape = CircleShape,
                    modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = colors.primaryAccent, contentColor = colors.onAccent)) { Text("上一页") }
                Button(onClick = onNext, enabled = state.rankingPage.hasNext, shape = CircleShape,
                    modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = colors.primaryAccent, contentColor = colors.onAccent)) { Text("下一页") }
            }
        }
    }
}

@Composable
private fun ExpenseRankingRow(expense: ExpenseEntity, rank: Int, onClick: () -> Unit) {
    val colors = LocalAppSkinTokens.current
    val presentation = remember(expense) { expense.toLedgerItemPresentation() }
    val meta = remember(expense) {
        listOfNotNull(
            Instant.ofEpochMilli(expense.timestamp).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")),
            expense.source.displayLabel(),
            LedgerRemarkPolicy.resolve(expense, presentation.category).takeIf { it.isNotBlank() }
        ).joinToString(" · ")
    }
    Surface(onClick = onClick, shape = RoundedCornerShape(16.dp), color = colors.surfaceRaised,
        modifier = Modifier.fillMaxWidth().testTag("expense-ranking-${expense.id}")) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(rank.toString(), modifier = Modifier.widthIn(min = 24.dp), color = if (rank <= 3) colors.secondaryAccent else colors.textSecondary,
                fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
            FlatIcon(kind = iconKindForCategorySummary(presentation.category.l1, presentation.category.l2), color = colors.primaryAccent,
                useIntrinsicPalette = true, modifier = Modifier.size(24.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(presentation.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(meta, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                presentation.refundSummary?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary) }
            }
            Column(Modifier.widthIn(max = 150.dp), horizontalAlignment = Alignment.End) {
                Text(MoneyText.cny(requireNotNull(expense.cnyAmountOrNull())), color = colors.secondaryAccent,
                    fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
                if (expense.currencyCode != "CNY") {
                    Text(MoneyText.currency(expense.netAmount(), expense.currencyCode), color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
