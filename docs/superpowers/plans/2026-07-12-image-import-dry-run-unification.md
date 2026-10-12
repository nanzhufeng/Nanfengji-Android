<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 图片导入完整分析与零写入诊断 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 让图片 OCR 诊断与正式图片导入使用同一套完整写入前分析链路。

**Architecture:** 从 `MainActivity` 提取不写 Room 的批量图片导入分析器，返回正式导入使用的 `ImportReport` 和逐图轨迹。诊断只展示同一结果；正式导入只在确认后写账。

**Tech Stack:** Kotlin、Compose、Room、ML Kit OCR、JUnit、Android instrumentation。

## Global Constraints

- 诊断不得写流水、统计、学习、真实证据或执行月份替换。
- 16 长账单是图片导入基准；122 平台截图只用于截图+OCR 单笔证据基准。
- 暂时隐藏通知辅助 UI，不删除通知实现、授权或证据。
- 备份恢复只用于跨设备完整迁移；展开内屏导出与记录来源等高，外屏按内容自适应。
- 保留所有工作树成果；仅暂存任务文件，禁止 reset、checkout、clean。

---

### Task 1: 提取唯一图片导入分析器

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/ImageImportAnalyzer.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt:1045-1204`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/ImageImportAnalyzerTest.kt`

**Interfaces:**

```kotlin
data class ImageImportAnalysisResult(val report: ImportReport, val traces: List<ImageImportTrace>)
class ImageImportAnalyzer(private val recognize: suspend (Uri) -> List<OcrTextCandidate>) {
    suspend fun analyze(uris: List<Uri>): ImageImportAnalysisResult
}
```

- [ ] **Step 1: Write failing tests.**

```kotlin
@Test fun `analyze combines reports and preserves every image trace`() = runTest {
    val result = analyzer.analyze(listOf(firstUri, secondUri))
    assertEquals(expectedCombinedReport, result.report)
    assertEquals(2, result.traces.size)
}
@Test fun `ocr failure is a failed report and never a write`() = runTest {
    assertEquals(1, failingAnalyzer.analyze(listOf(firstUri)).report.failedCount)
}
```

- [ ] **Step 2: Run RED in the ASCII mirror.**

```powershell
cd C:\nfg-ecs-image-import
.\gradlew.bat :app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.data.importexport.ImageImportAnalyzerTest --no-daemon
```

Expected: compile failure because the analyzer types are absent.

- [ ] **Step 3: Implement.** Move non-writing OCR, parsing, arbitration, batch merge, reconciliation and `ImportReport.combineImageReports` logic from `previewImageImport`, `buildImageImportReport`, and `previewImageImports` into `ImageImportAnalyzer`. Preserve algorithms. The analyzer must not receive `ExpenseRepository`.
- [ ] **Step 4: Rewire preview.** Make MainActivity call `analyzer.analyze(selectedUris)`; keep `commitImageImport` as the only repository-writing path and preserve `canConfirmImageImport`.
- [ ] **Step 5: Run GREEN.**

```powershell
cd C:\nfg-ecs-image-import
.\gradlew.bat :app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.data.importexport.ImageImportAnalyzerTest --no-daemon
cd C:\Users\Administrator\Documents\软件开发\ExpenseCaptureSystem
.\gradlew.bat :app:compileDebugKotlin :app:compileDebugUnitTestKotlin --no-daemon
```

Expected: targeted tests and compile tasks succeed.
- [ ] **Step 6: Commit `refactor: unify image import analysis`.**

### Task 2: 让 Debug 诊断复用完整图片导入分析

**Files:**
- Modify: `app/src/debug/java/com/nanzhufeng/expensecapture/debug/diagnostic/OcrDiagnosticRunner.kt`
- Modify: `app/src/debug/java/com/nanzhufeng/expensecapture/debug/OcrDiagnosticActivity.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/diagnostic/OcrDiagnosticTrace.kt`
- Test: `app/src/androidTest/java/com/nanzhufeng/expensecapture/data/diagnostic/OcrDiagnosticRunnerInstrumentedTest.kt`

- [ ] **Step 1: Write failing instrumentation test.**

