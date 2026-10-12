<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# Screenshot Order Evidence Phase 1 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make the screenshot capture path certify a completed order from typed, multi-feature OCR evidence so a real Meituan long screenshot can be imported without depending on one literal platform token.

**Architecture:** Add a pure Kotlin order-page evidence extractor that consumes `OcrTextCandidate` values, preserves the supporting snippets, and independently derives completion, merchant, settlement total, time and platform confidence. The coordinator will prefer this certified event over legacy platform-specific raw-text branches while leaving the legacy payment/JD/marketplace paths in place for the first vertical slice.

**Tech Stack:** Kotlin, JUnit4, kotlinx-coroutines-test, existing ML Kit OCR candidate model, Room-backed screenshot coordinator.

## Global Constraints

- Screenshot OCR is the primary path; notification rules are not part of this work.
- A screenshot with no order/expected time is valid: order time > expected time > screenshot capture time.
- Platform recognition uses multiple independent evidence classes; absence of one literal platform word must not reject an otherwise proven order.
- Never infer a total from item prices, amount differences, merchant OCR, or a guessed decimal point.
- Classification is independent of platform and must not infer transport from a branch/location name.
- Preserve the dirty worktree. Do not stage, commit, reset, checkout, clean, uninstall, clear data, or run `connectedDebugAndroidTest`.
- JVM assertions run only in a fresh physical ASCII `C:` mirror. The Chinese-path workspace may compile but its JVM runner is not an assertion result.
- No Room migration, backup change, real-device install, or live-ledger mutation belongs to this phase.

---

## Scope boundary

The approved design also requires a durable multi-platform sample manifest, time-source persistence, and later platform matrices. Those are separate deliverables because they can be independently rejected without invalidating the first semantic extractor. This plan implements only the first vertical slice: redacted real evidence fixture, typed extraction, coordinator selection, and narrow regression tests for the current Meituan failure.

### Cross-platform gate added after design review

The coordinator-selection task below is **blocked** until an all-at-once audit of the user-provided order screenshots creates a cross-platform feature baseline. The existing typed extractor is intentionally not wired into ledger writes yet. The gate must document, for every represented platform: brand markers, at least two independent non-brand markers, completion expressions, settlement labels, time labels, and page-region patterns. This prevents the Meituan case from becoming a production-only special rule followed by reactive patches for later platforms.

## File structure

| File | Responsibility |
| --- | --- |
| `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderPageEvidence.kt` | Pure typed field evidence and platform confidence. No database or Android dependency. |
| `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderPageEvidenceTest.kt` | Redacted real long-screenshot fixture and extractor unit tests. |
| `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotEvidenceCoordinator.kt` | Prefer certified typed order evidence; retain legacy branches as fallback. |
| `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotEvidenceCoordinatorTest.kt` | Capture-path regression proving a long Meituan order writes exactly one correct expense. |
| `docs/CURRENT_HANDOFF.md` | Records the narrow result only after tests and any separately-authorized device check have evidence. |

## Interfaces

```kotlin
internal enum class ScreenshotOrderPlatform { MEITUAN, ALIPAY, WECHAT, JD, DOUYIN, UNKNOWN }

internal data class ScreenshotFieldEvidence<T>(
    val value: T,
    val snippets: List<String>,
    val confidence: Int
)

internal data class ScreenshotOrderPageEvidence(
    val completion: ScreenshotFieldEvidence<Boolean>?,
    val merchant: ScreenshotFieldEvidence<String>?,
    val settlementAmount: ScreenshotFieldEvidence<Double>?,
    val timestamp: ScreenshotTransactionTimestamp,
    val platform: ScreenshotFieldEvidence<ScreenshotOrderPlatform>?,
    val productHints: List<String>
) {
    val isCertified: Boolean
    val blockingReason: String
}

internal object ScreenshotOrderPageEvidenceExtractor {
    fun extract(
        candidates: List<OcrTextCandidate>,
        capturedAt: Long
    ): ScreenshotOrderPageEvidence
}
```

The coordinator conversion added in Task 3 must return `null` unless completion is true, merchant is non-empty and non-status text, and exactly one settlement amount is supported. It uses `CategoryClassifier.classifyExpense(merchant, productHints.joinToString(" "), amount)` and maps only a high-confidence `MEITUAN` result to `SourceType.MEITUAN_MONTHLY_PAY`; all other platforms retain the existing `SourceType.IMAGE` until their source mapping is separately verified.

### Task 1: Redacted real-case fixture and failing semantic tests

