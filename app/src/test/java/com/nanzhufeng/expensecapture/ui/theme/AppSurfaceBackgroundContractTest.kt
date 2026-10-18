package com.nanzhufeng.expensecapture.ui.theme

import androidx.compose.ui.graphics.luminance
import com.nanzhufeng.expensecapture.ui.common.AppSurfaceStyle
import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSurfaceBackgroundContractTest {
    @Test
    fun everySkinOwnsAReadableDarkToLightPageBackground() {
        AppSkin.entries.filterNot { it.tokens.isDark }.forEach { skin ->
            val tokens = skin.tokens
            assertTrue(
                "${skin.id} 顶部背景必须明显深于页面灰白底",
                tokens.background.luminance() - tokens.backgroundTop.luminance() >= 0.15f
            )
            assertTrue(
                "${skin.id} 顶部背景不能暗成正文重色面",
                tokens.backgroundTop.luminance() - tokens.heavySurface.luminance() >= 0.22f
            )
            assertTrue(
                "${skin.id} 姓名水印必须明确亮于顶部背景",
                tokens.backgroundWatermark.luminance() - tokens.backgroundTop.luminance() in 0.18f..0.42f
            )
            assertTrue(
                "${skin.id} 姓名水印必须可见但仍属于背景层",
                tokens.backgroundWatermarkAlpha in 0.30f..0.38f
            )
        }
    }

    @Test
    fun appShellOwnsTheGradientAndNameWatermarkForEveryPage() {
        val background = source("ui/common/AppSurfaceBackground.kt")
        val activity = source("MainActivity.kt")

        assertTrue(background.contains("Brush.verticalGradient"))
        assertTrue(background.contains("colors.backgroundTop"))
        assertTrue(background.contains("colors.background"))
        assertTrue(background.contains("text = \"南烛枫\""))
        assertTrue(background.contains("colors.backgroundWatermark"))
        assertTrue(background.contains("Alignment.TopCenter"))
        assertTrue(background.contains(".rotate(AppSurfaceStyle.watermarkRotationDegrees)"))
        assertTrue(background.contains("fontSize = 160.sp"))
        assertTrue(background.contains("letterSpacing = 4.sp"))
        assertTrue(background.contains("fontWeight = FontWeight.ExtraBold"))
        assertTrue(background.contains("val watermarkBrush = Brush.linearGradient"))
        assertTrue(background.contains(".offset(y = 24.dp)"))
        assertTrue(background.contains("wrapContentSize(unbounded = true)"))
        assertTrue(background.contains("watermarkLowlight = lerp(colors.backgroundTop, Color.White, 0.32f)"))
        assertFalse(background.contains("maxHeight * 0.15f"))
        assertTrue(AppSurfaceStyle.topSolidStop <= 0.08f)
        assertTrue(AppSurfaceStyle.transitionEndStop <= 0.46f)
        assertFalse(background.contains("R.mipmap.ic_launcher"))
        assertFalse(background.contains("showWatermark"))
        assertTrue(Regex("""ExpenseCaptureTheme\(\s*skin = selectedSkin,\s*fontSize = selectedFontSize,[\s\S]*?\) \{\s*AppSurfaceBackground""").containsMatchIn(activity))
        assertTrue(Regex("""AppSurfaceBackground\s*\{""").findAll(activity).count() == 1)
    }

    @Test
    fun mainPageRootsDoNotCoverTheSharedGradientWithOpaqueGray() {
        listOf(
            "ui/capture/CapturePanelScreen.kt",
            "ui/analytics/AnalyticsScreen.kt",
            "ui/settings/SettingsScreen.kt",
            "ui/capture/review/CaptureReviewScreen.kt",
            "ui/settings/ImageImportReviewScreen.kt",
            "ui/settings/BackupRestoreScreen.kt",
            "ui/importexport/ImportExportScreen.kt"
        ).forEach { path ->
            assertFalse("$path 不得重新覆盖共享页面渐变", source(path).contains(".background(colors.background)"))
        }
        val editor = source("ui/capture/ExpenseEditScreen.kt")
        val root = editor.substringAfter("BoxWithConstraints(").substringBefore(") {")
        assertFalse("记一笔根页面不得覆盖共享页面渐变", root.contains(".background(colors.entryBackground)"))
    }

    private fun source(relativePath: String): String = File(
        "src/main/java/com/nanzhufeng/expensecapture/$relativePath"
    ).readText()
}
