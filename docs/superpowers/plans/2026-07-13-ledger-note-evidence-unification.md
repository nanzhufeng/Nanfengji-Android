<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 账本备注与证据分层 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 让新截图自动录入和手动图片导入只把商品、服务或必要用途写入账本备注，同时把完整 OCR 留在证据层、使列表与编辑页显示一致，并提供一次确认后的历史自动截图备注自动整理。

**Architecture:** `ParsedExpenseEvent` 增加独立的 `ledgerNote`，完整 `rawText` 继续供解析、去重与证据保存使用。新的纯 `LedgerRemarkComposer` 只从明确商品/服务候选生成用户可读备注；截图协调器和图片解析器各自提供候选，仓库只把 `ledgerNote` 持久化到 `ExpenseEntity.rawText`。`AutomaticLedgerRemarkCleanup` 从已关联的自动截图证据生成只读预览，并仅在用户一次确认后，以 Room 事务写入预览中且未人工修正的历史流水。列表把商户和备注作为两项元信息显示，编辑页继续直接读写持久化备注。

**Tech Stack:** Kotlin、Compose、Room、kotlinx-coroutines-test、Gradle JVM tests。

## Global Constraints

- 新截图自动录入与新手动图片导入立即使用新规则；历史流水只经 App 内预览和一次确认后自动整理，绝不静默或逐库修改。
- 不做 Room 迁移；`expenses.rawText` 继续是用户可编辑备注，截图完整 OCR 只在 `screenshot_evidence.rawText`。
- 不修改金额、时间、平台、分类、去重或 OCR 识别规则。
- 不卸载、不清数据；真机只可 `adb install -r`，且本任务完成代码回归后才做南烛枫指定的一笔 Find N5 美团复录。
- 中文路径只做编译；JVM 定向断言使用 SHA-256 与工作区一致的物理 `C:` ASCII 镜像。

---

### Task 1: 建立独立的账本备注模型与纯生成器

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/domain/engine/LedgerRemarkComposer.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/domain/model/ParsedExpenseEvent.kt`
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/domain/engine/LedgerRemarkComposerTest.kt`

**Interfaces:**
- Produces `LedgerRemarkComposer.compose(productOrService: String?, foreignFaceValue: String? = null): String` and `LedgerRemarkComposer.fromOcrEvidence(rawText: String): String`.
- Produces `ParsedExpenseEvent.ledgerNote: String`, defaulting to the pre-existing `rawText` so CSV、手工和非本次路径保持原行为。

- [ ] **Step 1: 写失败测试，锁定允许与禁止的备注文本**

```kotlin
@Test fun composeKeepsDirectProductWithoutFieldLabels() {
    assertEquals("牛肉汉堡", LedgerRemarkComposer.compose("牛肉汉堡"))
}

@Test fun composeRejectsGenericPageWordsAndUnknownProduct() {
    assertEquals("", LedgerRemarkComposer.compose("商品费用"))
    assertEquals("", LedgerRemarkComposer.compose("账单详情"))
}

@Test fun composeAddsDirectForeignFaceValueOnlyWithProduct() {
    assertEquals("Apple Gift Card（10美元）", LedgerRemarkComposer.compose("Apple Gift Card", "10美元"))
}
```

- [ ] **Step 2: 在 ASCII 镜像运行测试，确认因类不存在而失败**

Run: `./gradlew :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.domain.engine.LedgerRemarkComposerTest" --no-daemon`

Expected: FAIL，提示 `LedgerRemarkComposer` 未定义或测试编译失败。

- [ ] **Step 3: 实现最小纯生成器与事件字段**

```kotlin
object LedgerRemarkComposer {
    private val forbidden = setOf(
        "商品费用", "实付款", "账单详情", "全部账单", "支付方式", "订单信息", "消费提醒", "点击查看"
    )

    fun compose(productOrService: String?, foreignFaceValue: String? = null): String {
        val item = productOrService?.trim().orEmpty()
        if (item.isBlank() || item in forbidden) return ""
        return foreignFaceValue?.trim()?.takeIf { it.matches(Regex("\\d+(?:\\.\\d{1,2})?美元")) }
            ?.let { "$item（$it）" }
            ?: item
    }
}

data class ParsedExpenseEvent(
    val amount: Double,
    val merchant: String,
    val normalizedMerchant: String,
    val rawText: String,
    val ledgerNote: String = rawText,
    val l1Category: L1Category,
    val l2Category: String = "",
    val region: Region,
    val timestamp: Long,
    val sourceType: SourceType,
    val eventType: EventType,
    val confidence: Double
)
```