**Files:**
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderPageEvidenceTest.kt`

**Consumes:** `OcrTextCandidate`, `ScreenshotTransactionTimestamp` and the new extractor interface above.

**Produces:** A stable, PII-free representation of the Find N5 long screenshot `1000153072` and the failure conditions the implementation must satisfy.

- [x] **Step 1: Add the redacted fixture and failing tests**

```kotlin
private const val CAPTURED_AT = 1783918327000L

private fun candidate(text: String) = OcrTextCandidate(
    text = text.trimIndent(),
    spatialText = text.trimIndent(),
    lines = emptyList()
)

private val findN5LongMeituan3072 = listOf(
    candidate(
        """
        尊敬的黑金会员，本单已提前21分钟送达
        星马快送超市(相城店)>
        商品A | 实付¥10.26
        展开商品(共15件)
        实付款 | ¥33.09
        安心闪购
        订单信息
        期望时间 6月30日16:21-16:36
        """
    )
)

@Test
fun `long Meituan order is certified from independent page features`() {
    val result = ScreenshotOrderPageEvidenceExtractor.extract(findN5LongMeituan3072, CAPTURED_AT)

    assertTrue(result.isCertified)
    assertEquals("星马快送超市(相城店)", result.merchant?.value)
    assertEquals(33.09, result.settlementAmount?.value ?: 0.0, 0.001)
    assertEquals(ScreenshotTransactionTimeSource.EXPECTED_TIME, result.timestamp.source)
    assertEquals(ScreenshotOrderPlatform.MEITUAN, result.platform?.value)
}

@Test
fun `settlement total wins over multiple item paid amounts`() {
    val result = ScreenshotOrderPageEvidenceExtractor.extract(findN5LongMeituan3072, CAPTURED_AT)
    assertEquals(listOf(33.09), result.settlementAmount?.let { listOf(it.value) })
}

@Test
fun `completed order without order time falls back to capture time`() {
    val result = ScreenshotOrderPageEvidenceExtractor.extract(
        findN5LongMeituan3072.map { it.copy(text = it.text.replace(Regex("期望时间.*"), "")) },
        CAPTURED_AT
    )
    assertTrue(result.isCertified)
    assertEquals(ScreenshotTransactionTimeSource.CAPTURED_AT, result.timestamp.source)
    assertEquals(CAPTURED_AT, result.timestamp.epochMillis)
}
```

- [x] **Step 2: Run the new test class in the ASCII mirror and confirm it fails because the extractor is absent**

```powershell
$mirror = 'C:\nfg-ecs-screenshot-evidence-phase1-20260713'
Test-Path $mirror  # Expected: False before making a fresh mirror.
```

Create a fresh physical copy that excludes `.git`, `.gradle`, `build` and `verification`, set the Android Studio JBR and SDK variables documented in `docs/local-build-and-device-check.md`, then run:

```powershell
cd C:\nfg-ecs-screenshot-evidence-phase1-20260713
.\gradlew :app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.data.screenshot.ScreenshotOrderPageEvidenceTest --no-daemon
```

Expected: compilation failure mentioning `ScreenshotOrderPageEvidenceExtractor` before production implementation exists. Record the exact outcome; do not treat a Chinese-path runner failure as this expected red result.

### Task 2: Implement the typed order-page evidence extractor

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderPageEvidence.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderPageEvidenceTest.kt`

**Consumes:** `OcrTextCandidate.textVariants()`, `extractScreenshotTransactionTimestamp()`, `CategoryClassifier`, `MerchantNormalizer` and `ParsedExpenseEvent`.

**Produces:** `ScreenshotOrderPageEvidenceExtractor.extract()` and `ScreenshotOrderPageEvidence.toParsedExpenseEvent()` for use by the coordinator.

- [x] **Step 1: Implement the field model and certification contract**

```kotlin
internal val ScreenshotOrderPageEvidence.isCertified: Boolean
    get() = completion?.value == true && merchant != null && settlementAmount != null

internal val ScreenshotOrderPageEvidence.blockingReason: String
    get() = when {
        completion?.value != true -> "订单未证明已完成"
        merchant == null -> "缺少可确认商户"
        settlementAmount == null -> "缺少唯一结算总额"
        else -> ""
    }
```

Build a normalized, de-duplicated line list from every `textVariants()` value. Attach every matched line to `ScreenshotFieldEvidence.snippets`; do not retain address, phone or order-number lines in `productHints`.

- [x] **Step 2: Implement completion, merchant and settlement extraction without platform gates**

