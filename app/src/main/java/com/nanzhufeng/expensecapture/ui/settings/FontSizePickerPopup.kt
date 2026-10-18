package com.nanzhufeng.expensecapture.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.nanzhufeng.expensecapture.ui.theme.AppFontSize
import com.nanzhufeng.expensecapture.ui.theme.AppIcon
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens
import com.nanzhufeng.expensecapture.ui.common.SelectionPopupPosition
import kotlin.math.ceil

/** A row-anchored choice surface: no modal window, backdrop or background blur. */
@Composable
internal fun FontSizePickerPopup(
    anchorBounds: Rect,
    selectedFontSize: AppFontSize,
    onFontSizeSelected: (AppFontSize) -> Unit,
    onDismissRequest: () -> Unit
) {
    val colors = LocalAppSkinTokens.current
    val density = LocalDensity.current
    // Keep the menu width stable on narrow screens while using a wider halo on larger windows.
    val fontPopupShadowInset = minOf(72.dp,
        ((LocalConfiguration.current.screenWidthDp.dp - 256.dp - 16.dp) / 2).coerceAtLeast(8.dp))
    val edge = with(density) { 8.dp.roundToPx() }
    val shadowInset = with(density) { fontPopupShadowInset.roundToPx() }
    val gap = with(density) { 6.dp.roundToPx() } - shadowInset
    val position = remember(anchorBounds, edge, gap, shadowInset) {
        SelectionPopupPosition(anchorBounds, edge, gap, shadowInset)
    }
    Popup(popupPositionProvider = position, onDismissRequest = onDismissRequest,
        properties = PopupProperties(focusable = true)) {
        Box(Modifier.padding(fontPopupShadowInset)) {
            Column(Modifier.width(256.dp)
                .drawWithCache {
                    val inset = fontPopupShadowInset.roundToPx()
                    val shadow = createFontPopupShadow(
                        surfaceWidth = ceil(size.width).toInt(),
                        surfaceHeight = ceil(size.height).toInt(),
                        cornerRadius = 18.dp.toPx(),
                        blurRadius = inset / 2f,
                        inset = inset
                    ).asImageBitmap()
                    onDrawBehind {
                        drawImage(shadow, topLeft = Offset(-inset.toFloat(), -inset.toFloat()), alpha = 0.16f)
                    }
                }
                .clip(RoundedCornerShape(18.dp))
                .background(colors.modalSurface).padding(8.dp)) {
                AppFontSize.entries.forEach { option ->
                    val selected = option == selectedFontSize
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(if (selected) colors.primaryAccent.copy(alpha = 0.10f) else Color.Transparent)
                        .selectable(selected = selected, role = Role.RadioButton,
                            onClick = { onFontSizeSelected(option); onDismissRequest() })
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                            val previewSize = when (option) {
                                AppFontSize.SMALL -> 16.dp
                                AppFontSize.LARGE -> 26.dp
                                else -> 21.dp
                            }
                            AppIcon(Icons.Outlined.FormatSize, null, Modifier.size(previewSize),
                                tint = if (selected) colors.readableAccent(colors.primaryAccent) else colors.textSecondary)
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(option.displayName, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = colors.textPrimary)
                        if (selected) AppIcon(Icons.Filled.Check, null, Modifier.size(20.dp), tint = colors.readableAccent(colors.primaryAccent))
                    }
                }
            }

        }
    }
}
