<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# OPPO 截图录入回放与平台验收 Implementation Plan

> **当前执行边界（2026-07-14 20:29）**：Task 1/2 已被现有 `ScreenshotOrderDecisionCore` 架构吸收，不得重新执行；下方“`ScreenshotAnalysisEngine` 唯一生成事件”的描述是历史设计，最终字段、事件、订单身份和去重只由 `ScreenshotOrderDecisionCore` 裁决。现在只继续 Task 3：先完成同一“艾炒酸奶”美团订单的第二张真机截图去重，再切支付宝。动态事实和验收 ID 只看 `docs/CURRENT_HANDOFF.md`。

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 把截图候选、分析事件和持久化写入连成可回放闭环，并在 Find N5 上对所有已安装且能打开已完成交易详情的平台逐一取得真实验收证据。

**Architecture:** `ScreenshotAnalysisEngine` 是唯一生成主事件及附加事件的地方；摘要必须保存该分析事件清单，协调器只写入该清单并明确记录多笔结果。平台识别统一以 `ScreenshotPlatform` 为注册表，注册表给出页面证据、来源映射和 OPPO 验收状态；没有真实截图的平台注册为待验收，不能假称支持。

**Tech Stack:** Kotlin、Room、JUnit4、kotlinx.serialization、Android Debug APK、Find N5 (`3B157F009E800000`)。

**执行状态（2026-07-14 14:38）：** Task 1/2 已并入唯一裁决核心；自动截图、手动选图、多事件去重、统一原因、状态词剥离和修复权限均有回归。最终 APK 已于 14:37 覆盖安装，数据库无损。Task 3 仍未完成：最终包尚缺支付宝、微信、拼多多、京东/白条、滴滴、高德、银联/银行卡、淘宝及含神券包美团订单的新真机截图，不得以历史证据或 JVM 代替。

**最新执行状态（2026-07-14 17:52）：** OPPO 截图反馈链路已完成真实美团系统截图与普通图边界验证；美团另一笔订单已首次写入流水 `13230`，当前只缺同一“艾炒酸奶”订单的第二张新截图验证重复。该项通过后再切支付宝；其余平台仍按 Task 3 标为待验收，不得用旧图回放冒充完成。

## Global Constraints

- 受保护脏工作区：禁止 `reset`、`restore`、`checkout`、`clean`、`stash`、删除未知文件或覆盖无关改动。
- Find N5 只允许 `adb install -r`；禁止卸载、清数据、`pm clear`、`-wipe-data`、删除流水、删除证据或运行 `connectedDebugAndroidTest`。
- 外部平台只能由南烛枫手动打开真实已完成订单/账单详情页并截图；每个平台必须以新的 `screenshot_evidence` 和账本结果验收。
- 自动入账不得猜测金额、商户、时间或总额差；字段不足一律待核对。
- JVM 测试只在 `C:\nfg-ecs-unified-analysis-20260713` 运行；原中文路径只做 `:app:assembleDebug`。
- 不暂存、不提交本工作区已有改动。

---

## 文件职责

- `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotAnalysis.kt`：生成唯一主事件和附加事件。
- `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotAnalysisSummary.kt`：将分析事件数量、金额、商户与来源写入可回读摘要。
- `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotEvidenceCoordinator.kt`：按分析事件清单写入并记录写入/重复数量。
- `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotPlatformEvidenceClassifier.kt`：唯一平台注册表及页面识别规则。
- `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderPageEvidence.kt`：消费注册表，不再维护第二份平台枚举或来源映射。
- `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotFindN5OrderFixtures.kt`：去标识化的真实 Find N5 候选拓扑。
- `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotAnalysisSummaryTest.kt`、`ScreenshotEvidenceCoordinatorTest.kt`、`ScreenshotPlatformEvidenceClassifierTest.kt`：回放、持久化和平台注册回归。
- `docs/CURRENT_HANDOFF.md`、`docs/next-codex-prompt.md`：记录每个平台的真实验收状态，绝不把安装或 JVM 测试写成设备通过。

