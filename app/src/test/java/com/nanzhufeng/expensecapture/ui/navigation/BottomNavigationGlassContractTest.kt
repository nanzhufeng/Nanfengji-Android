package com.nanzhufeng.expensecapture.ui.navigation

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BottomNavigationGlassContractTest {
    @Test
    fun interactiveSurfacesStayBetweenNavigationGlassAndFormerOpaqueButtons() {
        assertTrue(BottomBarSelectionFoundationAlpha > BottomBarStableTopcoatAlpha)
        assertTrue(BottomBarSelectionFoundationAlpha < 0.94f)
        assertEquals(BottomBarSelectionFoundationAlpha, CenterOrbSurfaceAlpha, 0.0001f)
        assertTrue(CenterOrbEdgeShadeAlpha < 0.05f)
    }

    @Test
    fun mainNavigationFloatsOverFullHeightPageInsteadOfReservingAnOpaqueStrip() {
        val source = File("src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt").readText()
        val mainSurface = source
            .substringAfter("null -> run {")
            .substringBefore("fileOperationState?.let")

        assertTrue(source.contains("ExpenseCaptureTheme(skin = selectedSkin) {\n                AppSurfaceBackground"))
        assertTrue(mainSurface.contains("HazeState"))
        assertTrue(mainSurface.contains(".haze("))
        assertTrue(mainSurface.contains(".align(Alignment.BottomCenter)"))
        assertTrue(mainSurface.contains("val contentModifier = rootModifier"))
        assertFalse(mainSurface.contains("rootModifier.padding(bottom = 74.dp)"))
        assertFalse(mainSurface.contains("bottomBar = {"))
        assertFalse(mainSurface.contains("rootModifier.padding(innerPadding)"))
        assertTrue(source.contains("WindowInsetsCompat.Type.navigationBars()"))
        assertTrue(source.contains("BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE"))
    }

    @Test
    fun pageControlsKeepTheOldBottomGeometryWhileScrollableContentCanPassBehindGlass() {
        val navigation = File(
            "src/main/java/com/nanzhufeng/expensecapture/ui/navigation/MainBottomBar.kt"
        ).readText()
        val home = File("src/main/java/com/nanzhufeng/expensecapture/ui/home/HomeScreen.kt").readText()
        val ledger = File(
            "src/main/java/com/nanzhufeng/expensecapture/ui/capture/CapturePanelScreen.kt"
        ).readText()
        val reports = File(
            "src/main/java/com/nanzhufeng/expensecapture/ui/analytics/AnalyticsScreen.kt"
        ).readText()

        assertTrue(navigation.contains("MainBottomNavigationContentInset = 74.dp"))
        assertTrue(home.contains("bottom = MainBottomNavigationContentInset + 7.dp"))
        assertTrue(ledger.contains("contentPadding = PaddingValues(bottom = MainBottomNavigationContentInset + 58.dp)"))
        assertFalse(ledger.contains(".padding(top = 40.dp, bottom = MainBottomNavigationContentInset + 58.dp)"))
        assertTrue(ledger.contains(".align(Alignment.BottomCenter)"))
        assertTrue(ledger.contains(".padding(bottom = MainBottomNavigationContentInset + 1.dp)"))
        assertFalse(ledger.contains(".background(colors.background)"))
        assertTrue(reports.contains("bottom = MainBottomNavigationContentInset + 11.dp"))
        assertTrue(reports.contains("bottom = MainBottomNavigationContentInset + 58.dp"))
    }

    @Test
    fun ledgerAndReportsShareOneCompactAdaptiveGrayFilterPlate() {
        val filterControls = File(
            "src/main/java/com/nanzhufeng/expensecapture/ui/common/FilterControls.kt"
        ).readText()
        val ledger = File(
            "src/main/java/com/nanzhufeng/expensecapture/ui/capture/CapturePanelScreen.kt"
        ).readText()
        val reports = File(
            "src/main/java/com/nanzhufeng/expensecapture/ui/analytics/AnalyticsScreen.kt"
        ).readText()
        val filterBar = filterControls
            .substringAfter("fun FilterBar(")
            .substringBefore("@Composable\nfun FilterBarItem")

        assertTrue(ledger.contains("FilterBar("))
        assertTrue(reports.contains("FilterBar("))
        assertTrue(filterBar.contains("val plateShape = RoundedCornerShape(18.dp)"))
        assertTrue(filterBar.contains("filterBarPlate(colors.background, colors.textPrimary)"))
        assertTrue(filterBar.contains("Brush.verticalGradient"))
        assertTrue(filterBar.contains(".border("))
        assertTrue(filterBar.contains(".padding(horizontal = 7.dp, vertical = 4.dp)"))
        assertFalse(filterBar.contains("colors.surface.copy(alpha = 0.98f)"))
        assertFalse(filterBar.contains("RoundedCornerShape(22.dp)"))
    }

    @Test
    fun navigationMaterialBlursOnlyItsBackdropAndKeepsContentOpaque() {
        val source = File(
            "src/main/java/com/nanzhufeng/expensecapture/ui/navigation/MainBottomBar.kt"
        ).readText()

        assertTrue(source.contains("HazeState"))
        assertTrue(source.contains(".hazeChild("))
        assertTrue(source.contains("BottomBarGlassOverlay"))
        assertTrue(source.contains("glassSpecularRim"))
        assertTrue(source.contains("glassVolumeDepth"))
        assertTrue(source.contains("centerGap = CenterNotchRadius"))
        assertTrue(source.contains("glassCausticHighlights"))
        assertTrue(source.contains("centerOrbDepth"))
        assertTrue(source.contains("centerOrbSpecularVolume"))
        assertTrue(source.contains("BottomBarGlassTintAlpha"))
        assertTrue(source.contains("BottomBarStableColorAlpha"))
        assertTrue(source.contains("BottomBarStableTopcoatAlpha"))
        assertTrue(source.contains("BottomBarStableToneLift"))
        assertTrue(source.contains("BottomBarSelectionFoundationAlpha"))
        assertTrue(source.contains(".height(74.dp)"))
        assertTrue(source.contains(".offset(y = (-9).dp)"))
        assertTrue(source.contains("selectedNavGlassDepth"))
        assertTrue(source.contains("GlassRefractionDetailLayer"))
        assertFalse(source.contains(".padding(bottom = 8.dp)"))
        assertFalse(source.contains(".glassSpecularRim(CircleShape)"))
        assertFalse(source.contains(".alpha(").also { /* text and icons remain fully opaque */ })
    }

    @Test
    fun createOrbKeepsSettledGeometryColorAndNeverSamplesTheBackdrop() {
        val source = File(
            "src/main/java/com/nanzhufeng/expensecapture/ui/navigation/MainBottomBar.kt"
        ).readText()
        val createOrb = source
            .substringAfter(".align(Alignment.TopCenter)")
            .substringBefore("@Composable\nprivate fun BottomItem")

        assertTrue(createOrb.contains(".offset(y = (-9).dp)"))
        assertTrue(createOrb.contains(".size(CenterOrbDiameter)"))
        assertTrue(createOrb.contains(".background(centerOrbBackdrop(colors.background, colors.navSelected))"))
        assertTrue(createOrb.contains(".background(centerOrbFill(colors.navSelected))"))
        assertTrue(
            createOrb.indexOf(".background(centerOrbBackdrop(colors.background, colors.navSelected))") <
                createOrb.indexOf(".background(centerOrbFill(colors.navSelected))")
        )
        assertTrue(createOrb.contains(".centerOrbDepth()"))
        assertTrue(createOrb.contains(".centerOrbSpecularVolume()"))
        assertTrue(createOrb.indexOf(".clip(CircleShape)") < createOrb.indexOf(".clickable(onClick = onCreate)"))
        assertFalse(createOrb.contains(".shadow("))
        assertTrue(source.contains("CenterNotchRadius = 27.25.dp"))
        assertTrue(source.contains("CenterOrbDiameter = 58.dp"))
        assertFalse(createOrb.contains(".hazeChild("))
        assertFalse(createOrb.contains(".liquidGlassRefraction("))
        assertFalse(createOrb.contains(".glassSpecularRim("))
    }

    @Test
    fun glassKeepsSkinBiasWhileRefractionRemainsStrongerThanBlur() {
        val source = File(
            "src/main/java/com/nanzhufeng/expensecapture/ui/navigation/MainBottomBar.kt"
        ).readText()

        assertTrue(source.contains("BottomBarGlassOverlay(colors.navContainer)"))
        assertTrue(source.contains("tint = colors.navContainer.copy(alpha = BottomBarGlassTintAlpha)"))
        assertTrue(source.contains("refractionStrength = 24.dp"))
        assertTrue(source.contains("BottomBarFrostBlurRadius = 19.20f"))
        assertTrue(source.contains("blurRadius = BottomBarFrostBlurRadius.dp"))
        assertTrue(source.contains("refractionStrength = 40.dp"))
        assertTrue(source.contains("blurRadius = 1.40.dp"))
        assertTrue(source.contains("glassVolumeDepth"))
        assertTrue(source.contains("glassOpticalBody"))
        assertTrue(source.contains("glassCausticHighlights"))
        assertTrue(source.contains("BottomBarEdgeShadeAlpha = 0.11f"))
        assertTrue(source.contains("BottomBarGlassTintAlpha = 0.48f"))
        assertTrue(source.contains("BottomBarStableColorAlpha = 0.38f"))
        assertTrue(source.contains("BottomBarStableTopcoatAlpha = 0.78f"))
        assertTrue(source.contains("BottomBarStableToneLift = 0.34f"))
        assertTrue(source.contains("BottomBarSelectionFoundationAlpha = 0.86f"))
        assertTrue(source.contains("CenterOrbSurfaceAlpha = 0.86f"))
    }

    @Test
    fun navigationColorFoundationIsStableAcrossAllFourPages() {
        val source = File(
            "src/main/java/com/nanzhufeng/expensecapture/ui/navigation/MainBottomBar.kt"
        ).readText()
        val backgroundLayer = source
            .substringAfter("private fun GlassBackgroundLayer(")
            .substringBefore("private fun GlassRefractionDetailLayer(")

        assertTrue(source.contains("BottomBarGlassOverlay(colors.navContainer)"))
        assertTrue(source.contains("tint = colors.navContainer.copy(alpha = BottomBarGlassTintAlpha)"))
        assertTrue(source.contains("GlassStableColorLayer("))
        assertTrue(source.contains("navColor = colors.navContainer"))
        assertTrue(source.contains("lerp(navColor, Color.White, BottomBarStableToneLift)"))
        assertTrue(backgroundLayer.contains("background(overlay)"))
        assertFalse(backgroundLayer.contains("selectedTab"))
        assertFalse(backgroundLayer.contains("selectedIndex"))
    }

    @Test
    fun createOrbUsesClippedSoftLightInsteadOfACompleteOutline() {
        val source = File(
            "src/main/java/com/nanzhufeng/expensecapture/ui/navigation/MainBottomBar.kt"
        ).readText()
        val orbMaterial = source
            .substringAfter("private fun Modifier.centerOrbDepth()")
            .substringBefore("internal fun bottomBarHorizontalInsetFor")

        assertTrue(orbMaterial.contains("private fun Modifier.centerOrbSpecularVolume()"))
        assertFalse(orbMaterial.contains("drawCircle(color = Color.Black"))
        assertTrue(source.contains("CenterOrbHighlightPeakAlpha = 0.50f"))
        assertTrue(source.contains("CenterOrbEdgeShadeAlpha = 0.045f"))
        assertTrue(orbMaterial.contains("CenterOrbHighlightPeakAlpha"))
        assertTrue(orbMaterial.contains("CenterOrbEdgeShadeAlpha"))
        assertTrue(orbMaterial.contains("0.64f to Color.Black.copy(alpha = 0.006f)"))
        assertTrue(orbMaterial.contains("0.76f to Color.Black.copy(alpha = 0.014f)"))
        assertTrue(orbMaterial.contains("0.88f to Color.Black.copy(alpha = 0.026f)"))
        assertTrue(orbMaterial.contains("0.95f to Color.Black.copy(alpha = 0.036f)"))
        assertTrue(orbMaterial.contains("AndroidSweepGradient"))
        assertTrue(orbMaterial.contains("orbGlowPaint"))
        assertTrue(orbMaterial.contains("BlurMaskFilter"))
        assertTrue(orbMaterial.contains("200f,\n                110f"))
        assertFalse(orbMaterial.contains("color = Color.White.copy(alpha = 0.055f)"))
        assertFalse(orbMaterial.contains("color = Color.White.copy(alpha = 0.10f)"))
        assertFalse(orbMaterial.contains("drawArc("))
    }

    @Test
    fun highlightsFadeThroughBroadLowAlphaLayersInsteadOfHardBrightStrokes() {
        val source = File(
            "src/main/java/com/nanzhufeng/expensecapture/ui/navigation/MainBottomBar.kt"
        ).readText()
        val highlights = source
            .substringAfter("private fun Modifier.glassSpecularRim(")
            .substringBefore("@Composable\nprivate fun GlassBackgroundLayer(")

        assertTrue(source.contains("BottomBarHighlightPeakAlpha = 0.82f"))
        assertTrue(highlights.contains("rimGlowBrush"))
        assertTrue(highlights.contains("leftHighlightBlurPaint"))
        assertTrue(highlights.contains("rightHighlightBlurPaint"))
        assertTrue(highlights.contains("leftCoreBrush"))
        assertTrue(highlights.contains("rightCoreBrush"))
        assertTrue(highlights.contains("startX = leftCoreStartX"))
        assertTrue(highlights.contains("endX = leftCoreEndX"))
        assertTrue(highlights.contains("startX = rightCoreStartX"))
        assertTrue(highlights.contains("endX = rightCoreEndX"))
        assertTrue(highlights.contains("leftCoreHighlight"))
        assertTrue(highlights.contains("rightCoreHighlight"))
        assertTrue(highlights.contains("topGlintBlurPaint"))
        assertTrue(highlights.contains("topGlintStartX"))
        assertTrue(highlights.contains("endX = topGlintEndX"))
        assertTrue(highlights.contains("AndroidLinearGradient"))
        assertTrue(highlights.contains("BlurMaskFilter"))
        assertTrue(highlights.contains("drawIntoCanvas"))
        assertTrue(highlights.contains("innerBevelHalo"))
        assertTrue(highlights.contains("innerBevelCore"))
        assertTrue(highlights.contains("Color.White.copy(alpha = 0.14f)"))
        assertTrue(highlights.contains("0f to Color.Transparent"))
        assertTrue(highlights.contains("1f to Color.Transparent"))
        assertTrue(highlights.contains("StrokeCap.Round"))
        assertTrue(source.contains("0.12f to lerp(navColor, Color.White, 0.08f).copy(alpha = 0.42f)"))
        assertTrue(source.contains("0.13f to Color.White.copy(alpha = 0.43f)"))
        assertFalse(highlights.contains("drawPath(topGlint, Color.White.copy(alpha = 0.44f)"))
        assertFalse(highlights.contains("val highlightCore = Brush.horizontalGradient"))
    }

    @Test
    fun selectedTabUsesOnePositionIndependentGlassFoundation() {
        val source = File(
            "src/main/java/com/nanzhufeng/expensecapture/ui/navigation/MainBottomBar.kt"
        ).readText()
        val bottomItem = source
            .substringAfter("private fun BottomItem(")

        assertTrue(source.contains("private fun selectedGlassFoundation(navColor: Color, selectedColor: Color)"))
        assertTrue(bottomItem.contains("selectedGlassFoundation("))
        assertTrue(bottomItem.contains("navColor = colors.navContainer"))
        assertTrue(bottomItem.contains("selectedColor = colors.navSelected"))
        assertTrue(bottomItem.indexOf("selectedGlassFoundation(") < bottomItem.indexOf("selectedGlassOverlay("))
        assertFalse(bottomItem.contains("selectedTab == MainTab.LEDGER"))
    }

    @Test
    fun glassRefractionDisplacesOnlyTheBackgroundLayerAndHasAnOlderAndroidFallback() {
        val effect = File(
            "src/main/java/com/nanzhufeng/expensecapture/ui/common/LiquidGlassRefraction.kt"
        ).readText()
        val navigation = File(
            "src/main/java/com/nanzhufeng/expensecapture/ui/navigation/MainBottomBar.kt"
        ).readText()

        assertTrue(effect.contains("RuntimeShader"))
        assertTrue(effect.contains("horizontalLensProfile"))
        assertTrue(effect.contains("verticalLensProfile"))
        assertTrue(effect.contains("edgeBand"))
        assertTrue(effect.contains("displacement"))
        assertTrue(effect.contains("centerMagnification"))
        assertTrue(effect.contains("lensRipple"))
        assertTrue(effect.contains("Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU"))
        assertTrue(navigation.contains("liquidGlassRefraction"))
        assertTrue(navigation.contains("CenterNotchedPillShape"))
        assertTrue(navigation.contains("GlassBackgroundLayer"))
        val backdropLayer = navigation
            .substringAfter("private fun GlassBackgroundLayer(")
            .substringBefore("private fun GlassRefractionDetailLayer(")
        assertTrue(backdropLayer.indexOf(".clip(shape)") < backdropLayer.indexOf(".liquidGlassRefraction("))
    }
}
