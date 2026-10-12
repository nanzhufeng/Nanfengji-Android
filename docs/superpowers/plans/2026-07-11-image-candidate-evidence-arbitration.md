<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 图片候选证据仲裁 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 为图片账本导入保存候选来源和行级证据，仅在充分证据下自动裁决冲突，未决候选阻止确认导入并向用户说明原因。

**Architecture:** `ImageTextRecognizer` 为每条 OCR 结果附加不可变来源信息；`ImageTextExpenseParser` 将空间行和文本结果转为带字段证据的账目候选。新的纯 Kotlin 仲裁器按候选组输出选中或未决决定，`ImportReport` 负责把未决决定变为确认门槛，设置页只展示有限的可读摘要。

**Tech Stack:** Kotlin、Android/ML Kit、Jetpack Compose、JUnit 4、AndroidX instrumentation、现有 Gradle Wrapper。

## Global Constraints

- 不更改现有 L1/L2 分类、主导航、账目实体字段、CSV/XLSX 导入诊断或通知解析。
- 不用补差额、修改金额、写死月份或删除候选来通过图片对账；日/月汇总只能支持或阻止，不能生成明细。
- 既有 `OcrTextCandidate`、`ImageTextParseResult` 和 `ImageImportDiagnostic` 的新增字段必须提供默认值，保留现有调用和回归测试兼容性。
- 同金额但可读商户不同、同分钟但金额不同的账目不能自动合并。
- 未决候选必须保留来源和理由，必须阻止 `canConfirmImageImport`，不能静默丢弃或改写为其他候选。
- 不修改 `verification/image_import_samples` 的原始样本；不运行 `connectedDebugAndroidTest`、`adb uninstall`、`pm clear` 或模拟器重置。
- 本工作区已有大量用户未提交改动。每个任务只验证所列文件，不创建 Git 提交，除非工作区所有者随后明确要求。

---

## File Structure

- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/OcrRecognitionEvidence.kt`
  - 定义识别器、预处理、分块和原图尺寸的可序列化说明对象。
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/ImageTextRecognizer.kt`
  - 将每次 ML Kit 识别和每个长图分块的来源信息传入 `OcrTextCandidate`。
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/parser/ImageCandidateArbitrator.kt`
  - 仅依赖 Kotlin 模型，按候选字段证据生成 `PASSTHROUGH`、`RESOLVED` 或 `UNRESOLVED` 决定。
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/parser/ImageTextExpenseParser.kt`
  - 生成带行证据的候选并使用仲裁器替代当前末端 `selectBestImageEvents()` 的冲突选择职责。
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/ImportReport.kt`
  - 保存候选裁决摘要；未决候选必须加入图片导入阻止原因。
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt`
  - 把解析器裁决结果写入逐图 `ImageImportDiagnostic`，并沿用现有确认入口。
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt`
  - 在“逐图诊断”区域显示有限数量的候选裁决摘要。
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/OcrRecognitionEvidenceTest.kt`
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/data/parser/ImageCandidateArbitratorTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/parser/ImageTextExpenseParserTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/ImportReportTest.kt`
- Modify: `app/src/androidTest/java/com/nanzhufeng/expensecapture/data/importexport/ImageImportInstrumentedTest.kt`

## Shared Interfaces

```kotlin
enum class OcrRecognizerKind(val label: String) {
    UNKNOWN("未知"), CHINESE("中文"), LATIN("拉丁")
}

enum class OcrPreprocessKind(val label: String) {
    UNKNOWN("未知"), SOURCE("原图"), SCALED("放大"),
    HIGH_CONTRAST("高对比"), DARK_HIGH_CONTRAST("深色高对比"),
    DARK_LEDGER_CROP("深色账本裁剪"), LONG_TOP("长图顶部"), LONG_DETAIL("长图细节")
}

data class OcrRecognitionEvidence(
    val recognizerKind: OcrRecognizerKind = OcrRecognizerKind.UNKNOWN,
    val preprocessKind: OcrPreprocessKind = OcrPreprocessKind.UNKNOWN,
    val segmentIndex: Int = 0,
    val segmentCount: Int = 1,
    val segmentTop: Int = 0,
    val segmentBottom: Int = 0,
    val sourceImageWidth: Int = 0,
    val sourceImageHeight: Int = 0
) {
    fun toDisplaySummary(): String =
        "${recognizerKind.label}/${preprocessKind.label}/分块 ${segmentIndex}/${segmentCount} [${segmentTop}-${segmentBottom}]"
}