```kotlin
private val completionLabels = listOf("订单已完成", "订单己完成", "已送达", "交易成功", "支付成功", "付款成功")
private val settlementPattern = Regex(
    "(?:实付款|合计|台计|支付金额|付款金额|交易金额)\\s*[|｜:：]?[\\s]*[¥￥Yy]?\\s*(\\d+(?:[.．]\\d{1,2}))"
)
private val itemPaidPattern = Regex("(?:商品|规格|数量|实付).{0,48}(?:实付)\\s*[¥￥Yy]?\\s*\\d+(?:[.．]\\d{1,2})")
```

Accept a settlement amount only when all settlement-label matches normalize to one positive decimal value. Exclude matches from an item-paid line. Merchant candidates must come from a header-like line ending in `>`/`＞`, or a `商家`/`收款方` label; reject status, address, payment-method and location-only values. The extractor must never use a product amount as a fallback total.

- [x] **Step 3: Implement platform evidence scoring as independent feature classes**

```kotlin
private fun meituanEvidence(lines: List<String>): ScreenshotFieldEvidence<ScreenshotOrderPlatform>? {
    val brand = lines.filter { it.contains("美团") }
    val membership = lines.filter { it.contains("黑金会员") }
    val service = lines.filter { it.contains("安心闪购") || it.contains("配送骑手") || it.contains("美团快送") }
    val score = brand.size * 8 + membership.size * 4 + service.size * 4
    return when {
        brand.isNotEmpty() || membership.isNotEmpty() && service.isNotEmpty() ->
            ScreenshotFieldEvidence(ScreenshotOrderPlatform.MEITUAN, brand + membership + service, score)
        else -> null
    }
}
```

Create corresponding profile functions for direct brand text of Alipay, WeChat, JD and Douyin, but do not add their order parsing rules in this phase. A platform profile may only return a value when it has a direct brand feature or two independent non-brand feature classes. Return `UNKNOWN` when no profile qualifies; unknown platform must not change `isCertified`.

- [x] **Step 4: Keep ledger-event conversion out of the extractor task**

The initial implementation deliberately stops at typed field evidence. This prevents untested production conversion from entering the codebase. Task 3 first creates a failing coordinator test, then adds the conversion and the coordinator call in one green step.

- [x] **Step 5: Run the extractor test in the ASCII mirror**

```powershell
cd C:\nfg-ecs-screenshot-evidence-phase1-20260713
.\gradlew :app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.data.screenshot.ScreenshotOrderPageEvidenceTest --no-daemon
```

Expected: PASS. The three assertions prove the redacted real case selects 33.09, recognizes Meituan from two independent non-brand features, and uses capture time only when no stronger time appears.

### Task 3: Prefer typed evidence in the capture coordinator

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotEvidenceCoordinator.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotEvidenceCoordinatorTest.kt`

**Consumes:** `ScreenshotOrderPageEvidenceExtractor.extract()`, existing `ScreenshotCapturePersistence`, legacy order/payment parsers.

**Produces:** A verified `ParsedExpenseEvent` for semantic order pages and a specific review reason for incomplete order evidence.

- [ ] **Step 1: Add a failing coordinator regression using the redacted 3072 evidence**

```kotlin
@Test
fun `long Meituan order records certified settlement instead of item amount`() = runTest {
    val store = FakeScreenshotCapturePersistence()
    val coordinator = ScreenshotEvidenceCoordinator(store)

    val decision = coordinator.capture(
        candidate = candidate(3072L),
        recognizedCandidates = findN5LongMeituan3072
    )

    assertEquals(ScreenshotCaptureDecision.IMPORTED, decision)
    assertEquals(1, store.savedEvents.size)
    assertEquals(33.09, store.savedEvents.single().amount, 0.001)
    assertEquals("星马快送超市(相城店)", store.savedEvents.single().merchant)
    assertEquals(SourceType.MEITUAN_MONTHLY_PAY, store.savedEvents.single().sourceType)
}
```

Place the shared redacted fixture in a package-private test helper if both test classes need it; do not duplicate PII-bearing text.

- [ ] **Step 2: Integrate the semantic event before legacy special-case branches**

First add a private conversion function in `ScreenshotEvidenceCoordinator.kt` so it is created only after the failing coordinator regression exists:

```kotlin
private fun ScreenshotOrderPageEvidence.toParsedExpenseEvent(): ParsedExpenseEvent? {
    if (!isCertified) return null
    val amount = checkNotNull(settlementAmount).value
    val merchantValue = checkNotNull(merchant).value
    val category = CategoryClassifier.classifyExpense(merchantValue, productHints.joinToString(" "), amount)
    return ParsedExpenseEvent(
        amount = amount,
        merchant = merchantValue,
        normalizedMerchant = MerchantNormalizer.normalize(merchantValue),
        rawText = "",
        l1Category = category.l1,
        l2Category = category.l2,
        region = Region.CN,
        timestamp = timestamp.epochMillis,
        sourceType = if (platform?.value == ScreenshotOrderPlatform.MEITUAN) SourceType.MEITUAN_MONTHLY_PAY else SourceType.IMAGE,
        eventType = EventType.EXPENSE,
        confidence = 0.88
    )
}
```

Replace the current direct selection block with the following ordering:

```kotlin
val pageEvidence = ScreenshotOrderPageEvidenceExtractor.extract(
    candidates = recognizedCandidates,
    capturedAt = candidate.createdAtMillis
)
val semanticOrderEvent = pageEvidence.toParsedExpenseEvent()
val parsedEvent = when {
    semanticOrderEvent != null -> semanticOrderEvent
    rawText.isCompletedJdOrderPage() -> completedJdOrderEvent
    rawText.isCompletedMarketplaceOrderPage() -> completedMarketplaceOrderEvent
    rawText.isCompletedOrderPage() -> completedOrderEvent
    else -> completedPaymentDetailEvent ?: parseResult.events.singleOrNull()
}
```

In the evaluation block, add the semantic order page before the legacy `isCompletedOrderPage()` failure branch:

```kotlin
pageEvidence.completion?.value == true && semanticOrderEvent == null ->
    Evaluation(ScreenshotCaptureDecision.REQUIRES_REVIEW, pageEvidence.blockingReason)
