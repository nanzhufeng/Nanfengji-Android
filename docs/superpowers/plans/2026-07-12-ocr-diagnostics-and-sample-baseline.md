<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

﻿# OCR Diagnostics And Sample Baseline Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build a Debug-only, zero-ledger-write OCR replay tool and use it to produce a reproducible failure matrix for the supplied long-ledger and platform screenshots.

**Architecture:** Add a serializable diagnostic trace around the existing `ImageTextRecognizer`, `ImageTextExpenseParser`, and `ScreenshotEvidenceCoordinator`. Manual-image analysis records the exhaustive import path; transaction analysis runs the production screenshot coordinator against in-memory persistence, so it exercises current parsing and decisions without touching Room, statistics, seen IDs, or source images. A Debug-only Activity displays and exports traces; release builds contain no diagnostic Activity.

**Tech Stack:** Android Kotlin, Jetpack Compose, ML Kit Text Recognition, kotlinx.serialization JSON, JUnit 4, Android instrumentation, PowerShell, ADB.

## Global Constraints

- Project: `C:\Users\Administrator\Documents\软件开发\ExpenseCaptureSystem`.
- Package: `com.nanzhufeng.expensecapture`; visible name and APK remain `南枫记`.
- Preserve all modified and untracked files. Never use `git reset`, `git checkout`, or cleanup commands.
- Originals under `D:\CodexProjects\随手记消费档案\01_原始数据_不可改` and the supplied ZIP are read-only.
- Debug replay must not write Room rows, alter statistics, mark MediaStore IDs seen, or delete images.
- Full OCR stays in App-private diagnostics and is never logged to Logcat by default.
- Execute JVM tests only in a physical `C:` ASCII mirror; report them separately from original-workspace compilation.
- Device install is `adb install -r` only. Never uninstall, clear data, reset, or run `connectedDebugAndroidTest`.
- Existing verified Alipay first-import/duplicate behavior is not manually repeated during each task.
- Every behavior change follows red → green → refactor. Before each commit, stage only the named task files.
- This plan implements Phase 1. Phase 2 parser/platform fixes are written from the failure matrix, not guessed in advance.
- Phase 1 validates file-picker replay. A MediaStore/service/overlay no-op capture mode belongs to the later device-acceptance plan after production analyzers have stable interfaces.

## Verification Environment

```powershell
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
$env:ANDROID_HOME='C:\Users\Administrator\AppData\Local\Android\Sdk'
$env:ANDROID_SDK_ROOT=$env:ANDROID_HOME
```

Create the ASCII mirror once after the first failing test is written:

```powershell
$source='C:\Users\Administrator\Documents\软件开发\ExpenseCaptureSystem'
$mirror='C:\nfg-expensecapture-ocr-stage1-20260712'
if (Test-Path -LiteralPath $mirror) { throw "ASCII mirror already exists: $mirror" }
robocopy $source $mirror /E /XD .git .gradle build verification
if ($LASTEXITCODE -gt 7) { throw "ASCII mirror creation failed: $LASTEXITCODE" }
```

For later runs copy only current-task files into the mirror. Never use `/MIR`.

---

### Task 1: Serializable OCR diagnostic trace

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/diagnostic/OcrDiagnosticTrace.kt`
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/diagnostic/OcrDiagnosticTraceFactory.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/diagnostic/OcrDiagnosticTraceFactoryTest.kt`

**Interfaces:**
- Consumes: `OcrTextCandidate`, `ImageTextParseResult`, optional `ScreenshotCaptureDecision` and `ScreenshotEvidenceEntity`.
- Produces: `OcrDiagnosticTraceFactory.completed(...)`, `failed(...)`, and JSON-safe trace types without Android framework objects.

- [ ] **Step 1: Write the failing factory test**

Create a real OCR candidate with Chinese recognizer, dark-ledger crop, segment coordinates and a spatial line; create one `ParsedExpenseEvent` and one resolved candidate decision. Assert:

```kotlin
assertEquals("sample.jpg", trace.sourceName)
assertEquals("abc123", trace.sourceSha256)
assertEquals(OcrDiagnosticMode.IMAGE_IMPORT, trace.mode)
assertEquals("CHINESE", trace.candidates.single().recognizer)
assertEquals("DARK_LEDGER_CROP", trace.candidates.single().preprocess)
assertEquals(120, trace.candidates.single().segmentTop)
assertEquals("商户：测试商店", trace.candidates.single().lines.single().text)
assertEquals(17.50, trace.parse.events.single().amount, 0.001)
assertEquals("EXPENSE", trace.parse.events.single().eventType)
assertTrue(trace.parse.events.single().includedInSpending)
assertEquals("RESOLVED", trace.parse.decisions.single().status)
assertNull(trace.failure)
```

Also assert a failed trace stores only `stage="OCR"` and `reason="模型处理失败"`, with no exception stack.

- [ ] **Step 2: Verify RED**

Sync Task 1 files to the ASCII mirror and run:

```powershell
Set-Location C:\nfg-expensecapture-ocr-stage1-20260712
.\gradlew.bat :app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.data.diagnostic.OcrDiagnosticTraceFactoryTest --no-daemon
```

Expected: compilation fails because trace types do not exist.

- [ ] **Step 3: Implement the trace types**

Define these exact serializable models:

```kotlin
@Serializable enum class OcrDiagnosticMode { IMAGE_IMPORT, TRANSACTION_SCREENSHOT }

@Serializable
data class OcrDiagnosticLineTrace(
    val text: String, val left: Int, val top: Int, val right: Int, val bottom: Int
)

@Serializable
data class OcrDiagnosticCandidateTrace(
    val recognizer: String,
    val preprocess: String,
    val segmentIndex: Int,
    val segmentCount: Int,
    val segmentTop: Int,
    val segmentBottom: Int,
    val sourceImageWidth: Int,
    val sourceImageHeight: Int,
    val text: String,
    val spatialText: String,
    val lines: List<OcrDiagnosticLineTrace>
)

@Serializable
data class OcrDiagnosticEventTrace(
    val amount: Double,
    val merchant: String,
    val normalizedMerchant: String,
    val timestamp: Long,
    val l1Category: String,
    val l2Category: String,
    val region: String,
    val sourceType: String,
    val eventType: String,
    val includedInSpending: Boolean,
    val confidence: Double,
    val rawText: String
)

@Serializable
data class OcrDiagnosticDecisionTrace(
    val groupId: String,
    val status: String,
    val candidateCount: Int,
    val selectedSource: String,
    val selectedPosition: String,
    val reason: String
)

@Serializable
data class OcrDiagnosticParseTrace(
    val message: String,
    val recognizedTextPreview: String,
    val events: List<OcrDiagnosticEventTrace>,
    val decisions: List<OcrDiagnosticDecisionTrace>,
    val screenshotDecision: String? = null,
    val screenshotReason: String? = null
)

@Serializable data class OcrDiagnosticFailure(val stage: String, val reason: String)

@Serializable
data class OcrDiagnosticTrace(
    val runId: String,
    val sourceName: String,
    val sourceSha256: String,
    val sourceImageWidth: Int,
    val sourceImageHeight: Int,
    val mode: OcrDiagnosticMode,
    val startedAtMillis: Long,
    val completedAtMillis: Long,
    val candidates: List<OcrDiagnosticCandidateTrace>,
    val parse: OcrDiagnosticParseTrace,
    val failure: OcrDiagnosticFailure? = null
)
```

Map every candidate origin and spatial box, all parsed events, every arbitration decision and optional screenshot evidence. `failed(...)` accepts safe stage/reason strings, never a `Throwable`.

- [ ] **Step 4: Verify GREEN and commit**

Run the Task 1 test; expected zero failures. Then:

```powershell
git add -- app/src/main/java/com/nanzhufeng/expensecapture/data/diagnostic/OcrDiagnosticTrace.kt app/src/main/java/com/nanzhufeng/expensecapture/data/diagnostic/OcrDiagnosticTraceFactory.kt app/src/test/java/com/nanzhufeng/expensecapture/data/diagnostic/OcrDiagnosticTraceFactoryTest.kt
git diff --cached --name-only
git commit -m "feat: add structured OCR diagnostic traces"
```

---

### Task 2: In-memory screenshot persistence

**Files:**
- Create: `app/src/debug/java/com/nanzhufeng/expensecapture/debug/diagnostic/DryRunScreenshotCapturePersistence.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/debug/diagnostic/DryRunScreenshotCapturePersistenceTest.kt`

**Interfaces:**
- Consumes: production `ScreenshotCapturePersistence`.
- Produces: `DryRunScreenshotCapturePersistence`, `latestEvidence()`, `evidenceSnapshot()`, and `eventSnapshot()`.

- [ ] **Step 1: Write failing zero-write tests**

```kotlin
val firstId = persistence.insertEvidence(evidence(mediaStoreId = 7L, assetId = "sha"))
assertTrue(firstId > 0)
assertEquals(-1L, persistence.insertEvidence(evidence(mediaStoreId = 7L, assetId = "sha")))

val first = persistence.saveParsedEvent(event(amount = 17.50))
val duplicate = persistence.saveParsedEvent(event(amount = 17.50))
assertTrue(first.inserted)
assertFalse(duplicate.inserted)
assertEquals(1, persistence.eventSnapshot().size)
```

Also prove `listRecentResolvedEvidence(start,end)` returns only imported/duplicate evidence inside the range and never needs Room.

- [ ] **Step 2: Verify RED**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.debug.diagnostic.DryRunScreenshotCapturePersistenceTest --no-daemon
```

Expected: missing Debug persistence.

- [ ] **Step 3: Implement in-memory persistence**

Guard mutable collections with `Mutex`. Enforce media ID uniqueness, assign monotonically increasing evidence IDs, and use:

```kotlin
private data class EventKey(
    val minute: Long,
    val normalizedMerchant: String,
    val amountCents: Long,
    val eventType: EventType
)
```

`saveParsedEvent()` returns an in-memory `NotificationLedgerWriteResult`. `provenDistinctOrder=true` creates a new ID; otherwise a matching key returns `inserted=false`. `repairLinkedAutomaticExpense()` returns false.

- [ ] **Step 4: Verify GREEN and commit**

Run the targeted test, then stage exactly the two Task 2 files and commit:

```powershell
git commit -m "test: add zero-write screenshot replay persistence"
```

---

### Task 3: Diagnostic runner and private JSON store

**Files:**
- Create: `app/src/debug/java/com/nanzhufeng/expensecapture/debug/diagnostic/OcrDiagnosticRunner.kt`
- Create: `app/src/debug/java/com/nanzhufeng/expensecapture/debug/diagnostic/OcrDiagnosticStore.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/debug/diagnostic/OcrDiagnosticStoreTest.kt`
- Test: `app/src/androidTest/java/com/nanzhufeng/expensecapture/data/diagnostic/OcrDiagnosticRunnerInstrumentedTest.kt`

**Interfaces:**
- Consumes: current recognizer/parser/coordinator and Tasks 1–2.
- Produces: `suspend fun run(uri: Uri, sourceName: String, mode: OcrDiagnosticMode): OcrDiagnosticTrace`, `save(trace): File`, `read(file): OcrDiagnosticTrace`, and `export(trace, output)`.

- [ ] **Step 1: Write failing store tests**

Use a temporary root and assert canonical containment, JSON round-trip, full Chinese OCR text, and source-name path traversal resistance:

```kotlin
val file = store.save(trace.copy(sourceName = "../../outside.jpg"))
assertTrue(file.canonicalPath.startsWith(root.canonicalPath + File.separator))
assertEquals(trace.copy(sourceName = "../../outside.jpg"), store.read(file))
assertTrue(ByteArrayOutputStream().also { store.export(trace, it) }
    .toString(Charsets.UTF_8.name()).contains("完整 OCR 原文"))
