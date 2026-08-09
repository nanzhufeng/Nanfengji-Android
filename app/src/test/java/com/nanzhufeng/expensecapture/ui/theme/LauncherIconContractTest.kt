package com.nanzhufeng.expensecapture.ui.theme

import java.io.File
import java.security.MessageDigest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherIconContractTest {
    @Test
    fun `launcher uses the Nanfeng Bazi two-layer no-wrapper structure`() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        val adaptive = File("src/main/res/mipmap-anydpi-v26/ic_launcher.xml")
        val adaptiveRound = File("src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml")
        val original = File("../docs/design-references/2026-08-09-app-icon/nanfengji-launcher-original.jpg")
        val material = File("src/main/res/drawable-nodpi/ic_launcher_material_background.png")
        val foreground = File("src/main/res/drawable-nodpi/ic_launcher_art_foreground.png")

        assertTrue(manifest.contains("android:icon=\"@mipmap/ic_launcher\""))
        assertTrue(manifest.contains("android:roundIcon=\"@mipmap/ic_launcher_round\""))
        assertTrue(adaptive.isFile)
        assertTrue(adaptiveRound.isFile)
        listOf(adaptive, adaptiveRound).forEach { icon ->
            assertTrue(icon.readText().contains("@drawable/ic_launcher_material_background"))
            assertTrue(icon.readText().contains("@drawable/ic_launcher_art_foreground"))
        }
        assertTrue(original.isFile)
        assertTrue(material.isFile)
        assertTrue(foreground.isFile)
        assertEquals(
            "d898e88a593318e1d948b43d07fe31e30ab29c63128e100b329407d1e5ba6459",
            sha256(original)
        )
        assertEquals(1254 to 1254, pngDimensions(material))
        assertEquals(
            "a6be17163717968a1f37daf5ef4c58f3ba67704faf1ec8e674de26bea6de5911",
            sha256(material)
        )
        assertEquals(1254 to 1254, pngDimensions(foreground))
        assertEquals(
            "ca0997c3447b04828c9eed1efd943271d155bf6a7e8e938adc1816b5c9c1181c",
            sha256(foreground)
        )
        assertTrue(pngHasAlpha(foreground))

        mapOf(
            "mdpi" to 48,
            "hdpi" to 72,
            "xhdpi" to 96,
            "xxhdpi" to 144,
            "xxxhdpi" to 192
        ).forEach { (density, expectedSize) ->
            listOf("ic_launcher", "ic_launcher_round").forEach { resourceName ->
                assertEquals(
                    expectedSize to expectedSize,
                    pngDimensions(File("src/main/res/mipmap-$density/$resourceName.png"))
                )
            }
        }
    }

    private fun pngDimensions(file: File): Pair<Int, Int> {
        val bytes = file.readBytes()
        require(bytes.size >= 24 && bytes.copyOfRange(1, 4).contentEquals("PNG".encodeToByteArray()))
        fun intAt(offset: Int): Int =
            ((bytes[offset].toInt() and 0xFF) shl 24) or
                ((bytes[offset + 1].toInt() and 0xFF) shl 16) or
                ((bytes[offset + 2].toInt() and 0xFF) shl 8) or
                (bytes[offset + 3].toInt() and 0xFF)
        return intAt(16) to intAt(20)
    }

    private fun pngHasAlpha(file: File): Boolean {
        val bytes = file.readBytes()
        require(bytes.size >= 26 && bytes.copyOfRange(1, 4).contentEquals("PNG".encodeToByteArray()))
        val colorType = bytes[25].toInt() and 0xFF
        return colorType == 4 || colorType == 6
    }

    private fun sha256(file: File): String = MessageDigest.getInstance("SHA-256")
        .digest(file.readBytes())
        .joinToString("") { byte -> "%02x".format(byte) }
}
