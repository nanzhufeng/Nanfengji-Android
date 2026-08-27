package com.nanzhufeng.expensecapture.ui.theme

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSkinVisualRecipeContractTest {
    private val themeSource = source("ui/theme/Theme.kt")
    private val skinSource = source("ui/theme/AppSkin.kt")
    private val homeSource = source("ui/home/HomeScreen.kt")
    private val assets = listOf(
        "skin_header_charcoal_relief.png",
        "skin_header_forest_maple.png",
        "skin_header_burgundy_frost.png",
        "skin_header_burgundy_ribbon.png",
        "skin_header_brown_contour.png",
        "skin_header_jade_satin.png"
    )

    @Test
    fun everySkinOwnsOneFormalRasterRecipeAndThemeProvidesIt() {
        assertTrue(skinSource.contains("data class AppSkinVisualRecipe("))
        assertTrue(skinSource.contains("val visualRecipe: AppSkinVisualRecipe"))
        assertTrue(skinSource.contains("val stripPreviewAlignment: Alignment = Alignment.Center"))
        assertTrue(skinSource.contains("stripPreviewAlignment = BiasAlignment("))
        assets.forEach { asset ->
            val resourceName = asset.removeSuffix(".png")
            assertTrue(
                "$resourceName 必须登记到皮肤配方",
                skinSource.contains("R.drawable.$resourceName")
            )
        }
        assertTrue(themeSource.contains("LocalAppSkinVisualRecipe provides visualRecipe"))
        assertFalse(skinSource.contains("visualRecipe: AppSkinVisualRecipe?"))
    }

    @Test
    fun formalHeaderAssetsHaveOneSharedWideGeometry() {
        val dimensions = assets.map { asset ->
            val file = File("src/main/res/drawable-nodpi/$asset")
            assertTrue("缺少正式顶部资源 $asset", file.isFile)
            pngDimensions(file)
        }
        assertEquals("六套顶部资源必须具有完全相同的像素尺寸", 1, dimensions.toSet().size)
        val (width, height) = dimensions.first()
        assertTrue("顶部资源必须接近统一 2.5:1 槽位", width.toDouble() / height in 2.49..2.51)
    }

    @Test
    fun heroTypographyStaysSharpWithoutBlurredTextShadows() {
        assertFalse("顶部标题不得使用文字阴影", homeSource.contains("heroShadow"))
        assertFalse("顶部状态胶囊不得使用文字阴影", homeSource.contains("pillShadow"))
        assertFalse("顶部文字样式不得重新注入阴影", homeSource.contains("copy(shadow ="))
    }

    private fun source(relativePath: String): String = File(
        "src/main/java/com/nanzhufeng/expensecapture/$relativePath"
    ).readText()

    private fun pngDimensions(file: File): Pair<Int, Int> {
        val header = file.inputStream().use { input ->
            ByteArray(24).also { bytes ->
                var offset = 0
                while (offset < bytes.size) {
                    val count = input.read(bytes, offset, bytes.size - offset)
                    require(count > 0) { "PNG 头长度不足: ${file.name}" }
                    offset += count
                }
            }
        }
        require(header.copyOfRange(1, 4).contentEquals(byteArrayOf(0x50, 0x4E, 0x47))) {
            "不是 PNG 资源: ${file.name}"
        }
        val buffer = ByteBuffer.wrap(header).order(ByteOrder.BIG_ENDIAN)
        return buffer.getInt(16) to buffer.getInt(20)
    }
}
