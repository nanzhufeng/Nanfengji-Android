<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 通知来源独立接入与验证 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 让南枫记的每个已支持消费平台都能独立跳转到系统通知设置，并以真实通知证据而非流水数量展示接入和验证状态。

**Architecture:** 新增纯 Kotlin 的平台注册表和状态归约器，用“安装状态 + 设置引导记录 + 通知证据”生成来源接入状态。用本地偏好保存设置引导记录，以 Room 的通知证据 Flow 驱动“已验证”；MainActivity 负责 Android 设置深链及返回后记录引导完成，Compose 仅呈现状态和回调操作。

**Tech Stack:** Kotlin、Jetpack Compose、Room Flow、SharedPreferences、Android Settings Intent、JUnit 4。

## Global Constraints

- 不卸载、清数据或重置南枫记；不默认运行 `connectedDebugAndroidTest`。
- L1 是生活行为、L2 是场景；转账、收入、退款和非消费必须正确隔离，`TRANSFER` 不计生活支出。
- 不以流水数、金额差或固定规则反推通知接入；`已验证` 只能来自 `notification_evidence` 的真实包名证据。
- 不使用无障碍服务、私有 OEM API 或模拟点击来自动开启其他 App 通知；只允许系统设置深链和清晰人工引导。
- 京东商城、美团和中国银行没有真实格式样本前仅收证据/待验证，不扩大自动入账规则。
- Windows 中文路径验证时使用当前工作区 Gradle Wrapper、Android Studio JBR；JVM 测试可临时 `subst X:` 并加 `-Pksp.incremental=false`。

---

## 文件结构

| 文件 | 职责 |
|---|---|
| `data/notification/NotificationSourceSetup.kt` | 平台注册表、状态枚举、纯函数状态归约器和最近裁决文案。 |
| `data/notification/NotificationSourceSetupStore.kt` | 设置引导记录的接口及 SharedPreferences 实现。 |
| `data/notification/NotificationSourceSetupRepository.kt` | 合并安装状态、引导记录和 Room 证据 Flow。 |
| `data/db/NotificationEvidenceDao.kt` | 提供按变化观察的证据 Flow。 |
| `ExpenseCaptureApplication.kt` | 构造来源接入仓库。 |
| `viewmodel/CapturePanelViewModel.kt` | 将账本来源统计与通知来源接入状态分离后组合到 UI state。 |
| `MainActivity.kt` | 构造 ViewModel；安全跳转具体 App 通知页；返回时写入引导完成记录。 |
| `ui/settings/SettingsScreen.kt` | 自动捕获总览、独立来源卡片、状态和最近裁决展示。 |
| `data/notification/NotificationSourceSetupTest.kt` | 覆盖“未接入/待验证/已验证”和“不能从流水推断”的 JVM 回归。 |

## Task 1: 平台注册表与纯状态归约

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/notification/NotificationSourceSetup.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/notification/NotificationSourceSetupTest.kt`

**Interfaces:**
- Consumes: `NotificationEvidenceEntity`, `NotificationCaptureDecision`。
- Produces: `NotificationSourcePlatform`, `NotificationSourceSetupStatus`, `NotificationSourceSetup`, `NotificationSourceSetupReducer.reduce(...)`。

- [ ] **Step 1: 写入失败测试：有安装包、无引导、无证据时为未接入**

```kotlin
@Test
fun installedPlatform_withoutGuidanceOrEvidence_isNotConnected() {
    val source = NotificationSourceSetupReducer.reduce(
        platform = NotificationSourcePlatform.ALIPAY,
        installedPackages = setOf(NotificationSourcePlatform.ALIPAY.packageName),
        guidedPlatformIds = emptySet(),
        evidence = emptyList()
    )

    assertEquals(NotificationSourceSetupStatus.NOT_CONNECTED, source.status)
}
```

- [ ] **Step 2: 运行失败测试，确认因类型尚不存在而失败**

Run: `X:\gradlew.bat :app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.data.notification.NotificationSourceSetupTest.installedPlatform_withoutGuidanceOrEvidence_isNotConnected -Pksp.incremental=false`

Expected: FAIL，提示 `NotificationSourceSetupReducer` 或相关类型未解析。

- [ ] **Step 3: 追加失败测试：引导完成但无证据为待首条验证；有拒绝证据也为已验证**

```kotlin
@Test
fun guidedPlatform_withoutEvidence_isWaitingForFirstNotification() {
    val source = NotificationSourceSetupReducer.reduce(
        platform = NotificationSourcePlatform.ALIPAY,
        installedPackages = setOf(NotificationSourcePlatform.ALIPAY.packageName),
        guidedPlatformIds = setOf(NotificationSourcePlatform.ALIPAY.name),
        evidence = emptyList()
    )

    assertEquals(NotificationSourceSetupStatus.GUIDED_WAITING_FOR_FIRST_NOTIFICATION, source.status)
}

