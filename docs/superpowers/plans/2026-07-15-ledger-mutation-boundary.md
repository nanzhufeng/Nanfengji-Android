<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 南枫记 P1 流水变更统一边界 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking. 本项目禁止为本计划启用子代理。

**Goal:** 将正常流水新增、编辑、删除、自动录入、导入与订阅写入统一到 `LedgerMutationService`，只为恢复和清空保留明确特权通道。

**Architecture:** 新增与 Room 实体解耦的变更输入、统一结果和服务接口，由 `RoomLedgerMutationService` 承担现有写入规则与关联查询；`ExpenseRepository` 收缩为只读端口。截图订单裁决、文件解析和 UI 状态继续由原所有者负责，只把已经确定的写动作交给变更服务。

**Tech Stack:** Kotlin 2.x、Coroutines、Room 2.6.1、Compose、JUnit 4、Gradle/AGP 8.5.2。

## Global Constraints

- 项目固定为 `C:\Users\Administrator\Documents\软件开发\ExpenseCaptureSystem`，Git 根目录为上一级 `软件开发`。
- 保护全部现有修改与未跟踪文件；禁止 reset、restore、checkout、clean、stash、删除未知文件或覆盖无关改动。
- 单主代理、一次一事、增量读取、最小验证；本计划不使用子代理。
- 不修改截图字段、订单身份或去重裁决；`ScreenshotOrderDecisionCore` 继续是截图最终动作唯一所有者。
- 不修改 Room schema，不卸载 App、不清数据、不安装或操作 Find N5。
- 备份恢复与便携恢复必须保真；不重新分类、不覆盖备注、不套用普通写入去重。
- 不自动暂存或提交；每个任务用定向测试和 `git diff --check` 形成可审查检查点。

---

## 文件结构

**新增：**

- `app/src/main/java/com/nanzhufeng/expensecapture/domain/ledger/mutation/LedgerMutationModels.kt`：变更草稿、策略和统一结果。
- `app/src/main/java/com/nanzhufeng/expensecapture/domain/ledger/mutation/LedgerMutationService.kt`：唯一正常写入公开接口。
- `app/src/main/java/com/nanzhufeng/expensecapture/data/repository/RoomLedgerMutationService.kt`：Room 实现与现有写入规则。
- `app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseEditorDraftMapper.kt`：既有 Room 行到编辑草稿的 UI 边界映射。
- `app/src/main/java/com/nanzhufeng/expensecapture/data/maintenance/DataClearCoordinator.kt`：持有共享写入门闸的管理型清空协调器。
- `app/src/test/java/com/nanzhufeng/expensecapture/data/repository/RoomLedgerMutationServiceTest.kt`：领域与持久化边界测试。
- `app/src/test/java/com/nanzhufeng/expensecapture/architecture/LedgerMutationBoundaryContractTest.kt`：生产源码旁路契约。

**修改：**

- `data/repository/ExpenseRepository.kt`、`ExpenseRepositoryImpl.kt`：收缩为读取端口。
- `ExpenseCaptureApplication.kt`：组合唯一服务并登记恢复/清空特权通道。
- `viewmodel/CapturePanelViewModel.kt`、`ui/capture/ManualExpenseFactory.kt`、`ExpenseEditScreen.kt`、`MainActivity.kt`：手工和编辑改用变更输入。
- `data/screenshot/RoomScreenshotCapturePersistence.kt`、`AutomaticLedgerRemarkCleanup.kt`：截图写入及修复改用统一服务。
- `data/notification/NotificationCapturePersistence.kt`：通知写入改用统一服务。
- `data/subscription/SubscriptionCoordinator.kt`：订阅流水创建改用统一服务。
- 导入相关调用及既有测试：改用统一批量/图片变更方法，解析格式本身留待 P5。
- `docs/architecture-governance.md`、`docs/CURRENT_HANDOFF.md`：登记 P1 所有者和验证等级。

---

