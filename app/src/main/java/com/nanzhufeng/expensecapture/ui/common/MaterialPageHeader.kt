package com.nanzhufeng.expensecapture.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import com.nanzhufeng.expensecapture.ui.common.AppBackIcon
import com.nanzhufeng.expensecapture.ui.theme.AppIcon as Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinVisualRecipe

/** Shared material-page geometry; the parent supplies the current artwork behind it. */
@Composable
internal fun MaterialPageHeader(
    title: String,
    onBack: () -> Unit,
    action: @Composable () -> Unit = {},
    circleBackButton: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(Modifier.fillMaxWidth().statusBarsPadding().padding(top = AppPageHeaderTopPadding)) {
        Box(Modifier.fillMaxWidth().height(AppPageHeaderHeight).padding(horizontal = 12.dp)) {
            com.nanzhufeng.expensecapture.ui.home.AdaptiveHeaderForeground(
                Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 52.dp)
            ) { ink ->
                Text(title, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = ink)
            }
            com.nanzhufeng.expensecapture.ui.home.AdaptiveHeaderForeground(
                Modifier.align(Alignment.CenterStart).size(48.dp)
            ) { ink ->
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp).clip(CircleShape)
                    .then(if (circleBackButton) Modifier.materialHeaderActionCircle(ink) else Modifier)) {
                    Icon(AppBackIcon, "返回", tint = ink)
                }
            }
            Box(Modifier.align(Alignment.CenterEnd)) { action() }
        }
        com.nanzhufeng.expensecapture.ui.home.AdaptiveHeaderForeground(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 10.dp, bottom = 18.dp)
        ) { ink ->
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides ink) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp), content = content)
            }
        }
    }
}

/** Shared circular header controls for ledger and chart pages. */
internal fun Modifier.materialHeaderActionCircle(ink: Color): Modifier =
    background(
        if (ink.luminance() > 0.5f) Color.Black.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.60f),
        CircleShape
    ).border(1.dp, ink.copy(alpha = 0.10f), CircleShape)
