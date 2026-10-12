<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# Screenshot-first Capture Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 修复截图订单去重与支付宝付款页收录，并把通知收拢为受支持平台的辅助通道。

**Architecture:** `ScreenshotEvidenceCoordinator` 先生成并比较订单证据，再决定重复、新订单或待核对；`RoomScreenshotCapturePersistence` 只在“新订单”分支写账。通知来源状态只读取通知证据，媒体库查询复用监听目录集合。

**Tech Stack:** Kotlin、Room、Jetpack Compose、Android MediaStore、JUnit4、kotlinx-coroutines-test。

## Global Constraints

- 不删除、批量修改或通过 Codex 直接修正既有用户流水。
- 不确定订单只能保留证据并进入待核对；`IMPORTED` 与 `DUPLICATE` 之外不得删图。
- L1/L2 和金额规则不放宽，不从总额或数值猜测小数点。
- 不运行 `connectedDebugAndroidTest`；当前中文路径的 JVM runner 问题必须与断言失败分开报告。
- APK 名称与显示名保持 `南枫记`。

---

### Task 1: 订单证据模型与失败回归

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderEvidence.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotEvidenceCoordinatorTest.kt`

**Interfaces:**
- Produces: `ScreenshotOrderEvidence.from(rawText, event): ScreenshotOrderEvidence?`。
- Produces: `ScreenshotOrderComparison` with `SAME_ORDER`, `DISTINCT_ORDER`, `AMBIGUOUS`, `NO_COMPARISON`。

- [ ] **Step 1: Write failing tests**
  - 同订单的 `泰记`/`奏记`、相同 ¥17.50 和 `共4件` 应比较为 `SAME_ORDER`。
  - 同商户同金额但 `共2件` 与 `共4件` 应比较为 `DISTINCT_ORDER`。
  - 只有相同金额和模糊商户的样本应比较为 `AMBIGUOUS`。
  - 支付宝“苏州供电公司 / 付款成功 / ¥10.00”应在协调器中生成事件。

- [ ] **Step 2: Run the focused JVM test**
  - Run: `./gradlew.bat :app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.data.screenshot.ScreenshotEvidenceCoordinatorTest --no-daemon`
  - Expected: 新断言因模型/规则尚不存在而失败；若 runner 以 `ClassNotFoundException` 初始化失败，记录为既有环境阻塞。

- [ ] **Step 3: Implement the minimal evidence parser and comparison**
  - Canonicalize exact cents, optional platform tag, order number, item count and content tokens.
  - Return `SAME_ORDER` only with a strong exact order id or sufficient independent matching anchors.
  - Return `DISTINCT_ORDER` for conflicting item counts or stable content; return `AMBIGUOUS` rather than guessing.

- [ ] **Step 4: Run the focused test again**
  - Run the command from Step 2.
  - Expected: assertions pass when the runner is available; otherwise compilation must reach test execution without Kotlin errors.

### Task 2: 将订单裁决接入截图持久化

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/ScreenshotEvidenceDao.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotEvidenceCoordinator.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/RoomScreenshotCapturePersistence.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotEvidenceCoordinatorTest.kt`

**Interfaces:**
- `ScreenshotCapturePersistence` receives an order-aware save request and returns `IMPORTED`, `DUPLICATE`, or `REQUIRES_REVIEW` with optional linked expense id.
- `ScreenshotEvidenceDao` exposes recent imported/duplicate evidence inside a bounded capture-time window.

- [ ] **Step 1: Write failing capture tests**
  - First and second variants of the same `泰记`/`奏记` order must leave one saved event and mark the second evidence `DUPLICATE`.
  - `共2件` then `共4件` must leave two saved events even inside ten minutes.
  - ambiguous near-neighbor must not add a second saved event and must be `REQUIRES_REVIEW`.

- [ ] **Step 2: Run the focused test**
  - Run the Task 1 command and observe expected assertion failures.

- [ ] **Step 3: Implement bounded evidence lookup and order-aware write**
  - Inspect only recent imported/duplicate screenshot evidence.
  - Link a confirmed duplicate to the previous expense; bypass generic merchant/time dedup only after `DISTINCT_ORDER` is proven.
  - Persist an explicit Chinese decision reason for confirmed duplicate and ambiguity.

- [ ] **Step 4: Run the focused test again**
  - Run the Task 1 command; distinguish assertion output from the known runner initialization failure.

### Task 3: 支付宝证据门槛与目录查询

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotEvidenceCoordinator.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotAutoCaptureManager.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotWatchPathsTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotEvidenceCoordinatorTest.kt`

- [ ] **Step 1: Write failing tests**
  - 支付宝完成支付页无平台字面名但有“苏州供电公司 / 付款成功 / ¥10.00”应能入账。
  - `ScreenshotWatchPaths` 的 MediaStore 路径集合必须同时含 `Pictures/Screenshots/` 和 `DCIM/Screenshots/`。

- [ ] **Step 2: Run the focused test**
  - Run the Task 1 command; run the watch-path test in the same Gradle invocation.

- [ ] **Step 3: Implement the minimal rules**
  - 将供电、电费、水费、燃气、缴费作为具体生活服务语义，不以平台字面名作为必要条件。
  - 让 `listAfter()` 按统一的相对目录集合查询，不改变“只处理启用后新截图”的水位线策略。

- [ ] **Step 4: Run focused tests again**
  - Run the Task 1 command plus `ScreenshotWatchPathsTest`.

### Task 4: 通知辅助过滤与状态文案

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/notification/ExpenseNotificationListenerService.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/notification/NotificationSourceSetup.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/notification/NotificationSourceSetupRepository.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/notification/NotificationSourceSetupTest.kt`

- [ ] **Step 1: Write failing tests**
  - 截图证据不能令支付宝的通知卡变成“已验证”。
  - 支持包集合包含六个平台且排除 Clash 包。
  - 通知状态和说明明确含“通知辅助”或“系统通知”，不把设置引导表述为付款成功验证。

- [ ] **Step 2: Run the focused notification test**
  - Run: `./gradlew.bat :app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.data.notification.NotificationSourceSetupTest --no-daemon`

- [ ] **Step 3: Implement minimal filtering and copy changes**
  - 在服务入口过滤非 `NotificationSourcePlatform` 包名；受支持包的未知文本仍交给协调器。
  - 删除截图驱动通知状态的依赖；截图卡在设置页先于通知辅助区，并说明普通截图静默跳过。

- [ ] **Step 4: Run the focused notification test again**
  - Run the command from Step 2.

### Task 5: 编译、覆盖安装与展开内屏审计

**Files:**
- Modify only when verification发现真实缺陷：相关 Compose UI 文件和对应测试。

- [ ] **Step 1: Compile and assemble**
  - Run: `./gradlew.bat :app:compileDebugUnitTestKotlin :app:assembleDebug --no-daemon` with the documented JBR and SDK environment variables.

- [ ] **Step 2: Overlay-install and launch Find N5**
  - Run documented `adb -s 3B157F009E800000 install -r` and `am start` commands.
  - Do not uninstall, clear data, reset the app, or run instrumentation.

- [ ] **Step 3: Audit only the unverified expanded-inner-screen pages**
  - Check 流水、记一笔、设置其余页和导入报告 for complete information, touch spacing and stable proportions.
  - Record only observed UI facts; do not call existing calendar/chart/source-card verification newly complete.