@Test
fun rejectedEvidenceForPlatform_marksItVerified() {
    val evidence = NotificationEvidenceEntity(
        packageName = NotificationSourcePlatform.BANK_OF_CHINA.packageName,
        appName = "中国银行",
        title = "处理中",
        text = "缴费机构处理中",
        rawText = "缴费机构处理中",
        parsedAmount = 100.0,
        parsedMerchant = null,
        detectedSourceType = SourceType.BANK_CARD,
        eventType = EventType.EXPENSE,
        timestamp = 1L,
        linkedExpenseId = null,
        dedupGroupId = null,
        confidence = 0.9,
        decision = NotificationCaptureDecision.REJECTED_PENDING,
        decisionReason = "交易尚未完成"
    )

    val source = NotificationSourceSetupReducer.reduce(
        platform = NotificationSourcePlatform.BANK_OF_CHINA,
        installedPackages = setOf(NotificationSourcePlatform.BANK_OF_CHINA.packageName),
        guidedPlatformIds = emptySet(),
        evidence = listOf(evidence)
    )

    assertEquals(NotificationSourceSetupStatus.VERIFIED, source.status)
}
```

- [ ] **Step 4: 实现最小注册表和归约器**

```kotlin
enum class NotificationSourceSetupStatus {
    UNAVAILABLE, NOT_CONNECTED, GUIDED_WAITING_FOR_FIRST_NOTIFICATION, VERIFIED
}

