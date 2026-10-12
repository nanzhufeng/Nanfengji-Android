<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 流水备注单一真源 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 让流水列表第二行备注段、两个编辑入口、记一笔、备份和可回导格式共享同一个三态用户备注，连续编辑只保留最后一次内容。

**Architecture:** 在 `ExpenseEntity` 增加 `userRemark: String?`，以 `LedgerRemarkPolicy` 作为唯一读取和写入入口。`null` 通过当前列表规则兼容历史数据，空字符串表示用户主动清空，非空值表示最终用户备注；`merchant` 与 `rawText` 不再被编辑器写入或二次拼接。

**Tech Stack:** Kotlin、Jetpack Compose、Room 17→18、kotlinx.serialization、CSV/XLSX、JUnit4、Android instrumented tests、Gradle。

## Global Constraints

- 单主代理、一次一事、增量读取、最小验证；不使用子代理。
- 工作区存在大量未提交成果；禁止 reset、restore、checkout、clean、stash、删除未知文件或覆盖无关改动。
- 不批量改写真实账本；Room 迁移只新增可空列。
- 不卸载 App、不清数据；本地测试和编译通过后才覆盖安装 Find N5。
- 本任务不修改截图裁决、平台判断、去重、分类、金额或时间规则。
- 不创建提交；每个任务以定向测试和差异审查作为检查点。

---

### Task 1: 建立三态备注模型与统一策略

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/domain/ledger/LedgerRemarkPolicy.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/ExpenseEntity.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/AppDatabase.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseCard.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseCardRemarkTest.kt`
- Modify: `app/src/androidTest/java/com/nanzhufeng/expensecapture/data/db/ExpenseDatabaseMigrationInstrumentedTest.kt`

**Interfaces:**
- Produces: `LedgerRemarkPolicy.resolve(expense, category): String`
- Produces: `LedgerRemarkPolicy.withUserRemark(expense, input): ExpenseEntity`
- Produces: `LedgerRemarkPolicy.displayCategoryFor(expense): CategoryChoice`
- Produces: `ExpenseEntity.userRemark: String?`

- [x] **Step 1: 先写失败测试**

覆盖以下真实行为：历史 `null` 读取旧列表备注、历史空 `rawText` 读取旧列表商户、显式空字符串不回退、连续两次 `withUserRemark` 只保留第二次。

```kotlin
assertEquals("原商户 · 旧备注", LedgerRemarkPolicy.resolve(expense(rawText = "旧备注", userRemark = null)))
assertEquals("原商户", LedgerRemarkPolicy.resolve(expense(rawText = "", userRemark = null)))
assertEquals("", LedgerRemarkPolicy.resolve(expense(rawText = "旧备注", userRemark = "")))
val twice = LedgerRemarkPolicy.withUserRemark(
    LedgerRemarkPolicy.withUserRemark(expense(userRemark = null), "第一次"),
    "第二次"
)
assertEquals("第二次", LedgerRemarkPolicy.resolve(twice))
```

- [x] **Step 2: 在 ASCII 镜像运行定向 JVM 测试并确认 RED**

Run: `gradlew.bat :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.ui.capture.ExpenseCardRemarkTest"`

Expected: FAIL，原因必须是 `userRemark` / `LedgerRemarkPolicy` 尚不存在，而不是测试装载或语法错误。

- [x] **Step 3: 实现最小模型和策略**

```kotlin
data class ExpenseEntity(
    // existing fields
    val userRemark: String? = null,
    // timestamps
)

object LedgerRemarkPolicy {
    fun resolve(expense: ExpenseEntity, category: CategoryChoice = displayCategoryFor(expense)): String {
        expense.userRemark?.let { return it.trim() }
        val title = ledgerTitle(expense, category)
        val merchant = expense.merchant.trim()
            .takeIf { it.isNotBlank() && it != title && it != "未命名消费" }
        val note = expense.rawText.trim().replace(Regex("\\s+"), " ")
            .takeIf { it.isNotBlank() && it != title && it != merchant }
        if (merchant != null && note?.startsWith(merchant) == true) return note
        return listOfNotNull(merchant, note).joinToString(" · ")
    }

    fun withUserRemark(expense: ExpenseEntity, input: String): ExpenseEntity =
        expense.copy(userRemark = input.trim())
}
```

