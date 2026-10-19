package com.nanzhufeng.expensecapture.ui.common

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens

/** Secondary actions and choices use filled surfaces; selection remains explicit. */
@Composable
fun AppSecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    shape: Shape = RoundedCornerShape(16.dp),
    colors: ButtonColors? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit
) {
    val skin = LocalAppSkinTokens.current
    val surface = when {
        selected -> skin.selectionSurface(SuishoujiColors.WarmOrange)
        colors != null && colors.containerColor.alpha > 0f -> colors.containerColor
        else -> skin.controlSurface
    }
    val ink = accessiblePreferredColor(
        colors?.contentColor ?: if (selected) skin.readableAccent(SuishoujiColors.Clay, surface) else skin.textPrimary,
        skin.textPrimary,
        surface
    )
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = surface,
            contentColor = ink,
            disabledContainerColor = skin.controlSurface,
            disabledContentColor = skin.textSecondary.copy(alpha = 0.60f)
        ),
        elevation = null,
        border = null,
        contentPadding = contentPadding,
        content = content
    )
}

@Composable
fun appFormFieldColors() = LocalAppSkinTokens.current.let { skin ->
    OutlinedTextFieldDefaults.colors(
        focusedContainerColor = skin.selectionSurface(skin.primaryAccent),
        unfocusedContainerColor = skin.controlSurface,
        disabledContainerColor = skin.controlSurface,
        errorContainerColor = lerp(skin.controlSurface, skin.error, 0.10f),
        focusedBorderColor = Color.Transparent,
        unfocusedBorderColor = Color.Transparent,
        disabledBorderColor = Color.Transparent,
        errorBorderColor = Color.Transparent,
        focusedTextColor = skin.textPrimary,
        unfocusedTextColor = skin.textPrimary,
        cursorColor = skin.primaryAccent
    )
}

@Composable
fun appChoiceChipColors() = LocalAppSkinTokens.current.let { skin ->
    FilterChipDefaults.filterChipColors(
        containerColor = skin.controlSurface,
        labelColor = skin.textPrimary,
        selectedContainerColor = skin.selectionSurface(SuishoujiColors.WarmOrange),
        selectedLabelColor = skin.textPrimary
    )
}
