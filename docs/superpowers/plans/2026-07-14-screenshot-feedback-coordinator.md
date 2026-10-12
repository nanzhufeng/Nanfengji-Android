<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# Screenshot Feedback Coordinator Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 在 Find N5 上让消费订单截图于系统截图完成后 800ms 内可靠显示唯一首提示，同时保持普通截图全程静默，且不改变最终 OCR、唯一裁决、去重和账本结果。

**Architecture:** 新增 `ScreenshotFeedbackCoordinator`，让 FileObserver 与 ContentObserver 只提交统一截图信号，由协调器独占 capture key、时钟、预判状态和浮层状态。MediaStore item 事件直接进入反馈协调器，不再等待串行 `reconcile()`；预判优先于完整 OCR，最多占用既有 800ms 窗口。

**Tech Stack:** Kotlin、Android ContentObserver/FileObserver/MediaStore、Kotlin Coroutines、ML Kit Chinese Text Recognition、WindowManager、JUnit 4、Gradle。

## Global Constraints

- 工作区是受保护的脏工作区；禁止 `reset`、`restore`、`checkout`、`clean`、`stash`、删除未知文件或覆盖无关改动。
- 单主代理、一次一事；不创建子代理，不创建新 worktree。
- Find N5 只允许 `adb install -r`；禁止卸载、`pm clear`、清数据和仪器化重装。
- 从系统截图完成时间起，必须在 `800ms` 内完成“显示处理中提示 / 全程静默”的裁决；`overlay_attached` 必须实际发生在 800ms 内。
- 普通图片、预判超时和预判错误全程静默；完整识别只显示最终结果。
- 首提示不决定商户、金额、订单身份、分类、去重或最终事件；最终业务结论仍只由 `ScreenshotOrderDecisionCore` 裁决。
- 配送、完成、取消等状态不参与提示资格、录入或去重。
- 实现文件与既有脏改动重叠，不自动提交实现代码；每个任务以定向测试、`git diff --check` 和文件清单作为审查边界。

---

## File Structure

- Create `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotFeedbackCoordinator.kt`：纯状态机、capture key、信号合并、预判单次执行和等待接口。
- Create `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotFeedbackCoordinatorTest.kt`：OPPO 无 FileObserver、重复信号、时钟、超时和 OCR 优先级红绿回归。
- Modify `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotMediaCandidate.kt`：增加可空 `displayName`，作为文件/媒体统一 key。
- Modify `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotAutoCaptureManager.kt`：直接处理 MediaStore item 信号、提交文件信号、完整 OCR 等待预判、最终状态收口。
- Modify `app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/ImageTextRecognizer.kt`：复用并预热唯一预判中文识别器。
- Modify `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotCaptureOverlay.kt`：记录实际 `addView` 成功/失败时刻并支持 capture key。
- Modify `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotAutoCaptureService.kt`：服务启动时预热预判识别器。
- Modify `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotMediaCandidateTest.kt`、`ScreenshotWatchPathsTest.kt`、`ScreenshotProcessingFeedbackWindowTest.kt`：固定 display name、事件来源和 800ms 边界。
- Modify `docs/CURRENT_HANDOFF.md`、`docs/next-codex-prompt.md`：记录真实验证状态和下一平台，不把 JVM/安装外推为真机完成。

---

### Task 1: 建立唯一反馈状态机

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotFeedbackCoordinator.kt`
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotFeedbackCoordinatorTest.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotProcessingFeedbackWindow.kt`

**Interfaces:**
- Consumes: `OcrTextCandidate`、`ScreenshotProcessingFeedbackWindow`、`CoroutineScope`、只读 `open: () -> InputStream`。
- Produces: `ScreenshotFeedbackSignal`、`ScreenshotFeedbackSource`、`ScreenshotFeedbackOutcome`、`ScreenshotCaptureClock.resolve()`、`ScreenshotFeedbackCoordinator.submit(signal)`、`awaitBeforeFullOcr(captureKey)`、`finish(captureKey)`、`clear()`。

- [ ] **Step 1: 写 OPPO 仅媒体事件的失败测试**

```kotlin
@Test
fun `media item signal starts one probe without a file observer`() = runTest {
    val probes = mutableListOf<String>()
    val prompts = mutableListOf<String>()
    val coordinator = coordinator(
        probe = { signal -> probes += signal.captureKey; meituanCandidates() },
        show = { signal, _, _ -> prompts += signal.captureKey }
    )

    coordinator.submit(
        signal(
            key = "Screenshot_2026-07-14-16-31-14-08.jpg",
            source = ScreenshotFeedbackSource.MEDIA_INSERTED,
            capturedAt = 1_000L,
            signalAt = 1_120L
        )
    )

    assertEquals(listOf("Screenshot_2026-07-14-16-31-14-08.jpg"), probes)
    assertEquals(listOf("Screenshot_2026-07-14-16-31-14-08.jpg"), prompts)
}
```

