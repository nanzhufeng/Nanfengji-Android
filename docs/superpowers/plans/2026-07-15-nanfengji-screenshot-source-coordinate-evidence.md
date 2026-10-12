<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# Screenshot Source-Coordinate Evidence Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 将所有 OCR 行框统一为原图坐标，并用多维独立证据裁决订单总额，在不增加正常 OCR 输入的前提下修复美团多金额截图漏记。

**Architecture:** 图片识别层拥有唯一坐标变换合同，生产候选的 `lines` 一律为原图坐标；订单证据层新增唯一结算额解析器，按直接视觉证据、跨识别器佐证和通用结算证据分层裁决。坐标、裁切来源、页面顺序或单个关键词不得单独接受或拒绝金额。

**Tech Stack:** Kotlin、Android Bitmap、ML Kit Text Recognition、JUnit4、Gradle Android Plugin、ADB。

## Global Constraints

- 单主代理、一次一事、增量读取、最小验证；不启用子代理。
- 保护所有未提交和未跟踪成果；禁止 reset、restore、checkout、clean、stash 和覆盖无关改动。
- `ScreenshotOrderDecisionCore` 继续作为字段、订单身份、去重和动作的唯一裁决入口。
- 快速截图模式只处理原图、底部放大、底部高对比 3 个图像输入；每个输入最多中文和拉丁识别各一次，总计最多 6 次 ML Kit 调用。
- 不增加平台专属金额规则；不改反馈、账本写入、去重、备注、分类或 UI。
- 设备只允许 `adb install -r` 覆盖安装；禁止卸载、清数据、删账、重放旧图、修改数据库或删除证据原图。
- JVM 测试、Debug 构建和真实设备闭环分级报告，不能互相替代。

---

### Task 1: 建立原图坐标变换纯规则

**Files:**
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/OcrCoordinateTransform.kt`
- Create: `ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/OcrCoordinateTransformTest.kt`

**Interfaces:**
- Consumes: `OcrLineBox` 和一次 OCR 输入对应的原图裁切矩形、输入位图尺寸。
- Produces: `OcrSourceRect`、`OcrCoordinateTransform.toSource(line: OcrLineBox)`、`mergeOcrBounds(bounds: List<OcrLineBox>, text: String)`。

- [ ] **Step 1: 写原图、裁切缩放、横纵裁切和元素框合并的失败测试**

```kotlin
class OcrCoordinateTransformTest {
    @Test
    fun `payment crop scaled boxes map back to source image`() {
        val transform = OcrCoordinateTransform(
            sourceWidth = 1080,
            sourceHeight = 2616,
            sourceRect = OcrSourceRect(0, 1778, 1080, 2563),
            inputWidth = 3456,
            inputHeight = 2512
        )

        val mapped = transform.toSource(OcrLineBox("27.25", 2848, 2205, 3440, 2360))

        assertEquals("27.25", mapped.text)
        assertTrue(mapped.left in 888..891)
        assertTrue(mapped.top in 2466..2469)
        assertTrue(mapped.right in 1074..1076)
        assertTrue(mapped.bottom in 2514..2517)
    }

    @Test
    fun `line bounds fall back to union of element bounds`() {
        val merged = mergeOcrBounds(
            bounds = listOf(
                OcrLineBox("实付", 80, 40, 180, 90),
                OcrLineBox("款", 185, 40, 230, 90)
            ),
            text = "实付款"
        )

        assertEquals(OcrLineBox("实付款", 80, 40, 230, 90), merged)
    }
}
```

- [ ] **Step 2: 在 ASCII 镜像运行新测试并确认因类型不存在而失败**

Run: `gradlew.bat :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.importexport.OcrCoordinateTransformTest"`

Expected: FAIL，编译错误指向 `OcrCoordinateTransform`、`OcrSourceRect` 或 `mergeOcrBounds` 尚不存在。

- [ ] **Step 3: 实现纯坐标合同和边界合并**

