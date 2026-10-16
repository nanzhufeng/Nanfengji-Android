package com.nanzhufeng.expensecapture.data.ai

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenshotUploadImageTest {
    private fun image(transparent: Boolean = false): ByteArray {
        val bitmap = Bitmap.createBitmap(512, 1024, Bitmap.Config.ARGB_8888)
        val random = java.util.Random(7)
        val pixels = IntArray(512 * 1024) { random.nextInt() or (0xff shl 24) }
        if (transparent) pixels[pixels.lastIndex] = 0
        bitmap.setPixels(pixels, 0, 512, 0, 0, 512, 1024)
        return ByteArrayOutputStream().use { out ->
            assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out))
            bitmap.recycle()
            out.toByteArray()
        }
    }
    @Test fun opaqueLargeScreenshotKeepsWholeDimensionsAndOriginalEvidenceWhileReducingUpload() {
        val raw = image()
        val copy = raw.clone()
        val encoded = ScreenshotUploadImage.encode(raw)
        assertEquals("image/jpeg", encoded.mime)
        assertTrue(encoded.bytes.size < raw.size)
        assertArrayEquals(copy, raw)
        val decoded = BitmapFactory.decodeByteArray(encoded.bytes, 0, encoded.bytes.size)
        assertEquals(512, decoded.width)
        assertEquals(1024, decoded.height)
        decoded.recycle()
    }
    @Test fun transparentAndUndecodableEvidenceIsNotDestructivelyFlattened() {
        val raw = image(true)
        assertSame(raw, ScreenshotUploadImage.encode(raw).bytes)
        val invalid = ByteArray(300_000)
        assertSame(invalid, ScreenshotUploadImage.encode(invalid).bytes)
    }
}
