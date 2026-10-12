<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 截图订单唯一裁决核心 V2 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 将截图的字段选择、事件生成、订单身份和去重全部收敛到唯一 `ScreenshotOrderDecisionCore`，并以 Find N5 真实证据顺序回放和 OPPO 平台矩阵证明落地。

**Architecture:** OCR、订单页、紧凑订单、商城、支付详情和兼容解析只产生带来源的字段证据；唯一核心将字段收敛成 `ResolvedOrderFacts`，为主单及附单逐笔给出 `ScreenshotEventDecision`。协调器只读取历史证据、执行核心动作并持久化 trace，不再拥有订单号、时间窗、正文相似度或多事件去重规则。

**Tech Stack:** Kotlin、JUnit4、kotlinx.serialization、Room、Android Gradle Plugin、Find N5/OPPO (`3B157F009E800000`)；JVM 定向测试使用 ASCII 镜像 `C:\nfg-ecs-unified-analysis-20260713`。

> **执行状态（2026-07-14 14:00）：** Task 1–6 已实施并通过 97 条定向 JVM 回归、原工作区 Debug 编译和 Find N5 `adb install -r` 覆盖安装；Task 7 正在等待南烛枫逐平台提供新的真实首次/重复截图。下方未勾选框保留为原始计划清单，实际状态以本行和 `docs/CURRENT_HANDOFF.md` 为准。

## Global Constraints

- 当前工作区为受保护脏工作区；禁止 `reset`、`restore`、`checkout`、`clean`、`stash`、删除未知文件或覆盖无关改动。
- 只修改本计划列出的截图裁决、证据查询、定向测试和交接文件；不重写 OCR 引擎、Room 表结构、截图监听、分类目录或历史流水。
- 订单号不限制录入；存在时必须参与去重并作为最强订单身份依据。缺失时仍以金额、规范商户、地址、件数和时间证据去重。
- 配送、完成、取消等状态不参与截图资格、字段有效性、订单身份或去重；退款文字只允许作为最终事件类型证据，不得阻止录入。
- 每个生产行为改动必须先有能观察到预期失败的真实样本测试；连续两次修复无效时停止编辑，回到候选、trace 和职责边界。
- Find N5 只允许 `adb install -r`；禁止卸载、清数据、`pm clear`、`-wipe-data`、删除流水、删除证据或运行 `connectedDebugAndroidTest`。
- 外部平台由南烛枫手工打开并截图；Codex 只读核对新 MediaStore、证据、流水、提示和统计。
- 不暂存、不提交现有改动，除非南烛枫另行授权。

---

## 文件职责

- `ScreenshotFieldContribution.kt`：定义证据模块可以输出的字段贡献，不包含最终事件或写库动作。
- `ScreenshotOrderDecision.kt`：唯一裁决入口、结构化事实、逐事件动作、原因码和 trace；截图包内只有此文件构造最终 `ParsedExpenseEvent`。
- `ScreenshotAnalysis.kt`：薄适配器，汇总证据并调用唯一核心；保留现有调用签名的兼容入口。
- `ScreenshotOrderPageEvidence.kt`：从 OCR 来源、坐标和页面锚点提取订单字段，不决定是否写账。
- `ScreenshotCompactOrderEvidenceExtractor.kt`、`ScreenshotCommerceOrderEvidenceExtractor.kt`、`ScreenshotPaymentDetailEvidenceExtractor.kt`：改为字段贡献者，不再返回 `ParsedExpenseEvent`。
- `ScreenshotOrderEvidence.kt`：只提取订单号、地址、件数等身份事实；删除整页正文相似度和比较结论。
- `ScreenshotEvidenceCoordinator.kt`：读取历史事实、调用核心并逐项执行 `ScreenshotEventDecision`。
- `ScreenshotEvidenceDao.kt`、`RoomScreenshotCapturePersistence.kt`：提供不含业务判断的历史截图证据集合。
- `ScreenshotAnalysisSummary.kt`：保存最终事实、逐事件动作、被采用/拒绝证据和历史比较 trace。
- `ScreenshotFindN5OrderFixtures.kt`：保存 #213、#214、#218、#219/#220、#225、#226 的去标识化真实候选拓扑。
- `ScreenshotOrderDecisionTest.kt`、`ScreenshotEvidenceCoordinatorTest.kt`、`ScreenshotAnalysisSummaryTest.kt`：核心、执行边界和摘要回放测试。
- `docs/CURRENT_HANDOFF.md`、`docs/next-codex-prompt.md`：记录已实现、JVM、编译、覆盖安装、真机和各平台状态。

