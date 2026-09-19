package com.nanzhufeng.expensecapture.ui.common

import android.graphics.Path
import android.graphics.Rect
import android.graphics.Insets
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.view.DisplayCutout
import android.view.WindowInsets
import android.view.WindowManager
import android.view.WindowMetrics
import java.lang.reflect.Proxy
import com.nanzhufeng.expensecapture.feedback.islet.CutoutGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DynamicIslandCutoutTest {
    @Test fun `unfolded inner display centers island instead of following right camera`() {
        val geometry = CutoutGeometry.measure(displayContext(2248, 2480, Rect(2070, 28, 2138, 96)))
        assertEquals(1124, geometry.centerX)
        assertEquals(0, geometry.centerOffsetX)
        assertFalse("Centered content must not reserve an off-center camera slot", geometry.detected)
        assertEquals(68, geometry.top + geometry.height / 2)
    }

    @Test fun `outer display retains camera anchor and camera clearance`() {
        val geometry = CutoutGeometry.measure(displayContext(1140, 2616, Rect(536, 34, 604, 102)))
        assertEquals(570, geometry.centerX)
        assertTrue(geometry.detected)
        assertEquals(68, geometry.width)
    }

    @Test fun `compact off-center camera retains its existing position`() {
        val geometry = CutoutGeometry.measure(displayContext(1140, 2616, Rect(80, 34, 148, 102)))
        assertEquals(114, geometry.centerX)
        assertTrue(geometry.detected)
    }

    @Test fun `inner split-screen still centers on the full display not either app pane`() {
        val geometry = CutoutGeometry.measure(displayContext(2248, 2480, Rect(2070, 28, 2138, 96), paneWidth = 1124))
        assertEquals(2248, geometry.displayWidth)
        assertEquals(1124, geometry.centerX)
        assertFalse(geometry.detected)
    }

    @Test fun `rotated inner display stays centered and folding restores camera anchoring`() {
        val expanded = CutoutGeometry.measure(displayContext(2480, 2248, Rect(2310, 28, 2378, 96)))
        assertEquals(1240, expanded.centerX)
        assertFalse(expanded.detected)
        val folded = CutoutGeometry.measure(displayContext(1140, 2616, Rect(536, 34, 604, 102)))
        assertEquals(570, folded.centerX)
        assertTrue(folded.detected)
    }

    private fun displayContext(width: Int, height: Int, hole: Rect, paneWidth: Int = width): Context {
        val base = RuntimeEnvironment.getApplication().createConfigurationContext(Configuration().apply { densityDpi = 442 })
        val insets = WindowInsets.Builder()
            .setInsetsIgnoringVisibility(WindowInsets.Type.statusBars(), Insets.of(0, 136, 0, 0))
            .setDisplayCutout(DisplayCutout(Insets.of(0, 136, 0, 0), null, hole, null, null)).build()
        val metrics = WindowMetrics(Rect(0, 0, width, height), insets)
        val paneMetrics = WindowMetrics(Rect(0, 0, paneWidth, height), insets)
        val manager = Proxy.newProxyInstance(WindowManager::class.java.classLoader, arrayOf(WindowManager::class.java)) { _, method, _ ->
            when (method.name) {
                "getCurrentWindowMetrics" -> paneMetrics
                "getMaximumWindowMetrics" -> metrics
                else -> error("Unexpected WindowManager call: ${method.name}")
            }
        }
        return object : ContextWrapper(base) {
            override fun getSystemService(name: String): Any? = if (name == WINDOW_SERVICE) manager else super.getSystemService(name)
        }
    }

    @Test fun `status bar avoidance bounds do not inflate the camera island`() {
        val actualHole = Path().apply { addCircle(540f, 68f, 34f, Path.Direction.CW) }
        val avoidance = Rect(480, 0, 625, 136)
        assertEquals(Rect(506, 34, 574, 102), CutoutGeometry.preciseTopRect(actualHole, avoidance))
        assertEquals(Rect(480, 0, 625, 136), avoidance)
    }

    @Test fun `absent or unrelated cutout path keeps the platform fallback`() {
        val fallback = Rect(480, 0, 625, 136)
        assertEquals(fallback, CutoutGeometry.preciseTopRect(null, fallback))
        val bottomHole = Path().apply { addCircle(540f, 2000f, 34f, Path.Direction.CW) }
        assertEquals(fallback, CutoutGeometry.preciseTopRect(bottomHole, fallback))
    }
}