```

Keep `rawText` persistence, existing unresolved-candidate guard, asset-hash duplicate handling and `ScreenshotOrderEvidence` comparison untouched in this phase.

- [ ] **Step 3: Run the coordinator regression and existing narrow coordinator suite in the ASCII mirror**

```powershell
cd C:\nfg-ecs-screenshot-evidence-phase1-20260713
.\gradlew :app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.data.screenshot.ScreenshotOrderPageEvidenceTest --tests com.nanzhufeng.expensecapture.data.screenshot.ScreenshotEvidenceCoordinatorTest --no-daemon
```

Expected: PASS. Existing payment, refund, JD, marketplace and duplicate tests must remain green; no full OCR/image-import batch is run.

### Task 4: Build-only verification and factual handoff

**Files:**
- Modify: `docs/CURRENT_HANDOFF.md` only after all preceding commands pass.

**Consumes:** Passing ASCII-mirror test XML and original-workspace compiler output.

**Produces:** A bounded verification record that clearly separates source build, ASCII JVM result and any future device result.

- [ ] **Step 1: Compile the original workspace without invoking its broken JVM runner**

```powershell
cd C:\Users\Administrator\Documents\软件开发\ExpenseCaptureSystem
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
$env:ANDROID_HOME='C:\Users\Administrator\AppData\Local\Android\Sdk'
.\gradlew :app:compileDebugUnitTestKotlin --no-daemon
```

Expected: `BUILD SUCCESSFUL`. This is a compile claim only, not a JVM assertion claim.

- [ ] **Step 2: Record only confirmed facts in the handoff**

Add a dated entry that names the new extractor tests, ASCII mirror path and original-workspace compile result. State explicitly that no Find N5 install or ledger mutation occurred in this phase. Do not claim cross-platform coverage or device success.

- [ ] **Step 3: Do not commit**

The shared worktree contains user-owned uncommitted and untracked work. Leave all changes unstaged for the user to review.

## Self-review

### Spec coverage for this phase

- Typed OCR field evidence and settlement-versus-item distinction: Tasks 1–2.
- Multi-feature Meituan recognition without literal `美团快送`: Tasks 1–3.
- Time priority including capture fallback: Tasks 1–2.
- No high-speed-location category inference: Task 2 uses merchant/product-only category inputs and adds no location rule.
- No duplicate ledger entry from the current screenshot: existing duplicate mechanism remains unchanged; Task 3 proves only one first import. The later duplicate/supplement matrix is intentionally a separate phase.
- Device safety and claim separation: Task 4.

### Deliberate next phases, not hidden gaps

- Persisting `timeSource` to Room and migration-safe backup validation.
- Local non-versioned real-image manifest, additional platform profiles and each platform's full matrix.
- Same-order evidence upgrading and duplicate regression using the new typed product fingerprint.
- Find N5 overlay install and user-operated screenshot verification after the relevant platform matrix exists.

### Placeholder and type checks

The plan names every new type, the exact methods consumed by the coordinator, the test class names, the fixture values and the commands. `ScreenshotOrderPageEvidence` is intentionally a new type distinct from existing `ScreenshotOrderEvidence`, which remains the current duplicate comparator until its dedicated phase.