## Task 1: 固化真实失败顺序并建立唯一核心的红测

**Files:**
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotFindN5OrderFixtures.kt`
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderDecisionTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotEvidenceCoordinatorTest.kt`

**Interfaces:**
- Consumes: Find N5 证据 `analysisSummary.ocrCandidates` 的 recognizer、preprocess、segment、text、spatialText 和 line boxes。
- Produces: `fulaiweiDelivery213Candidates()`、`fulaiweiCommaDecimal214Candidates()`、`fulaiweiCoupon218Candidates()`、`supermarket219Candidates()`、`supermarket220Candidates()`、`fulaiweiCompleted225Candidates()`、`fulaiweiTruncated226Candidates()`。

- [ ] **Step 1: 将设备摘要去标识化后写入共享夹具**

保留金额、商户 OCR 漂移、订单号是否存在、地址/件数相对一致性、时间和坐标；将电话、姓名、完整地址替换为固定测试值。每个候选继续使用现有构造形式：

```kotlin
private fun candidate(
    text: String,
    spatialText: String,
    lines: List<OcrLineBox>,
    recognizer: OcrRecognizerKind,
    preprocess: OcrPreprocessKind,
    segmentIndex: Int = 0,
    segmentCount: Int = 1
) = OcrTextCandidate(
    text = text,
    spatialText = spatialText,
    lines = lines,
    origin = OcrRecognitionEvidence(
        recognizerKind = recognizer,
        preprocessKind = preprocess,
        segmentIndex = segmentIndex,
        segmentCount = segmentCount
    )
)
```

禁止把多候选预先合并成干净单段文字；#226 必须同时保留完整 `32.93` 和裁剪 `32.9`。

- [ ] **Step 2: 写唯一核心行为红测**

测试文件使用预期公开接口，覆盖字段不丢失、订单号规则、状态排除和每事件动作：

```kotlin
class ScreenshotOrderDecisionTest {
    @Test
    fun `evidence 226 keeps direct full amount and never degrades to missing`() {
        val result = ScreenshotOrderDecisionCore.decide(
            ScreenshotOrderDecisionInput(
                capturedAt = CAPTURE_226,
                candidates = ScreenshotFindN5OrderFixtures.fulaiweiTruncated226Candidates(),
                historicalOrders = emptyList()
            )
        )

        assertEquals(32.93, result.facts?.settlementAmount ?: 0.0, 0.001)
        assertNotEquals(ScreenshotDecisionReason.EXTRACTION_DEFECT, result.reasonCode)
        assertEquals(ScreenshotLedgerAction.NEW_ORDER, result.eventDecisions.single().ledgerAction)
    }

    @Test
    fun `order number participates in dedup but never gates capture`() {
        val first = historicalOrder(
            evidenceId = 213L,
            candidates = ScreenshotFindN5OrderFixtures.fulaiweiDelivery213Candidates(),
            capturedAt = CAPTURE_213
        )
        val completed = ScreenshotOrderDecisionCore.decide(
            ScreenshotOrderDecisionInput(
                capturedAt = CAPTURE_225,
                candidates = ScreenshotFindN5OrderFixtures.fulaiweiCompleted225Candidates(),
                historicalOrders = listOf(first)
            )
        )

        assertNotNull(completed.facts?.orderId)
        assertEquals(ScreenshotLedgerAction.DUPLICATE_ORDER, completed.eventDecisions.single().ledgerAction)
        assertEquals(213L, completed.eventDecisions.single().matchedEvidenceId)
    }

    @Test
    fun `same order survives merchant OCR drift and deleted ledger by structural anchors`() {
        val first = historicalOrder(
            evidenceId = 219L,
            candidates = ScreenshotFindN5OrderFixtures.supermarket219Candidates(),
            capturedAt = CAPTURE_219,
            linkedExpenseId = null
        )
        val replay = ScreenshotOrderDecisionCore.decide(
            ScreenshotOrderDecisionInput(
                capturedAt = CAPTURE_220,
                candidates = ScreenshotFindN5OrderFixtures.supermarket220Candidates(),
                historicalOrders = listOf(first)
            )
        )

        assertEquals(ScreenshotLedgerAction.DUPLICATE_ORDER, replay.eventDecisions.single().ledgerAction)
    }
}
```