```kotlin
import kotlin.math.roundToInt

internal data class OcrSourceRect(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    val width: Int = (right - left).coerceAtLeast(1)
    val height: Int = (bottom - top).coerceAtLeast(1)
}

internal data class OcrCoordinateTransform(
    val sourceWidth: Int,
    val sourceHeight: Int,
    val sourceRect: OcrSourceRect,
    val inputWidth: Int,
    val inputHeight: Int
) {
    fun toSource(line: OcrLineBox): OcrLineBox = line.copy(
        left = mapX(line.left),
        top = mapY(line.top),
        right = mapX(line.right),
        bottom = mapY(line.bottom)
    )

    private fun mapX(value: Int): Int =
        (sourceRect.left + value.toDouble() * sourceRect.width / inputWidth.coerceAtLeast(1))
            .roundToInt().coerceIn(0, sourceWidth)

    private fun mapY(value: Int): Int =
        (sourceRect.top + value.toDouble() * sourceRect.height / inputHeight.coerceAtLeast(1))
            .roundToInt().coerceIn(0, sourceHeight)
}

internal fun mergeOcrBounds(bounds: List<OcrLineBox>, text: String): OcrLineBox? =
    bounds.takeIf { it.isNotEmpty() }?.let { values ->
        OcrLineBox(
            text = text,
            left = values.minOf(OcrLineBox::left),
            top = values.minOf(OcrLineBox::top),
            right = values.maxOf(OcrLineBox::right),
            bottom = values.maxOf(OcrLineBox::bottom)
        )
    }
```

- [ ] **Step 4: 运行坐标测试并确认通过**

Run: `gradlew.bat :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.importexport.OcrCoordinateTransformTest"`

Expected: PASS。

- [ ] **Step 5: 只提交坐标合同和测试**

```powershell
git add -- ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/OcrCoordinateTransform.kt ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/OcrCoordinateTransformTest.kt
git commit -m "feat: 统一 OCR 原图坐标合同"
```

### Task 2: 将所有识别候选接入原图坐标

**Files:**
- Modify: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/ImageTextRecognizer.kt`
- Modify: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/OcrRecognitionEvidence.kt`
- Modify: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/diagnostic/OcrDiagnosticTrace.kt`
- Modify: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/diagnostic/OcrDiagnosticTraceFactory.kt`
- Modify: `ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/OcrRecognitionEvidenceTest.kt`
- Modify: `ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/data/diagnostic/OcrDiagnosticTraceFactoryTest.kt`

**Interfaces:**
- Consumes: Task 1 的 `OcrCoordinateTransform` 和 `OcrSourceRect`。
- Produces: 所有生产 `OcrTextCandidate.lines` 均为原图坐标；`OcrRecognitionEvidence` 和诊断记录保留裁切矩形与 OCR 输入尺寸。

- [ ] **Step 1: 写候选来源几何和诊断序列化失败测试**

```kotlin
@Test
fun originRetainsCropAndInputGeometry() {
    val origin = OcrRecognitionEvidence(
        preprocessKind = OcrPreprocessKind.PAYMENT_TOTAL_CROP,
        sourceCropLeft = 0,
        sourceCropTop = 1778,
        sourceCropRight = 1080,
        sourceCropBottom = 2563,
        inputImageWidth = 3456,
        inputImageHeight = 2512
    )

    assertEquals(1778, origin.sourceCropTop)
    assertEquals(3456, origin.inputImageWidth)
}
```

在 `OcrDiagnosticTraceFactoryTest` 的 JSON 往返测试中加入 `sourceCropTop = 1778`、`sourceCropBottom = 2563`、`inputImageWidth = 3456`、`inputImageHeight = 2512`，并断言解码后保持一致。

- [ ] **Step 2: 运行来源和诊断测试并确认因新字段不存在而失败**

Run: `gradlew.bat :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.importexport.OcrRecognitionEvidenceTest" --tests "com.nanzhufeng.expensecapture.data.diagnostic.OcrDiagnosticTraceFactoryTest"`

Expected: FAIL，编译错误指向新增几何字段不存在。

- [ ] **Step 3: 扩展可追溯来源字段，全部提供兼容默认值**