- [ ] **Step 2: 写同图双信号、超时和完整 OCR 等待测试**

```kotlin
@Test
fun `file and media signals for the same display name probe only once`() = runTest {
    var probeCount = 0
    val coordinator = coordinator(probe = { probeCount++; meituanCandidates() })
    coordinator.submit(signal("same.jpg", ScreenshotFeedbackSource.FILE_COMPLETED, 1_000L, 1_020L))
    coordinator.submit(signal("same.jpg", ScreenshotFeedbackSource.MEDIA_INSERTED, 1_000L, 1_080L))
    assertEquals(1, probeCount)
}

@Test
fun `probe at the hard deadline stays silent`() = runTest {
    val prompts = mutableListOf<String>()
    val coordinator = coordinator(now = { 1_800L }, show = { signal, _, _ -> prompts += signal.captureKey })
    val outcome = coordinator.submit(signal("late.jpg", ScreenshotFeedbackSource.MEDIA_INSERTED, 1_000L, 1_100L))
    assertTrue(prompts.isEmpty())
    assertEquals(ScreenshotFeedbackOutcome.SILENT_TIMEOUT, outcome)
}

@Test
fun `full OCR waits until the probe finishes`() = runTest {
    val probeGate = CompletableDeferred<Unit>()
    val coordinator = coordinator(probe = { probeGate.await(); meituanCandidates() })
    val submit = async { coordinator.submit(signal("wait.jpg", ScreenshotFeedbackSource.MEDIA_INSERTED, 1_000L, 1_050L)) }
    val fullOcr = async { coordinator.awaitBeforeFullOcr("wait.jpg"); "full" }
    assertFalse(fullOcr.isCompleted)
    probeGate.complete(Unit)
    submit.await()
    assertEquals("full", fullOcr.await())
}

private fun coordinator(
    now: () -> Long = { 1_100L },
    probe: suspend (ScreenshotFeedbackSignal) -> List<OcrTextCandidate> = { meituanCandidates() },
    show: (ScreenshotFeedbackSignal, Long, Long) -> Unit = { _, _, _ -> }
) = ScreenshotFeedbackCoordinator(
    probe = probe,
    isLikelyTransaction = { candidates -> candidates.any { "实付" in it.text && "订单" in it.text } },
    showProcessing = show,
    nowMillis = now
)

private fun signal(
    key: String,
    source: ScreenshotFeedbackSource,
    capturedAt: Long,
    signalAt: Long
) = ScreenshotFeedbackSignal(
    captureKey = key,
    source = source,
    capturedAtMillis = capturedAt,
    signalAtMillis = signalAt,
    open = { ByteArrayInputStream(byteArrayOf(1)) }
)

private fun meituanCandidates() = listOf(
    OcrTextCandidate(
        text = "美团订单\n实付¥32.93",
        spatialText = "美团订单\n实付¥32.93",
        lines = emptyList()
    )
)

@Test
fun `capture clock falls back to the OPPO file name when media time is invalid`() {
    val resolved = ScreenshotCaptureClock.resolve(
        mediaDateTakenMillis = 1_784_017_877_180L,
        displayName = "Screenshot_2026-07-14-16-31-14-08_meituan.jpg",
        signalAtMillis = 1_784_017_874_180L,
        zoneId = ZoneId.of("Asia/Shanghai")
    )
    assertEquals(1_784_017_874_080L, resolved.capturedAtMillis)
    assertEquals(ScreenshotCaptureClockSource.FILE_NAME, resolved.source)
}
```

- [ ] **Step 3: 在 ASCII 镜像运行红测**

Run:

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotFeedbackCoordinatorTest" --rerun-tasks --no-daemon
```

Working directory: `C:\nfg-ecs-unified-analysis-20260713`

Expected: FAIL，原因是 `ScreenshotFeedbackCoordinator`、信号和结果类型尚不存在。

- [ ] **Step 4: 实现最小状态机**

```kotlin
internal enum class ScreenshotFeedbackSource { FILE_COMPLETED, MEDIA_INSERTED }
internal enum class ScreenshotFeedbackOutcome { PROBING, PROMPTED, SILENT_IRRELEVANT, SILENT_TIMEOUT, FINAL }

internal data class ScreenshotFeedbackSignal(
    val captureKey: String,
    val source: ScreenshotFeedbackSource,
    val capturedAtMillis: Long?,
    val signalAtMillis: Long,
    val open: () -> InputStream
)