- [ ] **Step 3: 写顺序回放红测**

在协调器测试中先导入 #213，再捕获 #225、#226：

```kotlin
@Test
fun `Find N5 213 then 225 and 226 leaves one ledger event`() = runTest {
    val store = FakeScreenshotCapturePersistence()
    val coordinator = ScreenshotEvidenceCoordinator(store)

    assertEquals(IMPORTED, coordinator.capture(candidate(213L, CAPTURE_213), fixtures.fulaiweiDelivery213Candidates()))
    assertEquals(DUPLICATE, coordinator.capture(candidate(225L, CAPTURE_225), fixtures.fulaiweiCompleted225Candidates()))
    assertEquals(DUPLICATE, coordinator.capture(candidate(226L, CAPTURE_226), fixtures.fulaiweiTruncated226Candidates()))
    assertEquals(1, store.savedEvents.size)
}
```

- [ ] **Step 4: 运行红测并记录准确失败边界**

```powershell
Set-Location 'C:\nfg-ecs-unified-analysis-20260713'
.\gradlew.bat :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotOrderDecisionTest" --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotEvidenceCoordinatorTest" --no-daemon
```

Expected: 新核心类型尚不存在而编译失败；建立最小类型骨架后，#225/#226 仍因协调器拥有旧去重而断言失败。两种失败分别保存为“接口缺失”和“职责尚未迁移”的红测证据。

## Task 2: 将所有截图解析器降为字段贡献者

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotFieldContribution.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotCompactOrderEvidenceExtractor.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotCommerceOrderEvidenceExtractor.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotPaymentDetailEvidenceExtractor.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotAnalysis.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderDecisionTest.kt`

**Interfaces:**
- Produces: `ScreenshotFieldContribution` sealed hierarchy and `ScreenshotEvidenceContribution` bundle。
- Invariant: `rg "ParsedExpenseEvent\\(" app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot` 只能命中 `ScreenshotOrderDecision.kt`。

- [ ] **Step 1: 写解析器无最终事件权的静态回归**

```kotlin
@Test
fun `legacy screenshot extractors contribute fields without final events`() {
    val compact = ScreenshotCompactOrderEvidenceExtractor.extract(COMPACT_TEXT, emptyList(), CAPTURED_AT)
    assertTrue(compact.fields.any { it is ScreenshotFieldContribution.Merchant })
    assertTrue(compact.fields.any { it is ScreenshotFieldContribution.SettlementAmount })
}
```

- [ ] **Step 2: 新建带来源字段结构**

```kotlin
internal enum class ScreenshotContributionSource { ORDER_PAGE, COMPACT_ORDER, COMMERCE_ORDER, PAYMENT_DETAIL, COMPATIBILITY }

