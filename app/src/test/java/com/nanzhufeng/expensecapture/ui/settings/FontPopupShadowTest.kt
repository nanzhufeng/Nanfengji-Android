package com.nanzhufeng.expensecapture.ui.settings

import android.app.Application
import android.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FontPopupShadowTest {
    @Test fun wideShadowFadesSmoothlyToTransparentEdgesOnEverySide() {
        val inset = 72
        val width = 256
        val height = 160
        val shadow = createFontPopupShadow(width, height, 18f, 36f, inset)
        fun alpha(x: Int, y: Int) = Color.alpha(shadow.getPixel(x, y))
        val midX = inset + width / 2
        val midY = inset + height / 2
        val profiles = listOf(
            (0..inset).map { alpha(inset - it, midY) },
            (0..inset).map { alpha(inset + width - 1 + it, midY) },
            (0..inset).map { alpha(midX, inset - it) },
            (0..inset).map { alpha(midX, inset + height - 1 + it) }
        )
        profiles.forEach { profile ->
            assertTrue("Shadow must extend softly beyond the old 36px band", profile[40] > 0)
            assertEquals("Window edge must be fully transparent", 0, profile.last())
            profile.zipWithNext().forEach { (inner, outer) ->
                assertTrue("Shadow opacity must fade outward", outer <= inner)
                assertTrue("No abrupt rectangular step in the falloff", inner - outer <= 8)
            }
        }
        assertEquals(0, alpha(0, 0))
        assertEquals(0, alpha(shadow.width - 1, shadow.height - 1))
        shadow.recycle()
    }
}