internal enum class ScreenshotCaptureClockSource { MEDIA_DATE_TAKEN, FILE_NAME, SIGNAL_UNKNOWN }
internal data class ResolvedScreenshotCaptureClock(
    val capturedAtMillis: Long,
    val source: ScreenshotCaptureClockSource
)
internal object ScreenshotCaptureClock {
    fun resolve(
        mediaDateTakenMillis: Long?,
        displayName: String?,
        signalAtMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): ResolvedScreenshotCaptureClock
}

internal class ScreenshotFeedbackCoordinator(
    private val probe: suspend (ScreenshotFeedbackSignal) -> List<OcrTextCandidate>,
    private val isLikelyTransaction: (List<OcrTextCandidate>) -> Boolean,
    private val showProcessing: (ScreenshotFeedbackSignal, Long, Long) -> Unit,
    private val nowMillis: () -> Long = System::currentTimeMillis
) {
    suspend fun submit(signal: ScreenshotFeedbackSignal): ScreenshotFeedbackOutcome
    suspend fun awaitBeforeFullOcr(captureKey: String)
    fun finish(captureKey: String)
    fun clear()
}
```

实现要求：用 `Mutex` 保护最多 64 个 entry；entry 内保存一个 `CompletableDeferred<ScreenshotFeedbackOutcome>`。首个信号创建窗口并执行预判，后续同 key 信号只等待同一 deferred；预判预算耗尽返回 `SILENT_TIMEOUT`，非消费返回 `SILENT_IRRELEVANT`，命中时调用一次 `showProcessing`。预判异常必须记录异常类型并完成为 `SILENT_TIMEOUT`，不能让等待完整 OCR 的 deferred 悬挂。`ScreenshotCaptureClock` 优先接受正数且不晚于 signal 2 秒以上的 MediaStore 时间，否则按 OPPO 文件名的末尾两位百分秒解析，最后才回退 signal 并标记 `SIGNAL_UNKNOWN`。

- [ ] **Step 5: 运行绿测与时间窗口测试**

Run:

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotFeedbackCoordinatorTest" --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotProcessingFeedbackWindowTest" --rerun-tasks --no-daemon
```

Expected: PASS，0 failures。

- [ ] **Step 6: 审查任务边界**

Run:

```powershell
git diff --check -- app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotFeedbackCoordinator.kt app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotProcessingFeedbackWindow.kt app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotFeedbackCoordinatorTest.kt
```

Expected: exit 0；不提交实现代码，避免把重叠的历史脏改动一起提交。

---

### Task 2: 把文件和 MediaStore 事件接入同一入口

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotMediaCandidate.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotAutoCaptureManager.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotMediaCandidateTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotWatchPathsTest.kt`

**Interfaces:**
- Consumes: Task 1 的 `ScreenshotFeedbackCoordinator` 与 `ScreenshotFeedbackSignal`。
- Produces: `ScreenshotMediaCandidate.displayName: String?`、`handleMediaStoreChange(uri, signalAtMillis)`、文件名/媒体名统一的 `captureKey`。

- [ ] **Step 1: 写媒体名称和统一 key 红测**

```kotlin
@Test
fun `media display name matches file observer capture key`() {
    val candidate = ScreenshotMediaCandidate(
        id = 7L,
        contentUri = "content://media/7",
        relativePath = "Pictures/Screenshots/",
        createdAtMillis = 1_000L,
        displayName = "Screenshot_2026-07-14-16-31-14-08.jpg"
    )
    assertEquals("Screenshot_2026-07-14-16-31-14-08.jpg", candidate.feedbackCaptureKey())
}
```

- [ ] **Step 2: 运行红测**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotMediaCandidateTest" --rerun-tasks --no-daemon`

Expected: FAIL，`displayName` 或 `feedbackCaptureKey` 不存在。

- [ ] **Step 3: 扩展候选并查询 `_DISPLAY_NAME`**

```kotlin
data class ScreenshotMediaCandidate(
    val id: Long,
    val contentUri: String,
    val relativePath: String,
    val createdAtMillis: Long,
    val displayName: String? = null
)

internal fun ScreenshotMediaCandidate.feedbackCaptureKey(): String =
    displayName?.takeIf(String::isNotBlank) ?: "MediaStore#$id"
```

在 `listAfter()` projection 中加入 `MediaStore.Images.Media.DISPLAY_NAME`，并把 cursor 值写入候选；不改变 `createdAtMillis` 的账目含义。

- [ ] **Step 4: 让 ContentObserver item 事件先提交反馈再请求录入**