`ExpenseCard` 的列表备注和编辑备注包装函数都只委托该策略，不再各自判断。

- [x] **Step 4: 添加 Room 17→18 非破坏迁移**

```kotlin
version = 18

val MIGRATION_17_18 = object : Migration(17, 18) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE expenses ADD COLUMN userRemark TEXT")
    }
}
```

把迁移加入 `MIGRATIONS`，并扩展现有从旧版本迁移测试：断言原行字段不变且 `userRemark` 为 SQL `NULL`。

- [x] **Step 5: 运行定向 JVM 测试并确认 GREEN**

Run: `gradlew.bat :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.ui.capture.ExpenseCardRemarkTest"`

Expected: PASS，0 failed。

---

### Task 2: 统一两个编辑入口与“记一笔”默认值

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/ManualExpenseFactory.kt`
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/ui/capture/ManualExpenseFactoryTest.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseEditScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseEditBottomSheet.kt`

**Interfaces:**
- Consumes: `LedgerRemarkPolicy.resolve`、`LedgerRemarkPolicy.withUserRemark`
- Produces: `createNewManualExpense(categoryGroups, now): ExpenseEntity`

- [x] **Step 1: 先写记一笔失败测试**

```kotlin
@Test
fun newManualExpenseHasAnExplicitlyBlankUserRemark() {
    val expense = createNewManualExpense(emptyList(), now = 1_000L)
    assertEquals("", expense.userRemark)
    assertEquals("", LedgerRemarkPolicy.resolve(expense))
}
```

- [x] **Step 2: 运行测试并确认 RED**

Run: `gradlew.bat :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.ui.capture.ManualExpenseFactoryTest"`

Expected: FAIL，原因是工厂尚不存在。

- [x] **Step 3: 提取手动流水工厂并切换 MainActivity**

工厂复用当前默认分类逻辑，但必须设置：

```kotlin
ExpenseEntity(
    amount = 0.0,
    merchant = "手动消费",
    normalizedMerchant = MerchantNormalizer.normalize("手动消费"),
    rawText = "",
    userRemark = "",
    // remaining current defaults unchanged
)
```

`MainActivity` 删除成员版 `newManualExpense`，改用可单测工厂；备注输入框因此默认为空，不显示“手动消费”。

- [x] **Step 4: 两个编辑入口只写 userRemark**

初始化键加入 `expense.userRemark`，初始化统一调用 `LedgerRemarkPolicy.resolve(expense)`；保存时先 `withUserRemark`，再复制其他可编辑字段。删除两处 `rawText = note.trim()`。

```kotlin
val withRemark = LedgerRemarkPolicy.withUserRemark(expense, note)
onSave(withRemark.copy(amount = amount, merchant = cleanMerchant, /* existing editable fields */))
```

- [x] **Step 5: 运行两个备注测试类**

Run: `gradlew.bat :app:testDebugUnitTest --tests "*ExpenseCardRemarkTest" --tests "*ManualExpenseFactoryTest"`

Expected: PASS，0 failed。

---

### Task 3: 完整备份保留三态备注

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/backup/FullBackupModels.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/backup/FullBackupEntityMapper.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/backup/RoomFullBackupRestoreStore.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/backup/FullBackupArchive.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/backup/FullBackupRepositoryTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/backup/FullBackupArchiveTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/backup/RoomFullBackupRestoreStoreTest.kt`

**Interfaces:**
- Produces: `BackupExpense.userRemark: String? = null`
- Produces: full-backup manifest version 2，reader supports versions 1 and 2

- [x] **Step 1: 先写备份失败测试**

增加三项断言：实体映射保留非空备注、归档往返保留空字符串、缺少 JSON 字段的旧 `BackupExpense` 解码为 `null`。

```kotlin
assertEquals("最终备注", snapshot.expenses.single().userRemark)
assertEquals("", restored.expenses.single().userRemark)
assertNull(Json.decodeFromString<BackupExpense>(legacyJsonWithoutUserRemark).userRemark)
```

- [x] **Step 2: 运行备份定向测试并确认 RED**

Run: `gradlew.bat :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.backup.FullBackupRepositoryTest" --tests "com.nanzhufeng.expensecapture.data.backup.FullBackupArchiveTest" --tests "com.nanzhufeng.expensecapture.data.backup.RoomFullBackupRestoreStoreTest"`