### Task 1: 定义变更输入、结果和唯一接口

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/domain/ledger/mutation/LedgerMutationModels.kt`
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/domain/ledger/mutation/LedgerMutationService.kt`
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/domain/ledger/mutation/LedgerMutationModelsTest.kt`

**Interfaces:**
- Produces: `LedgerMutationService`、`LedgerMutationResult`、`ExpenseEditorDraft`、`ImportedExpenseDraft`、`SubscriptionOccurrenceDraft`、`AutomaticEventPolicy`。
- Consumes: 既有 `ParsedExpenseEvent`、`L1Category`、`Region`、`SourceType`、`EventType`。

- [x] **Step 1: 写模型失败测试**

```kotlin
@Test fun `new editor draft has no persisted identity and blank remark`() {
    val draft = ExpenseEditorDraft.newManual(now = 1234L, l2Category = "外卖聚餐")
    assertNull(draft.expenseId)
    assertEquals("", draft.userRemark)
    assertEquals(1234L, draft.timestamp)
}

@Test fun `mutation result duplicate always carries existing id`() {
    assertEquals(13230L, (LedgerMutationResult.Duplicate(13230L) as LedgerMutationResult.Duplicate).expenseId)
}
```

- [x] **Step 2: 运行测试确认缺少类型而失败**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "*.LedgerMutationModelsTest"`

Expected: FAIL，错误包含 `Unresolved reference: ExpenseEditorDraft`。

- [x] **Step 3: 实现最小模型和接口**

```kotlin
sealed interface LedgerMutationResult {
    data class Created(val expenseId: Long) : LedgerMutationResult
    data class Updated(val expenseId: Long) : LedgerMutationResult
    data class Deleted(val expenseId: Long, val detachedScreenshotCount: Int, val detachedNotificationCount: Int) : LedgerMutationResult
    data class Duplicate(val expenseId: Long) : LedgerMutationResult
    data class Rejected(val reason: String) : LedgerMutationResult
}

enum class AutomaticEventPolicy { STANDARD_WINDOW, SCREENSHOT_WINDOW, PROVEN_DISTINCT_ORDER }

data class ExpenseEditorDraft(
    val expenseId: Long?,
    val amount: Double,
    val merchant: String,
    val userRemark: String,
    val l1Category: L1Category,
    val l2Category: String,
    val region: Region,
    val timestamp: Long,
    val source: SourceType,
    val eventType: EventType
) {
    companion object {
        fun newManual(now: Long, l2Category: String) = ExpenseEditorDraft(
            expenseId = null,
            amount = 0.0,
            merchant = "手动消费",
            userRemark = "",
            l1Category = L1Category.FOOD,
            l2Category = l2Category,
            region = Region.CN,
            timestamp = now,
            source = SourceType.MANUAL,
            eventType = EventType.EXPENSE
        )
    }
}

data class ImportedExpenseDraft(
    val amount: Double,
    val refundAmount: Double,
    val refundNote: String,
    val refundUpdatedAt: Long?,
    val merchant: String,
    val normalizedMerchant: String,
    val rawText: String,
    val userRemark: String?,
    val l1Category: L1Category,
    val l2Category: String,
    val region: Region,
    val currencyCode: String,
    val accountName: String,
    val importEvidence: String,
    val timestamp: Long,
    val source: SourceType,
    val confidence: Double,
    val userCorrected: Boolean,
    val eventType: EventType,
    val includedInSpending: Boolean,
    val dedupGroupId: String,
    val createdAt: Long,
    val updatedAt: Long
)

data class ImageImportMutationResult(
    val insertedCount: Int,
    val removedCount: Int,
    val preservedCorrectedCount: Int,
    val insertedEventKeys: List<String>
)

data class SubscriptionOccurrenceDraft(
    val planId: Long,
    val periodKey: String,
    val scheduledAt: Long,
    val amount: Double,
    val merchant: String,
    val normalizedMerchant: String,
    val rawText: String,
    val userRemark: String,
    val l1Category: L1Category,
    val l2Category: String,
    val region: Region,
    val currencyCode: String,
    val accountName: String,
    val planKey: String
)

interface LedgerMutationService {
    suspend fun saveEditorDraft(draft: ExpenseEditorDraft): LedgerMutationResult
    suspend fun duplicate(expenseId: Long): LedgerMutationResult
    suspend fun markFullRefund(expenseId: Long): LedgerMutationResult
    suspend fun delete(expenseId: Long): LedgerMutationResult
    suspend fun correctCategory(expenseId: Long, category: L1Category): LedgerMutationResult
    suspend fun recordAutomaticEvent(event: ParsedExpenseEvent, policy: AutomaticEventPolicy): LedgerMutationResult
    suspend fun repairAutomaticExpense(expenseId: Long, event: ParsedExpenseEvent): LedgerMutationResult
    suspend fun applyImportedRefund(draft: ImportedExpenseDraft): LedgerMutationResult
    suspend fun importReviewedRows(rows: List<ImportedExpenseDraft>): List<LedgerMutationResult>
    suspend fun replaceReviewedImageMonths(events: List<ParsedExpenseEvent>, monthKeys: Set<String>): ImageImportMutationResult
    suspend fun recordSubscriptionOccurrence(draft: SubscriptionOccurrenceDraft): LedgerMutationResult
    suspend fun updateAutomaticRemarkIfUncorrected(expenseId: Long, remark: String): LedgerMutationResult
}
```