internal sealed interface ScreenshotFieldContribution {
    val source: ScreenshotContributionSource
    val priority: Int
    val snippets: List<String>

    data class Merchant(val value: String, override val source: ScreenshotContributionSource, override val priority: Int, override val snippets: List<String>) : ScreenshotFieldContribution
    data class SettlementAmount(val value: Double, override val source: ScreenshotContributionSource, override val priority: Int, override val snippets: List<String>) : ScreenshotFieldContribution
    data class Timestamp(val value: Long, val timeSource: ScreenshotTransactionTimeSource, override val source: ScreenshotContributionSource, override val priority: Int, override val snippets: List<String>) : ScreenshotFieldContribution
    data class Platform(val value: ScreenshotPlatform, override val source: ScreenshotContributionSource, override val priority: Int, override val snippets: List<String>) : ScreenshotFieldContribution
    data class EventTypeValue(val value: EventType, override val source: ScreenshotContributionSource, override val priority: Int, override val snippets: List<String>) : ScreenshotFieldContribution
    data class ProductHint(val value: String, override val source: ScreenshotContributionSource, override val priority: Int, override val snippets: List<String>) : ScreenshotFieldContribution
}

internal data class ScreenshotEvidenceContribution(val fields: List<ScreenshotFieldContribution>)
```

- [ ] **Step 3: 改造三个旧提取器**

保留它们已验证的页面识别和正则，但返回 `ScreenshotEvidenceContribution?`。删除其中所有分类与 `ParsedExpenseEvent` 构造；支付详情不得再调用 `provesCompletedPayment()` 作为入口条件，只要有直接商户和唯一金额就贡献字段。退款提取器只贡献 `EventType.REFUND`，不返回空结果。

- [ ] **Step 4: 将 `ScreenshotAnalysisEngine` 降为薄适配器**

```kotlin
fun analyze(
    candidates: List<OcrTextCandidate>,
    capturedAt: Long,
    historicalOrders: List<HistoricalOrderFacts> = emptyList()
): ScreenshotAnalysisResult = ScreenshotOrderDecisionCore.decide(
    ScreenshotOrderDecisionInput(capturedAt, candidates, historicalOrders)
).toAnalysisResult()
```

删除 `?:` 事件优先级链、`acceptsCompletedPaymentDetail` 和分析层原因拼接。兼容 `ImageTextExpenseParser` 的结果只能在核心中转换为最低优先级字段贡献，不能直接成为最终事件。

- [ ] **Step 5: 运行字段贡献回归**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotOrderDecisionTest" --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotOrderPageEvidenceTest" --no-daemon
```

Expected: 原订单页、支付宝、京东、商城、紧凑订单与退款样本仍能给核心提供字段；状态文字的删除或变化不改变字段结果。

## Task 3: 实现唯一字段裁决、事件构造和结构化缺陷

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderDecision.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotAnalysis.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderDecisionTest.kt`

**Interfaces:**
- Produces: `ScreenshotOrderDecisionInput`、`HistoricalOrderFacts`、`ResolvedOrderFacts`、`ScreenshotEventDecision`、`ScreenshotOrderDecisionResult`、`ScreenshotDecisionReason`、`ScreenshotDecisionTrace`。

- [ ] **Step 1: 定义唯一公开接口和动作**

```kotlin
internal enum class ScreenshotLedgerAction { NEW_ORDER, DUPLICATE_ORDER, REVIEW_REQUIRED, EXTRACTION_DEFECT, NOT_TRANSACTION }
internal enum class ScreenshotDecisionReason { READY, FIELD_CONFLICT, INSUFFICIENT_IMAGE_EVIDENCE, EXTRACTION_DEFECT, NOT_TRANSACTION }

internal data class ScreenshotOrderDecisionInput(
    val capturedAt: Long,
    val candidates: List<OcrTextCandidate>,
    val historicalOrders: List<HistoricalOrderFacts>
)

