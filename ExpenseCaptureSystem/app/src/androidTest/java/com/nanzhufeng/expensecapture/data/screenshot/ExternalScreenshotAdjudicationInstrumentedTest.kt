package com.nanzhufeng.expensecapture.data.screenshot

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.nanzhufeng.expensecapture.data.importexport.ImageTextRecognizer
import java.io.File
import java.io.FileInputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** 可选的私有真图回放门禁；样本只进隔离设备，不进入 Git 或正式 APK。 */
@RunWith(AndroidJUnit4::class)
class ExternalScreenshotAdjudicationInstrumentedTest {
    @Test
    fun externalScreenshotUsesCurrentOrderSubjectForMerchantAndPaidAmount() {
        runBlocking {
            val arguments = InstrumentationRegistry.getArguments()
            val suppliedPath = arguments.getString("samplePath").orEmpty()
            val sample = File(suppliedPath).takeIf(File::isFile)
                ?: File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir, suppliedPath)
            assumeTrue("No external screenshot supplied", sample.isFile)
            val candidates = ImageTextRecognizer.recognizeOcrCandidatesFromInput(
                open = { FileInputStream(sample) },
                fastScreenshotMode = true
            )
            candidates.forEachIndexed { index, candidate ->
                val lines = candidate.lines.joinToString(" || ") { line ->
                    "${line.text}@${line.left},${line.top},${line.right},${line.bottom}"
                }
                Log.i(TAG, "candidate[$index] ${candidate.origin}: $lines")
            }
            val merchant = ScreenshotMerchantEvidenceResolver.resolve(candidates)
            val settlement = ScreenshotSettlementEvidenceResolver.resolve(candidates)
            Log.i(TAG, "merchant=$merchant")
            Log.i(TAG, "settlement=$settlement")

            arguments.getString("expectedMerchant")?.takeIf(String::isNotBlank)?.let { expected ->
                assertEquals(expected, merchant.evidence?.value)
            }
            arguments.getString("expectedAmount")?.toDoubleOrNull()?.let { expected ->
                assertEquals(expected, settlement.evidence?.value ?: 0.0, 0.001)
            }
        }
    }

    private companion object {
        const val TAG = "NanfengScreenshotQA"
    }
}
