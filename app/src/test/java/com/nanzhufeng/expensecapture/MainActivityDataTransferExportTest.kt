package com.nanzhufeng.expensecapture

import android.net.Uri
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MainActivityDataTransferExportTest {
    @Test fun imageBundleClosesDocumentProviderOutputExactlyOnceAndProducesReadableZip() = runTest {
        val resolver = RuntimeEnvironment.getApplication().contentResolver
        val uri = Uri.parse("content://export.test/new-image-bundle")
        val output = object : ByteArrayOutputStream() {
            var closes = 0
            override fun close() {
                closes++
                check(closes == 1) { "document provider must not be closed twice" }
                super.close()
            }
        }
        shadowOf(resolver).registerOutputStream(uri, output)
        MainActivityDataTransfer(ExpenseCaptureApplication(), resolver).exportImageBundle(uri, emptyList())
        assertEquals(1, output.closes)
        ZipInputStream(output.toByteArray().inputStream()).use { zip ->
            assertEquals("Nanfengji_Ledger_001.png", zip.nextEntry.name)
            assertArrayEquals(byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10), zip.readBytes().take(8).toByteArray())
            assertNull(zip.nextEntry)
        }
    }
}
