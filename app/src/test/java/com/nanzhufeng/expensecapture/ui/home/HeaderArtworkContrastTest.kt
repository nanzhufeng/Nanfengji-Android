package com.nanzhufeng.expensecapture.ui.home

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class HeaderArtworkContrastTest {
    @Test fun lightAndDarkBackgroundsChooseOppositeInkWithoutAddingAScrim() {
        val bitmap = Bitmap.createBitmap(16, 8, Bitmap.Config.ARGB_8888)
        for (x in 0 until 16) for (y in 0 until 8) bitmap.setPixel(x, y,
            if (x < 8) android.graphics.Color.WHITE else android.graphics.Color.BLACK)
        val viewport = Rect(0f, 0f, 16f, 8f)
        assertEquals(Color.Black, headerInkForRegions(bitmap, viewport, listOf(Rect(0f, 0f, 6f, 8f)), Color.Black))
        assertEquals(Color.White, headerInkForRegions(bitmap, viewport, listOf(Rect(10f, 0f, 16f, 8f)), Color.White))
    }

    @Test fun centerCropAndRootPositionDetermineTheActuallyVisibleBackground() {
        val bitmap = Bitmap.createBitmap(16, 8, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(android.graphics.Color.BLACK)
        for (x in 0 until 4) for (y in 0 until 8) bitmap.setPixel(x, y, android.graphics.Color.WHITE)
        assertEquals(Color.Black, headerInkForRegions(bitmap, Rect(20f, 10f, 36f, 18f),
            listOf(Rect(20f, 10f, 23f, 18f)), Color.Black))
        assertEquals(Color.White, headerInkForRegions(bitmap, Rect(20f, 10f, 28f, 18f),
            listOf(Rect(20f, 10f, 23f, 18f)), Color.White))
    }

    @Test fun loadingAndToneWashUseTheRenderedCompositeRatherThanTheRawAsset() {
        val bitmap = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(android.graphics.Color.BLACK)
        val area = Rect(0f, 0f, 8f, 8f)
        assertEquals(Color.Black, headerInkForRegions(bitmap, area, listOf(area), Color.White, artworkAlpha = 0f))
        assertEquals(Color.Black, headerInkForRegions(bitmap, area, listOf(area), Color.Black,
            wash = Color.White.copy(alpha = 0.95f)))
        assertEquals(Color.Black, headerInkForRegions(null, Rect.Zero, emptyList(), Color.White))
    }
}
