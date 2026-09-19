package com.nanzhufeng.expensecapture.ui.common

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
import com.nanzhufeng.expensecapture.ui.theme.AppSkinTokens
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens

/** All filled actions share the skin surface, including explicit semantic/category colours. */
internal fun skinButtonColors(tokens: AppSkinTokens, requested: ButtonColors): ButtonColors {
    if (!tokens.isDark) return requested
    val surface = tokens.actionSurface(requested.containerColor)
    return ButtonColors(
        containerColor = surface,
        contentColor = accessibleContentColor(surface, tokens.textPrimary, tokens.onAccent),
        disabledContainerColor = tokens.surfaceRaised,
        disabledContentColor = tokens.textSecondary.copy(alpha = 0.60f)
    )
}

@Composable
fun AppButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.shape,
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
