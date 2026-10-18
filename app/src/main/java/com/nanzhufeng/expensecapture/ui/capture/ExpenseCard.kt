package com.nanzhufeng.expensecapture.ui.capture

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Checkbox
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.domain.ledger.LedgerRemarkPolicy
import com.nanzhufeng.expensecapture.domain.model.CategoryChoice
import com.nanzhufeng.expensecapture.domain.model.EventType
import com.nanzhufeng.expensecapture.ui.common.whiteCardShadow
import com.nanzhufeng.expensecapture.ui.presentation.toLedgerItemPresentation
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens
import kotlin.math.roundToInt

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun ExpenseCard(
    expense: ExpenseEntity,
    onClick: () -> Unit,
    onCopy: () -> Unit,
    onRefund: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean? = null,
    onLongClick: (() -> Unit)? = null,
    busy: Boolean = false,
    embedded: Boolean = false,
    sectionEnd: Boolean = false
) {
    val colors = LocalAppSkinTokens.current
    val shape = if (embedded) RoundedCornerShape(
        bottomStart = if (sectionEnd) 24.dp else 0.dp,
        bottomEnd = if (sectionEnd) 24.dp else 0.dp
    ) else RoundedCornerShape(16.dp)
    val density = LocalDensity.current
    var offsetX by remember(expense.id) { mutableFloatStateOf(0f) }
    val maxOffset = with(density) { 198.dp.toPx() }
    LaunchedEffect(selected, busy) { if (selected != null || busy) offsetX = 0f }
    val presentation = remember(expense) { expense.toLedgerItemPresentation() }
    val iconAccent = colors.readableAccent(expense.eventType.entryAccentColor())
    val accent = if (expense.eventType == EventType.INCOME) {
        colors.primaryAccent
    } else {
        colors.secondaryAccent
    }

    Box(modifier = modifier.fillMaxWidth().then(
        if (embedded) Modifier.clip(shape).background(colors.surface) else Modifier
    )) {
        if (offsetX < -1f) {
            Row(
                modifier = Modifier.matchParentSize(),
                horizontalArrangement = Arrangement.End
            ) {
                Row(
                    modifier = Modifier
                        .width(198.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(16.dp))
                ) {
                    SwipeAction("复制", colors.secondaryAccent) {
                        offsetX = 0f
                        onCopy()
                    }
                    SwipeAction("退款", colors.primaryAccent) {
                        offsetX = 0f
                        onRefund()
                    }
                    SwipeAction("删除", colors.error) {
                        offsetX = 0f
                        onDelete()
                    }
                }
            }
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.roundToInt(), 0) }
                .then(if (embedded) Modifier else Modifier.whiteCardShadow(shape))
                .pointerInput(expense.id, selected != null, busy) {
                    if (selected == null && !busy) detectHorizontalDragGestures(
                        onHorizontalDrag = { _, dragAmount ->
                            offsetX = (offsetX + dragAmount).coerceIn(-maxOffset, 0f)
                        },
                        onDragEnd = {
                            offsetX = if (offsetX < -maxOffset * 0.22f) -maxOffset else 0f
                        }
                    )
                }
                .clip(shape)
                .combinedClickable(enabled = !busy, onClick = onClick, onLongClick = onLongClick),
            shape = shape,
            colors = CardDefaults.cardColors(containerColor = colors.surface),
            border = if (embedded && selected != true) null else BorderStroke(if (selected == true) 2.dp else 1.dp, if (selected == true) colors.primaryAccent else colors.outline.copy(alpha = 0.72f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = if (embedded) 16.dp else 9.dp, vertical = if (embedded) 12.dp else 6.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selected != null) Checkbox(checked = selected, onCheckedChange = null, colors = androidx.compose.material3.CheckboxDefaults.colors(checkedColor = colors.primaryAccent))
                Box(
                    modifier = Modifier
                        .size(32.dp)
                ) {
                    FlatIcon(
                        kind = iconKindForCategorySummary(presentation.category.l1, presentation.category.l2),
                        color = iconAccent,
                        modifier = Modifier.size(28.dp),
                        useIntrinsicPalette = false
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = presentation.title,
                        style = if (embedded) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (busy) "正在处理…" else presentation.metaLine,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = if (embedded) 10.sp else 9.sp, lineHeight = if (embedded) 14.sp else 13.sp),
                        color = colors.textSecondary.copy(alpha = 0.78f),
                        maxLines = if (embedded) 2 else 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = presentation.amountText,
                        style = if (embedded) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                    presentation.refundSummary?.let { refundSummary ->
                        Text(
                            text = refundSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            if (embedded && !sectionEnd) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = 56.dp, end = 16.dp),
                    color = colors.divider.copy(alpha = 0.55f),
                    thickness = 0.5.dp
                )
            }
        }
    }
}

fun ledgerDisplayCategoryForLedger(expense: ExpenseEntity): CategoryChoice {
    return LedgerRemarkPolicy.displayCategoryFor(expense)
}

internal fun ledgerRemarkForDisplay(
    expense: ExpenseEntity,
    category: CategoryChoice = ledgerDisplayCategoryForLedger(expense)
): String? = LedgerRemarkPolicy.resolve(expense, category).ifBlank { null }

/** 编辑框与流水第二行使用同一备注事实。 */
internal fun ledgerRemarkForEditing(expense: ExpenseEntity): String =
    LedgerRemarkPolicy.resolve(expense)

@Composable
private fun SwipeAction(
    label: String,
    color: Color,
    onClick: () -> Unit
) {
    val colors = LocalAppSkinTokens.current
    val textShadow = Shadow(
        color = colors.heavySurface.copy(alpha = 0.24f),
        offset = Offset(0f, 1.1f),
        blurRadius = 2.4f
    )
    Box(
        modifier = Modifier
            .width(66.dp)
            .fillMaxHeight()
            .background(color)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = colors.textOnHeavy,
            style = MaterialTheme.typography.labelSmall.copy(shadow = textShadow),
            fontWeight = FontWeight.SemiBold
        )
    }
}
