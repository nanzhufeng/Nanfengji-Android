<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 截图统一分析 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 让单笔交易截图的自动收录、手动预览和诊断回放复用带坐标的唯一分析结果，并保存可查看的失败明细。

**Architecture:** 先建立不依赖 Android/Room 的 `ScreenshotAnalysisEngine`，然后让协调器成为唯一写入适配器，最后增加迁移安全的分析摘要和界面读取入口。长账单多行图片继续使用现有 `ImageImportAnalyzer`。

**Tech Stack:** Kotlin、JUnit4、Room、Compose、ML Kit OCR 既有 `OcrTextCandidate/OcrLineBox`。

## 全局约束

- 仅截图 + OCR 自动收录；通知路径不恢复。
- 不猜金额小数、不以总额差、商户 OCR 或扩大时间窗凑账。
- 仅 `adb install -r`；不卸载、不清数据、不运行 `connectedDebugAndroidTest`。
- JVM 断言只在物理 `C:` ASCII 镜像执行；中文工作区构建只证明编译。
- 保护当前脏工作区；不 reset、checkout、clean、stash 或覆盖无关改动。

### Task 1: 坐标保留的纯分析结果

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotAnalysis.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderPageEvidence.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderPageEvidenceTest.kt`

- [ ] 先写失败用例：同一候选内 `实付款` 与右侧 `¥27.65` 有相同行坐标、同时存在商品 `实付¥3.99` 时，结算额必须为 `27.65`。
- [ ] 在 ASCII 镜像仅运行该测试，确认因没有空间配对而失败。
- [ ] 实现视觉行配对和不可变分析结果；不改数据库或设备。
- [ ] 重新运行该测试及订单字段提取测试，确认通过。

### Task 2: 唯一写入协调器

**Files:**
- Modify: `ScreenshotEvidenceCoordinator.kt`、`ImageEvidenceIngestion.kt`、`OcrDiagnosticRunner.kt`
- Modify: `ScreenshotEvidenceCoordinatorTest.kt`，新增分析器测试。

- [ ] 先写失败用例，断言自动收录和诊断使用同一分析结论，旧页面正则不能把已认证结果改为待核对。
- [ ] 运行失败用例。
- [ ] 让协调器只消费 `ScreenshotAnalysisResult`；干运行与自动收录只替换持久化适配器。
- [ ] 运行截图协调器、诊断和现有订单证据定向回归。

### Task 3: 失败明细持久化与可读界面

**Files:**
- Modify: `ScreenshotEvidenceEntity.kt`、`AppDatabase.kt`、相关 DAO/持久化、证据详情 UI。
- Create: 仅在需要时新增分析摘要序列化模型及测试。

- [ ] 先写迁移/实体失败用例，覆盖旧证据行保留与新待核对行的摘要。
- [ ] 运行失败用例。
- [ ] 加入完整 Room 迁移、结构化摘要保存和只读展示；流水备注保持不变。
- [ ] 运行迁移、协调器和 UI 定向测试；原工作区构建。

### Task 4: Find N5 窄范围验证与交接

- [ ] 仅在前三项通过后构建并 `adb install -r`。
- [ ] 由南烛枫提供一张新截图；核对金额、商户、时间、平台、分类、账本增量和失败详情。删除旧账仅限南烛枫明确指定的那一笔。
- [ ] 更新 `docs/CURRENT_HANDOFF.md`，分开记录 ASCII JVM、原工作区构建和 Find N5 实测结果。