enum class ImageCandidateParsePath { SPATIAL_ROW, TEXT, TEXT_AGGREGATE }

enum class ImageMerchantQuality { READABLE, CATEGORY_ONLY, DAMAGED, NUMERIC_ONLY, NOISE }

enum class ImageCandidateDecisionStatus { PASSTHROUGH, RESOLVED, UNRESOLVED }

data class ImageCandidateFieldEvidence(
    val text: String,
    val rowIndex: Int?,
    val lineBox: OcrLineBox?,
    val usedImportedAtFallback: Boolean = false
)

data class ImageExpenseCandidate(
    val event: ParsedExpenseEvent,
    val origin: OcrRecognitionEvidence,
    val parsePath: ImageCandidateParsePath,
    val dateTimeEvidence: ImageCandidateFieldEvidence,
    val merchantEvidence: ImageCandidateFieldEvidence,
    val amountEvidence: ImageCandidateFieldEvidence,
    val merchantQuality: ImageMerchantQuality,
    val hasDayTotalSupport: Boolean
)

data class ImageCandidateDecision(
    val groupId: String,
    val status: ImageCandidateDecisionStatus,
    val candidates: List<ImageExpenseCandidate>,
    val selectedEvent: ParsedExpenseEvent?,
    val selectedSource: String,
    val selectedPosition: String,
    val reason: String
)

data class ImageCandidateArbitrationResult(
    val acceptedEvents: List<ParsedExpenseEvent>,
    val decisions: List<ImageCandidateDecision>
)

data class ImageCandidateDecisionDiagnostic(
    val groupId: String,
    val status: String,
    val candidateCount: Int,
    val selectedSource: String = "",
    val selectedPosition: String = "",
    val reason: String
)
```

`status` 只能是 `PASSTHROUGH`、`RESOLVED` 或 `UNRESOLVED`。`UNRESOLVED` 不产生可确认账目事件。

### Task 1: OCR 候选来源证据

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/OcrRecognitionEvidence.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/ImageTextRecognizer.kt:23-93, 138-224, 370-385`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/OcrRecognitionEvidenceTest.kt`

**Interfaces:**
- Consumes: 现有 `OcrLineBox` 与 `OcrTextCandidate(text, spatialText, lines)`。
- Produces: 带默认 `origin: OcrRecognitionEvidence` 的 `OcrTextCandidate`；后续解析器可追踪识别器、预处理和分块位置。

- [ ] **Step 1: 写入失败测试，锁定兼容默认值和来源摘要**

```kotlin
class OcrRecognitionEvidenceTest {
    @Test
    fun legacyOcrCandidateGetsUnknownSingleSegmentOrigin() {
        val candidate = OcrTextCandidate(
            text = "12/19 20:45 滴滴出行 35.00",
            spatialText = "12/19 20:45 | 滴滴出行 | 35.00",
            lines = emptyList()
        )

        assertEquals(OcrRecognizerKind.UNKNOWN, candidate.origin.recognizerKind)
        assertEquals(OcrPreprocessKind.UNKNOWN, candidate.origin.preprocessKind)
        assertEquals(0, candidate.origin.segmentIndex)
        assertEquals(1, candidate.origin.segmentCount)
    }