Expected: FAIL，缺少备份备注字段或映射。

- [x] **Step 3: 实现模型、捕获、恢复映射**

```kotlin
@Serializable
data class BackupExpense(
    // existing fields
    val userRemark: String? = null
)
```

`FullBackupEntityMapper.expense` 写出 `entity.userRemark`，`BackupExpense.toEntity` 写回 `userRemark`。

- [x] **Step 4: 版本兼容**

新归档写 manifest 2；读取允许 1 或 2。版本 1 的 JSONL 缺少字段时通过默认值恢复为 `null`，版本 2 不允许静默遗漏已设置备注。

- [x] **Step 5: 运行备份定向测试并确认 GREEN**

使用 Step 2 同一命令，Expected: PASS，0 failed。

---

### Task 4: CSV/XLSX 可回导格式保留三态并兼容 v1

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/PortableLedgerFormat.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/CsvImporter.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/XlsxImporter.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/CsvExporterTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/CsvImporterTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/XlsxExporterTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/XlsxImporterTest.kt`
- Modify: `app/src/androidTest/java/com/nanzhufeng/expensecapture/data/importexport/PortableLedgerRoundTripInstrumentedTest.kt`

**Interfaces:**
- Produces: portable schema version `2`
- Produces columns: `userRemarkSet`, `userRemark`
- Reader accepts versions `1` and `2`

- [x] **Step 1: 先写三态往返和旧版兼容失败测试**

```kotlin
assertEquals("", CsvImporter.parse(CsvExporter.export(listOf(explicitBlank))).single().userRemark)
assertEquals("最终备注", XlsxImporter.parse(XlsxExporter.export(listOf(edited))).single().userRemark)
assertNull(CsvImporter.parse(version1Csv).single().userRemark)
```

- [x] **Step 2: 运行四个 JVM 导入导出测试并确认 RED**

Run: `gradlew.bat :app:testDebugUnitTest --tests "*CsvExporterTest" --tests "*CsvImporterTest" --tests "*XlsxExporterTest" --tests "*XlsxImporterTest"`

Expected: FAIL，缺少 v2 字段或 v1 兼容。

- [x] **Step 3: 实现 v2 行格式**

`PortableLedgerFormat.row` 写出：

```kotlin
(expense.userRemark != null).toString()
LedgerRemarkPolicy.resolve(expense)
```

当 `userRemarkSet=false` 时仍把当前列表可见备注放入 `userRemark` 供人查看，但导入时恢复为 `null`；`true + 空字符串` 恢复为主动清空。

- [x] **Step 4: 实现 v1/v2 读取与普通表格备注映射**

便携 v1 行统一恢复 `userRemark=null`。v2 根据 `userRemarkSet` 恢复。随手记和简单 CSV/XLSX 的明确“备注”列写入 `userRemark=note.trim()`，因为它们是用户备注，不是 OCR 原文。

- [x] **Step 5: 运行导入导出测试并确认 GREEN**

使用 Step 2 同一命令，Expected: PASS，0 failed。

---

### Task 5: 旧版便携订阅账本与订阅生成流水保留备注

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/PortableSubscriptionArchive.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/subscription/SubscriptionCoordinator.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/PortableSubscriptionArchiveTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/subscription/SubscriptionCoordinatorTest.kt`

**Interfaces:**
- Produces: portable subscription archive version `4`
- Reader accepts versions `2`, `3`, `4`

- [x] **Step 1: 先写失败测试**