- [ ] **Step 4: 重跑 Task 1 测试并确认通过**

Run: `./gradlew :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.domain.engine.LedgerRemarkComposerTest" --no-daemon`

Expected: PASS，三个断言均通过。

### Task 2: 让截图与图片解析显式提供备注候选，保留 OCR 原文

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotEvidenceCoordinator.kt:347-379`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/parser/ImageTextExpenseParser.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/repository/ExpenseRepositoryImpl.kt:264-279`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotEvidenceCoordinatorTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/parser/ImageTextExpenseParserTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/repository/ExpenseRepositoryImplTest.kt`

**Interfaces:**
- Consumes `LedgerRemarkComposer.compose` and `ParsedExpenseEvent.ledgerNote` from Task 1.
- Screenshot events preserve `rawText` as full OCR and set `ledgerNote` only from direct product/service evidence.
- `ExpenseRepositoryImpl.toExpenseEntity` persists `ledgerNote`, never event `rawText`.

- [ ] **Step 1: 写失败测试，证明截图与图片事件的原文、备注分离**

```kotlin
@Test fun meituanOrderStoresProductAsLedgerNoteButKeepsFullOcrInEvidence() = runTest {
    val decision = coordinator.capture(candidate, ocrCandidates(meituanOrderText))
    assertEquals(ScreenshotCaptureDecision.IMPORTED, decision)
    assertEquals("牛肉汉堡", persistence.savedEvent!!.ledgerNote)
    assertTrue(persistence.updatedEvidence!!.rawText.contains("订单信息"))
}

@Test fun genericProductFeeProducesBlankLedgerNote() {
    val event = ImageTextExpenseParser.parse("支付成功\n商品费用\n实付 ¥12.34", importedAt).events.single()
    assertEquals("", event.ledgerNote)
}

@Test fun repositoryWritesLedgerNoteInsteadOfEventRawText() = runTest {
    repository.saveParsedEventIfNew(event(rawText = "账单详情\n支付方式", ledgerNote = "水电缴费"))
    assertEquals("水电缴费", dao.inserted.single().rawText)
}
```

- [ ] **Step 2: 运行失败测试，确认旧实现仍污染账本备注**

Run: `./gradlew :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotEvidenceCoordinatorTest" --tests "com.nanzhufeng.expensecapture.data.parser.ImageTextExpenseParserTest" --tests "com.nanzhufeng.expensecapture.data.repository.ExpenseRepositoryImplTest" --no-daemon`

Expected: FAIL，`ledgerNote` 尚未由截图/图片路径赋值，或仓库仍写入 `rawText`。

- [ ] **Step 3: 做最小实现，不改变金额、时间和分类判定**

```kotlin
private fun ParsedExpenseEvent.withLedgerRemark(productOrService: String?, faceValue: String? = null) =
    copy(ledgerNote = LedgerRemarkComposer.compose(productOrService, faceValue))

private fun ParsedExpenseEvent.toExpenseEntity(/* existing */) = ExpenseEntity(
    /* existing mappings */
    rawText = ledgerNote,
    /* existing mappings */
)
```

在 `ScreenshotEvidenceCoordinator` 中，删除 `平台：`、`商家：`、`内容：`拼接；使用已有 `jdOrderProduct()`、`marketplaceOrderProduct()`、`Apple Gift Card` 和直接服务词生成候选。美团普通订单若没有可直接提取的商品名，传入 `null` 并得到空备注。

在 `ImageTextExpenseParser` 的新图片事件构造处，保留 `rawText = normalizedText`，同时以直接提取的商品/服务候选设置 `ledgerNote`；不能提取时设为空字符串。不得把商户、平台或整段 OCR 当候选。

- [ ] **Step 4: 重跑 Task 2 的三组定向测试**

Run: `./gradlew :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotEvidenceCoordinatorTest" --tests "com.nanzhufeng.expensecapture.data.parser.ImageTextExpenseParserTest" --tests "com.nanzhufeng.expensecapture.data.repository.ExpenseRepositoryImplTest" --no-daemon`

Expected: PASS；截图证据仍含完整 OCR，写入流水只含简短备注。

### Task 3: 让列表与编辑页使用同一备注事实

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseCard.kt:196-219`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseCardRemarkTest.kt`

**Interfaces:**
- Consumes持久化后的 `ExpenseEntity.merchant` 与 `ExpenseEntity.rawText`。
- Produces元信息顺序：来源、币种、日期、商户、备注；空备注不生成占位项。

