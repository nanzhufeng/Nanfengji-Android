<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# Unified Notification Capture Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 将真实平台通知和模拟通知统一经过可留证、可解释、可去重的捕获链路，只有证据充分的已完成事件才能自动写入流水。

**Architecture:** 新增纯 Kotlin 裁决器与捕获协调器。监听服务只负责提取 Android 通知字段并把它交给协调器；协调器总是写通知证据，只有 `IMPORTED` 结果才请求现有仓储写流水。Room 的 `notification_evidence` 表增加通知身份和裁决字段，迁移现有用户数据库而不清除账本。

**Tech Stack:** Kotlin、Jetpack Compose、Room 2.6.1、Kotlin coroutines、JUnit 4、Android NotificationListenerService。

## Global Constraints

- 产品显示名与交付 APK 必须保持 `南枫记`，包名必须保持 `com.nanzhufeng.expensecapture`。
- 原始金额、币种、来源、商户、备注、通知证据必须保留；L1 是生活行为，L2 是场景，商户只辅助。
- `TRANSFER`、收入、退款、还款和任何不确定通知不计生活支出。
- 证据不足只进入诊断，不得猜测写入账本；不得用总额或数量差补数据。
- 不卸载、清数据、重置 App；不默认运行 `connectedDebugAndroidTest`。
- Windows 中文路径的 JVM 测试通过临时 `subst X:` 运行，Java 使用 Android Studio JBR，并传递 `-Pksp.incremental=false`。

---

### Task 1: 建立通知裁决模型与状态闸门

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/notification/NotificationCapturePayload.kt`
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/notification/NotificationCaptureDecision.kt`
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/notification/NotificationCaptureEvaluator.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/parser/SourceRuleMatcher.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/notification/NotificationCaptureEvaluatorTest.kt`

**Interfaces:**
- Produces `NotificationCapturePayload(packageName, appName, notificationKey, channelId, channelName, title, text, timestamp)`.
- Produces `NotificationCaptureEvaluation(decision, reason, parsedEvent)` where `parsedEvent` is non-null only for an importable event.
- `NotificationCaptureDecision` contains `IMPORTED`, `DUPLICATE`, `REQUIRES_REVIEW`, `REJECTED_PENDING`, `REJECTED_FAILURE`.

- [ ] **Step 1: Write failing evaluator tests**

```kotlin
@Test fun processingPaymentIsRetainedWithoutLedgerEvent() {
    val evaluation = NotificationCaptureEvaluator.evaluate(payload(text = "缴费机构处理中，预计48小时内到账成功，金额¥100.00"))
    assertEquals(NotificationCaptureDecision.REJECTED_PENDING, evaluation.decision)
    assertNull(evaluation.parsedEvent)
}

@Test fun completedJdFinancePaymentUsesVerifiedPackageMapping() {
    val evaluation = NotificationCaptureEvaluator.evaluate(payload(packageName = "com.jd.jrapp", text = "白条支付成功，交易金额¥599.00，商户：京东自营"))
    assertEquals(NotificationCaptureDecision.IMPORTED, evaluation.decision)
    assertEquals(SourceType.JD_BAITIAO, evaluation.parsedEvent!!.sourceType)
}
```

- [ ] **Step 2: Run the evaluator test and verify RED**

Run from temporary `X:` mapping:

```powershell
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
.\gradlew.bat -Pksp.incremental=false :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.notification.NotificationCaptureEvaluatorTest"
```

Expected: compilation fails because evaluator and decision types do not exist.

- [ ] **Step 3: Add minimal evaluator and verified source mapping**

```kotlin
private val pendingKeywords = listOf("处理中", "预计", "待支付", "受理中", "到账中")
private val failureKeywords = listOf("失败", "取消", "关闭", "超时")

