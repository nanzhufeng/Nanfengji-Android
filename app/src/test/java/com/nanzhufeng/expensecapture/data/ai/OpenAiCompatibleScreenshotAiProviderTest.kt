package com.nanzhufeng.expensecapture.data.ai

import com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderId
import java.io.File
import java.net.SocketTimeoutException
import kotlinx.coroutines.launch
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenAiCompatibleScreenshotAiProviderTest {
    @Test fun providerPreservesYearVisibilityRatherThanTurningGuessedYearIntoEvidence() = kotlinx.coroutines.runBlocking {
        val fields = kotlinx.serialization.json.JsonPrimitive("""{"eventType":"EXPENSE","amount":11.9,"transactionTime":"2024-10-24 11:01:05","transactionYearVisible":false}""")
        val provider = OpenAiCompatibleScreenshotAiProvider(ScreenshotAiProviderId.DEEPSEEK) { url ->
            FakeAiConnection(url) { 200 to """{"choices":[{"finish_reason":"stop","message":{"content":$fields}}]}""" }
        }
        val result = provider.analyze(
            com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderConfig(ScreenshotAiProviderId.DEEPSEEK, true, "https://fixture.invalid", "year-fixture"),
            "fixture", com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiRequest("fixture", "test", "test", "", "fixture", imageDataUrl = "data:image/png;base64,fixture"))
        assertTrue(result is com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderResult.Success)
        val candidate = (result as com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderResult.Success).candidate
        assertEquals(false, candidate.transactionYearVisible)
        assertEquals("2024-10-24 11:01:05", candidate.transactionTimeText)
    }

    @Test fun explicitAbnormalCompletionCannotBecomeUsableBillEvenWithValidJson() = kotlinx.coroutines.runBlocking {
        for (reason in listOf("error", "tool_calls", "function_call", "length", "content_filter")) {
            val provider = OpenAiCompatibleScreenshotAiProvider(ScreenshotAiProviderId.DEEPSEEK) { url ->
                FakeAiConnection(url) { 200 to """{"choices":[{"finish_reason":"$reason","message":{"content":"{\"eventType\":\"EXPENSE\",\"amount\":12.5}"}}]}""" }
            }
            val result = provider.analyze(
                com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderConfig(ScreenshotAiProviderId.DEEPSEEK, true, "https://fixture.invalid", "completion-fixture"),
                "fixture", com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiRequest("fixture", "test", "test", "", "fixture", imageDataUrl = "data:image/png;base64,fixture"))
            assertTrue("Abnormal completion $reason must not become bill evidence", result is com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderResult.Failure)
        }
    }

    @Test fun normallyCompletedBillRemainsUsable() = kotlinx.coroutines.runBlocking {
        val provider = OpenAiCompatibleScreenshotAiProvider(ScreenshotAiProviderId.DEEPSEEK) { url ->
            FakeAiConnection(url) { 200 to """{"choices":[{"finish_reason":"stop","message":{"content":"{\"eventType\":\"EXPENSE\",\"amount\":12.5}"}}]}""" }
        }
        val result = provider.analyze(
            com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderConfig(ScreenshotAiProviderId.DEEPSEEK, true, "https://fixture.invalid", "completion-fixture"),
            "fixture", com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiRequest("fixture", "test", "test", "", "fixture", imageDataUrl = "data:image/png;base64,fixture"))
        assertTrue(result is com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderResult.Success)
        assertEquals(12.5, (result as com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderResult.Success).candidate.amount!!, 0.0)
    }

    @Test fun screenshotResponsePreservesProviderCacheCountersInDiagnostics() = kotlinx.coroutines.runBlocking {
        val provider = OpenAiCompatibleScreenshotAiProvider(ScreenshotAiProviderId.DEEPSEEK) { url ->
            FakeAiConnection(url) { 200 to """{"choices":[{"message":{"content":"{\"eventType\":\"EXPENSE\",\"amount\":12.5}"}}],"usage":{"prompt_tokens":120,"prompt_cache_hit_tokens":100,"prompt_cache_miss_tokens":20,"completion_tokens_details":{"reasoning_tokens":0}}}""" }
        }
        val result = provider.analyze(
            com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderConfig(ScreenshotAiProviderId.DEEPSEEK, true, "https://fixture.invalid", "cache-fixture"),
            "fixture", com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiRequest("fixture", "test", "test", "", "fixture", imageDataUrl = "data:image/png;base64,fixture"))
        assertTrue(result is com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderResult.Success)
        val trace = AiHttpRequestDiagnostics.snapshots().first { it.model == "cache-fixture" }
        assertEquals(100L, trace.cacheHitTokens)
        assertEquals(20L, trace.cacheMissTokens)
        assertEquals(0L, trace.reasoningTokens)
    }

    @Test fun regionRejectionDoesNotTellUserToRepairAnOtherwiseValidKey() {
        val failure = classifyAiHttpFailure(ScreenshotAiProviderId.OPEN_ROUTER, 403,
            """{"error":{"message":"Not available in your region private-value"}}""")
        assertTrue(failure.message.contains("地区"))
        assertFalse(failure.message.contains("private-value"))
        assertFalse(failure.retryable)
    }

    @Test fun upstreamDiagnosticCodesNeverExposeMessagesOrEchoedSecrets() {
        assertEquals("PROMPT_INJECTION_GUARDRAIL", safeAiFailureCode("""{"error":{"message":"Request blocked: prompt injection patterns detected secret-value"}}"""))
        assertEquals("REGION_RESTRICTION", safeAiFailureCode("""{"error":{"message":"not available in your region secret-value"}}"""))
        assertEquals("UNCLASSIFIED_UPSTREAM_ERROR", safeAiFailureCode("""{"error":{"message":"private-value"}}"""))
    }

    @Test fun largeModelCatalogIsNotLimitedLikeAnIndividualBillResponse() = kotlinx.coroutines.runBlocking {
        val payload = "{\"data\":[{\"id\":\"openai/gpt-6-luna\",\"architecture\":{\"input_modalities\":[\"image\"]},\"description\":\"" + "x".repeat(600_000) + "\"}]}"
        val provider = OpenAiCompatibleScreenshotAiProvider(ScreenshotAiProviderId.OPEN_ROUTER) { url ->
            FakeAiConnection(url) { 200 to payload }
        }
        val result = provider.listModels(com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderConfig(
            ScreenshotAiProviderId.OPEN_ROUTER, true, "https://fixture.invalid", "openai/gpt-6-luna"), "fixture")
        assertEquals(listOf("openai/gpt-6-luna"), result.modelIds)
    }

    @Test fun claudeScreenshotRequestsUseStrictSchemaAndModelSpecificThinkingWithoutTemperature() = kotlinx.coroutines.runBlocking {
        for (model in listOf("anthropic/claude-haiku-5.5", "anthropic/claude-sonnet-5.5")) {
            var requestBody: kotlinx.serialization.json.JsonObject? = null
            val provider = OpenAiCompatibleScreenshotAiProvider(ScreenshotAiProviderId.OPEN_ROUTER) { url ->
                FakeAiConnection(url) { body ->
                    requestBody = kotlinx.serialization.json.Json.parseToJsonElement(body).jsonObject
                    200 to """{"choices":[{"message":{"content":"{\"eventType\":\"EXPENSE\",\"amount\":12.5,\"ledgerRemark\":\"合成商品\"}"}}]}"""
                }
            }
            assertTrue(provider.analyze(
                com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderConfig(ScreenshotAiProviderId.OPEN_ROUTER, true, "https://fixture.invalid", model),
                "fixture", com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiRequest("fixture", "test", "test", "", "fixture", imageDataUrl = "data:image/png;base64,fixture"))
                is com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderResult.Success)
            val body = requireNotNull(requestBody)
            assertFalse("temperature" in body)
            assertEquals("json_schema", body.getValue("response_format").jsonObject.getValue("type").jsonPrimitive.content)
            assertTrue(body.getValue("response_format").jsonObject.getValue("json_schema").jsonObject.getValue("strict").jsonPrimitive.boolean)
            val effort = body.getValue("reasoning").jsonObject.getValue("effort").jsonPrimitive.content
            assertEquals(if (model.contains("sonnet")) "low" else "none", effort)
        }
    }

    @Test fun explicitServiceFailurePreservesStatusForAvailabilityPolicy() = kotlinx.coroutines.runBlocking {
        val provider = OpenAiCompatibleScreenshotAiProvider(ScreenshotAiProviderId.DEEPSEEK) { url ->
            FakeAiConnection(url) { 503 to "{}" }
        }
        val result = provider.analyze(
            com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderConfig(ScreenshotAiProviderId.DEEPSEEK, true, "https://fixture.invalid", "fixture"),
            "fixture", com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiRequest("fixture", "test", "test", "fixture", "fixture"))
            as com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderResult.Failure
        assertEquals(503, result.httpStatus)
        assertTrue(result.retryable)
    }

    @Test
    fun cancellingBlockedUploadOrResponseReturnsPromptlyAndDisconnectsTransport() = kotlinx.coroutines.runBlocking {
        for (blockUpload in listOf(true, false)) {
            val entered = java.util.concurrent.CountDownLatch(1)
            val released = java.util.concurrent.CountDownLatch(1)
            val disconnected = java.util.concurrent.CountDownLatch(1)
            val calls = java.util.concurrent.atomic.AtomicInteger()
            val provider = OpenAiCompatibleScreenshotAiProvider(ScreenshotAiProviderId.QWEN) { url ->
                if (calls.incrementAndGet() > 1) FakeAiConnection(url) {
                    200 to """{"choices":[{"message":{"content":"{\"eventType\":\"EXPENSE\",\"amount\":12.5,\"ledgerRemark\":\"购买零食\"}"}}]}"""
                } else object : java.net.HttpURLConnection(url) {
                    private fun block() {
                        entered.countDown()
                        // Simulates socket IO which does not cooperate with coroutine cancellation.
                        released.await(3, java.util.concurrent.TimeUnit.SECONDS)
                    }
                    override fun getOutputStream(): java.io.OutputStream {
                        if (blockUpload) block()
                        return java.io.ByteArrayOutputStream()
                    }
                    override fun getResponseCode(): Int { if (!blockUpload) block(); return 200 }
                    override fun getInputStream() = "{}".byteInputStream()
                    override fun disconnect() { disconnected.countDown(); released.countDown() }
                    override fun usingProxy() = false
                    override fun connect() = Unit
                }
            }
            val job = launch(kotlinx.coroutines.Dispatchers.Default) {
                provider.analyze(
                    com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderConfig(
                        ScreenshotAiProviderId.QWEN, true, "https://fixture.invalid", "fixture"),
                    "fixture", com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiRequest("fixture", "test", "test", "fixture", "fixture"))
            }
            assertTrue(entered.await(2, java.util.concurrent.TimeUnit.SECONDS))
            job.cancel()
            val returned = kotlinx.coroutines.withTimeoutOrNull(250) { job.join(); true } ?: false
            released.countDown()
            job.join()
            assertTrue("cancel must not wait for blocked " + if (blockUpload) "upload" else "response", returned)
            assertTrue(disconnected.await(2, java.util.concurrent.TimeUnit.SECONDS))
            assertEquals("CANCELLED", AiHttpRequestDiagnostics.snapshots().first().phase)
            val next = kotlinx.coroutines.withTimeout(1_000) {
                provider.analyze(
                    com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderConfig(
                        ScreenshotAiProviderId.QWEN, true, "https://fixture.invalid", "fixture"),
                    "fixture", com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiRequest("next", "test", "test", "fixture", "fixture"))
            }
            assertTrue(next is com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderResult.Success)
            assertEquals("COMPLETED", AiHttpRequestDiagnostics.snapshots().first().phase)
        }
    }

    @Test
    fun learningResponsePreservesPlatformCurrencyAndExplicitEmptyRemark() = kotlinx.coroutines.runBlocking {
        val content = """{"rules":[{"sourceCorrectionIds":[1],"merchant":"咖啡店","requiredKeywords":["咖啡","会员"],"categoryHint":"饮食消费/饮料咖啡","platform":"TAOBAO","currencyCode":"USD","remark":"","rationale":"人工修正"}]}"""
        val response = kotlinx.serialization.json.buildJsonObject {
            put("choices", kotlinx.serialization.json.buildJsonArray {
                add(kotlinx.serialization.json.buildJsonObject {
                    put("message", kotlinx.serialization.json.buildJsonObject { put("content", kotlinx.serialization.json.JsonPrimitive(content)) })
                })
            })
        }.toString()
        val provider = OpenAiCompatibleScreenshotAiProvider(ScreenshotAiProviderId.QWEN) { url -> FakeAiConnection(url) { 200 to response } }
        val result = provider.summarizeLedgerCorrections(
            com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderConfig(ScreenshotAiProviderId.QWEN, true, "https://fixture.invalid", "fixture"),
            "fixture", com.nanzhufeng.expensecapture.domain.ai.LedgerLearningAiRequest("饮食消费/饮料咖啡", "fixture")).getOrThrow().proposals.single()
        assertEquals("TAOBAO", result.platform)
        assertEquals("USD", result.currencyCode)
        assertEquals("", result.remark)
    }

    @Test
    fun requestIncludesFinalRemarkRulesWithoutSendingPrivateRegressionSamples() = kotlinx.coroutines.runBlocking {
        var sent = ""
        val provider = OpenAiCompatibleScreenshotAiProvider(ScreenshotAiProviderId.QWEN) { url ->
            FakeAiConnection(url) { body ->
                sent = body
                200 to """{"choices":[{"message":{"content":"{\"eventType\":\"EXPENSE\",\"merchant\":\"测试商店\",\"productName\":\"饮用水 12.9L\",\"ledgerRemark\":\"饮用水 12.9L\",\"amount\":12.5}"}}]}"""
            }
        }
        val result = provider.analyze(
            com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderConfig(ScreenshotAiProviderId.QWEN, true, "https://fixture.invalid", "fixture"),
            "fixture", com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiRequest("fixture", "test", "test", "测试商店 饮用水 12.9L", "日用品")
        ) as com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderResult.Success
        assertEquals("饮用水 12.9L", result.candidate.ledgerRemark)
        assertEquals("饮用水 12.9L", result.candidate.productName)
        val messages = kotlinx.serialization.json.Json.parseToJsonElement(sent).jsonObject.getValue("messages") as kotlinx.serialization.json.JsonArray
        val prompt = messages[1].jsonObject.getValue("content").jsonPrimitive.content
        assertTrue(prompt.contains(com.nanzhufeng.expensecapture.domain.engine.ModelLedgerRemarkRules.prompt))
        assertTrue(prompt.contains("\"ledgerRemark\":string|null"))
        assertFalse(prompt.contains("席恒哥"))
        assertFalse(prompt.contains("蔚蓝广场2R5C店"))
    }

    @Test
    fun missingFinalRemarkPreservesFieldsAndUsageButRequiresReview() = kotlinx.coroutines.runBlocking {
        val provider = OpenAiCompatibleScreenshotAiProvider(ScreenshotAiProviderId.QWEN) { url ->
            FakeAiConnection(url) { 200 to """{"usage":{"prompt_tokens":123,"completion_tokens":45,"cost":0.002},"choices":[{"message":{"content":"{\"eventType\":\"EXPENSE\",\"merchant\":\"测试商店\",\"categoryHint\":\"餐饮消费/零食水果\",\"productName\":\"零食共10件\",\"amount\":12.5}"}}]}""" }
        }
        val result = provider.analyze(
            com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderConfig(ScreenshotAiProviderId.QWEN, true, "https://fixture.invalid", "fixture"),
            "fixture", com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiRequest("fixture", "test", "test", "测试商店 零食共10件", "零食水果")
        )
        assertTrue(result is com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderResult.Success)
        val parsed = result as com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderResult.Success
        assertEquals("测试商店", parsed.candidate.merchant)
        assertEquals(12.5, parsed.candidate.amount)
        assertEquals(123L, parsed.usage.inputTokens)
        assertEquals(45L, parsed.usage.outputTokens)
        assertEquals(0.002, parsed.usage.costAmount)
        val catalog = com.nanzhufeng.expensecapture.domain.model.CategoryRuntimeCatalog.defaults()
        assertFalse(ScreenshotAiCandidateUsefulness.isComplete(parsed.candidate, catalog))
        assertTrue(ScreenshotAiCandidateUsefulness.missingFields(parsed.candidate, catalog).contains("备注"))
        val decision = com.nanzhufeng.expensecapture.data.screenshot.ScreenshotOrderDecisionCore.decide(
            com.nanzhufeng.expensecapture.data.screenshot.ScreenshotOrderDecisionInput(
                capturedAt = 1000L, candidates = emptyList(), historicalOrders = emptyList(),
                aiCandidate = parsed.candidate, modelRequired = true, modelFailureReason = "缺少有效字段：备注"
            )
        )
        assertEquals(com.nanzhufeng.expensecapture.data.screenshot.ScreenshotLedgerAction.REVIEW_REQUIRED, decision.overallAction)
        assertEquals("测试商店", decision.reviewSuggestion?.draft?.merchant)
        assertEquals(12.5, decision.reviewSuggestion?.draft?.amount)
        assertTrue(decision.eventDecisions.isEmpty())
    }

    @Test
    fun textOnlyProviderDoesNotAcceptUnrelatedMerchant() = kotlinx.coroutines.runBlocking {
        val provider = OpenAiCompatibleScreenshotAiProvider(ScreenshotAiProviderId.QWEN) { url ->
            FakeAiConnection(url) { 200 to """{"choices":[{"message":{"content":"{\"merchant\":\"火星旅行社\",\"amount\":12.5}"}}]}""" }
        }
        val config = com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderConfig(
            ScreenshotAiProviderId.QWEN, true, "https://fixture.invalid", "glm-5.3-flash")
        val result = provider.analyze(config, "test", com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiRequest("fixture", "test", "test", "维达商店 抽纸 实付12.5", "日用品"))
        assertTrue(result is com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderResult.Success)
        org.junit.Assert.assertNull((result as com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderResult.Success).candidate.merchant)
    }

    @Test
    fun malformedScreenshotFieldsReturnFailureWithoutThrowing() = kotlinx.coroutines.runBlocking {
        val provider = OpenAiCompatibleScreenshotAiProvider(ScreenshotAiProviderId.QWEN) { url ->
            FakeAiConnection(url) { 200 to """{"choices":{"unexpected":"private-secret"}}""" }
        }
        val config = com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderConfig(
            ScreenshotAiProviderId.QWEN, true, "https://fixture.invalid", "glm-5.3-flash")
        val result = provider.analyze(config, "test", com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiRequest("fixture", "test", "test", "抽纸 12.5", "日用品"))
        assertTrue(result is com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderResult.Failure)
        assertFalse(result.toString().contains("private-secret"))
    }

    @Test
    fun malformedLearningJsonIsFailureInsteadOfSuccessfulEmptyLearning() = kotlinx.coroutines.runBlocking {
        val provider = OpenAiCompatibleScreenshotAiProvider(ScreenshotAiProviderId.QWEN) { url ->
            FakeAiConnection(url) { 200 to """{"choices":[{"message":{"content":"not json"}}]}""" }
        }
        val config = com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderConfig(
            ScreenshotAiProviderId.QWEN, true, "https://fixture.invalid", "glm-5.3-flash")
        assertTrue(provider.summarizeLedgerCorrections(config, "test", com.nanzhufeng.expensecapture.domain.ai.LedgerLearningAiRequest("日用品", "[]")).isFailure)
    }

    @Test
    fun bothPublicProviderRequestsUseZhipuWireContract() = kotlinx.coroutines.runBlocking {
        val bodies = java.util.Collections.synchronizedList(mutableListOf<kotlinx.serialization.json.JsonObject>())
        val provider = OpenAiCompatibleScreenshotAiProvider(ScreenshotAiProviderId.QWEN) { url ->
            FakeAiConnection(url) { request ->
                val body = kotlinx.serialization.json.Json.parseToJsonElement(request).jsonObject
                bodies.add(body)
                val correct = "enable_thinking" !in body && "thinking" !in body && "temperature" !in body
                if (correct) 200 to """{"choices":[{"message":{"content":"{\"merchant\":\"测试商店\",\"amount\":12.5,\"productName\":\"抽纸\",\"rules\":[]}"}}],"usage":{"prompt_tokens":10,"completion_tokens":5}}"""
                else 400 to """{"error":{"code":"1214","message":"invalid parameter"}}"""
            }
        }
            val config = com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderConfig(
                providerId = ScreenshotAiProviderId.QWEN, enabled = true, baseUrl = "https://fixture.invalid", model = "glm-5.3-flash")
            val screenshot = provider.analyze(config, "synthetic-test-key", com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiRequest("fixture", "test", "test", "测试商店 抽纸 12.5", "日用品", personalClassificationContext = "历史选择：外卖聚餐"))
            assertTrue("$screenshot", screenshot is com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderResult.Success)
            assertEquals("抽纸", (screenshot as com.nanzhufeng.expensecapture.domain.ai.ScreenshotAiProviderResult.Success).candidate.productName)
            val learning = provider.summarizeLedgerCorrections(config, "synthetic-test-key", com.nanzhufeng.expensecapture.domain.ai.LedgerLearningAiRequest("日用品", "[]"))
            assertTrue("$learning", learning.isSuccess)
            assertTrue(bodies.first().toString().contains("历史选择：外卖聚餐"))
            assertEquals(2, bodies.size)
            bodies.forEach { assertEquals("json_object", it.getValue("response_format").jsonObject.getValue("type").jsonPrimitive.content) }
    }

    @Test
    fun zhipuBusinessErrorsDoNotMasqueradeAsStructuredOutputOrRateLimit() {
        val missing = classifyAiHttpFailure(ScreenshotAiProviderId.QWEN, 400,
            """{"error":{"code":"1211","message":"模型不存在 private-secret"}}""")
        assertTrue(missing.message.contains("模型"))
        assertTrue(missing.message.contains("1211"))
        assertFalse(missing.message.contains("结构化"))
        assertFalse(missing.message.contains("private-secret"))
        val balance = classifyAiHttpFailure(ScreenshotAiProviderId.QWEN, 429,
            """{"error":{"code":"1113","message":"欠费"}}""")
        assertTrue(balance.message.contains("余额"))
        assertFalse(balance.retryable)
    }

    @Test
    fun structuredExtractionDisablesProviderDefaultThinking() {
        assertEquals(
            "disabled",
            structuredExtractionOptions(ScreenshotAiProviderId.QWEN)
                .getValue("thinking").jsonObject.getValue("type").jsonPrimitive.content
        )
        assertFalse("enable_thinking" in structuredExtractionOptions(ScreenshotAiProviderId.QWEN))
        assertEquals(
            "disabled",
            structuredExtractionOptions(ScreenshotAiProviderId.DEEPSEEK)
                .getValue("thinking").jsonObject.getValue("type").jsonPrimitive.content
        )
        assertEquals(
            "none",
            structuredExtractionOptions(ScreenshotAiProviderId.OPEN_ROUTER)
                .getValue("reasoning").jsonObject.getValue("effort").jsonPrimitive.content
        )
    }

    @Test
    fun screenshotAndLearningRequestsBothApplyTheSharedLatencyPolicy() {
        val source = File(
            "src/main/java/com/nanzhufeng/expensecapture/data/ai/OpenAiCompatibleScreenshotAiProvider.kt"
        ).readText()

        assertEquals(
            2,
            Regex(Regex.escape("structuredExtractionOptions(providerId, config.model)")).findAll(source).count()
        )
    }

    @Test
    fun transportBudgetAllowsNonThinkingStructuredModelsToFinish() {
        assertTrue(AI_CONNECT_TIMEOUT_MILLIS >= 8_000)
        assertTrue(AI_READ_TIMEOUT_MILLIS >= 30_000)
    }

    @Test
    fun openRouterForbiddenExplainsPermissionInsteadOfHidingBehindHttpCode() {
        val failure = classifyAiHttpFailure(
            ScreenshotAiProviderId.OPEN_ROUTER,
            403,
            """{"error":{"code":403,"message":"permission denied"}}"""
        )

        assertFalse(failure.retryable)
        assertTrue(failure.message.contains("模型访问"))
        assertFalse(failure.message.contains("HTTP 403"))
    }

    @Test
    fun openRouterGuardrailBlockHasActionableDiagnosisWithoutEchoingPayload() {
        val failure = classifyAiHttpFailure(
            ScreenshotAiProviderId.OPEN_ROUTER,
            403,
            """{"error":{"code":403,"message":"Request blocked by guardrail: private-value"}}"""
        )

        assertFalse(failure.retryable)
        assertTrue(failure.message.contains("Guardrail"))
        assertFalse(failure.message.contains("private-value"))
    }

    @Test
    fun rateLimitAndNetworkTimeoutRemainRetryableAndActionable() {
        val rateLimit = classifyAiHttpFailure(ScreenshotAiProviderId.QWEN, 429, "{}")
        val timeout = classifyAiNetworkFailure(
            ScreenshotAiProviderId.DEEPSEEK,
            SocketTimeoutException("timeout")
        )

        assertTrue(rateLimit.retryable)
        assertTrue(rateLimit.message.contains("限流"))
        assertTrue(timeout.retryable)
        assertTrue(timeout.message.contains("90 秒"))
        assertFalse(timeout.message.endsWith("timeout"))
    }
}

private class FakeAiConnection(url: java.net.URL, private val respond: (String) -> Pair<Int, String>) : java.net.HttpURLConnection(url) {
    private val output = java.io.ByteArrayOutputStream()
    private val reply by lazy { respond(output.toString("UTF-8")) }
    override fun getOutputStream() = output
    override fun getResponseCode() = reply.first
    override fun getInputStream() = reply.second.byteInputStream()
    override fun getErrorStream() = reply.second.byteInputStream()
    override fun connect() = Unit
    override fun disconnect() = Unit
    override fun usingProxy() = false
}
