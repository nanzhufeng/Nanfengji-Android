<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 图片导入逐日人工复核 Implementation Plan

> **For agentic workers:** 在当前会话逐任务执行；禁止新增子代理。每个任务完成后只运行其定向验证。

**Goal:** 让图片导入阻断报告可由用户逐日复核，但只有所有原有安全门槛恢复通过时才允许现有确认写入路径执行。

**Architecture:** `ImageImportReviewEngine` 是纯 Kotlin 草稿/重算层，不接触 Room。正式 `ImportReport` 承载逐图日对账与未决候选选项；Compose 复核页维护内存草稿，最后仅把经引擎验证的事件交给既有 `commitImageImport`。

**Tech Stack:** Kotlin、Jetpack Compose、Room、JUnit；仅 `emulator-5554` 覆盖安装，禁止清数据与 `connectedDebugAndroidTest`。

## 全局约束

- 不根据总额差猜测金额、补行、固定删行或扩大时间窗；未决保持阻断。
- 复核期间不写流水、统计、商户/分类学习或最终证据；`commitImageImport` 是唯一写入点。
- 复核为同一 Activity 页面，返回保留草稿；编辑复用原生输入模式。
- 复核不做部分导入；Find N5 不进行确认写入验证。

---

### Task 1: 正式报告暴露逐日证据与复核草稿引擎

**Files:**

- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/ImageImportReviewEngine.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/ImportReport.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/ImageImportAnalyzer.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/ImageImportReviewEngineTest.kt`

**Interfaces:**

```kotlin
data class ImageImportDayEvidence(
    val imageIndex: Int,
    val date: LocalDate,
    val expectedCents: Long,
    val parsedCents: Long,
    val parsedCount: Int
)
data class ImageImportReviewDraft(
    val includedEventIds: Set<String>,
    val selectedCandidateIds: Set<String>,
    val overrides: Map<String, ParsedExpenseEvent>
)
data class ImageImportReviewResult(
    val report: ImportReport,
    val remainingBlockers: List<String>,
    val canCommit: Boolean
)
```

- [ ] 先写失败测试：缺 ¥23 的日对账即使候选含 ¥23 也必须保持阻断；显式选择候选并提供完整事件后才允许该日通过；拒绝事件只影响其所属日。
- [ ] 在 ASCII 镜像运行 `:app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.data.importexport.ImageImportReviewEngineTest --no-daemon`，预期因类型不存在失败。
- [ ] 实现纯引擎：以稳定 ID 绑定原始事件/未决候选，重建待确认事件并调用同一日/月对账规则；任何未决、差额、来源缺失都返回 `canCommit=false`。
- [ ] 让 `ImageImportAnalyzer` 将每图 `ImageImportDayReconciliation` 与未决候选选项写入 `ImportReport`；批量合并保留图片索引，不跨不同原图静默合并日汇总。
- [ ] 重新运行目标测试及 `ImageImportAnalyzerTest`，再在中文工作区执行 `:app:compileDebugKotlin :app:compileDebugUnitTestKotlin --no-daemon`。

### Task 2: 复核页与原生编辑草稿

**Files:**

- Create: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/ImageImportReviewScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/ui/settings/ImageImportReviewUiStateTest.kt`

**Interfaces:**

```kotlin
data class ImageImportReviewUiState(
    val report: ImportReport,
    val draft: ImageImportReviewDraft,
    val selectedDay: LocalDate?
)
```

- [ ] 写失败状态测试：阻断报告显示逐日复核入口；系统返回不重置草稿；未通过时确认按钮不可用；草稿 `canCommit=true` 时才暴露确认动作。
- [ ] 在 ASCII 镜像运行目标测试，预期缺少状态/页面类型失败。
- [ ] 实现页面：来源报告中的“逐日复核”进入新页面，顶部显示零写入说明和剩余阻断数；日期卡展示期望/解析/差额；候选按直接证据、原始 OCR、来源和空间位置呈现。
- [ ] 编辑控件复用现有原生输入字段模式；采用、拒绝、编辑都仅更新 `ImageImportReviewDraft`，即时调用引擎重算。
- [ ] 运行目标测试与 `SettingsScreenLayoutTest`，在中文工作区编译 Debug。

### Task 3: 将复核结果接入现有确认与安全取消

**Files:**

- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/ImageImportReviewEngineTest.kt`
- Modify: `verification/ocr-diagnostics/failure-matrix-2026-07-12.md`
- Modify: `docs/local-build-and-device-check.md`

- [ ] 写失败测试：草稿未通过时传给确认路径的事件集为空；草稿通过时仅传引擎输出事件；取消清空草稿和现有待处理私有证据，不触碰流水。
- [ ] 实现：复核确认回调只在 `reviewResult.canCommit` 时调用既有 `commitImageImport`；普通预览报告仍保持原行为；离开/取消复核释放待处理证据并保留报告说明。
- [ ] 在 ASCII 镜像运行复核引擎全套测试；中文工作区运行 `:app:compileDebugKotlin :app:compileDebugUnitTestKotlin :app:assembleDebug --no-daemon`。
- [ ] 覆盖安装 `emulator-5554`，用 11 月长图只验证进入复核、4 个日差异、候选显示与前后零写账。不得确认导入。
- [ ] 将实际 Trace、编译和设备结果补入两份验证文档；只有报告无阻断时才安排独立的模拟器确认写入验收。

## 自检

- Task 1 提供可测试的报告和草稿边界；Task 2 只展示/编辑草稿；Task 3 是唯一能把草稿交给既有写入点的接线。
- 没有部分写入、总额推测或 Find N5 写入路径。
- 计划中的每一项验证均不依赖 `connectedDebugAndroidTest`。
