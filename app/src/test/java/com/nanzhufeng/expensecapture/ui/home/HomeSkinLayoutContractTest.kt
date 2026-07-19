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
        assertTrue(artwork.contains("painterResource(recipe.headerArtworkRes)"))
        assertTrue("正式头图必须完整铺满固定槽位", artwork.contains("ContentScale.FillBounds"))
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
        assertTrue(homeSource.contains("Brush.horizontalGradient"))
        assertTrue(homeSource.contains("recipe.headerTextScrimColor"))
        assertTrue(homeSource.contains("recipe.headerTextScrimAlpha"))
        assertFalse(
            "顶部真实头图不得再以深色容器形成内缩边框",
            homeSource.contains(".background(colors.heavySurface)")
        )
        assertTrue(homeSource.contains("colors.textOnHeavy"))
        assertTrue(homeSource.contains("internal val HeroCardHeight = 148.dp"))
        assertTrue(homeSource.contains("internal val HeroCardShape = RoundedCornerShape(24.dp)"))
        assertTrue(homeSource.contains("internal val HeroContentPadding = 17.dp"))
        assertTrue(homeSource.contains(".height(HeroCardHeight)"))
        assertTrue(homeSource.contains("shape = HeroCardShape"))
        assertTrue(homeSource.contains(".padding(HeroContentPadding)"))
        assertFalse(homeSource.contains("AppSkin."))
        assertFalse(homeSource.contains("when (skin)"))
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