```kotlin
data class OcrRecognitionEvidence(
    val recognizerKind: OcrRecognizerKind = OcrRecognizerKind.UNKNOWN,
    val preprocessKind: OcrPreprocessKind = OcrPreprocessKind.UNKNOWN,
    val segmentIndex: Int = 0,
    val segmentCount: Int = 1,
    val segmentTop: Int = 0,
    val segmentBottom: Int = 0,
    val sourceImageWidth: Int = 0,
    val sourceImageHeight: Int = 0,
    val sourceCropLeft: Int = 0,
    val sourceCropTop: Int = 0,
    val sourceCropRight: Int = sourceImageWidth,
    val sourceCropBottom: Int = sourceImageHeight,
    val inputImageWidth: Int = sourceImageWidth,
    val inputImageHeight: Int = sourceImageHeight
)
```

`OcrDiagnosticCandidateTrace` 添加同名字段并设置 `= 0` 默认值；`OcrDiagnosticTraceFactory.toTrace()` 逐字段复制，保证旧 JSON 可解码。

- [ ] **Step 4: 重构识别输入，使裁切、缩放和高对比共享几何**

在 `ImageTextRecognizer` 内将 `OcrBitmapInput` 固定为：

```kotlin
private data class OcrBitmapInput(
    val bitmap: Bitmap,
    val preprocessKind: OcrPreprocessKind,
    val sourceRect: OcrSourceRect,
    val segmentIndex: Int,
    val segmentCount: Int,
    val sourceImageWidth: Int,
    val sourceImageHeight: Int
) {
    val transform: OcrCoordinateTransform = OcrCoordinateTransform(
        sourceWidth = sourceImageWidth,
        sourceHeight = sourceImageHeight,
        sourceRect = sourceRect,
        inputWidth = bitmap.width,
        inputHeight = bitmap.height
    )
}
```

原图使用 `(0, 0, source.width, source.height)`；总额裁切使用 `(0, top, source.width, bottom)`；长图分块使用 `(0, segmentTop, source.width, segmentBottom)`；横向裁切把左右边界写入 `sourceRect`。缩放和高对比只替换位图，保留同一 `sourceRect`。现有快速模式仍只调用原图、底部放大、底部高对比 3 个输入。

- [ ] **Step 5: 在候选创建处恢复行框并映射为原图坐标**

```kotlin
private fun Text.toOcrLineBoxes(transform: OcrCoordinateTransform): List<OcrLineBox> =
    textBlocks.flatMap { block ->
        block.lines.mapNotNull { line ->
            val local = line.boundingBox?.let { box ->
                OcrLineBox(line.text, box.left, box.top, box.right, box.bottom)
            } ?: mergeOcrBounds(
                bounds = line.elements.mapNotNull { element ->
                    element.boundingBox?.let { box ->
                        OcrLineBox(element.text, box.left, box.top, box.right, box.bottom)
                    }
                },
                text = line.text
            )
            local?.let(transform::toSource)
        }
    }
```

`processToOcrCandidate` 接收 `OcrCoordinateTransform`，先生成原图坐标行框，再生成 `spatialText`。原图预识别也使用全图 transform，不保留第二套本地坐标。

- [ ] **Step 6: 运行来源、诊断、坐标和现有 OCR 策略测试**

Run: `gradlew.bat :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.importexport.*" --tests "com.nanzhufeng.expensecapture.data.diagnostic.OcrDiagnosticTraceFactoryTest"`

Expected: PASS；快速模式源码中仍只有 3 个图像输入，不出现新增识别分支。

- [ ] **Step 7: 提交识别器接线与诊断合同**

```powershell
git add -- ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/ImageTextRecognizer.kt ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/OcrRecognitionEvidence.kt ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/diagnostic/OcrDiagnosticTrace.kt ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/diagnostic/OcrDiagnosticTraceFactory.kt ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/OcrRecognitionEvidenceTest.kt ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/data/diagnostic/OcrDiagnosticTraceFactoryTest.kt
git commit -m "refactor: 统一 OCR 候选原图坐标"
```

### Task 3: 建立唯一多维结算额证据所有者