    @Test
    fun originSummaryIncludesRecognizerPreprocessAndSegmentRange() {
        val origin = OcrRecognitionEvidence(
            recognizerKind = OcrRecognizerKind.CHINESE,
            preprocessKind = OcrPreprocessKind.DARK_LEDGER_CROP,
            segmentIndex = 2,
            segmentCount = 4,
            segmentTop = 1200,
            segmentBottom = 2800
        )

        assertEquals("中文/深色账本裁剪/分块 2/4 [1200-2800]", origin.toDisplaySummary())
    }
}
```

- [ ] **Step 2: 运行测试，确认它因类型或属性尚不存在而失败**

Run:

```powershell
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
.\gradlew.bat :app:testDebugUnitTest --tests 'com.nanzhufeng.expensecapture.data.importexport.OcrRecognitionEvidenceTest' --project-prop=kotlin.incremental=false --project-prop=kotlin.incremental.useClasspathSnapshot=false
```

Expected: 编译失败，指出 `OcrRecognitionEvidence`、`origin` 或 `toDisplaySummary()` 不存在。

- [ ] **Step 3: 实现来源对象，并把它接入所有识别路径**

在新文件实现以下代码；中文显示文本必须与测试断言一致：

```kotlin
data class OcrRecognitionEvidence(
    val recognizerKind: OcrRecognizerKind = OcrRecognizerKind.UNKNOWN,
    val preprocessKind: OcrPreprocessKind = OcrPreprocessKind.UNKNOWN,
    val segmentIndex: Int = 0,
    val segmentCount: Int = 1,
    val segmentTop: Int = 0,
    val segmentBottom: Int = 0,
    val sourceImageWidth: Int = 0,
    val sourceImageHeight: Int = 0
) {
    fun toDisplaySummary(): String =
        "${recognizerKind.label}/${preprocessKind.label}/分块 ${segmentIndex}/${segmentCount} [${segmentTop}-${segmentBottom}]"
}
```

在 `OcrTextCandidate` 添加：

```kotlin
val origin: OcrRecognitionEvidence = OcrRecognitionEvidence()
```

将 `recognizeImage` 改为接收 `OcrRecognitionEvidence`，中文和拉丁识别分别复制该对象并设置 `recognizerKind`。在 `ImageTextRecognizer` 内增加：

```kotlin
private data class OcrBitmapInput(
    val bitmap: Bitmap,
    val preprocessKind: OcrPreprocessKind,
    val segmentIndex: Int,
    val segmentCount: Int,
    val segmentTop: Int,
    val segmentBottom: Int,
    val sourceImageWidth: Int,
    val sourceImageHeight: Int
) {
    fun origin(recognizer: OcrRecognizerKind) = OcrRecognitionEvidence(
        recognizerKind = recognizer,
        preprocessKind = preprocessKind,
        segmentIndex = segmentIndex,
        segmentCount = segmentCount,
        segmentTop = segmentTop,
        segmentBottom = segmentBottom,
        sourceImageWidth = sourceImageWidth,
        sourceImageHeight = sourceImageHeight
    )
}
```

将 `recognizeEnhancedBitmapCandidates` 的回调参数从 `Bitmap` 改为 `OcrBitmapInput`；原图、放大、高对比、深色裁剪、长图顶部和长图细节块都传入准确的预处理和分块范围。`processToOcrCandidate` 新增 `origin` 参数并写入构造结果。

- [ ] **Step 4: 重新运行 Task 1 测试**

Run: 使用 Step 2 的命令。

Expected: `OcrRecognitionEvidenceTest` 通过；旧三参数 `OcrTextCandidate` 构造仍可编译。

- [ ] **Step 5: 做聚焦审查，不提交改动**

Run:

```powershell
git diff --check -- app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/ImageTextRecognizer.kt app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/OcrRecognitionEvidence.kt app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/OcrRecognitionEvidenceTest.kt
```

Expected: 无空白错误。保留文件为未提交状态，因为工作区已有其他用户改动。

### Task 2: 纯 Kotlin 候选仲裁器

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/parser/ImageCandidateArbitrator.kt`
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/data/parser/ImageCandidateArbitratorTest.kt`

**Interfaces:**
- Consumes: `ParsedExpenseEvent`、`OcrRecognitionEvidence`、各字段的行级 `OcrLineBox` 与商户质量。
- Produces: `ImageCandidateArbitrationResult(acceptedEvents, decisions)`；每个 `UNRESOLVED` 决定的 `selectedEvent` 为 `null`。

- [ ] **Step 1: 写入失败测试，定义三种裁决结果**

```kotlin
class ImageCandidateArbitratorTest {
    @Test
    fun resolvesSpatialRowEvidenceOverTextOnlyDuplicate() {
        val result = ImageCandidateArbitrator.arbitrate(
            listOf(spatialCandidate("滴滴出行", 35.0), textOnlyCandidate("滴滴出行", 35.0))
        )

        assertEquals(listOf(35.0), result.acceptedEvents.map { it.amount })
        assertEquals(ImageCandidateDecisionStatus.RESOLVED, result.decisions.single().status)
        assertTrue(result.decisions.single().reason.contains("空间行"))
    }