```

- [ ] **Step 2: Verify RED, then implement the store**

Use:

```kotlin
private val json = Json {
    prettyPrint = true
    encodeDefaults = true
    ignoreUnknownKeys = false
}
```

Write UTF-8 to `<runId>.json.tmp`, then rename to `<runId>.json`. If rename fails, delete only that temporary file and throw `IOException`. Reject reads outside the canonical root.

- [ ] **Step 3: Write failing real-OCR instrumentation tests**

For `snapshot_20260708_Screenshot_2026-07-08-14-46-55-89.jpg`, assert dimensions 1140×6971, non-empty candidates, `LONG_TOP`, multiple segments, monotonic timing and no failure. For a generated completed-payment bitmap in transaction mode, assert a non-null screenshot decision.

- [ ] **Step 4: Implement the runner**

The runner must:

1. Stream SHA-256 and read bitmap bounds separately.
2. Use exhaustive OCR for `IMAGE_IMPORT`, fast screenshot OCR for `TRANSACTION_SCREENSHOT`.
3. Always run `ImageTextExpenseParser.parseRecognizedOcrCandidates`.
4. In transaction mode run `ScreenshotEvidenceCoordinator` with Task 2 persistence, a positive media ID from the first 15 SHA hex digits and `assetId=sha256`.
5. Convert the latest in-memory evidence through Task 1.
6. Use safe failure stages `BOUNDS`, `HASH`, `OCR`, `PARSE`; rethrow `CancellationException`.
7. Never call delete, preferences, Room DAOs, repositories or commit APIs.

- [ ] **Step 5: Verify and commit**

Run the store JVM test in ASCII, compile original Debug test sources, install test APKs with `adb install -r`, then directly execute:

```powershell
& 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' -s emulator-5554 shell am instrument -w -r -e class 'com.nanzhufeng.expensecapture.data.diagnostic.OcrDiagnosticRunnerInstrumentedTest' com.nanzhufeng.expensecapture.test/androidx.test.runner.AndroidJUnitRunner
```

Expected: this class passes. Reopen the App, stage exactly Task 3 files, commit `feat: add zero-write OCR diagnostic runner`.

---

### Task 4: Debug-only replay Activity

**Files:**
- Create: `app/src/debug/AndroidManifest.xml`
- Create: `app/src/debug/java/com/nanzhufeng/expensecapture/debug/OcrDiagnosticActivity.kt`
- Create: `app/src/debug/java/com/nanzhufeng/expensecapture/debug/OcrDiagnosticUiState.kt`
- Create: `app/src/debug/java/com/nanzhufeng/expensecapture/debug/OcrDiagnosticSafetySnapshot.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/debug/OcrDiagnosticUiStateTest.kt`

**Interfaces:**
- Consumes: Task 3 runner/store and current settings visual language.
- Produces: Debug-only Activity with multi-image selection, mode selection, progress, expandable traces and JSON export.
- Produces: a read-only before/after snapshot containing total expense rows, total included-spending cents, screenshot-evidence rows and latest evidence ID.

- [ ] **Step 1: Write failing state-transition tests**

```kotlin
val running = OcrDiagnosticUiState.Idle.start(total = 2)
assertEquals(OcrDiagnosticUiState.Running(current = 0, total = 2), running)
val oneDone = running.append(trace1)
assertEquals(1, oneDone.current)
val finished = oneDone.append(trace2)
assertTrue(finished is OcrDiagnosticUiState.Complete)
assertEquals(listOf(trace1, trace2), finished.traces)
```

Also test failure preserves completed traces and explicit filename/reason.

Test `OcrDiagnosticSafetySnapshot.diff(other)` returns an empty list for identical snapshots and exact field names for changes. The provider reads `database.expenseDao().listAll()` and `database.screenshotEvidenceDao().listAll()` only; it exposes no write method.

- [ ] **Step 2: Verify RED, then implement state and Activity**

Use `OpenMultipleDocuments()` and `CreateDocument("application/json")`; process serially in `lifecycleScope`. The screen must show:

- `图片 OCR 诊断（不写账）`.
- `仅运行识别与裁决；不写流水、不改统计、不删除图片`.
- Modes `图片导入分析` and `单笔截图分析`.
- Per-image progress and elapsed time.
- Source, dimensions, candidates, event count, screenshot decision/failure.
- Expandable recognizer/preprocess/segment/OCR/spatial details.
- `导出当前诊断 JSON`.
- A `数据安全快照` card showing before/after expense count, included-spending cents, evidence count and latest evidence ID; any difference is red and blocks a “无写账验证通过” label.

Reuse gray background, white cards and existing typography. Add no edit, import-confirm, delete, database-browser or network actions.

- [ ] **Step 3: Add the Debug manifest and Settings entry**

Debug manifest:

```xml
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <application>
        <activity
            android:name=".debug.OcrDiagnosticActivity"
            android:exported="false"
            android:windowSoftInputMode="adjustResize" />
    </application>
