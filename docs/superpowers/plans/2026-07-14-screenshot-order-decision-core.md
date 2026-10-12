<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 截图订单唯一判定核心 Implementation Plan

> **已废止，禁止执行。** 本计划仍包含完成状态门槛、分散判定和已被真机反证的旧假设。唯一有效设计入口为 `docs/superpowers/specs/2026-07-14-screenshot-order-decision-core-design.md` V2；须等待南烛枫完成书面复核后重写实施计划。

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 让 Find N5 的福来魏美团订单以真实 OCR 候选拓扑稳定入账，并把所有截图订单页收敛为一个可解释的最终判定。

**Architecture:** 保留 `ScreenshotOrderPageEvidenceExtractor` 作为订单字段的主证据源，但让它按 OCR 来源和页面锚点选取商户，低优先级裁剪文本不能否决完整中文候选。新增 `ScreenshotOrderDecision` 作为唯一的可写/待核对结论与原因码；旧紧凑订单、商城、支付详情和兼容解析只允许处理完全没有订单页字段的页面，不能独立覆盖订单页结论或错误原因。

**Tech Stack:** Kotlin、JUnit4、kotlinx.serialization、Room 既有证据表、Android Gradle Plugin；JVM 定向测试在 ASCII 镜像执行，真机仅 `adb install -r`。

## Global Constraints

- 工作区是受保护的脏工作区：不得执行 `reset`、`restore`、`checkout`、`clean`、`stash`、删除未知文件，或覆盖未列在本计划的改动。
- 仅处理截图订单判定；不得调整分类词库、金额解析、小数点规则、时间规则、去重阈值、数据库迁移或历史流水。
- 真实设备不得卸载、清数据、`pm clear`、`-wipe-data`、删除证据或运行 `connectedDebugAndroidTest`。
- 不引入全局简繁转换或模糊商户去重；商户优先级只在截图订单字段解析器中生效。
- 每次写入前后只同步本计划点名的文件到 `C:\nfg-ecs-unified-analysis-20260713`，并用 SHA-256 核对；不得镜像整个脏工作区。
- 不暂存或提交既有工作区改动；本计划不含 Git 提交步骤，除非南烛枫另行授权。

---

## 文件职责

- `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotFindN5OrderFixtures.kt`：去标识化的真实 Find N5 OCR 候选拓扑，供字段、判定和协调器测试共享。
- `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderPageEvidence.kt`：只负责从候选中提取完成、商户、金额、时间和平台字段；商户按来源/锚点优先级收敛。
- `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderDecision.kt`：唯一的订单结论、原因码、字段补充结构以及主订单/神券包事件构造。
- `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotAnalysis.kt`：编排原始 OCR、主字段和旧解析器的字段补充；不再以旧提取器返回 `null` 生成原因。
- `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotAnalysisSummary.kt`：持久化原因码及缺失/冲突字段，兼容历史没有这些字段的摘要。
- `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderPageEvidenceTest.kt`：字段收敛的单元回归。
- `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderDecisionTest.kt`：唯一判定、原因码和旧补充优先级的单元回归。
- `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotEvidenceCoordinatorTest.kt`：真实候选拓扑从分析到证据写入/两条流水的回归。
- `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotAnalysisSummaryTest.kt`：原因码摘要的编解码兼容回归。
- `docs/CURRENT_HANDOFF.md`、`docs/next-codex-prompt.md`：仅在完成后写入当前验证状态、未验证真机步骤和继续入口。

## Task 1: 固定真实候选拓扑并证明当前失败