`ExpenseEditorDraft` 不依赖 `ExpenseEntity`；新建草稿的 `expenseId` 为 `null`、`userRemark` 为 `""`。`ImportedExpenseDraft` 包含当前表格行除数据库 ID 外的全部账本字段，但不暴露 Room 实体。

- [x] **Step 4: 运行模型测试**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "*.LedgerMutationModelsTest"`

Expected: PASS。

- [x] **Step 5: 检查本任务差异**

Run: `git diff --check -- ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/domain/ledger/mutation ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/domain/ledger/mutation`

Expected: no output。

### Task 2: 建立 Room 变更服务并收缩读取 Repository

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/repository/RoomLedgerMutationService.kt`
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/data/repository/RoomLedgerMutationServiceTest.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/repository/ExpenseRepository.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/repository/ExpenseRepositoryImpl.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/repository/ExpenseRepositoryImplTest.kt`

**Interfaces:**
- Consumes: Task 1 的全部服务接口与模型。
- Produces: `RoomLedgerMutationService`，构造参数含 `ExpenseDao`、`MerchantLearningDao`、`SubscriptionDao`、证据解绑函数、事务函数和共享 `LedgerMutationGate`。

- [x] **Step 1: 写新增、编辑、重复、删除的失败测试**

```kotlin
@Test fun `new editor draft creates normalized manual expense with empty remark`() = runTest {
    val result = service.saveEditorDraft(newDraft(userRemark = ""))
    assertTrue(result is LedgerMutationResult.Created)
    assertEquals("", dao.inserted.single().userRemark)
    assertEquals(SourceType.MANUAL, dao.inserted.single().source)
}

@Test fun `editing fetches persisted row and keeps raw evidence`() = runTest {
    dao.existing += expense(id = 7, rawText = "OCR原文")
    service.saveEditorDraft(editDraft(id = 7, userRemark = "新备注"))
    assertEquals("OCR原文", dao.inserted.single().rawText)
    assertEquals("新备注", dao.inserted.single().userRemark)
}

@Test fun `delete detaches evidence inside transaction before delete`() = runTest {
    val result = service.delete(55)
    assertEquals(listOf("transaction", "detach:55", "delete:55"), calls)
    assertTrue(result is LedgerMutationResult.Deleted)
}

@Test fun `subscription occurrence and expense are committed in one transaction`() = runTest {
    val result = service.recordSubscriptionOccurrence(subscriptionDraft(periodKey = "2026-07"))
    assertTrue(result is LedgerMutationResult.Created)
    assertEquals(listOf("transaction:start", "occurrence:insert", "expense:insert", "occurrence:link", "transaction:end"), calls)
}
```

- [x] **Step 2: 运行测试确认服务不存在而失败**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "*.RoomLedgerMutationServiceTest"`

Expected: FAIL，错误包含 `Unresolved reference: RoomLedgerMutationService`。

- [x] **Step 3: 把现有 Repository 写规则迁入 Room 服务**

实现必须：