fun evaluate(payload: NotificationCapturePayload): NotificationCaptureEvaluation {
    val raw = "${payload.title} ${payload.text}"
    if (pendingKeywords.any(raw::contains)) return NotificationCaptureEvaluation(REJECTED_PENDING, "交易尚未完成")
    if (failureKeywords.any(raw::contains)) return NotificationCaptureEvaluation(REJECTED_FAILURE, "交易失败或取消")
    val event = NotificationParser.parse(payload.packageName, payload.title, payload.text, payload.timestamp)
        ?: return NotificationCaptureEvaluation(REQUIRES_REVIEW, "来源、金额或事件类型证据不足")
    if (event.eventType == EventType.ABNORMAL) return NotificationCaptureEvaluation(REQUIRES_REVIEW, "通知未证明交易已完成")
    return NotificationCaptureEvaluation(IMPORTED, "已取得来源、金额和完成状态", event)
}
```

保留 `com.jd.jrapp` 作为通知证据包名；只有正文明确包含“京东白条”或“白条支付”才命中 `JD_BAITIAO`。不得仅凭京东金融包名自动归类。

- [ ] **Step 4: Re-run evaluator test and verify GREEN**

Run the command from Step 2. Expected: all evaluator tests pass.

- [ ] **Step 5: Extend cases before leaving the task**

Add one failing-and-green test each for unknown platform, failed payment, repayment, refund and transfer. Assert non-spending events retain their actual `EventType`, while pending/failed notifications have no parsed event.

### Task 2: 持久化全部通知证据并建立完整模拟链路

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/notification/NotificationCaptureCoordinator.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/NotificationEvidenceEntity.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/Converters.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/AppDatabase.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/NotificationEvidenceDao.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/notification/NotificationCaptureCoordinatorTest.kt`

**Interfaces:**
- `NotificationCaptureCoordinator.capture(payload): NotificationCaptureDecision` always writes one `NotificationEvidenceEntity`.
- Constructor consumes `NotificationEvidenceDao`, `ExpenseRepository`, and `NotificationCaptureEvaluator`.
- Evidence fields added in database v10: `notificationKey`, `channelId`, `channelName`, `decision`, `decisionReason`; all legacy rows receive safe empty/default values.

- [ ] **Step 1: Write failing coordinator tests using real evaluator and fake sinks**

```kotlin
@Test fun duplicateNotificationWritesEvidenceButOnlyOneLedgerRow() = runTest {
    coordinator.capture(completedPayload(notificationKey = "same-key"))
    coordinator.capture(completedPayload(notificationKey = "same-key"))
    assertEquals(2, evidenceSink.rows.size)
    assertEquals(NotificationCaptureDecision.IMPORTED, evidenceSink.rows[0].decision)
    assertEquals(NotificationCaptureDecision.DUPLICATE, evidenceSink.rows[1].decision)
    assertEquals(1, ledgerSink.savedEvents.size)
}
```

- [ ] **Step 2: Run the coordinator test and verify RED**

Run the same Gradle command as Task 1, replacing the test class. Expected: compilation fails because the coordinator does not exist.

- [ ] **Step 3: Add coordinator and v10 migration**

The coordinator must insert evidence for every result. For `IMPORTED`, call `saveParsedEventIfNew`; map its `null` result to `DUPLICATE`, otherwise store the inserted id in `linkedExpenseId`. For every non-import decision, leave `linkedExpenseId = null` and do not call the ledger repository.

```sql
ALTER TABLE notification_evidence ADD COLUMN notificationKey TEXT NOT NULL DEFAULT '';
ALTER TABLE notification_evidence ADD COLUMN channelId TEXT NOT NULL DEFAULT '';
ALTER TABLE notification_evidence ADD COLUMN channelName TEXT NOT NULL DEFAULT '';
ALTER TABLE notification_evidence ADD COLUMN decision TEXT NOT NULL DEFAULT 'REQUIRES_REVIEW';
ALTER TABLE notification_evidence ADD COLUMN decisionReason TEXT NOT NULL DEFAULT '';
```

Increase Room database version to 10, add `MIGRATION_9_10`, register it in `MIGRATIONS`, and add converters for `NotificationCaptureDecision`.

- [ ] **Step 4: Re-run coordinator and existing parser tests**

Run both test classes. Expected: all pass; no ledger entry is created for processing, failure or unknown-source evidence.

- [ ] **Step 5: Add a direct instrumentation regression without running it by default**

Update `NotificationCaptureSimulationInstrumentedTest` to construct the coordinator with its in-memory Room database and verify evidence decisions plus included spending rows. Compile it with `:app:compileDebugAndroidTestKotlin`; do not install or run it in this task.