**Files:**
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotFindN5OrderFixtures.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderPageEvidenceTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotEvidenceCoordinatorTest.kt`

**Interfaces:**
- Consumes: `OcrTextCandidate`、`OcrRecognitionEvidence`、`OcrRecognizerKind`、`OcrPreprocessKind`、`OcrLineBox`。
- Produces: `ScreenshotFindN5OrderFixtures.fulaiweiCouponCandidates(): List<OcrTextCandidate>`，所有后续测试只从此函数取得真实候选拓扑。

- [ ] **Step 1: 写共享夹具和两个失败断言**

在新夹具中保留候选来源、预处理类型和文本变体，而不是只合并成一段干净 OCR：

```kotlin
internal object ScreenshotFindN5OrderFixtures {
    fun fulaiweiCouponCandidates(): List<OcrTextCandidate> = listOf(
        OcrTextCandidate(
            text = """
                订单已完成
                下单时间 2026-07-13 13:15:42
                支付方式 美团月付(实付¥36.8)
                商品费用
                南枫记·示例餐厅(星河中心店))
                |共6件 | 合计¥24.8
                随单购买
                |神券包查看> | 合计¥12
            """.trimIndent(),
            spatialText = "商品费用\n南枫记·示例餐厅(星河中心店)) | 进商家粉丝群\n|共6件 | 合计¥24.8",
            lines = emptyList(),
            origin = OcrRecognitionEvidence(
                recognizerKind = OcrRecognizerKind.CHINESE,
                preprocessKind = OcrPreprocessKind.SOURCE
            )
        ),
        OcrTextCandidate(
            text = "商品费用\n南楓記·示例餐廳(星河中心店)〉\n合计¥24.8",
            spatialText = "",
            lines = emptyList(),
            origin = OcrRecognitionEvidence(
                recognizerKind = OcrRecognizerKind.CHINESE,
                preprocessKind = OcrPreprocessKind.HIGH_CONTRAST
            )
        ),
        OcrTextCandidate(
            text = "ait¥24.8\nSit¥12",
            spatialText = "ait¥24.8\nSit¥12",
            lines = emptyList(),
            origin = OcrRecognitionEvidence(
                recognizerKind = OcrRecognizerKind.LATIN,
                preprocessKind = OcrPreprocessKind.PAYMENT_TOTAL_CROP
            )
        )
    )
}
```

向 `ScreenshotOrderPageEvidenceTest` 添加：

```kotlin
@Test
fun `Find N5 Fulaiwei candidate topology keeps source merchant despite traditional crop`() {
    val result = ScreenshotOrderPageEvidenceExtractor.extract(
        ScreenshotFindN5OrderFixtures.fulaiweiCouponCandidates(),
        CAPTURED_AT
    )

    assertEquals("南枫记·示例餐厅(星河中心店)", result.merchant?.value)
    assertEquals(24.8, result.settlementAmount?.value ?: 0.0, 0.001)
    assertTrue(result.isCertified)
}
```

向 `ScreenshotEvidenceCoordinatorTest` 添加：

```kotlin
@Test
fun `Find N5 Fulaiwei candidate topology writes meal and coupon without AI noise`() = runTest {
    val store = FakeScreenshotCapturePersistence()
    val decision = ScreenshotEvidenceCoordinator(store).capture(
        candidate = candidate(2_051L),
        recognizedCandidates = ScreenshotFindN5OrderFixtures.fulaiweiCouponCandidates()
    )

    assertEquals(ScreenshotCaptureDecision.IMPORTED, decision)
    assertEquals(listOf(24.8, 12.0), store.savedEvents.map(ParsedExpenseEvent::amount))
    assertEquals(L1Category.FOOD, store.savedEvents.first().l1Category)
    assertEquals("外卖聚餐", store.savedEvents.first().l2Category)
}
```

- [ ] **Step 2: 先运行失败测试，不修改生产代码**

将仅这三个测试文件同步到 ASCII 镜像，并核对同名文件哈希：

```powershell
$source = 'C:\Users\Administrator\Documents\软件开发\ExpenseCaptureSystem'
$mirror = 'C:\nfg-ecs-unified-analysis-20260713'
$paths = @(
  'app\src\test\java\com\nanzhufeng\expensecapture\data\screenshot\ScreenshotFindN5OrderFixtures.kt',
  'app\src\test\java\com\nanzhufeng\expensecapture\data\screenshot\ScreenshotOrderPageEvidenceTest.kt',
  'app\src\test\java\com\nanzhufeng\expensecapture\data\screenshot\ScreenshotEvidenceCoordinatorTest.kt'
)
$paths | ForEach-Object {
  $target = Join-Path $mirror $_
  New-Item -ItemType Directory -Force -Path (Split-Path -Parent $target) | Out-Null
  Copy-Item -LiteralPath (Join-Path $source $_) -Destination $target -Force
  if ((Get-FileHash (Join-Path $source $_)).Hash -ne (Get-FileHash $target).Hash) { throw "镜像哈希不一致：$_" }
}
Set-Location $mirror
.\gradlew.bat :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotOrderPageEvidenceTest" --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotEvidenceCoordinatorTest"
```

Expected: 新增福来魏断言失败，现状 `merchant == null` 或协调器返回 `REQUIRES_REVIEW`；现有无关测试不得失败。将失败输出与证据 ID `1000153121/1000153122` 一起记入实施记录。

- [ ] **Step 3: 停止点**

如果失败不是商户收敛或泛化原因，而是夹具与设备 `analysisSummary.ocrCandidates` 不一致，停止实施；先只读比对候选来源、`text`、`spatialText`、行框后修正夹具，禁止为测试通过而改生产规则。

## Task 2: 让商户字段按来源和锚点收敛

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderPageEvidence.kt:55-138`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderPageEvidenceTest.kt`

**Interfaces:**
- Consumes: `List<OcrTextCandidate>`，每个候选的 `origin.recognizerKind`、`origin.preprocessKind`、文本变体与“商品费用”锚点。
- Produces: `ScreenshotOrderPageEvidence.merchant`；值来自唯一最高优先级商户组，`snippets` 包含该组原始片段。

- [ ] **Step 1: 先添加同优先级冲突的失败测试**

测试必须证明“不同低优先级裁剪不会否决原图”与“两个同优先级完整中文商户仍待核对”同时成立：

```kotlin
@Test
fun `two conflicting source merchants remain unresolved`() {
    val result = ScreenshotOrderPageEvidenceExtractor.extract(
        listOf(
            sourceCandidate("商品费用\n甲店>\n合计¥24.8"),
            sourceCandidate("商品费用\n乙店>\n合计¥24.8")
        ),
        CAPTURED_AT
    )

    assertNull(result.merchant)
    assertFalse(result.isCertified)
}
```

- [ ] **Step 2: 将 `merchantEvidence` 改为候选感知的优先级解析**

把 `merchantEvidence(lines: List<String>)` 改为 `merchantEvidence(candidates: List<OcrTextCandidate>)`；在 `extract` 中传入原始候选。新增私有记录与优先级，保持金额、完成状态和平台的现有实现不变：

```kotlin
private data class MerchantCandidate(
    val value: String,
    val snippet: String,
    val priority: Int
)