```kotlin
override suspend fun saveEditorDraft(draft: ExpenseEditorDraft) = mutationGate.withWritePermit {
    if (draft.expenseId == null) createManual(draft) else updateExisting(draft)
}

private suspend fun updateExisting(draft: ExpenseEditorDraft): LedgerMutationResult {
    val current = expenseDao.findById(checkNotNull(draft.expenseId))
        ?: return LedgerMutationResult.Rejected("流水不存在或已删除")
    val saved = current.copy(
        amount = draft.amount,
        merchant = draft.merchant,
        normalizedMerchant = MerchantNormalizer.normalize(draft.merchant),
        userRemark = draft.userRemark.trim(),
        l1Category = draft.l1Category,
        l2Category = draft.l2Category,
        region = draft.region,
        timestamp = draft.timestamp,
        eventType = draft.eventType,
        includedInSpending = draft.eventType.includedInSpending,
        userCorrected = true,
        updatedAt = nowMillis()
    )
    expenseDao.insert(saved)
    return LedgerMutationResult.Updated(saved.id)
}
```

将现有去重、自动分类、退款、图片月份替换和分类学习逻辑原样迁移，不改变常量：普通窗口 `10 * 60 * 1000L`、截图窗口 `60 * 60 * 1000L`、金额容差 `0.01`。

- [x] **Step 4: 收缩 Repository 为读取端口**

```kotlin
interface ExpenseRepository {
    fun observeRecentExpenses(limit: Int = 50): Flow<List<ExpenseEntity>>
    fun observeExpenses(): Flow<List<ExpenseEntity>>
    suspend fun findExpense(id: Long): ExpenseEntity?
}
```

`ExpenseRepositoryImpl` 只保留两个 observe 方法和按 ID 读取；原写入测试按职责迁到 `RoomLedgerMutationServiceTest`。

- [x] **Step 5: 运行服务和读取测试**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "*.RoomLedgerMutationServiceTest" --tests "*.ExpenseRepositoryImplTest"`

Expected: PASS。

### Task 3: 迁移手工新增、编辑和列表动作

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/ManualExpenseFactory.kt`
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseEditorDraftMapper.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseEditScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/CapturePanelViewModel.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/ui/capture/ManualExpenseFactoryTest.kt`
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseEditorDraftMapperTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/viewmodel/CapturePanelUiStateTest.kt`

**Interfaces:**
- Consumes: `ExpenseEditorDraft`、`LedgerMutationService.saveEditorDraft/duplicate/markFullRefund/delete/correctCategory`。
- Produces: UI 不再创建或回传新的 `ExpenseEntity` 写命令。

- [x] **Step 1: 改写工厂失败测试**

```kotlin
@Test fun newManualDraftHasNoPersistedIdAndBlankRemark() {
    val draft = createNewManualExpenseDraft(now = 1234L)
    assertNull(draft.expenseId)
    assertEquals("", draft.userRemark)
    assertEquals(1234L, draft.timestamp)
}
```

- [x] **Step 2: 运行测试确认旧工厂签名失败**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "*.ManualExpenseFactoryTest"`

Expected: FAIL，找不到 `createNewManualExpenseDraft`。

- [x] **Step 3: 改造编辑器输入输出**

`ExpenseEditScreen` 改为：

```kotlin
fun ExpenseEditScreen(
    draft: ExpenseEditorDraft,
    onSave: (ExpenseEditorDraft) -> Unit,
    onBack: () -> Unit,
    categoryGroups: List<ManagedCategoryGroup> = emptyList(),
    onManageCategories: () -> Unit = {},
    modifier: Modifier = Modifier
)
```

保存按钮只对 `draft` 执行 `copy` 并覆盖可编辑字段，不读取或改写 `rawText`。`ExpenseEditorDraftMapper.kt` 提供 `ExpenseEntity.toEditorDraft()`，只把允许编辑的字段映射到草稿；`MainActivity` 打开既有流水时调用该扩展，新建时调用 `createNewManualExpenseDraft`。

- [x] **Step 4: ViewModel 只调用唯一变更服务**

```kotlin
class CapturePanelViewModel(
    private val repository: ExpenseRepository,
    private val mutations: LedgerMutationService,
    private val notificationSourceSetupRepository: NotificationSourceSetupRepository
) {
    fun saveExpense(draft: ExpenseEditorDraft) = viewModelScope.launch { mutations.saveEditorDraft(draft) }
    fun deleteExpense(id: Long) = viewModelScope.launch { mutations.delete(id) }
}
```

复制、退款和分类纠正也只传流水 ID；UI 行为与关闭页面时机保持不变。

- [x] **Step 5: 运行手工与 ViewModel 定向测试**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "*.ManualExpenseFactoryTest" --tests "*.ExpenseEditorDraftMapperTest" --tests "*.CapturePanelUiStateTest"`

