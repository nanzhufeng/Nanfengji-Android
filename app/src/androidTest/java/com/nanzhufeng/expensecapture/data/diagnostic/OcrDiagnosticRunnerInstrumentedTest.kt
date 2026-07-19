package com.nanzhufeng.expensecapture.data.diagnostic

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.nanzhufeng.expensecapture.debug.diagnostic.OcrDiagnosticRunner
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OcrDiagnosticRunnerInstrumentedTest {
    @Test
    fun longLedgerAsset_recordsExhaustiveOcrTrace() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val assetName = "snapshot_20260708_Screenshot_2026-07-08-14-46-55-89.jpg"
        val imageFile = copyAssetToCache(assetName)

        val trace = OcrDiagnosticRunner(context).run(
            uri = Uri.fromFile(imageFile),
            sourceName = assetName,
            mode = OcrDiagnosticMode.IMAGE_IMPORT
        )

        assertEquals(1140, trace.sourceImageWidth)
        assertEquals(6971, trace.sourceImageHeight)
        assertTrue("OCR candidates were empty", trace.candidates.isNotEmpty())
        assertTrue(trace.candidates.any { it.preprocess == "LONG_TOP" })
        assertTrue(trace.candidates.any { it.segmentCount > 1 })
        assertTrue(trace.completedAtMillis >= trace.startedAtMillis)
        assertNull(trace.failure)
    }

    @Test
    fun completedPaymentBitmap_recordsScreenshotDecisionWithoutLedgerWrites() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val imageFile = File(context.cacheDir, "ocr-diagnostic-payment.png")
        createCompletedPaymentBitmap(imageFile)
        try {
            val trace = OcrDiagnosticRunner(context).run(
                uri = Uri.fromFile(imageFile),
                sourceName = imageFile.name,
                mode = OcrDiagnosticMode.TRANSACTION_SCREENSHOT
            )
            assertNotNull(trace.parse.screenshotDecision)
        } finally {
            imageFile.delete()
        }
    }

    private fun copyAssetToCache(assetName: String): File {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        return File(instrumentation.targetContext.cacheDir, assetName).also { file ->
            instrumentation.context.assets.open(assetName).use { input ->
                file.outputStream().use(input::copyTo)
            }
        }
    }

    private fun createCompletedPaymentBitmap(file: File) {
        val bitmap = Bitmap.createBitmap(1080, 1440, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(20, 34, 48)
            textSize = 72f
            isFakeBoldText = true
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 42, 58)
            textSize = 58f
        }
        canvas.drawColor(Color.WHITE)
        canvas.drawText("微信支付", 90f, 180f, titlePaint)
        canvas.drawText("支付成功", 90f, 300f, bodyPaint)
        canvas.drawText("商户 美团外卖", 90f, 430f, bodyPaint)
        canvas.drawText("金额 42.80元", 90f, 560f, bodyPaint)
        canvas.drawText("时间 2026-07-08 20:49", 90f, 690f, bodyPaint)
        file.outputStream().use { output ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
        }
        bitmap.recycle()
    }
}
