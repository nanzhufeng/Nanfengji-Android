package com.nanzhufeng.expensecapture.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens
import com.nanzhufeng.expensecapture.ui.theme.forMutedPageBackground

object AppSurfaceStyle {
    const val topSolidStop = 0.06f
    const val transitionStartStop = 0.16f
    const val transitionMiddleStop = 0.29f
    const val transitionEndStop = 0.46f
    const val watermarkRotationDegrees = -18f
}

@Composable
fun AppSurfaceBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = LocalAppSkinTokens.current.forMutedPageBackground()
    val upperTransition = lerp(colors.backgroundTop, colors.background, 0.28f)
    val middleTransition = lerp(colors.backgroundTop, colors.background, 0.70f)
    val lowerTransition = lerp(colors.backgroundTop, colors.background, 0.94f)
    val watermarkHighlight = lerp(colors.backgroundWatermark, Color.White, 0.18f)
    // Even the dimmest stroke remains lighter than the top surface. A watermark may
    // recede through opacity, but it must never turn into dark lettering on dark skin.
    val watermarkLowlight = lerp(colors.backgroundTop, Color.White, 0.32f)
    val watermarkBrush = Brush.linearGradient(
        colorStops = arrayOf(
            0f to watermarkLowlight.copy(alpha = colors.backgroundWatermarkAlpha * 0.58f),
            0.20f to colors.backgroundWatermark.copy(alpha = colors.backgroundWatermarkAlpha * 0.82f),
            0.42f to watermarkHighlight.copy(alpha = colors.backgroundWatermarkAlpha),
            0.68f to colors.backgroundWatermark.copy(alpha = colors.backgroundWatermarkAlpha * 0.90f),
            1f to watermarkLowlight.copy(alpha = colors.backgroundWatermarkAlpha * 0.62f)
        ),
        start = Offset.Zero,
        end = Offset(920f, 360f)
    )
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0f to colors.backgroundTop,
                        AppSurfaceStyle.topSolidStop to colors.backgroundTop,
                        AppSurfaceStyle.transitionStartStop to upperTransition,
                        AppSurfaceStyle.transitionMiddleStop to middleTransition,
                        AppSurfaceStyle.transitionEndStop to lowerTransition,
                        1f to colors.background
                    )
                )
            )
    ) {
        Text(
            text = "南烛枫",
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = 24.dp)
                .wrapContentSize(unbounded = true)
                .rotate(AppSurfaceStyle.watermarkRotationDegrees),
            style = MaterialTheme.typography.headlineLarge.copy(
                brush = watermarkBrush,
                fontSize = 160.sp,
                letterSpacing = 4.sp,
                fontWeight = FontWeight.ExtraBold
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Visible
        )
        content()
    }
}
