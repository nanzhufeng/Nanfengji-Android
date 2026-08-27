package com.nanzhufeng.expensecapture.data.screenshot

import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.nanzhufeng.expensecapture.data.importexport.ImageTextRecognizer
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScreenshotPromptPreflightInstrumentedTest {
    @Test
    fun externalScreenshotStartsPromptFromFastCorroboratedRolesWhenRequested() = runBlocking {
        val arguments = InstrumentationRegistry.getArguments()
        val fileName = arguments.getString(ARG_IMAGE) ?: return@runBlocking
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val imageFile = File(context.cacheDir, fileName)
        assertTrue("提示诊断图片不存在：${imageFile.absolutePath}", imageFile.isFile)

        ImageTextRecognizer.warmPromptPreflightRecognizer()
        val startedAt = SystemClock.elapsedRealtime()
        val candidates = ImageTextRecognizer.recognizePromptPreflightCandidatesFromInput(
            imageFile::inputStream
        )
        val elapsedMillis = SystemClock.elapsedRealtime() - startedAt
        val promptText = candidates.joinToString("\n") { candidate ->
            listOf(candidate.text, candidate.spatialText)
                .filter(String::isNotBlank)
                .joinToString("\n")
        }

        assertTrue("快速提示 OCR 无可读文字", promptText.isNotBlank())
        assertTrue(
            "多个独立订单角色未启动首提示",
            ScreenshotPromptEvidencePolicy.hasCorroboratedOrderRoles(promptText)
        )
        assertTrue(
            "预热后的快速提示 OCR 耗时 ${elapsedMillis}ms，超过首提示预算",
            elapsedMillis < ScreenshotCaptureLatencyPolicy.MAX_PREFLIGHT_OCR_MILLIS
        )
        File(context.filesDir, RESULT_FILE).writeText(
            "promptEligible=true\nelapsedMillis=$elapsedMillis\ncandidateCount=${candidates.size}\n"
        )
    }

    private companion object {
        const val ARG_IMAGE = "nanfengji_prompt_image"
        const val RESULT_FILE = "screenshot-prompt-preflight-summary.txt"
    }
}
