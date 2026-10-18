package com.nanzhufeng.expensecapture.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import com.nanzhufeng.expensecapture.ui.theme.AppIcon as Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.constrainHeight
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens

internal val AppPageHeaderHeight = 48.dp
internal val AppPageHeaderTopPadding = 8.dp
internal val AppBackIcon: ImageVector get() = Icons.AutoMirrored.Filled.KeyboardArrowLeft
internal val AppForwardIcon: ImageVector get() = Icons.AutoMirrored.Filled.KeyboardArrowRight

/** A single icon-only back action for settings pages and nested flows. */
@Composable
fun BackIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentDescription: String = "返回"
) {
    IconButton(onClick = onClick, enabled = enabled, modifier = modifier.size(48.dp).clip(CircleShape)) {
        Icon(AppBackIcon, contentDescription, tint = LocalAppSkinTokens.current.textPrimary)
    }
}

/** Symmetric title clearance keeps the title centered independently of the back action. */
@Composable
fun SecondaryPageHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    backEnabled: Boolean = true,
    titleStyle: TextStyle = MaterialTheme.typography.titleLarge,
    trailingContent: (@Composable () -> Unit)? = null
) {
    CenteredTitleBar(
        title = title,
        modifier = modifier.statusBarsPadding().padding(top = AppPageHeaderTopPadding),
        titleStyle = titleStyle,
        leadingContent = { BackIconButton(onClick = onBack, enabled = backEnabled) },
        trailingContent = trailingContent
    )
}

/** Dialogs share the title row geometry without claiming the window status inset. */
@Composable
internal fun CenteredTitleBar(
    title: String,
    modifier: Modifier = Modifier,
    titleStyle: TextStyle = MaterialTheme.typography.titleLarge,
    titleColor: Color = LocalAppSkinTokens.current.textPrimary,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null
) {
    Layout(
        modifier = modifier.fillMaxWidth().heightIn(min = AppPageHeaderHeight),
        content = {
            Box(contentAlignment = Alignment.Center) { leadingContent?.invoke() }
            Text(
                text = title,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                style = titleStyle,
                fontWeight = FontWeight.Bold,
                color = titleColor
            )
            Box(contentAlignment = Alignment.Center) { trailingContent?.invoke() }
        }
    ) { children, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val leading = children[0].measure(loose)
        val trailing = children[2].measure(loose.copy(maxWidth = constraints.maxWidth / 2))
        val clearance = maxOf(leading.width, trailing.width) + 4.dp.roundToPx()
        val title = children[1].measure(loose.copy(maxWidth = (constraints.maxWidth - 2 * clearance).coerceAtLeast(0)))
        val height = constraints.constrainHeight(maxOf(leading.height, title.height, trailing.height))
        layout(constraints.maxWidth, height) {
            leading.placeRelative(0, (height - leading.height) / 2)
            title.placeRelative((constraints.maxWidth - title.width) / 2, (height - title.height) / 2)
            trailing.placeRelative(constraints.maxWidth - trailing.width, (height - trailing.height) / 2)
        }
    }
}
