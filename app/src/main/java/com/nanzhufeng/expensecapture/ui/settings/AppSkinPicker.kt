package com.nanzhufeng.expensecapture.ui.settings

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nanzhufeng.expensecapture.ui.theme.AppSkin
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens
import com.nanzhufeng.expensecapture.ui.common.AppHapticEvent
import com.nanzhufeng.expensecapture.ui.common.accessiblePreferredColor
import com.nanzhufeng.expensecapture.ui.common.ModalWindowBlurBehindEffect
import com.nanzhufeng.expensecapture.ui.common.rememberAppHapticFeedback
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

internal const val SkinPickerCardWidthFraction = 0.985f
internal val SkinPickerMaxCardWidth = 720.dp
internal val SkinPickerCardHeight = 84.dp
internal val SkinPickerTrackHeight = 252.dp

@Composable
fun SkinPickerSettingRow(
    selectedSkin: AppSkin,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppSkinTokens.current
    val preview = selectedSkin.tokens
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(87.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(preview.surface)
            .border(1.dp, colors.outline, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Image(
            painter = painterResource(selectedSkin.visualRecipe.headerArtworkRes),
            contentDescription = "${selectedSkin.displayName}当前皮肤完整长条预览",
            contentScale = ContentScale.Crop,
            alignment = selectedSkin.visualRecipe.stripPreviewAlignment,
            modifier = Modifier.fillMaxSize()
        )
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(preview.surface.copy(alpha = 0.86f))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    "当前皮肤",
                    style = MaterialTheme.typography.labelSmall,
                    color = preview.textSecondary
                )
                Text(
                    selectedSkin.displayName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = preview.textPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                "›",
                modifier = Modifier.padding(end = 4.dp),
                color = accessiblePreferredColor(
                    preferred = preview.primaryAccent,
                    fallback = preview.textPrimary,
                    background = preview.surface
                ),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
fun AppSkinPickerDialog(
    selectedSkin: AppSkin,
    onSkinPreview: (AppSkin) -> Unit,
    onSkinCommitted: (AppSkin) -> Unit,
    onDismissRequest: () -> Unit
) {
    val currentColors = LocalAppSkinTokens.current
    val originalSkin = remember { selectedSkin }
    val initialPage = AppSkin.entries.indexOf(originalSkin).coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = initialPage) { AppSkin.entries.size }
    val haptics = rememberAppHapticFeedback()
    val scope = rememberCoroutineScope()

    LaunchedEffect(pagerState) {
        var previousPage = initialPage
        snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .collect { page ->
                if (page != previousPage) {
                    haptics.perform(AppHapticEvent.SNAP)
                    onSkinPreview(AppSkin.entries[page])
                    previousPage = page
                }
            }
    }
    val dismissAndRestore = {
        onSkinPreview(originalSkin)
        onDismissRequest()
    }
    Dialog(
        onDismissRequest = dismissAndRestore,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ModalWindowBlurBehindEffect(
            progress = 0.4f,
            usePlatformWindowBlur = false
        )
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
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 16.dp),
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
                            "上下滑动逐套预览，停稳后立即应用。",
                            style = MaterialTheme.typography.bodySmall,
                            color = currentColors.textSecondary
                        )
                    }
                    Text(
                        "关闭",
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = dismissAndRestore)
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

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(SkinPickerTrackHeight)
                ) {
                    val preferredWidth = maxWidth * SkinPickerCardWidthFraction
                    val cardWidth = minOf(preferredWidth, SkinPickerMaxCardWidth)
                    val cardHeight = SkinPickerCardHeight
                    VerticalPager(
                        state = pagerState,
                        pageSize = PageSize.Fixed(cardHeight),
                        contentPadding = PaddingValues(vertical = (maxHeight - cardHeight) / 2),
                        pageSpacing = 12.dp,
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(SkinPickerTrackHeight)
                    ) {
                        val page = it
                        SkinPreviewCard(
                            skin = AppSkin.entries[page],
                            selected = page == pagerState.currentPage,
                            selectionColor = currentColors.primaryAccent,
                            pageOffsetProvider = {
                                ((pagerState.currentPage - page) +
                                    pagerState.currentPageOffsetFraction)
                                    .coerceIn(-1f, 1f)
                            },
                            modifier = Modifier
                                .width(cardWidth)
                                .height(cardHeight),
                            onClick = {
                                scope.launch { pagerState.animateScrollToPage(page) }
                            }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        "${pagerState.currentPage + 1} / ${AppSkin.entries.size}",
                        modifier = Modifier.weight(1f),
                        color = currentColors.textSecondary,
                        style = MaterialTheme.typography.labelMedium
                    )
                    Text(
                        "完成",
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(currentColors.primaryAccent)
                            .clickable {
                                haptics.perform(AppHapticEvent.CONFIRM)
                                onSkinCommitted(AppSkin.entries[pagerState.currentPage])
                                onDismissRequest()
                            }
                            .padding(horizontal = 22.dp, vertical = 10.dp),
                        color = currentColors.textOnHeavy,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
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
    pageOffsetProvider: () -> Float,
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
    Box(
        modifier = modifier
            .graphicsLayer {
                val signedOffset = pageOffsetProvider()
                val distanceFromCenter = signedOffset.absoluteValue
                scaleX = 1f - (0.14f * distanceFromCenter)
                scaleY = 1f - (0.22f * distanceFromCenter)
                alpha = 1f - (0.34f * distanceFromCenter)
                rotationX = signedOffset * 26f
                translationY = -signedOffset * 8f * density
                cameraDistance = 20f * density
                transformOrigin = TransformOrigin.Center
            }
            .clip(RoundedCornerShape(18.dp))
            .background(preview.surface)
            .border(
                width = if (selected) 3.dp else 1.dp,
                color = if (selected) selectedBorderColor else preview.outline,
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick)
    ) {
        Image(
            painter = painterResource(skin.visualRecipe.headerArtworkRes),
            contentDescription = "${skin.displayName}皮肤完整长条预览",
            contentScale = ContentScale.Crop,
            alignment = skin.visualRecipe.stripPreviewAlignment,
            modifier = Modifier.fillMaxSize()
        )
        Text(
            skin.displayName,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(7.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(preview.surface.copy(alpha = 0.88f))
                .padding(horizontal = 9.dp, vertical = 4.dp),
            color = preview.textPrimary,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold
        )
        if (selected) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(7.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(preview.surface.copy(alpha = 0.9f))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(selectedStatusColor)
                )
                Text(
                    "当前预览",
                    color = selectedStatusColor,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