private fun merchantEvidence(candidates: List<OcrTextCandidate>): ScreenshotFieldEvidence<String>? {
    val candidatesByPriority = candidates.flatMap(::merchantCandidates)
        .filter { it.value.isMeaningfulMerchantName() }
        .groupBy(MerchantCandidate::priority)

    val winningPriority = candidatesByPriority.keys.minOrNull() ?: return null
    val winningGroups = candidatesByPriority.getValue(winningPriority)
        .groupBy { MerchantNormalizer.normalize(it.value) }
        .filterKeys(String::isNotBlank)
    if (winningGroups.size != 1) return null

    val group = winningGroups.values.single()
    return ScreenshotFieldEvidence(
        value = group.first().value,
        snippets = group.map(MerchantCandidate::snippet).distinct(),
        confidence = 8 - winningPriority
    )
}
```

`merchantCandidates(candidate)` 的固定优先级为：显式商户标签 `0`；`CHINESE + SOURCE` 中“商品费用”紧邻商户 `1`；其他中文候选中同一锚点商户 `2`；其他来源不得产出商户。原图行尾没有箭头时，仍用现有“商品费用下一行 + 业态词”约束；不得放宽为任意下一行。生成商户显示值前，只移除使圆括号数量失衡的尾部 `)` 或 `）`；例如 `店))` 变为 `店)`，正常成对括号绝不改写。

- [ ] **Step 3: 运行字段测试**

同步 Task 2 的生产/测试文件到 ASCII 镜像并运行：

```powershell
Set-Location 'C:\nfg-ecs-unified-analysis-20260713'
.\gradlew.bat :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotOrderPageEvidenceTest"
```

Expected: 福来魏夹具和同优先级冲突测试通过；既有“箭头缺失”“退货箭头”“金额不唯一”测试仍通过。

## Task 3: 新增唯一订单判定与原因码

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderDecision.kt`
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderDecisionTest.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotAnalysis.kt:16-220`

**Interfaces:**
- Consumes: `ScreenshotOrderPageEvidence`、原始 OCR 文本、交易时间、旧提取器产生的兼容 `ParsedExpenseEvent`。
- Produces: `ScreenshotOrderDecision(decision, reviewReason, unresolvedFields, event, additionalEvents)`；`event` 只由这个类型产生。

- [ ] **Step 1: 写原因码和旧回退不得覆盖订单页的失败测试**

在新测试文件中先写：

```kotlin
@Test
fun `order page with merchant conflict reports merchant reason instead of decimal reason`() {
    val result = ScreenshotAnalysisEngine.analyze(
        candidates = conflictingSourceMerchantCandidates(),
        capturedAt = CAPTURED_AT
    )

    assertEquals(ScreenshotAnalysisDecision.REQUIRES_REVIEW, result.decision)
    assertEquals(ScreenshotOrderReviewReason.MERCHANT_CONFLICT, result.reviewReason)
    assertFalse(result.reason.contains("小数点"))
}