enum class NotificationSourcePlatform(
    val displayName: String,
    val packageName: String,
    val guidance: String
) {
    WECHAT_PAY("微信支付", "com.tencent.mm", "支付通知到达后自动验证"),
    ALIPAY("支付宝", "com.eg.android.AlipayGphone", "支付通知到达后自动验证"),
    JD_MALL("京东商城", "com.jingdong.app.mall", "普通订单格式待真实通知验证，不凭包名自动记账"),
    JD_BAITIAO("京东金融 / 白条", "com.jd.jrapp", "仅明确写白条支付的通知才识别为白条来源"),
    MEITUAN("美团", "com.sankuai.meituan", "普通订单格式待真实通知验证，不凭包名自动记账"),
    BANK_OF_CHINA("中国银行", "com.chinamworld.bocmbci", "转账、还款和到账不会计入生活支出")
}
```

`reduce` 必须先按 `packageName` 过滤证据；有证据永远优先于引导记录，未安装永远是 `UNAVAILABLE`。

- [ ] **Step 5: 运行本测试类，确认通过**

Run: `X:\gradlew.bat :app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.data.notification.NotificationSourceSetupTest -Pksp.incremental=false`

Expected: PASS。

- [ ] **Step 6: 审查后做 scoped commit（仅在路径无用户冲突时）**

Run: `git diff -- app/src/main/java/com/nanzhufeng/expensecapture/data/notification/NotificationSourceSetup.kt app/src/test/java/com/nanzhufeng/expensecapture/data/notification/NotificationSourceSetupTest.kt`

只有这两个路径的改动完全属于本功能时执行：`git add -- <上述两个路径>`，`git commit -m "feat: define notification source setup states"`。若工作树中同路径已有用户改动，不提交，记录冲突路径并继续后续任务。

## Task 2: 持久化引导状态与实时证据读取

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/notification/NotificationSourceSetupStore.kt`
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/notification/NotificationSourceSetupRepository.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/NotificationEvidenceDao.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/notification/NotificationSourceSetupTest.kt`

**Interfaces:**
- Consumes: `NotificationEvidenceDao.observeAll(): Flow<List<NotificationEvidenceEntity>>`, `NotificationSourceSetupStore.guidedPlatformIds: StateFlow<Set<String>>`。
- Produces: `NotificationSourceSetupRepository.observeSources(): Flow<List<NotificationSourceSetup>>`, `markSettingsGuided(platformId: String)`。

- [ ] **Step 1: 写入失败测试：引导记录和证据变更都能重新归约来源状态**

```kotlin
@Test
fun repository_promotesGuidedSourceToVerifiedWhenEvidenceArrives() = runTest {
    val store = FakeSetupStore(setOf(NotificationSourcePlatform.ALIPAY.name))
    val evidence = MutableStateFlow(emptyList<NotificationEvidenceEntity>())
    val repository = NotificationSourceSetupRepository(
        installedPackages = { setOf(NotificationSourcePlatform.ALIPAY.packageName) },
        guidedStore = store,
        evidence = evidence
    )

    assertEquals(
        NotificationSourceSetupStatus.GUIDED_WAITING_FOR_FIRST_NOTIFICATION,
        repository.observeSources().first { it.isNotEmpty() }
            .single { it.platform == NotificationSourcePlatform.ALIPAY }.status
    )
    evidence.value = listOf(alipayEvidence())
    assertEquals(
        NotificationSourceSetupStatus.VERIFIED,
        repository.observeSources()
            .first { sources -> sources.single { it.platform == NotificationSourcePlatform.ALIPAY }.status == NotificationSourceSetupStatus.VERIFIED }
            .single { it.platform == NotificationSourcePlatform.ALIPAY }.status
    )
}

private class FakeSetupStore(initialIds: Set<String>) : NotificationSourceSetupStore {
    override val guidedPlatformIds = MutableStateFlow(initialIds)

    override fun markSettingsGuided(platformId: String) {
        guidedPlatformIds.value = guidedPlatformIds.value + platformId
    }
}

private fun alipayEvidence() = NotificationEvidenceEntity(
    packageName = NotificationSourcePlatform.ALIPAY.packageName,
    appName = "支付宝",
    title = "付款成功",
    text = "付款成功",
    rawText = "付款成功",
    parsedAmount = 10.0,
    parsedMerchant = "测试商户",
    detectedSourceType = SourceType.ALIPAY,
    eventType = EventType.EXPENSE,
    timestamp = 1L,
    linkedExpenseId = null,
    dedupGroupId = null,
    confidence = 0.9
)
```

- [ ] **Step 2: 运行失败测试，确认失败源自仓库和 Store 尚不存在**

Run: `X:\gradlew.bat :app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.data.notification.NotificationSourceSetupTest.repository_promotesGuidedSourceToVerifiedWhenEvidenceArrives -Pksp.incremental=false`

Expected: FAIL，提示 `NotificationSourceSetupRepository` 未解析。

- [ ] **Step 3: 实现 Store、Room Flow 和 Repository**

```kotlin
interface NotificationSourceSetupStore {
    val guidedPlatformIds: StateFlow<Set<String>>
    fun markSettingsGuided(platformId: String)
}

@Query("SELECT * FROM notification_evidence ORDER BY id ASC")
fun observeAll(): Flow<List<NotificationEvidenceEntity>>