Expected: PASS。

### Task 4: 迁移截图和通知写入与自动修复

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/RoomScreenshotCapturePersistence.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/notification/NotificationCapturePersistence.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/AutomaticLedgerRemarkCleanup.kt`
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/RoomScreenshotCapturePersistenceTest.kt`
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/data/notification/RoomNotificationCapturePersistenceTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/AutomaticLedgerRemarkCleanupTest.kt`

**Interfaces:**
- Consumes: `recordAutomaticEvent`、`repairAutomaticExpense`、`updateAutomaticRemarkIfUncorrected`。
- Preserves: `ScreenshotOrderDecisionCore` remains the only screenshot decision owner.

- [x] **Step 1: 写重复关联和修复失败测试**

```kotlin
@Test fun duplicateResultUsesServiceLinkedExpenseWithoutDaoFallback() = runTest {
    mutations.next = LedgerMutationResult.Duplicate(13230L)
    val result = persistence.saveParsedEvent(event, provenDistinctOrder = false)
    assertEquals(NotificationLedgerWriteResult(13230L, inserted = false), result)
}

@Test fun automaticRepairDelegatesToMutationService() = runTest {
    assertTrue(persistence.repairLinkedAutomaticExpense(evidence(linkedExpenseId = 7), event))
    assertEquals(7L, mutations.repairedId)
}
```

- [x] **Step 2: 运行相关测试确认旧构造参数和 DAO 查询暴露失败**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "*Screenshot*Persistence*" --tests "*Notification*Persistence*" --tests "*.AutomaticLedgerRemarkCleanupTest"`

Expected: FAIL until persistence classes accept `LedgerMutationService`。

- [x] **Step 3: 移除持久化适配器的 ExpenseDao 写/查重职责**

映射规则：

```kotlin
val result = mutations.recordAutomaticEvent(
    event,
    if (provenDistinctOrder) PROVEN_DISTINCT_ORDER else SCREENSHOT_WINDOW
)
return result.toNotificationLedgerWriteResult()
```

通知使用 `STANDARD_WINDOW`。`Duplicate` 必须直接携带真实 ID；`Rejected` 在当前调用协议中抛出带具体原因的 `IllegalStateException`，不返回 `0`。

- [x] **Step 4: 自动备注维护改用受限变更方法**

`AutomaticLedgerRemarkCleanupStore` 只读证据和流水；实际写入由 `LedgerMutationService.updateAutomaticRemarkIfUncorrected` 完成，服务再次检查 `userCorrected == false`。

- [x] **Step 5: 运行截图/通知/维护定向测试**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "*Screenshot*Persistence*" --tests "*Notification*Persistence*" --tests "*.AutomaticLedgerRemarkCleanupTest"`

Expected: PASS。

### Task 5: 迁移表格和图片导入写入

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/CsvImporter.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/XlsxImporter.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/CsvImporterTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/XlsxImporterTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/repository/RoomLedgerMutationServiceTest.kt`，承接图片月份替换测试。

**Interfaces:**
- Consumes: `ImportedExpenseDraft`、`importReviewedRows`、`replaceReviewedImageMonths`、`recordAutomaticEvent`。
- Produces: `TableImportParseResult.rows: List<ImportedExpenseDraft>`；CSV/XLSX 不再创建 Room 实体。
- Preserves: CSV/XLSX 行级诊断和现有格式兼容；字段命名与跨格式契约治理留给 P5。

- [x] **Step 1: 为解析结果到领域草稿增加失败断言**

```kotlin
@Test fun parsedRowsAreDomainDraftsWithoutRoomIdentity() {
    val draft: ImportedExpenseDraft = CsvImporter.parseWithDiagnostics(csv, "账本.csv").rows.single()
    assertTrue(draft.importEvidence.startsWith("账本.csv:"))
    assertEquals("新备注", draft.userRemark)
}
```