    @Test
    fun keepsSameAmountDifferentReadableMerchantsAsSeparateEvents() {
        val result = ImageCandidateArbitrator.arbitrate(
            listOf(spatialCandidate("滴滴出行", 35.0), spatialCandidate("美团外卖", 35.0))
        )

        assertEquals(2, result.acceptedEvents.size)
        assertTrue(result.decisions.all { it.status == ImageCandidateDecisionStatus.PASSTHROUGH })
    }

    @Test
    fun marksConflictingTextOnlyCandidatesUnresolved() {
        val result = ImageCandidateArbitrator.arbitrate(
            listOf(textOnlyCandidate("滴滴出行", 35.0), textOnlyCandidate("滴滴出行", 53.0))
        )

        assertTrue(result.acceptedEvents.isEmpty())
        assertEquals(ImageCandidateDecisionStatus.UNRESOLVED, result.decisions.single().status)
        assertTrue(result.decisions.single().reason.contains("证据不足"))
    }
}
```

测试帮助方法必须使用以下固定条件：`timestamp = 1766151900000L`、`sourceType = SourceType.IMAGE`、`eventType = EventType.EXPENSE`、`confidence = 0.72`。`spatialCandidate` 的三个字段框使用日期时间行 `(20, 100, 180, 132)`、商户行 `(20, 140, 240, 172)`、金额行 `(500, 140, 650, 172)`，并设置 `parsePath = SPATIAL_ROW`、`merchantQuality = READABLE`。`textOnlyCandidate` 的三个 `lineBox` 均为 `null`、`parsePath = TEXT`、`merchantQuality = DAMAGED`。两个帮助方法都调用 `MerchantNormalizer.normalize(merchant)` 写入 `ParsedExpenseEvent.normalizedMerchant`。

- [ ] **Step 2: 运行测试，确认类或行为尚不存在**

Run:

```powershell
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
.\gradlew.bat :app:testDebugUnitTest --tests 'com.nanzhufeng.expensecapture.data.parser.ImageCandidateArbitratorTest' --project-prop=kotlin.incremental=false --project-prop=kotlin.incremental.useClasspathSnapshot=false
```

Expected: 编译失败，指出 `ImageCandidateArbitrator` 或候选模型不存在。

- [ ] **Step 3: 实现候选模型、分组和仲裁规则**

在新文件实现“Shared Interfaces”中的候选和结果类型，并定义以下核心入口：

```kotlin
object ImageCandidateArbitrator {
    fun arbitrate(candidates: List<ImageExpenseCandidate>): ImageCandidateArbitrationResult
}
```

分组必须先按同一自然日和一分钟时间窗口筛选。两条候选只有在以下任一条件成立时才进入同组：两个可读商户相似；或金额相同且其中一方商户质量不是可读商户。两个可读但不同商户的同金额候选必须分开成为 `PASSTHROUGH`。

对单候选组返回 `PASSTHROUGH`。对多候选组按以下顺序决定：空间行将日期时间、可读商户和金额绑定，且金额框位于同一/相邻行右侧时为充分证据；否则只有两个不同 `origin` 且日期时间、金额、标准化商户完全一致的路径可形成充分证据。没有充分证据或两个充分证据互相矛盾时返回 `UNRESOLVED`，不写入 `acceptedEvents`。所有决定必须给出中文理由和稳定 `groupId`。

- [ ] **Step 4: 重新运行 Task 2 测试与现有解析器单测**

Run:

```powershell
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
.\gradlew.bat :app:testDebugUnitTest --tests 'com.nanzhufeng.expensecapture.data.parser.ImageCandidateArbitratorTest' --tests 'com.nanzhufeng.expensecapture.data.parser.ImageTextExpenseParserTest' --project-prop=kotlin.incremental=false --project-prop=kotlin.incremental.useClasspathSnapshot=false
```

Expected: 新仲裁器三种状态测试通过，现有解析器 JVM 测试不回退。

- [ ] **Step 5: 做聚焦审查，不提交改动**

Run:

```powershell
git diff --check -- app/src/main/java/com/nanzhufeng/expensecapture/data/parser/ImageCandidateArbitrator.kt app/src/test/java/com/nanzhufeng/expensecapture/data/parser/ImageCandidateArbitratorTest.kt
```

Expected: 无空白错误；仲裁器不依赖 Android `Context`、ML Kit 或 Compose。

### Task 3: 解析器和导入报告接线

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/parser/ImageTextExpenseParser.kt:22-28, 209-258, 260-312, 464-505`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/ImportReport.kt:30-72, 91-124, 160-211`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/parser/ImageTextExpenseParserTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/ImportReportTest.kt`