@Test
fun `legacy fallback cannot replace an order page review conclusion`() {
    val result = ScreenshotOrderDecisionEngine.decide(
        primaryEvidence = merchantMissingOrderEvidence(),
        rawText = "订单已完成\n商品费用\n合计¥24.8",
        transactionTimestamp = timestamp(),
        legacyEvents = listOf(legacyEvent(merchant = "旧回退商户", amount = 24.8))
    )

    assertEquals(ScreenshotAnalysisDecision.REQUIRES_REVIEW, result.decision)
    assertEquals(ScreenshotOrderReviewReason.MERCHANT_MISSING, result.reviewReason)
    assertNull(result.event)
}
```

- [ ] **Step 2: 新建判定核心，迁移事件构造与神券包拆分**

在 `ScreenshotOrderDecision.kt` 定义以下稳定接口：

```kotlin
internal enum class ScreenshotOrderReviewReason(val displayText: String) {
    NONE(""),
    REFUND_PRESENT("订单含退款或取消状态，已保留待核对"),
    COMPLETION_MISSING("订单未证明已完成"),
    MERCHANT_MISSING("缺少可确认商户"),
    MERCHANT_CONFLICT("商户候选冲突，已保留待核对"),
    SETTLEMENT_AMOUNT_MISSING("缺少唯一结算总额"),
    SETTLEMENT_AMOUNT_AMBIGUOUS("结算总额候选冲突，已保留待核对")
}

internal data class ScreenshotOrderDecision(
    val decision: ScreenshotAnalysisDecision,
    val reviewReason: ScreenshotOrderReviewReason,
    val unresolvedFields: List<String>,
    val event: ParsedExpenseEvent? = null,
    val additionalEvents: List<ParsedExpenseEvent> = emptyList()
)