- [x] **Step 2: 运行导入测试确认转换函数缺失**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "*.CsvImporterTest" --tests "*.XlsxImporterTest"`

Expected: FAIL because `TableImportParseResult.rows` still contains `ExpenseEntity`。

- [x] **Step 3: MainActivity 只提交批量命令**

```kotlin
val results = app.ledgerMutations.importReviewedRows(parseResult.rows)
val changedCount = results.count { it is LedgerMutationResult.Created || it is LedgerMutationResult.Updated }
```

退款未匹配项由 `Rejected` 的稳定原因转换为现有报告项，不再由 Activity 调用 `applyRefundEvent`。

- [x] **Step 4: 图片导入改用统一服务**

逐条写入改为 `recordAutomaticEvent(event, STANDARD_WINDOW)`；月份替换改为 `replaceReviewedImageMonths`。保持人工纠正流水保护和月对账前置条件。

- [x] **Step 5: 运行表格、图片替换和导入报告测试**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "*.CsvImporterTest" --tests "*.XlsxImporterTest" --tests "*.RoomLedgerMutationServiceTest"`

Expected: PASS。

### Task 6: 迁移订阅流水并保证同事务幂等

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/subscription/SubscriptionCoordinator.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/subscription/SubscriptionCoordinatorTest.kt`

**Interfaces:**
- Consumes: `LedgerMutationService.recordSubscriptionOccurrence(SubscriptionOccurrenceDraft)`。
- Preserves: `(planId, periodKey)` occurrence 唯一约束和现有 `findCapturedMatch` 查询。

- [x] **Step 1: 改写订阅测试，禁止 Coordinator 持有 ExpenseDao 写入**

```kotlin
@Test fun reconcileRecordsOccurrenceThroughMutationService() = runTest {
    val coordinator = SubscriptionCoordinator(subscriptionDao, expenseRepository, mutations)
    val result = coordinator.reconcile()
    assertEquals(result.createdExpenseIds, mutations.createdIds)
    assertEquals(listOf("mutation:record:plan-chatgpt:2026-07"), mutations.calls)
}
```

- [x] **Step 2: 运行测试确认构造器仍要求 ExpenseDao**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "*.SubscriptionCoordinatorTest"`

Expected: FAIL until `LedgerMutationService` replaces write-side `ExpenseDao` dependency。

- [x] **Step 3: Coordinator 只保留订阅调度，变更服务原子记录 occurrence 与流水**

```kotlin
val mutation = mutations.recordSubscriptionOccurrence(
    plan.toOccurrenceDraft(due.periodKey, due.scheduledDate, zone)
)
when (mutation) {
    is LedgerMutationResult.Created -> createdExpenseIds += mutation.expenseId
    is LedgerMutationResult.Duplicate -> alreadyRecordedPeriods += 1
    else -> error("订阅周期写入失败：$mutation")
}
```

`RoomLedgerMutationService.recordSubscriptionOccurrence` 在同一 `runInTransaction` 内执行 occurrence `insertIgnore`、流水 insert 和 occurrence 回填；重复 occurrence 查询既有 `expenseId` 并返回 `Duplicate`。`findCapturedMatch` 的流水查询通过只读 `ExpenseRepository.findExpense` 完成，Coordinator 不保留 ExpenseDao。

- [x] **Step 4: 运行订阅测试**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "*.SubscriptionCoordinatorTest" --tests "*.RoomLedgerMutationServiceTest"`

Expected: PASS，二次 reconcile 不新增流水。

### Task 7: 登记恢复、便携恢复和清空特权通道

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt`
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/maintenance/DataClearCoordinator.kt`
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/data/maintenance/DataClearCoordinatorTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/backup/LedgerMutationGateTest.kt`
- Verify without editing: `app/src/main/java/com/nanzhufeng/expensecapture/data/backup/RoomFullBackupRestoreStore.kt`
- Verify without editing: `app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/PortableSubscriptionArchive.kt`

**Interfaces:**
- Produces: `ExpenseCaptureApplication.ledgerMutations`。
- Preserves: `RoomFullBackupRestoreStore` and portable restore exact-field semantics.

- [x] **Step 1: 写组合根和门闸测试**

```kotlin
@Test fun clearSelectedDataUsesSharedMutationGate() = runTest {
    val lease = gate.pauseAndAwaitIdle()
    val clear = async { coordinator.clear(ledgerSelection) }
    assertFalse(clear.isCompleted)
    lease.close()
    clear.await()
}
```

`DataClearCoordinator` 接收 `LedgerMutationGate`、事务 lambda 和四组精确清理 lambda；JVM 测试不启动 Android Context。`ExpenseCaptureApplication.clearSelectedData` 只委托该协调器。