```kotlin
private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
    override fun onChange(selfChange: Boolean) = handleChange(null)
    override fun onChange(selfChange: Boolean, uri: Uri?) = handleChange(uri)

    private fun handleChange(uri: Uri?) {
        val signalAt = System.currentTimeMillis()
        feedbackScope.launch {
            handleMediaStoreChange(uri, signalAt)
            requestReconcile()
        }
    }
}
```

`handleMediaStoreChange` 在 URI 指向 item 时只查询该行的 `_ID / _DISPLAY_NAME / DATE_TAKEN / RELATIVE_PATH`；URI 为空或为 collection 时，从 `listAfter(watermark)` 中选最新且未 seen 的候选。仅当路径属于 `ScreenshotWatchPaths.mediaStoreRelativeDirectories()` 时提交 `MEDIA_INSERTED`。若 item URI 暂不可读，在剩余窗口内延迟 40ms 重试一次；不在周期脉冲中补发提示。

- [ ] **Step 5: 文件完成事件提交同一信号**

文件事件使用 `screenshotFile.name` 作为 key、回调时间作为临时 `capturedAtMillis`，先 `feedbackCoordinator.submit()`，再请求 MediaScanner 和 reconcile。不得再直接调用旧 `beginProcessingFeedbackPreflight`。

- [ ] **Step 6: 完整 OCR 等待对应预判并在最终收口**

在 `eligibleCandidates.forEach` 中：

```kotlin
val captureKey = candidate.feedbackCaptureKey()
feedbackCoordinator.awaitBeforeFullOcr(captureKey)
val result = ingestion.runAutomatic(/* existing arguments unchanged */)
// every terminal branch
feedbackCoordinator.finish(captureKey)
```

删除 `reconcile()` 内基于 `candidate.createdAtMillis` 的 MediaStore 兜底预判，避免批处理队列再次拥有首提示权。

`stopObserving()` 必须调用 `feedbackCoordinator.clear()`，完成所有等待中的 deferred 并取消预判任务；不得删除外部截图或证据。

- [ ] **Step 7: 运行候选、观察路径和协调器回归**

Run:

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotMediaCandidateTest" --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotWatchPathsTest" --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotFeedbackCoordinatorTest" --rerun-tasks --no-daemon
```

Expected: PASS，0 failures。

---

### Task 3: 预热 OCR、禁止竞争并记录浮层真实结果

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/ImageTextRecognizer.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotCaptureOverlay.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotAutoCaptureService.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotAutoCaptureManager.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotFeedbackCoordinatorTest.kt`

**Interfaces:**
- Consumes: Task 1/2 的唯一反馈协调器。
- Produces: `ImageTextRecognizer.warmPromptPreflightRecognizer()`、复用的 `recognizePromptPreflightCandidatesFromInput()`、浮层 attached/failed 日志。

- [ ] **Step 1: 写预判先于完整 OCR 的红测**

扩展 Task 1 的等待测试，记录顺序必须严格等于 `probe-start, probe-finish, full-ocr-start`；预判超时时顺序必须为 `probe-start, probe-timeout, full-ocr-start`。

- [ ] **Step 2: 运行红测**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotFeedbackCoordinatorTest" --rerun-tasks --no-daemon`

Expected: FAIL，当前完整 OCR 未等待统一预判。

- [ ] **Step 3: 复用并预热中文识别器**

在 `ImageTextRecognizer` 中增加：

```kotlin
private val promptRecognizerMutex = Mutex()
private val promptRecognizer by lazy {
    TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
}

suspend fun warmPromptPreflightRecognizer() = promptRecognizerMutex.withLock {
    val bitmap = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
    try {
        runCatching {
            promptRecognizer.processToOcrCandidate(
                InputImage.fromBitmap(bitmap, 0),
                OcrRecognitionEvidence(
                    recognizerKind = OcrRecognizerKind.CHINESE,
                    preprocessKind = OcrPreprocessKind.SOURCE,
                    segmentIndex = 1,
                    segmentCount = 1,
                    segmentTop = 0,
                    segmentBottom = 8,
                    sourceImageWidth = 8,
                    sourceImageHeight = 8
                )
            )
        }
    }
    finally { bitmap.recycle() }
}
```

`recognizePromptPreflightCandidatesFromInput()` 使用同一 mutex 和 recognizer，不再每张图 `getClient()/close()`；完整 OCR 仍使用现有独立识别器，但由 manager 保证在预判完成或超时后才开始。

- [ ] **Step 4: 服务启动预热**