internal object ScreenshotOrderDecisionEngine {
    fun decide(
        primaryEvidence: ScreenshotOrderPageEvidence,
        rawText: String,
        transactionTimestamp: ScreenshotTransactionTimestamp,
        legacyEvents: List<ParsedExpenseEvent>
    ): ScreenshotOrderDecision
}
```

判定顺序必须是：退款/取消 → 主订单页是否已有任一字段 → 主字段是否齐全且唯一 → 仅当主订单页没有任何字段时才允许唯一的旧事件构造结果。主订单页已有完成、商户或金额任一字段但尚不完整时，必须返回 `REQUIRES_REVIEW`；不得让紧凑订单、商城订单、支付详情或兼容解析绕过它。不要把 `ParsedExpenseEvent` 伪装成字段补充：它没有足够的 OCR 来源与锚点信息。

将 `ScreenshotAnalysis.kt` 中的 `toCertifiedEvent`、平台转 `SourceType`、`splitMeituanCouponPackageEvents` 和对应正则移入判定核心。神券包拆分只接收判定核心已构造的主事件；金额关系不满足 `主单 + 神券包 = 实付` 时返回主单，不猜测或新增附单。

- [ ] **Step 3: 用核心替换优先级事件拼接**

在 `ScreenshotAnalysisEngine.analyze` 中保留旧提取器的调用，但只作为 `legacyEvents` 传入唯一判定核心；删除：

```kotlin
couponPackageSplit?.primaryEvent
    ?: certifiedOrderEvent
    ?: compactOrderEvent
    ?: commerceOrderEvent
    ?: paymentDetailEvent
    ?: compatibilityEvent
```

改为只消费 `val orderDecision = ScreenshotOrderDecisionEngine.decide(...)`。`ScreenshotAnalysisResult` 新增 `reviewReason: ScreenshotOrderReviewReason` 与 `unresolvedFields: List<String>`；`reason` 固定来自 `reviewReason.displayText`，不再检查 `isCompactOrderPage && compactOrderEvent == null`。

- [ ] **Step 4: 运行核心和协调器定向测试**

同步 Task 3 的新增/修改文件到 ASCII 镜像后运行：

```powershell
Set-Location 'C:\nfg-ecs-unified-analysis-20260713'
.\gradlew.bat :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotOrderDecisionTest" --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotEvidenceCoordinatorTest"
```

Expected: 新增原因码测试、福来魏两条流水测试通过；既有退款、金额不唯一、相同订单去重与“不同订单不得吞掉”测试通过。

## Task 4: 持久化结构化原因并保持历史摘要可读

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotAnalysisSummary.kt:12-115`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotAnalysisSummaryTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotEvidenceCoordinatorTest.kt`

**Interfaces:**
- Consumes: `ScreenshotAnalysisResult.reviewReason`、`ScreenshotAnalysisResult.unresolvedFields`。
- Produces: 可前向兼容的 `ScreenshotAnalysisSummary.reasonCode`、`unresolvedFields`，旧 JSON 缺字段时仍可 decode。

- [ ] **Step 1: 先写摘要原因码失败测试**

```kotlin
@Test
fun storesStructuredMerchantConflictReasonForReviewableOrder() {
    val analysis = ScreenshotAnalysisEngine.analyze(
        conflictingSourceMerchantCandidates(),
        CAPTURED_AT
    )

    val summary = ScreenshotAnalysisSummaryCodec.decode(
        ScreenshotAnalysisSummaryCodec.encode(analysis, CAPTURED_AT)
    )

    assertEquals("MERCHANT_CONFLICT", summary?.reasonCode)
    assertEquals(listOf("merchant"), summary?.unresolvedFields)
    assertFalse(summary?.reason.orEmpty().contains("小数点"))
}
```

- [ ] **Step 2: 为摘要增加默认字段并连接编码器**

在 `ScreenshotAnalysisSummary` 的 `reason` 后追加默认字段，保证历史 JSON 直接兼容：

```kotlin
val reason: String,
val reasonCode: String? = null,
val unresolvedFields: List<String> = emptyList(),
val completion: Boolean? = null,
```

在 `ScreenshotAnalysisSummaryCodec.encode` 中写入：

```kotlin
reasonCode = analysis.reviewReason.name.takeUnless { it == "NONE" },
unresolvedFields = analysis.unresolvedFields,
```

`toDisplayText()` 继续显示既有中文 `reason`，不把内部原因码直接暴露到账本备注。协调器不自行重算原因，只存储 `analysis.reason`，保证 UI 与证据摘要来自同一判定。

- [ ] **Step 3: 运行摘要与协调器测试**

```powershell
Set-Location 'C:\nfg-ecs-unified-analysis-20260713'
.\gradlew.bat :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotAnalysisSummaryTest" --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotEvidenceCoordinatorTest"
```

Expected: 原摘要测试、历史 JSON decode、福来魏入账以及商户冲突待核对均通过。

## Task 5: 最小构建、覆盖安装与真实验收交接

**Files:**
- Modify: `docs/CURRENT_HANDOFF.md`
- Modify: `docs/next-codex-prompt.md`

**Interfaces:**
- Consumes: Task 1-4 的测试结果、原中文工作区的 Debug APK、Find N5 新截图证据。
- Produces: 区分 JVM 镜像、原路径编译和真机只读验证的交接事实。

- [ ] **Step 1: 运行目标回归集合与原工作区编译**

镜像内只跑本任务触及的测试类：

```powershell
Set-Location 'C:\nfg-ecs-unified-analysis-20260713'
.\gradlew.bat :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotOrderPageEvidenceTest" --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotOrderDecisionTest" --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotAnalysisSummaryTest" --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotEvidenceCoordinatorTest"

