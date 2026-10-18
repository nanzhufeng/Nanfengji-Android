package com.nanzhufeng.expensecapture.ui.home

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.nanzhufeng.expensecapture.ui.theme.AppSkinVisualRecipe
import kotlinx.coroutines.CancellationException

private val headerArtworkBitmaps = HeaderArtworkCache<Bitmap>(
    maxBytes = 16 * 1024 * 1024,
    byteSize = { it.allocationByteCount }
)

@Composable
fun AppSkinHeaderArtwork(
    recipe: AppSkinVisualRecipe,
    modifier: Modifier = Modifier,
    alignment: Alignment = Alignment.Center,
    trackHeaderContrast: Boolean = false
) {
    val resources = LocalContext.current.applicationContext.resources
    val resourceId = recipe.headerArtworkRes
    // A new resource owns a new state: a late old decode can never display the wrong skin.
    val bitmapState = remember(resourceId) { mutableStateOf(headerArtworkBitmaps.cached(resourceId)) }
    LaunchedEffect(resourceId, resources) {
        try {
            bitmapState.value = headerArtworkBitmaps.load(resourceId) {
                checkNotNull(BitmapFactory.decodeResource(resources, resourceId, BitmapFactory.Options().apply {
                    inScaled = false // These bundled resources are drawable-nodpi.
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                })).also { it.prepareToDraw() }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.w("HeaderArtwork", "Unable to decode bundled artwork $resourceId", error)
        }
    }
    val image = remember(bitmapState.value) { bitmapState.value?.asImageBitmap() }
    val artworkAlpha by animateFloatAsState(
        targetValue = if (image == null) 0f else 1f,
        animationSpec = tween(160),
        label = "header-artwork-load"
    )
    val contrast = LocalHeaderArtworkContrast.current
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val screenWidth = LocalView.current.width
    val statusBarHeight = WindowInsets.statusBars.getTop(LocalDensity.current)
    LaunchedEffect(trackHeaderContrast, bitmapState.value, bounds, artworkAlpha, statusBarHeight) {
        // Ignore offscreen outgoing/incoming roots until their artwork covers the viewport.
        if (trackHeaderContrast && !bounds.isEmpty && bounds.left <= 1f && bounds.right >= screenWidth - 1f) {
            contrast?.publish(bitmapState.value, bounds, artworkAlpha,
                recipe.headerToneWashColor.copy(alpha = recipe.headerToneWashAlpha), recipe.headerTextScrimColor, statusBarHeight)
        }
    }
    Box(modifier = modifier.fillMaxSize().onGloballyPositioned { bounds = it.boundsInRoot() }
        .background(recipe.headerTextScrimColor).clearAndSetSemantics { }) {
        if (image != null) Image(
            bitmap = image,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = alignment,
            modifier = Modifier.fillMaxSize().graphicsLayer { alpha = artworkAlpha }
        )
        if (recipe.headerToneWashAlpha > 0f) {
            Box(Modifier.fillMaxSize().background(recipe.headerToneWashColor.copy(alpha = recipe.headerToneWashAlpha)))
        }
    }
}
