<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# CSV/XLSX 备注分类证据 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 历史 CSV/XLSX 支出优先按备注和商户的明确商品/服务证据归入当前 App 分类目录。

**Architecture:** 在 `CsvImporter` 与 `XlsxImporter` 内部引入同构的支出分类选择：先调用 `CategoryClassifier.classifyExpense(merchant, note, amount)`，仅当结果为“其他消费”时才使用 `LegacySuishoujiCategoryMapper` 的高置信旧分类映射。便携账本导入路径不变。

**Tech Stack:** Kotlin、Room、AndroidJUnit4 instrumentation、Jetpack Compose Android App。

## Global Constraints

- 分类只能输出 `CategoryCatalog` 当前允许的 L1/L2。
- 原始金额、币种、账户、商户、备注、时间、来源和证据不得被分类逻辑改写。
- 不运行 `connectedDebugAndroidTest`，不卸载、不清数据；结束后覆盖安装并打开 App。
- 工作区已有未提交改动，不执行 Git 暂存或提交。

---

### Task 1: 写入备注优先的 CSV/XLSX 回归

**Files:**
- Modify: `app/src/androidTest/java/com/nanzhufeng/expensecapture/data/importexport/PortableLedgerRoundTripInstrumentedTest.kt`

**Interfaces:**
- Consumes: `CsvImporter.parse(csv, sourceName)`、`XlsxImporter.parse(bytes, sourceName)`。
- Produces: 证明备注商品词优先于旧分类，且缺失商户不把旧标签当作商品证据的测试。

- [x] **Step 1: 写失败测试**

```kotlin
assertEquals(L1Category.SHOPPING, restored.l1Category)
assertEquals("数码硬件", restored.l2Category)
```

使用旧标签“餐饮/正餐”、备注“电源适配器”，分别构造 CSV 与 XLSX；再构造空商户、旧标签“服饰/衣物鞋包”、空备注并断言仍为“其他消费”。

- [x] **Step 2: 运行并确认失败**

```powershell
& $adb shell am instrument -w -r -e class 'com.nanzhufeng.expensecapture.data.importexport.PortableLedgerRoundTripInstrumentedTest' com.nanzhufeng.expensecapture.test/androidx.test.runner.AndroidJUnitRunner
```

预期：旧分类先于备注的当前实现使“电源适配器”仍归“正餐”。

### Task 2: 在两个原始导入器采用相同证据优先级

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/CsvImporter.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/XlsxImporter.kt`

**Interfaces:**
- Consumes: `CategoryClassifier.classifyExpense(merchant, note, amount)` 和 `LegacySuishoujiCategoryMapper.map(primaryCategory, secondaryCategory)`。
- Produces: `classifyImportedExpense(primaryCategory, secondaryCategory, merchant, note, amount): CategoryChoice` 等价流程。

- [x] **Step 1: 最小实现**

```kotlin
val byEvidence = CategoryClassifier.classifyExpense(merchant = merchant, note = note, amount = amount)
return byEvidence.takeIf { it.l1 != L1Category.OTHER_ABNORMAL }
    ?: LegacySuishoujiCategoryMapper.map(primaryCategory, secondaryCategory)
    ?: byEvidence
```

该逻辑只用于 `EventType.EXPENSE`；没有商户或备注的“具体证据”时，传入空文本，避免旧分类文字影响分类器。

- [x] **Step 2: 运行测试确认通过**

运行 Task 1 的直接 instrumentation，预期 `OK`。

### Task 3: 全量回归与记录

**Files:**
- Modify: `docs/local-build-and-device-check.md`

- [x] **Step 1: 构建与直接回归**

```powershell
./gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest
```

运行导入、分类、个人学习迁移聚焦测试，以及 `ImageImportInstrumentedTest`；预期均为 `OK`。

- [x] **Step 2: 恢复可检查状态**

覆盖安装 Debug APK，启动 `com.nanzhufeng.expensecapture/.MainActivity`，记录最终通过数量；不执行卸载或数据清理。
