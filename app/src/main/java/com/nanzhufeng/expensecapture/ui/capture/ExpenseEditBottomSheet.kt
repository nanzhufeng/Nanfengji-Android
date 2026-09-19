package com.nanzhufeng.expensecapture.ui.capture

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import com.nanzhufeng.expensecapture.ui.common.AppButton as Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.domain.ledger.LedgerRemarkPolicy
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.ui.common.NativeFormTextField
import com.nanzhufeng.expensecapture.ui.common.GlassCard
import com.nanzhufeng.expensecapture.ui.common.SuishoujiColors
import com.nanzhufeng.expensecapture.ui.presentation.MoneyText
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ExpenseEditBottomSheet(
    expense: ExpenseEntity,
    onConfirm: (ExpenseEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalAppSkinTokens.current
    var merchant by remember(expense.id) { mutableStateOf(expense.merchant) }
    var amountText by remember(expense.id) { mutableStateOf(MoneyText.editable(expense.amount)) }
    var note by remember(expense.id, expense.userRemark, expense.rawText, expense.merchant) {
        mutableStateOf(ledgerRemarkForEditing(expense))
    }
    var selectedCategory by remember(expense.id) { mutableStateOf(expense.l1Category) }
    val parsedAmount = amountText.toDoubleOrNull()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.modalSurface,
        scrimColor = colors.scrim
    ) {
        GlassCard(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
            Text(
                text = "编辑流水",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "来源 ${expense.source} · ${expense.region} · ${expense.eventType}",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )

            NativeFormTextField(
                label = "商户 / 项目",
                value = merchant,
                onValueChange = { merchant = it },
                modifier = Modifier.fillMaxWidth()
            )
            NativeFormTextField(
                label = "金额",
                value = amountText,
                onValueChange = { amountText = it },
                modifier = Modifier.fillMaxWidth(),
                isError = parsedAmount == null
            )
            NativeFormTextField(
                label = "备注",
                value = note,
                onValueChange = { note = it },
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = "分类",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                L1Category.entries.forEach { category ->
                    FilterChip(
                        selected = category == selectedCategory,
                        onClick = { selectedCategory = category },
                        label = { Text(category.label) }
                    )
                }
            }
            Button(
                enabled = parsedAmount != null && merchant.isNotBlank(),
                onClick = {
                    onConfirm(
                        LedgerRemarkPolicy.withUserRemark(expense, note).copy(
                            amount = parsedAmount ?: expense.amount,
                            merchant = merchant.trim(),
                            l1Category = selectedCategory,
                            userCorrected = true
                        )
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            ) {
                Text("保存修改")
            }
            }
        }
    }
}
