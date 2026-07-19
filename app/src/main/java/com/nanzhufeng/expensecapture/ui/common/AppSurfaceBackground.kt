package com.nanzhufeng.expensecapture.ui.common

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.nanzhufeng.expensecapture.R
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens

object AppSurfaceStyle {
    const val watermarkAlpha = 0.04f
}

@Composable
fun AppSurfaceBackground(
    showWatermark: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = LocalAppSkinTokens.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        if (showWatermark) {
            Image(
                painter = painterResource(R.mipmap.ic_launcher),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 28.dp, y = 88.dp)
                    .size(208.dp)
                    .alpha(colors.backgroundDecorationAlpha)
            )
        }
        content()
    }
}