## Task 1: 固定候选到写入的可回放边界

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotAnalysisSummary.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotAnalysisSummaryTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotEvidenceCoordinatorTest.kt`

**Interfaces:**
- Produces: `ScreenshotAnalysisSummary.events: List<ScreenshotAnalysisEventSummary>`，顺序与 `ScreenshotAnalysisResult.event + additionalEvents` 完全一致。
- Invariant: `events.size == 1 + additionalEvents.size`（主事件为空时为 `additionalEvents.size`）；协调器多笔路径的实际调用次数等于 `events.size`。

- [ ] **Step 1: 写失败回归**

在 `ScreenshotAnalysisSummaryTest` 使用 Find N5 #208 候选夹具写入：

```kotlin
@Test
fun `summary retains the exact events decided from evidence 208`() {
    val analysis = ScreenshotAnalysisEngine.analyze(
        ScreenshotFindN5OrderFixtures.fulaiweiEvidence208Candidates(),
        CAPTURED_AT
    )

    val summary = ScreenshotAnalysisSummaryCodec.decode(
        ScreenshotAnalysisSummaryCodec.encode(analysis, CAPTURED_AT)
    )

    assertEquals(listOf(24.8, 12.0), summary?.events?.map(ScreenshotAnalysisEventSummary::amount))
    assertEquals(listOf("南枫记·示例餐厅(星河中心衔店)", "神券包"), summary?.events?.map(ScreenshotAnalysisEventSummary::merchant))
}
```

在协调器真实夹具测试中追加 `assertEquals(2, store.saveCalls.size)`，证明摘要事件数量和写入调用数量一致。

- [ ] **Step 2: 运行失败测试**

同步这三个测试/生产文件到 ASCII 镜像后运行：

```powershell
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
$env:ANDROID_HOME='C:\Users\Administrator\AppData\Local\Android\Sdk'
Set-Location 'C:\nfg-ecs-unified-analysis-20260713'
.\gradlew.bat :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotAnalysisSummaryTest" --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotEvidenceCoordinatorTest" --no-daemon
```

Expected: 新增摘要断言因 `events` 尚不存在而无法通过；既有测试不应失败。

- [ ] **Step 3: 以最小结构实现摘要事件清单**

在 `ScreenshotAnalysisSummary.kt` 定义：

```kotlin
@Serializable
internal data class ScreenshotAnalysisEventSummary(
    val amount: Double,
    val merchant: String,
    val source: String,
    val eventType: String
)
```

在摘要数据类末尾追加 `val events: List<ScreenshotAnalysisEventSummary> = emptyList()`；编码时只映射 `listOfNotNull(analysis.event) + analysis.additionalEvents`：

```kotlin
events = (listOfNotNull(analysis.event) + analysis.additionalEvents).map { event ->
    ScreenshotAnalysisEventSummary(event.amount, event.merchant, event.sourceType.name, event.eventType.name)
}
```

不修改协调器判定、金额规则或去重规则。

- [ ] **Step 4: 验证并覆盖安装**

重新运行 Step 2 测试；原工作区执行：

```powershell
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
$env:ANDROID_HOME='C:\Users\Administrator\AppData\Local\Android\Sdk'
Set-Location 'C:\Users\Administrator\Documents\软件开发\ExpenseCaptureSystem'
.\gradlew.bat :app:assembleDebug --no-daemon
& 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' -s '3B157F009E800000' install -r 'app\build\outputs\apk\debug\app-debug.apk'
```

Expected: JVM 通过、编译成功、`Success`。随后等待南烛枫在同一美团订单页截图；新证据的 `analysisSummary.events` 必须显示 `[24.8, 12.0]`，否则停止在分析层，不进入写入层。

## Task 2: 统一平台注册与来源映射

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotPlatformEvidenceClassifier.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderPageEvidence.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotAnalysis.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotPlatformEvidenceClassifierTest.kt`

**Interfaces:**
- Produces: `ScreenshotPlatform.sourceType: SourceType` and `ScreenshotPlatform.displayName: String`.
- Invariant: 所有可识别平台均只有一个枚举值；`ScreenshotOrderPageEvidence.platform` 直接使用该值；无独立来源的平台显式映射为 `SourceType.IMAGE`。

- [ ] **Step 1: 写失败映射测试**