```kotlin
@Test fun imageImportReplay_exposesFullReport_withoutDatabaseChange() = runTest {
    val before = snapshotDatabase()
    val trace = runner.run(imageUri, "ledger.jpg", OcrDiagnosticMode.IMAGE_IMPORT)
    assertEquals(before, snapshotDatabase())
    assertNotNull(trace.imageImportReport)
}
```

- [ ] **Step 2: Run RED on `emulator-5554` only.**

```powershell
.\gradlew.bat :app:connectedDebugAndroidTest --tests com.nanzhufeng.expensecapture.data.diagnostic.OcrDiagnosticRunnerInstrumentedTest
```

Expected: failure because the trace has no full report.
- [ ] **Step 3: Implement.** `IMAGE_IMPORT` calls `ImageImportAnalyzer.analyze` and serializes report counts, blockers, reconciliation and per-image trace. `DryRunScreenshotCapturePersistence` and `ScreenshotEvidenceCoordinator` stay exclusive to `TRANSACTION_SCREENSHOT`.
- [ ] **Step 4: Update Debug UI.** Render “图片导入完整分析（不写账）”, report summary/blocker, then expandable image traces; provide no commit action.
- [ ] **Step 5: Run GREEN.** Re-run the direct class, then `:app:compileDebugKotlin :app:compileDebugAndroidTestKotlin`; reopen the app afterward.
- [ ] **Step 6: Commit `feat: replay full image import analysis in diagnostics`.**

### Task 3: 整理记录来源与分屏卡片高度

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt:80-300,526-650,911-1048`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt:500-625`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreenLayoutTest.kt`

- [ ] **Step 1: Write failing pure-layout tests.**

```kotlin
@Test fun sourceContainsImportAndReportButNotNotification() {
    assertFalse(RecordSourceSection.NOTIFICATION_ASSISTANCE in recordSourceSections(report))
}
@Test fun exportMatchesSourceOnlyOnExpanded() {
    assertTrue(exportCardHeightPolicy(true).matchRecordSource)
    assertFalse(exportCardHeightPolicy(false).matchRecordSource)
}
```

- [ ] **Step 2: Run RED in ASCII mirror:** `:app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.ui.settings.SettingsScreenLayoutTest`; expected missing policy types.
- [ ] **Step 3: Implement.** Record-source card renders screenshot status, existing image import, then existing latest report/confirm/cancel. Hide notification chips and setup navigation while preserving callbacks/data. Keep backup unchanged. Use equal height only when expanded.
- [ ] **Step 4: Run GREEN:** targeted test, then `:app:assembleDebug`; inspect compact/expanded emulator widths.
- [ ] **Step 5: Commit `feat: consolidate image import controls in record source`.**

### Task 4: 用 16 张长账单验收统一链路

**Files:**
- Modify: `verification/ocr-diagnostics/failure-matrix-2026-07-12.md`
- Modify: `docs/local-build-and-device-check.md`
- Test: `app/src/androidTest/java/com/nanzhufeng/expensecapture/data/diagnostic/OcrDiagnosticRunnerInstrumentedTest.kt`

- [ ] **Step 1: 逐张记录** URI/hash、OCR、月份/笔数/总额、待确认、阻断原因与前后快照；无 trace 只能标为基础设施失败。
- [ ] **Step 2: 比较诊断与正常预览报告。** `failedCount`、`pendingImageEvents`、`imageDiagnostics`、`imageReconciliationSummary`、`imageReconciliationBlockingReason`、`validatedImageMonthKeys` 必须一致。
- [ ] **Step 3: 只为已证实失败写样本回归。** 测试名含 SHA/阶段；禁止改金额、删行、扩大去重或凑总额。
- [ ] **Step 4: 零写入批量通过后，仅在模拟器明确测试数据做一次正常确认写入验收。** 验证报告、流水、备注、统计；不在 Find N5 执行破坏性操作。
- [ ] **Step 5: 更新实测矩阵/设备记录并提交 `test: validate unified image import diagnostics`。**

## Plan self-review

- Task 1 建立唯一预写入入口；Task 2 防止诊断绕过；Task 3 覆盖记录来源、隐藏通知和高度规则；Task 4 覆盖 16 图验收。
- 未留未决实现项；Task 2 使用 Task 1 的 `ImageImportAnalysisResult`，Task 3-4 使用其 `ImportReport`。