internal data class ScreenshotEventDecision(
    val event: ParsedExpenseEvent,
    val ledgerAction: ScreenshotLedgerAction,
    val matchedEvidenceId: Long? = null,
    val matchedExpenseId: Long? = null,
    val repairMatchedExpense: Boolean = false
)

internal data class ScreenshotOrderDecisionResult(
    val rawText: String,
    val facts: ResolvedOrderFacts?,
    val eventDecisions: List<ScreenshotEventDecision>,
    val overallAction: ScreenshotLedgerAction,
    val reasonCode: ScreenshotDecisionReason,
    val trace: ScreenshotDecisionTrace
)
```

- [ ] **Step 2: 实现字段优先级与冲突规则**

顺序固定为：原图中文语义字段、同坐标 Latin 数字补充、支付/总额裁剪补字符、其他贡献旁证。低优先级不能否决高优先级。若可信候选文本直接含明确商户/结算金额，而最终事实为空，返回 `EXTRACTION_DEFECT`；只有同优先级不同视觉位置的不同值才返回 `FIELD_CONFLICT`。

- [ ] **Step 3: 只在核心中构造主单与附单事件**

核心从 `ResolvedOrderFacts` 统一调用 `CategoryClassifier`，再构造 `ParsedExpenseEvent`。神券包拆分保留“主单 + 神券包 = 实付”的直接对账条件；每个事件随后独立进入核心去重。孤立 `AI`、店址词、状态文字不得进入分类输入。

- [ ] **Step 4: 验证 #214 与 #226 的字段不丢失**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotOrderDecisionTest.evidence 214 merges same coordinate comma decimal" --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotOrderDecisionTest.evidence 226 keeps direct full amount and never degrades to missing" --no-daemon
```

Expected: #214、#226 均得到 `32.93`；最终原因不得为金额缺失或普通待核对。

## Task 4: 将全部订单身份和去重迁入核心

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderEvidence.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotEvidenceCoordinator.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/ScreenshotEvidenceDao.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/RoomScreenshotCapturePersistence.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotEvidenceCoordinatorTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderEvidenceTest.kt`

**Interfaces:**
- `ScreenshotCapturePersistence.listDedupHistory(): List<ScreenshotEvidenceEntity>` 只读取可参与去重的历史证据，不执行窗口、订单号或相似度筛选。
- `ScreenshotOrderEvidence` 只含事实提取；不得暴露 `compareTo` 或正文相似度。

- [ ] **Step 1: 写协调器无业务去重权的红测**

Fake persistence 的 `saveParsedEvent` 在 `provenDistinctOrder=false` 时直接失败，证明核心给出 `NEW_ORDER` 后协调器必须以已裁决写入方式执行；历史只通过 `listDedupHistory()` 提供。

- [ ] **Step 2: 将 DAO 改为中性历史查询**

```kotlin
@Query("""
    SELECT * FROM screenshot_evidence
    WHERE parsedAmount IS NOT NULL AND parsedMerchant IS NOT NULL
      AND ((linkedExpenseId IS NOT NULL AND decision IN ('IMPORTED','DUPLICATE'))
        OR (linkedExpenseId IS NULL AND decision='REQUIRES_REVIEW' AND decisionReason LIKE '%关联流水已删除%'))
    ORDER BY capturedAt DESC, id DESC
""")
suspend fun listDedupHistory(): List<ScreenshotEvidenceEntity>
```

删除协调器使用的 `listRecentDedupEvidence`、`listResolvedEvidenceByOrderId` 和对应实现；数据库可暂时保留旧 DAO 方法到测试迁移完成，但生产调用必须为零。

- [ ] **Step 3: 从 `ScreenshotOrderEvidence` 删除正文相似度**

删除 `detailText`、两个相似度常量、Levenshtein 函数和 `ScreenshotOrderComparison`。保留订单号、地址、件数、平台和金额的提取；时间由统一时间提取器提供。

- [ ] **Step 4: 在核心实现唯一去重顺序**

1. 两边订单号都存在：相同为重复，不同为不同订单。
2. 只有一边有订单号：不能据此判不同，继续其余事实。
3. 金额不同、地址冲突或件数冲突：不同订单。
4. 金额一致且规范商户一致，再结合至少一个结构锚点与一小时兼容时间判重复。
5. 商户有 OCR 漂移时，只有地址或件数一致且时间兼容才允许商户兼容；禁止用整页正文。
6. 历史流水已删仍返回重复但不伪造 `matchedExpenseId`。
7. 不同订单号即使其他字段全同也必须生成新流水。

- [ ] **Step 5: 将协调器改为纯执行器**

协调器读取历史行并映射为 `HistoricalOrderFacts`，调用核心一次；逐个处理 `eventDecisions`：`NEW_ORDER` 调用 `saveParsedEvent(event, provenDistinctOrder = true)`，`DUPLICATE_ORDER` 不调用新增写库，必要时按核心的 `repairMatchedExpense` 执行已匹配记录修正。协调器只汇总实际新增/重复数量和关联 ID，不再读取订单号、窗口、商户或正文。

- [ ] **Step 6: 运行真实顺序与反向保护**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotOrderDecisionTest" --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotOrderEvidenceTest" --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotEvidenceCoordinatorTest" --no-daemon
```