**Interfaces:**
- Consumes: Task 1 的 `OcrTextCandidate.origin` 与 Task 2 的 `ImageCandidateArbitrator`。
- Produces: `ImageTextParseResult.candidateDecisions`、`ImageImportDiagnostic.candidateDecisions` 和由未决候选驱动的 `imageReconciliationBlockingReason`。

- [ ] **Step 1: 写入失败测试，锁定解析与阻止行为**

在 `ImageTextExpenseParserTest` 添加一个带空间框的候选和一个金额冲突的文本候选，断言：

```kotlin
val result = ImageTextExpenseParser.parseRecognizedOcrCandidates(
    candidates = listOf(spatialCandidate, textConflictCandidate),
    importedAt = importedAt,
    zoneId = ZoneId.of("Asia/Shanghai")
)

assertTrue(result.events.isEmpty())
assertEquals(ImageCandidateDecisionStatus.UNRESOLVED, result.candidateDecisions.single().status)
```

在 `ImportReportTest` 添加：

```kotlin
val report = ImportReport.combineImageReports(
    listOf(reportWithUnresolvedCandidateDecision())
)

assertFalse(report.canConfirmImageImport)
assertTrue(report.imageReconciliationBlockingReason.contains("候选证据不足或冲突未决"))
assertEquals(1, report.unresolvedImageCandidateCount)
```

- [ ] **Step 2: 运行失败测试**

Run:

```powershell
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
.\gradlew.bat :app:testDebugUnitTest --tests 'com.nanzhufeng.expensecapture.data.parser.ImageTextExpenseParserTest' --tests 'com.nanzhufeng.expensecapture.data.importexport.ImportReportTest' --project-prop=kotlin.incremental=false --project-prop=kotlin.incremental.useClasspathSnapshot=false
```

Expected: 编译失败，指出 `candidateDecisions`、`unresolvedImageCandidateCount` 或未决阻止逻辑不存在。

- [ ] **Step 3: 将解析结果改为候选流而非末端裸事件去重**

给 `ImageTextParseResult` 增加默认字段：

```kotlin
val candidateDecisions: List<ImageCandidateDecision> = emptyList()
```

把 `parseSpatialLedgerEventsFromCandidates` 改为生成 `ImageExpenseCandidate`：空间视觉行必须将 `SpatialDetailLine.rawLine`、视觉行索引、金额框、商户框和 `OcrTextCandidate.origin` 写入字段证据。对单个 `OcrTextCandidate.textVariants()` 调用既有文本解析，生成 `TEXT` 路径候选；跨候选文本回退只能标为 `TEXT_AGGREGATE`，不得被视为充分证据。

在 `parseRecognizedOcrCandidates` 中按以下固定顺序处理：生成空间候选、生成单候选文本候选、在两者均为空时保留现有跨候选回退、调用 `ImageCandidateArbitrator.arbitrate`、仅对 `acceptedEvents` 执行已有的主月份过滤与日合计支持检查。不要再调用 `selectBestImageEvents()` 来决定冲突胜者；该私有函数可以删除，或仅保留给不带证据的非冲突兼容路径。

日合计支持仅设置 `hasDayTotalSupport` 并出现在决定理由中。`reconcileWithParsedDayTotals()` 不得删除、生成或替换未决组中的候选。

- [ ] **Step 4: 将未决决定接入 `ImportReport`**

在 `ImportReport.kt` 定义 `ImageCandidateDecisionDiagnostic`，并给 `ImageImportDiagnostic` 添加：

```kotlin
val candidateDecisions: List<ImageCandidateDecisionDiagnostic> = emptyList()
```

在 `ImportReport` 添加：

```kotlin
val unresolvedImageCandidateCount: Int
    get() = imageDiagnostics.sumOf { diagnostic ->
        diagnostic.candidateDecisions.count { it.status == "UNRESOLVED" }
    }
```

修改 `buildImageReconciliationBlockingReason`，在 `events.isEmpty()` 的早退之前先检查未决数；当大于零时加入 `"候选证据不足或冲突未决：$count 组"`。现有月度、日度和条数对账原因继续追加，不覆盖未决原因。`combineImageReports()` 的消息在存在未决时改为“批量图片解析完成，但候选证据未决或对账未通过，已阻止确认导入”。

