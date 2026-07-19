package com.nanzhufeng.expensecapture.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.nanzhufeng.expensecapture.ui.theme.AppSkinVisualRecipe

@Composable
fun AppSkinHeaderArtwork(
    recipe: AppSkinVisualRecipe,
    modifier: Modifier = Modifier
) {
    Image(
        painter = painterResource(recipe.headerArtworkRes),
        contentDescription = null,
        contentScale = ContentScale.FillBounds,
        modifier = modifier
            .fillMaxSize()
            .clearAndSetSemantics { }
    )
}