**Files:**
- Create: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotSettlementEvidenceResolver.kt`
- Modify: `ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderPageEvidence.kt`
- Modify: `ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderDecisionTest.kt`
- Create: `ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotSettlementEvidenceResolverTest.kt`

**Interfaces:**
- Consumes: 原图坐标的 `OcrTextCandidate`、识别器种类、预处理来源和订单页文本。
- Produces: `ScreenshotSettlementResolution(evidence, conflict)`；`ScreenshotOrderPageEvidenceExtractor` 不再私有实现结算额优先级。

- [ ] **Step 1: 写真实失败拓扑和“不确定单项不得硬裁决”测试**

```kotlin
@Test
fun `missing label coordinates still accepts independently corroborated order total`() {
    val result = resolve(
        sourceText = "订单信息\n商品费用\n满佳喜超市(相城中心店)>\n商品甲 实付¥1.02\n商品乙 实付¥0.54\n商品丙 实付¥1.30\n实付款",
        cropAmounts = listOf(
            cropCandidate(OcrRecognizerKind.CHINESE, "实付¥1.30\n¥27.25"),
            cropCandidate(OcrRecognizerKind.LATIN, "¥27.25")
        )
    )

    assertEquals(27.25, result.evidence?.value ?: 0.0, 0.001)
    assertFalse(result.conflict)
}

@Test
fun `crop source alone neither accepts nor rejects an amount`() {
    val result = resolve(
        sourceText = "订单信息\n商品费用",
        cropAmounts = listOf(cropCandidate(OcrRecognizerKind.CHINESE, "¥27.25"))
    )

    assertNull(result.evidence)
    assertFalse(result.conflict)
}

@Test
fun `two independently supported totals remain a conflict`() {
    val result = resolve(
        sourceText = "订单信息\n商品费用\n实付款\n总计",
        cropAmounts = listOf(
            cropCandidate(OcrRecognizerKind.CHINESE, "¥27.25\n¥31.80"),
            cropCandidate(OcrRecognizerKind.LATIN, "27.25\n31.80")
        )
    )

    assertTrue(result.conflict)
}
```

- [ ] **Step 2: 运行新解析器测试并确认因所有者不存在而失败**

Run: `gradlew.bat :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotSettlementEvidenceResolverTest"`

Expected: FAIL，编译错误指向解析器和 resolution 类型不存在。

- [ ] **Step 3: 实现分层证据模型**

```kotlin
internal enum class SettlementEvidenceTier(val rank: Int) {
    GENERIC_SETTLEMENT(10),
    CORROBORATED_TOTAL(20),
    DIRECT_TOTAL_ROW(30)
}

internal data class ScreenshotSettlementResolution(
    val evidence: ScreenshotFieldEvidence<Double>? = null,
    val conflict: Boolean = false
)

private data class RankedSettlementEvidence(
    val amount: Double,
    val tier: SettlementEvidenceTier,
    val dimensions: Set<SettlementEvidenceDimension>,
    val snippets: List<String>
)

internal enum class SettlementEvidenceDimension {
    TOTAL_SEMANTIC,
    SOURCE_GEOMETRY,
    RECOGNIZER_CONSENSUS,
    ORDER_STRUCTURE,
    ITEM_EXCLUSION
}
```

`DIRECT_TOTAL_ROW` 必须同时具备 `TOTAL_SEMANTIC + SOURCE_GEOMETRY`。`CORROBORATED_TOTAL` 必须具备 `TOTAL_SEMANTIC + RECOGNIZER_CONSENSUS + ORDER_STRUCTURE`，且商品“实付”金额已排除；中文与拉丁识别器算两个识别器，同一识别器的 `text/spatialText` 不重复计票。裁切来源、坐标缺失、页面顺序或单个关键词不产生独立 tier。

解析器公开入口与无坐标佐证路径按以下实现；直接视觉行和通用结算路径由现有函数迁入后统一返回 `RankedSettlementEvidence`：

