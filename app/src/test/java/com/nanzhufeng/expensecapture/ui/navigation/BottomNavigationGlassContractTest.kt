package com.nanzhufeng.expensecapture.ui.navigation

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BottomNavigationGlassContractTest {
    @Test
    fun createActionUsesAnExactCircleAndTheWholeNavigationRegionOwnsBlankInput() {
        assertTrue(isCenterActionHit(29f, 29f, 58f, 58f))
        assertTrue(isCenterActionHit(29f, 1f, 58f, 58f))
        assertFalse(isCenterActionHit(0f, 0f, 58f, 58f))
        assertFalse(isCenterActionHit(57f, 57f, 58f, 58f))

        val source = File(
            "src/main/java/com/nanzhufeng/expensecapture/ui/navigation/MainBottomBar.kt"
        ).readText()
        val navigation = source
            .substringAfter("internal fun MainBottomBar(")
            .substringBefore("@Composable\nprivate fun BottomItem")
        val tabRow = navigation.indexOf("Row(")
        val createAction = navigation.indexOf(".exactCircularCreateAction(onCreate)")
        val systemIsolation = navigation.indexOf(".zIndex(0f)")
        val navigationContent = navigation.indexOf(".zIndex(1f)")

        assertEquals(4, "NavigationBlankSpace()".toRegex().findAll(navigation).count())
        assertTrue(source.contains(".weight(1f)"))
        assertTrue(source.contains(".fillMaxHeight()"))
        assertTrue(source.contains("detectTapGestures(onTap = {})"))
        assertEquals(
            1,
            ".consumeBottomNavigationBlankInput()".toRegex(RegexOption.LITERAL)
                .findAll(navigation)
                .count()
        )
        assertTrue(
            navigation.contains(
                ".fillMaxSize()\n                .zIndex(0f)\n                .consumeBottomNavigationBlankInput()"
            )
        )
        assertFalse(
            navigation.contains(
                ".size(CenterOrbDiameter)\n                            .consumeBottomNavigationBlankInput()"
            )
        )
        assertFalse(
            source.substringAfter("private fun RowScope.NavigationBlankSpace()")
                .substringBefore("private fun Modifier.exactCircularCreateAction")
                .contains(".consumeBottomNavigationBlankInput()")
        )
        assertTrue(createAction > tabRow)
        assertTrue(systemIsolation >= 0)
        assertTrue(systemIsolation < navigationContent)
        assertTrue(navigationContent < tabRow)
        assertFalse(navigation.contains("Arrangement.SpaceBetween"))
        assertFalse(navigation.contains(".clickable(onClick = onCreate)"))
    }

    @Test
    fun interactiveSurfacesStayBetweenNavigationGlassAndFormerOpaqueButtons() {
        assertTrue(BottomBarSelectionFoundationAlpha < BottomBarStableTopcoatAlpha)
        assertEquals(0.62f, BottomBarSelectionFoundationAlpha, 0.0001f)
        assertTrue(CenterOrbSurfaceAlpha > BottomBarSelectionFoundationAlpha)
        assertTrue(CenterOrbEdgeShadeAlpha < 0.05f)
        assertEquals(8f, CenterNotchCenterY.value, 0.0001f)
        assertTrue(CenterOrbDiameter / 2f > CenterNotchRadius)
    }

    @Test
    fun mainNavigationFloatsOverFullHeightPageWithoutTurningHomeSwipeIntoBarReveal() {
        val source = File("src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt").readText()
        val gesturePolicy = File(
            "src/main/java/com/nanzhufeng/expensecapture/ui/navigation/SystemGestureNavigationPolicy.kt"
        ).readText()
        val mainSurface = source
            .substringAfter("null -> run {")
            .substringBefore("fileOperationState?.let")

        assertTrue(source.contains("ExpenseCaptureTheme(skin = selectedSkin, fontSize = selectedFontSize) {\n                AppSurfaceBackground"))
        assertTrue(mainSurface.contains("HazeState"))
        assertTrue(mainSurface.contains(".haze("))
        assertTrue(mainSurface.contains(".align(Alignment.BottomCenter)"))
        assertTrue(source.contains("val modalContentModifier = rootModifier.modalBackdropContentLayer()"))
        assertTrue(mainSurface.contains("val contentModifier = modalContentModifier"))
        assertFalse(mainSurface.contains("rootModifier.padding(bottom = 74.dp)"))
        assertFalse(mainSurface.contains("bottomBar = {"))
        assertFalse(mainSurface.contains("rootModifier.padding(innerPadding)"))
        assertTrue(source.contains("SystemGestureNavigationPolicy.apply(window)"))
        assertFalse(source.contains("hide(WindowInsetsCompat.Type.navigationBars())"))
        assertFalse(source.contains("BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE"))
        assertTrue(gesturePolicy.contains("show(WindowInsetsCompat.Type.navigationBars())"))
        assertTrue(gesturePolicy.contains("BEHAVIOR_DEFAULT"))
        assertTrue(gesturePolicy.contains("navigationBarColor = Color.TRANSPARENT"))
        assertTrue(gesturePolicy.contains("isNavigationBarContrastEnforced = false"))
    }

    @Test
    fun systemGesturePolicyMustNotMoveTheEstablishedBottomNavigationGeometry() {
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

        val settings = File(
            "src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt"
        ).readText()

        assertTrue(navigation.contains("BottomBarContainerHeight = 74.dp"))
        assertTrue(navigation.contains("MainBottomNavigationContentInset = BottomBarContainerHeight"))
        assertTrue(navigation.contains(".height(BottomBarContainerHeight)"))
        assertFalse(navigation.contains("windowInsetsPadding"))
        assertFalse(navigation.contains("mainBottomNavigationSafeInset"))
        assertTrue(
            navigation.contains(
                ".fillMaxSize()\n                .zIndex(0f)\n                .consumeBottomNavigationBlankInput()"
            )
        )
        assertFalse(navigation.contains("navigationBarsPadding()"))
        assertTrue(home.contains("PaddingValues(bottom = MainBottomNavigationContentInset + 7.dp)"))
        assertTrue(ledger.contains("contentPadding = PaddingValues(bottom = MainBottomNavigationContentInset + 58.dp)"))
        assertTrue(ledger.contains(".align(Alignment.BottomCenter)"))
        assertTrue(ledger.contains(".padding(bottom = MainBottomFilterBarBottomInset)"))
        assertFalse(ledger.contains(".background(colors.background)"))
        assertTrue(reports.contains(".padding(bottom = MainBottomFilterBarBottomInset)"))
        assertTrue(reports.contains("bottom = MainBottomNavigationContentInset + 58.dp"))
        assertTrue(settings.contains("contentPadding = PaddingValues(bottom = SettingsBottomContentInset)"))
        assertTrue(settings.contains("SettingsBottomContentInset = MainBottomNavigationContentInset + 38.dp"))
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
        val navigation = File(
            "src/main/java/com/nanzhufeng/expensecapture/ui/navigation/MainBottomBar.kt"
        ).readText()
        val filterBar = filterControls
            .substringAfter("fun FilterBar(")
            .substringBefore("@Composable\nfun FilterBarItem")

        assertTrue(ledger.contains("FilterBar("))
        assertTrue(reports.contains("FilterBar("))
        assertTrue(filterBar.contains("val plateShape = RoundedCornerShape(18.dp)"))
        assertTrue(filterBar.contains("filterBarPlate(colors.background, colors.textPrimary)"))
        assertTrue(filterBar.contains("Brush.verticalGradient"))
        assertFalse(filterBar.contains(".border("))
        assertFalse(filterControls.contains("background.copy(alpha = 0f)"))
        assertFalse(filterControls.contains("Color.Transparent"))
        assertTrue(filterControls.contains("1f to lerp(background, textPrimary, 0.042f)"))
        assertTrue(filterBar.contains("bottom = FilterBarPlateBottomPadding"))
        assertFalse(filterBar.contains("colors.surface.copy(alpha = 0.98f)"))
        assertFalse(filterBar.contains("RoundedCornerShape(22.dp)"))
        assertTrue(filterControls.contains("internal val FilterBarHeight = 41.dp"))
        assertTrue(filterControls.contains("bottom = FilterBarPlateBottomPadding"))
        assertTrue(filterBar.contains(".height(FilterBarHeight)"))
        assertTrue(navigation.contains("MainBottomFilterBarBottomInset = MainBottomNavigationContentInset - 3.dp"))
        assertTrue(ledger.contains(".padding(bottom = MainBottomFilterBarBottomInset)"))
        assertTrue(reports.contains(".padding(bottom = MainBottomFilterBarBottomInset)"))
        assertFalse(reports.contains(".padding(top = 7.dp"))
        assertFalse(ledger.contains("MainBottomNavigationContentInset + 1.dp"))
        assertFalse(reports.contains("MainBottomNavigationContentInset + 11.dp"))
        val ledgerWrapper = ledger
            .substringAfter("private fun LedgerBottomFilterBar(")
            .substringBefore("private fun LedgerFilterSheet(")
        val reportsWrapper = reports
            .substringAfter("private fun ReportBottomFilterBar(")
            .substringBefore("private fun ReportFilterSheet(")
        assertFalse(ledgerWrapper.contains("padding(bottom = 8.dp)"))
        assertFalse(reportsWrapper.contains("padding(bottom = 8.dp)"))
    }

    @Test
    fun filterPlateDoesNotHideCenterOrbDefectsWithBlurOrTransparency() {
        val filterControls = File(
            "src/main/java/com/nanzhufeng/expensecapture/ui/common/FilterControls.kt"
        ).readText()
        val navigation = File(
            "src/main/java/com/nanzhufeng/expensecapture/ui/navigation/MainBottomBar.kt"
        ).readText()
        val filterBar = filterControls
            .substringAfter("fun FilterBar(")
            .substringBefore("@Composable\nfun FilterBarItem")
        val plate = filterControls
            .substringAfter("internal fun filterBarPlate")
            .substringBefore("@Composable\nfun FilterBarItem")
        val orb = navigation
            .substringAfter("private fun centerOrbBackdrop")
            .substringBefore("private fun centerOrbFill")

        assertFalse(filterBar.contains("blur("))
        assertFalse(filterBar.contains("graphicsLayer"))
        assertFalse(plate.contains("Color.Transparent"))
        assertFalse(plate.contains("copy(alpha ="))
        assertTrue(orb.contains("Brush.verticalGradient"))
        assertFalse(orb.contains("copy(alpha ="))
    }

    @Test
    fun navigationMaterialBlursOnlyItsBackdropAndKeepsContentOpaque() {
        val source = File(
            "src/main/java/com/nanzhufeng/expensecapture/ui/navigation/MainBottomBar.kt"
        ).readText()

        assertTrue(source.contains("HazeState"))
        assertTrue(source.contains(".hazeChild("))
        assertTrue(source.contains("BottomBarGlassOverlay"))
        assertTrue(source.contains(".glassCausticHighlights()"))
        assertFalse(source.contains("centerGap = CenterNotchRadius"))
        assertFalse(source.contains("glassSpecularRim"))
        assertFalse(source.contains("glassVolumeDepth"))
        assertFalse(source.contains("clipOutsideCenterOpticalZone"))
        assertTrue(source.contains("glassCausticHighlights"))
        assertTrue(source.contains("centerOrbDepth"))
        assertTrue(source.contains("centerOrbSpecularVolume"))
        assertTrue(source.contains("BottomBarGlassTintAlpha"))
        assertTrue(source.contains("BottomBarStableColorAlpha"))
        assertTrue(source.contains("BottomBarStableTopcoatAlpha"))
        assertTrue(source.contains("BottomBarStableToneLift"))
        assertTrue(source.contains("BottomBarSelectionFoundationAlpha"))
        assertTrue(source.contains(".height(BottomBarContainerHeight)"))
        assertTrue(source.contains(".offset(y = CenterOrbOffsetY)"))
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

        assertTrue(createOrb.contains(".offset(y = CenterOrbOffsetY)"))
        assertTrue(createOrb.contains(".size(CenterOrbDiameter)"))
        assertTrue(createOrb.contains(".background(centerOrbBackdrop(colors.background, colors.centerAction))"))
        assertTrue(createOrb.contains(".background(centerOrbFill(colors.centerAction))"))
        assertTrue(
            createOrb.indexOf(".background(centerOrbBackdrop(colors.background, colors.centerAction))") <
                createOrb.indexOf(".background(centerOrbFill(colors.centerAction))")
        )
        assertTrue(createOrb.contains(".centerOrbDepth()"))
        assertTrue(createOrb.contains(".centerOrbSpecularVolume()"))
        assertTrue(createOrb.contains(".exactCircularCreateAction(onCreate)"))
        assertFalse(createOrb.contains(".clickable(onClick = onCreate)"))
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
        assertTrue(source.contains("glassOpticalBody"))
        assertTrue(source.contains("glassCausticHighlights"))
        assertFalse(source.contains("glassVolumeDepth"))
        assertTrue(source.contains("BottomBarEdgeShadeAlpha = 0.11f"))
        assertTrue(source.contains("BottomBarGlassTintAlpha = 0.48f"))
        assertTrue(source.contains("BottomBarStableColorAlpha = 0.38f"))
        assertTrue(source.contains("BottomBarStableTopcoatAlpha = 0.78f"))
        assertTrue(source.contains("BottomBarStableToneLift = 0.34f"))
        assertTrue(source.contains("BottomBarSelectionFoundationAlpha = 0.62f"))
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
        assertTrue(source.contains("0f to lerp(selectedColor, backgroundColor, 0.10f)"))
        assertTrue(source.contains("1f to selectedColor"))
        assertFalse(source.contains("0f to lerp(backgroundColor, selectedColor, 0.10f)"))
        assertFalse(source.contains("1f to lerp(selectedColor, backgroundColor, 0.18f)"))
        assertTrue(orbMaterial.contains("center = Offset(size.width * 0.55f, size.height * 0.78f)"))
        assertTrue(orbMaterial.contains("0.72f to Color.Transparent"))
        assertTrue(orbMaterial.contains("200f,\n                150f"))
        assertFalse(orbMaterial.contains("200f,\n                110f"))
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
            .substringAfter("private fun Modifier.glassCausticHighlights(")
            .substringBefore("private fun Modifier.glassOpticalBody(")

        assertFalse(highlights.contains("leftEdgeGlint"))
        assertFalse(highlights.contains("leftEdgeHalo"))
        assertFalse(highlights.contains("leftEdgeCore"))
        assertTrue(highlights.contains("rightEdgeGlint"))
        assertTrue(highlights.contains("lowerShade"))
        assertFalse(highlights.contains("innerBevelHalo"))
        assertFalse(highlights.contains("innerBevelCore"))
        assertTrue(highlights.contains("0f to Color.Transparent"))
        assertTrue(highlights.contains("1f to Color.Transparent"))
        assertTrue(highlights.contains("StrokeCap.Round"))
        assertFalse(highlights.contains("drawPath(leftHighlight,"))
        assertFalse(highlights.contains("drawPath(rightHighlight,"))
        assertFalse(highlights.contains("nativeCanvas.drawPath(leftHighlight"))
        assertFalse(highlights.contains("nativeCanvas.drawPath(rightHighlight"))
        assertTrue(source.contains("0.12f to lerp(navColor, Color.White, 0.08f).copy(alpha = 0.42f)"))
        assertFalse(source.contains("0.13f to Color.White.copy(alpha = 0.43f)"))
        assertTrue(source.contains("0.18f to Color.White.copy(alpha = 0.060f)"))
        assertTrue(source.contains("0.72f to selectedColor.copy(alpha = 0.090f)"))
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
        val selectedDepth = source
            .substringAfter("private fun Modifier.selectedNavGlassDepth(")
            .substringBefore("@Composable\nprivate fun GlassBackgroundLayer(")
        assertFalse(selectedDepth.contains("topGlint"))
        assertFalse(selectedDepth.contains("rimPath"))
        assertFalse(selectedDepth.contains("innerBevel"))
        assertTrue(selectedDepth.contains("Color.Black.copy(alpha = 0.010f)"))
        assertTrue(bottomItem.contains("elevation = 1.2.dp"))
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