- [x] **Step 2: 组合唯一 Room 服务**

```kotlin
ledgerMutations = RoomLedgerMutationService(
    expenseDao = database.expenseDao(),
    merchantLearningDao = database.merchantLearningDao(),
    subscriptionDao = database.subscriptionDao(),
    detachDeletedEvidence = evidenceLinkIntegrityService::detachDeletedExpense,
    runInTransaction = { block -> database.withTransaction { block() } },
    mutationGate = ledgerMutationGate
)

dataClearCoordinator = DataClearCoordinator(
    mutationGate = ledgerMutationGate,
    runInTransaction = { block -> database.withTransaction { block() } },
    clearLedger = {
        database.notificationEvidenceDao().deleteAll() +
            database.screenshotEvidenceDao().deleteAll() +
            database.expenseDao().deleteAll()
    },
    clearLearning = { database.merchantLearningDao().deleteProfiles() + database.merchantLearningDao().deleteWeights() },
    clearCustomCategories = { database.categoryDao().deleteCustom() },
    clearSubscriptions = { database.subscriptionDao().deleteAllOccurrences() + database.subscriptionDao().deleteAllPlans() }
)
```

所有 ViewModel、截图、通知、订阅和导入依赖同一实例；不各自 new 服务。

- [x] **Step 3: 清空操作持有共享写许可**

`clearSelectedData` 外层增加 `ledgerMutationGate.withWritePermit`，事务内继续同时清除流水和对应证据。恢复流程继续使用 `pauseAndAwaitIdle`，不改恢复格式。

- [x] **Step 4: 运行备份、恢复、门闸和便携账本测试**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "*.LedgerMutationGateTest" --tests "*.FullBackupRepositoryTest" --tests "*.RoomFullBackupRestoreStoreTest" --tests "*.PortableSubscriptionArchiveTest"`

Expected: PASS。

### Task 8: 增加源码边界契约并清除正常写入旁路

**Files:**
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/architecture/LedgerMutationBoundaryContractTest.kt`

**Interfaces:**
- Consumes: final production source layout from Tasks 1-7.
- Produces: mechanical guard against future unregistered write paths.

- [x] **Step 1: 写源码扫描失败测试**

```kotlin
class LedgerMutationBoundaryContractTest {
    private val sourceRoot = File("src/main/java/com/nanzhufeng/expensecapture")

    @Test fun expenseDaoWritesExistOnlyInRegisteredPersistenceAndPrivilegedPaths() {
        val allowed = setOf(
            "data/repository/RoomLedgerMutationService.kt",
            "data/backup/RoomFullBackupRestoreStore.kt",
            "ExpenseCaptureApplication.kt"
        )
        val offenders = productionKotlinFiles().filter { file ->
            file.readText().contains(Regex("expenseDao\\.(insert|delete|deleteAll|deleteUncorrectedBySourceAndPeriod|updateRawTextIfUncorrected)")) &&
                file.relativePath() !in allowed
        }
        assertTrue("unregistered DAO writes: $offenders", offenders.isEmpty())
    }

    @Test fun normalCallersUseLedgerMutationServiceInsteadOfRepositoryWrites() {
        val forbidden = Regex("repository\\.(saveExpense|saveExpenseIfNew|updateExpense|duplicateExpense|markRefund|applyRefundEvent|deleteExpense|saveParsed|replaceParsed|correctCategory)")
        assertTrue(productionKotlinFiles().none { forbidden.containsMatchIn(it.readText()) })
    }

    @Test fun expenseEntityConstructionExistsOnlyAtRoomAndPreservationBoundaries() {
        val allowed = setOf(
            "data/db/ExpenseEntity.kt",
            "data/repository/RoomLedgerMutationService.kt",
            "data/backup/RoomFullBackupRestoreStore.kt",
            "data/backup/FullBackupEntityMapper.kt",
            "data/importexport/PortableSubscriptionArchive.kt"
        )
        val offenders = productionKotlinFiles().filter { file ->
            Regex("\\bExpenseEntity\\s*\\(").containsMatchIn(file.readText()) && file.relativePath() !in allowed
        }
        assertTrue("unregistered ExpenseEntity construction: $offenders", offenders.isEmpty())
    }

    private fun productionKotlinFiles(): List<File> =
        sourceRoot.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()

    private fun File.relativePath(): String = relativeTo(sourceRoot).invariantSeparatorsPath
}
```