```kotlin
internal object ScreenshotSettlementEvidenceResolver {
    fun resolve(
        candidates: List<OcrTextCandidate>,
        normalizedLines: List<String>
    ): ScreenshotSettlementResolution = resolveRanked(
        directTotalRows(candidates) +
            corroboratedTotals(candidates, normalizedLines) +
            genericSettlementEvidence(candidates, normalizedLines)
    )

    private fun corroboratedTotals(
        candidates: List<OcrTextCandidate>,
        normalizedLines: List<String>
    ): List<RankedSettlementEvidence> {
        val nonCropLines = candidates
            .filterNot { it.origin.preprocessKind == OcrPreprocessKind.PAYMENT_TOTAL_CROP }
            .flatMap(OcrTextCandidate::textVariants)
            .flatMap { it.lineSequence().toList() }
        val hasTotalSemantic = nonCropLines.any(::isOrderTotalLabel)
        val hasOrderStructure = normalizedLines.any { "订单信息" in it } &&
            normalizedLines.any { "商品费用" in it }
        if (!hasTotalSemantic || !hasOrderStructure) return emptyList()

        val observations = candidates
            .filter { candidate ->
                candidate.origin.preprocessKind == OcrPreprocessKind.PAYMENT_TOTAL_CROP &&
                    candidate.origin.recognizerKind != OcrRecognizerKind.UNKNOWN
            }
            .flatMap { candidate ->
                candidate.textVariants().flatMap { text ->
                    text.lineSequence().mapNotNull { line ->
                        val normalized = normalizeLine(line)
                        val itemPaid = normalized.contains("实付") && !isOrderTotalLabel(normalized)
                        if (itemPaid) null else decimalAmountPattern.find(normalized)
                            ?.groupValues?.getOrNull(1)
                            ?.standardDecimal()?.toDoubleOrNull()
                            ?.takeIf { it > 0.0 }
                            ?.let { amount ->
                                SettlementObservation(
                                    amount = amount,
                                    recognizer = candidate.origin.recognizerKind,
                                    snippet = normalized
                                )
                            }
                    }.toList()
                }
            }
            .distinctBy { observation ->
                Triple(observation.amount.toCents(), observation.recognizer, observation.snippet)
            }

        return observations.groupBy { it.amount.toCents() }.values.mapNotNull { group ->
            val recognizers = group.map(SettlementObservation::recognizer).distinct()
            group.takeIf { recognizers.size >= 2 }?.let { supported ->
                RankedSettlementEvidence(
                    amount = supported.first().amount,
                    tier = SettlementEvidenceTier.CORROBORATED_TOTAL,
                    dimensions = setOf(
                        SettlementEvidenceDimension.TOTAL_SEMANTIC,
                        SettlementEvidenceDimension.RECOGNIZER_CONSENSUS,
                        SettlementEvidenceDimension.ORDER_STRUCTURE,
                        SettlementEvidenceDimension.ITEM_EXCLUSION
                    ),
                    snippets = supported.map(SettlementObservation::snippet).distinct()
                )
            }
        }
    }
}
```

- [ ] **Step 4: 只在最高证据层内合并或报告冲突**

```kotlin
private fun resolveRanked(values: List<RankedSettlementEvidence>): ScreenshotSettlementResolution {
    if (values.isEmpty()) return ScreenshotSettlementResolution()
    val highestRank = values.maxOf { it.tier.rank }
    val highest = values.filter { it.tier.rank == highestRank }
    val grouped = highest.groupBy { (it.amount * 100.0).roundToLong() }
    if (grouped.size > 1) return ScreenshotSettlementResolution(conflict = true)
    val winner = grouped.values.single()
    return ScreenshotSettlementResolution(
        evidence = ScreenshotFieldEvidence(
            value = winner.first().amount,
            snippets = winner.flatMap(RankedSettlementEvidence::snippets).distinct(),
            confidence = 9
        )
    )
}
```

- [ ] **Step 5: 将订单页面提取器接到唯一解析器并删除临时兜底**

`ScreenshotOrderPageEvidenceExtractor.extract()` 调用：

```kotlin
val settlement = ScreenshotSettlementEvidenceResolver.resolve(
    candidates = candidates,
    normalizedLines = normalizedLines
)
```