- [ ] **Step 5: 重新运行 Task 3 测试**

Run: 使用 Step 2 的命令。

Expected: 未决候选不会进入 `pendingImageEvents`，报告的确认按钮状态为禁用，已有无冲突解析测试保持通过。

- [ ] **Step 6: 做聚焦审查，不提交改动**

Run:

```powershell
git diff --check -- app/src/main/java/com/nanzhufeng/expensecapture/data/parser/ImageTextExpenseParser.kt app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/ImportReport.kt app/src/test/java/com/nanzhufeng/expensecapture/data/parser/ImageTextExpenseParserTest.kt app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/ImportReportTest.kt
```

Expected: 无空白错误；每个未决组都有来源、位置摘要与中文原因。

### Task 4: 导入预览与最近报告展示

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt:425-503`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt:224-365`
- Modify: `app/src/androidTest/java/com/nanzhufeng/expensecapture/data/importexport/ImageImportInstrumentedTest.kt`

**Interfaces:**
- Consumes: `ImageTextParseResult.candidateDecisions` 与 `ImageImportDiagnostic.candidateDecisions`。
- Produces: 逐图报告中的选中/未决候选摘要，以及覆盖真实图像和合成冲突候选的设备回归。

- [ ] **Step 1: 写入失败的直接 instrumentation 测试**

在 `ImageImportInstrumentedTest` 添加一条合成 `OcrTextCandidate` 用例：空间候选与损坏文本候选同笔时，断言单笔被保留且报告诊断含 `RESOLVED`；再添加金额冲突的文本候选，断言 `ImportReport.combineImageReports()` 的 `canConfirmImageImport` 为 `false` 且未决数为 1。

```kotlin
assertEquals("RESOLVED", resolvedReport.imageDiagnostics.single().candidateDecisions.single().status)
assertFalse(unresolvedReport.canConfirmImageImport)
assertEquals(1, unresolvedReport.unresolvedImageCandidateCount)
```

- [ ] **Step 2: 安装现有测试 APK 后直接运行该测试，确认失败**

Run:

```powershell
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest --project-prop=kotlin.incremental=false --project-prop=kotlin.incremental.useClasspathSnapshot=false
& 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' install -r app\build\outputs\apk\nanfeng\南枫记-v0.1.0-debug.apk
& 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' install -r app\build\outputs\apk\androidTest\debug\app-debug-androidTest.apk
& 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' shell am instrument -w -r -e class 'com.nanzhufeng.expensecapture.data.importexport.ImageImportInstrumentedTest#candidateDecisionsResolveStrongEvidenceAndBlockUnresolvedConflict' com.nanzhufeng.expensecapture.test/androidx.test.runner.AndroidJUnitRunner
```

Expected: 在 Task 4 实现前，测试因报告中没有候选决定字段或正确阻止行为而失败。该命令会覆盖安装测试包；执行完成前不要卸载或清除数据。

- [ ] **Step 3: 接线诊断和 Compose 摘要**

在 `MainActivity.previewImageImport()` 把 `parseResult.candidateDecisions` 转换为 `ImageCandidateDecisionDiagnostic`，写进该图片的 `ImageImportDiagnostic`。`parsedCount` 和 `pendingImageEvents` 只能使用仲裁后的 `parseResult.events`。

在 `SettingsScreen.ImportReportCard()` 的“逐图诊断”区域中，在现有解析预览之后显示每图前 4 条决定：

```kotlin
item.candidateDecisions.take(4).forEach { decision ->
    Text(
        "${decision.status}：${decision.selectedSource.ifBlank { "候选" }} ${decision.selectedPosition}。${decision.reason}",
        style = MaterialTheme.typography.labelSmall,
        color = if (decision.status == "UNRESOLVED") SuishoujiColors.DustyRed else SuishoujiColors.TextSecondary
    )
}
```

超过 4 条时显示“还有 N 组候选决定未显示”。未决时现有确认按钮继续由 `report.canConfirmImageImport` 禁用，按钮文案改为“候选未决或对账未通过”。不新增嵌套卡片或额外导航。

- [ ] **Step 4: 重新运行 Task 4 定向 instrumentation 测试**

Run: 使用 Step 2 的命令。

Expected: 合成强证据候选显示 `RESOLVED`，合成冲突显示 `UNRESOLVED` 并阻止确认。