Expected: `#213 -> #225 -> #226` 最终一条；#218 主单重复、神券包新增；#219/#220 在关联流水删除后仍重复；不同订单号保持两条。

## Task 5: 持久化唯一 trace 并清除旧原因来源

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotAnalysisSummary.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotAnalysisSummaryTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotEvidenceCoordinatorTest.kt`

**Interfaces:**
- Produces: `reasonCode`、`resolvedFacts`、`eventDecisions`、`fieldTrace`、`comparedEvidenceIds`；全部有默认值，历史 JSON 可继续 decode。

- [ ] **Step 1: 写摘要单一来源红测**

```kotlin
assertEquals("READY", summary?.reasonCode)
assertEquals(listOf(213L), summary?.comparedEvidenceIds)
assertEquals(listOf("DUPLICATE_ORDER"), summary?.eventDecisions?.map { it.action })
assertEquals(32.93, summary?.resolvedFacts?.settlementAmount ?: 0.0, 0.001)
```

- [ ] **Step 2: 增加可前向兼容的摘要字段**

所有新字段提供空默认值；编码只读取 `ScreenshotOrderDecisionResult`，不从协调器重新计算商户、金额、状态或原因。`toDisplayText()` 继续显示简短中文，完整证据只在摘要 JSON。

- [ ] **Step 3: 静态扫描唯一裁决边界**

```powershell
rg -n "ParsedExpenseEvent\(" app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot
rg -n "detailSimilarity|SAME_ORDER_DETAIL_SIMILARITY|DISTINCT_ORDER_DETAIL_SIMILARITY|listRecentDedupEvidence|listResolvedEvidenceByOrderId" app/src/main/java/com/nanzhufeng/expensecapture
rg -n "订单已完成|配送中|骑手正在为您送货" app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot
```

Expected: 第一条仅命中唯一核心；第二条无生产命中；第三条只允许原始证据/展示常量，不得位于资格或去重分支。

## Task 6: 定向回归、原路径编译和 Find N5 最终闭环

**Files:**
- Modify: `docs/CURRENT_HANDOFF.md`
- Modify: `docs/next-codex-prompt.md`

- [ ] **Step 1: 同步本任务文件到 ASCII 镜像并核对哈希**

只同步本计划列出的 Kotlin 源码与测试文件；逐个比较 SHA-256，禁止镜像整个脏工作区。

- [ ] **Step 2: 运行定向 JVM 回归**

```powershell
Set-Location 'C:\nfg-ecs-unified-analysis-20260713'
.\gradlew.bat :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotOrderDecisionTest" --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotOrderPageEvidenceTest" --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotOrderEvidenceTest" --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotAnalysisSummaryTest" --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotEvidenceCoordinatorTest" --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotPlatformEvidenceClassifierTest" --no-daemon
```

- [ ] **Step 3: 在原中文工作区只编译 Debug**

```powershell
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
$env:ANDROID_HOME='C:\Users\Administrator\AppData\Local\Android\Sdk'
$env:ANDROID_SDK_ROOT=$env:ANDROID_HOME
Set-Location 'C:\Users\Administrator\Documents\软件开发\ExpenseCaptureSystem'
.\gradlew.bat :app:assembleDebug --no-daemon
```

- [ ] **Step 4: 覆盖安装且保留 App 数据**

```powershell
$adb='C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe'
& $adb -s '3B157F009E800000' install -r 'app\build\outputs\apk\debug\app-debug.apk'
```

Expected: `Success`；重新打开 App 后保持既有证据和流水。

- [ ] **Step 5: 只请求一次新的美团真机截图并核验全边界**

App 在后台、外部订单页前台时截图。只读核对：新 MediaStore ID、发现到决策延迟、OCR candidates、resolvedFacts、eventDecisions、Room 证据、账本行、分类、日/月统计和 0.8 秒内提示。对同一订单再次截图必须 `DUPLICATE` 且账本/统计不变。

## Task 7: OPPO 各平台逐项真实验收

**Files:**
- Modify: `docs/CURRENT_HANDOFF.md`
- Modify: `docs/next-codex-prompt.md`

- [ ] **Step 1: 建立当前 Find N5 可验收平台矩阵**

矩阵字段固定为：`平台/应用 | 页面类型 | MediaStore ID | evidence ID | 商户 | 金额 | eventType | first action | duplicate action | 账本 | 统计 | 提示延迟 | 结果`。范围以设备当前已安装且南烛枫能打开真实交易详情的平台为准；没有真实交易页标为“不可验收”，不得标为通过。

- [ ] **Step 2: 逐平台执行相同闭环**

美团、支付宝、微信、拼多多、京东/白条、滴滴、高德、银行卡等每个平台都需：首次截图、重复截图、证据摘要、账本行、事件类型、统计和提示。银行消费、转账、还款、收入及退款必须按实际页面分别保留，不以包名或“成功”文字推断消费。

- [ ] **Step 3: 每个平台失败只回到第一个错误边界**

先将该平台真实 `ocrCandidates` 去标识化加入夹具并写红测；只修改共同字段层或该平台证据适配器，再定向回归、编译、覆盖安装、只重验该平台。禁止扩大为关键词堆叠或重跑已通过平台。

- [ ] **Step 4: 完成审计与停止条件**

逐项核对设计的所有验收标准和平台矩阵。只有代码唯一入口、六组真实回放、Find N5 首次/重复、UI/统计/提示及所有可验收平台均有当前证据时，才能把目标标记完成；任何缺项保持目标 active，并在交接中写明下一平台和所需页面。

## 计划自检

- Spec coverage：唯一字段裁决（Task 2-3）、逐事件动作（Task 3-4）、订单号/地址/件数/时间去重（Task 4）、正文和状态排除（Task 4-5）、真实回放（Task 1/6）、真机与平台（Task 6-7）均有明确任务。
- Placeholder scan：计划没有未定义实现占位；设备真实候选只允许从既有摘要去标识化生成，不能凭空编写。
- Type consistency：输入统一为 `ScreenshotOrderDecisionInput`，输出统一为 `ScreenshotOrderDecisionResult.eventDecisions`；协调器和摘要均消费同一结果，不存在第二个最终事件列表。
- Execution choice：项目规则要求单主代理且本任务不可独立拆分，采用 `superpowers:executing-plans` 在当前会话内按任务顺序执行，不派生子代理。
