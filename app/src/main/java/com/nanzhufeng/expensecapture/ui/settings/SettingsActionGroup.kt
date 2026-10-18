package com.nanzhufeng.expensecapture.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nanzhufeng.expensecapture.ui.common.whiteCardShadow
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens

/** 设置首页的唯一动作行模型。说明和状态均为可选，避免为填满卡片制造文案。 */
internal data class SettingsActionItem(
    val key: String,
    val title: String,
    val supportingText: String? = null,
    val valueText: String? = null,
    val enabled: Boolean = true,
    val showsDisclosure: Boolean = true,
    val accent: Color,
    val icon: @Composable () -> Unit,
    val onClick: () -> Unit,
    val onBoundsChanged: ((Rect) -> Unit)? = null
)

/**
 * 设置首页专用的紧凑列表组。
 *
 * 它与首页统计宫格分开：设置动作始终单列、同高、同层级，不因屏幕变宽改成信息卡阵列。
 */
@Composable
internal fun SettingsActionGroup(
    items: List<SettingsActionItem>,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return

    val colors = LocalAppSkinTokens.current
    val shape = RoundedCornerShape(22.dp)
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 2.dp)
            .whiteCardShadow(shape),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = colors.calendarSurface),
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.72f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column {
            items.forEachIndexed { index, item ->
                key(item.key) {
                    SettingsActionRow(item)
                }
                if (index < items.lastIndex) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 62.dp, end = 16.dp)
                            .height(0.5.dp)
                            .background(colors.divider.copy(alpha = 0.72f))
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsActionRow(item: SettingsActionItem) {
    val colors = LocalAppSkinTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coordinates -> item.onBoundsChanged?.invoke(coordinates.boundsInWindow()) }
            .heightIn(min = 66.dp)
            .alpha(if (item.enabled) 1f else 0.52f)
            .clickable(enabled = item.enabled, role = Role.Button, onClick = item.onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp),
            contentAlignment = Alignment.Center
        ) {
            item.icon()
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            item.supportingText?.takeIf(String::isNotBlank)?.let { supportingText ->
                Text(
                    text = supportingText,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        item.valueText?.takeIf(String::isNotBlank)?.let { valueText ->
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
                maxLines = 1
            )
        }
        if (item.showsDisclosure) {
            Text(
                text = "›",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textSecondary.copy(alpha = 0.68f)
            )
        }
    }
}