- [ ] **Step 1: 写失败测试，锁定商户和备注并列显示**

```kotlin
@Test fun automaticExpenseShowsMerchantAndGeneratedNoteSeparately() {
    val expense = expense(userCorrected = false, merchant = "牛约堡", rawText = "牛肉汉堡")
    assertEquals("牛约堡 · 牛肉汉堡", ledgerRemarkForDisplay(expense))
}

@Test fun automaticExpenseWithBlankNoteShowsOnlyMerchant() {
    val expense = expense(userCorrected = false, merchant = "牛约堡", rawText = "")
    assertEquals("牛约堡", ledgerRemarkForDisplay(expense))
}

@Test fun userEditedNoteIsNotRewritten() {
    val expense = expense(userCorrected = true, merchant = "牛约堡", rawText = "同事聚餐")
    assertEquals("牛约堡 · 同事聚餐", ledgerRemarkForDisplay(expense))
}
```

- [ ] **Step 2: 运行 UI 纯函数测试，确认旧规则忽略自动备注**

Run: `./gradlew :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.ui.capture.ExpenseCardRemarkTest" --no-daemon`

Expected: FAIL，旧实现对非 `userCorrected` 流水只返回商户。

- [ ] **Step 3: 最小化改造元信息拼装**

```kotlin
internal fun ledgerRemarkForDisplay(
    expense: ExpenseEntity,
    category: CategoryChoice = ledgerDisplayCategoryForLedger(expense)
): String? =
    listOfNotNull(
        expense.merchant.takeIf { it.isDisplayableMerchant(category) },
        expense.rawText.trim().takeIf { it.isNotBlank() && it != expense.merchant }
    ).joinToString(" · ").ifBlank { null }
```

保持 `ExpenseEditScreen` 和 `ExpenseEditBottomSheet` 的 `note = expense.rawText`、保存 `rawText = note` 不变：这会让编辑页自然读取新生成备注，也继续尊重用户手改备注。

- [ ] **Step 4: 重跑 UI 纯函数测试**

Run: `./gradlew :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.ui.capture.ExpenseCardRemarkTest" --no-daemon`

Expected: PASS；自动备注不再隐藏，商户与备注不互相覆盖。

### Task 4: 提供历史自动截图备注的一次确认自动整理

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/AutomaticLedgerRemarkCleanup.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/ScreenshotEvidenceDao.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/ExpenseDao.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/repository/ExpenseRepository.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/repository/ExpenseRepositoryImpl.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt`
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/AutomaticLedgerRemarkCleanupTest.kt`

**Interfaces:**
- Produces `AutomaticLedgerRemarkCleanup.preview(): List<AutomaticLedgerRemarkCandidate>` where each candidate contains `expenseId`、`oldNote`、`newNote`、`merchant`、`evidenceId`。
- Produces `AutomaticLedgerRemarkCleanup.apply(candidateIds: Set<Long>): Int`，只写入预览中的候选并返回实际更新数。
- App UI 只允许“预览 → 一次确认 → apply”，取消或空预览不调用 `apply`。

- [ ] **Step 1: 写失败测试，锁定资格过滤、取消零写入与确认后精准更新**

```kotlin
@Test fun previewIncludesOnlyLinkedAutoScreenshotAndUncorrectedExpenseWithDirectRemark() = runTest {
    val preview = cleanup.preview()
    assertEquals(listOf(AutomaticLedgerRemarkCandidate(12L, "平台：美团 · 内容：商品费用", "牛肉汉堡", "牛约堡", 8L)), preview)
}

@Test fun applyUpdatesOnlyPreviewedIdsAndKeepsEvidenceUntouched() = runTest {
    val count = cleanup.apply(setOf(12L))
    assertEquals(1, count)
    assertEquals("牛肉汉堡", expenseDao.byId(12L)!!.rawText)
    assertEquals(originalEvidence, screenshotEvidenceDao.byId(8L))
}

@Test fun blankOrUserCorrectedOrManualEvidenceDoesNotEnterPreview() = runTest {
    assertTrue(cleanup.preview().none { it.expenseId in setOf(13L, 14L, 15L) })
}
```

- [ ] **Step 2: 运行失败测试，确认当前不存在整理服务**

Run: `./gradlew :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.screenshot.AutomaticLedgerRemarkCleanupTest" --no-daemon`

Expected: FAIL，提示 `AutomaticLedgerRemarkCleanup` 未定义。

- [ ] **Step 3: 增加只读候选查询、事务式更新与无副作用预览**