删除 `paymentTotalCropSettlementEvidence`、`CropSettlementAmount` 以及提交 `029b4ac` 引入的“外部标签 + 重复裁切金额”私有分支；把现有直接总额、优惠结算、空间结算和文本结算逻辑迁入解析器，避免第二个结算额所有者。

- [ ] **Step 6: 运行新解析器、订单决策和订单页面测试**

Run: `gradlew.bat :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotSettlementEvidenceResolverTest" --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotOrderDecisionTest" --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotOrderPageEvidenceTest"`

Expected: PASS；真实拓扑选择 `27.25`，商品金额不参与整单竞争，两个独立支持的不同总额仍为冲突。

- [ ] **Step 7: 提交结算额所有权收敛**

```powershell
git add -- ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotSettlementEvidenceResolver.kt ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderPageEvidence.kt ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotSettlementEvidenceResolverTest.kt ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderDecisionTest.kt
git commit -m "refactor: 统一截图结算额证据裁决"
```

### Task 4: 最小充分验证、覆盖安装和真实闭环

**Files:**
- Modify only if unprotected at execution time: `ExpenseCaptureSystem/docs/CURRENT_HANDOFF.md`
- No production source changes in this task.

**Interfaces:**
- Consumes: Tasks 1–3 的实现和测试。
- Produces: JVM 契约、Debug 构建、安装状态和新截图真实链路的分级证据。

- [ ] **Step 1: 核对主工作区与 ASCII 镜像相关文件哈希一致**

对 Tasks 1–3 的源文件和测试逐个执行 SHA-256 比较；任何不一致先停止，不使用复制覆盖未知改动。

- [ ] **Step 2: 运行最小充分 JVM 契约和 Debug 构建**

Run: `gradlew.bat :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.importexport.OcrCoordinateTransformTest" --tests "com.nanzhufeng.expensecapture.data.importexport.OcrRecognitionEvidenceTest" --tests "com.nanzhufeng.expensecapture.data.diagnostic.OcrDiagnosticTraceFactoryTest" --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotSettlementEvidenceResolverTest" --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotOrderDecisionTest" --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotOrderPageEvidenceTest" :app:assembleDebug`

Expected: BUILD SUCCESSFUL，无失败测试。

- [ ] **Step 3: 覆盖安装并启动模拟器与已连接 OPPO**

```powershell
adb -s emulator-5554 install -r app\build\outputs\apk\debug\app-debug.apk
adb -s 3B157F009E800000 install -r app\build\outputs\apk\debug\app-debug.apk
adb -s emulator-5554 shell am start -W -n com.nanzhufeng.expensecapture/.MainActivity
adb -s 3B157F009E800000 shell am start -W -n com.nanzhufeng.expensecapture/.MainActivity
```

Expected: 两次安装均为 `Success`，两次启动均为 `Status: ok`；OPPO 未连接时只报告并继续模拟器，不清数据。

- [ ] **Step 4: 用一张新的 OPPO 美团订单截图验收真实链路**

只读核对该次新 MediaStore 行、`screenshot_evidence`、候选来源几何、`analysisSummary`、`decisionReason` 和关联账本。确认：快速路径只有 3 个 OCR 图像输入；`27.25` 为唯一结算额；商品 `1.02/0.54/1.30` 被排除；最终状态、账本和提示一致。

Expected: 新截图真实链路正确时标记 OPPO 验收通过；若证据仍不一致，停在第一个错误边界，不继续增加关键词或特判。

- [ ] **Step 5: 仅在交接文档无受保护改动时更新验证等级**

若 `docs/CURRENT_HANDOFF.md` 仍有用户或其他任务改动，不编辑、不暂存，改为在最终回报列出应补充内容。若文件干净，只记录已实现、JVM、构建、模拟器、OPPO 和待验证边界，不改写历史。

- [ ] **Step 6: 最终状态核对**

Run: `git status --short` and `git log -5 --oneline`

Expected: 只剩任务开始前已存在的受保护文档/计划改动；本任务代码均已按任务提交。