class NotificationSourceSetupRepository(
    private val installedPackages: () -> Set<String>,
    private val guidedStore: NotificationSourceSetupStore,
    private val evidence: Flow<List<NotificationEvidenceEntity>>
) {
    fun markSettingsGuided(platformId: String) {
        guidedStore.markSettingsGuided(platformId)
    }

    fun observeSources(): Flow<List<NotificationSourceSetup>> = combine(
        guidedStore.guidedPlatformIds,
        evidence
    ) { guided, rows ->
        NotificationSourcePlatform.entries.map { platform ->
            NotificationSourceSetupReducer.reduce(platform, installedPackages(), guided, rows)
        }
    }
}
```

SharedPreferences 实现用 key `notification_source_guided_platforms` 保存 JSON-free 的逗号分隔枚举名；写入后同步更新内存 `MutableStateFlow`。Application 注入 `packageManager` 得到已安装包集合，并将 `database.notificationEvidenceDao()::observeAll` 接入仓库。

- [ ] **Step 4: 运行来源设置与既有通知回归**

Run: `X:\gradlew.bat :app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.data.notification.NotificationSourceSetupTest --tests com.nanzhufeng.expensecapture.data.notification.NotificationCaptureEvaluatorTest --tests com.nanzhufeng.expensecapture.data.notification.NotificationCaptureCoordinatorTest -Pksp.incremental=false`

Expected: PASS。

- [ ] **Step 5: 审查后做 scoped commit（仅在路径无用户冲突时）**

Run: `git diff -- app/src/main/java/com/nanzhufeng/expensecapture/data/notification/NotificationSourceSetupStore.kt app/src/main/java/com/nanzhufeng/expensecapture/data/notification/NotificationSourceSetupRepository.kt app/src/main/java/com/nanzhufeng/expensecapture/data/db/NotificationEvidenceDao.kt app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt`

只有所列改动无用户冲突时执行：`git add -- <上述四个路径>`，`git commit -m "feat: persist notification source setup"`；否则保留工作区并报告阻塞点。

## Task 3: ViewModel 与 Android 设置跳转

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/CapturePanelViewModel.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/viewmodel/CapturePanelUiStateTest.kt`

**Interfaces:**
- Consumes: `NotificationSourceSetupRepository.observeSources()`。
- Produces: `CapturePanelUiState.notificationSourceSetups: List<NotificationSourceSetup>` 和 `CapturePanelViewModel.markNotificationSourceSettingsReturned(platformId: String)`。

- [ ] **Step 1: 写入失败测试：账本来源统计不影响通知来源验证字段**

```kotlin
@Test
fun sourceSetupState_isIndependentFromLedgerSourceStatus() {
    val state = CapturePanelUiState.fromRows(rows = listOf(alipayLedgerRow()))
    assertEquals(1, state.sourceStatuses.single { it.source == SourceType.ALIPAY }.count)
    assertTrue(state.notificationSourceSetups.isEmpty())
}
```

该测试先要求 `CapturePanelUiState` 明确保留独立字段，避免以旧的 `SourceStatus` 充当接入状态。

- [ ] **Step 2: 运行失败测试，确认字段尚未存在**

Run: `X:\gradlew.bat :app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.viewmodel.CapturePanelUiStateTest.sourceSetupState_isIndependentFromLedgerSourceStatus -Pksp.incremental=false`

Expected: FAIL，提示 `notificationSourceSetups` 未解析。

- [ ] **Step 3: 组合双 Flow 并实现安全深链**

```kotlin
val uiState = combine(
    repository.observeExpenses(),
    notificationSourceSetupRepository.observeSources()
) { rows, sources ->
    CapturePanelUiState.fromRows(rows).copy(notificationSourceSetups = sources)
}.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CapturePanelUiState())
```

MainActivity 新增 `pendingNotificationSourcePlatformId: String?`。点击平台卡片时按顺序尝试：

