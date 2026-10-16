package com.nanzhufeng.expensecapture.data.ai

import android.app.Application
import com.nanzhufeng.expensecapture.domain.ai.*
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class FiveModelCaptureFallbackTest {
    private val expected = listOf("deepseek-flash", "glm-5.3-flash", ScreenshotAiProviderRouting.LUNA_MODEL,
        ScreenshotAiProviderRouting.HAIKU_MODEL, ScreenshotAiProviderRouting.SONNET_MODEL)
    private val complete = ScreenshotAiFieldCandidate(merchant = "合成服务", amount = 1.23,
        eventType = "EXPENSE", ledgerRemark = "合成会员充值", categoryHint = "会员订阅/Apple")
    private val png = byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10)

    @Test fun productionPlanReachesSonnetAfterIndependentFailuresAndReadsOriginalOnlyOnce() = runTest {
        val audit = Audit()
        val calls = mutableListOf<String>()
        var imageReads = 0
        val coordinator = coordinator(calls, audit, { testScheduler.currentTime }) { config ->
            when (config.model) {
                "glm-5.3-flash" -> throw IllegalStateException("private-fixture")
                ScreenshotAiProviderRouting.HAIKU_MODEL -> ScreenshotAiProviderResult.Failure("不可用", true, 503)
                ScreenshotAiProviderRouting.LUNA_MODEL -> ScreenshotAiProviderResult.Success(complete.copy(amount = null), "{}")
                "deepseek-flash" -> awaitCancellation()
                else -> ScreenshotAiProviderResult.Success(complete, "{}")
            }
        }
        val result = coordinator.enrichScreenshot("five", null, emptyList()) { imageReads++; png.inputStream() }
        assertEquals(expected, calls)
        assertEquals(complete, result.modelCandidate)
        assertNull(result.failureReason)
        assertEquals(1, imageReads)
        assertEquals(1, audit.analysisCount)
        assertEquals(5, audit.identities.distinct().size)
        assertTrue(audit.results[0] is ScreenshotAiProviderResult.Failure && (audit.results[0] as ScreenshotAiProviderResult.Failure).outcomeUnknown)
        assertEquals(30_000L, testScheduler.currentTime)
    }

    @Test fun stalledChainStopsAtNinetySecondsWithoutGivingFinalModelExtraTime() = runTest {
        val calls = mutableListOf<String>()
        val audit = Audit()
        val coordinator = coordinator(calls, audit, { testScheduler.currentTime }) { awaitCancellation() }
        val result = coordinator.enrichScreenshot("all-stalled", null, emptyList()) { png.inputStream() }
        assertEquals(expected.take(3), calls)
        assertNull(result.modelCandidate)
        assertFalse(result.failureReason.isNullOrBlank())
        assertEquals(90_000L, testScheduler.currentTime)
        assertEquals(3, audit.results.size)
        assertTrue(audit.results.all { it is ScreenshotAiProviderResult.Failure && it.outcomeUnknown })
        assertEquals(0, audit.analysisCount)
    }

    @Test fun sharedRouterAuthenticationFailureSkipsOtherModelsAfterIndependentServicesWereTried() = runTest {
        for (status in listOf(401, 402)) {
            val calls = mutableListOf<String>()
            val coordinator = coordinator(calls) { config ->
                when (config.providerId) {
                    ScreenshotAiProviderId.DEEPSEEK -> ScreenshotAiProviderResult.Failure("不可用", true, 503)
                    ScreenshotAiProviderId.OPEN_ROUTER -> ScreenshotAiProviderResult.Failure("密钥或余额异常", false, status)
                    else -> ScreenshotAiProviderResult.Failure("暂不可用", true, 503)
                }
            }
            val result = coordinator.enrichScreenshot("shared:$status", null, emptyList()) { png.inputStream() }
            assertNull(result.modelCandidate)
            assertEquals(listOf("deepseek-flash", "glm-5.3-flash", ScreenshotAiProviderRouting.LUNA_MODEL), calls)
        }
    }

    @Test fun callerCancellationStopsAllFallbacksAndACompletePrimaryStopsFurtherCost() = runTest {
        val calls = mutableListOf<String>()
        val stalled = coordinator(calls) { awaitCancellation() }
        assertNull(withTimeoutOrNull(1_000) { stalled.enrichScreenshot("cancel", null, emptyList()) { png.inputStream() } })
        assertEquals(listOf("deepseek-flash"), calls)
        calls.clear()
        val ready = coordinator(calls) { ScreenshotAiProviderResult.Success(complete, "{}") }
        assertEquals(complete, ready.enrichScreenshot("ready", null, emptyList()) { png.inputStream() }.modelCandidate)
        assertEquals(listOf("deepseek-flash"), calls)
    }

    @Test fun knownSuccessfulFourteenSecondHaikuFinishesBeforeStartingAnotherPaidModel() = runTest {
        val calls = mutableListOf<String>()
        val reader = coordinator(calls, Audit(), { testScheduler.currentTime }) { config ->
            if (config.model == ScreenshotAiProviderRouting.HAIKU_MODEL) {
                delay(14_165)
                ScreenshotAiProviderResult.Success(complete, "{}")
            } else ScreenshotAiProviderResult.Failure("not available", false, 503)
        }
        assertEquals(complete, reader.enrichScreenshot("measured-haiku", null, emptyList()) { png.inputStream() }.modelCandidate)
        assertEquals(expected.take(4), calls)
    }

    @Test fun recoveredPrimaryCanFinishInTwentyOneSecondsWithoutPayingFallbacks() = runTest {
        val calls = mutableListOf<String>()
        val reader = coordinator(calls, Audit(), { testScheduler.currentTime }) { delay(21_158); ScreenshotAiProviderResult.Success(complete, "{}") }
        assertEquals(complete, reader.enrichScreenshot("primary21", null, emptyList()) { png.inputStream() }.modelCandidate)
        assertEquals(listOf("deepseek-flash"), calls)
    }

    @Test fun finalModelCannotConsumeAllRemainingChainTime() = runTest {
        val calls = mutableListOf<String>()
        val reader = coordinator(calls, Audit(), { testScheduler.currentTime }) { config ->
            if(config.model == ScreenshotAiProviderRouting.SONNET_MODEL) awaitCancellation()
            else ScreenshotAiProviderResult.Failure("not available", false, 503)
        }
        assertNull(reader.enrichScreenshot("final-budget", null, emptyList()) { png.inputStream() }.modelCandidate)
        assertEquals(expected, calls)
        assertEquals(30_000L, testScheduler.currentTime)
    }

    private fun coordinator(calls: MutableList<String>, audit: Audit = Audit(),
        clock: () -> Long = { System.nanoTime() / 1_000_000L },
        response: suspend (ScreenshotAiProviderConfig) -> ScreenshotAiProviderResult): ScreenshotAiEnrichmentCoordinator {
        val snapshots = listOf(
            ScreenshotAiProviderSnapshot(ScreenshotAiProviderConfig(ScreenshotAiProviderId.DEEPSEEK, true, ScreenshotAiModelPresets.DEEPSEEK_BASE_URL, "deepseek-flash"), "fixture"),
            ScreenshotAiProviderSnapshot(ScreenshotAiProviderConfig(ScreenshotAiProviderId.QWEN, true, ScreenshotAiModelPresets.ZHIPU_BASE_URL, "glm-5.3-flash"), "fixture"),
            ScreenshotAiProviderSnapshot(ScreenshotAiProviderConfig(ScreenshotAiProviderId.OPEN_ROUTER, true, ScreenshotAiModelPresets.OPEN_ROUTER_BASE_URL, ScreenshotAiProviderRouting.LUNA_MODEL), "fixture"))
        return ScreenshotAiEnrichmentCoordinator(providerSnapshots = { snapshots }, providerFor = { id ->
            object : ScreenshotAiProvider {
                override val providerId = id
                override suspend fun analyze(config: ScreenshotAiProviderConfig, apiKey: String?, request: ScreenshotAiRequest): ScreenshotAiProviderResult {
                    calls += config.model
                    assertTrue(request.imageDataUrl.orEmpty().startsWith("data:image/png;base64,"))
                    return response(config)
                }
                override suspend fun queryBalance(config: ScreenshotAiProviderConfig, apiKey: String?) = error("unused")
            }
        }, audit = audit, availabilityClock = clock)
    }

    private class Audit : ScreenshotAiAuditStore {
        val results = mutableListOf<ScreenshotAiProviderResult>()
        val identities = mutableListOf<String>()
        var analysisCount = 0
        override suspend fun recordUsage(captureKey: String, providerId: ScreenshotAiProviderId, model: String,
            analysisIdentity: String, result: ScreenshotAiProviderResult, startedAt: Long, completedAt: Long) {
            results += result; identities += analysisIdentity
        }
        override suspend fun recordAnalysis(captureKey: String, assetId: String?, providerId: ScreenshotAiProviderId,
            model: String, analysisIdentity: String, rawResponse: String, candidate: ScreenshotAiFieldCandidate, createdAt: Long) { analysisCount++ }
    }
}
