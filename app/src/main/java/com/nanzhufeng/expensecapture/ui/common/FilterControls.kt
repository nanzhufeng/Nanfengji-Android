package com.nanzhufeng.expensecapture.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens

data class FilterBarItemSpec(
    val key: String,
    val valueLabel: String,
    val accent: Color,
    val active: Boolean = true,
    val onClick: () -> Unit
)

internal val FilterBarHeight = 41.dp
internal val FilterBarPlateBottomPadding = 7.dp

@Composable
fun FilterBar(
    items: List<FilterBarItemSpec>,
    modifier: Modifier = Modifier
) {
    require(items.size in 1..4)
    val colors = LocalAppSkinTokens.current
    val plateShape = RoundedCornerShape(18.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(FilterBarHeight)
            .softLayerShadow(plateShape, elevation = 7.dp, ambientAlpha = 0x12, spotAlpha = 0x24)
            .clip(plateShape)
            .background(
                brush = filterBarPlate(colors.background, colors.textPrimary),
                shape = plateShape
            )
            .padding(
                start = 7.dp,
                top = 4.dp,
                end = 7.dp,
                bottom = FilterBarPlateBottomPadding
            ),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { item ->
            key(item.key) {
                FilterBarItem(
                    item = item,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

internal fun filterBarPlate(background: Color, textPrimary: Color): Brush {
    val base = lerp(background, Color.White, if (background.luminance() < 0.2f) 0.08f else 0.72f)
    return Brush.verticalGradient(
        colorStops = arrayOf(
            0f to lerp(base, textPrimary, 0.006f),
            0.52f to lerp(base, textPrimary, 0.014f),
            0.80f to lerp(base, textPrimary, 0.011f),
            1f to lerp(base, textPrimary, 0.009f)
        )
    )
}

@Composable
fun FilterBarItem(
    item: FilterBarItemSpec,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppSkinTokens.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(filterChipSurface(item.accent, item.active, colors.surface))
            .border(
                width = 1.dp,
                color = tintedListBorder(item.accent, item.active, colors.outline),
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(role = Role.Button, onClick = item.onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "${item.valueLabel}⌄",
            style = MaterialTheme.typography.bodySmall,
            color = colors.readableAccent(item.accent),
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SelectionSheetOption(
    label: String,
    selected: Boolean,
    accent: Color,
    iconContainerShape: Shape = RoundedCornerShape(13.dp),
    icon: @Composable () -> Unit,
    onClick: () -> Unit
) {
    val colors = LocalAppSkinTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) tintedListSurface(accent, true, colors.surface) else colors.surface)
            .border(
                width = 1.dp,
                color = tintedListBorder(accent, selected, colors.outline),
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(30.dp),
            contentAlignment = Alignment.Center
        ) {
            icon()
        }
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            color = if (selected) colors.readableAccent(accent) else colors.textPrimary,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
        )
        if (selected) {
            Text(
                text = "✓",
                color = colors.readableAccent(accent),
                fontWeight = FontWeight.Bold
            )
        }
    }
}

private fun tintedListSurface(accent: Color, active: Boolean, surface: Color): Color {
    val strength = if (active) 0.055f else 0f
    return Color(
        red = surface.red + (accent.red - surface.red) * strength,
        green = surface.green + (accent.green - surface.green) * strength,
        blue = surface.blue + (accent.blue - surface.blue) * strength,
        alpha = surface.alpha
    )
}

internal fun filterChipSurface(
    accent: Color,
    active: Boolean,
    surface: Color
): Color {
    val strength = if (active) 0.06f else 0.026f
    return Color(
        red = surface.red + (accent.red - surface.red) * strength,
        green = surface.green + (accent.green - surface.green) * strength,
        blue = surface.blue + (accent.blue - surface.blue) * strength,
        alpha = surface.alpha
    )
}

internal fun tintedListBorder(
    accent: Color,
    active: Boolean,
    outline: Color
): Color = if (active) accent.copy(alpha = 0.13f) else outline.copy(alpha = 0.78f)
