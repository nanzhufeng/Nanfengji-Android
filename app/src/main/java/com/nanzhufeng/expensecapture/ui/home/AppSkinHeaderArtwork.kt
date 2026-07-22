package com.nanzhufeng.expensecapture.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.nanzhufeng.expensecapture.ui.theme.AppSkinVisualRecipe

@Composable
fun AppSkinHeaderArtwork(
    recipe: AppSkinVisualRecipe,
    modifier: Modifier = Modifier,
    alignment: Alignment = Alignment.Center
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .clearAndSetSemantics { }
    ) {
        Image(
            painter = painterResource(recipe.headerArtworkRes),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = alignment,
            modifier = Modifier.fillMaxSize()
        )
        if (recipe.headerToneWashAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        recipe.headerToneWashColor.copy(alpha = recipe.headerToneWashAlpha)
                    )
            )
        }
    }
}