Set-Location 'C:\Users\Administrator\Documents\软件开发\ExpenseCaptureSystem'
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
$env:ANDROID_HOME='C:\Users\Administrator\AppData\Local\Android\Sdk'
$env:ANDROID_SDK_ROOT=$env:ANDROID_HOME
.\gradlew.bat :app:assembleDebug --no-daemon
```

Expected: 四个定向测试类通过，`app\build\outputs\apk\debug\app-debug.apk` 生成。不得把中文路径 JVM runner 的既有 `ClassNotFoundException` 记为本次测试失败。

- [ ] **Step 2: 安全覆盖安装并停止等待用户操作**

```powershell
$adb='C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe'
& $adb -s '3B157F009E800000' install -r 'C:\Users\Administrator\Documents\软件开发\ExpenseCaptureSystem\app\build\outputs\apk\debug\app-debug.apk'
```

Expected: `Success`。不点击外部平台、不清除应用数据。明确请南烛枫手动打开同类美团订单页并回复“已截图”。

- [ ] **Step 3: 只读核验新截图并更新交接**

收到“已截图”后，只读取新 MediaStore ID、`screenshot_evidence` 的 `analysisSummary`/`decisionReason` 与新增流水。验收条件是：

```text
主单：福来魏 · ¥24.80 · 餐饮 / 外卖聚餐
附单：神券包 · ¥12.00
证据：decision=IMPORTED，reasonCode 为空
```

若未通过，先将新候选拓扑与 Task 1 夹具逐项比较；不得直接改规则。若通过，更新两个交接文档，明确“JVM 镜像已通过”“原路径仅编译通过”“Find N5 已用新截图验证”三种状态，并停止。

## 计划自检

- 设计说明的每项要求均有对应任务：真实夹具（Task 1）、来源优先级（Task 2）、唯一判定与旧回退限制（Task 3）、结构化原因（Task 4）、定向与真机门槛（Task 5）。
- 不含全量 OCR、数据库迁移、分类词库、监听链路或历史证据写操作。
- 所有生产改动均先有失败测试；连续两次假设失败时回到真实证据，不进行第三次猜测性修复。
