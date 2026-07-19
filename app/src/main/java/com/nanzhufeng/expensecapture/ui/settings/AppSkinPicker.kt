package com.nanzhufeng.expensecapture.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nanzhufeng.expensecapture.ui.theme.AppSkin
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens
import com.nanzhufeng.expensecapture.ui.common.accessiblePreferredColor
import com.nanzhufeng.expensecapture.ui.common.ModalWindowBlurBehindEffect

internal const val DefaultSkinPickerColumnCount = 2
internal val SkinPickerSingleColumnMaxWidth = 360.dp

@Composable
fun SkinPickerSettingRow(
    selectedSkin: AppSkin,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppSkinTokens.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surface)
            .border(1.dp, colors.outline, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Image(
            painter = painterResource(selectedSkin.visualRecipe.headerArtworkRes),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .width(76.dp)
                .height(42.dp)
                .clip(RoundedCornerShape(11.dp))
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                "当前皮肤",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary
            )
            Text(
                selectedSkin.displayName,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            "›",
            color = colors.primaryAccent,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun AppSkinPickerDialog(
    selectedSkin: AppSkin,
    onSkinSelected: (AppSkin) -> Unit,
    onDismissRequest: () -> Unit
) {
    val currentColors = LocalAppSkinTokens.current
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ModalWindowBlurBehindEffect()
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 640.dp),
            shape = RoundedCornerShape(24.dp),
            color = currentColors.modalSurface,
            tonalElevation = 0.dp,
            shadowElevation = 18.dp
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "选择视觉皮肤",
                            style = MaterialTheme.typography.titleLarge,
                            color = currentColors.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "选择后立即应用，并在重启后保持。",
                            style = MaterialTheme.typography.bodySmall,
                            color = currentColors.textSecondary
                        )
                    }
                    Text(
                        "关闭",
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onDismissRequest)
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        color = accessiblePreferredColor(
                            preferred = currentColors.primaryAccent,
                            fallback = currentColors.textPrimary,
                            background = currentColors.modalSurface
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                val fontScale = LocalDensity.current.fontScale
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val columnCount = if (
                        maxWidth <= SkinPickerSingleColumnMaxWidth || fontScale > 1.3f
                    ) {
                        1
                    } else {
                        DefaultSkinPickerColumnCount
                    }
                    val skinRows = AppSkin.entries.chunked(columnCount)
                    val selectedRow = AppSkin.entries.indexOf(selectedSkin).coerceAtLeast(0) / columnCount
                    val listState = rememberLazyListState()
                    LaunchedEffect(selectedSkin, columnCount) {
                        listState.scrollToItem(selectedRow)
                    }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.heightIn(max = 520.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(skinRows) { rowSkins ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowSkins.forEach { skin ->
                                    SkinPreviewCard(
                                        skin = skin,
                                        selected = skin == selectedSkin,
                                        selectionColor = currentColors.primaryAccent,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            onSkinSelected(skin)
                                            onDismissRequest()
                                        }
                                    )
                                }
                                repeat(columnCount - rowSkins.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SkinPreviewCard(
    skin: AppSkin,
    selected: Boolean,
    selectionColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val preview = skin.tokens
    val selectedStatusColor = accessiblePreferredColor(
        preferred = selectionColor,
        fallback = preview.textPrimary,
        background = preview.surface
    )
    val selectedBorderColor = accessiblePreferredColor(
        preferred = selectionColor,
        fallback = preview.textPrimary,
        background = preview.surface,
        minimumContrast = 3f
    )
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(preview.surface)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) selectedBorderColor else preview.outline,
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Image(
            painter = painterResource(skin.visualRecipe.headerArtworkRes),
            contentDescription = "${skin.displayName}皮肤预览",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .clip(RoundedCornerShape(12.dp))
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Text(
                skin.displayName,
                modifier = Modifier.weight(1f),
                color = preview.textPrimary,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold
            )
            Box(Modifier.size(10.dp).clip(CircleShape).background(preview.primaryAccent))
            Box(Modifier.size(10.dp).clip(CircleShape).background(preview.secondaryAccent))
        }
        Text(
            if (selected) "已使用" else "点击使用",
            color = if (selected) selectedStatusColor else preview.textSecondary,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
        )
    }
}
