package com.nanzhufeng.expensecapture.ui.home

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeSkinLayoutContractTest {
    private val homeSource = source("HomeScreen.kt")
    private val calendarSource = source("SpendingCalendarCard.kt")
    private val artworkFile = File(
        "src/main/java/com/nanzhufeng/expensecapture/ui/home/AppSkinHeaderArtwork.kt"
    )

    @Test
    fun headerArtworkUsesTheSharedRasterRecipeWithoutCanvasApproximation() {
        assertTrue("必须创建共享顶部材质组件", artworkFile.isFile)
        val artwork = artworkFile.readText()
        assertTrue(artwork.contains("fun AppSkinHeaderArtwork("))
        assertTrue(artwork.contains("recipe.headerArtworkRes"))
        assertFalse("共享头图不能在界面重组中同步解码", artwork.contains("painterResource("))
        assertTrue(artwork.contains("recipe.headerToneWashColor"))
        assertTrue(artwork.contains("recipe.headerToneWashAlpha"))
        assertTrue(artwork.contains("alignment: Alignment = Alignment.Center"))
        assertTrue(artwork.contains("alignment = alignment"))
        assertTrue("正式头图必须保持原始宽高比", artwork.contains("ContentScale.Crop"))
        assertFalse("禁止在折叠屏展开态强制拉伸头图", artwork.contains("ContentScale.FillBounds"))
        assertTrue(artwork.contains("clearAndSetSemantics"))
        assertFalse(artwork.contains("Canvas("))
        assertFalse(artwork.contains("Path("))
        assertFalse(artwork.contains("when (material)"))
        assertFalse(artwork.contains("clickable"))
    }

    @Test
    fun homeConsumesTokensWithoutInterpretingSkinIds() {
        assertTrue(homeSource.contains("val colors = LocalAppSkinTokens.current"))
        assertTrue(homeSource.contains("val recipe = LocalAppSkinVisualRecipe.current"))
        assertTrue(homeSource.contains("AppSkinHeaderArtwork(recipe"))
        assertFalse(homeSource.contains("Brush.horizontalGradient"))
        assertFalse(homeSource.contains("recipe.headerTextScrimColor"))
        assertFalse(homeSource.contains("recipe.headerTextScrimAlpha"))
        assertFalse(
            "顶部真实头图不得再以深色容器形成内缩边框",
            homeSource.contains(".background(colors.heavySurface)")
        )
        assertTrue(homeSource.contains("HomeMasthead(state"))
        assertFalse(homeSource.contains("MaterialStatusBarProtection()"))
        assertTrue(homeSource.contains("AdaptiveHeaderForeground {"))
        assertTrue(homeSource.contains("internal val HomeCardShape = RoundedCornerShape(18.dp)"))
        assertFalse(homeSource.contains("HeroPill("))
        assertFalse(homeSource.contains("AppSkin."))
        assertFalse(homeSource.contains("when (skin)"))
    }

    @Test
    fun homeTopLevelCardsShareOneWidthTrackWithoutPrivateHorizontalInsets() {
        assertTrue(homeSource.contains("val contentWidth = homeContentWidthFor(maxWidth)"))
        assertTrue(homeSource.contains(".width(contentWidth)"))
        assertTrue(homeSource.contains("val sideBySide = contentWidth >= 740.dp"))
        assertFalse(homeSource.contains(".padding(horizontal = 2.dp, vertical = 8.dp)"))
        assertFalse(homeSource.contains(".padding(horizontal = 2.dp, vertical = 5.dp)"))
    }

    @Test
    fun calendarUsesLowContrastTokenCellsAndSelection() {
        assertTrue(calendarSource.contains("val colors = LocalAppSkinTokens.current"))
        assertTrue(calendarSource.contains("containerColor = colors.calendarSurface"))
        assertTrue(calendarSource.contains("colors.calendarCell"))
        assertTrue(calendarSource.contains("colors.calendarSelected"))
        assertTrue(calendarSource.contains("internal const val CalendarTileAspectRatio = 1f"))
        assertFalse(calendarSource.contains("private fun tileColor("))
    }

    private fun source(name: String): String = File(
        "src/main/java/com/nanzhufeng/expensecapture/ui/home/$name"
    ).readText()
}