```kotlin
@Test
fun `every supported platform has one explicit source mapping`() {
    assertEquals(SourceType.MEITUAN_MONTHLY_PAY, ScreenshotPlatform.MEITUAN.sourceType)
    assertEquals(SourceType.ALIPAY, ScreenshotPlatform.ALIPAY.sourceType)
    assertEquals(SourceType.IMAGE, ScreenshotPlatform.DIDI.sourceType)
    assertEquals(SourceType.IMAGE, ScreenshotPlatform.GAODE.sourceType)
    assertEquals(SourceType.BANK_CARD, ScreenshotPlatform.BANK_CARD.sourceType)
}
```

并删除/替换任何测试中对 `ScreenshotOrderPlatform` 的断言。

- [ ] **Step 2: 收敛类型**

将 `ScreenshotOrderPlatform` 删除；`ScreenshotOrderPageEvidence.platform` 改为 `ScreenshotFieldEvidence<ScreenshotPlatform>?`；在 `ScreenshotPlatform` 枚举定义每个值的 `sourceType`。`ScreenshotAnalysis.toCertifiedEvent` 只读取 `platform?.value?.sourceType ?: SourceType.IMAGE`，删除 `toOrderPlatform()` 和 `toSourceType()`。

保留现有已证实规则：支付宝、微信、京东、美团、拼多多、滴滴、高德、银行卡。淘宝、银联、抖音只有取得 OPPO 真实订单/账单截图后才可加入 `directRules`，不得凭应用安装状态添加关键词。

- [ ] **Step 3: 运行平台与订单页回归**

```powershell
Set-Location 'C:\nfg-ecs-unified-analysis-20260713'
.\gradlew.bat :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotPlatformEvidenceClassifierTest" --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotOrderPageEvidenceTest" --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotEvidenceCoordinatorTest" --no-daemon
```

Expected: 全部通过；任何未注册平台产生 `OTHER` 并进入待核对，不可自动入账。

## Task 3: OPPO 真机平台矩阵

**Files:**
- Modify: `docs/CURRENT_HANDOFF.md`
- Modify: `docs/next-codex-prompt.md`

**Interfaces:**
- Consumes: 每个平台一张新的 Find N5 已完成交易详情截图。
- Produces: `platform | evidence ID | summary.events | decision | linked expense | 状态` 的验收表。

- [ ] **Step 1: 预登记范围**

以 Find N5 已安装应用分组登记：美团、支付宝、拼多多、滴滴、高德、京东金融、淘宝、银联、银行卡（中国银行、招商银行、中信、众安、北京银行、工行、中银香港及 BOC Pay）。未安装微信不列为本机验收对象；银行按“银行卡”解析类别分别留存应用名。

- [ ] **Step 2: 每个平台逐一真机截图并只读核验**

南烛枫回复“已截图”后，读取该次新 `mediaStoreId`、`screenshot_evidence.analysisSummary`、`decisionReason` 和关联流水。每一行仅可标记：`通过`（证据与流水均正确）、`待修复`（证据已保存但字段/写入错误）、`不可验收`（没有已完成交易详情）。不得以 JVM 测试、安装成功或其他平台截图代替。

- [ ] **Step 3: 平台规则的最小闭环**

每出现一个 `待修复` 平台，先把该 `analysisSummary.ocrCandidates` 去标识化加入 `ScreenshotFindN5OrderFixtures.kt`，写失败测试，再只修改该平台注册规则或共同字段提取层；运行 Task 2 命令、编译、`adb install -r`，然后仅重验该平台。

- [ ] **Step 4: 结束门槛**

所有预登记且可验收的平台都具有一条新的真机证据和对应账本结果；美团神券包证据摘要显示两笔 `[24.8, 12.0]` 且账本存在主单与附单；文档逐行标示通过/不可验收原因。未取得真实截图的平台不得宣称完成。

## Plan Review

- 真实 #208 的“JVM 通过而设备单笔”矛盾由 Task 1 的持久化分析事件清单直接验证。
- 订单平台的双枚举/漏映射由 Task 2 删除，已安装但没有真实页面证据的平台不会被伪装为已支持。
- OPPO 上每个平台的结束证据由 Task 3 的新截图、证据回读与账本结果共同构成。