新 v4 往返必须分别保留 `null`、空字符串、非空 `userRemark`；现有 v2/v3 fixture 仍恢复为 `null`。

- [x] **Step 2: 运行定向测试并确认 RED**

Run: `gradlew.bat :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.importexport.PortableSubscriptionArchiveTest"`

Expected: FAIL，当前 archive v3 且没有备注三态字段。

- [x] **Step 3: 实现 v4 格式和旧版表头分支**

v4 expense headers 增加 `userRemarkSet` / `userRemark`；v2/v3 使用原 expense headers 并恢复 `null`。新行同样写 `LedgerRemarkPolicy.resolve`，但由 `userRemarkSet` 保留三态。

- [x] **Step 4: 订阅生成的用户备注显式写入**

`SubscriptionCoordinator.toExpense` 继续保留当前 concise note，同时设置 `userRemark = conciseNote`，避免订阅备注再次依赖历史回退拼装。

- [x] **Step 5: 运行定向测试并确认 GREEN**

使用 Step 2 同一命令，Expected: PASS，0 failed。

---

### Task 6: 最小充分验证与真机前检查

**Files:**
- Review all files modified by Tasks 1-5
- Update: this plan's checkboxes with actual results

- [x] **Step 1: 运行所有相关 JVM 测试**

Run: `gradlew.bat :app:testDebugUnitTest --tests "*ExpenseCardRemarkTest" --tests "*ManualExpenseFactoryTest" --tests "com.nanzhufeng.expensecapture.data.backup.*" --tests "com.nanzhufeng.expensecapture.data.importexport.*"`

Expected: BUILD SUCCESSFUL，0 failed。

- [x] **Step 2: 编译 Debug 和 Android 测试源码**

Run: `gradlew.bat :app:assembleDebug :app:compileDebugAndroidTestKotlin`

Expected: BUILD SUCCESSFUL。

- [x] **Step 3: 差异与架构审查**

Run: `git diff --check`

并检索：

```text
编辑入口不得再出现 rawText = note.trim()
列表不得在 LedgerRemarkPolicy.resolve 之外拼接备注
所有持久化格式均存在 userRemark 映射
MIGRATION_17_18 已加入 MIGRATIONS
```

- [x] **Step 4: 只读核对真机安装前状态**

确认 Find N5 在线、当前包仍存在、数据库版本与流水条数可只读核对。此步骤不安装、不截图、不改数据。

- [x] **Step 5: 覆盖安装与真机验证门槛**

只有前四步通过后才执行 `adb install -r`。安装后验证：打开同一流水，列表备注段与编辑框相同；连续修改只保留最后一次；清空后列表备注段为空；新建记一笔备注为空。不得删除旧流水、重放截图或直接改数据库制造条件。

## Actual Results (2026-07-14)

- RED/GREEN：各任务均先以缺少目标字段、策略或格式版本的定向失败确认测试有效，再完成最小实现并转绿。
- 相关 JVM 定向测试全部通过；Debug APK 与 Android 测试源码编译通过。完整 JVM 套件 549 项中只有 1 项既有 `SubscriptionEditorDraftTest` 失败，并已在改动前镜像独立复现，和备注改动无关。
- 架构审查通过：列表、两个编辑入口、图片账本、完整备份、CSV/XLSX、便携订阅归档均通过 `userRemark` / `LedgerRemarkPolicy` 统一；编辑入口不再写 `rawText`。
- Find N5 覆盖安装前后只读快照：数据库 `17 → 18`，流水 `13196 → 13196`，最大 ID `13230 → 13230`，`userRemark` 列 `false → true`；独立真机迁移测试通过。
- 真机只读界面：¥34.10 流水列表第二排和编辑框均为 `艾炒酸奶(苏州高铁吾悦店)`；“记一笔”备注为空，仅显示“可选”占位。退出后账本条数与最大 ID 未变化。
- 连续覆盖、再次覆盖和主动清空由 `ExpenseCardRemarkTest` 验证；为保护真实账本，真机未保存测试备注、未新增或删除测试流水。
