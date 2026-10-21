package com.nanzhufeng.expensecapture.ui.common

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.nanzhufeng.expensecapture.ui.theme.AppSkinTokens
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens

val AppButtonShape = RoundedCornerShape(percent = 50)

/** All filled actions share the skin surface, including explicit semantic/category colours. */
internal fun skinButtonColors(tokens: AppSkinTokens, requested: ButtonColors): ButtonColors {
    val surface = tokens.actionSurface(requested.containerColor)
    // Filled brand/category actions use light ink through the mid-tone range;
    // pale surfaces keep readable dark ink. Resolve after the skin changes the fill.
    val content = when {
        surface.alpha < 0.5f -> requested.contentColor
        surface.luminance() <= 0.45f -> Color.White
        else -> accessiblePreferredColor(requested.contentColor, Color.Black, surface)
    }
    if (!tokens.isDark) {
        if (content == requested.contentColor) return requested
        return ButtonColors(surface, content, requested.disabledContainerColor, requested.disabledContentColor)
    }
    return ButtonColors(
        containerColor = surface,
        contentColor = content,
        disabledContainerColor = tokens.surfaceRaised,
        disabledContentColor = tokens.textSecondary.copy(alpha = 0.60f)
    )
}

@Composable
fun AppButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = AppButtonShape,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    elevation: ButtonElevation? = ButtonDefaults.buttonElevation(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    content: @Composable RowScope.() -> Unit
) {
    val tokens = LocalAppSkinTokens.current
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = shape,
        colors = skinButtonColors(tokens, colors),
        elevation = if (tokens.isDark) null else elevation,
        border = border,
        contentPadding = contentPadding,
        interactionSource = interactionSource,
        content = content
    )
}
