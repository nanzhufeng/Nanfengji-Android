package com.nanzhufeng.expensecapture.ui.analytics

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalyticsSkinCoverageContractTest {
    private val analytics = source("AnalyticsScreen.kt")
    private val charts = source("SimpleCharts.kt")

    @Test
    fun analyticsAndChartsConsumeCurrentSkinTokens() {
        assertTrue(analytics.contains("LocalAppSkinTokens.current"))
        assertTrue(charts.contains("LocalAppSkinTokens.current"))
        assertTrue(charts.contains("colors.chartPalette"))
    }

    @Test
    fun chartsUseTheSkinPaletteInsteadOfOwningAFixedPalette() {
        assertFalse(charts.contains("private val PiePalette"))
        assertFalse(charts.contains("private val ChartColors"))
        assertTrue(charts.contains("chartPalette[index % chartPalette.size]"))
        assertTrue(charts.contains("lerp(color, Color.White"))
        assertTrue(charts.contains("lerp(color, Color.Black"))
        assertFalse(charts.contains("Color(0x"))
    }

    @Test
    fun analyticsFamilyDoesNotReadLegacyStructuralColors() {
        val forbidden = listOf(
            "SuishoujiColors.Background",
            "SuishoujiColors.Surface",
            "SuishoujiColors.Glass",
            "SuishoujiColors.GlassStrong",
            "SuishoujiColors.TextPrimary",
            "SuishoujiColors.TextSecondary",
            "SuishoujiColors.WarmLine",
            "SuishoujiColors.CardDepth",
            "SuishoujiColors.ModalSurface"
        )
        listOf(analytics, charts).forEach { source ->
            forbidden.forEach { legacy -> assertFalse("分析页面族不得继续消费 $legacy", source.contains(legacy)) }
        }
    }

    @Test
    fun analyticsModalAndDateDialogUseSharedSkinAwareSurfaces() {
        assertTrue(analytics.contains("containerColor = colors.modalSurface"))
        assertTrue(analytics.contains("showAppDatePicker("))
        assertTrue(analytics.contains("appDatePickerColors()"))
        assertFalse(analytics.contains("showWhiteDatePicker("))
    }

    private fun source(fileName: String): String = File(
        "src/main/java/com/nanzhufeng/expensecapture/ui/analytics/$fileName"
    ).readText()
}