- [ ] **Step 5: 做聚焦审查，不提交改动**

Run:

```powershell
git diff --check -- app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt app/src/androidTest/java/com/nanzhufeng/expensecapture/data/importexport/ImageImportInstrumentedTest.kt
```

Expected: 无空白错误；页面最多展示每图 4 条候选决定，未复制完整 OCR 文本。

### Task 5: 完整回归、覆盖安装和重新打开 App

**Files:**
- Verify: `app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/OcrRecognitionEvidenceTest.kt`
- Verify: `app/src/test/java/com/nanzhufeng/expensecapture/data/parser/ImageCandidateArbitratorTest.kt`
- Verify: `app/src/test/java/com/nanzhufeng/expensecapture/data/parser/ImageTextExpenseParserTest.kt`
- Verify: `app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/ImportReportTest.kt`
- Verify: `app/src/androidTest/java/com/nanzhufeng/expensecapture/data/importexport/ImageImportInstrumentedTest.kt`

**Interfaces:**
- Consumes: Task 1-4 的完成代码。
- Produces: 当前 Debug APK、完整图片回归输出和已重新打开的可视模拟器 App。

- [ ] **Step 1: 运行完整 JVM 定向回归并确认通过**

```powershell
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
.\gradlew.bat :app:testDebugUnitTest --tests 'com.nanzhufeng.expensecapture.data.importexport.OcrRecognitionEvidenceTest' --tests 'com.nanzhufeng.expensecapture.data.parser.ImageCandidateArbitratorTest' --tests 'com.nanzhufeng.expensecapture.data.parser.ImageTextExpenseParserTest' --tests 'com.nanzhufeng.expensecapture.data.importexport.ImportReportTest' --project-prop=kotlin.incremental=false --project-prop=kotlin.incremental.useClasspathSnapshot=false
```

Expected: Gradle 退出码为 0，所有四个定向测试类通过。

- [ ] **Step 2: 构建主 APK 和测试 APK**

```powershell
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest --project-prop=kotlin.incremental=false --project-prop=kotlin.incremental.useClasspathSnapshot=false
```

Expected: `BUILD SUCCESSFUL`，并存在 `app\build\outputs\apk\nanfeng\南枫记-v0.1.0-debug.apk`。

- [ ] **Step 3: 覆盖安装并直接运行完整图片回归**

```powershell
& 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' install -r app\build\outputs\apk\nanfeng\南枫记-v0.1.0-debug.apk
& 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' install -r app\build\outputs\apk\androidTest\debug\app-debug-androidTest.apk
& 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' shell am instrument -w -r -e class 'com.nanzhufeng.expensecapture.data.importexport.ImageImportInstrumentedTest' com.nanzhufeng.expensecapture.test/androidx.test.runner.AndroidJUnitRunner
```

Expected: 全部 `ImageImportInstrumentedTest` 通过；真实样本保留既有 2025-11、2026-06 的条数/金额断言与 `Codex pro 5X` 的独立明细断言。

- [ ] **Step 4: 恢复主 APK 并重新打开 App**

```powershell
& 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' install -r app\build\outputs\apk\nanfeng\南枫记-v0.1.0-debug.apk
& 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' shell am start -n com.nanzhufeng.expensecapture/.MainActivity
& 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' shell dumpsys window | Select-String 'mCurrentFocus|mFocusedApp'
```

Expected: 覆盖安装成功，焦点为 `com.nanzhufeng.expensecapture/.MainActivity`。不执行卸载、清数据、模拟器重置或 `connectedDebugAndroidTest`。

- [ ] **Step 5: 汇总证据并保留未提交改动**

记录构建结果、定向 JVM 测试结果、完整 instrumentation 通过数、APK 绝对路径与 App 已重新打开的焦点输出。不要提交、重置、删除或覆盖工作区中不属于本任务的改动。

## Plan Self-Review

- 规格中的来源溯源、行级候选、充分证据、未决阻止、有限 UI 摘要、TDD、真实样本回归和安全设备规则，分别由 Task 1 至 Task 5 覆盖。
- 所有新增类型、字段、测试类、验证命令和文件路径均在本计划中给出；没有未定义的后续任务引用。
- 计划未包含差额补账、固定金额、全量 OCR 重写、第三方 OCR、云端调用、分类体系改动或破坏性 Android 操作。