```kotlin
Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
    .putExtra(Settings.EXTRA_APP_PACKAGE, platform.packageName)
```

若 `resolveActivity(packageManager)` 为 null，再尝试：

```kotlin
Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
    .setData(Uri.fromParts("package", platform.packageName, null))
```

仅在 `startActivity` 成功后保存 `pendingNotificationSourcePlatformId`。`onResume` 遇到该 pending id 时调用 `viewModel.markNotificationSourceSettingsReturned(id)`，再清空 pending；若两种 Intent 都无法解析则显示 Snackbar“无法打开该应用的系统设置，请在系统设置中手动开启通知”。

- [ ] **Step 4: 运行 ViewModel 与来源状态回归**

Run: `X:\gradlew.bat :app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.viewmodel.CapturePanelUiStateTest --tests com.nanzhufeng.expensecapture.data.notification.NotificationSourceSetupTest -Pksp.incremental=false`

Expected: PASS。

- [ ] **Step 5: 审查后做 scoped commit（仅在路径无用户冲突时）**

Run: `git diff -- app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/CapturePanelViewModel.kt app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt app/src/test/java/com/nanzhufeng/expensecapture/viewmodel/CapturePanelUiStateTest.kt`

仅在无用户冲突时执行：`git add -- <上述路径>`，`git commit -m "feat: connect notification source settings"`；否则报告准确冲突路径。