### Task 3: 接入 Android 通知监听与固定回归样本

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/notification/ExpenseNotificationListenerService.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt`
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/data/notification/NotificationGoldenSamples.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/notification/NotificationCaptureCoordinatorTest.kt`
- Modify: `docs/validation-notification-samples.md`

**Interfaces:**
- Listener builds a `NotificationCapturePayload` using `sbn.packageName`, `sbn.key`, `notification.channelId`, extracted title/text, `sbn.postTime` and the app label resolved through `PackageManager`.
- `ExpenseCaptureApplication.notificationCaptureCoordinator` is the sole production entry point for automatic notification persistence.

- [ ] **Step 1: Write failing golden-sample parameter tests**

```kotlin
NotificationGoldenSamples.all.forEach { sample ->
    val decision = coordinator.capture(sample.payload)
    assertEquals(sample.expectedDecision, decision)
    assertEquals(sample.expectedLedgerRows, ledgerSink.savedEvents.size)
}
```

Include confirmed WeChat, Alipay, verified 京东金融白条; processing “预计 48 小时到账”; repayment; refund; transfer; and duplicated Alipay notification. Tag each as `SYNTHETIC` in the documentation until a real Find N5 notification has replaced it.

- [ ] **Step 2: Run golden-sample test and verify RED**

Run the targeted JVM test. Expected: missing fixture compilation failure.

- [ ] **Step 3: Wire listener and add fixtures**

Do not parse and save directly inside `onNotificationPosted`. Replace it with one background `notificationCaptureCoordinator.capture(payload)` call. Do not log raw notification text. Update the validation document with columns for package, channel, source quality (`SYNTHETIC`/`REAL_FIND_N5`), decision and evidence id.

- [ ] **Step 4: Re-run targeted unit suite and Android-test compilation**

```powershell
.\gradlew.bat -Pksp.incremental=false :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.notification.*" --tests "com.nanzhufeng.expensecapture.data.parser.NotificationParserTest"
.\gradlew.bat :app:compileDebugAndroidTestKotlin
```

Expected: both commands exit 0. Do not run instrumentation.

### Task 4: 完整验证与真实样本交接

**Files:**
- Modify: `docs/dev-handoff.md`
- Modify: `docs/decision-log.md`
- Modify: `docs/validation-notification-samples.md`

- [ ] **Step 1: Run relevant JVM tests from the temporary ASCII path**

```powershell
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
subst X: 'C:\Users\Administrator\Documents\软件开发\.worktrees\expense-capture-system\ExpenseCaptureSystem'
try { Set-Location X:\; .\gradlew.bat -Pksp.incremental=false :app:testDebugUnitTest } finally { subst X: /D }
```

Expected: exit code 0. If a failure occurs, stop and investigate before build/install.

- [ ] **Step 2: Assemble delivery APK**

```powershell
.\gradlew.bat :app:assembleDebug
```

Expected: exit code 0 and `app/build/outputs/apk/nanfeng/南枫记-v0.1.0-debug.apk` exists.

- [ ] **Step 3: Overlay-install and reopen only after all local checks pass**

```powershell
adb -s 3B157F009E800000 install -r app/build/outputs/apk/nanfeng/南枫记-v0.1.0-debug.apk
adb -s 3B157F009E800000 shell am start -n com.nanzhufeng.expensecapture/.MainActivity
```

Expected: install succeeds and app is foregrounded. Do not uninstall, clear data or run `connectedDebugAndroidTest`.

- [ ] **Step 4: Update handoff state without overstating maturity**

Record: synthetic unified notification regression is implemented and run; real Find N5 notification formats remain a required sample-validation gate. Do not write the feature as fully mature until real samples cover each enabled platform.

## Plan Review

- Spec coverage: Tasks 1–3 cover source confirmation, status gating, complete evidence, duplicate explanation and golden samples. Task 4 covers safe build, installation and maturity wording.
- No-placeholder review: every task names files, interfaces, test behavior and verification commands.
- Type consistency: listener emits `NotificationCapturePayload`; evaluator returns `NotificationCaptureEvaluation`; coordinator persists `NotificationCaptureDecision` and uses existing `ExpenseRepository.saveParsedEventIfNew` for the ledger effect.