</manifest>
```

Add `onOpenOcrDiagnostics` to settings functions; render the card only in `if (BuildConfig.DEBUG)`. Launch using:

```kotlin
Intent().setClassName(
    packageName,
    "$packageName.debug.OcrDiagnosticActivity"
).also(::startActivity)
```

- [ ] **Step 4: Verify Debug-only packaging and commit**

```powershell
.\gradlew.bat :app:processDebugMainManifest :app:processReleaseMainManifest :app:compileDebugKotlin :app:compileReleaseKotlin --no-daemon
```

Expected: Activity only in Debug merged manifest. Run UI-state tests, stage exactly Task 4 files, commit `feat: add Debug OCR replay screen`.

---

### Task 5: Immutable sample inventory and representative selection

**Files:**
- Create: `verification/ocr-diagnostics/sample-inventory-2026-07-12.json`
- Create: `verification/ocr-diagnostics/platform-representatives-2026-07-12.json`
- Create: `verification/ocr-diagnostics/README.md`

**Interfaces:**
- Consumes: supplied ZIP, 16 explicit long-image paths and existing baseline README.
- Produces: immutable identities and a reviewable representative list without changing originals.

- [ ] **Step 1: Inventory inputs**

Use .NET ZIP streams and `System.Drawing.Image.FromStream` to record name, group suffix, bytes, dimensions and SHA-256. Record the same plus read-only absolute path for every long image. Sort by group/name and write UTF-8 JSON.

Assert:

```text
ZIP entries = 122
1140x2616 entries = 121
1140x6971 entries = 1
suffix groups = 9 plus one no-suffix image
explicit long images = 16
```

- [ ] **Step 2: Select representatives**

Pass A keeps the earliest image in each suffix group. Pass B assigns every image to:

```text
ALIPAY_BILL_DETAIL
ORDER_DETAIL
FOOD_DELIVERY_DETAIL
RIDE_DETAIL
BANK_OR_WALLET_DETAIL
STORED_VALUE_OR_RECHARGE
REFUND_OR_REPAYMENT
PENDING_OR_FAILED
UNKNOWN_TRANSACTION
NON_TRANSACTION
```

For each layout/state retain a normal and, when present, a boundary sample. Retain every identified same-order multi-page group and different-order/same-amount pair. Every excluded image points to a retained representative with `EXACT_DUPLICATE` or `SAME_LAYOUT_REDUNDANT_CONTENT`.

- [ ] **Step 3: Verify and commit**

Re-read JSON with `ConvertFrom-Json`; assert all 122 ZIP entries and 16 long images occur exactly once and every exclusion points to a valid representative. Document source safety and separate final gates in README. Commit only these three files as `test: inventory OCR real-world samples`.

---

### Task 6: First failure matrix, without parser fixes

**Files:**
- Create: `verification/ocr-diagnostics/failure-matrix-2026-07-12.md`
- Modify: `docs/local-build-and-device-check.md`

**Interfaces:**
- Consumes: Debug replay and selected samples.
- Produces: the first wrong boundary plus at most three falsifiable Phase 2 hypotheses.

- [ ] **Step 1: Build and overlay-install on emulator**

```powershell
.\gradlew.bat :app:compileDebugUnitTestKotlin :app:compileDebugAndroidTestKotlin :app:assembleDebug --no-daemon
& 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' -s emulator-5554 install -r app\build\outputs\apk\nanfeng\南枫记-v0.1.0-debug.apk
& 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' -s emulator-5554 shell am start -n com.nanzhufeng.expensecapture/.MainActivity
```

- [ ] **Step 2: Run the long-image diagnostic pass once**

Run all specified long images, including new 2026-07, in image-import mode. Record trace ID, candidates, preprocessing paths, parsed visible rows/total, expected baseline, unresolved groups and first wrong stage. Do not change parser code or rerun passing images during diagnosis.

- [ ] **Step 3: Run platform representatives**

Run every retained representative in transaction mode. Keep the same in-memory session for same-order sequences. Verify different-order/same-amount pairs are not duplicates solely due to amount/time.

- [ ] **Step 4: Write the matrix**

Every row includes:

```text
SHA-256 | page family | expected event | actual result | first wrong boundary |
direct amount/status/merchant/product/order evidence | trace JSON |
reproducibility | severity | Phase 2 hypothesis
```

Use only `INPUT`, `PREPROCESS`, `OCR`, `PROFILE`, `FIELD_EXTRACTION`, `EVENT_TYPE`, `ARBITRATION`, `DEDUP`, `PERSISTENCE`, `UI_STATISTICS`, or `FEEDBACK`. Keep at most three ranked hypotheses.

- [ ] **Step 5: Validate Find N5 no-write replay**

Overlay-install and start:

```powershell
& 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' -s 3B157F009E800000 install -r app\build\outputs\apk\nanfeng\南枫记-v0.1.0-debug.apk
& 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' -s 3B157F009E800000 shell am start -n com.nanzhufeng.expensecapture/.MainActivity
```

Before/after one long and one transaction replay, record the Debug screen's read-only safety snapshot. Acceptance: expense count, included-spending cents, evidence count and latest evidence ID are unchanged; JSON exists privately; source images remain.

- [ ] **Step 6: Record boundaries and commit**

Update the newest top section of `docs/local-build-and-device-check.md` with separate original-workspace compile, ASCII JVM, emulator instrumentation, emulator replay, Find N5 overlay install and Find N5 no-write replay results. Do not claim parsing is fixed.

Stage only the matrix and build/device doc; commit `test: record OCR failure boundary matrix`.

---

## Phase 1 Completion Gate

Phase 1 completes only when:

- Trace/store JVM tests pass in the ASCII mirror.
- Debug and test source compile in the original Chinese workspace.
- Diagnostic instrumentation passes on `emulator-5554` with real ML Kit.
- Diagnostic Activity exists only in Debug packaging.
- All 122 ZIP images and all specified long images are inventoried.
- Every retained representative and long image has a trace or explicit reproducible input failure.
- Find N5 replay leaves ledger, statistics, screenshot evidence and originals unchanged.
- The matrix identifies the first wrong boundary with no more than three hypotheses.

Do not add platform rules before this gate. Phase 2 must cite failing trace IDs and add real-sample regression tests before changing production parsing.