## Task 4: 设置页接入体验与诊断呈现

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/ui/theme/AppTypographyTest.kt`（仅在新增文案样式需要度量规则时）

**Interfaces:**
- Consumes: `notificationEnabled: Boolean`、`List<NotificationSourceSetup>`、`onOpenNotificationSourceSettings: (NotificationSourcePlatform) -> Unit`。
- Produces: 自动捕获总览的验证/待验证计数，以及每个平台独立的 `打开通知设置` 操作。

- [ ] **Step 1: 先写纯文案映射失败测试**

在 `NotificationSourceSetupTest.kt` 增加：

```kotlin
@Test
fun statusCopy_distinguishesGuidedWaitingFromVerified() {
    assertEquals(
        "已接入 · 待首条验证",
        NotificationSourceSetupStatus.GUIDED_WAITING_FOR_FIRST_NOTIFICATION.displayText()
    )
    assertEquals("已验证", NotificationSourceSetupStatus.VERIFIED.displayText())
}
```

- [ ] **Step 2: 运行失败测试，确认文案 API 尚不存在**

Run: `X:\gradlew.bat :app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.data.notification.NotificationSourceSetupTest.statusCopy_distinguishesGuidedWaitingFromVerified -Pksp.incremental=false`

Expected: FAIL，提示 `displayText` 未解析。

- [ ] **Step 3: 实现状态文案与 Compose 卡片**

更新 `SettingsScreen` 参数并一路传递 `notificationSourceSetups` 和回调。根卡片显示“已验证 X 个平台 · Y 个待首条验证”；来源页顶部在 `notificationEnabled == false` 时显示“请先开启南枫记通知读取权限”。每张平台卡必须显示：平台名、状态、保守规则说明、最近证据裁决简述和单一主操作“打开通知设置”。

将旧的 `SourceStatusCard` 保留为“账本来源统计”或从来源接入页移出，不能再用“待接入”描述没有流水的平台。卡片间距沿用现有 `SettingCard` 的 16dp 横向留白和成组控件风格，不把 Find N5 内屏额外空间用于无意义放大。

- [ ] **Step 4: 运行本功能相关 JVM 测试并检查编译**

Run: `X:\gradlew.bat :app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.data.notification.NotificationSourceSetupTest --tests com.nanzhufeng.expensecapture.viewmodel.CapturePanelUiStateTest -Pksp.incremental=false`

Expected: PASS。

Run: `X:\gradlew.bat :app:compileDebugKotlin -Pksp.incremental=false`

Expected: BUILD SUCCESSFUL。

- [ ] **Step 5: 审查后做 scoped commit（仅在路径无用户冲突时）**

Run: `git diff -- app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt app/src/main/java/com/nanzhufeng/expensecapture/data/notification/NotificationSourceSetup.kt app/src/test/java/com/nanzhufeng/expensecapture/data/notification/NotificationSourceSetupTest.kt`

仅在无用户冲突时执行：`git add -- <上述路径>`，`git commit -m "feat: guide notification source setup"`；否则报告冲突路径。

## Task 5: 完整验证、Find N5 审计与交接

**Files:**
- Modify: `docs/dev-handoff.md`
- Modify: `docs/decision-log.md`
- Modify: `docs/local-build-and-device-check.md`

**Interfaces:**
- Consumes: 已完成的 JVM、构建和设备检查结果。
- Produces: 可复现的验证记录与未验证真实通知样本清单。

- [ ] **Step 1: 运行完整相关 JVM 回归**

Run: `X:\gradlew.bat :app:testDebugUnitTest -Pksp.incremental=false`

Expected: BUILD SUCCESSFUL，所有 JVM 测试通过。

- [ ] **Step 2: 构建、覆盖安装和启动**

Run: `X:\gradlew.bat :app:assembleDebug -Pksp.incremental=false`

Expected: BUILD SUCCESSFUL，APK 位于 `app/build/outputs/apk/nanfeng/南枫记-v0.1.0-debug.apk`。

Run: `adb -s 3B157F009E800000 install -r app/build/outputs/apk/nanfeng/南枫记-v0.1.0-debug.apk`

Expected: `Success`，不卸载、不清数据。

Run: `adb -s 3B157F009E800000 shell am start -n com.nanzhufeng.expensecapture/.MainActivity`

Expected: MainActivity 前台打开。

- [ ] **Step 3: Find N5 手动审计**

依次打开“设置 → 记录来源”，核对微信、支付宝、京东商城、京东金融/白条、美团、中国银行：点击“打开通知设置”进入正确包名的系统页；返回南枫记后变为“已接入 · 待首条验证”；“已验证”仅在有对应证据时出现。检查折叠外屏与展开内屏的文本是否完整、按钮是否易触及、卡片比例稳定。

- [ ] **Step 4: 更新交接文档**

在 `docs/dev-handoff.md` 写明已实现的逐平台设置深链、三态语义和证据驱动验证；在 `docs/decision-log.md` 记录不采用自动开关/无障碍方案；在 `docs/local-build-and-device-check.md` 记录实际运行的 JVM、构建、安装与 Find N5 检查。禁止写“真实冲突通知样本已验证”，除非当轮确实获得并回归该样本。

- [ ] **Step 5: 整体差异审计和本地合并准备**

Run: `git status --short` 与 `git diff --check`。

只在通知功能路径能从其他用户改动中安全分离、相关测试和设备检查均有证据时，创建精确 scoped commit，并在 `master` 工作树执行普通本地合并。若任何目标路径混有用户未提交改动，停止合并，列出具体文件而不使用 reset、checkout、clean 或自动暂存全部工作树。

## Self-Review

- Spec coverage：Task 1 覆盖平台清单和状态定义；Task 2 覆盖本地引导记录与证据驱动验证；Task 3 覆盖 Android 深链/降级与返回时刷新；Task 4 覆盖设置页面、隐私收敛与 Find N5 比例；Task 5 覆盖回归、设备检查、文档和安全合并。
- Placeholder scan：未使用 TBD、TODO、"implement later" 或“同 Task”类占位；所有代码步骤提供了类型、入口或精确行为。
- Type consistency：`NotificationSourcePlatform`、`NotificationSourceSetupStatus`、`NotificationSourceSetupReducer`、`NotificationSourceSetupStore` 与 `NotificationSourceSetupRepository` 的名称在各任务保持一致；`CapturePanelUiState.notificationSourceSetups` 是 UI 唯一的来源接入输入。
