package com.nanzhufeng.expensecapture.ui.settings

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.nanzhufeng.expensecapture.ui.theme.AppSkin
import com.nanzhufeng.expensecapture.ui.theme.ExpenseCaptureTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, qualifiers = "w412dp-h915dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ExportPanelSkinRenderingTest {
    @get:Rule val compose = createComposeRule()

    @Test fun darkPanelAndUnselectedChoicesRemainReadableWhileExportRoutingAndBusyStateStayIntact() {
        val selectedSkin = mutableStateOf(AppSkin.MIDNIGHT_SLATE)
        val busy = mutableStateOf<String?>(null)
        lateinit var rootView: android.view.View
        var xlsxCalls = 0
        compose.setContent {
            ExpenseCaptureTheme(selectedSkin.value) {
                rootView = LocalView.current
                Box(Modifier.width(412.dp).background(selectedSkin.value.tokens.background).padding(16.dp).testTag("export-host")) {
                    ExportActionsPanel(onExportCsv = { error("应选择XLSX") }, onExportXlsx = { xlsxCalls++ },
                        onExportImage = { error("应选择XLSX") }, operationProgressMessage = busy.value)
                }
            }
        }
        fun capture(node: SemanticsNodeInteraction): androidx.compose.ui.graphics.ImageBitmap {
            val bounds = node.fetchSemanticsNode().boundsInWindow
            lateinit var bitmap: android.graphics.Bitmap
            compose.runOnIdle {
                val all = android.graphics.Bitmap.createBitmap(rootView.width, rootView.height, android.graphics.Bitmap.Config.ARGB_8888)
                rootView.draw(android.graphics.Canvas(all))
                val location = IntArray(2); rootView.getLocationInWindow(location)
                bitmap = android.graphics.Bitmap.createBitmap(all, (bounds.left - location[0]).toInt(),
                    (bounds.top - location[1]).toInt(), bounds.width.toInt(), bounds.height.toInt())
            }
            return bitmap.asImageBitmap()
        }
        val image = capture(compose.onNodeWithTag("export-host"))
        val pixels = image.toPixelMap()
        var bright = 0
        for (y in 0 until pixels.height) for (x in 0 until pixels.width) if (pixels[x, y].luminance() > .8f) bright++
        assertTrue("暗色导出面板出现大面积白底", bright.toFloat() / (pixels.width * pixels.height) < .1f)
        listOf("本月", "今年", "自定义", "XLSX", "图片").forEach { label ->
            val text = capture(compose.onNodeWithText(label)).toPixelMap()
            var lightest = 0f
            var darkest = 1f
            for (y in 0 until text.height) for (x in 0 until text.width) {
                val light = text[x, y].luminance(); lightest = maxOf(lightest, light); darkest = minOf(darkest, light)
            }
            assertTrue("$label 在深底上不可读", (lightest + .05f) / (darkest + .05f) >= 4.5f)
        }
        System.getenv("NANFENGJI_VISUAL_EVIDENCE_DIR")?.let { directory ->
            val file = File(directory, "dark-export-panel.png"); file.parentFile.mkdirs()
            file.outputStream().use { image.asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        compose.onNodeWithText("XLSX").performClick()
        compose.onNodeWithText("导出", useUnmergedTree = true).performClick()
        compose.runOnIdle { assertEquals(1, xlsxCalls); busy.value = "正在保存" }
        compose.onNodeWithText("正在处理…").assertIsNotEnabled()
        compose.runOnIdle { busy.value = null; selectedSkin.value = AppSkin.CHARCOAL_RELIEF }
        compose.onNodeWithText("CSV").performClick()
        val lightImage = capture(compose.onNodeWithTag("export-host"))
        val lightPixels = lightImage.toPixelMap()
        var white = 0
        for (y in 0 until lightPixels.height) for (x in 0 until lightPixels.width) if (lightPixels[x, y].luminance() > .9f) white++
        assertTrue("浅色导出白卡发生变化", white.toFloat() / (lightPixels.width * lightPixels.height) > .5f)
        System.getenv("NANFENGJI_VISUAL_EVIDENCE_DIR")?.let { directory ->
            File(directory, "light-export-panel.png").outputStream().use {
                lightImage.asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }
        }
    }
}
