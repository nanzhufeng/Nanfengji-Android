package com.nanzhufeng.expensecapture.ui.common

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens

data class GroupedActionItem(
    val key: String,
    val title: String,
    val supportingText: String,
    val compactSupportingText: String? = null,
    val valueText: String,
    val accent: Color,
    val icon: @Composable () -> Unit,
    val onClick: () -> Unit
)

internal fun groupedActionColumnCount(
    maxWidthDp: Float,
    fontScale: Float
): Int = if (maxWidthDp >= 300f && fontScale <= 1.5f) 2 else 1

@Composable
fun GroupedActionCard(
    items: List<GroupedActionItem>,
    modifier: Modifier = Modifier,
    horizontalOuterPadding: Dp = 2.dp
) {
    if (items.isEmpty()) return

    val colors = LocalAppSkinTokens.current
    val divider = colors.divider
    val shape = RoundedCornerShape(18.dp)
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalOuterPadding, vertical = 2.dp)
            .whiteCardShadow(shape),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = colors.calendarSurface),
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.86f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        BoxWithConstraints {
            val columnCount = groupedActionColumnCount(
                maxWidthDp = maxWidth.value,
                fontScale = LocalDensity.current.fontScale
            )
            val rows = items.chunked(columnCount)
            Column {
                rows.forEachIndexed { rowIndex, rowItems ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                    ) {
                        rowItems.forEachIndexed { columnIndex, item ->
                            key(item.key) {
                                GroupedActionCell(
                                    item = item,
                                    useCompactSupportingText = columnCount == 2 || LocalDensity.current.fontScale > 1.2f,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                            }
                            if (columnIndex < rowItems.lastIndex) {
                                Box(
                                    Modifier
                                        .fillMaxHeight()
                                        .width(1.dp)
                                        .background(divider)
                                )
                            }
                        }
                        if (rowItems.size < columnCount) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                    if (rowIndex < rows.lastIndex) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(divider)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun GroupedActionCell(
    item: GroupedActionItem,
    useCompactSupportingText: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppSkinTokens.current
    Column(
        modifier = modifier
            .heightIn(min = 124.dp)
            .animateContentSize()
            .clickable(role = Role.Button, onClick = item.onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(item.accent.copy(alpha = 0.095f))
                    .padding(7.dp),
                contentAlignment = Alignment.Center
            ) {
                item.icon()
            }
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary
            )
        }
        Text(
            text = if (useCompactSupportingText) {
                item.compactSupportingText ?: item.supportingText
            } else {
                item.supportingText
            },
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary
        )
        Text(
            text = item.valueText,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = item.accent
        )
    }
}