- [x] **Step 2: 运行契约测试确认迁移后的边界**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "*.LedgerMutationBoundaryContractTest"`

Expected: PASS。若失败，输出必须直接列出未登记文件，当前任务不能继续收口。

- [x] **Step 3: 对照 allowlist 做人工语义复核**

逐项确认 allowlist 中 `RoomLedgerMutationService` 是正常业务入口，`RoomFullBackupRestoreStore` 是完整备份保真入口，`ExpenseCaptureApplication` 只包含便携恢复和用户确认清空。不得为了让扫描通过改字符串拼接、反射或隐藏调用。

- [x] **Step 4: 再次运行契约测试和全局只读搜索**

Run:

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "*.LedgerMutationBoundaryContractTest"
rg -n --glob '*.kt' "expenseDao\.(insert|delete|deleteAll|deleteUncorrectedBySourceAndPeriod|updateRawTextIfUncorrected)|repository\.(saveExpense|saveExpenseIfNew|updateExpense|duplicateExpense|markRefund|applyRefundEvent|deleteExpense|saveParsed|replaceParsed|correctCategory)" app/src/main/java
```

Expected: test PASS；搜索结果仅位于 allowlist。

### Task 9: P1 最小充分回归与文档收口

**Files:**
- Modify: `docs/architecture-governance.md`
- Modify: `docs/CURRENT_HANDOFF.md`
- Modify: this plan to check completed steps.

**Interfaces:**
- Consumes: all previous tasks.
- Produces: P1 completion evidence and P2-ready handoff, without starting P2.

- [x] **Step 1: 运行 P1 定向测试集合**

Run:

```powershell
.\gradlew.bat :app:testDebugUnitTest --rerun-tasks `
  --tests "*.LedgerMutationModelsTest" `
  --tests "*.RoomLedgerMutationServiceTest" `
  --tests "*.ExpenseRepositoryImplTest" `
  --tests "*.ManualExpenseFactoryTest" `
  --tests "*Screenshot*Persistence*" `
  --tests "*Notification*Persistence*" `
  --tests "*.AutomaticLedgerRemarkCleanupTest" `
  --tests "*.CsvImporterTest" `
  --tests "*.XlsxImporterTest" `
  --tests "*.SubscriptionCoordinatorTest" `
  --tests "*.LedgerMutationBoundaryContractTest"
```

Expected: all selected tests PASS。若中文路径再次出现已知 `ClassNotFoundException`，只把本次相关源码同步到既有 ASCII 镜像 `C:\nfg-ecs-ledger-remark-20260714` 后重跑同一集合；不得用旧镜像结果代替当前源码。

- [x] **Step 2: 编译生产代码和 APK**

Run:

```powershell
.\gradlew.bat :app:compileDebugKotlin :app:assembleDebug
```

Expected: `BUILD SUCCESSFUL`。只声明编译/打包通过，不声明模拟器或真机通过。

- [x] **Step 3: 做最终源码边界审计**

Run:

```powershell
rg -n --glob '*.kt' "ExpenseEntity\(|expenseDao\.(insert|delete|deleteAll|deleteUncorrectedBySourceAndPeriod|updateRawTextIfUncorrected)" app/src/main/java
git diff --check -- ExpenseCaptureSystem/app ExpenseCaptureSystem/docs
```

Expected: `ExpenseEntity(` 仅出现在注册的 Room 映射、解析兼容层和保真恢复；DAO 写入仅在契约 allowlist；`git diff --check` 无输出。

- [x] **Step 4: 更新所有权地图与交接**

`docs/architecture-governance.md` 将“流水新增、修改、删除和证据关联”状态改为 P1 已统一，并登记 `LedgerMutationService`。`docs/CURRENT_HANDOFF.md` 记录：改动文件、实际运行的测试和编译、未做设备验证、保真通道 allowlist、P2 仍未开始。

- [x] **Step 5: P1 停止检查**

确认本计划全部复选框完成后，将总计划 P1 标为完成、P2 标为下一项；本任务到此停止，不在同一个验证批次顺带改导航。
