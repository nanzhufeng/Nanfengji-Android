<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 截图证据自动收录 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (\`- [ ]\`) syntax for tracking.

**Goal:** 在用户一次性授权图片读取后，自动发现启用时刻之后的系统截图，将其交给既有 OCR 证据链，并在证据不足时安全保留诊断而不写入账本。

**Architecture:** 纯 Kotlin 的截图候选筛选器负责水位、目录、重复与权限状态；Android \`MediaStore\` 适配器仅查询 \`Pictures/Screenshots\` 的新 URI。Room 单独保存截图证据，协调器复用 \`ImageTextRecognizer\` 和 \`ImageTextExpenseParser\`，只有完整且无冲突的候选才调用现有仓储去重写入。设置页只负责解释一次性权限、开关和最近裁决。

**Tech Stack:** Kotlin、Jetpack Compose、Room、Android `MediaStore`、`READ_MEDIA_IMAGES`、`READ_MEDIA_VISUAL_USER_SELECTED`、ML Kit OCR、Kotlin Coroutines、JUnit 4。

## Global Constraints

- 最低 Android 10（API 29）、目标 Android 15（API 35）；Find N5 当前为 Android 16。
- Android 的图片读取授权由用户显式一次性确认；App 只查询 \`Pictures/Screenshots\` 启用水位后的新图，绝不扫描历史相册或其他目录。
- 不使用无障碍、MediaProjection、OEM 私有 API、自动点击或抓取其他 App 页面。
- 原图不复制、不上传、不删除；保留 URI、OCR 原文、裁决和关联流水 id。
- 金额、来源、商户、完成状态或 OCR 证据不足时阻止自动入账；不得用金额差或猜测补齐订单详情。
- 不卸载、清数据、重置设备；不默认运行 \`connectedDebugAndroidTest\`。最终只运行 JVM 测试、\`:app:assembleDebug\`、\`adb install -r\` 与 Find N5 手动核对。

---

## 文件结构

- 新建 \`data/screenshot/ScreenshotCapturePreferences.kt\`：开关、水位和已处理 MediaStore id 的本地存储接口。
- 新建 \`data/screenshot/ScreenshotMediaCandidate.kt\`：目录/水位/重复筛选与截图候选数据模型。
- 新建 \`data/screenshot/ScreenshotEvidenceCoordinator.kt\`：OCR、仲裁、持久化与可解释裁决。
- 新建 \`data/db/ScreenshotEvidenceEntity.kt\`、\`ScreenshotEvidenceDao.kt\`：独立于通知证据的截图审计表。
- 修改 \`data/db/AppDatabase.kt\`：数据库升至 v11，增加 v10→v11 迁移。
- 修改 \`ExpenseCaptureApplication.kt\`、\`ExpenseNotificationListenerService.kt\`：注入协调器；通知监听连接和 App 启动时做水位后补偿扫描。
- 修改 \`AndroidManifest.xml\`、\`MainActivity.kt\`、\`ui/settings/SettingsScreen.kt\`、\`viewmodel/CapturePanelViewModel.kt\`：一次权限、来源卡状态、开关、最近裁决与回调。
- 新建 \`data/screenshot/*Test.kt\`：所有纯 Kotlin 规则与协调器的 JVM 回归。
- 修改 \`docs/validation-notification-samples.md\`、\`docs/dev-handoff.md\`：记录真实美团配送通知与美团月付截图的边界、验证结果。

## Task 1: 截图候选规则与授权状态

**Files:**
- Create: \`app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotMediaCandidate.kt\`
- Create: \`app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotCapturePreferences.kt\`
- Test: \`app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotMediaCandidateTest.kt\`

**Interfaces:**
- Produces \`ScreenshotMediaCandidate(id: Long, contentUri: String, relativePath: String, createdAtMillis: Long)\`.
- Produces \`ScreenshotCandidatePolicy.eligibleAfter(...)\` and \`ScreenshotCaptureSettings(enabled, watermarkMillis)\`.
- Later tasks consume the policy before opening any image URI.

- [ ] **Step 1: Write the failing test**

\`\`\`kotlin
@Test fun acceptsOnlyNewImagesInTheSystemScreenshotFolder() {
    val candidate = ScreenshotMediaCandidate(7, "content://media/7", "Pictures/Screenshots/", 2_000)
    assertTrue(ScreenshotCandidatePolicy.eligibleAfter(candidate, watermarkMillis = 1_999, seenIds = emptySet()))
    assertFalse(ScreenshotCandidatePolicy.eligibleAfter(candidate.copy(relativePath = "DCIM/Camera/"), 1_999, emptySet()))
    assertFalse(ScreenshotCandidatePolicy.eligibleAfter(candidate.copy(createdAtMillis = 1_999), 1_999, emptySet()))
}

@Test fun neverProcessesTheSameMediaStoreRowTwice() {
    val candidate = ScreenshotMediaCandidate(7, "content://media/7", "Pictures/Screenshots/", 2_000)
    assertFalse(ScreenshotCandidatePolicy.eligibleAfter(candidate, 1_000, setOf(7)))
}
\`\`\`

- [ ] **Step 2: Run test to verify RED**

Run:

\`\`\`powershell
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
Push-Location Y:\
.\gradlew.bat :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotMediaCandidateTest" --no-daemon
Pop-Location
\`\`\`

Expected: compilation failure because \`ScreenshotMediaCandidate\` and \`ScreenshotCandidatePolicy\` do not exist.

- [ ] **Step 3: Write minimal implementation**

\`\`\`kotlin
data class ScreenshotMediaCandidate(
    val id: Long,
    val contentUri: String,
    val relativePath: String,
    val createdAtMillis: Long
)

object ScreenshotCandidatePolicy {
    private const val SCREENSHOT_PATH = "Pictures/Screenshots/"

    fun eligibleAfter(candidate: ScreenshotMediaCandidate, watermarkMillis: Long, seenIds: Set<Long>): Boolean =
        candidate.relativePath == SCREENSHOT_PATH &&
            candidate.createdAtMillis > watermarkMillis &&
            candidate.id !in seenIds
}
\`\`\`

Implement \`SharedPreferencesScreenshotCapturePreferences\` with an explicit \`enabled\` boolean, a \`watermarkMillis\` written only when enabling, and a bounded set of processed media ids. It exposes a \`StateFlow<ScreenshotCaptureSettings>\` and clears only its own bookkeeping when disabled; it never deletes media.

- [ ] **Step 4: Run test to verify GREEN**

Run the Step 2 command. Expected: PASS.

- [ ] **Step 5: Commit**

\`\`\`powershell
git add -- app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotMediaCandidate.kt app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotCapturePreferences.kt app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotMediaCandidateTest.kt
git commit -m "feat: add screenshot capture policy"
\`\`\`

## Task 2: 截图证据 Room 审计表

**Files:**
- Create: \`app/src/main/java/com/nanzhufeng/expensecapture/data/db/ScreenshotEvidenceEntity.kt\`
- Create: \`app/src/main/java/com/nanzhufeng/expensecapture/data/db/ScreenshotEvidenceDao.kt\`
- Modify: \`app/src/main/java/com/nanzhufeng/expensecapture/data/db/AppDatabase.kt\`
- Test: \`app/src/test/java/com/nanzhufeng/expensecapture/data/db/ScreenshotEvidenceEntityTest.kt\`

**Interfaces:**
- Produces \`ScreenshotEvidenceEntity\` with URI, MediaStore id, OCR text, decision, decision reason and optional linked expense id.
- Produces \`ScreenshotEvidenceDao.observeAll()\` and \`insert()\`.
- Later tasks consume \`AppDatabase.screenshotEvidenceDao()\`.

- [ ] **Step 1: Write the failing test**

\`\`\`kotlin
@Test fun keepsScreenshotIdentityAndExplanationWithoutAFileCopy() {
    val row = ScreenshotEvidenceEntity(
        mediaStoreId = 7,
        contentUri = "content://media/7",
        capturedAt = 2_000,
        observedAt = 2_100,
        rawText = "交易成功 ¥17.50 美团月付",
        decision = ScreenshotCaptureDecision.REQUIRES_REVIEW,
        decisionReason = "缺少可确认商户或订单明细"
    )
    assertEquals("content://media/7", row.contentUri)
    assertNull(row.linkedExpenseId)
}
\`\`\`

- [ ] **Step 2: Run test to verify RED**

Run the Task 1 Gradle command with \`ScreenshotEvidenceEntityTest\`. Expected: compilation failure because screenshot evidence types do not exist.

- [ ] **Step 3: Write minimal implementation**

\`\`\`kotlin
@Entity(
    tableName = "screenshot_evidence",
    indices = [Index(value = ["mediaStoreId"], unique = true)]
)
data class ScreenshotEvidenceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mediaStoreId: Long,
    val contentUri: String,
    val capturedAt: Long,
    val observedAt: Long,
    val rawText: String,
    val parsedAmount: Double? = null,
    val parsedMerchant: String? = null,
    val linkedExpenseId: Long? = null,
    val decision: ScreenshotCaptureDecision,
    val decisionReason: String
)
\`\`\`

Add database version 11 and \`MIGRATION_10_11\` that creates \`screenshot_evidence\` plus its unique \`mediaStoreId\` index. Include it in \`MIGRATIONS\`; add the DAO getter and make existing data-clear remove screenshot evidence only when the existing \`ledger\` selection is true.

- [ ] **Step 4: Run test to verify GREEN**

Run the Task 2 command. Expected: PASS.

- [ ] **Step 5: Commit**

\`\`\`powershell
git add -- app/src/main/java/com/nanzhufeng/expensecapture/data/db app/src/test/java/com/nanzhufeng/expensecapture/data/db/ScreenshotEvidenceEntityTest.kt
git commit -m "feat: persist screenshot evidence"
\`\`\`

## Task 3: MediaStore 扫描、OCR 协调与保守裁决

**Files:**
- Create: \`app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotMediaStore.kt\`
- Create: \`app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotEvidenceCoordinator.kt\`
- Modify: \`app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt\`
- Modify: \`app/src/main/java/com/nanzhufeng/expensecapture/data/notification/ExpenseNotificationListenerService.kt\`
- Test: \`app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotEvidenceCoordinatorTest.kt\`

**Interfaces:**
- Consumes \`ScreenshotCapturePreferences\`, \`ScreenshotEvidenceDao\`, \`ImageTextRecognizer.recognizeOcrCandidatesFromUri\`, and \`ImageTextExpenseParser.parseRecognizedOcrCandidates\`.
- Produces \`ScreenshotEvidenceCoordinator.reconcileNewScreenshots(): ScreenshotReconcileResult\`.
- \`ScreenshotMediaStore.listAfter(watermarkMillis)\` returns candidates only, never bitmap bytes.

- [ ] **Step 1: Write failing coordination tests**

\`\`\`kotlin
@Test fun paymentSuccessScreenshotWithoutMerchantStaysAsEvidence() = runTest {
    val result = coordinator.capture(
        candidate = candidate(7),
        recognizedCandidates = listOf(candidateText("交易成功 ¥17.50\n支付方式 美团月付"))
    )
    assertEquals(ScreenshotCaptureDecision.REQUIRES_REVIEW, result.decision)
    assertEquals(0, persistence.savedEvents.size)
    assertEquals("缺少可确认商户或订单明细", persistence.rows.single().decisionReason)
}

@Test fun completeSingleOrderScreenshotCanUseExistingDedupedLedgerWrite() = runTest {
    val result = coordinator.capture(
        candidate = candidate(8),
        recognizedCandidates = listOf(candidateText("交易成功 ¥17.50\n商户 美团外卖\n实付 ¥17.50"))
    )
    assertEquals(ScreenshotCaptureDecision.IMPORTED, result.decision)
    assertEquals(1, persistence.savedEvents.size)
}
\`\`\`

- [ ] **Step 2: Run test to verify RED**

Run the Task 1 Gradle command with \`ScreenshotEvidenceCoordinatorTest\`. Expected: compilation failure because the coordinator and screenshot decision do not exist.

- [ ] **Step 3: Write minimal implementation**

\`MediaStoreScreenshotMediaStore\` queries \`MediaStore.Images.Media.EXTERNAL_CONTENT_URI\` with projection \`_ID\`, \`DATE_TAKEN\`, \`DATE_ADDED\`, \`RELATIVE_PATH\`; it applies \`RELATIVE_PATH = ?\` and a timestamp lower bound, then maps rows to \`ScreenshotMediaCandidate\`. It does not query any non-screenshot directory.

\`\`\`kotlin
suspend fun reconcileNewScreenshots(): ScreenshotReconcileResult {
    val settings = preferences.settings.value
    if (!settings.enabled || !mediaAccess.hasFullImageAccess()) return ScreenshotReconcileResult.empty()
    return mediaStore.listAfter(settings.watermarkMillis)
        .filter { ScreenshotCandidatePolicy.eligibleAfter(it, settings.watermarkMillis, preferences.processedMediaIds()) }
        .fold(ScreenshotReconcileResult.empty()) { result, candidate -> result + capture(candidate) }
}
\`\`\`

For each candidate, pass its \`contentUri\` to \`ImageTextRecognizer\`, then use \`ImageTextExpenseParser.parseRecognizedOcrCandidates\`. Persist evidence before any ledger write. An event may call \`ExpenseRepository.saveParsedEventIfNew\` only when parsing returns exactly one expense with a nonblank merchant, a positive amount, a completed transaction context and no unresolved OCR candidate decision. The real “交易成功 ¥17.50 / 美团月付” sample stays \`REQUIRES_REVIEW\`; never invent its merchant or items.

Register a \`ContentObserver\` only while auto capture is enabled and full image access is present. Reconcile when the notification listener connects and on application startup; this is catch-up, not a foreground-service guarantee. Mark the MediaStore id processed only after evidence insertion succeeds.

- [ ] **Step 4: Run test to verify GREEN**

Run the Task 3 command. Expected: PASS.

- [ ] **Step 5: Commit**

\`\`\`powershell
git add -- app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt app/src/main/java/com/nanzhufeng/expensecapture/data/notification/ExpenseNotificationListenerService.kt app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotEvidenceCoordinatorTest.kt
git commit -m "feat: capture new screenshot evidence"
\`\`\`

## Task 4: 权限入口、来源卡状态与真实回归

**Files:**
- Modify: \`app/src/main/AndroidManifest.xml\`
- Modify: \`app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt\`
- Modify: \`app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/CapturePanelViewModel.kt\`
- Modify: \`app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt\`
- Modify: \`app/src/main/java/com/nanzhufeng/expensecapture/data/notification/NotificationSourceSetup.kt\`
- Test: \`app/src/test/java/com/nanzhufeng/expensecapture/data/notification/NotificationSourceSetupTest.kt\`
- Test: \`app/src/test/java/com/nanzhufeng/expensecapture/ui/settings/ScreenshotCaptureStatusTest.kt\`
- Modify: \`docs/validation-notification-samples.md\`
- Modify: \`docs/dev-handoff.md\`

**Interfaces:**
- Consumes \`ScreenshotCaptureSettings\` and latest screenshot evidence Flow.
- Produces callbacks \`onEnableScreenshotAutoCapture()\` and \`onDisableScreenshotAutoCapture()\` from settings UI to \`MainActivity\`.
- Produces a notification-source status for order-only evidence distinct from financial verification.

- [ ] **Step 1: Write failing UI/state tests**

\`\`\`kotlin
@Test fun meituanDeliveryEvidenceDoesNotClaimAutomaticLedgerVerification() {
    val setup = NotificationSourceSetupReducer.reduce(
        platform = NotificationSourcePlatform.MEITUAN,
        installedPackages = setOf("com.sankuai.meituan"),
        guidedPlatformIds = setOf(NotificationSourcePlatform.MEITUAN.name),
        evidence = listOf(deliveryEvidence(title = "骑手已接单", text = "骑手正赶往商家"))
    )
    assertEquals(NotificationSourceSetupStatus.ORDER_RECEIVED_PENDING_LEDGER, setup.status)
}

@Test fun fullImageAccessIsRequiredForAutomaticScreenshotCapture() {
    assertEquals("需要允许读取图片", ScreenshotCaptureDisplay.statusText(enabled = true, hasFullAccess = false))
}
\`\`\`

- [ ] **Step 2: Run tests to verify RED**

Run the Task 1 Gradle command with the two test class names. Expected: compilation failure because the display model and order-only status do not exist.

- [ ] **Step 3: Write minimal implementation**

Declare `android.permission.READ_MEDIA_IMAGES` for API 33+, `READ_MEDIA_VISUAL_USER_SELECTED` for API 34+ and `READ_EXTERNAL_STORAGE` with `maxSdkVersion="32"`; do not request video, location or broad storage write permission. In `MainActivity`, use `ActivityResultContracts.RequestMultiplePermissions` for the Android 14+ image and selected-photo permissions. `MediaAccessChecker.hasFullImageAccess()` is true only when `READ_MEDIA_IMAGES` is granted and selected-photo-only access is not the active state. If Android returns selected-photo access or denial, show “需要允许读取图片” and do not scan.

On the existing “图片导入” record-method card, add a grouped screenshot subsection with privacy explanation, enable/disable button, current permission state, latest screenshot decision and a compact “三指截图后自动收录” hint. Keep the existing manual image picker unchanged.

Add \`ORDER_RECEIVED_PENDING_LEDGER\` so a real delivery-only notification becomes “订单通知已收到 · 自动记账未验证”; \`VERIFIED\` requires imported or duplicate financial evidence, not merely any notification row. Retain existing setup navigation and all six source cards.

- [ ] **Step 4: Run JVM regression and build**

\`\`\`powershell
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
$env:ANDROID_HOME='C:\Users\Administrator\AppData\Local\Android\Sdk'
$env:ANDROID_SDK_ROOT=$env:ANDROID_HOME
Push-Location Y:\
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --rerun-tasks --no-daemon
Pop-Location
\`\`\`

Expected: \`BUILD SUCCESSFUL\`.

- [ ] **Step 5: Find N5 overlay install and manual test**

\`\`\`powershell
$adb='C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe'
& $adb -s 3B157F009E800000 install -r app/build/outputs/apk/nanfeng/南枫记-v0.1.0-debug.apk
& $adb -s 3B157F009E800000 shell am start -n com.nanzhufeng.expensecapture/.MainActivity
\`\`\`

Open 设置 → 记录来源 → 图片导入, grant the explicit image permission, take a fresh three-finger screenshot from a payment/order screen without sharing it, wait for the evidence status, then revoke permission and take another screenshot. Verify only the first new screenshot appears as evidence, no original screenshot is deleted, and the real ¥17.50 sample remains a diagnostic rather than a fabricated detailed order.

- [ ] **Step 6: Update validation docs and commit**

Add the sanitized real samples and exact permission/result caveat to \`docs/validation-notification-samples.md\` and \`docs/dev-handoff.md\`.

\`\`\`powershell
git add -- app/src/main/AndroidManifest.xml app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/CapturePanelViewModel.kt app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt app/src/main/java/com/nanzhufeng/expensecapture/data/notification/NotificationSourceSetup.kt app/src/test/java/com/nanzhufeng/expensecapture/data/notification/NotificationSourceSetupTest.kt app/src/test/java/com/nanzhufeng/expensecapture/ui/settings/ScreenshotCaptureStatusTest.kt docs/validation-notification-samples.md docs/dev-handoff.md
git commit -m "feat: add screenshot auto capture controls"
\`\`\`

## Plan Self-Review

- Spec coverage: Task 1 locks folder, waterline and dedupe; Task 2 preserves explainable evidence; Task 3 covers MediaStore, OCR, conservative import and catch-up; Task 4 covers permission UX, source semantics, documentation and Find N5 validation.
- Scope: no accessibility, no order-page scraping, no foreground service, no historical media scan, and no change to the existing manual image importer.
- Type consistency: all downstream tasks consume the Task 1 candidate/settings types and Task 2 DAO; only Task 3 invokes existing OCR and ledger persistence.