```kotlin
data class AutomaticLedgerRemarkCandidate(
    val expenseId: Long,
    val oldNote: String,
    val newNote: String,
    val merchant: String,
    val evidenceId: Long
)

suspend fun preview(): List<AutomaticLedgerRemarkCandidate> =
    screenshotEvidenceDao.listAutomaticLedgerCandidates(limit = 500)
        .asSequence()
        .filter { it.sourceKind == EvidenceAssetSource.AUTO_SCREENSHOT }
        .mapNotNull { evidence -> expenseDao.findById(evidence.linkedExpenseId ?: return@mapNotNull null)?.let { evidence to it } }
        .filter { (_, expense) -> !expense.userCorrected }
        .mapNotNull { (evidence, expense) ->
            LedgerRemarkComposer.fromOcrEvidence(evidence.rawText)
                .takeIf { it != expense.rawText }
                ?.let { AutomaticLedgerRemarkCandidate(expense.id, expense.rawText, it, expense.merchant, evidence.id) }
        }.toList()

suspend fun apply(candidateIds: Set<Long>): Int = database.withTransaction {
    preview().filter { it.expenseId in candidateIds }.sumOf { candidate ->
        expenseDao.updateRawTextIfUncorrected(candidate.expenseId, candidate.newNote)
    }
}
```

DAO 更新必须以 `id = :id AND userCorrected = 0` 为条件；不更新证据表、不更新金额/时间/分类/平台字段。`fromOcrEvidence` 只复用本次生成器允许的直接商品/服务提取；无法确认时返回空字符串，以便在用户可见预览后清除旧自动流水中的无效 OCR 备注。

- [ ] **Step 4: 在设置页接入预览与一次确认**

```kotlin
// 点击“整理自动录入备注”时只读取 preview。
// 弹窗逐行显示商户与 “旧备注 → 新备注”；确认按钮显示“自动整理 N 条”。
// 取消和关闭不调用 apply；apply 完成后显示实际更新条数并重新读取 preview。
```

复用现有白色内容卡 + 灰色遮罩的已验证弹层样式；不使用外部数据库、后台任务或自动触发。

- [ ] **Step 5: 重跑 Task 4 测试并确认通过**

Run: `./gradlew :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.screenshot.AutomaticLedgerRemarkCleanupTest" --no-daemon`

Expected: PASS；只有符合资格的记录可预览，确认后只更新预览目标，取消没有写入。

### Task 5: 集成回归、构建和最小 Find N5 验收

**Files:**
- Modify: `docs/CURRENT_HANDOFF.md`
- Test: Task 1–4 列出的所有 JVM 测试

**Interfaces:**
- Consumes已完成的生成器、事件字段、仓库映射与列表格式。
- Produces可区分的“ASCII JVM 通过”“中文路径构建通过”“Find N5 定向验证”证据。

- [ ] **Step 1: 在物理 ASCII 镜像执行全部定向回归**

Run: `./gradlew :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.domain.engine.LedgerRemarkComposerTest" --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotEvidenceCoordinatorTest" --tests "com.nanzhufeng.expensecapture.data.parser.ImageTextExpenseParserTest" --tests "com.nanzhufeng.expensecapture.data.repository.ExpenseRepositoryImplTest" --tests "com.nanzhufeng.expensecapture.ui.capture.ExpenseCardRemarkTest" --no-daemon`

Expected: PASS；记录镜像路径和与工作区一致的 SHA-256。

- [ ] **Step 2: 在原中文工作区编译 Debug APK**

Run: `./gradlew :app:assembleDebug --no-daemon`

Expected: `BUILD SUCCESSFUL`；不将其描述为 JVM 单测通过。

- [ ] **Step 3: 仅以覆盖安装更新 Find N5**

Run: `adb -s 3B157F009E800000 install -r app/build/outputs/apk/debug/app-debug.apk`

Expected: `Success`；不得执行 uninstall、clear、pm clear、Restore、Replace、MERGE 或数据清理。

- [ ] **Step 4: 等待南烛枫指定一笔美团订单并提供截图后做最小验证**

在用户指定旧流水并通过 App 内删除后，用户手动从该订单商品图片进入详情并截图。验证新流水的：平台、商户、金额、时间、分类、列表商户+备注、编辑页备注、截图证据原文，以及复截图不重复入账。若任一项失败，停在美团定位，不推进支付宝或图片导入。

- [ ] **Step 5: 更新动态交接状态**

在 `docs/CURRENT_HANDOFF.md` 只追加本任务的已改文件、实际命令与结果、尚未做的 Find N5 样本和下一件最小任务；明确历史流水未修改。