`ScreenshotAutoCaptureService.onCreate()` 中用 `serviceScope.launch { ImageTextRecognizer.warmPromptPreflightRecognizer() }` 启动预热。先注册观察器，不因预热阻塞服务启动；冷启动期间若 800ms 内无法可靠完成仍按规则静默。

- [ ] **Step 5: 记录 WindowManager 实际 attached/failed**

让 `ScreenshotCaptureOverlay.showProcessingAt()` 接收 `captureKey/capturedAtMillis/signalAtMillis`。`windows.addView()` 成功后记录 `overlay_attached` 和两个 elapsed；失败记录异常类型。只有 `addView` 成功才可在真机验收中认定提示已显示。

- [ ] **Step 6: 运行截图反馈回归**

Run:

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.screenshot.*" --rerun-tasks --no-daemon
```

Expected: 截图包全部通过，0 failures；记录实际测试总数。

---

### Task 4: 原工作区构建、覆盖安装和美团真机验收

**Files:**
- Verify: `app/build/outputs/apk/debug/app-debug.apk`
- Modify after evidence: `docs/CURRENT_HANDOFF.md`
- Modify after evidence: `docs/next-codex-prompt.md`

**Interfaces:**
- Consumes: Task 1-3 的完整反馈链路。
- Produces: Find N5 上可复核的 MediaStore ID、结构化提示时间线、最终裁决和账本差异。

- [ ] **Step 1: 同步相关文件到 ASCII 镜像并跑完整截图包**

只机械同步 Task 1-3 实际修改的文件到 `C:\nfg-ecs-unified-analysis-20260713`，核对 SHA-256 一致后运行截图包。不得覆盖镜像中与本任务无关的文件。

- [ ] **Step 2: 原中文路径强制构建**

Run:

```powershell
.\gradlew.bat :app:assembleDebug --rerun-tasks --no-daemon
```

Expected: `BUILD SUCCESSFUL`，exit 0。计算 APK SHA-256。

- [ ] **Step 3: 覆盖安装并恢复后台监听**

```powershell
adb -s 3B157F009E800000 install -r app\build\outputs\apk\debug\app-debug.apk
adb -s 3B157F009E800000 shell am start -n com.nanzhufeng.expensecapture/.MainActivity
adb -s 3B157F009E800000 shell input keyevent HOME
```

Expected: install `Success`；`ScreenshotAutoCaptureService` 为 `isForeground=true`；不卸载、不清数据。

- [ ] **Step 4: 美团同页真实截图验收**

截图前记录账本总数/最大 ID 并清理本任务日志缓冲；南烛枫在同一美团订单页截图后，只读提取：

- MediaStore/capture key；
- `signal_received → probe_started → probe_finished → overlay_attached → final_decision`；
- 每阶段距截图时间与距信号时间；
- evidence 决策、关联流水、账本总数和统计差异。

Acceptance: `overlay_attached <= capturedAt + 800ms`；最终仍为 `DUPLICATE`；账本数量和统计不增加。

- [ ] **Step 5: 普通截图静默验收**

Acceptance: 有发现与 `SILENT_IRRELEVANT` 或 `SILENT_TIMEOUT` 日志，无 `overlay_attached`，无 evidence、无账本新增。

- [ ] **Step 6: 更新动态交接**

只把实际真机证据写入 `CURRENT_HANDOFF.md` 顶部；若未通过，明确第一个错误边界并保留当前任务。更新 `next-codex-prompt.md` 为下一张平台页面，不得把自动测试或安装成功写成真机通过。

---

### Task 5: 恢复 OPPO 平台矩阵

**Files:**
- Read/continue: `docs/superpowers/plans/2026-07-14-oppo-screenshot-replay-and-platform-rollout.md`
- Modify: `docs/CURRENT_HANDOFF.md`

**Interfaces:**
- Consumes: Task 4 已在 Find N5 通过的统一反馈链路。
- Produces: 每个平台“首次录入、同单重复、UI/统计、提示时序”的真机证据。

- [ ] **Step 1: 从美团继续既有平台顺序**

每个平台只接受真实可打开的消费详情页；先验首次结果，再验同一订单重复。不存在可验页面时标为“不可验收”，不伪造样本、不重放旧图冒充新截图。

- [ ] **Step 2: 对每个平台执行同一验收矩阵**

要求同时证明：后台发现、800ms 提示或静默裁决、OCR 字段、唯一核心动作、证据、账本/UI、统计、重复不新增。任何一项缺失均保持未完成。

- [ ] **Step 3: 完成审计**

逐项对照用户目标和平台计划；只有 OPPO 上所有可验平台都取得完整真机证据，且不可验平台有明确外部原因时，才允许结束总任务并调用目标完成状态。
